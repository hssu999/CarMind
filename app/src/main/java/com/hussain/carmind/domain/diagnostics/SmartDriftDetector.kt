package com.hussain.carmind.domain.diagnostics

import com.hussain.carmind.domain.trip.TripRecord
import com.hussain.carmind.ui.common.CarBidi
import org.json.JSONObject
import java.util.Locale
import kotlin.math.abs

enum class DriftSeverity {
    NORMAL,
    WATCH,
    ALERT
}

data class SmartDriftAlert(
    val metricTitleArabic: String,
    val severity: DriftSeverity,
    val messageArabic: String,
    val baselineText: String,
    val recentText: String
)

data class SmartDriftReport(
    val hasEnoughData: Boolean,
    val recentCount: Int,
    val baselineCount: Int,
    val recentAvgIatC: Float,
    val baselineAvgIatC: Float,
    val alerts: List<SmartDriftAlert>
)

/**
 * Rolling adaptive vehicle fingerprint comparing the latest 5 trips against the preceding
 * 20–30 trips while compensating for Intake Air Temperature (`IAT`) shifts so seasonal ambient
 * temperature increases do not trigger false overheating or air-density alarms.
 */
object SmartDriftDetector {

    private const val RECENT_WINDOW = 5
    private const val MIN_BASELINE_WINDOW = 5
    private const val MAX_BASELINE_WINDOW = 30

    fun analyze(trips: List<TripRecord>): SmartDriftReport {
        val valid = trips
            .filter { it.durationSeconds >= 90 && it.avgCoolantC > 35f }
            .sortedBy { it.startTimeMs }

        if (valid.size < RECENT_WINDOW + MIN_BASELINE_WINDOW) {
            return SmartDriftReport(
                hasEnoughData = false,
                recentCount = valid.size,
                baselineCount = 0,
                recentAvgIatC = 0f,
                baselineAvgIatC = 0f,
                alerts = emptyList()
            )
        }

        val recent = valid.takeLast(RECENT_WINDOW)
        val baseline = valid.dropLast(RECENT_WINDOW).takeLast(MAX_BASELINE_WINDOW)

        val recentIat = recent.map { it.avgIatC }.averageFloat()
        val baselineIat = baseline.map { it.avgIatC }.averageFloat()
        val iatDelta = (recentIat - baselineIat).coerceIn(-15f, 35f)

        val alerts = ArrayList<SmartDriftAlert>(4)

        // 1. Coolant temperature (compensated ~ +0.15°C per +1°C warmer intake air above baseline)
        val recentCoolant = recent.map { it.avgCoolantC }.averageFloat()
        val baseCoolant = baseline.map { it.avgCoolantC }.averageFloat()
        val iatCoolantOffset = if (iatDelta > 0f) iatDelta * 0.15f else 0f
        val expectedCoolant = baseCoolant + iatCoolantOffset
        val coolantDrift = recentCoolant - expectedCoolant
        if (coolantDrift >= 3.5f) {
            val sev = if (coolantDrift >= 6.0f) DriftSeverity.ALERT else DriftSeverity.WATCH
            val diffInt = kotlin.math.round(recentCoolant - baseCoolant).toInt()
            val baseInt = kotlin.math.round(baseCoolant).toInt()
            val recInt = kotlin.math.round(recentCoolant).toInt()
            alerts.add(
                SmartDriftAlert(
                    metricTitleArabic = "متوسط حرارة المحرك",
                    severity = sev,
                    messageArabic = "انحراف عن طبيعة سيارتك: متوسط الحرارة ارتفع ${CarBidi.isolateLtr("+$diffInt°C")} عن المعتاد (${CarBidi.isolateLtr("${baseInt}°C")} ⬅️ ${CarBidi.isolateLtr("${recInt}°C")}) بعد احتساب حرارة الجو.",
                    baselineText = CarBidi.isolateLtr("${baseInt}°C"),
                    recentText = CarBidi.isolateLtr("${recInt}°C")
                )
            )
        } else if (coolantDrift <= -5.5f) {
            val baseInt = kotlin.math.round(baseCoolant).toInt()
            val recInt = kotlin.math.round(recentCoolant).toInt()
            alerts.add(
                SmartDriftAlert(
                    metricTitleArabic = "انخفاض حرارة التشغيل",
                    severity = DriftSeverity.WATCH,
                    messageArabic = "انحراف عن طبيعة سيارتك: متوسط الحرارة هبط عن المعتاد (${CarBidi.isolateLtr("${baseInt}°C")} ⬅️ ${CarBidi.isolateLtr("${recInt}°C")}) — يُحتمل بقاء البلف مفتوحاً.",
                    baselineText = CarBidi.isolateLtr("${baseInt}°C"),
                    recentText = CarBidi.isolateLtr("${recInt}°C")
                )
            )
        }

        // 2. LTFT Long-Term Fuel Trim drift
        val recentLtft = recent.map { it.avgLtft }.averageFloat()
        val baseLtft = baseline.map { it.avgLtft }.averageFloat()
        val ltftShift = recentLtft - baseLtft
        if (abs(ltftShift) >= 3.5f) {
            val sev = if (abs(ltftShift) >= 6.0f || abs(recentLtft) >= 9.0f) {
                DriftSeverity.ALERT
            } else {
                DriftSeverity.WATCH
            }
            val signTxt = if (ltftShift > 0f) "+" else "-"
            alerts.add(
                SmartDriftAlert(
                    metricTitleArabic = "تصحيح الوقود طويل المدى LTFT",
                    severity = sev,
                    messageArabic = "تغيّر معامل LTFT بمقدار ${CarBidi.isolateLtr("$signTxt${fmt1(abs(ltftShift))}%")} عن المعتاد (${CarBidi.isolateLtr("${fmtSigned(baseLtft)}%")} ⬅️ ${CarBidi.isolateLtr("${fmtSigned(recentLtft)}%")}).",
                    baselineText = CarBidi.isolateLtr("${fmtSigned(baseLtft)}%"),
                    recentText = CarBidi.isolateLtr("${fmtSigned(recentLtft)}%")
                )
            )
        }

        // 3. Idle MAF density-compensated comparison (from aiSummaryJson -> regimes -> idle -> maf)
        val recentIdleMaf = recent.mapNotNull { extractIdleMaf(it.aiSummaryJson) }
        val baseIdleMaf = baseline.mapNotNull { extractIdleMaf(it.aiSummaryJson) }
        if (recentIdleMaf.size >= 2 && baseIdleMaf.size >= 3) {
            val recMafAvg = recentIdleMaf.averageFloat()
            val baseMafAvg = baseIdleMaf.averageFloat()
            if (baseMafAvg > 0.8f && recMafAvg > 0.3f) {
                val airDensityRatio = ((273.15f + baselineIat) / (273.15f + recentIat)).coerceIn(0.85f, 1.15f)
                val expectedMaf = baseMafAvg * airDensityRatio
                val pctDiff = ((recMafAvg - expectedMaf) / expectedMaf) * 100f
                if (abs(pctDiff) >= 18f) {
                    val dir = if (pctDiff > 0f) "ارتفع" else "هبط"
                    alerts.add(
                        SmartDriftAlert(
                            metricTitleArabic = "تدفق الهواء MAF بالوقوف",
                            severity = DriftSeverity.WATCH,
                            messageArabic = "متوسط MAF بالوقوف $dir عن المعتاد (${CarBidi.isolateLtr("${fmt1(baseMafAvg)} g/s")} ⬅️ ${CarBidi.isolateLtr("${fmt1(recMafAvg)} g/s")}) بعد معادلة كثافة الهواء.",
                            baselineText = CarBidi.isolateLtr("${fmt1(baseMafAvg)} g/s"),
                            recentText = CarBidi.isolateLtr("${fmt1(recMafAvg)} g/s")
                        )
                    )
                }
            }
        }

        // 4. Battery minimum voltage trend (from aiSummaryJson -> peaks -> batt_min_v)
        val recentBatt = recent.mapNotNull { extractMinBattVoltage(it.aiSummaryJson) }
        val baseBatt = baseline.mapNotNull { extractMinBattVoltage(it.aiSummaryJson) }
        if (recentBatt.size >= 2 && baseBatt.size >= 3) {
            val recBattAvg = recentBatt.averageFloat()
            val baseBattAvg = baseBatt.averageFloat()
            val drop = baseBattAvg - recBattAvg
            if (drop >= 0.45f || (recBattAvg < 12.1f && baseBattAvg >= 12.3f)) {
                alerts.add(
                    SmartDriftAlert(
                        metricTitleArabic = "استقرار جهد البطارية والشحن",
                        severity = if (recBattAvg < 11.9f) DriftSeverity.ALERT else DriftSeverity.WATCH,
                        messageArabic = "انخفض متوسط أدنى جهد بطارية بمقدار ${CarBidi.isolateLtr("${fmt1(drop)}V")} عن المعتاد (${CarBidi.isolateLtr("${fmt1(baseBattAvg)}V")} ⬅️ ${CarBidi.isolateLtr("${fmt1(recBattAvg)}V")}).",
                        baselineText = CarBidi.isolateLtr("${fmt1(baseBattAvg)} V"),
                        recentText = CarBidi.isolateLtr("${fmt1(recBattAvg)} V")
                    )
                )
            }
        }

        return SmartDriftReport(
            hasEnoughData = true,
            recentCount = recent.size,
            baselineCount = baseline.size,
            recentAvgIatC = recentIat,
            baselineAvgIatC = baselineIat,
            alerts = alerts
        )
    }

    private fun extractIdleMaf(summaryJson: String): Float? {
        if (summaryJson.isBlank()) return null
        return runCatching {
            val root = JSONObject(summaryJson)
            val idle = root.optJSONObject("regimes")?.optJSONObject("idle") ?: return null
            if (idle.optInt("n", 0) >= 5 && idle.has("maf")) {
                idle.optDouble("maf", 0.0).toFloat().takeIf { it > 0.3f }
            } else null
        }.getOrNull()
    }

    private fun extractMinBattVoltage(summaryJson: String): Float? {
        if (summaryJson.isBlank()) return null
        return runCatching {
            val root = JSONObject(summaryJson)
            val peaks = root.optJSONObject("peaks") ?: return null
            if (peaks.has("batt_min_v")) {
                peaks.optDouble("batt_min_v", 0.0).toFloat().takeIf { it > 5f }
            } else null
        }.getOrNull()
    }

    private fun List<Float>.averageFloat(): Float =
        if (isEmpty()) 0f else (sum() / size.toFloat())

    private fun fmt1(v: Float): String = String.format(Locale.US, "%.1f", v)
    private fun fmtSigned(v: Float): String {
        val sign = if (v >= 0f) "+" else "-"
        return String.format(Locale.US, "%s%.1f", sign, abs(v))
    }
}

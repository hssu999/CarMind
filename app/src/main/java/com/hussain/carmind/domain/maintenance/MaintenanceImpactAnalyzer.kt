package com.hussain.carmind.domain.maintenance

import com.hussain.carmind.domain.trip.TripRecord
import com.hussain.carmind.ui.common.CarBidi
import org.json.JSONObject
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Single telemetry metric delta comparing the 5 trips before vs 5 trips after a maintenance log.
 */
data class MaintenanceImpactMetricDelta(
    val labelArabic: String,
    val beforeValueText: String,
    val afterValueText: String,
    val deltaText: String,
    val improved: Boolean?,
    val neutral: Boolean = false
)

data class MaintenanceImpactReport(
    val logId: Long,
    val serviceTitle: String,
    val serviceDateMs: Long,
    val beforeTripCount: Int,
    val afterTripCount: Int,
    val metrics: List<MaintenanceImpactMetricDelta>,
    val verdictArabic: String
)

/**
 * Compares vehicle behavior across the 5 trips preceding a service event vs the 5 trips following it.
 */
object MaintenanceImpactAnalyzer {

    fun analyze(log: MaintenanceLog, vehicleTrips: List<TripRecord>): MaintenanceImpactReport {
        val valid = vehicleTrips
            .filter { it.vehicleId == log.vehicleId && it.durationSeconds >= 60 }
            .sortedBy { it.startTimeMs }

        val before = valid.filter { it.endTimeMs <= log.serviceDateMs }.takeLast(5)
        val after = valid.filter { it.startTimeMs >= log.serviceDateMs }.take(5)

        if (before.isEmpty() || after.isEmpty()) {
            val missingTxt = when {
                before.isEmpty() && after.isEmpty() ->
                    "لا توجد رحلات مسجلة قبل تاريخ الصيانة أو بعده لهذه السيارة حتى الآن."
                before.isEmpty() ->
                    "لا توجد رحلات مسجلة قبل تاريخ الصيانة للمقارنة بها."
                else ->
                    "سجّل رحلة واحدة على الأقل بعد هذه الصيانة لتظهر مقارنة التحسن تلقائياً."
            }
            return MaintenanceImpactReport(
                logId = log.id,
                serviceTitle = log.title,
                serviceDateMs = log.serviceDateMs,
                beforeTripCount = before.size,
                afterTripCount = after.size,
                metrics = emptyList(),
                verdictArabic = missingTxt
            )
        }

        val deltas = ArrayList<MaintenanceImpactMetricDelta>(4)
        var improvementScore = 0

        // 1. LTFT closeness to 0%
        val bLtft = before.map { it.avgLtft }.averageFloat()
        val aLtft = after.map { it.avgLtft }.averageFloat()
        val ltftAbsDelta = abs(aLtft) - abs(bLtft)
        val ltftImproved: Boolean? = when {
            ltftAbsDelta <= -0.8f -> true.also { improvementScore++ }
            ltftAbsDelta >= 1.2f -> false.also { improvementScore-- }
            else -> null
        }
        deltas.add(
            MaintenanceImpactMetricDelta(
                labelArabic = "تصحيح الوقود LTFT",
                beforeValueText = CarBidi.isolateLtr("${fmtSigned(bLtft)}%"),
                afterValueText = CarBidi.isolateLtr("${fmtSigned(aLtft)}%"),
                deltaText = when {
                    ltftAbsDelta <= -0.5f -> "أقرب للصفر بمقدار ${CarBidi.isolateLtr("${fmt1(abs(ltftAbsDelta))}%")}"
                    ltftAbsDelta >= 0.5f -> "ابتعد عن الصفر ${CarBidi.isolateLtr("+${fmt1(ltftAbsDelta)}%")}"
                    else -> "مستقر"
                },
                improved = ltftImproved,
                neutral = ltftImproved == null
            )
        )

        // 2. Fuel economy km/L
        val bEconList = before.map { it.avgFuelEconomyKmPerL }.filter { it in 2f..35f }
        val aEconList = after.map { it.avgFuelEconomyKmPerL }.filter { it in 2f..35f }
        if (bEconList.isNotEmpty() && aEconList.isNotEmpty()) {
            val bEcon = bEconList.averageFloat()
            val aEcon = aEconList.averageFloat()
            val econDiff = aEcon - bEcon
            val econImproved: Boolean? = when {
                econDiff >= 0.4f -> true.also { improvementScore++ }
                econDiff <= -0.5f -> false.also { improvementScore-- }
                else -> null
            }
            deltas.add(
                MaintenanceImpactMetricDelta(
                    labelArabic = "اقتصاد البنزين",
                    beforeValueText = CarBidi.isolateLtr("${fmt1(bEcon)} km/L"),
                    afterValueText = CarBidi.isolateLtr("${fmt1(aEcon)} km/L"),
                    deltaText = CarBidi.isolateLtr("${if (econDiff >= 0f) "+" else "-"}${fmt1(abs(econDiff))} km/L"),
                    improved = econImproved,
                    neutral = econImproved == null
                )
            )
        }

        // 3. Coolant operating temperature
        val bCool = before.map { it.avgCoolantC }.filter { it > 35f }
        val aCool = after.map { it.avgCoolantC }.filter { it > 35f }
        if (bCool.isNotEmpty() && aCool.isNotEmpty()) {
            val bC = bCool.averageFloat()
            val aC = aCool.averageFloat()
            val coolDiff = aC - bC
            // Lower temp is improved if before was hot (>95°C); closer to 90°C is better
            val distBefore = abs(bC - 90f)
            val distAfter = abs(aC - 90f)
            val coolImproved: Boolean? = when {
                bC > 95f && aC < bC - 1.5f -> true.also { improvementScore++ }
                distAfter < distBefore - 1.5f -> true.also { improvementScore++ }
                aC > 98f && aC > bC + 2.0f -> false.also { improvementScore-- }
                else -> null
            }
            deltas.add(
                MaintenanceImpactMetricDelta(
                    labelArabic = "متوسط حرارة المحرك",
                    beforeValueText = CarBidi.isolateLtr("${bC.roundToInt()}°C"),
                    afterValueText = CarBidi.isolateLtr("${aC.roundToInt()}°C"),
                    deltaText = CarBidi.isolateLtr("${if (coolDiff >= 0f) "+" else "-"}${fmt1(abs(coolDiff))}°C"),
                    improved = coolImproved,
                    neutral = coolImproved == null
                )
            )
        }

        // 4. Idle RPM stability from aiSummaryJson -> regimes -> idle -> rpm_std
        val bStdList = before.mapNotNull { extractIdleRpmStd(it.aiSummaryJson) }
        val aStdList = after.mapNotNull { extractIdleRpmStd(it.aiSummaryJson) }
        if (bStdList.isNotEmpty() && aStdList.isNotEmpty()) {
            val bStd = bStdList.averageFloat()
            val aStd = aStdList.averageFloat()
            val stdDiff = aStd - bStd
            val stdImproved: Boolean? = when {
                stdDiff <= -6.0f -> true.also { improvementScore++ }
                stdDiff >= 10.0f -> false.also { improvementScore-- }
                else -> null
            }
            deltas.add(
                MaintenanceImpactMetricDelta(
                    labelArabic = "ثبات دوران الوقوف (RPM)",
                    beforeValueText = CarBidi.isolateLtr("±${bStd.roundToInt()}"),
                    afterValueText = CarBidi.isolateLtr("±${aStd.roundToInt()}"),
                    deltaText = when {
                        stdDiff < -4f -> "أهدأ بمقدار ${CarBidi.isolateLtr("${abs(stdDiff).roundToInt()} RPM")}"
                        stdDiff > 4f -> "تذبذب أعلى ${CarBidi.isolateLtr("+${stdDiff.roundToInt()} RPM")}"
                        else -> "متقارب"
                    },
                    improved = stdImproved,
                    neutral = stdImproved == null
                )
            )
        }

        val verdict = when {
            improvementScore >= 2 ->
                "أثر واضح وإيجابي للصيانة على أداء المحرك واستهلاك الوقود 👍"
            improvementScore == 1 ->
                "يظهر تحسّن ملحوظ في القراءات بعد الصيانة مقارنة بالرحلات السابقة."
            improvementScore < 0 ->
                "لوحظ تراجع في بعض القيم بعد الصيانة — يُنصح بمراجعة الفحص أو انتظار استقرار البرمجة لعدة رحلات."
            else ->
                "القراءات مستقرة ومتقاربة قبل وبعد الصيانة ضمن النطاق الطبيعي."
        }

        return MaintenanceImpactReport(
            logId = log.id,
            serviceTitle = log.title,
            serviceDateMs = log.serviceDateMs,
            beforeTripCount = before.size,
            afterTripCount = after.size,
            metrics = deltas,
            verdictArabic = verdict
        )
    }

    private fun extractIdleRpmStd(summaryJson: String): Float? {
        if (summaryJson.isBlank()) return null
        return runCatching {
            val root = JSONObject(summaryJson)
            val idle = root.optJSONObject("regimes")?.optJSONObject("idle") ?: return null
            if (idle.optInt("n", 0) >= 5 && idle.has("rpm_std")) {
                idle.optDouble("rpm_std", 0.0).toFloat()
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

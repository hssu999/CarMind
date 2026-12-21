package com.hussain.carmind.domain.trip

import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Aggregated telemetry metrics for a single driving regime (`idle`, `cruise`, or `high_load`).
 */
data class RegimeStatsSummary(
    val sampleCount: Int = 0,
    val avgSpeedKmh: Float = 0f,
    val avgRpm: Float = 0f,
    val maxRpm: Int = 0,
    val rpmStdDev: Float = 0f,
    val avgStft: Float = 0f,
    val avgLtft: Float = 0f,
    val avgMafGs: Float = 0f,
    val maxMafGs: Float = 0f,
    val avgEngineLoad: Float = 0f,
    val avgCoolantC: Float = 0f,
    val maxCoolantC: Int = 0,
    val avgIatC: Float = 0f
)

data class TripHealthInput(
    val durationSeconds: Int,
    val distanceKm: Float,
    val idleSeconds: Int,
    val totalFuelLiters: Float,
    val avgFuelEconomyKmPerL: Float,
    val avgSpeedKmh: Float,
    val maxSpeedKmh: Int,
    val avgRpm: Int,
    val maxRpm: Int,
    val avgCoolantC: Float,
    val maxCoolantC: Int,
    val avgIatC: Float,
    val maxIatC: Int,
    val avgMafGs: Float,
    val maxMafGs: Float,
    val avgEngineLoad: Float,
    val avgStft: Float,
    val avgLtft: Float,
    val maxAbsStft: Float,
    val maxAbsLtft: Float,
    val minBatteryVoltage: Float,
    val dtcCodes: List<String>,
    val idleStats: RegimeStatsSummary,
    val cruiseStats: RegimeStatsSummary,
    val highLoadStats: RegimeStatsSummary,
    val coolantCriticalThresholdC: Int = 103,
    val minRunningBatteryVoltage: Float = 0f,
    val minCrankingBatteryVoltage: Float = 0f,
    val batteryLowThresholdV: Float = 11.8f,
    val timelineAnalysis: TripTimelineAnalysis? = null
)

data class TripHealthEvaluation(
    val status: TripHealthStatus,
    val reasonsArabic: List<String>,
    val aiSummaryJson: String
)

/**
 * Pure offline vehicle health evaluator and compact JSON summary builder (< 2 KB)
 * ready for immediate on-device alerts and Phase 4 Gemini AI analysis.
 */
object OfflineHealthGuard {

    private const val MAX_AI_SUMMARY_BYTES = 2_800

    fun evaluate(input: TripHealthInput): TripHealthEvaluation {
        val warningReasons = ArrayList<String>(4)
        val watchReasons = ArrayList<String>(5)

        val criticalCoolantC = input.coolantCriticalThresholdC.coerceIn(95, 118)
        val watchCoolantC = criticalCoolantC - 4
        if (input.maxCoolantC >= criticalCoolantC) {
            warningReasons.add("ارتفاع حرارة التبريد إلى ${input.maxCoolantC}°C (يتجاوز حد الخطر ${criticalCoolantC}°C)")
        } else if (input.maxCoolantC in watchCoolantC until criticalCoolantC) {
            watchReasons.add("اقتراب حرارة التبريد من حد الخطر (${input.maxCoolantC}°C / الحد ${criticalCoolantC}°C)")
        }

        if (abs(input.avgLtft) >= 12f || abs(input.avgStft) >= 15f) {
            val ltftStr = formatSigned(input.avgLtft)
            warningReasons.add("انحراف حاد في تصحيح الوقود (LTFT $ltftStr%)")
        } else if (abs(input.avgLtft) >= 6.5f || abs(input.avgStft) >= 8.0f || input.maxAbsLtft >= 10.0f) {
            val ltftStr = formatSigned(input.avgLtft)
            watchReasons.add("ارتفاع ملحوظ في تصحيح الوقود طويل المدى (LTFT $ltftStr%)")
        }

        if (input.dtcCodes.isNotEmpty()) {
            val preview = input.dtcCodes.take(3).joinToString("، ")
            warningReasons.add("تم رصد أكواد أعطال مسجلة ($preview)")
        }

        val runningMinV = when {
            input.minRunningBatteryVoltage > 4.0f -> input.minRunningBatteryVoltage
            input.minCrankingBatteryVoltage <= 4.0f -> input.minBatteryVoltage
            else -> 0f
        }
        if (runningMinV in 5.0f..11.8f) {
            warningReasons.add(
                "هبوط حرج في جهد البطارية أثناء تشغيل المحرك (${String.format(Locale.US, "%.1f", runningMinV)}V)"
            )
        } else if (runningMinV in 11.81f..12.2f) {
            watchReasons.add(
                "جهد البطارية أثناء التشغيل منخفض نسبياً (${String.format(Locale.US, "%.1f", runningMinV)}V)"
            )
        }
        if (input.minCrankingBatteryVoltage in 5.0f..9.59f) {
            watchReasons.add(
                "هبوط حاد في جهد السلف أثناء التشغيل (${String.format(Locale.US, "%.1f", input.minCrankingBatteryVoltage)}V) — يُنصح بفحص البطارية"
            )
        }

        if (input.idleStats.sampleCount >= 5 && input.idleStats.rpmStdDev >= 115f) {
            watchReasons.add(
                "تذبذب في ثبات دوران الخمول (±${input.idleStats.rpmStdDev.roundToInt()} RPM)"
            )
        }

        if (input.maxIatC >= 60) {
            watchReasons.add("ارتفاع حرارة هواء السحب (${input.maxIatC}°C)")
        }

        val idleRatio = if (input.durationSeconds > 0) {
            input.idleSeconds.toFloat() / input.durationSeconds.toFloat()
        } else 0f
        if (input.durationSeconds >= 300 && idleRatio >= 0.45f) {
            val pct = (idleRatio * 100f).roundToInt()
            watchReasons.add("نسبة وقوف وخمول مرتفعة ($pct% من وقت الرحلة)")
        }

        val status = when {
            warningReasons.isNotEmpty() -> TripHealthStatus.WARNING
            watchReasons.isNotEmpty() -> TripHealthStatus.WATCH
            else -> TripHealthStatus.HEALTHY
        }

        val reasons = when (status) {
            TripHealthStatus.WARNING -> warningReasons + watchReasons
            TripHealthStatus.WATCH -> watchReasons
            TripHealthStatus.HEALTHY -> listOf("جميع مؤشرات المحرك والحساسات ضمن النطاق المثالي")
        }

        val aiJson = buildCompactAiSummaryJson(
            input = input,
            status = status,
            reasons = reasons
        )

        return TripHealthEvaluation(
            status = status,
            reasonsArabic = reasons,
            aiSummaryJson = aiJson
        )
    }

    private fun buildCompactAiSummaryJson(
        input: TripHealthInput,
        status: TripHealthStatus,
        reasons: List<String>
    ): String {
        val root = JSONObject().apply {
            put("ver", 1)
            put("dur_s", input.durationSeconds)
            put("dist_km", round2(input.distanceKm))
            put("idle_s", input.idleSeconds)
            put("fuel_l", round2(input.totalFuelLiters))
            put("eff_kml", round1(input.avgFuelEconomyKmPerL))

            put("regimes", JSONObject().apply {
                put("idle", regimeJson(input.idleStats, includeSpeed = false))
                put("cruise", regimeJson(input.cruiseStats, includeSpeed = true))
                put("high_load", regimeJson(input.highLoadStats, includeSpeed = true))
            })

            put("peaks", JSONObject().apply {
                put("coolant_c", input.maxCoolantC)
                put("iat_c", input.maxIatC)
                put("rpm", input.maxRpm)
                put("spd_kmh", input.maxSpeedKmh)
                put("maf_gs", round1(input.maxMafGs))
                put("stft_abs", round1(input.maxAbsStft))
                put("ltft_abs", round1(input.maxAbsLtft))
                val reportedBattMin = when {
                    input.minRunningBatteryVoltage > 4.0f -> input.minRunningBatteryVoltage
                    input.minCrankingBatteryVoltage <= 4.0f && input.minBatteryVoltage > 0f -> input.minBatteryVoltage
                    else -> 0f
                }
                if (reportedBattMin > 0f) {
                    put("batt_min_v", round1(reportedBattMin))
                }
                if (input.minRunningBatteryVoltage > 4.0f) {
                    put("batt_running_min_v", round1(input.minRunningBatteryVoltage))
                }
                if (input.minCrankingBatteryVoltage > 4.0f) {
                    put("batt_cranking_min_v", round1(input.minCrankingBatteryVoltage))
                }
            })

            input.timelineAnalysis?.let { timeline ->
                put(
                    "events",
                    TripTimelineAnalyzer.buildCompactEventsSummaryJson(
                        analysis = timeline,
                        batteryLowThresholdV = input.batteryLowThresholdV
                    )
                )
            }

            put("dtcs", JSONArray().apply {
                input.dtcCodes.take(8).forEach { put(it) }
            })

            put("guard", JSONObject().apply {
                put("status", status.name)
                put("flags", JSONArray().apply {
                    reasons.take(5).forEach { put(it) }
                })
            })
        }

        val raw = root.toString()
        if (raw.toByteArray(Charsets.UTF_8).size <= MAX_AI_SUMMARY_BYTES) {
            return raw
        }

        // Trim verbose reason flags and curve events if unusually long while keeping schema intact.
        root.put("guard", JSONObject().apply {
            put("status", status.name)
            put("flags", JSONArray().apply {
                reasons.take(2).forEach { put(it.take(80)) }
            })
        })
        val trimmed = root.toString()
        if (trimmed.toByteArray(Charsets.UTF_8).size <= MAX_AI_SUMMARY_BYTES) {
            return trimmed
        }
        root.optJSONObject("events")?.remove("idle_rpm_instability")
        return root.toString()
    }

    private fun regimeJson(stats: RegimeStatsSummary, includeSpeed: Boolean): JSONObject =
        JSONObject().apply {
            put("n", stats.sampleCount)
            if (stats.sampleCount > 0) {
                if (includeSpeed) put("spd", round1(stats.avgSpeedKmh))
                put("rpm", stats.avgRpm.roundToInt())
                put("rpm_std", round1(stats.rpmStdDev))
                put("stft", round1(stats.avgStft))
                put("ltft", round1(stats.avgLtft))
                put("maf", round1(stats.avgMafGs))
                put("load", round1(stats.avgEngineLoad))
                put("ect", round1(stats.avgCoolantC))
                put("iat", round1(stats.avgIatC))
            }
        }

    private fun round1(v: Float): Double = (v * 10.0).roundToInt() / 10.0
    private fun round2(v: Float): Double = (v * 100.0).roundToInt() / 100.0
    private fun formatSigned(v: Float): String {
        val sign = if (v > 0.04f) "+" else if (v < -0.04f) "-" else ""
        return String.format(Locale.US, "%s%.1f", sign, abs(v))
    }
}

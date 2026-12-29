package com.hussain.carmind.domain.trip

import com.hussain.carmind.domain.model.VehicleTelemetry
import com.hussain.carmind.domain.obd.CustomPidDefinition
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Snapshot of the exact moment coolant temperature reached its trip maximum.
 */
data class PeakCoolantEvent(
    val timestampMs: Long,
    val coolantC: Int,
    val speedKmh: Int,
    val rpm: Int,
    val engineLoad: Float,
    val throttlePos: Float,
    val batteryVoltage: Float,
    val stft: Float,
    val ltft: Float,
    val intakeAirTempC: Int,
    val transmissionTempC: Float?
)

/**
 * Lowest battery voltage reading captured in a specific engine operating state.
 */
data class BatteryVoltageEvent(
    val timestampMs: Long,
    val voltage: Float,
    val rpm: Int,
    val speedKmh: Int,
    val isEngineRunning: Boolean
)

/**
 * Separates running (`RPM > 500`) vs engine-off/cranking (`RPM <= 500`) battery voltage dips
 * so normal starter cranking draw is never confused with a charging-system failure.
 */
data class BatteryVoltageTimeline(
    val lowestRunning: BatteryVoltageEvent?,
    val lowestCrankingOrOff: BatteryVoltageEvent?
) {
    fun isLowVoltageOnlyWhileCrankingOrOff(thresholdV: Float = 12.2f): Boolean =
        lowestCrankingOrOff != null &&
            lowestCrankingOrOff.voltage < thresholdV &&
            (lowestRunning == null || lowestRunning.voltage >= thresholdV)
}

/**
 * Snapshot of the worst absolute STFT or LTFT fuel trim reading in a trip.
 */
data class FuelTrimEvent(
    val timestampMs: Long,
    val valuePercent: Float,
    val companionTrimPercent: Float,
    val speedKmh: Int,
    val rpm: Int,
    val coolantC: Int,
    val engineLoad: Float
)

/**
 * Detected idle RPM instability segment while the vehicle was stopped (`speed == 0`, `RPM > 300`).
 */
data class IdleInstabilityEvent(
    val startTimestampMs: Long,
    val endTimestampMs: Long,
    val peakTimestampMs: Long,
    val minRpm: Int,
    val maxRpm: Int,
    val avgRpm: Int,
    val swingPlusMinusRpm: Int,
    val coolantC: Int,
    val stft: Float,
    val ltft: Float
)

/**
 * Snapshot of peak transmission fluid temperature (TFT / ATF) when supported by a Custom PID.
 */
data class PeakTftEvent(
    val timestampMs: Long,
    val tftC: Float,
    val speedKmh: Int,
    val rpm: Int,
    val coolantC: Int
)

/**
 * Complete pure-Kotlin timeline analysis of a trip's recorded telemetry samples.
 */
data class TripTimelineAnalysis(
    val sampleCount: Int,
    val hasBatteryVoltage: Boolean,
    val hasIntakeAirTemp: Boolean,
    val hasThrottlePos: Boolean,
    val hasTransmissionTemp: Boolean,
    val peakCoolant: PeakCoolantEvent?,
    val batteryVoltage: BatteryVoltageTimeline,
    val worstStft: FuelTrimEvent?,
    val worstLtft: FuelTrimEvent?,
    val peakTft: PeakTftEvent?,
    val idleInstabilityEvents: List<IdleInstabilityEvent>,
    val sampledCurve: List<TripSample>
)

/**
 * Pure Kotlin analyzer, smart downsampler, Arabic report formatter, CSV builder, and
 * AI timeline context serializer for trip time-series telemetry.
 */
object TripTimelineAnalyzer {

    const val RUNNING_RPM_THRESHOLD = 500
    private const val IDLE_MIN_RPM = 500
    private const val IDLE_MAX_RPM = 1_500
    private const val IDLE_MAX_THROTTLE_POS = 5f
    private const val IDLE_SEGMENT_MAX_GAP_MS = 20_000L
    private const val IDLE_MIN_SEGMENT_SAMPLES = 3
    private const val IDLE_WINDOW_SIZE = 6
    private const val IDLE_MIN_SWING_RANGE_RPM = 160
    private const val IDLE_MIN_STEP_DELTA_RPM = 120
    private const val MAX_IDLE_INSTABILITY_EVENTS = 5
    private const val MAX_CRITICAL_PINNED_TIMESTAMPS = 6
    private const val VALID_BATTERY_MIN_V = 4.0f
    private const val VALID_BATTERY_MAX_V = 20.0f
    private const val VALID_TFT_MIN_C = -40f
    private const val VALID_TFT_MAX_C = 220f

    /**
     * Resolves enabled [CustomPidDefinition] sensor IDs corresponding to transmission fluid
     * temperature (TFT / ATF) so trip recording can automatically persist TFT when supported.
     */
    fun resolveTftSensorIds(pids: List<CustomPidDefinition>): Set<String> {
        val ids = LinkedHashSet<String>()
        for (pid in pids) {
            if (!pid.enabled) continue
            val normCmd = pid.normalizedCommandHex
            val normHeader = pid.normalizedHeader.orEmpty()
            val nameLower = pid.name.lowercase(Locale.US)
            val unitLower = pid.unit.trim().lowercase(Locale.US)

            val matchesKnownCommand = normCmd == "221E1C" ||
                (normCmd == "2101" && (normHeader == "7E0" || normHeader == "7E1"))

            val hasDirectKeyword = nameLower.contains("tft") || nameLower.contains("atf")
            val hasTransKeyword = nameLower.contains("trans") ||
                nameLower.contains("قير") ||
                nameLower.contains("جير") ||
                nameLower.contains("ناقل")
            val hasTempIndicator = nameLower.contains("حرارة") ||
                nameLower.contains("زيت") ||
                nameLower.contains("temp") ||
                unitLower.contains("°") ||
                unitLower == "c" ||
                unitLower == "f" ||
                unitLower.isEmpty()

            if (matchesKnownCommand || hasDirectKeyword || (hasTransKeyword && hasTempIndicator)) {
                ids.add(pid.sensorId)
            }
        }
        return ids
    }

    /**
     * Extracts TFT (°C) from [telemetry.customPidValues] using resolved [tftSensorIds]
     * or a case-insensitive `"tft"` key fallback.
     */
    fun extractTftFromTelemetry(
        telemetry: VehicleTelemetry,
        tftSensorIds: Set<String>
    ): Float? {
        val values = telemetry.customPidValues
        if (values.isEmpty()) return null

        for (sensorId in tftSensorIds) {
            val candidate = values[sensorId]
            if (candidate != null && candidate.isFinite() && candidate in VALID_TFT_MIN_C..VALID_TFT_MAX_C) {
                return candidate
            }
        }

        for ((key, candidate) in values) {
            if (key.contains("tft", ignoreCase = true) &&
                candidate.isFinite() &&
                candidate in VALID_TFT_MIN_C..VALID_TFT_MAX_C
            ) {
                return candidate
            }
        }
        return null
    }

    /**
     * Computes critical timeline events and a smartly downsampled readable curve
     * from raw recorded [TripSample] points.
     */
    fun analyze(
        samples: List<TripSample>,
        targetCurveRows: Int = 25,
        maxCurveRows: Int = 30
    ): TripTimelineAnalysis {
        if (samples.isEmpty()) {
            return TripTimelineAnalysis(
                sampleCount = 0,
                hasBatteryVoltage = false,
                hasIntakeAirTemp = false,
                hasThrottlePos = false,
                hasTransmissionTemp = false,
                peakCoolant = null,
                batteryVoltage = BatteryVoltageTimeline(null, null),
                worstStft = null,
                worstLtft = null,
                peakTft = null,
                idleInstabilityEvents = emptyList(),
                sampledCurve = emptyList()
            )
        }

        val sorted = samples.sortedBy { it.timestampMs }
        val hasBatteryVoltage = sorted.any { isValidBatteryVoltage(it.batteryVoltage) }
        val hasIntakeAirTemp = sorted.any { it.intakeAirTempC != 0 }
        val hasThrottlePos = sorted.any { it.throttlePos > 0f }
        val hasTransmissionTemp = sorted.any { it.transmissionTempC != null }

        val peakCoolantSample = sorted
            .filter { it.coolantC > -35 }
            .maxWithOrNull(
                compareBy<TripSample> { it.coolantC }
                    .thenBy { it.engineLoad }
                    .thenByDescending { -it.timestampMs }
            )
        val peakCoolant = peakCoolantSample?.let {
            PeakCoolantEvent(
                timestampMs = it.timestampMs,
                coolantC = it.coolantC,
                speedKmh = it.speedKmh,
                rpm = it.rpm,
                engineLoad = it.engineLoad,
                throttlePos = it.throttlePos,
                batteryVoltage = it.batteryVoltage,
                stft = it.stft,
                ltft = it.ltft,
                intakeAirTempC = it.intakeAirTempC,
                transmissionTempC = it.transmissionTempC
            )
        }

        val lowestRunningSample = sorted
            .filter { isValidBatteryVoltage(it.batteryVoltage) && it.rpm > RUNNING_RPM_THRESHOLD }
            .minWithOrNull(
                compareBy<TripSample> { it.batteryVoltage }
                    .thenBy { it.timestampMs }
            )
        val lowestCrankingSample = sorted
            .filter { isValidBatteryVoltage(it.batteryVoltage) && it.rpm <= RUNNING_RPM_THRESHOLD }
            .minWithOrNull(
                compareBy<TripSample> { it.batteryVoltage }
                    .thenBy { it.timestampMs }
            )
        val batteryTimeline = BatteryVoltageTimeline(
            lowestRunning = lowestRunningSample?.let {
                BatteryVoltageEvent(
                    timestampMs = it.timestampMs,
                    voltage = it.batteryVoltage,
                    rpm = it.rpm,
                    speedKmh = it.speedKmh,
                    isEngineRunning = true
                )
            },
            lowestCrankingOrOff = lowestCrankingSample?.let {
                BatteryVoltageEvent(
                    timestampMs = it.timestampMs,
                    voltage = it.batteryVoltage,
                    rpm = it.rpm,
                    speedKmh = it.speedKmh,
                    isEngineRunning = false
                )
            }
        )

        val worstStftSample = sorted.maxWithOrNull(
            compareBy<TripSample> { abs(it.stft) }
                .thenByDescending { -it.timestampMs }
        )
        val worstStft = worstStftSample?.let {
            FuelTrimEvent(
                timestampMs = it.timestampMs,
                valuePercent = it.stft,
                companionTrimPercent = it.ltft,
                speedKmh = it.speedKmh,
                rpm = it.rpm,
                coolantC = it.coolantC,
                engineLoad = it.engineLoad
            )
        }

        val worstLtftSample = sorted.maxWithOrNull(
            compareBy<TripSample> { abs(it.ltft) }
                .thenByDescending { -it.timestampMs }
        )
        val worstLtft = worstLtftSample?.let {
            FuelTrimEvent(
                timestampMs = it.timestampMs,
                valuePercent = it.ltft,
                companionTrimPercent = it.stft,
                speedKmh = it.speedKmh,
                rpm = it.rpm,
                coolantC = it.coolantC,
                engineLoad = it.engineLoad
            )
        }

        val peakTftPair = sorted
            .mapNotNull { s -> s.transmissionTempC?.let { s to it } }
            .maxWithOrNull(
                compareBy<Pair<TripSample, Float>> { it.second }
                    .thenByDescending { -it.first.timestampMs }
            )
        val peakTft = peakTftPair?.let { (sample, tftValue) ->
            PeakTftEvent(
                timestampMs = sample.timestampMs,
                tftC = tftValue,
                speedKmh = sample.speedKmh,
                rpm = sample.rpm,
                coolantC = sample.coolantC
            )
        }

        val idleEvents = detectIdleInstabilityEvents(sorted, hasThrottlePos)

        val pinned = LinkedHashSet<Long>(MAX_CRITICAL_PINNED_TIMESTAMPS)
        peakCoolant?.timestampMs?.let { pinned.add(it) }
        batteryTimeline.lowestRunning?.timestampMs?.let { pinned.add(it) }
        batteryTimeline.lowestCrankingOrOff?.timestampMs?.let { pinned.add(it) }
        worstStft?.timestampMs?.let { pinned.add(it) }
        worstLtft?.timestampMs?.let { pinned.add(it) }
        peakTft?.timestampMs?.let { pinned.add(it) }

        val curve = downsampleSamples(
            samples = sorted,
            targetRows = targetCurveRows,
            maxRows = maxCurveRows,
            pinnedTimestamps = pinned
        )

        return TripTimelineAnalysis(
            sampleCount = sorted.size,
            hasBatteryVoltage = hasBatteryVoltage,
            hasIntakeAirTemp = hasIntakeAirTemp,
            hasThrottlePos = hasThrottlePos,
            hasTransmissionTemp = hasTransmissionTemp,
            peakCoolant = peakCoolant,
            batteryVoltage = batteryTimeline,
            worstStft = worstStft,
            worstLtft = worstLtft,
            peakTft = peakTft,
            idleInstabilityEvents = idleEvents,
            sampledCurve = curve
        )
    }

    /**
     * Smartly downsamples a trip's time-series samples to ~[targetRows] (never exceeding [maxRows]),
     * guaranteeing start/end samples and critical anomaly [pinnedTimestamps] are preserved in order.
     */
    fun downsampleSamples(
        samples: List<TripSample>,
        targetRows: Int = 25,
        maxRows: Int = 30,
        pinnedTimestamps: Set<Long> = emptySet()
    ): List<TripSample> {
        if (samples.isEmpty()) return emptyList()
        val sorted = samples.sortedBy { it.timestampMs }
        val safeTarget = targetRows.coerceAtLeast(2)
        val safeMax = maxRows.coerceAtLeast(safeTarget)
        if (sorted.size <= safeTarget) return sorted

        val pinnedIndices = LinkedHashSet<Int>()
        pinnedIndices.add(0)
        pinnedIndices.add(sorted.lastIndex)

        if (pinnedTimestamps.isNotEmpty()) {
            val cappedPins = pinnedTimestamps.take(MAX_CRITICAL_PINNED_TIMESTAMPS)
            for (pinTs in cappedPins) {
                val matchIdx = findClosestIndexByTimestamp(sorted, pinTs)
                if (matchIdx in sorted.indices) {
                    pinnedIndices.add(matchIdx)
                }
            }
        }

        val selectedIndices = LinkedHashSet<Int>(pinnedIndices)
        val startMs = sorted.first().timestampMs
        val endMs = sorted.last().timestampMs
        val spanMs = endMs - startMs

        if (spanMs > 0L) {
            val stepCount = (safeTarget - 1).coerceAtLeast(1)
            for (slot in 1 until stepCount) {
                val targetTs = startMs + ((spanMs * slot.toLong()) / stepCount.toLong())
                val idx = findClosestIndexByTimestamp(sorted, targetTs)
                selectedIndices.add(idx)
            }
        } else {
            val stepCount = (safeTarget - 1).coerceAtLeast(1)
            for (slot in 1 until stepCount) {
                val idx = ((sorted.lastIndex.toLong() * slot.toLong()) / stepCount.toLong()).toInt()
                    .coerceIn(0, sorted.lastIndex)
                selectedIndices.add(idx)
            }
        }

        val ordered = selectedIndices.sorted().toMutableList()

        // Gap-resilient fill pass: guarantee ~safeTarget rows even when the trip contains a large time gap
        while (ordered.size < safeTarget && ordered.size < sorted.size) {
            var bestPos = -1
            var bestIndexGap = 1
            var bestTimeGap = -1L
            for (pos in 0 until ordered.lastIndex) {
                val leftIdx = ordered[pos]
                val rightIdx = ordered[pos + 1]
                val indexGap = rightIdx - leftIdx
                if (indexGap <= 1) continue
                val timeGap = (sorted[rightIdx].timestampMs - sorted[leftIdx].timestampMs).coerceAtLeast(0L)
                if (indexGap > bestIndexGap || (indexGap == bestIndexGap && timeGap > bestTimeGap)) {
                    bestIndexGap = indexGap
                    bestTimeGap = timeGap
                    bestPos = pos
                }
            }
            if (bestPos < 0) break
            val midIdx = (ordered[bestPos] + ordered[bestPos + 1]) / 2
            ordered.add(bestPos + 1, midIdx)
        }

        while (ordered.size > safeMax) {
            var dropPos = -1
            var smallestGap = Long.MAX_VALUE
            for (pos in 1 until ordered.lastIndex) {
                val idx = ordered[pos]
                if (idx in pinnedIndices) continue
                val prevTs = sorted[ordered[pos - 1]].timestampMs
                val nextTs = sorted[ordered[pos + 1]].timestampMs
                val gap = (nextTs - prevTs).coerceAtLeast(0L)
                if (gap < smallestGap) {
                    smallestGap = gap
                    dropPos = pos
                }
            }
            if (dropPos < 0) {
                // Fallback if pinned indices alone exceed safeMax (should not happen with cap=6)
                ordered.removeAt(ordered.lastIndex - 1)
            } else {
                ordered.removeAt(dropPos)
            }
        }

        return ordered.map { sorted[it] }
    }

    /**
     * Renders the Arabic critical events timeline and sampled time-series table for text/share reports.
     */
    fun formatTimelineTextSection(
        analysis: TripTimelineAnalysis,
        batteryLowThresholdV: Float = 12.2f,
        timeZone: TimeZone = TimeZone.getDefault()
    ): String = buildString {
        appendLine("─────────────────")
        appendLine("⏱ أحداث الذروة والمنحنى الزمني:")

        analysis.peakCoolant?.let { peak ->
            val details = buildList {
                add("السرعة ${peak.speedKmh} km/h")
                add("RPM ${peak.rpm}")
                add("الحمل ${formatDecimal(peak.engineLoad, 0)}%")
                if (peak.throttlePos > 0f) {
                    add("الدعسة ${formatDecimal(peak.throttlePos, 0)}%")
                }
                if (isValidBatteryVoltage(peak.batteryVoltage)) {
                    add("الجهد ${formatDecimal(peak.batteryVoltage, 1)}V")
                }
                add("STFT ${formatSigned(peak.stft)}% / LTFT ${formatSigned(peak.ltft)}%")
                if (peak.intakeAirTempC != 0) {
                    add("السحب ${peak.intakeAirTempC}°C")
                }
                peak.transmissionTempC?.let { tft ->
                    add("القير ${formatDecimal(tft, 0)}°C")
                }
            }.joinToString(" | ")
            appendLine("• أقصى حرارة تبريد: ${peak.coolantC}°C عند ${formatTime(peak.timestampMs, timeZone)} ($details)")
        }

        val batt = analysis.batteryVoltage
        if (batt.lowestRunning != null || batt.lowestCrankingOrOff != null) {
            appendLine("• أدنى جهد بطارية:")
            batt.lowestRunning?.let { runEv ->
                appendLine(
                    "  - أثناء عمل المحرك (RPM > 500): ${formatDecimal(runEv.voltage, 1)}V عند " +
                        "${formatTime(runEv.timestampMs, timeZone)} (RPM ${runEv.rpm} | السرعة ${runEv.speedKmh} km/h)"
                )
            }
            batt.lowestCrankingOrOff?.let { crankEv ->
                appendLine(
                    "  - أثناء التوقف / سلف التشغيل (RPM ≤ 500): ${formatDecimal(crankEv.voltage, 1)}V عند " +
                        "${formatTime(crankEv.timestampMs, timeZone)} (RPM ${crankEv.rpm})"
                )
            }
            if (batt.isLowVoltageOnlyWhileCrankingOrOff(batteryLowThresholdV)) {
                appendLine("  ✓ ملاحظة: هبوط تشغيل سلف طبيعي — جهد التشغيل أثناء القيادة سليم.")
            }
        }

        analysis.worstStft?.let { ev ->
            appendLine(
                "• أسوأ STFT: ${formatSigned(ev.valuePercent)}% عند ${formatTime(ev.timestampMs, timeZone)} " +
                    "(السرعة ${ev.speedKmh} km/h | RPM ${ev.rpm} | الحرارة ${ev.coolantC}°C)"
            )
        }

        analysis.worstLtft?.let { ev ->
            appendLine(
                "• أسوأ LTFT: ${formatSigned(ev.valuePercent)}% عند ${formatTime(ev.timestampMs, timeZone)} " +
                    "(السرعة ${ev.speedKmh} km/h | RPM ${ev.rpm} | الحرارة ${ev.coolantC}°C)"
            )
        }

        analysis.peakTft?.let { tft ->
            appendLine(
                "• أقصى حرارة قير (TFT): ${formatDecimal(tft.tftC, 0)}°C عند ${formatTime(tft.timestampMs, timeZone)} " +
                    "(السرعة ${tft.speedKmh} km/h | RPM ${tft.rpm} | التبريد ${tft.coolantC}°C)"
            )
        }

        if (analysis.idleInstabilityEvents.isNotEmpty()) {
            appendLine("• تذبذب دوران الخمول (speed == 0):")
            analysis.idleInstabilityEvents.forEach { ev ->
                val timeLabel = if (ev.startTimestampMs == ev.endTimestampMs) {
                    formatTime(ev.peakTimestampMs, timeZone)
                } else {
                    "${formatTime(ev.startTimestampMs, timeZone)}–${formatTime(ev.endTimestampMs, timeZone)}"
                }
                appendLine(
                    "  - [$timeLabel] ±${ev.swingPlusMinusRpm} RPM (${ev.minRpm}–${ev.maxRpm} RPM) | " +
                        "الحرارة ${ev.coolantC}°C | STFT ${formatSigned(ev.stft)}% / LTFT ${formatSigned(ev.ltft)}%"
                )
            }
        } else if (analysis.sampledCurve.any { isGenuineIdleSample(it, analysis.hasThrottlePos) }) {
            appendLine("• تذبذب دوران الخمول (speed == 0): لا يوجد تذبذب ملحوظ في دوران الخمول.")
        }

        if (analysis.sampledCurve.isNotEmpty()) {
            appendLine()
            appendLine("📈 جدول المنحنى الزمني المختصر (${analysis.sampledCurve.size} نقطة من أصل ${analysis.sampleCount} عينة):")
            val header = if (analysis.hasTransmissionTemp) {
                "الوقت | السرعة | RPM | حرارة التبريد | هواء السحب | الجهد | STFT | LTFT | القير"
            } else {
                "الوقت | السرعة | RPM | حرارة التبريد | هواء السحب | الجهد | STFT | LTFT"
            }
            appendLine(header)
            for (s in analysis.sampledCurve) {
                val iatStr = if (analysis.hasIntakeAirTemp || s.intakeAirTempC != 0) {
                    "${s.intakeAirTempC}°C"
                } else {
                    "--"
                }
                val voltStr = if (isValidBatteryVoltage(s.batteryVoltage)) {
                    "${formatDecimal(s.batteryVoltage, 1)}V"
                } else {
                    "--"
                }
                val rowBase = "${formatTime(s.timestampMs, timeZone)} | ${s.speedKmh} km/h | ${s.rpm} | " +
                    "${s.coolantC}°C | $iatStr | $voltStr | ${formatSigned(s.stft)}% | ${formatSigned(s.ltft)}%"
                if (analysis.hasTransmissionTemp) {
                    val tftStr = s.transmissionTempC?.let { "${formatDecimal(it, 0)}°C" } ?: "--"
                    appendLine("$rowBase | $tftStr")
                } else {
                    appendLine(rowBase)
                }
            }
        }
    }.trimEnd()

    /**
     * Generates a full raw CSV containing EVERY recorded [TripSample] with timestamps
     * formatted in `Locale.US` for Excel and external AI analysis tools.
     */
    fun buildFullCsv(
        trip: TripRecord,
        samples: List<TripSample>,
        timeZone: TimeZone = TimeZone.getDefault()
    ): String = buildString {
        appendLine(
            "timestamp_ms,time_local,elapsed_s,speed_kmh,rpm,coolant_c,intake_air_temp_c," +
                "battery_v,throttle_pct,engine_load_pct,stft_pct,ltft_pct,maf_gs,fuel_economy_kml,tft_c"
        )
        val sorted = samples.sortedBy { it.timestampMs }
        val baseStartMs = if (trip.startTimeMs > 0L) trip.startTimeMs else (sorted.firstOrNull()?.timestampMs ?: 0L)
        val localFmt = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).apply {
            this.timeZone = timeZone
        }
        for (s in sorted) {
            val elapsedS = ((s.timestampMs - baseStartMs).coerceAtLeast(0L) / 1000.0)
            val timeLocal = localFmt.format(Date(s.timestampMs))
            val battStr = if (isValidBatteryVoltage(s.batteryVoltage)) formatDecimal(s.batteryVoltage, 2) else ""
            val iatStr = if (s.intakeAirTempC != 0) s.intakeAirTempC.toString() else ""
            val tftStr = s.transmissionTempC?.let { formatDecimal(it, 1) }.orEmpty()
            append(s.timestampMs).append(',')
                .append(timeLocal).append(',')
                .append(formatDecimal(elapsedS.toFloat(), 1)).append(',')
                .append(s.speedKmh).append(',')
                .append(s.rpm).append(',')
                .append(s.coolantC).append(',')
                .append(iatStr).append(',')
                .append(battStr).append(',')
                .append(formatDecimal(s.throttlePos, 1)).append(',')
                .append(formatDecimal(s.engineLoad, 1)).append(',')
                .append(formatDecimal(s.stft, 1)).append(',')
                .append(formatDecimal(s.ltft, 1)).append(',')
                .append(formatDecimal(s.mafGs, 2)).append(',')
                .append(formatDecimal(s.fuelEconomyKmPerL, 1)).append(',')
                .appendLine(tftStr)
        }
    }

    /**
     * Builds the structured JSON timeline payload injected into CarMind AI trip analysis prompts.
     */
    fun buildAiTimelineJson(
        analysis: TripTimelineAnalysis,
        batteryLowThresholdV: Float = 12.2f,
        timeZone: TimeZone = TimeZone.getDefault()
    ): JSONObject = JSONObject().apply {
        put("sample_count", analysis.sampleCount)
        put(
            "critical_events",
            buildCompactEventsSummaryJson(
                analysis = analysis,
                batteryLowThresholdV = batteryLowThresholdV,
                timeZone = timeZone
            )
        )
        put("sampled_curve", JSONArray().apply {
            for (s in analysis.sampledCurve) {
                put(JSONObject().apply {
                    put("t", formatTime(s.timestampMs, timeZone))
                    put("spd", s.speedKmh)
                    put("rpm", s.rpm)
                    put("ect", s.coolantC)
                    if (analysis.hasIntakeAirTemp || s.intakeAirTempC != 0) {
                        put("iat", s.intakeAirTempC)
                    }
                    if (isValidBatteryVoltage(s.batteryVoltage)) {
                        put("v", round1(s.batteryVoltage))
                    }
                    put("stft", round1(s.stft))
                    put("ltft", round1(s.ltft))
                    s.transmissionTempC?.let { put("tft", round1(it)) }
                })
            }
        })
    }

    /**
     * Builds a compact critical-events summary JSON suitable for embedding inside
     * [TripRecord.aiSummaryJson] so timeline anomalies survive 30-day raw sample pruning.
     */
    fun buildCompactEventsSummaryJson(
        analysis: TripTimelineAnalysis,
        batteryLowThresholdV: Float = 12.2f,
        timeZone: TimeZone = TimeZone.getDefault()
    ): JSONObject = JSONObject().apply {
        analysis.peakCoolant?.let { peak ->
            put("peak_coolant", JSONObject().apply {
                put("t", formatTime(peak.timestampMs, timeZone))
                put("c", peak.coolantC)
                put("spd", peak.speedKmh)
                put("rpm", peak.rpm)
                put("load", round1(peak.engineLoad))
                if (peak.throttlePos > 0f) put("tps", round1(peak.throttlePos))
                if (isValidBatteryVoltage(peak.batteryVoltage)) put("v", round1(peak.batteryVoltage))
                put("stft", round1(peak.stft))
                put("ltft", round1(peak.ltft))
                if (peak.intakeAirTempC != 0) put("iat", peak.intakeAirTempC)
                peak.transmissionTempC?.let { put("tft", round1(it)) }
            })
        }

        val batt = analysis.batteryVoltage
        if (batt.lowestRunning != null || batt.lowestCrankingOrOff != null) {
            val onlyCranking = batt.isLowVoltageOnlyWhileCrankingOrOff(batteryLowThresholdV)
            put("battery_voltage", JSONObject().apply {
                batt.lowestRunning?.let { runEv ->
                    put("lowest_running_rpm_gt_500", JSONObject().apply {
                        put("t", formatTime(runEv.timestampMs, timeZone))
                        put("v", round1(runEv.voltage))
                        put("rpm", runEv.rpm)
                        put("spd", runEv.speedKmh)
                    })
                }
                batt.lowestCrankingOrOff?.let { crankEv ->
                    put("lowest_cranking_or_off_rpm_lte_500", JSONObject().apply {
                        put("t", formatTime(crankEv.timestampMs, timeZone))
                        put("v", round1(crankEv.voltage))
                        put("rpm", crankEv.rpm)
                    })
                }
                put("low_voltage_only_during_cranking_or_off", onlyCranking)
                if (onlyCranking) {
                    put("assessment_hint", "normal_starter_cranking_drop_not_alternator_or_driving_fault")
                }
            })
        }

        analysis.worstStft?.let { ev ->
            put("worst_stft", JSONObject().apply {
                put("t", formatTime(ev.timestampMs, timeZone))
                put("pct", round1(ev.valuePercent))
                put("spd", ev.speedKmh)
                put("rpm", ev.rpm)
                put("ect", ev.coolantC)
            })
        }

        analysis.worstLtft?.let { ev ->
            put("worst_ltft", JSONObject().apply {
                put("t", formatTime(ev.timestampMs, timeZone))
                put("pct", round1(ev.valuePercent))
                put("spd", ev.speedKmh)
                put("rpm", ev.rpm)
                put("ect", ev.coolantC)
            })
        }

        analysis.peakTft?.let { tft ->
            put("peak_tft", JSONObject().apply {
                put("t", formatTime(tft.timestampMs, timeZone))
                put("c", round1(tft.tftC))
                put("spd", tft.speedKmh)
                put("rpm", tft.rpm)
                put("ect", tft.coolantC)
            })
        }

        if (analysis.idleInstabilityEvents.isNotEmpty()) {
            put("idle_rpm_instability", JSONArray().apply {
                analysis.idleInstabilityEvents.forEach { ev ->
                    put(JSONObject().apply {
                        put("start_t", formatTime(ev.startTimestampMs, timeZone))
                        put("end_t", formatTime(ev.endTimestampMs, timeZone))
                        put("peak_t", formatTime(ev.peakTimestampMs, timeZone))
                        put("min_rpm", ev.minRpm)
                        put("max_rpm", ev.maxRpm)
                        put("swing_pm_rpm", ev.swingPlusMinusRpm)
                        put("ect", ev.coolantC)
                    })
                }
            })
        }
    }

    /**
     * Renders any compact `events` object saved inside [TripRecord.aiSummaryJson] when raw
     * 3-second samples are unavailable (e.g. archived trips older than 30 days).
     */
    fun formatCompactEventsFallbackArabic(aiSummaryJson: String): String? {
        if (aiSummaryJson.isBlank()) return null
        val events = runCatching {
            JSONObject(aiSummaryJson).optJSONObject("events")
        }.getOrNull() ?: return null

        val lines = ArrayList<String>()
        events.optJSONObject("peak_coolant")?.let { obj ->
            lines.add(
                "• أقصى حرارة تبريد: ${obj.optInt("c")}°C عند ${obj.optString("t")} " +
                    "(السرعة ${obj.optInt("spd")} km/h | RPM ${obj.optInt("rpm")} | الحمل ${obj.optDouble("load")}%)"
            )
        }
        events.optJSONObject("battery_voltage")?.let { batt ->
            batt.optJSONObject("lowest_running_rpm_gt_500")?.let { r ->
                lines.add("• أدنى جهد أثناء عمل المحرك (RPM > 500): ${r.optDouble("v")}V عند ${r.optString("t")} (RPM ${r.optInt("rpm")})")
            }
            batt.optJSONObject("lowest_cranking_or_off_rpm_lte_500")?.let { c ->
                lines.add("• أدنى جهد أثناء التوقف / سلف التشغيل (RPM ≤ 500): ${c.optDouble("v")}V عند ${c.optString("t")}")
            }
            if (batt.optBoolean("low_voltage_only_during_cranking_or_off", false)) {
                lines.add("  ✓ ملاحظة: هبوط تشغيل سلف طبيعي — جهد التشغيل أثناء القيادة سليم.")
            }
        }
        events.optJSONObject("worst_stft")?.let { s ->
            lines.add("• أسوأ STFT: ${formatSigned(s.optDouble("pct").toFloat())}% عند ${s.optString("t")} (السرعة ${s.optInt("spd")} km/h | RPM ${s.optInt("rpm")})")
        }
        events.optJSONObject("worst_ltft")?.let { l ->
            lines.add("• أسوأ LTFT: ${formatSigned(l.optDouble("pct").toFloat())}% عند ${l.optString("t")} (السرعة ${l.optInt("spd")} km/h | RPM ${l.optInt("rpm")})")
        }
        events.optJSONObject("peak_tft")?.let { t ->
            lines.add("• أقصى حرارة قير (TFT): ${t.optDouble("c").roundToInt()}°C عند ${t.optString("t")}")
        }
        events.optJSONArray("idle_rpm_instability")?.let { arr ->
            for (i in 0 until arr.length()) {
                val ev = arr.optJSONObject(i) ?: continue
                lines.add("• تذبذب خمول [${ev.optString("start_t")}–${ev.optString("end_t")}]: ±${ev.optInt("swing_pm_rpm")} RPM (${ev.optInt("min_rpm")}–${ev.optInt("max_rpm")} RPM)")
            }
        }

        if (lines.isEmpty()) return null
        return buildString {
            appendLine("─────────────────")
            appendLine("⏱ ملخص أحداث الذروة المحفوظة:")
            lines.forEach { appendLine(it) }
        }.trimEnd()
    }

    private fun isGenuineIdleSample(sample: TripSample, hasThrottleData: Boolean): Boolean =
        sample.speedKmh == 0 &&
            sample.rpm in IDLE_MIN_RPM..IDLE_MAX_RPM &&
            (!hasThrottleData || sample.throttlePos < IDLE_MAX_THROTTLE_POS)

    private fun detectIdleInstabilityEvents(
        sorted: List<TripSample>,
        hasThrottleData: Boolean
    ): List<IdleInstabilityEvent> {
        val segments = ArrayList<List<TripSample>>()
        var current = ArrayList<TripSample>()

        for (sample in sorted) {
            val isIdle = isGenuineIdleSample(sample, hasThrottleData)
            if (!isIdle) {
                if (current.size >= IDLE_MIN_SEGMENT_SAMPLES) {
                    segments.add(current)
                }
                current = ArrayList()
                continue
            }

            val prev = current.lastOrNull()
            if (prev != null && (sample.timestampMs - prev.timestampMs) > IDLE_SEGMENT_MAX_GAP_MS) {
                if (current.size >= IDLE_MIN_SEGMENT_SAMPLES) {
                    segments.add(current)
                }
                current = ArrayList()
            }
            current.add(sample)
        }
        if (current.size >= IDLE_MIN_SEGMENT_SAMPLES) {
            segments.add(current)
        }

        val detected = ArrayList<IdleInstabilityEvent>()
        for (segment in segments) {
            val unstableFlags = BooleanArray(segment.size)
            val winSize = IDLE_WINDOW_SIZE.coerceAtMost(segment.size)
            for (start in 0..(segment.size - winSize)) {
                var minRpm = Int.MAX_VALUE
                var maxRpm = Int.MIN_VALUE
                var maxStep = 0
                for (i in start until (start + winSize)) {
                    val r = segment[i].rpm
                    if (r < minRpm) minRpm = r
                    if (r > maxRpm) maxRpm = r
                    if (i > start) {
                        val step = abs(r - segment[i - 1].rpm)
                        if (step > maxStep) maxStep = step
                    }
                }
                if ((maxRpm - minRpm) >= IDLE_MIN_SWING_RANGE_RPM || maxStep >= IDLE_MIN_STEP_DELTA_RPM) {
                    for (i in start until (start + winSize)) {
                        unstableFlags[i] = true
                    }
                }
            }

            // Merge contiguous flagged windows inside this idle segment
            var runStart = -1
            for (i in segment.indices) {
                if (unstableFlags[i] && runStart < 0) {
                    runStart = i
                }
                val isEndOfRun = runStart >= 0 && (!unstableFlags[i] || i == segment.lastIndex)
                if (isEndOfRun) {
                    val runEnd = if (!unstableFlags[i]) i - 1 else i
                    val slice = segment.subList(runStart, runEnd + 1)
                    val minRpm = slice.minOf { it.rpm }
                    val maxRpm = slice.maxOf { it.rpm }
                    val avgRpm = slice.map { it.rpm }.average().roundToInt()
                    val peakSample = slice.maxByOrNull { abs(it.rpm - avgRpm) } ?: slice.first()
                    val swing = ((maxRpm - minRpm) / 2.0).roundToInt()
                    detected.add(
                        IdleInstabilityEvent(
                            startTimestampMs = slice.first().timestampMs,
                            endTimestampMs = slice.last().timestampMs,
                            peakTimestampMs = peakSample.timestampMs,
                            minRpm = minRpm,
                            maxRpm = maxRpm,
                            avgRpm = avgRpm,
                            swingPlusMinusRpm = swing,
                            coolantC = peakSample.coolantC,
                            stft = peakSample.stft,
                            ltft = peakSample.ltft
                        )
                    )
                    runStart = -1
                }
            }
        }

        return detected
            .sortedByDescending { it.swingPlusMinusRpm }
            .take(MAX_IDLE_INSTABILITY_EVENTS)
            .sortedBy { it.startTimestampMs }
    }

    private fun findClosestIndexByTimestamp(sorted: List<TripSample>, targetTs: Long): Int {
        var low = 0
        var high = sorted.lastIndex
        while (low < high) {
            val mid = (low + high) ushr 1
            if (sorted[mid].timestampMs < targetTs) {
                low = mid + 1
            } else {
                high = mid
            }
        }
        if (low > 0) {
            val prevDiff = abs(sorted[low - 1].timestampMs - targetTs)
            val currDiff = abs(sorted[low].timestampMs - targetTs)
            if (prevDiff <= currDiff) return low - 1
        }
        return low
    }

    private fun isValidBatteryVoltage(v: Float): Boolean =
        v.isFinite() && v in VALID_BATTERY_MIN_V..VALID_BATTERY_MAX_V

    private fun formatTime(timestampMs: Long, timeZone: TimeZone): String =
        SimpleDateFormat("HH:mm:ss", Locale.US).apply {
            this.timeZone = timeZone
        }.format(Date(timestampMs))

    private fun formatDecimal(value: Float, decimals: Int): String =
        String.format(Locale.US, "%.${decimals}f", value)

    private fun formatSigned(value: Float): String {
        val sign = if (value > 0.04f) "+" else if (value < -0.04f) "-" else ""
        return String.format(Locale.US, "%s%.1f", sign, abs(value))
    }

    private fun round1(value: Float): Double = (value * 10.0).roundToInt() / 10.0
}

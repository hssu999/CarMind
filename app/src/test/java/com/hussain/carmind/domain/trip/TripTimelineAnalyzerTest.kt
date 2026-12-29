package com.hussain.carmind.domain.trip

import com.hussain.carmind.domain.obd.CustomPidDefinition
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.TimeZone

class TripTimelineAnalyzerTest {

    private val utc: TimeZone = TimeZone.getTimeZone("UTC")
    private val baseTimeMs: Long = 1_760_000_000_000L // deterministic UTC epoch

    private fun sampleAt(
        offsetSec: Long,
        speedKmh: Int = 60,
        rpm: Int = 1800,
        coolantC: Int = 90,
        stft: Float = 0.5f,
        ltft: Float = 1.2f,
        mafGs: Float = 12.0f,
        engineLoad: Float = 35f,
        fuelEconomyKmPerL: Float = 12.5f,
        batteryVoltage: Float = 14.0f,
        intakeAirTempC: Int = 38,
        throttlePos: Float = 24f,
        transmissionTempC: Float? = null
    ): TripSample = TripSample(
        timestampMs = baseTimeMs + offsetSec * 1_000L,
        speedKmh = speedKmh,
        rpm = rpm,
        coolantC = coolantC,
        stft = stft,
        ltft = ltft,
        mafGs = mafGs,
        engineLoad = engineLoad,
        fuelEconomyKmPerL = fuelEconomyKmPerL,
        batteryVoltage = batteryVoltage,
        intakeAirTempC = intakeAirTempC,
        throttlePos = throttlePos,
        transmissionTempC = transmissionTempC
    )

    private fun dummyTrip(startMs: Long = baseTimeMs): TripRecord = TripRecord(
        id = 42L,
        startTimeMs = startMs,
        endTimeMs = startMs + 1_800_000L,
        distanceKm = 24.5f,
        durationSeconds = 1_800,
        idleSeconds = 240,
        totalFuelLiters = 2.1f,
        idleFuelLiters = 0.12f,
        fuelCostSar = 4.9f,
        avgFuelEconomyKmPerL = 11.7f,
        maxFuelEconomyKmPerL = 18.2f,
        avgSpeedKmh = 49f,
        maxSpeedKmh = 118,
        avgRpm = 1950,
        maxRpm = 4200,
        avgCoolantC = 91f,
        maxCoolantC = 104,
        avgIatC = 39f,
        maxIatC = 52,
        avgMafGs = 12.4f,
        maxMafGs = 45.2f,
        avgEngineLoad = 38f,
        maxEngineLoad = 84f,
        avgStft = 1.1f,
        avgLtft = 2.3f,
        harshAccelCount = 1,
        harshBrakeCount = 0,
        overspeedCount = 0,
        overspeedSeconds = 0,
        highRpmSeconds = 0,
        co2Kg = 4.85f,
        safeScore = 92,
        ecoScore = 88,
        healthStatus = TripHealthStatus.WATCH,
        healthReasons = listOf("اقتراب حرارة التبريد من حد الخطر"),
        aiSummaryJson = "{}"
    )

    @Test
    fun `peak coolant extraction captures exact timestamp and tie breaks by higher engine load`() {
        val samples = listOf(
            sampleAt(0, speedKmh = 0, rpm = 780, coolantC = 82),
            sampleAt(60, speedKmh = 95, rpm = 2800, coolantC = 104, engineLoad = 62f, throttlePos = 48f, batteryVoltage = 13.8f, stft = 3.2f, ltft = 4.1f),
            sampleAt(90, speedKmh = 112, rpm = 3450, coolantC = 104, engineLoad = 86f, throttlePos = 71f, batteryVoltage = 13.6f, stft = 5.4f, ltft = 4.5f, intakeAirTempC = 54, transmissionTempC = 96f),
            sampleAt(120, speedKmh = 80, rpm = 2100, coolantC = 99, engineLoad = 40f)
        )

        val analysis = TripTimelineAnalyzer.analyze(samples)
        val peak = analysis.peakCoolant
        assertNotNull(peak)
        assertEquals(baseTimeMs + 90_000L, peak!!.timestampMs)
        assertEquals(104, peak.coolantC)
        assertEquals(112, peak.speedKmh)
        assertEquals(3450, peak.rpm)
        assertEquals(86f, peak.engineLoad, 0.01f)
        assertEquals(71f, peak.throttlePos, 0.01f)
        assertEquals(13.6f, peak.batteryVoltage, 0.01f)
        assertEquals(5.4f, peak.stft, 0.01f)
        assertEquals(4.5f, peak.ltft, 0.01f)
        assertEquals(54, peak.intakeAirTempC)
        assertEquals(96f, peak.transmissionTempC!!, 0.01f)
    }

    @Test
    fun `battery voltage distinguishes cranking vs running and suppresses false alarm in OfflineHealthGuard`() {
        val crankingOnlySamples = listOf(
            sampleAt(0, speedKmh = 0, rpm = 0, batteryVoltage = 10.4f),
            sampleAt(3, speedKmh = 0, rpm = 480, batteryVoltage = 11.2f),
            sampleAt(6, speedKmh = 0, rpm = 820, batteryVoltage = 13.9f),
            sampleAt(12, speedKmh = 55, rpm = 1800, batteryVoltage = 13.7f),
            sampleAt(18, speedKmh = 90, rpm = 2400, batteryVoltage = 14.1f)
        )

        val crankAnalysis = TripTimelineAnalyzer.analyze(crankingOnlySamples)
        assertEquals(10.4f, crankAnalysis.batteryVoltage.lowestCrankingOrOff!!.voltage, 0.01f)
        assertEquals(0, crankAnalysis.batteryVoltage.lowestCrankingOrOff!!.rpm)
        assertEquals(13.7f, crankAnalysis.batteryVoltage.lowestRunning!!.voltage, 0.01f)
        assertEquals(1800, crankAnalysis.batteryVoltage.lowestRunning!!.rpm)
        assertTrue(crankAnalysis.batteryVoltage.isLowVoltageOnlyWhileCrankingOrOff(12.2f))

        val healthyEval = OfflineHealthGuard.evaluate(
            TripHealthInput(
                durationSeconds = 600,
                distanceKm = 8f,
                idleSeconds = 60,
                totalFuelLiters = 0.8f,
                avgFuelEconomyKmPerL = 10f,
                avgSpeedKmh = 48f,
                maxSpeedKmh = 90,
                avgRpm = 1750,
                maxRpm = 2400,
                avgCoolantC = 89f,
                maxCoolantC = 92,
                avgIatC = 35f,
                maxIatC = 40,
                avgMafGs = 10f,
                maxMafGs = 24f,
                avgEngineLoad = 32f,
                avgStft = 0.5f,
                avgLtft = 1.0f,
                maxAbsStft = 2.0f,
                maxAbsLtft = 1.5f,
                minBatteryVoltage = 10.4f,
                dtcCodes = emptyList(),
                idleStats = RegimeStatsSummary(),
                cruiseStats = RegimeStatsSummary(),
                highLoadStats = RegimeStatsSummary(),
                minRunningBatteryVoltage = 13.7f,
                minCrankingBatteryVoltage = 10.4f,
                timelineAnalysis = crankAnalysis
            )
        )
        assertEquals(TripHealthStatus.HEALTHY, healthyEval.status)

        // When running voltage drops to 11.5V at RPM=2000 -> MUST flag WARNING
        val runningDropSamples = crankingOnlySamples + sampleAt(24, speedKmh = 70, rpm = 2000, batteryVoltage = 11.5f)
        val dropAnalysis = TripTimelineAnalyzer.analyze(runningDropSamples)
        assertFalse(dropAnalysis.batteryVoltage.isLowVoltageOnlyWhileCrankingOrOff(12.2f))
        assertEquals(11.5f, dropAnalysis.batteryVoltage.lowestRunning!!.voltage, 0.01f)

        val warningEval = OfflineHealthGuard.evaluate(
            TripHealthInput(
                durationSeconds = 600,
                distanceKm = 8f,
                idleSeconds = 60,
                totalFuelLiters = 0.8f,
                avgFuelEconomyKmPerL = 10f,
                avgSpeedKmh = 48f,
                maxSpeedKmh = 90,
                avgRpm = 1750,
                maxRpm = 2400,
                avgCoolantC = 89f,
                maxCoolantC = 92,
                avgIatC = 35f,
                maxIatC = 40,
                avgMafGs = 10f,
                maxMafGs = 24f,
                avgEngineLoad = 32f,
                avgStft = 0.5f,
                avgLtft = 1.0f,
                maxAbsStft = 2.0f,
                maxAbsLtft = 1.5f,
                minBatteryVoltage = 10.4f,
                dtcCodes = emptyList(),
                idleStats = RegimeStatsSummary(),
                cruiseStats = RegimeStatsSummary(),
                highLoadStats = RegimeStatsSummary(),
                minRunningBatteryVoltage = 11.5f,
                minCrankingBatteryVoltage = 10.4f,
                timelineAnalysis = dropAnalysis
            )
        )
        assertEquals(TripHealthStatus.WARNING, warningEval.status)
    }

    @Test
    fun `worst STFT and LTFT pick largest absolute deviation including negative trims`() {
        val samples = listOf(
            sampleAt(0, speedKmh = 0, rpm = 760, coolantC = 84, stft = 8.5f, ltft = 4.0f),
            sampleAt(30, speedKmh = 62, rpm = 2100, coolantC = 92, stft = -14.2f, ltft = 6.5f),
            sampleAt(60, speedKmh = 88, rpm = 2500, coolantC = 94, stft = 3.1f, ltft = -11.8f)
        )

        val analysis = TripTimelineAnalyzer.analyze(samples)
        assertEquals(-14.2f, analysis.worstStft!!.valuePercent, 0.01f)
        assertEquals(baseTimeMs + 30_000L, analysis.worstStft!!.timestampMs)
        assertEquals(62, analysis.worstStft!!.speedKmh)
        assertEquals(2100, analysis.worstStft!!.rpm)
        assertEquals(92, analysis.worstStft!!.coolantC)

        assertEquals(-11.8f, analysis.worstLtft!!.valuePercent, 0.01f)
        assertEquals(baseTimeMs + 60_000L, analysis.worstLtft!!.timestampMs)
        assertEquals(88, analysis.worstLtft!!.speedKmh)
        assertEquals(2500, analysis.worstLtft!!.rpm)
        assertEquals(94, analysis.worstLtft!!.coolantC)
    }

    @Test
    fun `idle RPM instability detects swings while stopped and ignores steady idle or moving samples`() {
        val samples = listOf(
            // Steady idle (740..770 RPM) -> must NOT trigger
            sampleAt(0, speedKmh = 0, rpm = 750, throttlePos = 2.0f),
            sampleAt(3, speedKmh = 0, rpm = 765, throttlePos = 2.0f),
            sampleAt(6, speedKmh = 0, rpm = 740, throttlePos = 2.0f),
            sampleAt(9, speedKmh = 0, rpm = 770, throttlePos = 2.0f),
            // Engine off -> ignored
            sampleAt(12, speedKmh = 0, rpm = 0, throttlePos = 0f),
            // Moving RPM swing -> ignored
            sampleAt(15, speedKmh = 30, rpm = 1400, throttlePos = 18f),
            sampleAt(18, speedKmh = 45, rpm = 2600, throttlePos = 30f),
            // Rough idle stop (620..980 RPM = ±180 RPM) -> MUST trigger
            sampleAt(30, speedKmh = 0, rpm = 620, coolantC = 93, stft = 4.5f, ltft = 8.2f, throttlePos = 2.2f),
            sampleAt(33, speedKmh = 0, rpm = 980, coolantC = 93, stft = 5.0f, ltft = 8.2f, throttlePos = 2.5f),
            sampleAt(36, speedKmh = 0, rpm = 650, coolantC = 93, stft = 4.8f, ltft = 8.2f, throttlePos = 2.1f),
            sampleAt(39, speedKmh = 0, rpm = 940, coolantC = 93, stft = 4.9f, ltft = 8.2f, throttlePos = 2.4f)
        )

        val analysis = TripTimelineAnalyzer.analyze(samples)
        assertEquals(1, analysis.idleInstabilityEvents.size)
        val ev = analysis.idleInstabilityEvents.first()
        assertEquals(baseTimeMs + 30_000L, ev.startTimestampMs)
        assertEquals(baseTimeMs + 39_000L, ev.endTimestampMs)
        assertEquals(620, ev.minRpm)
        assertEquals(980, ev.maxRpm)
        assertEquals(180, ev.swingPlusMinusRpm)
    }

    @Test
    fun `parked revving in neutral (4000-5300 RPM) or pressed throttle is never flagged as idle instability`() {
        val revvingSamples = listOf(
            sampleAt(0, speedKmh = 0, rpm = 800, throttlePos = 1.8f),
            sampleAt(3, speedKmh = 0, rpm = 4200, throttlePos = 42f),
            sampleAt(6, speedKmh = 0, rpm = 5300, throttlePos = 60f),
            sampleAt(9, speedKmh = 0, rpm = 850, throttlePos = 2.0f),
            // Low RPM band (750..1350) but driver pressing throttle >= 5% -> must NOT trigger
            sampleAt(20, speedKmh = 0, rpm = 750, throttlePos = 12f),
            sampleAt(23, speedKmh = 0, rpm = 1350, throttlePos = 14f),
            sampleAt(26, speedKmh = 0, rpm = 800, throttlePos = 10f),
            sampleAt(29, speedKmh = 0, rpm = 1300, throttlePos = 12f)
        )
        val revAnalysis = TripTimelineAnalyzer.analyze(revvingSamples)
        assertTrue(revAnalysis.idleInstabilityEvents.isEmpty())

        // Legacy data without throttlePos (all 0f) must still detect genuine rough idle within 500..1500 RPM
        val legacyRoughIdle = listOf(
            sampleAt(0, speedKmh = 0, rpm = 640, throttlePos = 0f),
            sampleAt(3, speedKmh = 0, rpm = 1020, throttlePos = 0f),
            sampleAt(6, speedKmh = 0, rpm = 660, throttlePos = 0f),
            sampleAt(9, speedKmh = 0, rpm = 990, throttlePos = 0f)
        )
        assertEquals(1, TripTimelineAnalyzer.analyze(legacyRoughIdle).idleInstabilityEvents.size)
    }

    @Test
    fun `downsampling still produces 20 to 30 rows for long trips containing large pause gaps`() {
        val sixHoursSec = 6L * 3600L
        val samples = buildList {
            // 100 samples before gap (5 min)
            for (i in 0 until 100) {
                add(
                    sampleAt(
                        offsetSec = i * 3L,
                        speedKmh = 60 + (i % 25),
                        coolantC = if (i == 47) 105 else 90,
                        throttlePos = 20f
                    )
                )
            }
            // 6-hour gap in the middle, then 100 samples after gap (5 min)
            for (i in 0 until 100) {
                add(
                    sampleAt(
                        offsetSec = sixHoursSec + i * 3L,
                        speedKmh = 75 + (i % 15),
                        stft = if (i == 63) -15.2f else 1.1f,
                        throttlePos = 22f
                    )
                )
            }
        }
        val analysis = TripTimelineAnalyzer.analyze(samples, targetCurveRows = 25, maxCurveRows = 30)
        assertTrue(
            "Expected 20..30 rows even with a 6-hour gap, got ${analysis.sampledCurve.size}",
            analysis.sampledCurve.size in 20..30
        )
        assertEquals(samples.first().timestampMs, analysis.sampledCurve.first().timestampMs)
        assertEquals(samples.last().timestampMs, analysis.sampledCurve.last().timestampMs)
        val tsSet = analysis.sampledCurve.map { it.timestampMs }.toSet()
        assertTrue(tsSet.contains(samples[47].timestampMs)) // peak coolant pinned
        assertTrue(tsSet.contains(samples[163].timestampMs)) // worst STFT pinned
        assertTrue(analysis.sampledCurve.zipWithNext().all { (a, b) -> a.timestampMs < b.timestampMs })
    }

    @Test
    fun `smart downsampling keeps short trips intact and bounds long trips while pinning critical peaks`() {
        val shortSamples = List(12) { i -> sampleAt(i * 3L, speedKmh = i * 5) }
        val shortDownsampled = TripTimelineAnalyzer.downsampleSamples(shortSamples, targetRows = 25, maxRows = 30)
        assertEquals(12, shortDownsampled.size)

        // 30-minute trip (600 samples every 3s)
        val long600 = List(600) { i ->
            sampleAt(
                offsetSec = i * 3L,
                speedKmh = if (i < 5 || i > 595) 0 else 80 + (i % 20),
                coolantC = if (i == 317) 106 else 90,
                batteryVoltage = if (i == 0) 10.6f else 14.0f,
                stft = if (i == 412) -13.5f else 1.0f
            )
        }
        val analysis600 = TripTimelineAnalyzer.analyze(long600, targetCurveRows = 25, maxCurveRows = 30)
        assertTrue(analysis600.sampledCurve.size in 20..30)
        assertEquals(long600.first().timestampMs, analysis600.sampledCurve.first().timestampMs)
        assertEquals(long600.last().timestampMs, analysis600.sampledCurve.last().timestampMs)
        val tsSet600 = analysis600.sampledCurve.map { it.timestampMs }.toSet()
        assertEquals(analysis600.sampledCurve.size, tsSet600.size) // no duplicates
        assertTrue(tsSet600.contains(long600[317].timestampMs)) // peak coolant pinned
        assertTrue(tsSet600.contains(long600[412].timestampMs)) // worst STFT pinned
        assertTrue(analysis600.sampledCurve.zipWithNext().all { (a, b) -> a.timestampMs < b.timestampMs })

        // 2-hour trip (2400 samples every 3s)
        val long2400 = List(2400) { i -> sampleAt(i * 3L, speedKmh = 90) }
        val curve2400 = TripTimelineAnalyzer.analyze(long2400, targetCurveRows = 25, maxCurveRows = 30).sampledCurve
        assertTrue(curve2400.size in 20..30)
    }

    @Test
    fun `report formatting includes TFT column when supported and hides it when unsupported with legacy dashes`() {
        val withTft = listOf(
            sampleAt(0, speedKmh = 0, rpm = 0, coolantC = 80, intakeAirTempC = 34, batteryVoltage = 10.7f, transmissionTempC = 55f),
            sampleAt(60, speedKmh = 84, rpm = 2150, coolantC = 92, intakeAirTempC = 39, batteryVoltage = 14.0f, stft = 1.2f, ltft = 2.4f, transmissionTempC = 82f)
        )
        val textWithTft = TripTimelineAnalyzer.formatTimelineTextSection(
            analysis = TripTimelineAnalyzer.analyze(withTft),
            batteryLowThresholdV = 12.2f,
            timeZone = utc
        )
        assertTrue(textWithTft.contains("الوقت | السرعة | RPM | حرارة التبريد | هواء السحب | الجهد | STFT | LTFT | القير"))
        assertTrue(textWithTft.contains("82°C"))
        assertTrue(textWithTft.contains("هبوط تشغيل سلف طبيعي"))

        val legacyWithoutTft = listOf(
            sampleAt(0, speedKmh = 40, rpm = 1500, coolantC = 88, intakeAirTempC = 0, batteryVoltage = 0f, transmissionTempC = null),
            sampleAt(60, speedKmh = 60, rpm = 1900, coolantC = 90, intakeAirTempC = 0, batteryVoltage = 0f, transmissionTempC = null)
        )
        val textLegacy = TripTimelineAnalyzer.formatTimelineTextSection(
            analysis = TripTimelineAnalyzer.analyze(legacyWithoutTft),
            batteryLowThresholdV = 12.2f,
            timeZone = utc
        )
        assertTrue(textLegacy.contains("الوقت | السرعة | RPM | حرارة التبريد | هواء السحب | الجهد | STFT | LTFT\n"))
        assertFalse(textLegacy.contains("| القير"))
        assertTrue(textLegacy.contains("-- | --"))
    }

    @Test
    fun `full CSV exports every raw sample with exact header and Locale US formatting`() {
        val samples = List(35) { i ->
            sampleAt(
                offsetSec = i * 3L,
                speedKmh = 50 + i,
                rpm = 1600 + i * 20,
                stft = -2.3f,
                ltft = 3.7f,
                batteryVoltage = 13.95f,
                transmissionTempC = if (i % 2 == 0) 78.5f else null
            )
        }
        val csv = TripTimelineAnalyzer.buildFullCsv(dummyTrip(), samples, timeZone = utc)
        val lines = csv.trim().lines()
        assertEquals(36, lines.size) // 1 header + 35 raw samples (no downsampling!)
        assertEquals(
            "timestamp_ms,time_local,elapsed_s,speed_kmh,rpm,coolant_c,intake_air_temp_c," +
                "battery_v,throttle_pct,engine_load_pct,stft_pct,ltft_pct,maf_gs,fuel_economy_kml,tft_c",
            lines.first()
        )
        assertTrue(lines[1].endsWith(",78.5"))
        assertTrue(lines[2].endsWith(","))
        assertTrue(lines[1].contains(",13.95,"))
        assertTrue(lines[1].contains(",-2.3,3.7,"))
    }

    @Test
    fun `buildAiTimelineJson encodes cranking-only low voltage flag and sampled curve`() {
        val samples = listOf(
            sampleAt(0, speedKmh = 0, rpm = 0, batteryVoltage = 10.6f),
            sampleAt(60, speedKmh = 80, rpm = 2200, coolantC = 95, batteryVoltage = 13.9f, stft = 2.1f, ltft = 3.4f, transmissionTempC = 84f)
        )
        val json = TripTimelineAnalyzer.buildAiTimelineJson(
            analysis = TripTimelineAnalyzer.analyze(samples),
            batteryLowThresholdV = 12.2f,
            timeZone = utc
        )
        assertEquals(2, json.getInt("sample_count"))
        val events = json.getJSONObject("critical_events")
        val batt = events.getJSONObject("battery_voltage")
        assertTrue(batt.getBoolean("low_voltage_only_during_cranking_or_off"))
        assertEquals("normal_starter_cranking_drop_not_alternator_or_driving_fault", batt.getString("assessment_hint"))
        assertEquals(10.6, batt.getJSONObject("lowest_cranking_or_off_rpm_lte_500").getDouble("v"), 0.05)
        assertEquals(13.9, batt.getJSONObject("lowest_running_rpm_gt_500").getDouble("v"), 0.05)
        assertEquals(2, json.getJSONArray("sampled_curve").length())
    }

    @Test
    fun `resolveTftSensorIds matches Mazda ATF, Toyota 7E0 2101, and Arabic TFT PIDs only`() {
        val pids = listOf(
            CustomPidDefinition(id = 1, name = "حرارة زيت القير (مازدا ATF)", unit = "°C", header = "7E1", commandHex = "221E1C", formula = "((A*256)+B)/16-40"),
            CustomPidDefinition(id = 2, name = "بيانات ناقل الحركة", unit = "°C", header = "7E0", commandHex = "2101", formula = "C-43"),
            CustomPidDefinition(id = 3, name = "حرارة القير", unit = "°C", header = "7E2", commandHex = "220102", formula = "A-40"),
            CustomPidDefinition(id = 4, name = "جهد البطارية", unit = "V", header = "7E0", commandHex = "22F442", formula = "((A*256)+B)/1000"),
            CustomPidDefinition(id = 5, name = "نسبة الاشتعال", unit = "°", header = null, commandHex = "010E", formula = "(A/2)-64"),
            CustomPidDefinition(id = 6, name = "TFT معطل", unit = "°C", header = "7E1", commandHex = "221E1C", formula = "A-40", enabled = false)
        )

        val resolved = TripTimelineAnalyzer.resolveTftSensorIds(pids)
        assertEquals(setOf("custom_1", "custom_2", "custom_3"), resolved)
        assertNull(TripTimelineAnalyzer.extractTftFromTelemetry(com.hussain.carmind.domain.model.VehicleTelemetry(), resolved))
        assertEquals(
            87.5f,
            TripTimelineAnalyzer.extractTftFromTelemetry(
                com.hussain.carmind.domain.model.VehicleTelemetry(customPidValues = mapOf("custom_1" to 87.5f)),
                resolved
            )
        )
    }
}

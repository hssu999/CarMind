package com.hussain.carmind.data.trip

import com.hussain.carmind.data.gps.KhobarCornicheRoute
import com.hussain.carmind.data.obd.FuelEconomyCalculator
import com.hussain.carmind.domain.trip.DrivingScoreCalculator
import com.hussain.carmind.domain.trip.OfflineHealthGuard
import com.hussain.carmind.domain.trip.RegimeStatsSummary
import com.hussain.carmind.domain.trip.TripHealthInput
import com.hussain.carmind.domain.trip.TripRecord
import com.hussain.carmind.domain.trip.TripRoutePoint
import com.hussain.carmind.domain.trip.TripSample
import com.hussain.carmind.domain.trip.TripTimelineAnalyzer
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

data class GeneratedMockTrip(
    val record: TripRecord,
    val samples: List<TripSample>,
    val routePoints: List<TripRoutePoint>
)

/**
 * Generates 10 realistic driving trips distributed across the last ~2 months
 * for immediate at-home testing in Mock Mode across Trips, Fuel, Driving Style,
 * Map Replay, and Historical Engine Inspection screens.
 */
object MockTripsGenerator {

    private data class MockTripTemplate(
        val daysAgo: Int,
        val hourOfDay: Int,
        val durationSec: Int,
        val idleRatio: Float,
        val avgSpeedKmh: Float,
        val maxSpeedKmh: Int,
        val avgRpm: Int,
        val maxRpm: Int,
        val idleRpmStdDev: Float,
        val avgCoolantC: Float,
        val maxCoolantC: Int,
        val avgIatC: Float,
        val maxIatC: Int,
        val avgMafGs: Float,
        val maxMafGs: Float,
        val avgLoad: Float,
        val maxLoad: Float,
        val avgStft: Float,
        val avgLtft: Float,
        val harshAccel: Int,
        val harshBrake: Int,
        val overspeedCount: Int,
        val overspeedSec: Int,
        val highRpmSec: Int,
        val minBattV: Float,
        val dtcCodes: List<String> = emptyList()
    )

    fun generateTenTrips(
        fuelPricePerLiter: Float,
        vehicleName: String,
        vehicleId: Long = 1L,
        nowMillis: Long = System.currentTimeMillis()
    ): List<GeneratedMockTrip> {
        val dayMs = 24L * 60L * 60L * 1000L

        val templates = listOf(
            // 1. Today: Clean morning commute (HEALTHY)
            MockTripTemplate(
                daysAgo = 0, hourOfDay = 8, durationSec = 1_680, idleRatio = 0.16f,
                avgSpeedKmh = 54f, maxSpeedKmh = 104, avgRpm = 1_850, maxRpm = 3_400, idleRpmStdDev = 22f,
                avgCoolantC = 89.5f, maxCoolantC = 93, avgIatC = 35f, maxIatC = 41,
                avgMafGs = 11.2f, maxMafGs = 38.4f, avgLoad = 36f, maxLoad = 74f,
                avgStft = 0.8f, avgLtft = 1.4f, harshAccel = 0, harshBrake = 0,
                overspeedCount = 0, overspeedSec = 0, highRpmSec = 0, minBattV = 13.8f
            ),
            // 2. 2 days ago: Heavy downtown traffic & high idle (WATCH)
            MockTripTemplate(
                daysAgo = 2, hourOfDay = 17, durationSec = 2_460, idleRatio = 0.49f,
                avgSpeedKmh = 21f, maxSpeedKmh = 64, avgRpm = 1_190, maxRpm = 2_950, idleRpmStdDev = 38f,
                avgCoolantC = 94.2f, maxCoolantC = 98, avgIatC = 47f, maxIatC = 56,
                avgMafGs = 6.9f, maxMafGs = 27.5f, avgLoad = 31f, maxLoad = 68f,
                avgStft = 1.9f, avgLtft = 2.6f, harshAccel = 2, harshBrake = 3,
                overspeedCount = 0, overspeedSec = 0, highRpmSec = 0, minBattV = 13.5f
            ),
            // 3. 5 days ago: Highway intercity cruise (HEALTHY, peak fuel economy)
            MockTripTemplate(
                daysAgo = 5, hourOfDay = 10, durationSec = 3_120, idleRatio = 0.05f,
                avgSpeedKmh = 102f, maxSpeedKmh = 118, avgRpm = 2_380, maxRpm = 3_650, idleRpmStdDev = 18f,
                avgCoolantC = 88.0f, maxCoolantC = 91, avgIatC = 32f, maxIatC = 37,
                avgMafGs = 18.6f, maxMafGs = 46.2f, avgLoad = 44f, maxLoad = 79f,
                avgStft = -0.6f, avgLtft = 1.2f, harshAccel = 0, harshBrake = 0,
                overspeedCount = 0, overspeedSec = 0, highRpmSec = 0, minBattV = 14.0f
            ),
            // 4. 9 days ago: Elevated LTFT +8.8% triggers Offline Health Guard WATCH!
            MockTripTemplate(
                daysAgo = 9, hourOfDay = 15, durationSec = 1_920, idleRatio = 0.22f,
                avgSpeedKmh = 46f, maxSpeedKmh = 95, avgRpm = 1_940, maxRpm = 3_800, idleRpmStdDev = 65f,
                avgCoolantC = 92.4f, maxCoolantC = 96, avgIatC = 42f, maxIatC = 49,
                avgMafGs = 12.1f, maxMafGs = 42.0f, avgLoad = 41f, maxLoad = 81f,
                avgStft = 4.6f, avgLtft = 8.8f, harshAccel = 1, harshBrake = 1,
                overspeedCount = 0, overspeedSec = 0, highRpmSec = 12, minBattV = 13.7f
            ),
            // 5. 14 days ago: Spirited driving with harsh events & overspeed (for Driving Style)
            MockTripTemplate(
                daysAgo = 14, hourOfDay = 21, durationSec = 1_540, idleRatio = 0.12f,
                avgSpeedKmh = 76f, maxSpeedKmh = 142, avgRpm = 2_760, maxRpm = 5_600, idleRpmStdDev = 28f,
                avgCoolantC = 95.0f, maxCoolantC = 99, avgIatC = 44f, maxIatC = 52,
                avgMafGs = 21.4f, maxMafGs = 68.5f, avgLoad = 56f, maxLoad = 93f,
                avgStft = 2.2f, avgLtft = 3.1f, harshAccel = 5, harshBrake = 4,
                overspeedCount = 3, overspeedSec = 240, highRpmSec = 115, minBattV = 13.9f
            ),
            // 6. 20 days ago: Calm evening family drive (HEALTHY)
            MockTripTemplate(
                daysAgo = 20, hourOfDay = 19, durationSec = 2_100, idleRatio = 0.14f,
                avgSpeedKmh = 62f, maxSpeedKmh = 98, avgRpm = 1_780, maxRpm = 3_100, idleRpmStdDev = 19f,
                avgCoolantC = 89.0f, maxCoolantC = 92, avgIatC = 34f, maxIatC = 39,
                avgMafGs = 11.8f, maxMafGs = 34.0f, avgLoad = 35f, maxLoad = 66f,
                avgStft = -0.3f, avgLtft = 1.1f, harshAccel = 0, harshBrake = 1,
                overspeedCount = 0, overspeedSec = 0, highRpmSec = 0, minBattV = 14.0f
            ),
            // 7. 26 days ago: Hot afternoon intake & warning coolant + lean trim (WARNING)
            MockTripTemplate(
                daysAgo = 26, hourOfDay = 14, durationSec = 1_860, idleRatio = 0.34f,
                avgSpeedKmh = 38f, maxSpeedKmh = 92, avgRpm = 1_920, maxRpm = 4_100, idleRpmStdDev = 92f,
                avgCoolantC = 99.6f, maxCoolantC = 105, avgIatC = 55f, maxIatC = 63,
                avgMafGs = 12.6f, maxMafGs = 41.2f, avgLoad = 47f, maxLoad = 84f,
                avgStft = 6.2f, avgLtft = 12.4f, harshAccel = 1, harshBrake = 2,
                overspeedCount = 0, overspeedSec = 0, highRpmSec = 18, minBattV = 13.2f,
                dtcCodes = listOf("P0171")
            ),
            // 8. 34 days ago: Ring-road steady cruise (HEALTHY, samples >30d so tests archival notice)
            MockTripTemplate(
                daysAgo = 34, hourOfDay = 11, durationSec = 2_700, idleRatio = 0.08f,
                avgSpeedKmh = 88f, maxSpeedKmh = 112, avgRpm = 2_180, maxRpm = 3_350, idleRpmStdDev = 20f,
                avgCoolantC = 88.6f, maxCoolantC = 91, avgIatC = 33f, maxIatC = 38,
                avgMafGs = 15.9f, maxMafGs = 40.8f, avgLoad = 40f, maxLoad = 72f,
                avgStft = 0.4f, avgLtft = 1.5f, harshAccel = 0, harshBrake = 0,
                overspeedCount = 0, overspeedSec = 0, highRpmSec = 0, minBattV = 14.0f
            ),
            // 9. 44 days ago: Urban errands with moderate trim watch (WATCH)
            MockTripTemplate(
                daysAgo = 44, hourOfDay = 16, durationSec = 1_620, idleRatio = 0.28f,
                avgSpeedKmh = 41f, maxSpeedKmh = 86, avgRpm = 1_720, maxRpm = 3_450, idleRpmStdDev = 44f,
                avgCoolantC = 91.5f, maxCoolantC = 95, avgIatC = 40f, maxIatC = 47,
                avgMafGs = 10.6f, maxMafGs = 35.1f, avgLoad = 38f, maxLoad = 75f,
                avgStft = 3.2f, avgLtft = 6.9f, harshAccel = 1, harshBrake = 1,
                overspeedCount = 0, overspeedSec = 0, highRpmSec = 0, minBattV = 13.7f
            ),
            // 10. 55 days ago: Baseline highway trip ~2 months ago (HEALTHY)
            MockTripTemplate(
                daysAgo = 55, hourOfDay = 9, durationSec = 2_940, idleRatio = 0.07f,
                avgSpeedKmh = 95f, maxSpeedKmh = 116, avgRpm = 2_250, maxRpm = 3_500, idleRpmStdDev = 17f,
                avgCoolantC = 88.2f, maxCoolantC = 90, avgIatC = 31f, maxIatC = 36,
                avgMafGs = 16.9f, maxMafGs = 43.0f, avgLoad = 42f, maxLoad = 76f,
                avgStft = 0.1f, avgLtft = 0.9f, harshAccel = 0, harshBrake = 0,
                overspeedCount = 0, overspeedSec = 0, highRpmSec = 0, minBattV = 14.1f
            )
        )

        return templates.mapIndexed { idx, t ->
            val endMs = nowMillis - (t.daysAgo * dayMs) - ((20 - t.hourOfDay).coerceAtLeast(1) * 3_600_000L)
            val startMs = endMs - (t.durationSec * 1_000L)
            val distanceKm = ((t.avgSpeedKmh * (t.durationSec / 3600f))).let {
                (it * 100f).roundToInt() / 100f
            }
            val idleSec = (t.durationSec * t.idleRatio).roundToInt()
            val fuelFlowAvgLh = (t.avgMafGs * 3600f) / (14.7f * 745f)
            val totalFuelL = ((fuelFlowAvgLh * (t.durationSec / 3600f)) * 100f).roundToInt() / 100f
            val idleMaf = 3.1f
            val idleFlowLh = (idleMaf * 3600f) / (14.7f * 745f)
            val idleFuelL = ((idleFlowLh * (idleSec / 3600f)) * 100f).roundToInt() / 100f
            val fuelCostSar = ((totalFuelL * fuelPricePerLiter) * 100f).roundToInt() / 100f
            val avgFuelEcon = if (totalFuelL > 0.05f) {
                FuelEconomyCalculator.roundToSingleDecimal((distanceKm / totalFuelL).coerceIn(2f, 28f))
            } else 0f
            val maxFuelEcon = FuelEconomyCalculator.roundToSingleDecimal((avgFuelEcon * 1.48f).coerceAtMost(29f))
            val co2Kg = ((totalFuelL * 2.31f) * 100f).roundToInt() / 100f

            val scores = DrivingScoreCalculator.computeTripScores(
                durationSeconds = t.durationSec,
                idleSeconds = idleSec,
                distanceKm = distanceKm,
                harshAccelCount = t.harshAccel,
                harshBrakeCount = t.harshBrake,
                overspeedCount = t.overspeedCount,
                overspeedSeconds = t.overspeedSec,
                highRpmSeconds = t.highRpmSec,
                maxSpeedKmh = t.maxSpeedKmh,
                overspeedThresholdKmh = 120
            )

            val totalSamples = (t.durationSec / 3).coerceAtLeast(10)
            val idleCount = (totalSamples * t.idleRatio).roundToInt().coerceAtLeast(1)
            val highLoadCount = (totalSamples * 0.15f).roundToInt().coerceAtLeast(1)
            val cruiseCount = (totalSamples - idleCount - highLoadCount).coerceAtLeast(1)

            // Generate representative sample curve + Corniche GPS points (only within 30 days so >30d trips show realistic auto-prune behavior!)
            val samples = if (t.daysAgo <= 29) {
                buildSampleCurve(startMs = startMs, endMs = endMs, template = t, seed = idx)
            } else {
                emptyList()
            }
            val timelineAnalysis = if (samples.isNotEmpty()) {
                TripTimelineAnalyzer.analyze(samples)
            } else {
                null
            }
            val healthEval = OfflineHealthGuard.evaluate(
                TripHealthInput(
                    durationSeconds = t.durationSec,
                    distanceKm = distanceKm,
                    idleSeconds = idleSec,
                    totalFuelLiters = totalFuelL,
                    avgFuelEconomyKmPerL = avgFuelEcon,
                    avgSpeedKmh = t.avgSpeedKmh,
                    maxSpeedKmh = t.maxSpeedKmh,
                    avgRpm = t.avgRpm,
                    maxRpm = t.maxRpm,
                    avgCoolantC = t.avgCoolantC,
                    maxCoolantC = t.maxCoolantC,
                    avgIatC = t.avgIatC,
                    maxIatC = t.maxIatC,
                    avgMafGs = t.avgMafGs,
                    maxMafGs = t.maxMafGs,
                    avgEngineLoad = t.avgLoad,
                    avgStft = t.avgStft,
                    avgLtft = t.avgLtft,
                    maxAbsStft = abs(t.avgStft) + 2.5f,
                    maxAbsLtft = abs(t.avgLtft) + 1.2f,
                    minBatteryVoltage = t.minBattV,
                    dtcCodes = t.dtcCodes,
                    idleStats = RegimeStatsSummary(
                        sampleCount = idleCount,
                        avgRpm = 760f,
                        maxRpm = 940,
                        rpmStdDev = t.idleRpmStdDev,
                        avgStft = t.avgStft * 0.8f,
                        avgLtft = t.avgLtft,
                        avgMafGs = 3.1f,
                        avgEngineLoad = 20f,
                        avgCoolantC = t.avgCoolantC,
                        avgIatC = t.avgIatC + 2f
                    ),
                    cruiseStats = RegimeStatsSummary(
                        sampleCount = cruiseCount,
                        avgSpeedKmh = (t.avgSpeedKmh * 1.12f).coerceAtMost(t.maxSpeedKmh.toFloat()),
                        avgRpm = t.avgRpm.toFloat(),
                        maxRpm = (t.avgRpm * 1.25f).roundToInt(),
                        rpmStdDev = 180f,
                        avgStft = t.avgStft,
                        avgLtft = t.avgLtft,
                        avgMafGs = t.avgMafGs,
                        avgEngineLoad = t.avgLoad,
                        avgCoolantC = t.avgCoolantC,
                        avgIatC = t.avgIatC
                    ),
                    highLoadStats = RegimeStatsSummary(
                        sampleCount = highLoadCount,
                        avgSpeedKmh = (t.maxSpeedKmh * 0.82f),
                        avgRpm = (t.maxRpm * 0.78f),
                        maxRpm = t.maxRpm,
                        rpmStdDev = 450f,
                        avgStft = t.avgStft * 1.15f,
                        avgLtft = t.avgLtft,
                        avgMafGs = t.maxMafGs * 0.75f,
                        maxMafGs = t.maxMafGs,
                        avgEngineLoad = t.maxLoad * 0.85f,
                        avgCoolantC = t.maxCoolantC.toFloat(),
                        maxCoolantC = t.maxCoolantC,
                        avgIatC = t.maxIatC.toFloat()
                    ),
                    minRunningBatteryVoltage = t.minBattV,
                    minCrankingBatteryVoltage = if (idx == 0 || idx == 6) 10.8f else 0f,
                    timelineAnalysis = timelineAnalysis
                )
            )

            val record = TripRecord(
                startTimeMs = startMs,
                endTimeMs = endMs,
                distanceKm = distanceKm,
                durationSeconds = t.durationSec,
                idleSeconds = idleSec,
                totalFuelLiters = totalFuelL,
                idleFuelLiters = idleFuelL,
                fuelCostSar = fuelCostSar,
                avgFuelEconomyKmPerL = avgFuelEcon,
                maxFuelEconomyKmPerL = maxFuelEcon,
                avgSpeedKmh = t.avgSpeedKmh,
                maxSpeedKmh = t.maxSpeedKmh,
                avgRpm = t.avgRpm,
                maxRpm = t.maxRpm,
                avgCoolantC = t.avgCoolantC,
                maxCoolantC = t.maxCoolantC,
                avgIatC = t.avgIatC,
                maxIatC = t.maxIatC,
                avgMafGs = t.avgMafGs,
                maxMafGs = t.maxMafGs,
                avgEngineLoad = t.avgLoad,
                maxEngineLoad = t.maxLoad,
                avgStft = t.avgStft,
                avgLtft = t.avgLtft,
                harshAccelCount = t.harshAccel,
                harshBrakeCount = t.harshBrake,
                overspeedCount = t.overspeedCount,
                overspeedSeconds = t.overspeedSec,
                highRpmSeconds = t.highRpmSec,
                co2Kg = co2Kg,
                safeScore = scores.safeScore,
                ecoScore = scores.ecoScore,
                healthStatus = healthEval.status,
                healthReasons = healthEval.reasonsArabic,
                aiSummaryJson = healthEval.aiSummaryJson,
                aiAnalyzed = false,
                isSimulated = true,
                vehicleId = vehicleId,
                vehicleName = vehicleName,
                dtcCodes = t.dtcCodes
            )

            val routePoints = if (t.daysAgo <= 29) {
                KhobarCornicheRoute.generateSimulatedRoutePoints(
                    startMs = startMs,
                    endMs = endMs,
                    avgSpeedKmh = t.avgSpeedKmh,
                    maxSpeedKmh = t.maxSpeedKmh,
                    avgRpm = t.avgRpm,
                    maxRpm = t.maxRpm,
                    avgCoolantC = t.avgCoolantC,
                    maxCoolantC = t.maxCoolantC,
                    avgMafGs = t.avgMafGs,
                    maxMafGs = t.maxMafGs,
                    harshAccelCount = t.harshAccel,
                    harshBrakeCount = t.harshBrake,
                    overspeedCount = t.overspeedCount,
                    seed = idx
                )
            } else {
                emptyList()
            }

            GeneratedMockTrip(
                record = record,
                samples = samples,
                routePoints = routePoints
            )
        }
    }

    private fun buildSampleCurve(
        startMs: Long,
        endMs: Long,
        template: MockTripTemplate,
        seed: Int
    ): List<TripSample> {
        val pointCount = 48
        val spanMs = (endMs - startMs).coerceAtLeast(1_000L)
        return List(pointCount) { i ->
            val f = i.toFloat() / (pointCount - 1).toFloat()
            val ts = startMs + (spanMs * f).toLong()
            val envelope = sin(f * PI.toFloat()).coerceIn(0f, 1f)
            val wave = (sin((f * 7f + seed) * PI.toFloat()) * 0.22f + cos((f * 3f + seed) * PI.toFloat()) * 0.12f)
            val isCrankingSample = (seed == 0 || seed == 6) && i == 0
            val speed = when {
                i < 4 || i > pointCount - 4 -> 0
                else -> (template.avgSpeedKmh * 1.15f * envelope * (1f + wave))
                    .roundToInt()
                    .coerceIn(0, template.maxSpeedKmh)
            }
            val rpm = when {
                isCrankingSample -> 0
                speed == 0 && seed == 6 -> {
                    val swing = if (i % 2 == 0) 165 else -155
                    (780 + swing).coerceIn(580, 990)
                }
                speed == 0 -> (750 + (sin(i.toFloat()) * 35).roundToInt()).coerceIn(680, 900)
                else -> (900 + speed * 24 + (wave * 480).roundToInt()).coerceIn(900, template.maxRpm)
            }
            val coolant = (template.avgCoolantC - 4f + (f * (template.maxCoolantC - template.avgCoolantC + 4f)))
                .roundToInt()
                .coerceIn(72, template.maxCoolantC)
            val iat = (template.avgIatC - 4f + (f * (template.maxIatC - template.avgIatC + 4f)))
                .roundToInt()
                .coerceIn(20, template.maxIatC)
            val load = if (isCrankingSample) 0f else (template.avgLoad * (0.6f + envelope * 0.55f)).coerceIn(15f, template.maxLoad)
            val throttle = when {
                isCrankingSample -> 0f
                speed == 0 -> 12.0f
                else -> (12f + (load * 0.72f)).coerceIn(12f, 92f)
            }
            val batteryV = if (isCrankingSample) {
                10.8f
            } else {
                FuelEconomyCalculator.roundToSingleDecimal(
                    (template.minBattV + 0.1f + (sin((f * 5f + seed) * PI.toFloat()) * 0.18f))
                        .coerceIn(template.minBattV, 14.3f)
                )
            }
            val tft = FuelEconomyCalculator.roundToSingleDecimal(
                (48f + (f * 44f) + (if (seed == 6) 8f else 0f)).coerceIn(40f, 108f)
            )
            val maf = if (isCrankingSample) 0f else if (speed == 0) 3.1f else (template.avgMafGs * (0.65f + envelope * 0.65f)).coerceIn(3f, template.maxMafGs)
            val econ = FuelEconomyCalculator.calculateKmPerLiter(speed, maf)
            TripSample(
                timestampMs = ts,
                speedKmh = speed,
                rpm = rpm,
                coolantC = coolant,
                stft = template.avgStft + (wave * 2.5f),
                ltft = template.avgLtft,
                mafGs = FuelEconomyCalculator.roundToTwoDecimals(maf),
                engineLoad = load,
                fuelEconomyKmPerL = econ,
                batteryVoltage = batteryV,
                intakeAirTempC = iat,
                throttlePos = FuelEconomyCalculator.roundToSingleDecimal(throttle),
                transmissionTempC = tft
            )
        }
    }
}

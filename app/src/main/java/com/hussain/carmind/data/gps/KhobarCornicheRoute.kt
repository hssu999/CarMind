package com.hussain.carmind.data.gps

import com.hussain.carmind.data.obd.FuelEconomyCalculator
import com.hussain.carmind.domain.trip.TripRouteEventType
import com.hussain.carmind.domain.trip.TripRoutePoint
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Realistic northbound GPS route along Al Khobar Corniche (Prince Turki Street)
 * starting at (26.2800, 50.2150) for simulator playback and offline at-home testing.
 */
object KhobarCornicheRoute {

    private data class Waypoint(val lat: Double, val lng: Double)

    private val cornicheWaypoints = listOf(
        Waypoint(26.2800, 50.2150),
        Waypoint(26.2834, 50.2156),
        Waypoint(26.2872, 50.2163),
        Waypoint(26.2915, 50.2168),
        Waypoint(26.2958, 50.2171),
        Waypoint(26.3004, 50.2166),
        Waypoint(26.3049, 50.2157),
        Waypoint(26.3095, 50.2153),
        Waypoint(26.3144, 50.2156),
        Waypoint(26.3192, 50.2166),
        Waypoint(26.3238, 50.2178),
        Waypoint(26.3286, 50.2185),
        Waypoint(26.3338, 50.2183),
        Waypoint(26.3392, 50.2176),
        Waypoint(26.3446, 50.2170),
        Waypoint(26.3498, 50.2154),
        Waypoint(26.3536, 50.2122),
        Waypoint(26.3514, 50.2078),
        Waypoint(26.3468, 50.2054),
        Waypoint(26.3412, 50.2046),
        Waypoint(26.3350, 50.2052),
        Waypoint(26.3292, 50.2064),
        Waypoint(26.3235, 50.2080),
        Waypoint(26.3178, 50.2098)
    )

    /**
     * Returns an interpolated `(lat, lng)` along the Al Khobar Corniche loop for a given progress `0..∞`.
     */
    fun interpolatePosition(progress: Float, seedOffset: Int = 0): Pair<Double, Double> {
        val normalized = (progress.coerceAtLeast(0f) + (seedOffset % 3) * 0.04f) % 1f
        val maxIdx = cornicheWaypoints.lastIndex
        val scaled = normalized * maxIdx
        val index = scaled.toInt().coerceIn(0, maxIdx - 1)
        val localT = (scaled - index).coerceIn(0f, 1f)
        val a = cornicheWaypoints[index]
        val b = cornicheWaypoints[index + 1]
        val lat = a.lat + (b.lat - a.lat) * localT
        val lng = a.lng + (b.lng - a.lng) * localT
        return lat to lng
    }

    /**
     * Builds a realistic set of route points synchronized with trip stats and events for simulated trips.
     */
    fun generateSimulatedRoutePoints(
        startMs: Long,
        endMs: Long,
        avgSpeedKmh: Float,
        maxSpeedKmh: Int,
        avgRpm: Int,
        maxRpm: Int,
        avgCoolantC: Float,
        maxCoolantC: Int,
        avgMafGs: Float,
        maxMafGs: Float,
        harshAccelCount: Int,
        harshBrakeCount: Int,
        overspeedCount: Int,
        overspeedThresholdKmh: Int = 120,
        seed: Int = 0
    ): List<TripRoutePoint> {
        val pointCount = 56
        val spanMs = (endMs - startMs).coerceAtLeast(1_000L)

        // Distribute driving event indices cleanly across active cruising middle segments
        val eventMap = HashMap<Int, TripRouteEventType>()
        var nextAccelSlot = 8
        repeat(harshAccelCount.coerceAtMost(4)) {
            if (nextAccelSlot in 4 until pointCount - 4) {
                eventMap[nextAccelSlot] = TripRouteEventType.RAPID_ACCEL
            }
            nextAccelSlot += 9
        }
        var nextBrakeSlot = 15
        repeat(harshBrakeCount.coerceAtMost(4)) {
            while (eventMap.containsKey(nextBrakeSlot) && nextBrakeSlot < pointCount - 4) nextBrakeSlot++
            if (nextBrakeSlot in 4 until pointCount - 4) {
                eventMap[nextBrakeSlot] = TripRouteEventType.HARD_BRAKE
            }
            nextBrakeSlot += 11
        }
        var nextOverspeedSlot = 24
        repeat(overspeedCount.coerceAtMost(4)) {
            while (eventMap.containsKey(nextOverspeedSlot) && nextOverspeedSlot < pointCount - 4) nextOverspeedSlot++
            if (nextOverspeedSlot in 4 until pointCount - 4) {
                eventMap[nextOverspeedSlot] = TripRouteEventType.SPEEDING
            }
            nextOverspeedSlot += 7
        }

        val shiftStart = (seed % 5) * 0.03f
        val routeSpan = 0.72f + ((seed % 3) * 0.08f)

        return List(pointCount) { i ->
            val f = i.toFloat() / (pointCount - 1).toFloat()
            val ts = startMs + (spanMs * f).toLong()
            val (lat, lng) = interpolatePosition(shiftStart + f * routeSpan, seedOffset = seed)

            val event = eventMap[i] ?: TripRouteEventType.NONE
            val envelope = sin(f * PI.toFloat()).coerceIn(0f, 1f)
            val wave = sin((f * 6.5f + seed) * PI.toFloat()) * 0.24f +
                cos((f * 3.0f + seed) * PI.toFloat()) * 0.14f

            val baseSpeed = when {
                i < 2 || i > pointCount - 2 -> 0
                event == TripRouteEventType.SPEEDING -> maxOf(maxSpeedKmh, overspeedThresholdKmh + 6)
                event == TripRouteEventType.RAPID_ACCEL -> (avgSpeedKmh * 1.25f).roundToInt().coerceIn(55, maxSpeedKmh)
                event == TripRouteEventType.HARD_BRAKE -> (avgSpeedKmh * 0.55f).roundToInt().coerceIn(18, maxSpeedKmh)
                else -> (avgSpeedKmh * 1.15f * (0.35f + envelope * 0.85f) * (1f + wave))
                    .roundToInt()
                    .coerceIn(0, maxSpeedKmh)
            }

            val rpm = when {
                baseSpeed == 0 -> (740 + (sin(i.toFloat()) * 30).roundToInt()).coerceIn(680, 900)
                event == TripRouteEventType.RAPID_ACCEL -> maxOf(avgRpm + 1400, (maxRpm * 0.92f).roundToInt())
                event == TripRouteEventType.SPEEDING -> maxRpm
                else -> (avgRpm * (0.72f + envelope * 0.42f) + wave * 380f)
                    .roundToInt()
                    .coerceIn(950, maxRpm)
            }

            val coolant = (avgCoolantC - 4f + f * (maxCoolantC - avgCoolantC + 4f))
                .roundToInt()
                .coerceIn(74, maxCoolantC)

            val maf = if (baseSpeed == 0) 3.1f else (avgMafGs * (0.6f + envelope * 0.7f)).coerceIn(3.5f, maxMafGs)
            val econ = FuelEconomyCalculator.calculateKmPerLiter(baseSpeed, maf)

            TripRoutePoint(
                timestampMs = ts,
                lat = lat,
                lng = lng,
                speedKmh = baseSpeed,
                rpm = rpm,
                coolantTemp = coolant,
                fuelEconomy = econ,
                eventType = event
            )
        }
    }
}

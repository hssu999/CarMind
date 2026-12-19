package com.hussain.carmind.domain.fuel

import com.hussain.carmind.domain.trip.TripRecord
import kotlin.math.abs

/**
 * Persisted fuel tank fill-up log from `fuel_fillups`.
 */
data class FuelFillupRecord(
    val id: Long = 0L,
    val vehicleId: Long,
    val timestampMs: Long = System.currentTimeMillis(),
    val odometerKm: Double = 0.0,
    val pumpLiters: Float,
    val appEstimatedLiters: Float,
    val costSar: Float = 0f,
    val fullTankFlag: Boolean = true,
    val suggestedFactor: Float = 1.0f
) {
    val differencePercent: Float
        get() = if (pumpLiters > 0.5f && appEstimatedLiters > 0.5f) {
            ((pumpLiters - appEstimatedLiters) / pumpLiters) * 100f
        } else 0f
}

/**
 * Live tank level and range state derived from vehicle tank capacity, historical fill-ups, and trips.
 */
data class TankStatusSummary(
    val tankCapacityLiters: Float = 55f,
    val estimatedRemainingLiters: Float = 55f,
    val remainingPercent: Float = 100f,
    val estimatedRangeKm: Float = 0f,
    val litersUsedSinceLastFillup: Float = 0f,
    val lastFullFillupMs: Long? = null,
    val pendingCalibrationFillup: FuelFillupRecord? = null,
    val calibrationDiffPercent: Float = 0f
)

/**
 * Computes tank remaining liters, estimated driving range, and MAF fuel-calibration suggestion.
 */
object FuelTankCalculator {

    /**
     * Computes pump-based suggested MAF calibration factor (`currentFactor * (pumpLiters / appEstimatedLiters)`).
     */
    fun computeSuggestedFactor(
        currentFactor: Float,
        pumpLiters: Float,
        appEstimatedLiters: Float
    ): Float {
        if (pumpLiters <= 0.5f || appEstimatedLiters <= 0.5f) return currentFactor.coerceIn(0.6f, 1.5f)
        val ratio = (pumpLiters / appEstimatedLiters).coerceIn(0.65f, 1.45f)
        return (currentFactor * ratio).coerceIn(0.6f, 1.5f)
    }

    /**
     * Computes tank remaining state from [tankCapacityLiters], [fillups], [trips], current [currentLiveFuelLiters],
     * and [currentMafFactor] (used to determine if the >3% calibration banner has already been applied).
     */
    fun computeTankStatus(
        tankCapacityLiters: Float,
        fillups: List<FuelFillupRecord>,
        trips: List<TripRecord>,
        currentLiveFuelLiters: Float,
        fallbackAvgEconomyKmPerL: Float,
        currentMafFactor: Float,
        ecuFuelLevelPercent: Float = 0f
    ): TankStatusSummary {
        val cap = tankCapacityLiters.coerceIn(20f, 160f)
        val sortedFillups = fillups.sortedByDescending { it.timestampMs }
        val lastFull = sortedFillups.firstOrNull { it.fullTankFlag }

        val usedSinceFull: Float
        val remainingLiters: Float
        if (lastFull != null) {
            val historicalUsed = trips
                .asSequence()
                .filter { it.endTimeMs > lastFull.timestampMs }
                .sumOf { it.totalFuelLiters.toDouble() }
                .toFloat()
            val addedPartial = sortedFillups
                .asSequence()
                .filter { !it.fullTankFlag && it.timestampMs > lastFull.timestampMs }
                .sumOf { it.pumpLiters.toDouble() }
                .toFloat()
            usedSinceFull = (historicalUsed + currentLiveFuelLiters - addedPartial).coerceAtLeast(0f)
            remainingLiters = (cap - usedSinceFull).coerceIn(0f, cap)
        } else if (ecuFuelLevelPercent > 2f && ecuFuelLevelPercent <= 100f) {
            remainingLiters = (cap * (ecuFuelLevelPercent / 100f)).coerceIn(0f, cap)
            usedSinceFull = (cap - remainingLiters).coerceAtLeast(0f)
        } else {
            val recentUsed = trips
                .sortedByDescending { it.startTimeMs }
                .take(5)
                .sumOf { it.totalFuelLiters.toDouble() }
                .toFloat() + currentLiveFuelLiters
            usedSinceFull = recentUsed.coerceIn(0f, cap)
            remainingLiters = (cap - usedSinceFull).coerceIn(0f, cap)
        }

        val validEconomies = trips.map { it.avgFuelEconomyKmPerL }.filter { it in 2f..35f }
        val effectiveEcon = when {
            validEconomies.isNotEmpty() -> validEconomies.take(8).average().toFloat()
            fallbackAvgEconomyKmPerL in 2f..35f -> fallbackAvgEconomyKmPerL
            else -> 11.5f
        }

        val pendingCal = sortedFillups.firstOrNull { fill ->
            fill.fullTankFlag &&
                fill.appEstimatedLiters >= 3f &&
                fill.pumpLiters >= 3f &&
                abs(fill.differencePercent) > 3.0f &&
                abs(fill.suggestedFactor - currentMafFactor) >= 0.015f
        }

        return TankStatusSummary(
            tankCapacityLiters = cap,
            estimatedRemainingLiters = remainingLiters,
            remainingPercent = ((remainingLiters / cap) * 100f).coerceIn(0f, 100f),
            estimatedRangeKm = (remainingLiters * effectiveEcon).coerceAtLeast(0f),
            litersUsedSinceLastFillup = usedSinceFull,
            lastFullFillupMs = lastFull?.timestampMs,
            pendingCalibrationFillup = pendingCal,
            calibrationDiffPercent = pendingCal?.let { abs(it.differencePercent) } ?: 0f
        )
    }
}

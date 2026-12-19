package com.hussain.carmind.data.obd

import kotlin.math.round

/**
 * Shared vehicle fuel economy calculation helper derived from MAF and vehicle speed.
 */
object FuelEconomyCalculator {
    private const val STOICHIOMETRIC_AFR_GASOLINE = 14.7f
    private const val GASOLINE_DENSITY_G_PER_L = 745f
    private const val SECONDS_PER_HOUR = 3600f
    private const val MIN_MOVING_SPEED_KMH = 2
    private const val MIN_VALID_MAF_GPS = 0.05f
    private const val MAX_DISPLAY_KM_PER_L = 50f

    /**
     * Computes instantaneous fuel economy in km/L from [speedKmh] and [mafGramsPerSec].
     * Returns `0f` while stationary or when MAF is invalid.
     */
    fun calculateKmPerLiter(speedKmh: Int, mafGramsPerSec: Float): Float {
        if (speedKmh < MIN_MOVING_SPEED_KMH || mafGramsPerSec <= MIN_VALID_MAF_GPS) {
            return 0f
        }
        val fuelFlowLitersPerHour =
            (mafGramsPerSec * SECONDS_PER_HOUR) / (STOICHIOMETRIC_AFR_GASOLINE * GASOLINE_DENSITY_G_PER_L)
        if (fuelFlowLitersPerHour <= 0f) return 0f
        val kmPerLiter = (speedKmh.toFloat() / fuelFlowLitersPerHour).coerceIn(0f, MAX_DISPLAY_KM_PER_L)
        return roundToSingleDecimal(kmPerLiter)
    }

    fun roundToSingleDecimal(value: Float): Float = round(value * 10f) / 10f

    fun roundToTwoDecimals(value: Float): Float = round(value * 100f) / 100f
}

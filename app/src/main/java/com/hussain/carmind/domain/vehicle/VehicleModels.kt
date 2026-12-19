package com.hussain.carmind.domain.vehicle

/**
 * Multi-vehicle profile persisted in SQLite (`vehicles` table).
 * Separates trips, fuel stats, AI reports, and maintenance history per vehicle.
 */
data class VehicleProfile(
    val id: Long = 0L,
    val name: String,
    val modelYear: String = "",
    val engineDisplacementLiters: Float = 1.6f,
    val fuelPricePerLiter: Float = 2.18f,
    val coolantAlertThresholdC: Int = 103,
    val batteryLowAlertThresholdV: Float = 12.2f,
    val odometerKm: Double = 0.0,
    val obdMacAddress: String? = null,
    val vin: String? = null,
    val tankCapacityLiters: Float = 55f,
    val vehicleWeightKg: Float = 1300f,
    val isActive: Boolean = false,
    val createdAtMs: Long = System.currentTimeMillis()
)

package com.hussain.carmind.domain.trip

/**
 * Offline diagnostic assessment badge assigned automatically at trip completion.
 */
enum class TripHealthStatus(val titleArabic: String) {
    HEALTHY("سليم"),
    WATCH("متابعة"),
    WARNING("تنبيه");

    companion object {
        fun fromStored(raw: String?): TripHealthStatus =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: HEALTHY
    }
}

/**
 * Lifecycle state of [com.hussain.carmind.service.TripRecorderManager].
 */
enum class TripRecorderPhase {
    IDLE,
    RECORDING,
    PAUSED_WAITING_RESUME
}

/**
 * Real-time summary of an active or paused trip session.
 */
data class LiveTripState(
    val phase: TripRecorderPhase = TripRecorderPhase.IDLE,
    val activeStartTimeMs: Long = 0L,
    val durationSeconds: Int = 0,
    val idleSeconds: Int = 0,
    val distanceKm: Float = 0f,
    val totalFuelLiters: Float = 0f,
    val idleFuelLiters: Float = 0f,
    val fuelCostSar: Float = 0f,
    val avgFuelEconomyKmPerL: Float = 0f,
    val instantFuelFlowLPerH: Float = 0f,
    val isDfcoActive: Boolean = false,
    val resumeCountdownSeconds: Int = 0,
    val sampleCount: Int = 0,
    val liveHealthStatus: TripHealthStatus = TripHealthStatus.HEALTHY
)

/**
 * Full persistent record of a completed driving trip stored in SQLite (`trips` table).
 */
data class TripRecord(
    val id: Long = 0L,
    val startTimeMs: Long,
    val endTimeMs: Long,
    val distanceKm: Float,
    val durationSeconds: Int,
    val idleSeconds: Int,
    val totalFuelLiters: Float,
    val idleFuelLiters: Float,
    val fuelCostSar: Float,
    val avgFuelEconomyKmPerL: Float,
    val maxFuelEconomyKmPerL: Float,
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
    val maxEngineLoad: Float,
    val avgStft: Float,
    val avgLtft: Float,
    val harshAccelCount: Int,
    val harshBrakeCount: Int,
    val overspeedCount: Int,
    val overspeedSeconds: Int,
    val highRpmSeconds: Int,
    val co2Kg: Float,
    val safeScore: Int,
    val ecoScore: Int,
    val healthStatus: TripHealthStatus,
    val healthReasons: List<String>,
    val aiSummaryJson: String,
    val aiAnalyzed: Boolean = false,
    val isSimulated: Boolean = false,
    val vehicleId: Long = 1L,
    val vehicleName: String = "",
    val dtcCodes: List<String> = emptyList()
)

/**
 * Downsampled 3-second telemetry point stored in SQLite (`trip_samples` table) and auto-pruned after 30 days.
 */
data class TripSample(
    val id: Long = 0L,
    val tripId: Long = 0L,
    val timestampMs: Long,
    val speedKmh: Int,
    val rpm: Int,
    val coolantC: Int,
    val stft: Float,
    val ltft: Float,
    val mafGs: Float,
    val engineLoad: Float,
    val fuelEconomyKmPerL: Float,
    val batteryVoltage: Float = 0f,
    val intakeAirTempC: Int = 0,
    val throttlePos: Float = 0f,
    val transmissionTempC: Float? = null
)

/**
 * Notable driving event captured at a recorded GPS route point.
 */
enum class TripRouteEventType(val titleArabic: String) {
    NONE("عادي"),
    HARD_BRAKE("كبح حاد"),
    RAPID_ACCEL("تسارع مفاجئ"),
    SPEEDING("تجاوز السرعة");

    companion object {
        fun fromStored(raw: String?): TripRouteEventType =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: NONE
    }
}

/**
 * GPS coordinate paired with live OBD-II telemetry and driving events (`trip_route_points` table, auto-pruned after 30 days).
 */
data class TripRoutePoint(
    val id: Long = 0L,
    val tripId: Long = 0L,
    val timestampMs: Long,
    val lat: Double,
    val lng: Double,
    val speedKmh: Int,
    val rpm: Int,
    val coolantTemp: Int,
    val fuelEconomy: Float,
    val eventType: TripRouteEventType = TripRouteEventType.NONE
)

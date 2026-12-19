package com.hussain.carmind.domain.model

/**
 * Immutable snapshot of live vehicle OBD-II telemetry parameters.
 */
data class VehicleTelemetry(
    val rpm: Int = 0,
    val speed: Int = 0,
    val coolantTemp: Int = 0,
    val stft: Float = 0f,
    val ltft: Float = 0f,
    val maf: Float = 0f,
    val batteryVoltage: Float = 0f,
    val fuelEconomy: Float = 0f,
    val throttlePosition: Float = 0f,
    val engineLoad: Float = 0f,
    val intakeAirTemp: Int = 0,
    val timingAdvance: Float = 0f,
    val mapPressureKpa: Int = 0,
    val barometricPressureKpa: Int = 0,
    val fuelPressureKpa: Int = 0,
    val fuelRailPressureKpa: Float = 0f,
    val fuelRailGaugePressureKpa: Int = 0,
    val o2Bank1Sensor1Voltage: Float = 0f,
    val o2Bank1Sensor2Voltage: Float = 0f,
    val stftBank2: Float = 0f,
    val ltftBank2: Float = 0f,
    val catalystTemp: Float = 0f,
    val ambientAirTemp: Int = 0,
    val fuelLevelPercent: Float = 0f,
    val commandedAfr: Float = 14.7f,
    val acceleratorPedalPercent: Float = 0f,
    val controlModuleVoltage: Float = 0f,
    val engineRunTimeSeconds: Int = 0,
    val distanceWithMilKm: Int = 0,
    val distanceSinceClearKm: Int = 0,
    val absoluteLoadPercent: Float = 0f,
    val customPidValues: Map<String, Float> = emptyMap(),
    val timestampMillis: Long = 0L,
    val responsePingMs: Int = 0
)

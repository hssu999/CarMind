package com.hussain.carmind.ui.state

import com.hussain.carmind.data.obd.FuelEconomyCalculator
import com.hussain.carmind.data.preferences.CarMindPreferences
import com.hussain.carmind.data.preferences.MafCalculationMode
import com.hussain.carmind.domain.model.VehicleTelemetry
import kotlin.math.abs

enum class TelemetrySeverity {
    INACTIVE,
    OPTIMAL,
    NORMAL,
    WARNING,
    DANGER
}

enum class SensorCategory(val arabicLabel: String) {
    ALL("الكل"),
    PINNED("المثبتة"),
    ENGINE_FUEL("المحرك والوقود"),
    THERMAL_ELECTRICAL("الحرارة والكهرباء"),
    PRESSURE_DIAGNOSTICS("الضغوط والتشخيص"),
    CUSTOM_PIDS("PIDs مخصصة")
}

data class DerivedTelemetryMetrics(
    val effectiveMafGramsPerSec: Float = 0f,
    val estimatedMafFromDisplacement: Float = 0f,
    val isUsingEstimatedMaf: Boolean = false,
    val fuelFlowLitersPerHour: Float = 0f,
    val fuelEconomyKmPerL: Float = 0f,
    val tripAvgFuelEconomyKmPerL: Float = 0f,
    val fuelConsumptionLPer100Km: Float = 0f,
    val fuelCostPerHour: Float = 0f,
    val fuelCostPer100Km: Float = 0f,
    val totalFuelTrimPercent: Float = 0f,
    val estimatedPowerHp: Float = 0f,
    val estimatedTorqueNm: Float = 0f,
    val rpmSeverity: TelemetrySeverity = TelemetrySeverity.INACTIVE,
    val speedSeverity: TelemetrySeverity = TelemetrySeverity.INACTIVE,
    val coolantSeverity: TelemetrySeverity = TelemetrySeverity.INACTIVE,
    val stftSeverity: TelemetrySeverity = TelemetrySeverity.INACTIVE,
    val ltftSeverity: TelemetrySeverity = TelemetrySeverity.INACTIVE,
    val mafSeverity: TelemetrySeverity = TelemetrySeverity.INACTIVE,
    val batterySeverity: TelemetrySeverity = TelemetrySeverity.INACTIVE,
    val overallHealth: TelemetrySeverity = TelemetrySeverity.INACTIVE
)

/**
 * Pure domain/UI calculation helpers for telemetry severities, MAF speed-density estimation,
 * fuel flow, L/100km conversion, fuel cost, and estimated crank power/torque.
 */
object TelemetryAnalytics {

    private const val STOICHIOMETRIC_AFR_GASOLINE = 14.7f
    private const val GASOLINE_DENSITY_G_PER_L = 745f
    private const val SECONDS_PER_HOUR = 3600f
    private const val AIR_DENSITY_G_PER_LITER = 1.184f

    fun compute(
        telemetry: VehicleTelemetry,
        preferences: CarMindPreferences,
        isConnected: Boolean,
        tripAvgFuelEconomyKmPerL: Float = 0f
    ): DerivedTelemetryMetrics {
        val estimatedMaf = estimateMafFromDisplacement(
            rpm = telemetry.rpm,
            displacementLiters = preferences.engineDisplacementLiters,
            volumetricEfficiencyPercent = preferences.mafVolumetricEfficiencyPercent,
            calibrationFactor = preferences.mafCalibrationFactor
        )

        val (effectiveMaf, usingEstimated) = when (preferences.mafCalculationMode) {
            MafCalculationMode.DIRECT_SENSOR -> {
                FuelEconomyCalculator.roundToTwoDecimals(
                    (telemetry.maf * preferences.mafCalibrationFactor).coerceAtLeast(0f)
                ) to false
            }
            MafCalculationMode.ESTIMATED_SPEED_DENSITY -> {
                estimatedMaf to true
            }
            MafCalculationMode.HYBRID_AUTO -> {
                if (telemetry.maf > 0.05f) {
                    FuelEconomyCalculator.roundToTwoDecimals(
                        telemetry.maf * preferences.mafCalibrationFactor
                    ) to false
                } else {
                    estimatedMaf to (telemetry.rpm > 0)
                }
            }
        }

        val fuelFlowLitersPerHour = if (effectiveMaf > 0.05f) {
            FuelEconomyCalculator.roundToTwoDecimals(
                (effectiveMaf * SECONDS_PER_HOUR) / (STOICHIOMETRIC_AFR_GASOLINE * GASOLINE_DENSITY_G_PER_L)
            )
        } else {
            0f
        }

        val fuelEconomyKmPerL = FuelEconomyCalculator.calculateKmPerLiter(
            speedKmh = telemetry.speed,
            mafGramsPerSec = effectiveMaf
        )

        val fuelConsumptionLPer100Km = if (fuelEconomyKmPerL > 0f) {
            FuelEconomyCalculator.roundToSingleDecimal(100f / fuelEconomyKmPerL)
        } else {
            0f
        }

        val fuelCostPerHour = FuelEconomyCalculator.roundToTwoDecimals(
            fuelFlowLitersPerHour * preferences.fuelPricePerLiter
        )

        val fuelCostPer100Km = if (fuelConsumptionLPer100Km > 0f) {
            FuelEconomyCalculator.roundToTwoDecimals(
                fuelConsumptionLPer100Km * preferences.fuelPricePerLiter
            )
        } else {
            0f
        }

        val totalTrim = FuelEconomyCalculator.roundToSingleDecimal(telemetry.stft + telemetry.ltft)

        // Estimated mechanical power (HP) and torque (N·m) from MAF airflow & RPM
        val estimatedPowerHp = if (telemetry.rpm > 0 && effectiveMaf > 0.5f) {
            FuelEconomyCalculator.roundToSingleDecimal((effectiveMaf * 1.25f).coerceIn(0f, 900f))
        } else {
            0f
        }
        val estimatedTorqueNm = if (telemetry.rpm >= 400 && estimatedPowerHp > 0.2f) {
            val powerKw = estimatedPowerHp * 0.7457f
            FuelEconomyCalculator.roundToSingleDecimal(((powerKw * 9549f) / telemetry.rpm).coerceIn(0f, 1200f))
        } else {
            0f
        }

        if (!isConnected) {
            return DerivedTelemetryMetrics(
                effectiveMafGramsPerSec = effectiveMaf,
                estimatedMafFromDisplacement = estimatedMaf,
                isUsingEstimatedMaf = usingEstimated,
                fuelFlowLitersPerHour = fuelFlowLitersPerHour,
                fuelEconomyKmPerL = fuelEconomyKmPerL,
                tripAvgFuelEconomyKmPerL = tripAvgFuelEconomyKmPerL,
                fuelConsumptionLPer100Km = fuelConsumptionLPer100Km,
                fuelCostPerHour = fuelCostPerHour,
                fuelCostPer100Km = fuelCostPer100Km,
                totalFuelTrimPercent = totalTrim,
                estimatedPowerHp = estimatedPowerHp,
                estimatedTorqueNm = estimatedTorqueNm
            )
        }

        val rpmSev = evaluateRpm(telemetry.rpm)
        val speedSev = evaluateSpeed(telemetry.speed)
        val coolantSev = evaluateCoolant(telemetry.coolantTemp)
        val stftSev = evaluateFuelTrim(telemetry.stft)
        val ltftSev = evaluateFuelTrim(telemetry.ltft)
        val mafSev = evaluateMaf(effectiveMaf, preferences.engineDisplacementLiters)
        val batterySev = evaluateBattery(telemetry.batteryVoltage)

        val criticalChecks = listOf(coolantSev, batterySev, stftSev, ltftSev, rpmSev)
        val overall = when {
            criticalChecks.any { it == TelemetrySeverity.DANGER } -> TelemetrySeverity.DANGER
            criticalChecks.any { it == TelemetrySeverity.WARNING } -> TelemetrySeverity.WARNING
            coolantSev == TelemetrySeverity.OPTIMAL && batterySev == TelemetrySeverity.OPTIMAL ->
                TelemetrySeverity.OPTIMAL
            else -> TelemetrySeverity.NORMAL
        }

        return DerivedTelemetryMetrics(
            effectiveMafGramsPerSec = effectiveMaf,
            estimatedMafFromDisplacement = estimatedMaf,
            isUsingEstimatedMaf = usingEstimated,
            fuelFlowLitersPerHour = fuelFlowLitersPerHour,
            fuelEconomyKmPerL = fuelEconomyKmPerL,
            tripAvgFuelEconomyKmPerL = tripAvgFuelEconomyKmPerL,
            fuelConsumptionLPer100Km = fuelConsumptionLPer100Km,
            fuelCostPerHour = fuelCostPerHour,
            fuelCostPer100Km = fuelCostPer100Km,
            totalFuelTrimPercent = totalTrim,
            estimatedPowerHp = estimatedPowerHp,
            estimatedTorqueNm = estimatedTorqueNm,
            rpmSeverity = rpmSev,
            speedSeverity = speedSev,
            coolantSeverity = coolantSev,
            stftSeverity = stftSev,
            ltftSeverity = ltftSev,
            mafSeverity = mafSev,
            batterySeverity = batterySev,
            overallHealth = overall
        )
    }

    fun estimateMafFromDisplacement(
        rpm: Int,
        displacementLiters: Float,
        volumetricEfficiencyPercent: Int,
        calibrationFactor: Float
    ): Float {
        if (rpm <= 0) return 0f
        val rpmNormalized = ((rpm - 700f) / 4500f).coerceIn(0f, 1f)
        val loadFraction = 0.34f + (rpmNormalized * 0.54f)
        val litersPerSecond = (displacementLiters * rpm) / 120f
        val veFraction = volumetricEfficiencyPercent / 100f
        val estimated = litersPerSecond * veFraction * loadFraction * AIR_DENSITY_G_PER_LITER * calibrationFactor
        return FuelEconomyCalculator.roundToTwoDecimals(estimated.coerceIn(0f, 300f))
    }

    fun evaluateRpm(rpm: Int): TelemetrySeverity = when {
        rpm <= 0 -> TelemetrySeverity.INACTIVE
        rpm >= 6000 -> TelemetrySeverity.DANGER
        rpm >= 4500 -> TelemetrySeverity.WARNING
        else -> TelemetrySeverity.NORMAL
    }

    fun evaluateSpeed(speed: Int): TelemetrySeverity = when {
        speed <= 0 -> TelemetrySeverity.NORMAL
        speed >= 160 -> TelemetrySeverity.DANGER
        speed >= 130 -> TelemetrySeverity.WARNING
        else -> TelemetrySeverity.NORMAL
    }

    fun evaluateCoolant(tempC: Int): TelemetrySeverity = when {
        tempC >= 113 -> TelemetrySeverity.DANGER
        tempC >= 105 -> TelemetrySeverity.WARNING
        tempC in 60..104 -> TelemetrySeverity.OPTIMAL
        else -> TelemetrySeverity.NORMAL
    }

    fun evaluateFuelTrim(trimPercent: Float): TelemetrySeverity {
        val magnitude = abs(trimPercent)
        return when {
            magnitude > 10f -> TelemetrySeverity.DANGER
            magnitude > 5f -> TelemetrySeverity.WARNING
            else -> TelemetrySeverity.OPTIMAL
        }
    }

    fun evaluateMaf(mafGramsPerSec: Float, displacementLiters: Float): TelemetrySeverity {
        if (mafGramsPerSec <= 0f) return TelemetrySeverity.INACTIVE
        val highThreshold = (displacementLiters * 45f).coerceAtLeast(45f)
        return when {
            mafGramsPerSec > highThreshold * 1.15f -> TelemetrySeverity.WARNING
            else -> TelemetrySeverity.NORMAL
        }
    }

    fun evaluateBattery(voltage: Float): TelemetrySeverity = when {
        voltage <= 0f -> TelemetrySeverity.INACTIVE
        voltage < 11.8f || voltage > 15.0f -> TelemetrySeverity.DANGER
        voltage < 12.4f || voltage > 14.6f -> TelemetrySeverity.WARNING
        else -> TelemetrySeverity.OPTIMAL
    }
}

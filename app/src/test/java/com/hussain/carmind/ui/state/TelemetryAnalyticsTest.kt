package com.hussain.carmind.ui.state

import com.hussain.carmind.data.preferences.CarMindPreferences
import com.hussain.carmind.data.preferences.MafCalculationMode
import com.hussain.carmind.domain.model.VehicleTelemetry
import com.hussain.carmind.ui.common.CarBidi
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TelemetryAnalyticsTest {

    @Test
    fun `direct maf mode computes fuel flow, economy, consumption, and cost accurately`() {
        val telemetry = VehicleTelemetry(
            rpm = 2200,
            speed = 80,
            coolantTemp = 90,
            stft = -3.5f,
            ltft = 2.0f,
            maf = 12.0f,
            batteryVoltage = 14.1f
        )
        val prefs = CarMindPreferences(
            engineDisplacementLiters = 1.6f,
            fuelPricePerLiter = 2.18f,
            mafCalculationMode = MafCalculationMode.DIRECT_SENSOR,
            mafCalibrationFactor = 1.0f
        )

        val derived = TelemetryAnalytics.compute(telemetry, prefs, isConnected = true)

        assertFalse(derived.isUsingEstimatedMaf)
        assertEquals(12.0f, derived.effectiveMafGramsPerSec, 0.01f)
        assertTrue(derived.fuelFlowLitersPerHour > 3.5f)
        assertTrue(derived.fuelEconomyKmPerL > 15f)
        assertTrue(derived.fuelConsumptionLPer100Km in 4.0f..7.5f)
        assertEquals(derived.fuelFlowLitersPerHour * 2.18f, derived.fuelCostPerHour, 0.05f)
        assertEquals(-1.5f, derived.totalFuelTrimPercent, 0.01f)
        assertEquals(TelemetrySeverity.OPTIMAL, derived.coolantSeverity)
        assertEquals(TelemetrySeverity.OPTIMAL, derived.batterySeverity)
        assertEquals(TelemetrySeverity.OPTIMAL, derived.stftSeverity)
        assertEquals(TelemetrySeverity.OPTIMAL, derived.overallHealth)
    }

    @Test
    fun `hybrid auto falls back to engine displacement estimation when sensor maf is zero`() {
        val telemetry = VehicleTelemetry(
            rpm = 2500,
            speed = 60,
            coolantTemp = 92,
            maf = 0f,
            batteryVoltage = 13.9f
        )
        val prefs = CarMindPreferences(
            engineDisplacementLiters = 1.6f,
            mafCalculationMode = MafCalculationMode.HYBRID_AUTO,
            mafVolumetricEfficiencyPercent = 85
        )

        val derived = TelemetryAnalytics.compute(telemetry, prefs, isConnected = true)

        assertTrue(derived.isUsingEstimatedMaf)
        assertTrue(derived.effectiveMafGramsPerSec > 5f)
        assertEquals(derived.estimatedMafFromDisplacement, derived.effectiveMafGramsPerSec, 0.01f)
        assertTrue(derived.fuelEconomyKmPerL > 0f)
    }

    @Test
    fun `danger thresholds trigger crimson overall health`() {
        val overheating = VehicleTelemetry(
            rpm = 6200,
            speed = 110,
            coolantTemp = 116,
            stft = 12.5f,
            ltft = 4.0f,
            maf = 40f,
            batteryVoltage = 11.4f
        )
        val derived = TelemetryAnalytics.compute(
            telemetry = overheating,
            preferences = CarMindPreferences(),
            isConnected = true
        )

        assertEquals(TelemetrySeverity.DANGER, derived.coolantSeverity)
        assertEquals(TelemetrySeverity.DANGER, derived.batterySeverity)
        assertEquals(TelemetrySeverity.DANGER, derived.stftSeverity)
        assertEquals(TelemetrySeverity.DANGER, derived.rpmSeverity)
        assertEquals(TelemetrySeverity.DANGER, derived.overallHealth)
    }

    @Test
    fun `negative fuel trim stays isolated in LTR for Arabic RTL rendering`() {
        val formatted = CarBidi.formatSignedDecimal(-3.5f, 1, "%")
        assertTrue(formatted.startsWith("\u2066-3.5%"))
        assertTrue(formatted.endsWith("\u2069"))
    }
}

package com.hussain.carmind.data.obd

import com.hussain.carmind.domain.obd.CustomPidDefinition
import com.hussain.carmind.domain.obd.CustomPidPollingTier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ObdPollingSchedulerTest {

    @Test
    fun `standard command classification assigns dynamic sensors fast and thermal slow`() {
        assertEquals(PollingTier.FAST, ObdPollingScheduler.classifyStandardCommand(Elm327Protocol.CMD_RPM))
        assertEquals(PollingTier.FAST, ObdPollingScheduler.classifyStandardCommand(Elm327Protocol.CMD_SPEED))
        assertEquals(PollingTier.FAST, ObdPollingScheduler.classifyStandardCommand(Elm327Protocol.CMD_THROTTLE_POS))

        assertEquals(PollingTier.BALANCED, ObdPollingScheduler.classifyStandardCommand(Elm327Protocol.CMD_MAF))
        assertEquals(PollingTier.BALANCED, ObdPollingScheduler.classifyStandardCommand(Elm327Protocol.CMD_MAP_PRESSURE))

        assertEquals(PollingTier.SLOW, ObdPollingScheduler.classifyStandardCommand(Elm327Protocol.CMD_COOLANT_TEMP))
        assertEquals(PollingTier.SLOW, ObdPollingScheduler.classifyStandardCommand(Elm327Protocol.CMD_BATTERY_VOLTAGE))
        assertEquals(PollingTier.SLOW, ObdPollingScheduler.classifyStandardCommand(Elm327Protocol.CMD_LTFT_BANK1))
    }

    @Test
    fun `custom TFT PID defaults to SLOW and honors user override`() {
        val tftAuto = CustomPidDefinition(
            id = 1L,
            name = "حرارة القير (TFT)",
            unit = "°C",
            header = "7E0",
            commandHex = "2101",
            formula = "C-43",
            pollingTier = CustomPidPollingTier.AUTO
        )
        assertEquals(PollingTier.SLOW, ObdPollingScheduler.classifyCustomPid(tftAuto))

        val tftFastOverride = tftAuto.copy(pollingTier = CustomPidPollingTier.FAST)
        assertEquals(PollingTier.FAST, ObdPollingScheduler.classifyCustomPid(tftFastOverride))
    }

    @Test
    fun `scheduler throttles slow and balanced tiers while keeping fast unthrottled`() {
        val scheduler = ObdPollingScheduler()
        val baseIntervalMs = 250L

        assertTrue(scheduler.shouldPoll("010C", PollingTier.FAST, 1000L, baseIntervalMs, isFirstTime = false))
        scheduler.recordPolled("010C", 1000L)
        assertTrue(scheduler.shouldPoll("010C", PollingTier.FAST, 1050L, baseIntervalMs, isFirstTime = false))

        assertTrue(scheduler.shouldPoll("0105", PollingTier.SLOW, 1000L, baseIntervalMs, isFirstTime = false))
        scheduler.recordPolled("0105", 1000L)
        // SLOW tier requiredGap = max(250 * 12, 1800) = 3000ms
        assertFalse(scheduler.shouldPoll("0105", PollingTier.SLOW, 2500L, baseIntervalMs, isFirstTime = false))
        assertTrue(scheduler.shouldPoll("0105", PollingTier.SLOW, 4000L, baseIntervalMs, isFirstTime = false))

        // Turbo mode only polls FAST tier
        assertFalse(
            scheduler.shouldPoll(
                key = "0105",
                tier = PollingTier.SLOW,
                nowMs = 5000L,
                baseIntervalMs = baseIntervalMs,
                isFirstTime = false,
                highSpeedTurbo = true
            )
        )

        scheduler.reset()
        assertTrue(scheduler.shouldPoll("0105", PollingTier.SLOW, 1100L, baseIntervalMs, isFirstTime = false))
    }
}

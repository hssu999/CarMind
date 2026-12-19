package com.hussain.carmind.data.obd

import com.hussain.carmind.core.coroutines.DispatcherProvider
import com.hussain.carmind.domain.obd.ObdConnectionState
import com.hussain.carmind.domain.obd.ObdError
import com.hussain.carmind.domain.obd.ObdException
import kotlin.math.abs
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class MockObdEngineTest {

    private fun testDispatcherProvider(scope: TestScope): DispatcherProvider {
        val dispatcher = StandardTestDispatcher(scope.testScheduler)
        return object : DispatcherProvider {
            override val main: CoroutineDispatcher = dispatcher
            override val io: CoroutineDispatcher = dispatcher
            override val default: CoroutineDispatcher = dispatcher
        }
    }

    @Test
    fun `discovery populates realistic mock OBD devices`() = runTest {
        val engine = MockObdEngine(
            dispatcherProvider = testDispatcherProvider(this),
            pollingIntervalMs = 200L
        )
        try {
            val result = engine.startDeviceDiscovery()
            assertTrue(result.isSuccess)
            assertFalse(engine.isDiscovering.value)
            assertTrue(engine.discoveredDevices.value.isNotEmpty())
            assertTrue(engine.discoveredDevices.value.all { it.isLikelyObdAdapter })
        } finally {
            engine.release()
        }
    }

    @Test
    fun `connect runs initialization and emits smooth evolving telemetry`() = runTest {
        val engine = MockObdEngine(
            dispatcherProvider = testDispatcherProvider(this),
            pollingIntervalMs = 200L
        )
        try {
            val connectResult = engine.connect()
            assertTrue(connectResult.isSuccess)
            assertTrue(engine.connectionState.value is ObdConnectionState.Connected)

            val samples = mutableListOf(engine.telemetry.value)
            repeat(80) { // ~16 seconds into cycle (covers idle -> smooth acceleration)
                advanceTimeBy(200L)
                runCurrent()
                samples.add(engine.telemetry.value)
            }

            // Check idle and acceleration realism
            assertTrue(samples.first().rpm in 680..950)
            assertTrue(samples.any { it.speed > 20 })
            assertTrue(samples.any { it.fuelEconomy > 0f })
            assertTrue(samples.all { it.coolantTemp in 60..115 })
            assertTrue(samples.all { it.batteryVoltage in 13.5f..14.5f })

            // Verify smoothness between adjacent 200ms samples (no abrupt jumps)
            for (i in 1 until samples.size) {
                val speedDelta = abs(samples[i].speed - samples[i - 1].speed)
                assertTrue("Speed jumped too abruptly: $speedDelta km/h", speedDelta <= 6)
            }

            // Verify raw command handling while connected
            val atrV = engine.sendRawCommand("ATRV")
            assertTrue(atrV.isSuccess)
            assertTrue(atrV.getOrThrow().endsWith("V"))

            engine.disconnect()
            assertEquals(ObdConnectionState.Disconnected, engine.connectionState.value)

            val disconnectedCmd = engine.sendRawCommand("010C")
            assertTrue(disconnectedCmd.isFailure)
            val err = (disconnectedCmd.exceptionOrNull() as? ObdException)?.error
            assertEquals(ObdError.NotConnected, err)
        } finally {
            engine.release()
        }
    }
}

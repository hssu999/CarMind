package com.hussain.carmind.data.preferences

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.hussain.carmind.core.coroutines.DispatcherProvider
import java.io.File
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

@OptIn(ExperimentalCoroutinesApi::class)
class DataStoreUserPreferencesRepositoryTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private fun testDispatcherProvider(scope: TestScope): DispatcherProvider {
        val dispatcher = StandardTestDispatcher(scope.testScheduler)
        return object : DispatcherProvider {
            override val main: CoroutineDispatcher = dispatcher
            override val io: CoroutineDispatcher = dispatcher
            override val default: CoroutineDispatcher = dispatcher
        }
    }

    @Test
    fun `preferences persist engine mode, device, clamped polling interval, and auto reconnect`() =
        runTest {
            val dataStore = PreferenceDataStoreFactory.create(
                scope = backgroundScope,
                produceFile = { File(tempFolder.newFolder(), "test_carmind.preferences_pb") }
            )
            val repository = DataStoreUserPreferencesRepository(
                dataStore = dataStore,
                dispatcherProvider = testDispatcherProvider(this)
            )

            val initial = repository.preferences.first()
            assertEquals(ObdEngineMode.MOCK, initial.engineMode)
            assertNull(initial.lastDeviceAddress)
            assertEquals(CarMindPreferences.DEFAULT_POLLING_INTERVAL_MS, initial.pollingIntervalMs)
            assertEquals("", initial.geminiApiKey)
            assertEquals(CarMindPreferences.DEFAULT_ENGINE_DISPLACEMENT_LITERS, initial.engineDisplacementLiters, 0.001f)
            assertEquals(CarMindPreferences.DEFAULT_FUEL_PRICE_PER_LITER, initial.fuelPricePerLiter, 0.001f)
            assertEquals(MafCalculationMode.DIRECT_SENSOR, initial.mafCalculationMode)
            assertEquals(CarMindPreferences.DEFAULT_VOLUMETRIC_EFFICIENCY_PERCENT, initial.mafVolumetricEfficiencyPercent)
            assertEquals(CarMindPreferences.DEFAULT_MAF_CALIBRATION_FACTOR, initial.mafCalibrationFactor, 0.001f)
            assertEquals(emptySet<String>(), initial.pinnedSensorIds)

            repository.setEngineMode(ObdEngineMode.BLUETOOTH)
            repository.setLastConnectedDevice("00:1D:A5:68:98:8B", "Vgate vLinker FS")
            repository.setPollingIntervalMs(25L) // Should clamp to MIN_POLLING_INTERVAL_MS
            repository.setAutoReconnect(false)
            repository.setGeminiApiKey("  AIzaTestKey123  ")
            repository.setEngineDisplacementLiters(2.0f)
            repository.setFuelPricePerLiter(2.33f)
            repository.setMafCalculationMode(MafCalculationMode.HYBRID_AUTO)
            repository.setMafVolumetricEfficiencyPercent(150) // Should clamp to MAX_VOLUMETRIC_EFFICIENCY_PERCENT
            repository.setMafCalibrationFactor(1.12f)
            repository.togglePinnedSensor("rpm")
            repository.togglePinnedSensor("coolant")

            val updated = repository.preferences.first()
            assertEquals(ObdEngineMode.BLUETOOTH, updated.engineMode)
            assertEquals("00:1D:A5:68:98:8B", updated.lastDeviceAddress)
            assertEquals("Vgate vLinker FS", updated.lastDeviceName)
            assertEquals(CarMindPreferences.MIN_POLLING_INTERVAL_MS, updated.pollingIntervalMs)
            assertFalse(updated.autoReconnect)
            assertEquals("AIzaTestKey123", updated.geminiApiKey)
            assertEquals(2.0f, updated.engineDisplacementLiters, 0.001f)
            assertEquals(2.33f, updated.fuelPricePerLiter, 0.001f)
            assertEquals(MafCalculationMode.HYBRID_AUTO, updated.mafCalculationMode)
            assertEquals(
                CarMindPreferences.MAX_VOLUMETRIC_EFFICIENCY_PERCENT,
                updated.mafVolumetricEfficiencyPercent
            )
            assertEquals(1.12f, updated.mafCalibrationFactor, 0.001f)
            assertEquals(setOf("rpm", "coolant"), updated.pinnedSensorIds)

            repository.togglePinnedSensor("rpm")
            repository.clearLastConnectedDevice()
            val cleared = repository.preferences.first()
            assertNull(cleared.lastDeviceAddress)
            assertNull(cleared.lastDeviceName)
            assertEquals(setOf("coolant"), cleared.pinnedSensorIds)
        }
}

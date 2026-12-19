package com.hussain.carmind.ui.state

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.hussain.carmind.core.coroutines.DispatcherProvider
import com.hussain.carmind.data.obd.MockObdEngine
import com.hussain.carmind.data.preferences.DataStoreUserPreferencesRepository
import com.hussain.carmind.data.preferences.MafCalculationMode
import com.hussain.carmind.data.preferences.ObdEngineMode
import com.hussain.carmind.domain.model.VehicleTelemetry
import com.hussain.carmind.domain.obd.ObdConnectionState
import com.hussain.carmind.domain.obd.ObdDevice
import com.hussain.carmind.domain.obd.ObdEngine
import com.hussain.carmind.ui.viewmodel.CarMindViewModel
import java.io.File
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

@OptIn(ExperimentalCoroutinesApi::class)
class CarMindViewModelTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private val testDispatcher = StandardTestDispatcher()

    private fun testDispatcherProvider(): DispatcherProvider = object : DispatcherProvider {
        override val main: CoroutineDispatcher = testDispatcher
        override val io: CoroutineDispatcher = testDispatcher
        override val default: CoroutineDispatcher = testDispatcher
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `viewModel manages navigation, monitor search and pin, mock activation, and settings persistence`() =
        runTest(testDispatcher) {
            Dispatchers.setMain(testDispatcher)
            val dispatchers = testDispatcherProvider()
            val dataStore = PreferenceDataStoreFactory.create(
                scope = backgroundScope,
                produceFile = { File(tempFolder.newFolder(), "vm_test.preferences_pb") }
            )
            val repository = DataStoreUserPreferencesRepository(dataStore, dispatchers)
            val mockEngine = MockObdEngine(dispatchers, pollingIntervalMs = 200L)
            val fakeBluetoothEngine = FakeBluetoothObdEngine()

            val viewModel = CarMindViewModel(
                userPreferencesRepository = repository,
                engineProvider = { mode ->
                    when (mode) {
                        ObdEngineMode.MOCK -> mockEngine
                        ObdEngineMode.BLUETOOTH -> fakeBluetoothEngine
                    }
                },
                dispatcherProvider = dispatchers,
                autoStartMockOnInit = false,
                nanoClock = System::nanoTime
            )

            val collectJob = backgroundScope.launch { viewModel.uiState.collect {} }
            try {
                runCurrent()
                advanceTimeBy(100L)
                runCurrent()
                assertEquals(CarMindDestination.HOME, viewModel.uiState.value.currentDestination)
                assertFalse(viewModel.uiState.value.isConnected)

                // Activate Mock Mode and connect (MockObdEngine init takes ~180 + 7*45 + 250ms)
                viewModel.onAction(CarMindAction.ActivateMockModeAndConnect)
                advanceTimeBy(1_000L)
                runCurrent()
                assertTrue(viewModel.uiState.value.isMockMode)
                assertTrue(viewModel.uiState.value.isConnected)

                // Navigate to Live Monitor, search & pin Coolant
                viewModel.onAction(CarMindAction.SelectDiagnosticsTab(DiagnosticsTab.MONITOR, navigateToHub = true))
                viewModel.onAction(CarMindAction.TogglePinSensor(SensorCatalog.ID_COOLANT))
                viewModel.onAction(CarMindAction.UpdateMonitorQuery("010C"))
                advanceTimeBy(250L)
                runCurrent()
                val filtered = viewModel.uiState.value.monitorSensors
                assertEquals(1, filtered.size)
                assertEquals(SensorCatalog.ID_RPM, filtered.first().id)

                viewModel.onAction(CarMindAction.UpdateMonitorQuery(""))
                advanceTimeBy(250L)
                runCurrent()
                assertEquals(
                    SensorCatalog.ID_COOLANT,
                    viewModel.uiState.value.monitorSensors.first().id
                )
                assertTrue(viewModel.uiState.value.monitorSensors.first().isPinned)

                // Update Settings and verify persistence in UiState
                viewModel.onAction(CarMindAction.UpdateGeminiApiKey("AIzaSyCarMindKey"))
                viewModel.onAction(CarMindAction.UpdateEngineDisplacement(1.8f))
                viewModel.onAction(CarMindAction.UpdateFuelPrice(2.33f))
                viewModel.onAction(CarMindAction.UpdateMafCalculationMode(MafCalculationMode.HYBRID_AUTO))
                advanceTimeBy(250L)
                runCurrent()

                val prefs = viewModel.uiState.value.preferences
                assertEquals("AIzaSyCarMindKey", prefs.geminiApiKey)
                assertEquals(1.8f, prefs.engineDisplacementLiters, 0.01f)
                assertEquals(2.33f, prefs.fuelPricePerLiter, 0.01f)
                assertEquals(MafCalculationMode.HYBRID_AUTO, prefs.mafCalculationMode)

                // Switch to Bluetooth scanning and verify Mock disconnects cleanly
                viewModel.onAction(CarMindAction.StartBluetoothScan)
                advanceTimeBy(250L)
                runCurrent()
                assertFalse(viewModel.uiState.value.isMockMode)
                assertEquals(ObdConnectionState.Disconnected, mockEngine.connectionState.value)
                assertTrue(viewModel.uiState.value.discoveredDevices.isNotEmpty())
            } finally {
                collectJob.cancel()
                mockEngine.release()
            }
        }

    private class FakeBluetoothObdEngine : ObdEngine {
        private val _connectionState = MutableStateFlow<ObdConnectionState>(ObdConnectionState.Disconnected)
        override val connectionState: StateFlow<ObdConnectionState> = _connectionState.asStateFlow()

        private val _telemetry = MutableStateFlow(VehicleTelemetry())
        override val telemetry: StateFlow<VehicleTelemetry> = _telemetry.asStateFlow()

        private val _discoveredDevices = MutableStateFlow<List<ObdDevice>>(emptyList())
        override val discoveredDevices: StateFlow<List<ObdDevice>> = _discoveredDevices.asStateFlow()

        private val _isDiscovering = MutableStateFlow(false)
        override val isDiscovering: StateFlow<Boolean> = _isDiscovering.asStateFlow()

        override suspend fun startDeviceDiscovery(): Result<Unit> {
            _discoveredDevices.value = listOf(
                ObdDevice(
                    name = "Vgate vLinker FS",
                    address = "00:1D:A5:68:98:8B",
                    isPaired = true,
                    isLikelyObdAdapter = true
                )
            )
            return Result.success(Unit)
        }

        override suspend fun stopDeviceDiscovery() {
            _isDiscovering.value = false
        }

        override suspend fun connect(deviceAddress: String): Result<Unit> = Result.success(Unit)
        override suspend fun disconnect() {
            _connectionState.value = ObdConnectionState.Disconnected
        }

        override suspend fun sendRawCommand(command: String): Result<String> = Result.success("OK")
        override fun release() = Unit
    }
}

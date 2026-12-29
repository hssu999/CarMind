package com.hussain.carmind.service

import com.hussain.carmind.core.coroutines.DispatcherProvider
import com.hussain.carmind.data.preferences.CarMindPreferences
import com.hussain.carmind.data.preferences.MafCalculationMode
import com.hussain.carmind.data.preferences.ObdEngineMode
import com.hussain.carmind.data.preferences.UserPreferencesRepository
import com.hussain.carmind.data.dashboard.DashboardDefaults
import com.hussain.carmind.domain.dashboard.DashboardConfig
import com.hussain.carmind.data.trip.TripRepository
import com.hussain.carmind.data.vehicle.VehicleRepository
import com.hussain.carmind.domain.model.VehicleTelemetry
import com.hussain.carmind.domain.obd.ObdConnectionState
import com.hussain.carmind.domain.obd.ObdDevice
import com.hussain.carmind.domain.obd.ObdEngine
import com.hussain.carmind.domain.trip.TripRecord
import com.hussain.carmind.domain.trip.TripRoutePoint
import com.hussain.carmind.domain.trip.TripSample
import com.hussain.carmind.domain.vehicle.VehicleProfile
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class TripRecorderManagerTest {

    private val testDevice = ObdDevice(
        name = "vLinker FS",
        address = "00:1D:A5:00:11:22",
        isPaired = true,
        isLikelyObdAdapter = true
    )

    @Test
    fun `short pause under grace window resumes the same trip`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val dispatchers = testDispatchers(dispatcher)
        var nowMs = 1_760_000_000_000L

        val prefsRepo = FakePrefsRepo(CarMindPreferences(engineMode = ObdEngineMode.MOCK, tripResumeGraceMinutes = 10))
        val engine = FakeObdEngine()
        val tripRepo = FakeTripRepo()
        val vehicleRepo = FakeVehicleRepo()

        val recorder = TripRecorderManager(
            userPreferencesRepository = prefsRepo,
            engineProvider = { engine },
            tripRepository = tripRepo,
            vehicleRepository = vehicleRepo,
            dispatcherProvider = dispatchers,
            clockMillis = { nowMs }
        )

        try {
            recorder.start()
            runCurrent()

            // Drive for 10 seconds
            engine.connectionStateFlow.value = ObdConnectionState.Connected(testDevice, "CAN")
            repeat(5) { i ->
                nowMs += 2_000L
                engine.telemetryFlow.value = VehicleTelemetry(rpm = 2000, speed = 60, coolantTemp = 90, maf = 15f, timestampMillis = nowMs + i)
                runCurrent()
            }

            // Brief 3-minute ignition-OFF standby
            nowMs += 1_000L
            engine.connectionStateFlow.value = ObdConnectionState.AdapterStandbyIgnitionOff(testDevice, 12.6f)
            runCurrent()

            // Resume within 3 minutes (< 10 min grace)
            nowMs += 3L * 60_000L
            engine.connectionStateFlow.value = ObdConnectionState.Connected(testDevice, "CAN")
            repeat(3) { i ->
                nowMs += 2_000L
                engine.telemetryFlow.value = VehicleTelemetry(rpm = 2200, speed = 70, coolantTemp = 92, maf = 17f, timestampMillis = nowMs + i)
                runCurrent()
            }

            recorder.finishAndSaveCurrentTripNow()
            runCurrent()

            assertEquals(1, tripRepo.savedTrips.size)
        } finally {
            recorder.release()
        }
    }

    @Test
    fun `overnight ignition-OFF standby gap automatically ends afternoon trip and starts new morning trip`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val dispatchers = testDispatchers(dispatcher)
        var nowMs = 1_760_000_000_000L

        // Even if user configured 30 min grace, hard ceiling is 20 min across standby/disconnect gaps
        val prefsRepo = FakePrefsRepo(CarMindPreferences(engineMode = ObdEngineMode.MOCK, tripResumeGraceMinutes = 30))
        val engine = FakeObdEngine()
        val tripRepo = FakeTripRepo()
        val vehicleRepo = FakeVehicleRepo()

        val recorder = TripRecorderManager(
            userPreferencesRepository = prefsRepo,
            engineProvider = { engine },
            tripRepository = tripRepo,
            vehicleRepository = vehicleRepo,
            dispatcherProvider = dispatchers,
            clockMillis = { nowMs }
        )

        try {
            recorder.start()
            runCurrent()

            // Afternoon trip
            val afternoonStart = nowMs
            engine.connectionStateFlow.value = ObdConnectionState.Connected(testDevice, "CAN")
            repeat(5) { i ->
                nowMs += 3_000L
                engine.telemetryFlow.value = VehicleTelemetry(rpm = 2100, speed = 65, coolantTemp = 91, maf = 14f, timestampMillis = nowMs + i)
                runCurrent()
            }
            val afternoonEnd = nowMs

            // Adapter enters standby overnight (12 hours later without coroutine timers firing during Doze)
            engine.connectionStateFlow.value = ObdConnectionState.AdapterStandbyIgnitionOff(testDevice, 12.4f)
            runCurrent()

            nowMs += 12L * 3600_000L // +12 hours
            val morningStart = nowMs + 3_000L
            engine.connectionStateFlow.value = ObdConnectionState.Connected(testDevice, "CAN")
            repeat(5) { i ->
                nowMs += 3_000L
                engine.telemetryFlow.value = VehicleTelemetry(rpm = 1800, speed = 50, coolantTemp = 70, maf = 11f, timestampMillis = nowMs + i)
                runCurrent()
            }

            // Afternoon trip must already be finalized as its own separate trip!
            assertEquals(1, tripRepo.savedTrips.size)
            assertTrue(tripRepo.savedTrips[0].startTimeMs in afternoonStart..(afternoonStart + 5_000L))
            assertEquals(afternoonEnd, tripRepo.savedTrips[0].endTimeMs)

            // Finalize morning trip manually -> 2 separate trips total
            recorder.finishAndSaveCurrentTripNow()
            runCurrent()

            assertEquals(2, tripRepo.savedTrips.size)
            assertTrue(tripRepo.savedTrips[1].startTimeMs >= morningStart - 1_000L)
            assertTrue(tripRepo.savedTrips[1].startTimeMs > tripRepo.savedTrips[0].endTimeMs + 10L * 3600_000L)
        } finally {
            recorder.release()
        }
    }

    private fun testDispatchers(dispatcher: CoroutineDispatcher) = object : DispatcherProvider {
        override val main: CoroutineDispatcher = dispatcher
        override val io: CoroutineDispatcher = dispatcher
        override val default: CoroutineDispatcher = dispatcher
    }

    private class FakePrefsRepo(initial: CarMindPreferences) : UserPreferencesRepository {
        override val preferences: Flow<CarMindPreferences> = MutableStateFlow(initial)
        override val dashboardConfig: Flow<DashboardConfig> = MutableStateFlow(DashboardDefaults.createDefaultDashboardConfig())
        override suspend fun setEngineMode(mode: ObdEngineMode) {}
        override suspend fun setLastConnectedDevice(address: String, name: String) {}
        override suspend fun clearLastConnectedDevice() {}
        override suspend fun setPollingIntervalMs(intervalMs: Long) {}
        override suspend fun setAutoReconnect(enabled: Boolean) {}
        override suspend fun setGeminiApiKey(apiKey: String) {}
        override suspend fun setEngineDisplacementLiters(liters: Float) {}
        override suspend fun setFuelPricePerLiter(pricePerLiter: Float) {}
        override suspend fun setMafCalculationMode(mode: MafCalculationMode) {}
        override suspend fun setMafVolumetricEfficiencyPercent(percent: Int) {}
        override suspend fun setMafCalibrationFactor(factor: Float) {}
        override suspend fun togglePinnedSensor(sensorId: String) {}
        override suspend fun setPinnedSensors(sensorIds: Set<String>) {}
        override suspend fun saveDashboardConfig(config: DashboardConfig) {}
    }

    private class FakeVehicleRepo : VehicleRepository {
        private val v = VehicleProfile(id = 1L, name = "كامري")
        override val vehicles: StateFlow<List<VehicleProfile>> = MutableStateFlow(listOf(v))
        override val activeVehicle: StateFlow<VehicleProfile> = MutableStateFlow(v)
        override suspend fun refreshVehicles() {}
        override suspend fun selectActiveVehicle(vehicleId: Long): VehicleProfile? = v
        override suspend fun saveVehicle(profile: VehicleProfile): Long = 1L
        override suspend fun deleteVehicle(vehicleId: Long): Boolean = false
        override suspend fun updateOdometer(vehicleId: Long, odometerKm: Double) {}
        override suspend fun addOdometerDistance(vehicleId: Long, addedKm: Float) {}
        override suspend fun updateVehicleVin(vehicleId: Long, vin: String) {}
        override suspend fun updateVehicleTankAndWeight(vehicleId: Long, tankCapacityLiters: Float?, vehicleWeightKg: Float?) {}
        override suspend fun updateActiveVehicleSpecs(
            engineDisplacementLiters: Float,
            fuelPricePerLiter: Float,
            coolantDangerTempC: Int,
            batteryDangerVoltage: Float,
            vehicleName: String?
        ) {}
    }

    private class FakeTripRepo : TripRepository {
        val savedTrips = mutableListOf<TripRecord>()
        private val _trips = MutableStateFlow<List<TripRecord>>(emptyList())
        override val trips: StateFlow<List<TripRecord>> = _trips.asStateFlow()
        override suspend fun refreshTrips() {}
        override suspend fun insertTripWithSamples(
            trip: TripRecord,
            samples: List<TripSample>,
            routePoints: List<TripRoutePoint>
        ): Long {
            val id = savedTrips.size + 1L
            savedTrips.add(trip.copy(id = id))
            _trips.value = savedTrips.toList()
            return id
        }
        override suspend fun getTripSamples(tripId: Long): List<TripSample> = emptyList()
        override suspend fun getTripRoutePoints(tripId: Long): List<TripRoutePoint> = emptyList()
        override suspend fun saveRoutePoints(tripId: Long, points: List<TripRoutePoint>) {}
        override suspend fun deleteTrip(tripId: Long) {}
        override suspend fun deleteSimulatedTrips(vehicleId: Long?): Int = 0
        override suspend fun markTripAiAnalyzed(tripId: Long, analyzed: Boolean) {}
        override suspend fun pruneOldSamples(maxAgeDays: Int): Int = 0
        override fun pruneOldSamplesAsync(maxAgeDays: Int) {}
        override suspend fun seedMockTrips(fuelPricePerLiter: Float, vehicleName: String, vehicleId: Long): Int = 0
    }

    private class FakeObdEngine : ObdEngine {
        val connectionStateFlow = MutableStateFlow<ObdConnectionState>(ObdConnectionState.Disconnected)
        override val connectionState: StateFlow<ObdConnectionState> = connectionStateFlow.asStateFlow()
        val telemetryFlow = MutableStateFlow(VehicleTelemetry())
        override val telemetry: StateFlow<VehicleTelemetry> = telemetryFlow.asStateFlow()
        override val discoveredDevices: StateFlow<List<ObdDevice>> = MutableStateFlow(emptyList())
        override val isDiscovering: StateFlow<Boolean> = MutableStateFlow(false)
        override suspend fun startDeviceDiscovery(): Result<Unit> = Result.success(Unit)
        override suspend fun stopDeviceDiscovery() {}
        override suspend fun connect(deviceAddress: String): Result<Unit> = Result.success(Unit)
        override suspend fun disconnect() {
            connectionStateFlow.value = ObdConnectionState.Disconnected
        }
        override suspend fun sendRawCommand(command: String): Result<String> = Result.success("OK")
        override fun release() {}
    }
}

package com.hussain.carmind.domain.obd

import com.hussain.carmind.data.preferences.BluetoothConnectionMode
import com.hussain.carmind.domain.model.VehicleTelemetry
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Contract for OBD-II telemetry engines (`MockObdEngine` and `BluetoothObdEngine`).
 * All I/O operations must execute strictly on `Dispatchers.IO`.
 */
interface ObdEngine {
    val connectionState: StateFlow<ObdConnectionState>
    val telemetry: StateFlow<VehicleTelemetry>
    val discoveredDevices: StateFlow<List<ObdDevice>>
    val isDiscovering: StateFlow<Boolean>
    val unsupportedSensorIds: StateFlow<Set<String>>
        get() = EMPTY_UNSUPPORTED_SENSORS_FLOW
    val knownSupportedSensorIds: StateFlow<Set<String>>
        get() = EMPTY_KNOWN_SUPPORTED_FLOW
    val connectionLogs: StateFlow<List<ConnectionLogEntry>>
        get() = EMPTY_CONNECTION_LOGS_FLOW

    /**
     * Seeds persisted known-supported sensor IDs for the active vehicle profile so ignition-off
     * standby or transient ECU silence never falsely marks working gauges as unsupported.
     */
    fun setKnownSupportedSensorIds(sensorIds: Set<String>) {}

    /**
     * Selects preferred Bluetooth transport mode (`AUTO`, `CLASSIC_SPP`, or `BLE_GATT`).
     */
    fun setBluetoothConnectionMode(mode: BluetoothConnectionMode) {}

    /**
     * Initiates optional manual Bluetooth Classic system bonding (`createBond`) for [deviceAddress].
     */
    suspend fun pairDevice(deviceAddress: String): Result<Unit> = Result.success(Unit)

    /**
     * Begins scanning for compatible OBD-II adapters and populates [discoveredDevices].
     */
    suspend fun startDeviceDiscovery(): Result<Unit>

    /**
     * Stops any ongoing adapter discovery.
     */
    suspend fun stopDeviceDiscovery()

    /**
     * Connects to the adapter at [deviceAddress] (optional in mock mode), runs adapter
     * initialization, and starts continuous telemetry polling.
     */
    suspend fun connect(deviceAddress: String = ""): Result<Unit>

    /**
     * Closes the active session and stops telemetry polling cleanly.
     */
    suspend fun disconnect()

    /**
     * Sends a raw AT or OBD-II command (such as `ATRV`, `0100`, or `03`) and returns
     * the cleaned adapter response.
     */
    suspend fun sendRawCommand(command: String): Result<String>

    /**
     * Reads Confirmed (Mode 03), Pending (Mode 07), and optionally Permanent (Mode 0A) DTCs
     * plus Freeze Frame data (Mode 02).
     */
    suspend fun scanDtcs(includeFreezeFrame: Boolean = true): Result<DtcScanResult> =
        Result.success(DtcScanResult())

    /**
     * Clears stored DTCs and Freeze Frame via Mode 04.
     */
    suspend fun clearDtcs(): Result<Unit> = Result.success(Unit)

    /**
     * Updates the set of sensor IDs currently visible on the active screen/page and the desired
     * polling interval so hardware OBD-II engines only poll needed PIDs at maximum speed.
     * When [pollAllActiveFast] is true (e.g. Live Charts screen), every active sensor PID is
     * polled each cycle without slow-PID throttling.
     */
    fun updatePollingConfig(
        activeSensorIds: Set<String>,
        pollingIntervalMs: Long,
        pollAllActiveFast: Boolean = false
    ) {}

    /**
     * Enables or disables high-speed performance polling (Speed 010D + RPM 010C only at maximum
     * adapter refresh rate) during active acceleration/braking tests.
     */
    fun setHighSpeedPerformanceMode(enabled: Boolean) {}

    /**
     * Supplies enabled user-defined Custom PIDs so active OBD polling and live charts/dashboard
     * keep [VehicleTelemetry.customPidValues] populated automatically.
     */
    fun updateCustomPids(pids: List<CustomPidDefinition>) {}

    /**
     * Queries a single Custom PID (switching header via `ATSH` when non-null) and evaluates its formula.
     */
    suspend fun testCustomPid(pid: CustomPidDefinition): Result<CustomPidTestResult> =
        Result.failure(UnsupportedOperationException("الوضع الحالي لا يدعم اختبار PIDs"))

    /**
     * Enables or disables Sport Mode high-frequency polling focused on RPM, Speed, TPS, Engine Load,
     * MAF/HP, and periodic Coolant Temp.
     */
    fun setSportPollingMode(enabled: Boolean) {}

    /**
     * Reads 17-character Vehicle Identification Number (Mode 09 PID 02). Returns null if unsupported.
     */
    suspend fun readVin(): Result<String?> = Result.success(null)

    /**
     * Live stream indicating whether background auto-reconnect (e.g. after ACC sleep watchdog)
     * is currently running.
     */
    val isAutoReconnecting: StateFlow<Boolean>
        get() = EMPTY_AUTO_RECONNECTING_FLOW

    /**
     * Enables or disables background standby auto-reconnect on host wakeups and unexpected drops.
     */
    fun setAutoReconnectEnabled(enabled: Boolean) {}

    /**
     * Checks link liveness immediately after head-unit / phone screen wakeup and silently triggers
     * background reconnect if the OBD channel froze during sleep or was dropped.
     */
    fun onHostWakeupCheck(lastKnownAddress: String?, forceProbe: Boolean = true) {}

    /**
     * Notifies the engine that the Android Bluetooth stack reported an ACL disconnection for
     * [deviceAddress] (e.g., vLinker entered sleep mode or vehicle ignition turned off).
     * Pauses polling and releases sockets cleanly without crashing.
     */
    fun onAdapterDisconnectedBySystem(deviceAddress: String) {}

    /**
     * Notifies the engine when the host Bluetooth adapter switches on or off so sockets and
     * polling are cleaned up or silently recovered without stale links.
     */
    fun onBluetoothAdapterStateChanged(isEnabled: Boolean) {}

    /**
     * Releases all internal resources, receivers, sockets, and coroutine scopes.
     */
    fun release()
}

private val EMPTY_UNSUPPORTED_SENSORS_FLOW: StateFlow<Set<String>> =
    MutableStateFlow<Set<String>>(emptySet()).asStateFlow()

private val EMPTY_KNOWN_SUPPORTED_FLOW: StateFlow<Set<String>> =
    MutableStateFlow<Set<String>>(emptySet()).asStateFlow()

private val EMPTY_CONNECTION_LOGS_FLOW: StateFlow<List<ConnectionLogEntry>> =
    MutableStateFlow<List<ConnectionLogEntry>>(emptyList()).asStateFlow()

private val EMPTY_AUTO_RECONNECTING_FLOW: StateFlow<Boolean> =
    MutableStateFlow(false).asStateFlow()

/**
 * Optional simulation-only capability exposed exclusively by [com.hussain.carmind.data.obd.MockObdEngine]
 * for at-home testing of DTC scanning/clearing and acceleration/braking runs.
 */
interface MockSimulationControl {
    suspend fun injectSampleDtcs()
    suspend fun triggerSimulatedPerformanceRun(extendForQuarterMile: Boolean = false)
}

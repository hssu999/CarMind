package com.hussain.carmind.data.obd

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothSocket
import android.bluetooth.le.BluetoothLeScanner
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanFilter
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import androidx.core.content.ContextCompat
import com.hussain.carmind.core.coroutines.DispatcherProvider
import com.hussain.carmind.data.preferences.BluetoothConnectionMode
import com.hussain.carmind.domain.model.VehicleTelemetry
import com.hussain.carmind.domain.obd.ConnectionLogEntry
import com.hussain.carmind.domain.obd.CustomPidDefinition
import com.hussain.carmind.domain.obd.CustomPidTestResult
import com.hussain.carmind.domain.obd.DtcScanResult
import com.hussain.carmind.domain.obd.DtcStatus
import com.hussain.carmind.domain.obd.FreezeFrameSnapshot
import com.hussain.carmind.domain.obd.ObdConnectionState
import com.hussain.carmind.domain.obd.ObdDevice
import com.hussain.carmind.domain.obd.ObdDeviceType
import com.hussain.carmind.domain.obd.ObdEngine
import com.hussain.carmind.domain.obd.ObdError
import com.hussain.carmind.domain.obd.ObdException
import java.io.IOException
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Production Bluetooth OBD-II engine supporting:
 * - Direct Bluetooth Classic SPP (`ClassicRfcommTransport`) with 6-tier RFCOMM fallback and NO mandatory pairing gate
 * - Full Bluetooth 4.0 LE GATT (`BleGattObdTransport`) with automatic ELM327 service discovery & MTU negotiation
 * - Smart Auto routing between Classic SPP and BLE GATT in the same connection attempt
 * - Simultaneous 10-second Classic + BLE discovery with MAC deduplication
 * - Timestamped live diagnostic connection logs
 *
 * All socket, GATT, discovery, and stream I/O executes strictly on [DispatcherProvider.io].
 */
class BluetoothObdEngine(
    context: Context,
    private val dispatcherProvider: DispatcherProvider,
    private val pollingIntervalMs: Long = DEFAULT_POLLING_INTERVAL_MS,
    bluetoothAdapterOverride: BluetoothAdapter? = null,
    private val clockMillis: () -> Long = System::currentTimeMillis
) : ObdEngine {

    private val appContext = context.applicationContext
    private val bluetoothAdapter: BluetoothAdapter? = bluetoothAdapterOverride
        ?: (appContext.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager)?.adapter

    private val engineScope = CoroutineScope(SupervisorJob() + dispatcherProvider.io)
    private val connectionMutex = Mutex()
    private val commandMutex = Mutex()
    private val logLock = Any()
    private val deviceListLock = Any()
    private val lastBleSeenMsByAddress = ConcurrentHashMap<String, Long>()

    private val _connectionState = MutableStateFlow<ObdConnectionState>(ObdConnectionState.Disconnected)
    override val connectionState: StateFlow<ObdConnectionState> = _connectionState.asStateFlow()

    private val _telemetry = MutableStateFlow(VehicleTelemetry())
    override val telemetry: StateFlow<VehicleTelemetry> = _telemetry.asStateFlow()

    private val _discoveredDevices = MutableStateFlow<List<ObdDevice>>(emptyList())
    override val discoveredDevices: StateFlow<List<ObdDevice>> = _discoveredDevices.asStateFlow()

    private val _isDiscovering = MutableStateFlow(false)
    override val isDiscovering: StateFlow<Boolean> = _isDiscovering.asStateFlow()

    private val _isAutoReconnecting = MutableStateFlow(false)
    override val isAutoReconnecting: StateFlow<Boolean> = _isAutoReconnecting.asStateFlow()

    private val _unsupportedSensorIds = MutableStateFlow<Set<String>>(emptySet())
    override val unsupportedSensorIds: StateFlow<Set<String>> = _unsupportedSensorIds.asStateFlow()

    private val _knownSupportedSensorIds = MutableStateFlow<Set<String>>(emptySet())
    override val knownSupportedSensorIds: StateFlow<Set<String>> = _knownSupportedSensorIds.asStateFlow()

    private val _connectionLogs = MutableStateFlow<List<ConnectionLogEntry>>(emptyList())
    override val connectionLogs: StateFlow<List<ConnectionLogEntry>> = _connectionLogs.asStateFlow()

    override fun setKnownSupportedSensorIds(sensorIds: Set<String>) {
        if (sensorIds.isEmpty()) return
        _knownSupportedSensorIds.value = _knownSupportedSensorIds.value + sensorIds
        _unsupportedSensorIds.value = _unsupportedSensorIds.value - sensorIds
    }

    @Volatile
    private var connectionMode: BluetoothConnectionMode = BluetoothConnectionMode.AUTO
    @Volatile
    private var customPids: List<CustomPidDefinition> = emptyList()
    @Volatile
    private var customPidValuesCache: Map<String, Float> = emptyMap()

    private val transportLock = Any()
    @Volatile
    private var activeTransport: ObdTransport? = null
    @Volatile
    private var pendingSocket: BluetoothSocket? = null
    @Volatile
    private var pendingTransport: ObdTransport? = null
    @Volatile
    private var connectJob: Job? = null
    @Volatile
    private var pollingJob: Job? = null
    @Volatile
    private var watchdogJob: Job? = null
    @Volatile
    private var standbyProbeJob: Job? = null
    @Volatile
    private var reconnectJob: Job? = null
    @Volatile
    private var discoveryTimeoutJob: Job? = null
    @Volatile
    private var bondCleanupJob: Job? = null
    @Volatile
    private var isConnectCancelled = false
    @Volatile
    private var manualDisconnectRequested = false
    @Volatile
    private var autoReconnectEnabled = false
    @Volatile
    private var hadConnectedSession = false
    @Volatile
    private var suppressPollingErrorForReconnect = false
    @Volatile
    private var lastTargetAddress: String? = null
    @Volatile
    private var lastConnectedDeviceName: String = "OBD-II"
    @Volatile
    private var lastConnectedDevice: ObdDevice? = null
    @Volatile
    private var lastProtocolDescription: String = ""
    @Volatile
    private var lastValidObdResponseMs: Long = 0L
    @Volatile
    private var lastWakeupCheckMs: Long = 0L
    private val reconnectLock = Any()
    private val standbyTracker = EcuStandbyTracker()

    private var discoveryReceiver: BroadcastReceiver? = null
    private var activeBleScanCallback: ScanCallback? = null
    private var activeBleScanner: BluetoothLeScanner? = null
    private var bondStateReceiver: BroadcastReceiver? = null

    private var isFirstObdQuery = true
    @Volatile
    private var dynamicPollingIntervalMs: Long = pollingIntervalMs.coerceAtLeast(MIN_POLLING_INTERVAL_MS)
    @Volatile
    private var activeSensorIds: Set<String> = DEFAULT_ACTIVE_SENSOR_IDS
    @Volatile
    private var pollAllActiveFast: Boolean = false
    @Volatile
    private var highSpeedPerformanceMode: Boolean = false
    @Volatile
    private var sportPollingMode: Boolean = false
    @Volatile
    private var isCanProtocol: Boolean = true
    private val unsupportedCommandCounts = HashMap<String, Int>()
    private val polledOnceCommands = HashSet<String>()
    private val pollingScheduler = ObdPollingScheduler()

    override fun setBluetoothConnectionMode(mode: BluetoothConnectionMode) {
        connectionMode = mode
    }

    override fun setAutoReconnectEnabled(enabled: Boolean) {
        autoReconnectEnabled = enabled
    }

    override fun onHostWakeupCheck(lastKnownAddress: String?, forceProbe: Boolean) {
        val now = clockMillis()
        if (now - lastWakeupCheckMs < WAKEUP_DEBOUNCE_MS) return
        lastWakeupCheckMs = now
        if (manualDisconnectRequested) return

        val candidateAddress = (lastTargetAddress ?: lastKnownAddress)
            ?.trim()
            ?.uppercase(Locale.US)
            ?.takeIf { BluetoothAdapter.checkBluetoothAddress(it) }
            ?: return

        engineScope.launch {
            val adapter = bluetoothAdapter ?: return@launch
            if (!adapter.isEnabled || !ObdPermissions.hasAllBluetoothPermissions(appContext)) {
                return@launch
            }

            when (_connectionState.value) {
                is ObdConnectionState.Connecting,
                is ObdConnectionState.Initializing -> return@launch

                is ObdConnectionState.Disconnected,
                is ObdConnectionState.Error -> {
                    if (autoReconnectEnabled || hadConnectedSession) {
                        appendLog(
                            step = "استيقاظ الشاشة",
                            outcome = "الاتصال منقطع — إطلاق إعادة الاتصال الصامت"
                        )
                        scheduleExponentialBackoffReconnect(
                            deviceAddress = candidateAddress,
                            initialCooldownMs = WAKEUP_RECONNECT_COOLDOWN_MS,
                            resetAttemptCounter = true
                        )
                    }
                }

                is ObdConnectionState.AdapterStandbyIgnitionOff -> {
                    // Bluetooth link is healthy while ignition is OFF; never disconnect/reconnect in a loop.
                    // Run at most one gentle ECU probe when the screen wakes up.
                    val standby = _connectionState.value as? ObdConnectionState.AdapterStandbyIgnitionOff
                        ?: return@launch
                    if (forceProbe) {
                        engineScope.launch {
                            performSingleStandbyProbe(standby.device, standby.protocolDescription)
                        }
                    }
                    return@launch
                }

                is ObdConnectionState.Connected -> {
                    val silentElapsedMs = clockMillis() - lastValidObdResponseMs
                    if (silentElapsedMs >= WATCHDOG_STALE_TIMEOUT_MS) {
                        val adapterAliveVoltage = probeAdapterVoltageOnly()
                        if (adapterAliveVoltage != null) {
                            enterStandbyMode(
                                device = lastConnectedDevice ?: (_connectionState.value as? ObdConnectionState.Connected)?.device,
                                batteryVoltage = adapterAliveVoltage,
                                protocolDescription = lastProtocolDescription
                            )
                            return@launch
                        }
                        appendLog(
                            step = "استيقاظ الشاشة (Watchdog)",
                            outcome = "تجمّد الاتصال لمدة ${silentElapsedMs / 1000} ثوانٍ — إعادة الاتصال الصامت",
                            isError = true
                        )
                        forceCloseDeadTransportForReconnect(candidateAddress)
                        scheduleExponentialBackoffReconnect(
                            deviceAddress = candidateAddress,
                            initialCooldownMs = WAKEUP_RECONNECT_COOLDOWN_MS,
                            resetAttemptCounter = true
                        )
                        return@launch
                    }

                    if (forceProbe && silentElapsedMs >= WAKEUP_MIN_SILENCE_TO_PROBE_MS) {
                        val probeSuccess = withTimeoutOrNull(WAKEUP_PROBE_TIMEOUT_MS) {
                            sendRawCommand(Elm327Protocol.CMD_BATTERY_VOLTAGE).isSuccess
                        } ?: false
                        if (!probeSuccess && !manualDisconnectRequested) {
                            appendLog(
                                step = "فحص حيوية القناة بعد السكون",
                                outcome = "القناة لا تستجيب — إغلاق صامت وإعادة الاتصال",
                                isError = true
                            )
                            forceCloseDeadTransportForReconnect(candidateAddress)
                            scheduleExponentialBackoffReconnect(
                                deviceAddress = candidateAddress,
                                initialCooldownMs = WAKEUP_RECONNECT_COOLDOWN_MS,
                                resetAttemptCounter = true
                            )
                        }
                    }
                }
            }
        }
    }

    override fun onAdapterDisconnectedBySystem(deviceAddress: String) {
        val normalized = deviceAddress.trim().uppercase(Locale.US)
        val activeConnectedAddr = when (val st = _connectionState.value) {
            is ObdConnectionState.Connected -> st.device.address
            is ObdConnectionState.AdapterStandbyIgnitionOff -> st.device.address
            else -> null
        }
        val currentTarget = lastTargetAddress
        val matchesActive = normalized.isBlank() ||
            activeConnectedAddr.equals(normalized, ignoreCase = true) ||
            currentTarget.equals(normalized, ignoreCase = true)
        if (!matchesActive) return

        engineScope.launch {
            connectionMutex.withLock {
                suppressPollingErrorForReconnect = true
                closeConnectionLocked()
                if (manualDisconnectRequested) {
                    _connectionState.value = ObdConnectionState.Disconnected
                    return@withLock
                }
                if (_connectionState.value !is ObdConnectionState.Disconnected) {
                    appendLog(
                        step = "انفصال المحول (وضع السكون)",
                        outcome = "تم إيقاف الاستطلاع وتصفير القناة بهدوء لحين استيقاظ المحول"
                    )
                }
                _connectionState.value = ObdConnectionState.Disconnected
            }
        }
    }

    override fun onBluetoothAdapterStateChanged(isEnabled: Boolean) {
        engineScope.launch {
            if (!isEnabled) {
                cancelAutoReconnectLocked()
                connectionMutex.withLock {
                    suppressPollingErrorForReconnect = true
                    closeConnectionLocked()
                    _connectionState.value = ObdConnectionState.Disconnected
                }
                appendLog(
                    step = "حالة البلوتوث",
                    outcome = "تم إيقاف محول البلوتوث — توقف الاتصال مؤقتاً"
                )
            } else if (!manualDisconnectRequested && (autoReconnectEnabled || hadConnectedSession)) {
                appendLog(
                    step = "حالة البلوتوث",
                    outcome = "تم تشغيل البلوتوث — جاهز لإعادة الاتصال التلقائي"
                )
                onHostWakeupCheck(lastKnownAddress = lastTargetAddress, forceProbe = false)
            }
        }
    }

    override fun updatePollingConfig(
        activeSensorIds: Set<String>,
        pollingIntervalMs: Long,
        pollAllActiveFast: Boolean
    ) {
        dynamicPollingIntervalMs = pollingIntervalMs.coerceAtLeast(MIN_POLLING_INTERVAL_MS)
        this.activeSensorIds = if (activeSensorIds.isEmpty()) DEFAULT_ACTIVE_SENSOR_IDS else activeSensorIds
        this.pollAllActiveFast = pollAllActiveFast
    }

    override fun setHighSpeedPerformanceMode(enabled: Boolean) {
        highSpeedPerformanceMode = enabled
    }

    override fun setSportPollingMode(enabled: Boolean) {
        sportPollingMode = enabled
    }

    @SuppressLint("MissingPermission")
    override suspend fun startDeviceDiscovery(): Result<Unit> =
        withContext(dispatcherProvider.io) {
            val adapter = bluetoothAdapter
                ?: return@withContext Result.failure(ObdException(ObdError.BluetoothUnsupported))

            if (!adapter.isEnabled) {
                return@withContext Result.failure(ObdException(ObdError.BluetoothDisabled))
            }

            if (!ObdPermissions.hasAllBluetoothPermissions(appContext)) {
                return@withContext Result.failure(ObdException(ObdError.MissingPermission))
            }

            stopAllScansSafely()
            lastBleSeenMsByAddress.clear()

            // Seed immediately with ALL bonded (paired) devices (Classic, BLE, Dual)
            val pairedDevices = runCatching {
                adapter.bondedDevices.orEmpty()
                    .map { device -> device.toObdDevice(isPaired = true, rssi = null) }
            }.getOrDefault(emptyList())

            _discoveredDevices.value = sortDevices(pairedDevices)

            val receiver = object : BroadcastReceiver() {
                override fun onReceive(ctx: Context?, intent: Intent?) {
                    when (intent?.action) {
                        BluetoothAdapter.ACTION_DISCOVERY_STARTED -> {
                            _isDiscovering.value = true
                        }
                        BluetoothAdapter.ACTION_DISCOVERY_FINISHED -> {
                            // Keep discovering indicator active while BLE scan is still running
                            if (activeBleScanCallback == null) {
                                discoveryTimeoutJob?.cancel()
                                discoveryTimeoutJob = null
                                _isDiscovering.value = false
                                unregisterDiscoveryReceiverSafely()
                            }
                        }
                        BluetoothDevice.ACTION_FOUND -> {
                            val device = extractBluetoothDevice(intent) ?: return
                            val rssi = if (intent.hasExtra(BluetoothDevice.EXTRA_RSSI)) {
                                intent.getShortExtra(BluetoothDevice.EXTRA_RSSI, Short.MIN_VALUE)
                                    .takeIf { it != Short.MIN_VALUE }
                                    ?.toInt()
                            } else {
                                null
                            }
                            engineScope.launch {
                                val isBonded = runCatching {
                                    device.bondState == BluetoothDevice.BOND_BONDED
                                }.getOrDefault(false)
                                upsertDiscoveredDevice(
                                    device.toObdDevice(
                                        isPaired = isBonded,
                                        rssi = rssi,
                                        observedClassic = true
                                    )
                                )
                            }
                        }
                        BluetoothDevice.ACTION_BOND_STATE_CHANGED -> {
                            val device = extractBluetoothDevice(intent) ?: return
                            val bondState = intent.getIntExtra(BluetoothDevice.EXTRA_BOND_STATE, BluetoothDevice.ERROR)
                            if (bondState == BluetoothDevice.BOND_BONDED || bondState == BluetoothDevice.BOND_NONE) {
                                engineScope.launch {
                                    upsertDiscoveredDevice(
                                        device.toObdDevice(
                                            isPaired = bondState == BluetoothDevice.BOND_BONDED,
                                            rssi = null
                                        )
                                    )
                                }
                            }
                        }
                    }
                }
            }

            val filter = IntentFilter().apply {
                addAction(BluetoothDevice.ACTION_FOUND)
                addAction(BluetoothAdapter.ACTION_DISCOVERY_STARTED)
                addAction(BluetoothAdapter.ACTION_DISCOVERY_FINISHED)
                addAction(BluetoothDevice.ACTION_BOND_STATE_CHANGED)
            }

            runCatching {
                ContextCompat.registerReceiver(
                    appContext,
                    receiver,
                    filter,
                    ContextCompat.RECEIVER_EXPORTED
                )
                discoveryReceiver = receiver
            }

            runCatching {
                if (adapter.isDiscovering) {
                    adapter.cancelDiscovery()
                }
            }

            val classicStarted = runCatching { adapter.startDiscovery() }.getOrDefault(false)
            val bleStarted = startBleScanLocked(adapter)

            if (!classicStarted && !bleStarted) {
                unregisterDiscoveryReceiverSafely()
                stopBleScanSafely()
                _isDiscovering.value = false
                return@withContext Result.failure(
                    ObdException(ObdError.ConnectionFailed("تعذّر بدء البحث الكلاسيكي و BLE"))
                )
            }

            _isDiscovering.value = true
            discoveryTimeoutJob?.cancel()
            discoveryTimeoutJob = engineScope.launch {
                delay(Elm327Protocol.DISCOVERY_DURATION_MS)
                stopAllScansSafely(cancelTimeoutJob = false)
                discoveryTimeoutJob = null
            }

            Result.success(Unit)
        }

    @SuppressLint("MissingPermission")
    override suspend fun stopDeviceDiscovery() {
        withContext(dispatcherProvider.io) {
            stopAllScansSafely()
        }
    }

    @SuppressLint("MissingPermission")
    override suspend fun pairDevice(deviceAddress: String): Result<Unit> =
        withContext(dispatcherProvider.io) {
            val adapter = bluetoothAdapter
                ?: return@withContext Result.failure(ObdException(ObdError.BluetoothUnsupported))
            if (!adapter.isEnabled) {
                return@withContext Result.failure(ObdException(ObdError.BluetoothDisabled))
            }
            if (!ObdPermissions.hasAllBluetoothPermissions(appContext)) {
                return@withContext Result.failure(ObdException(ObdError.MissingPermission))
            }

            val normalized = deviceAddress.trim().uppercase(Locale.US)
            if (!BluetoothAdapter.checkBluetoothAddress(normalized)) {
                return@withContext Result.failure(ObdException(ObdError.InvalidDeviceAddress))
            }

            val remoteDevice = runCatching { adapter.getRemoteDevice(normalized) }.getOrNull()
                ?: return@withContext Result.failure(ObdException(ObdError.DeviceNotFound))

            stopAllScansSafely()

            val currentBond = runCatching { remoteDevice.bondState }.getOrDefault(BluetoothDevice.BOND_NONE)
            if (currentBond == BluetoothDevice.BOND_BONDED) {
                upsertDiscoveredDevice(remoteDevice.toObdDevice(isPaired = true, rssi = null))
                return@withContext Result.success(Unit)
            }

            registerTemporaryBondReceiver(normalized)

            val initiated = runCatching {
                if (currentBond == BluetoothDevice.BOND_BONDING) true else remoteDevice.createBond()
            }.getOrDefault(false)

            if (initiated) {
                Result.success(Unit)
            } else {
                Result.failure(ObdException(ObdError.PairingRequired("createBond returned false")))
            }
        }

    @SuppressLint("MissingPermission")
    override suspend fun connect(deviceAddress: String): Result<Unit> =
        withContext(dispatcherProvider.io) {
            manualDisconnectRequested = false
            cancelAutoReconnectLocked()
            connectInternal(deviceAddress = deviceAddress, fromAutoReconnect = false)
        }

    @SuppressLint("MissingPermission")
    private suspend fun connectInternal(
        deviceAddress: String,
        fromAutoReconnect: Boolean
    ): Result<Unit> =
        withContext(dispatcherProvider.io) {
            val trimmedInput = deviceAddress.trim().uppercase(Locale.US)
            if (fromAutoReconnect &&
                (_connectionState.value is ObdConnectionState.Connected ||
                    _connectionState.value is ObdConnectionState.AdapterStandbyIgnitionOff) &&
                activeTransport?.isConnected == true &&
                lastTargetAddress.equals(trimmedInput, ignoreCase = true)
            ) {
                return@withContext Result.success(Unit)
            }

            // Abort any in-flight connection or active session immediately before acquiring lock.
            forceAbortConnection(cancelReconnect = !fromAutoReconnect)
            val callerJob = currentCoroutineContext().job
            connectJob = callerJob

            connectionMutex.withLock {
                isConnectCancelled = false
                suppressPollingErrorForReconnect = false
                if (!fromAutoReconnect) {
                    clearLogs()
                }

                try {
                    val adapter = bluetoothAdapter
                        ?: return@withLock failWithError(ObdError.BluetoothUnsupported)

                    if (!adapter.isEnabled) {
                        return@withLock failWithError(ObdError.BluetoothDisabled)
                    }

                    if (!ObdPermissions.hasAllBluetoothPermissions(appContext)) {
                        return@withLock failWithError(ObdError.MissingPermission)
                    }

                    val normalizedAddress = deviceAddress.trim().uppercase(Locale.US)
                    if (!BluetoothAdapter.checkBluetoothAddress(normalizedAddress)) {
                        return@withLock failWithError(ObdError.InvalidDeviceAddress)
                    }
                    lastTargetAddress = normalizedAddress

                    closeConnectionLocked()

                    val remoteDevice = runCatching {
                        adapter.getRemoteDevice(normalizedAddress)
                    }.getOrNull() ?: return@withLock failWithError(ObdError.DeviceNotFound)

                    val deviceName = runCatching { remoteDevice.name }
                        .getOrNull()
                        ?.takeIf { it.isNotBlank() }
                        ?: normalizedAddress

                    val isBonded = runCatching {
                        remoteDevice.bondState == BluetoothDevice.BOND_BONDED
                    }.getOrDefault(false)

                    val effectiveType = resolveEffectiveDeviceType(remoteDevice, normalizedAddress)
                    val activeMode = connectionMode

                    appendLog(
                        step = "بدء الاتصال (${activeMode.titleArabic})",
                        outcome = "$deviceName ($normalizedAddress) • النوع: ${effectiveType.badgeLabel} • مقترن: ${if (isBonded) "نعم" else "لا"}"
                    )

                    _connectionState.value = ObdConnectionState.Connecting(
                        deviceName = deviceName,
                        deviceAddress = normalizedAddress
                    )

                    // Mandatory: stop both Classic discovery and BLE scan, then settle before RFCOMM/GATT open
                    stopAllScansSafely()
                    delay(Elm327Protocol.STOP_SCAN_COOLDOWN_MS)
                    appendLog(
                        step = "cancelDiscovery (${Elm327Protocol.STOP_SCAN_COOLDOWN_MS}ms)",
                        outcome = "تم إيقاف البحث",
                        isSuccess = true
                    )

                    if (isConnectCancelled || !currentCoroutineContext().isActive) {
                        _connectionState.value = ObdConnectionState.Disconnected
                        return@withLock Result.failure(CancellationException("Bluetooth connection cancelled"))
                    }

                    // Route according to selected mode WITHOUT any mandatory pairing gate
                    val outcomeError: ObdError? = when (activeMode) {
                        BluetoothConnectionMode.CLASSIC_SPP -> {
                            attemptClassicAndInit(adapter, remoteDevice, deviceName)
                        }
                        BluetoothConnectionMode.BLE_GATT -> {
                            attemptBleAndInit(remoteDevice, deviceName)
                        }
                        BluetoothConnectionMode.AUTO -> {
                            if (effectiveType == ObdDeviceType.BLE) {
                                val bleErr = attemptBleAndInit(remoteDevice, deviceName)
                                if (bleErr == null) {
                                    null
                                } else if (isConnectCancelled || bleErr is ObdError.MissingPermission) {
                                    bleErr
                                } else {
                                    closeConnectionLocked()
                                    delay(Elm327Protocol.RFCOMM_RETRY_DELAY_MS)
                                    appendLog(
                                        step = "تحويل تلقائي (AUTO)",
                                        outcome = "تعذّر BLE، التبديل إلى Classic SPP بعد تصفير القناة..."
                                    )
                                    attemptClassicAndInit(adapter, remoteDevice, deviceName)
                                }
                            } else {
                                val classicErr = attemptClassicAndInit(adapter, remoteDevice, deviceName)
                                if (classicErr == null) {
                                    null
                                } else if (isConnectCancelled || classicErr is ObdError.MissingPermission) {
                                    classicErr
                                } else {
                                    closeConnectionLocked()
                                    delay(Elm327Protocol.RFCOMM_RETRY_DELAY_MS)
                                    appendLog(
                                        step = "تحويل تلقائي (AUTO)",
                                        outcome = "فشلت قنوات Classic، التبديل إلى BLE GATT بعد تصفير المقبس..."
                                    )
                                    attemptBleAndInit(remoteDevice, deviceName)
                                }
                            }
                        }
                    }

                    if (outcomeError != null) {
                        closeConnectionLocked()
                        if (isConnectCancelled) {
                            _connectionState.value = ObdConnectionState.Disconnected
                            return@withLock Result.failure(CancellationException("Bluetooth connection cancelled"))
                        }
                        appendLog(
                            step = "النتيجة النهائية",
                            outcome = "فشل الاتصال",
                            isError = true
                        )
                        return@withLock failWithError(outcomeError)
                    }

                    val transport = activeTransport
                        ?: return@withLock failWithError(ObdError.ConnectionFailed("Transport unavailable"))

                    val protocolDescription = queryProtocolDescriptionSafely()
                    val resolvedType = when (transport) {
                        is BleGattObdTransport -> {
                            if (effectiveType == ObdDeviceType.CLASSIC || effectiveType == ObdDeviceType.DUAL) {
                                ObdDeviceType.DUAL
                            } else {
                                ObdDeviceType.BLE
                            }
                        }
                        is ClassicRfcommTransport -> {
                            if (effectiveType == ObdDeviceType.BLE || effectiveType == ObdDeviceType.DUAL) {
                                ObdDeviceType.DUAL
                            } else {
                                ObdDeviceType.CLASSIC
                            }
                        }
                        else -> effectiveType
                    }

                    val connectedDevice = remoteDevice.toObdDevice(
                        isPaired = runCatching {
                            remoteDevice.bondState == BluetoothDevice.BOND_BONDED
                        }.getOrDefault(isBonded),
                        rssi = null,
                        overrideType = resolvedType
                    )

                    val fullProtocolDesc = "$protocolDescription • ${transport.transportName}"
                    lastConnectedDeviceName = connectedDevice.name
                    lastConnectedDevice = connectedDevice
                    lastProtocolDescription = fullProtocolDesc
                    hadConnectedSession = true
                    lastValidObdResponseMs = clockMillis()
                    standbyTracker.reset()
                    _isAutoReconnecting.value = false

                    val initialProbe = probeAdapterAndEcu()
                    if (initialProbe.transportLost) {
                        closeConnectionLocked()
                        return@withLock failWithError(ObdError.SocketDisconnected("Adapter link lost after init"))
                    }

                    if (!initialProbe.ecuResponding) {
                        // Adapter is powered & answered ATRV, but vehicle ignition is OFF.
                        // Keep Bluetooth connected calmly in standby instead of reconnect-looping!
                        val currentTel = _telemetry.value
                        _telemetry.value = currentTel.copy(
                            rpm = 0,
                            speed = 0,
                            maf = 0f,
                            fuelEconomy = 0f,
                            batteryVoltage = initialProbe.batteryVoltage ?: currentTel.batteryVoltage,
                            timestampMillis = clockMillis()
                        )
                        _connectionState.value = ObdConnectionState.AdapterStandbyIgnitionOff(
                            device = connectedDevice,
                            batteryVoltage = initialProbe.batteryVoltage,
                            protocolDescription = fullProtocolDesc
                        )
                        val voltLabel = initialProbe.batteryVoltage?.let {
                            " • ${String.format(Locale.US, "%.1fV", it)}"
                        }.orEmpty()
                        appendLog(
                            step = "وضع السكون (السلف مطفأ)",
                            outcome = "القطعة متصلة عبر ${transport.transportDetail}$voltLabel — لا استجابة من ECU، فحص هادئ كل 12 ثانية",
                            isSuccess = true
                        )
                        startStandbyProbeLoop(connectedDevice, fullProtocolDesc)
                        Result.success(Unit)
                    } else {
                        _connectionState.value = ObdConnectionState.Connected(
                            device = connectedDevice,
                            protocolDescription = fullProtocolDesc
                        )

                        appendLog(
                            step = "النتيجة النهائية",
                            outcome = "متصل وجاهز عبر ${transport.transportDetail}",
                            isSuccess = true
                        )

                        startPollingLoop()
                        startWatchdogLoop(normalizedAddress)
                        Result.success(Unit)
                    }
                } catch (cancel: CancellationException) {
                    closeConnectionLocked()
                    _connectionState.value = ObdConnectionState.Disconnected
                    throw cancel
                } finally {
                    if (connectJob === callerJob) {
                        connectJob = null
                    }
                }
            }
        }

    private suspend fun attemptClassicAndInit(
        adapter: BluetoothAdapter,
        device: BluetoothDevice,
        deviceName: String
    ): ObdError? {
        val transport = try {
            ClassicRfcommConnector.connectWithFallback(
                adapter = adapter,
                device = device,
                watchdogScope = engineScope,
                ioDispatcher = dispatcherProvider.io,
                isCancelled = { isConnectCancelled },
                registerPendingSocket = { sock ->
                    synchronized(transportLock) {
                        pendingSocket = sock
                    }
                },
                onLog = ::appendLog
            )
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (sec: SecurityException) {
            return ObdError.MissingPermission
        } catch (io: IOException) {
            return ObdError.ConnectionFailed(io.message)
        }

        synchronized(transportLock) {
            activeTransport = transport
        }
        isFirstObdQuery = true

        val initErr = initializeAdapter(deviceName)
        if (initErr != null) {
            closeConnectionLocked()
        }
        return initErr
    }

    private suspend fun attemptBleAndInit(
        device: BluetoothDevice,
        deviceName: String
    ): ObdError? {
        val bleTransport = BleGattObdTransport(
            context = appContext,
            device = device,
            ioDispatcher = dispatcherProvider.io,
            onLog = ::appendLog
        )
        synchronized(transportLock) {
            pendingTransport = bleTransport
        }

        try {
            bleTransport.connect(isCancelled = { isConnectCancelled })
        } catch (cancel: CancellationException) {
            bleTransport.close()
            synchronized(transportLock) {
                if (pendingTransport === bleTransport) pendingTransport = null
            }
            throw cancel
        } catch (sec: SecurityException) {
            bleTransport.close()
            synchronized(transportLock) {
                if (pendingTransport === bleTransport) pendingTransport = null
            }
            return ObdError.MissingPermission
        } catch (io: IOException) {
            bleTransport.close()
            synchronized(transportLock) {
                if (pendingTransport === bleTransport) pendingTransport = null
            }
            return ObdError.ConnectionFailed(io.message)
        } catch (e: Exception) {
            bleTransport.close()
            synchronized(transportLock) {
                if (pendingTransport === bleTransport) pendingTransport = null
            }
            return ObdError.ConnectionFailed(e.message)
        }

        synchronized(transportLock) {
            if (pendingTransport === bleTransport) pendingTransport = null
            activeTransport = bleTransport
        }
        isFirstObdQuery = true

        val initErr = initializeAdapter(deviceName)
        if (initErr != null) {
            closeConnectionLocked()
        }
        return initErr
    }

    override suspend fun disconnect() {
        withContext(dispatcherProvider.io) {
            manualDisconnectRequested = true
            hadConnectedSession = false
            forceAbortConnection(cancelReconnect = true)
            _connectionState.value = ObdConnectionState.Disconnected
            _telemetry.value = VehicleTelemetry(timestampMillis = clockMillis())
        }
    }

    override suspend fun sendRawCommand(command: String): Result<String> =
        withContext(dispatcherProvider.io) {
            commandMutex.withLock {
                if (activeTransport?.isConnected != true) {
                    return@withLock Result.failure(ObdException(ObdError.NotConnected))
                }
                val timeoutMs = if (command.trim().equals(Elm327Protocol.CMD_RESET, ignoreCase = true)) {
                    Elm327Protocol.RESET_TIMEOUT_MS
                } else {
                    Elm327Protocol.DEFAULT_TIMEOUT_MS
                }
                executeCommandLocked(command = command, timeoutMs = timeoutMs)
            }
        }

    override fun updateCustomPids(pids: List<CustomPidDefinition>) {
        val enabledList = pids.filter { it.enabled && it.normalizedCommandHex.isNotBlank() }
        customPids = enabledList
        val validIds = enabledList.map { it.sensorId }.toSet()
        customPidValuesCache = customPidValuesCache.filterKeys { it in validIds }
    }

    override suspend fun testCustomPid(pid: CustomPidDefinition): Result<CustomPidTestResult> =
        withContext(dispatcherProvider.io) {
            val cmdHex = pid.normalizedCommandHex
            if (cmdHex.isBlank()) {
                return@withContext Result.failure(IllegalArgumentException("يرجى إدخال كود HEX صحيح"))
            }
            commandMutex.withLock {
                if (activeTransport?.isConnected != true) {
                    return@withLock Result.failure(ObdException(ObdError.NotConnected))
                }
                val hdr = pid.normalizedHeader
                var switchedHeader = false
                try {
                    if (hdr != null) {
                        val hdrRes = executeCommandLocked("ATSH $hdr", Elm327Protocol.DEFAULT_TIMEOUT_MS)
                        if (hdrRes.isSuccess) switchedHeader = true
                    }
                    val cmdRes = executeCommandLocked(cmdHex, Elm327Protocol.SEARCHING_TIMEOUT_MS)
                    cmdRes.fold(
                        onSuccess = { raw ->
                            val extraction = PidFormulaEvaluator.extractResponseBytes(cmdHex, raw)
                            val evaluated = if (extraction.errorArabic == null) {
                                PidFormulaEvaluator.evaluate(pid.formula, extraction.bytes)
                            } else null
                            Result.success(
                                CustomPidTestResult(
                                    commandHex = cmdHex,
                                    headerUsed = hdr,
                                    rawResponse = raw,
                                    extractedBytes = extraction.bytes,
                                    computedValue = evaluated,
                                    errorArabic = extraction.errorArabic
                                        ?: if (evaluated == null) "تعذّر تقييم المعادلة الرياضية على البايتات المستخرجة" else null
                                )
                            )
                        },
                        onFailure = { Result.failure(it) }
                    )
                } finally {
                    if (switchedHeader) {
                        executeCommandLocked("ATSH 7DF", Elm327Protocol.DEFAULT_TIMEOUT_MS)
                    }
                }
            }
        }

    override suspend fun readVin(): Result<String?> =
        withContext(dispatcherProvider.io) {
            commandMutex.withLock {
                if (activeTransport?.isConnected != true) {
                    return@withLock Result.failure(ObdException(ObdError.NotConnected))
                }
                val res = executeCommandLocked(
                    command = Elm327Protocol.CMD_READ_VIN,
                    timeoutMs = Elm327Protocol.SEARCHING_TIMEOUT_MS
                )
                res.fold(
                    onSuccess = { raw -> Result.success(ObdPidParser.parseVin(raw)) },
                    onFailure = { err ->
                        val obdErr = (err as? ObdException)?.error
                        if (obdErr is ObdError.CommandTimeout) {
                            Result.success(null)
                        } else {
                            Result.failure(err)
                        }
                    }
                )
            }
        }

    override suspend fun scanDtcs(includeFreezeFrame: Boolean): Result<DtcScanResult> =
        withContext(dispatcherProvider.io) {
            commandMutex.withLock {
                if (activeTransport?.isConnected != true) {
                    return@withLock Result.failure(ObdException(ObdError.NotConnected))
                }

                val confirmedResp = executeDtcCommandLocked(Elm327Protocol.CMD_READ_DTC_CONFIRMED)
                    ?: return@withLock Result.failure(ObdException(ObdError.SocketDisconnected("Transport closed during Mode 03 scan")))
                val pendingResp = executeDtcCommandLocked(Elm327Protocol.CMD_READ_DTC_PENDING)
                    ?: return@withLock Result.failure(ObdException(ObdError.SocketDisconnected("Transport closed during Mode 07 scan")))

                val confirmed = ObdDtcParser.parseDtcResponse(
                    rawResponse = confirmedResp,
                    status = DtcStatus.CONFIRMED,
                    isCanProtocol = isCanProtocol
                )
                val pending = ObdDtcParser.parseDtcResponse(
                    rawResponse = pendingResp,
                    status = DtcStatus.PENDING,
                    isCanProtocol = isCanProtocol
                )

                val permanent = if (includeFreezeFrame) {
                    val permResp = executeDtcCommandLocked(Elm327Protocol.CMD_READ_DTC_PERMANENT)
                        ?: return@withLock Result.failure(ObdException(ObdError.SocketDisconnected("Transport closed during Mode 0A scan")))
                    ObdDtcParser.parseDtcResponse(
                        rawResponse = permResp,
                        status = DtcStatus.PERMANENT,
                        isCanProtocol = isCanProtocol
                    )
                } else {
                    emptyList()
                }

                val freezeFrame = if (includeFreezeFrame) {
                    readFreezeFrameLocked(hasActiveFaults = confirmed.isNotEmpty() || pending.isNotEmpty())
                } else {
                    null
                }

                Result.success(
                    DtcScanResult(
                        confirmed = confirmed,
                        pending = pending,
                        permanent = permanent,
                        freezeFrame = freezeFrame,
                        scannedAtMillis = clockMillis()
                    )
                )
            }
        }

    override suspend fun clearDtcs(): Result<Unit> =
        withContext(dispatcherProvider.io) {
            commandMutex.withLock {
                if (activeTransport?.isConnected != true) {
                    return@withLock Result.failure(ObdException(ObdError.NotConnected))
                }
                val result = executeCommandLocked(
                    command = Elm327Protocol.CMD_CLEAR_DTCS,
                    timeoutMs = Elm327Protocol.SEARCHING_TIMEOUT_MS
                )
                val response = result.getOrElse { throwable ->
                    return@withLock Result.failure(throwable)
                }
                if (ObdDtcParser.isClearDtcSuccess(response)) {
                    Result.success(Unit)
                } else {
                    Result.failure(ObdException(ObdError.Unknown(response)))
                }
            }
        }

    private suspend fun executeDtcCommandLocked(command: String): String? {
        val res = executeCommandLocked(
            command = command,
            timeoutMs = Elm327Protocol.SEARCHING_TIMEOUT_MS
        )
        return res.fold(
            onSuccess = { it },
            onFailure = { throwable ->
                val error = (throwable as? ObdException)?.error
                when (error) {
                    is ObdError.SocketDisconnected,
                    is ObdError.NotConnected -> null
                    else -> ""
                }
            }
        )
    }

    private suspend fun readFreezeFrameLocked(hasActiveFaults: Boolean): FreezeFrameSnapshot? {
        val dtcResp = queryFreezeFramePidLocked(Elm327Protocol.CMD_FREEZE_DTC, "0202") ?: return null
        val causingDtc = ObdDtcParser.parseFreezeFrameDtc(dtcResp)

        if (causingDtc == null && !hasActiveFaults) {
            return null
        }

        val loadResp = queryFreezeFramePidLocked(Elm327Protocol.CMD_FREEZE_ENGINE_LOAD, "0204")
        val coolantResp = queryFreezeFramePidLocked(Elm327Protocol.CMD_FREEZE_COOLANT_TEMP, "0205")
        val stftResp = queryFreezeFramePidLocked(Elm327Protocol.CMD_FREEZE_STFT_BANK1, "0206")
        val ltftResp = queryFreezeFramePidLocked(Elm327Protocol.CMD_FREEZE_LTFT_BANK1, "0207")
        val rpmResp = queryFreezeFramePidLocked(Elm327Protocol.CMD_FREEZE_RPM, "020C")
        val speedResp = queryFreezeFramePidLocked(Elm327Protocol.CMD_FREEZE_SPEED, "020D")
        val mafResp = queryFreezeFramePidLocked(Elm327Protocol.CMD_FREEZE_MAF, "0210")
        val throttleResp = queryFreezeFramePidLocked(Elm327Protocol.CMD_FREEZE_THROTTLE_POS, "0211")

        val snapshot = FreezeFrameSnapshot(
            causingDtcCode = causingDtc,
            engineLoadPercent = loadResp?.let(ObdDtcParser::parseFreezeEngineLoad),
            coolantTempC = coolantResp?.let(ObdDtcParser::parseFreezeCoolantTemp),
            stftPercent = stftResp?.let(ObdDtcParser::parseFreezeStft),
            ltftPercent = ltftResp?.let(ObdDtcParser::parseFreezeLtft),
            rpm = rpmResp?.let(ObdDtcParser::parseFreezeRpm),
            speedKmh = speedResp?.let(ObdDtcParser::parseFreezeSpeed),
            mafGramsPerSec = mafResp?.let(ObdDtcParser::parseFreezeMaf),
            throttlePositionPercent = throttleResp?.let(ObdDtcParser::parseFreezeThrottlePosition),
            capturedAtMillis = clockMillis()
        )
        return snapshot.takeIf { it.hasAnyData }
    }

    private suspend fun queryFreezeFramePidLocked(
        primaryCommand: String,
        fallbackCommand: String
    ): String? {
        val primary = executeCommandLocked(primaryCommand, Elm327Protocol.DEFAULT_TIMEOUT_MS)
        val primaryBody = primary.fold(
            onSuccess = { it },
            onFailure = { throwable ->
                val error = (throwable as? ObdException)?.error
                if (error is ObdError.SocketDisconnected || error is ObdError.NotConnected) {
                    return null
                }
                ""
            }
        )
        val compact = primaryBody.replace(" ", "").uppercase()
        val needsFallback = compact == "?" || compact.startsWith("7F0213") || compact.startsWith("7F0212")
        if (!needsFallback) return primaryBody

        val fallback = executeCommandLocked(fallbackCommand, Elm327Protocol.DEFAULT_TIMEOUT_MS)
        return fallback.fold(
            onSuccess = { it },
            onFailure = { throwable ->
                val error = (throwable as? ObdException)?.error
                if (error is ObdError.SocketDisconnected || error is ObdError.NotConnected) {
                    return null
                }
                ""
            }
        )
    }

    override fun release() {
        manualDisconnectRequested = true
        hadConnectedSession = false
        forceAbortConnection(cancelReconnect = true)
        stopAllScansSafely()
        unregisterBondReceiverSafely()
        engineScope.cancel()
    }

    /**
     * Flexible ELM327 initialization tailored for authentic vLinker/ELM327 and Chinese clones:
     * - Waits 300ms after opening channel before first command
     * - Sends `ATZ` (>= 1500ms timeout); falls back to `ATWS` then `ATI` if no response
     * - Ignores `ERROR` or `?` on optional AT setup commands as long as `>` prompt is returned
     */
    private suspend fun initializeAdapter(deviceName: String): ObdError? =
        commandMutex.withLock {
            delay(Elm327Protocol.POST_CONNECT_SETTLE_MS)
            appendLog(
                step = "استقرار القناة (${Elm327Protocol.POST_CONNECT_SETTLE_MS}ms)",
                outcome = "تم"
            )

            // Phase 1: Reset / Identify handshake (ATZ -> ATWS -> ATI)
            _connectionState.value = ObdConnectionState.Initializing(
                deviceName = deviceName,
                stepCommand = Elm327Protocol.CMD_RESET
            )

            val handshakeCandidates = listOf(
                Elm327Protocol.CMD_RESET to Elm327Protocol.RESET_TIMEOUT_MS,
                Elm327Protocol.CMD_WARM_START to Elm327Protocol.RESET_TIMEOUT_MS,
                Elm327Protocol.CMD_IDENTIFY to Elm327Protocol.DEFAULT_TIMEOUT_MS
            )

            var handshakePassed = false
            var lastFailureDetail = ""
            var fatalTransportError: ObdError? = null

            for ((cmd, timeoutMs) in handshakeCandidates) {
                if (isConnectCancelled || !currentCoroutineContext().isActive) {
                    throw CancellationException("ELM327 handshake cancelled")
                }
                _connectionState.value = ObdConnectionState.Initializing(
                    deviceName = deviceName,
                    stepCommand = cmd
                )

                val res = executeCommandLocked(cmd, timeoutMs)
                if (res.isSuccess) {
                    val body = res.getOrNull().orEmpty()
                    if (Elm327Protocol.isResetOrIdentifyValid(cmd, body)) {
                        appendLog(
                            step = "ELM327 $cmd",
                            outcome = body.lineSequence().firstOrNull().orEmpty().ifBlank { "OK" },
                            isSuccess = true
                        )
                        handshakePassed = true
                        break
                    } else {
                        lastFailureDetail = body.ifBlank { "رد غير صالح" }
                        appendLog(
                            step = "ELM327 $cmd",
                            outcome = "رد غير متوقع ($lastFailureDetail)",
                            isError = true
                        )
                    }
                } else {
                    val err = (res.exceptionOrNull() as? ObdException)?.error
                    if (err is ObdError.SocketDisconnected || err is ObdError.NotConnected || err is ObdError.MissingPermission) {
                        fatalTransportError = err
                        appendLog(
                            step = "ELM327 $cmd",
                            outcome = "انقطاع النقل",
                            isError = true
                        )
                        break
                    }
                    lastFailureDetail = (err as? ObdError.CommandTimeout)?.let { "مهلة استجابة" }
                        ?: res.exceptionOrNull()?.message.orEmpty()
                    appendLog(
                        step = "ELM327 $cmd",
                        outcome = "لم يستجب ($lastFailureDetail)",
                        isError = true
                    )
                }
            }

            if (fatalTransportError != null) {
                return@withLock fatalTransportError
            }
            if (!handshakePassed) {
                return@withLock ObdError.InitializationFailed(
                    failedCommand = Elm327Protocol.CMD_RESET,
                    response = lastFailureDetail
                )
            }

            // Phase 2: Optional AT configuration sequence (ignores '?' / 'ERROR' whenever '>' prompt returns)
            for (step in Elm327Protocol.CONFIG_COMMANDS_AFTER_RESET) {
                if (isConnectCancelled || !currentCoroutineContext().isActive) {
                    throw CancellationException("ELM327 init cancelled")
                }

                _connectionState.value = ObdConnectionState.Initializing(
                    deviceName = deviceName,
                    stepCommand = step.command
                )

                val result = executeCommandLocked(step.command, step.timeoutMs)
                if (result.isFailure) {
                    val obdErr = (result.exceptionOrNull() as? ObdException)?.error
                    val fbCmd = step.fallbackCommand
                    if (fbCmd != null && obdErr is ObdError.CommandTimeout) {
                        val fbResult = executeCommandLocked(fbCmd, step.timeoutMs)
                        if (fbResult.isSuccess) {
                            val fbResp = fbResult.getOrNull().orEmpty()
                            appendLog(
                                step = "ELM327 $fbCmd",
                                outcome = fbResp.ifBlank { ">" },
                                isSuccess = true
                            )
                            continue
                        }
                    }
                    appendLog(
                        step = "ELM327 ${step.command}",
                        outcome = "فشل: ${obdErr ?: result.exceptionOrNull()?.message.orEmpty()}",
                        isError = true
                    )
                    return@withLock obdErr ?: ObdError.InitializationFailed(
                        failedCommand = step.command,
                        response = result.exceptionOrNull()?.message.orEmpty()
                    )
                }

                val response = result.getOrNull().orEmpty()
                if (Elm327Protocol.isInitResponseValid(step, response)) {
                    appendLog(
                        step = "ELM327 ${step.command}",
                        outcome = response.lineSequence().firstOrNull().orEmpty().ifBlank { "OK" },
                        isSuccess = true
                    )
                    continue
                }

                val fallbackCmd = step.fallbackCommand
                if (fallbackCmd != null) {
                    val fbResult = executeCommandLocked(fallbackCmd, step.timeoutMs)
                    if (fbResult.isSuccess) {
                        val fbResp = fbResult.getOrNull().orEmpty()
                        val fbNote = if (Elm327Protocol.isInitResponseValid(step.copy(command = fallbackCmd), fbResp)) {
                            fbResp.ifBlank { "OK" }
                        } else {
                            "تجاهل ($fbResp) — استمرار"
                        }
                        appendLog(step = "ELM327 $fallbackCmd", outcome = fbNote)
                        continue
                    } else {
                        val fbErr = (fbResult.exceptionOrNull() as? ObdException)?.error
                        if (fbErr is ObdError.SocketDisconnected || fbErr is ObdError.NotConnected) {
                            return@withLock fbErr
                        }
                    }
                }

                if (step.isOptional) {
                    appendLog(
                        step = "ELM327 ${step.command}",
                        outcome = "تجاهل (${response.ifBlank { "فارغ" }}) — استمرار"
                    )
                    continue
                }

                return@withLock ObdError.InitializationFailed(
                    failedCommand = step.command,
                    response = response
                )
            }
            null
        }

    private suspend fun queryProtocolDescriptionSafely(): String =
        commandMutex.withLock {
            val result = executeCommandLocked(
                command = Elm327Protocol.CMD_DESCRIBE_PROTOCOL,
                timeoutMs = Elm327Protocol.DEFAULT_TIMEOUT_MS
            )
            val response = result.getOrNull().orEmpty()
            val resolved = if (response.isBlank() || Elm327Protocol.isErrorResponse(response)) {
                "AUTO (ATSP0)"
            } else {
                response
            }
            appendLog(step = "ELM327 ATDP", outcome = resolved)

            val protocolNum = executeCommandLocked(
                command = Elm327Protocol.CMD_DESCRIBE_PROTOCOL_NUMBER,
                timeoutMs = Elm327Protocol.DEFAULT_TIMEOUT_MS
            ).getOrNull().orEmpty().trim().uppercase()
            val cleanNum = protocolNum.removePrefix("A")
            isCanProtocol = when {
                cleanNum in listOf("6", "7", "8", "9", "A", "B", "C") -> true
                cleanNum in listOf("1", "2", "3", "4", "5") -> false
                else -> ObdDtcParser.isCanProtocolDescription(resolved)
            }
            resolved
        }

    private fun startPollingLoop() {
        pollingJob?.cancel()
        unsupportedCommandCounts.clear()
        polledOnceCommands.clear()
        pollingScheduler.reset()
        pollingJob = engineScope.launch {
            var cycle = 0
            while (isActive) {
                val isTurbo = highSpeedPerformanceMode
                val isSport = !isTurbo && sportPollingMode
                val isChartsFast = pollAllActiveFast && !isSport
                val interval = when {
                    isTurbo -> HIGH_SPEED_POLL_DELAY_MS
                    isSport -> MIN_POLLING_INTERVAL_MS
                    else -> dynamicPollingIntervalMs.coerceAtLeast(MIN_POLLING_INTERVAL_MS)
                }

                val stepResult = pollTelemetryCycle(
                    cycle = cycle,
                    baseIntervalMs = interval,
                    highSpeedTurbo = isTurbo,
                    sportFocused = isSport,
                    pollAllFast = isChartsFast
                )
                when (stepResult) {
                    is PollCycleOutcome.Continue -> Unit
                    is PollCycleOutcome.EnteredStandby -> {
                        enterStandbyMode(
                            device = lastConnectedDevice,
                            batteryVoltage = stepResult.batteryVoltage,
                            protocolDescription = lastProtocolDescription
                        )
                        break
                    }
                    is PollCycleOutcome.TransportError -> {
                        handlePollingTransportError(stepResult.error)
                        break
                    }
                }

                cycle = (cycle + 1) % 1000
                delay(interval)
            }
        }
    }

    private sealed interface PollCycleOutcome {
        data object Continue : PollCycleOutcome
        data class EnteredStandby(val batteryVoltage: Float?) : PollCycleOutcome
        data class TransportError(val error: ObdError) : PollCycleOutcome
    }

    private suspend fun pollTelemetryCycle(
        cycle: Int,
        baseIntervalMs: Long,
        highSpeedTurbo: Boolean,
        sportFocused: Boolean,
        pollAllFast: Boolean
    ): PollCycleOutcome {
        val current = _telemetry.value
        val neededCommands = when {
            highSpeedTurbo -> TURBO_PERFORMANCE_COMMANDS
            sportFocused -> SPORT_PRIORITY_COMMANDS
            else -> resolveRequiredCommands(activeSensorIds)
        }

        var rpm = current.rpm
        var speed = current.speed
        var coolantTemp = current.coolantTemp
        var stft = current.stft
        var ltft = current.ltft
        var maf = current.maf
        var batteryVoltage = current.batteryVoltage
        var throttlePosition = current.throttlePosition
        var engineLoad = current.engineLoad
        var intakeAirTemp = current.intakeAirTemp
        var timingAdvance = current.timingAdvance
        var mapPressureKpa = current.mapPressureKpa
        var barometricPressureKpa = current.barometricPressureKpa
        var fuelPressureKpa = current.fuelPressureKpa
        var fuelRailPressureKpa = current.fuelRailPressureKpa
        var fuelRailGaugePressureKpa = current.fuelRailGaugePressureKpa
        var o2B1S1 = current.o2Bank1Sensor1Voltage
        var o2B1S2 = current.o2Bank1Sensor2Voltage
        var stftBank2 = current.stftBank2
        var ltftBank2 = current.ltftBank2
        var catalystTemp = current.catalystTemp
        var ambientAirTemp = current.ambientAirTemp
        var fuelLevelPercent = current.fuelLevelPercent
        var commandedAfr = current.commandedAfr
        var acceleratorPedalPercent = current.acceleratorPedalPercent
        var controlModuleVoltage = current.controlModuleVoltage
        var engineRunTimeSeconds = current.engineRunTimeSeconds
        var distanceWithMilKm = current.distanceWithMilKm
        var distanceSinceClearKm = current.distanceSinceClearKm
        var absoluteLoadPercent = current.absoluteLoadPercent
        var pingSumMs = 0L
        var pingCount = 0
        var ecuAttempted = 0
        var ecuSucceeded = 0
        val cycleFailedCommands = mutableListOf<Pair<String, Int>>()
        val cycleSucceededSensorIds = mutableSetOf<String>()

        val cycleStartMs = clockMillis()
        for (cmd in neededCommands) {
            val isFirstTime = cmd !in polledOnceCommands
            val tier = ObdPollingScheduler.classifyStandardCommand(cmd)
            if (!pollingScheduler.shouldPoll(
                    key = cmd,
                    tier = tier,
                    nowMs = cycleStartMs,
                    baseIntervalMs = baseIntervalMs,
                    isFirstTime = isFirstTime,
                    forceAllFast = pollAllFast,
                    highSpeedTurbo = highSpeedTurbo
                )
            ) {
                continue
            }

            val failCount = unsupportedCommandCounts[cmd] ?: 0
            if (failCount >= UNSUPPORTED_BACKOFF_THRESHOLD && (cycle % UNSUPPORTED_RETRY_INTERVAL != 0)) {
                continue
            }

            val queryStartMs = clockMillis()
            val resp = queryPidSafely(cmd)
                ?: return PollCycleOutcome.TransportError(
                    ObdError.SocketDisconnected("OBD query failed for $cmd due to closed transport")
                )
            val queryEndMs = clockMillis()
            val queryElapsedMs = (queryEndMs - queryStartMs).coerceAtLeast(1L)
            pingSumMs += queryElapsedMs
            pingCount++
            polledOnceCommands.add(cmd)
            pollingScheduler.recordPolled(cmd, queryEndMs)

            val isEcuCommand = cmd != Elm327Protocol.CMD_BATTERY_VOLTAGE
            if (isEcuCommand) ecuAttempted++

            val parsedOk: Boolean = when (cmd) {
                Elm327Protocol.CMD_RPM -> {
                    val v = ObdPidParser.parseRpm(resp)
                    if (v != null) { rpm = v; true } else {
                        if (Elm327Protocol.isErrorResponse(resp)) rpm = 0
                        false
                    }
                }
                Elm327Protocol.CMD_SPEED -> {
                    val v = ObdPidParser.parseSpeed(resp)
                    if (v != null) { speed = v; true } else {
                        if (Elm327Protocol.isErrorResponse(resp)) speed = 0
                        false
                    }
                }
                Elm327Protocol.CMD_MAF -> {
                    val v = ObdPidParser.parseMaf(resp)
                    if (v != null) { maf = v; true } else {
                        if (Elm327Protocol.isErrorResponse(resp)) maf = 0f
                        false
                    }
                }
                Elm327Protocol.CMD_COOLANT_TEMP -> {
                    ObdPidParser.parseCoolantTemp(resp)?.also { coolantTemp = it } != null
                }
                Elm327Protocol.CMD_STFT_BANK1 -> {
                    ObdPidParser.parseStft(resp)?.also { stft = it } != null
                }
                Elm327Protocol.CMD_LTFT_BANK1 -> {
                    ObdPidParser.parseLtft(resp)?.also { ltft = it } != null
                }
                Elm327Protocol.CMD_STFT_BANK2 -> {
                    ObdPidParser.parseStftBank2(resp)?.also { stftBank2 = it } != null
                }
                Elm327Protocol.CMD_LTFT_BANK2 -> {
                    ObdPidParser.parseLtftBank2(resp)?.also { ltftBank2 = it } != null
                }
                Elm327Protocol.CMD_BATTERY_VOLTAGE -> {
                    val atrv = ObdPidParser.parseBatteryVoltage(resp)
                    if (atrv != null) {
                        batteryVoltage = atrv
                        true
                    } else {
                        val ecuResp = queryPidSafely(Elm327Protocol.CMD_CONTROL_MODULE_VOLTAGE)
                            ?: return PollCycleOutcome.TransportError(
                                ObdError.SocketDisconnected("ECU voltage query failed")
                            )
                        val ecuV = ObdPidParser.parseControlModuleVoltage(ecuResp)
                        if (ecuV != null) {
                            batteryVoltage = ecuV
                            controlModuleVoltage = ecuV
                            true
                        } else {
                            false
                        }
                    }
                }
                Elm327Protocol.CMD_CONTROL_MODULE_VOLTAGE -> {
                    ObdPidParser.parseControlModuleVoltage(resp)?.also { controlModuleVoltage = it } != null
                }
                Elm327Protocol.CMD_THROTTLE_POS -> {
                    ObdPidParser.parseThrottlePosition(resp)?.also { throttlePosition = it } != null
                }
                Elm327Protocol.CMD_ENGINE_LOAD -> {
                    ObdPidParser.parseEngineLoad(resp)?.also { engineLoad = it } != null
                }
                Elm327Protocol.CMD_INTAKE_AIR_TEMP -> {
                    ObdPidParser.parseIntakeAirTemp(resp)?.also { intakeAirTemp = it } != null
                }
                Elm327Protocol.CMD_TIMING_ADVANCE -> {
                    ObdPidParser.parseTimingAdvance(resp)?.also { timingAdvance = it } != null
                }
                Elm327Protocol.CMD_MAP_PRESSURE -> {
                    ObdPidParser.parseMapPressure(resp)?.also { mapPressureKpa = it } != null
                }
                Elm327Protocol.CMD_BARO_PRESSURE -> {
                    ObdPidParser.parseBaroPressure(resp)?.also { barometricPressureKpa = it } != null
                }
                Elm327Protocol.CMD_FUEL_PRESSURE -> {
                    ObdPidParser.parseFuelPressure(resp)?.also { fuelPressureKpa = it } != null
                }
                Elm327Protocol.CMD_FUEL_RAIL_PRESSURE -> {
                    ObdPidParser.parseFuelRailPressure(resp)?.also { fuelRailPressureKpa = it } != null
                }
                Elm327Protocol.CMD_FUEL_RAIL_GAUGE_PRESSURE -> {
                    ObdPidParser.parseFuelRailGaugePressure(resp)?.also { fuelRailGaugePressureKpa = it } != null
                }
                Elm327Protocol.CMD_O2_B1S1 -> {
                    ObdPidParser.parseO2Bank1Sensor1Voltage(resp)?.also { o2B1S1 = it } != null
                }
                Elm327Protocol.CMD_O2_B1S2 -> {
                    ObdPidParser.parseO2Bank1Sensor2Voltage(resp)?.also { o2B1S2 = it } != null
                }
                Elm327Protocol.CMD_CATALYST_TEMP -> {
                    ObdPidParser.parseCatalystTemp(resp)?.also { catalystTemp = it } != null
                }
                Elm327Protocol.CMD_AMBIENT_AIR_TEMP -> {
                    ObdPidParser.parseAmbientAirTemp(resp)?.also { ambientAirTemp = it } != null
                }
                Elm327Protocol.CMD_FUEL_LEVEL -> {
                    ObdPidParser.parseFuelLevel(resp)?.also { fuelLevelPercent = it } != null
                }
                Elm327Protocol.CMD_COMMANDED_EQUIV_RATIO -> {
                    ObdPidParser.parseCommandedAfr(resp)?.also { commandedAfr = it } != null
                }
                Elm327Protocol.CMD_ACCELERATOR_PEDAL -> {
                    ObdPidParser.parseAcceleratorPedal(resp)?.also { acceleratorPedalPercent = it } != null
                }
                Elm327Protocol.CMD_ENGINE_RUNTIME -> {
                    ObdPidParser.parseEngineRunTime(resp)?.also { engineRunTimeSeconds = it } != null
                }
                Elm327Protocol.CMD_MIL_DISTANCE -> {
                    ObdPidParser.parseMilDistance(resp)?.also { distanceWithMilKm = it } != null
                }
                Elm327Protocol.CMD_DIST_SINCE_CLEAR -> {
                    ObdPidParser.parseDistanceSinceClear(resp)?.also { distanceSinceClearKm = it } != null
                }
                Elm327Protocol.CMD_ABSOLUTE_LOAD -> {
                    ObdPidParser.parseAbsoluteLoad(resp)?.also { absoluteLoadPercent = it } != null
                }
                else -> false
            }

            val affectedSensors = commandToSensorIds(cmd)
            if (parsedOk) {
                if (isEcuCommand) ecuSucceeded++
                unsupportedCommandCounts[cmd] = 0
                if (affectedSensors.isNotEmpty()) {
                    cycleSucceededSensorIds.addAll(affectedSensors)
                }
            } else if (Elm327Protocol.isErrorResponse(resp)) {
                cycleFailedCommands.add(cmd to failCount)
            }
        }

        // Persist newly confirmed supported PIDs and protect against false "غير مدعوم" when ECU sleeps.
        if (cycleSucceededSensorIds.isNotEmpty()) {
            _knownSupportedSensorIds.value = _knownSupportedSensorIds.value + cycleSucceededSensorIds
            if (_unsupportedSensorIds.value.any { it in cycleSucceededSensorIds }) {
                _unsupportedSensorIds.value = _unsupportedSensorIds.value - cycleSucceededSensorIds
            }
        }

        val shouldEnterStandby = standbyTracker.recordPollingCycle(
            ecuAttempted = ecuAttempted,
            ecuSucceeded = ecuSucceeded
        )
        if (shouldEnterStandby) {
            // Confirm adapter is still powered via ATRV before deciding standby vs true BT drop.
            val adapterVoltage = probeAdapterVoltageOnly()
            if (adapterVoltage != null || activeTransport?.isConnected == true) {
                return PollCycleOutcome.EnteredStandby(adapterVoltage ?: batteryVoltage.takeIf { it > 0f })
            }
            return PollCycleOutcome.TransportError(
                ObdError.SocketDisconnected("Adapter unreachable during ignition-off check")
            )
        }

        if (ecuSucceeded > 0) {
            val knownNow = _knownSupportedSensorIds.value
            for ((failedCmd, prevCount) in cycleFailedCommands) {
                val nextCount = prevCount + 1
                unsupportedCommandCounts[failedCmd] = nextCount
                if (nextCount >= UNSUPPORTED_BACKOFF_THRESHOLD) {
                    val sensorsToMark = commandToSensorIds(failedCmd).filter { sensorId ->
                        standbyTracker.shouldMarkUnsupported(
                            ecuSucceededInCycle = ecuSucceeded,
                            sensorId = sensorId,
                            knownSupported = knownNow,
                            isStandby = false
                        )
                    }.toSet()
                    if (sensorsToMark.isNotEmpty()) {
                        _unsupportedSensorIds.value = _unsupportedSensorIds.value + sensorsToMark
                    }
                }
            }
        }

        val updatedCustomValues = if (!highSpeedTurbo && !sportFocused && customPids.isNotEmpty()) {
            pollCustomPidsCycle(
                cycle = cycle,
                baseIntervalMs = baseIntervalMs,
                pollAllFast = pollAllFast,
                ecuAliveThisCycle = ecuSucceeded > 0
            )
        } else {
            customPidValuesCache
        }

        val avgPingMs = if (pingCount > 0) {
            (pingSumMs / pingCount).toInt().coerceIn(1, 999)
        } else {
            current.responsePingMs
        }
        val fuelEconomy = FuelEconomyCalculator.calculateKmPerLiter(speed, maf)
        _telemetry.value = VehicleTelemetry(
            rpm = rpm,
            speed = speed,
            coolantTemp = coolantTemp,
            stft = stft,
            ltft = ltft,
            maf = maf,
            batteryVoltage = batteryVoltage,
            fuelEconomy = fuelEconomy,
            throttlePosition = throttlePosition,
            engineLoad = engineLoad,
            intakeAirTemp = intakeAirTemp,
            timingAdvance = timingAdvance,
            mapPressureKpa = mapPressureKpa,
            barometricPressureKpa = barometricPressureKpa,
            fuelPressureKpa = fuelPressureKpa,
            fuelRailPressureKpa = fuelRailPressureKpa,
            fuelRailGaugePressureKpa = fuelRailGaugePressureKpa,
            o2Bank1Sensor1Voltage = o2B1S1,
            o2Bank1Sensor2Voltage = o2B1S2,
            stftBank2 = stftBank2,
            ltftBank2 = ltftBank2,
            catalystTemp = catalystTemp,
            ambientAirTemp = ambientAirTemp,
            fuelLevelPercent = fuelLevelPercent,
            commandedAfr = commandedAfr,
            acceleratorPedalPercent = acceleratorPedalPercent,
            controlModuleVoltage = controlModuleVoltage,
            engineRunTimeSeconds = engineRunTimeSeconds,
            distanceWithMilKm = distanceWithMilKm,
            distanceSinceClearKm = distanceSinceClearKm,
            absoluteLoadPercent = absoluteLoadPercent,
            customPidValues = updatedCustomValues,
            timestampMillis = clockMillis(),
            responsePingMs = avgPingMs
        )
        return PollCycleOutcome.Continue
    }

    private suspend fun pollCustomPidsCycle(
        cycle: Int,
        baseIntervalMs: Long,
        pollAllFast: Boolean,
        ecuAliveThisCycle: Boolean = true
    ): Map<String, Float> {
        val list = customPids
        if (list.isEmpty()) return customPidValuesCache
        var nextMap: MutableMap<String, Float>? = null
        val cycleNowMs = clockMillis()

        for (pid in list) {
            val isViewed = pid.sensorId in activeSensorIds
            val tier = ObdPollingScheduler.classifyCustomPid(pid)
            val schedulerKey = "CUSTOM_POLL_${pid.id}"
            val isFirstTime = pid.sensorId !in customPidValuesCache
            if (!isViewed && !isFirstTime && !pollAllFast && tier == PollingTier.FAST) {
                continue
            }
            if (!pollingScheduler.shouldPoll(
                    key = schedulerKey,
                    tier = tier,
                    nowMs = cycleNowMs,
                    baseIntervalMs = baseIntervalMs,
                    isFirstTime = isFirstTime,
                    forceAllFast = pollAllFast,
                    highSpeedTurbo = false
                )
            ) {
                continue
            }

            val backoffKey = "CUSTOM_${pid.id}_${pid.normalizedCommandHex}"
            val failCount = unsupportedCommandCounts[backoffKey] ?: 0
            if (failCount >= UNSUPPORTED_BACKOFF_THRESHOLD && (cycle % UNSUPPORTED_RETRY_INTERVAL != 0)) {
                continue
            }

            val resp = queryCustomPidSafely(
                header = pid.normalizedHeader,
                commandHex = pid.normalizedCommandHex
            ) ?: continue
            pollingScheduler.recordPolled(schedulerKey, clockMillis())

            val extraction = PidFormulaEvaluator.extractResponseBytes(pid.normalizedCommandHex, resp)
            val evaluated = if (extraction.errorArabic == null) {
                PidFormulaEvaluator.evaluate(pid.formula, extraction.bytes)
            } else null

            if (evaluated != null) {
                if (customPidValuesCache[pid.sensorId] != evaluated) {
                    val mutable = nextMap ?: customPidValuesCache.toMutableMap().also { nextMap = it }
                    mutable[pid.sensorId] = evaluated
                }
                unsupportedCommandCounts[backoffKey] = 0
                _knownSupportedSensorIds.value = _knownSupportedSensorIds.value + pid.sensorId
                if (pid.sensorId in _unsupportedSensorIds.value) {
                    _unsupportedSensorIds.value = _unsupportedSensorIds.value - pid.sensorId
                }
            } else if (Elm327Protocol.isErrorResponse(resp) || extraction.errorArabic != null) {
                unsupportedCommandCounts[backoffKey] = failCount + 1
                val canMarkUnsupported = standbyTracker.shouldMarkUnsupported(
                    ecuSucceededInCycle = if (ecuAliveThisCycle) 1 else 0,
                    sensorId = pid.sensorId,
                    knownSupported = _knownSupportedSensorIds.value,
                    isStandby = _connectionState.value is ObdConnectionState.AdapterStandbyIgnitionOff
                )
                if (canMarkUnsupported && failCount + 1 >= UNSUPPORTED_BACKOFF_THRESHOLD) {
                    _unsupportedSensorIds.value = _unsupportedSensorIds.value + pid.sensorId
                }
            }
        }

        val committed = nextMap
        if (committed != null) {
            customPidValuesCache = committed
            return committed
        }
        return customPidValuesCache
    }

    private suspend fun queryCustomPidSafely(header: String?, commandHex: String): String? =
        commandMutex.withLock {
            if (activeTransport?.isConnected != true) return@withLock null
            var switchedHeader = false
            try {
                if (!header.isNullOrBlank()) {
                    val hdrRes = executeCommandLocked("ATSH $header", Elm327Protocol.DEFAULT_TIMEOUT_MS)
                    if (hdrRes.isSuccess) switchedHeader = true
                }
                executeCommandLocked(commandHex, Elm327Protocol.DEFAULT_TIMEOUT_MS).getOrNull()
            } finally {
                if (switchedHeader) {
                    executeCommandLocked("ATSH 7DF", Elm327Protocol.DEFAULT_TIMEOUT_MS)
                }
            }
        }

    private fun resolveRequiredCommands(sensorIds: Set<String>): List<String> {
        val commands = LinkedHashSet<String>(sensorIds.size + 4)
        for (sensorId in sensorIds) {
            when (sensorId) {
                "rpm" -> commands.add(Elm327Protocol.CMD_RPM)
                "speed" -> commands.add(Elm327Protocol.CMD_SPEED)
                "coolant_temp" -> commands.add(Elm327Protocol.CMD_COOLANT_TEMP)
                "stft" -> commands.add(Elm327Protocol.CMD_STFT_BANK1)
                "ltft" -> commands.add(Elm327Protocol.CMD_LTFT_BANK1)
                "total_trim" -> {
                    commands.add(Elm327Protocol.CMD_STFT_BANK1)
                    commands.add(Elm327Protocol.CMD_LTFT_BANK1)
                }
                "maf" -> commands.add(Elm327Protocol.CMD_MAF)
                "estimated_maf" -> commands.add(Elm327Protocol.CMD_RPM)
                "battery_voltage" -> commands.add(Elm327Protocol.CMD_BATTERY_VOLTAGE)
                "control_module_voltage" -> commands.add(Elm327Protocol.CMD_CONTROL_MODULE_VOLTAGE)
                "fuel_economy", "trip_avg_fuel_economy", "fuel_consumption" -> {
                    commands.add(Elm327Protocol.CMD_SPEED)
                    commands.add(Elm327Protocol.CMD_MAF)
                    commands.add(Elm327Protocol.CMD_RPM)
                }
                "fuel_flow", "fuel_cost_hour" -> {
                    commands.add(Elm327Protocol.CMD_MAF)
                    commands.add(Elm327Protocol.CMD_RPM)
                }
                "estimated_torque", "estimated_power" -> {
                    commands.add(Elm327Protocol.CMD_RPM)
                    commands.add(Elm327Protocol.CMD_MAF)
                }
                "tps" -> commands.add(Elm327Protocol.CMD_THROTTLE_POS)
                "engine_load" -> commands.add(Elm327Protocol.CMD_ENGINE_LOAD)
                "intake_air_temp" -> commands.add(Elm327Protocol.CMD_INTAKE_AIR_TEMP)
                "timing_advance" -> commands.add(Elm327Protocol.CMD_TIMING_ADVANCE)
                "map_pressure" -> commands.add(Elm327Protocol.CMD_MAP_PRESSURE)
                "baro_pressure" -> commands.add(Elm327Protocol.CMD_BARO_PRESSURE)
                "fuel_pressure" -> commands.add(Elm327Protocol.CMD_FUEL_PRESSURE)
                "fuel_rail_pressure" -> commands.add(Elm327Protocol.CMD_FUEL_RAIL_PRESSURE)
                "fuel_rail_gauge_pressure" -> commands.add(Elm327Protocol.CMD_FUEL_RAIL_GAUGE_PRESSURE)
                "o2_b1s1" -> commands.add(Elm327Protocol.CMD_O2_B1S1)
                "o2_b1s2" -> commands.add(Elm327Protocol.CMD_O2_B1S2)
                "stft_bank2" -> commands.add(Elm327Protocol.CMD_STFT_BANK2)
                "ltft_bank2" -> commands.add(Elm327Protocol.CMD_LTFT_BANK2)
                "catalyst_temp" -> commands.add(Elm327Protocol.CMD_CATALYST_TEMP)
                "ambient_air_temp" -> commands.add(Elm327Protocol.CMD_AMBIENT_AIR_TEMP)
                "fuel_level" -> commands.add(Elm327Protocol.CMD_FUEL_LEVEL)
                "lambda_afr" -> commands.add(Elm327Protocol.CMD_COMMANDED_EQUIV_RATIO)
                "accelerator_pedal" -> commands.add(Elm327Protocol.CMD_ACCELERATOR_PEDAL)
                "engine_runtime" -> commands.add(Elm327Protocol.CMD_ENGINE_RUNTIME)
                "mil_distance" -> commands.add(Elm327Protocol.CMD_MIL_DISTANCE)
                "dist_since_clear" -> commands.add(Elm327Protocol.CMD_DIST_SINCE_CLEAR)
                "absolute_load" -> commands.add(Elm327Protocol.CMD_ABSOLUTE_LOAD)
            }
        }
        val ordered = LinkedHashSet<String>(commands.size)
        if (Elm327Protocol.CMD_RPM in commands) ordered.add(Elm327Protocol.CMD_RPM)
        if (Elm327Protocol.CMD_SPEED in commands) ordered.add(Elm327Protocol.CMD_SPEED)
        for (cmd in commands) {
            if (ObdPollingScheduler.classifyStandardCommand(cmd) == PollingTier.FAST) {
                ordered.add(cmd)
            }
        }
        ordered.addAll(commands)
        return if (ordered.isEmpty()) {
            listOf(Elm327Protocol.CMD_RPM, Elm327Protocol.CMD_SPEED, Elm327Protocol.CMD_COOLANT_TEMP)
        } else {
            ordered.toList()
        }
    }

    /**
     * Returns cleaned response string (possibly `NO DATA`), or `null` if a fatal transport error occurred.
     */
    private suspend fun queryPidSafely(command: String): String? = commandMutex.withLock {
        val timeout = if (isFirstObdQuery) {
            Elm327Protocol.SEARCHING_TIMEOUT_MS
        } else {
            Elm327Protocol.DEFAULT_TIMEOUT_MS
        }
        val result = executeCommandLocked(command, timeout)
        isFirstObdQuery = false

        result.fold(
            onSuccess = { it },
            onFailure = { throwable ->
                val error = (throwable as? ObdException)?.error
                when (error) {
                    is ObdError.SocketDisconnected,
                    is ObdError.NotConnected -> null
                    is ObdError.CommandTimeout -> "" // Tolerate transient ECU timeout without dropping link
                    else -> ""
                }
            }
        )
    }

    private suspend fun executeCommandLocked(command: String, timeoutMs: Long): Result<String> {
        val transport = activeTransport
        if (transport == null || !transport.isConnected) {
            return Result.failure(ObdException(ObdError.SocketDisconnected("OBD transport not connected")))
        }
        return transport.sendAndReceive(command, timeoutMs).map { rawResponse ->
            val cleaned = Elm327Protocol.cleanRawResponse(rawResponse, command)
            if (cleaned.isNotBlank() && !Elm327Protocol.isErrorResponse(cleaned)) {
                lastValidObdResponseMs = clockMillis()
            }
            cleaned
        }
    }

    private suspend fun handlePollingTransportError(error: ObdError) {
        connectionMutex.withLock {
            closeConnectionLocked()
            if (manualDisconnectRequested || isConnectCancelled || suppressPollingErrorForReconnect) {
                return@withLock
            }
            val reconnectTarget = lastTargetAddress
            if (reconnectTarget != null && (autoReconnectEnabled || hadConnectedSession)) {
                appendLog(
                    step = "انقطاع قناة الـ OBD",
                    outcome = "محاولة إعادة الاتصال التلقائي المتدرج...",
                    isError = true
                )
                scheduleExponentialBackoffReconnect(
                    deviceAddress = reconnectTarget,
                    initialCooldownMs = RECONNECT_INITIAL_COOLDOWN_MS,
                    resetAttemptCounter = true
                )
            } else {
                _connectionState.value = ObdConnectionState.Error(error)
            }
        }
    }

    private fun startWatchdogLoop(targetAddress: String) {
        watchdogJob?.cancel()
        watchdogJob = engineScope.launch {
            while (isActive) {
                delay(WATCHDOG_CHECK_INTERVAL_MS)
                if (manualDisconnectRequested || isConnectCancelled) break
                if (_connectionState.value !is ObdConnectionState.Connected) continue
                val silentElapsedMs = clockMillis() - lastValidObdResponseMs
                if (silentElapsedMs >= WATCHDOG_STALE_TIMEOUT_MS) {
                    // Check if adapter is still powered (ignition OFF) before closing Bluetooth.
                    val adapterVoltage = probeAdapterVoltageOnly()
                    if (adapterVoltage != null) {
                        enterStandbyMode(
                            device = lastConnectedDevice ?: (_connectionState.value as? ObdConnectionState.Connected)?.device,
                            batteryVoltage = adapterVoltage,
                            protocolDescription = lastProtocolDescription
                        )
                        break
                    }
                    appendLog(
                        step = "مراقب النبض (ACC Watchdog)",
                        outcome = "تجمّد الاتصال لمدة ${silentElapsedMs / 1000} ثوانٍ — إغلاق القناة وإعادة الاتصال الصامت",
                        isError = true
                    )
                    forceCloseDeadTransportForReconnect(targetAddress)
                    scheduleExponentialBackoffReconnect(
                        deviceAddress = targetAddress,
                        initialCooldownMs = RECONNECT_INITIAL_COOLDOWN_MS,
                        resetAttemptCounter = true
                    )
                    break
                }
            }
        }
    }

    private data class AdapterEcuProbeResult(
        val transportLost: Boolean,
        val batteryVoltage: Float?,
        val ecuResponding: Boolean
    )

    private suspend fun probeAdapterVoltageOnly(): Float? = commandMutex.withLock {
        if (activeTransport?.isConnected != true) return@withLock null
        val resp = executeCommandLocked(Elm327Protocol.CMD_BATTERY_VOLTAGE, Elm327Protocol.DEFAULT_TIMEOUT_MS)
        resp.getOrNull()?.let(ObdPidParser::parseBatteryVoltage)
    }

    private suspend fun probeAdapterAndEcu(): AdapterEcuProbeResult = commandMutex.withLock {
        if (activeTransport?.isConnected != true) {
            return@withLock AdapterEcuProbeResult(transportLost = true, batteryVoltage = null, ecuResponding = false)
        }
        val atrvRes = executeCommandLocked(Elm327Protocol.CMD_BATTERY_VOLTAGE, Elm327Protocol.DEFAULT_TIMEOUT_MS)
        val atrvErr = (atrvRes.exceptionOrNull() as? ObdException)?.error
        if (atrvErr is ObdError.SocketDisconnected || atrvErr is ObdError.NotConnected) {
            return@withLock AdapterEcuProbeResult(transportLost = true, batteryVoltage = null, ecuResponding = false)
        }
        val batteryV = atrvRes.getOrNull()?.let(ObdPidParser::parseBatteryVoltage)

        val ping0100 = executeCommandLocked(Elm327Protocol.CMD_SUPPORTED_PIDS_01_20, Elm327Protocol.DEFAULT_TIMEOUT_MS)
        val ping0100Err = (ping0100.exceptionOrNull() as? ObdException)?.error
        if (ping0100Err is ObdError.SocketDisconnected || ping0100Err is ObdError.NotConnected) {
            return@withLock AdapterEcuProbeResult(transportLost = true, batteryVoltage = batteryV, ecuResponding = false)
        }
        val body0100 = ping0100.getOrNull().orEmpty()
        if (ping0100.isSuccess && body0100.isNotBlank() && !Elm327Protocol.isErrorResponse(body0100)) {
            return@withLock AdapterEcuProbeResult(transportLost = false, batteryVoltage = batteryV, ecuResponding = true)
        }

        // Fallback single lightweight RPM ping in case 0100 was rejected transiently
        val pingRpm = executeCommandLocked(Elm327Protocol.CMD_RPM, Elm327Protocol.DEFAULT_TIMEOUT_MS)
        val pingRpmErr = (pingRpm.exceptionOrNull() as? ObdException)?.error
        if (pingRpmErr is ObdError.SocketDisconnected || pingRpmErr is ObdError.NotConnected) {
            return@withLock AdapterEcuProbeResult(transportLost = true, batteryVoltage = batteryV, ecuResponding = false)
        }
        val bodyRpm = pingRpm.getOrNull().orEmpty()
        val ecuAlive = pingRpm.isSuccess && ObdPidParser.parseRpm(bodyRpm) != null
        AdapterEcuProbeResult(transportLost = false, batteryVoltage = batteryV, ecuResponding = ecuAlive)
    }

    private fun enterStandbyMode(
        device: ObdDevice?,
        batteryVoltage: Float?,
        protocolDescription: String
    ) {
        if (manualDisconnectRequested || isConnectCancelled) return
        val targetDevice = device ?: return
        pollingJob?.cancel()
        pollingJob = null
        watchdogJob?.cancel()
        watchdogJob = null
        standbyTracker.reset()

        val currentTel = _telemetry.value
        val resolvedV = batteryVoltage ?: currentTel.batteryVoltage.takeIf { it > 0f }
        _telemetry.value = currentTel.copy(
            rpm = 0,
            speed = 0,
            maf = 0f,
            fuelEconomy = 0f,
            batteryVoltage = resolvedV ?: currentTel.batteryVoltage,
            timestampMillis = clockMillis()
        )
        _connectionState.value = ObdConnectionState.AdapterStandbyIgnitionOff(
            device = targetDevice,
            batteryVoltage = resolvedV,
            protocolDescription = protocolDescription
        )
        val voltSuffix = resolvedV?.let { " (${String.format(Locale.US, "%.1fV", it)})" }.orEmpty()
        appendLog(
            step = "وضع السكون (السلف مطفأ)",
            outcome = "القطعة متصلة$voltSuffix — إيقاف الاستطلاع العالي والفحص الهادئ كل 12 ثانية"
        )
        startStandbyProbeLoop(targetDevice, protocolDescription)
    }

    private fun startStandbyProbeLoop(device: ObdDevice, protocolDescription: String) {
        standbyProbeJob?.cancel()
        standbyProbeJob = engineScope.launch {
            while (isActive && !manualDisconnectRequested) {
                delay(EcuStandbyTracker.STANDBY_PROBE_INTERVAL_MS)
                if (manualDisconnectRequested || isConnectCancelled) break
                if (_connectionState.value !is ObdConnectionState.AdapterStandbyIgnitionOff) break

                val woken = performSingleStandbyProbe(device, protocolDescription)
                if (woken) break
            }
        }
    }

    private suspend fun performSingleStandbyProbe(
        device: ObdDevice,
        protocolDescription: String
    ): Boolean {
        val probe = probeAdapterAndEcu()
        val decision = standbyTracker.evaluateStandbyProbe(
            transportAlive = !probe.transportLost && activeTransport?.isConnected == true,
            adapterVoltage = probe.batteryVoltage,
            ecuPingSucceeded = probe.ecuResponding
        )
        when (decision) {
            StandbyProbeDecision.WAKE_TO_LIVE -> {
                if (manualDisconnectRequested || isConnectCancelled) return true
                standbyProbeJob?.cancel()
                standbyProbeJob = null
                lastValidObdResponseMs = clockMillis()
                standbyTracker.reset()
                _connectionState.value = ObdConnectionState.Connected(
                    device = device,
                    protocolDescription = protocolDescription
                )
                appendLog(
                    step = "استيقاظ المحرك",
                    outcome = "تم رصد استجابة ECU — استئناف القراءات الحية فوراً",
                    isSuccess = true
                )
                startPollingLoop()
                startWatchdogLoop(device.address)
                return true
            }
            StandbyProbeDecision.STAY_IN_STANDBY -> {
                val volt = probe.batteryVoltage
                if (volt != null) {
                    val cur = _connectionState.value
                    if (cur is ObdConnectionState.AdapterStandbyIgnitionOff && cur.batteryVoltage != volt) {
                        _connectionState.value = cur.copy(batteryVoltage = volt)
                    }
                    _telemetry.value = _telemetry.value.copy(
                        batteryVoltage = volt,
                        timestampMillis = clockMillis()
                    )
                }
                return false
            }
            StandbyProbeDecision.TRANSPORT_LOST -> {
                connectionMutex.withLock {
                    closeConnectionLocked()
                    if (!manualDisconnectRequested) {
                        _connectionState.value = ObdConnectionState.Disconnected
                    }
                }
                return true
            }
        }
    }

    private fun forceCloseDeadTransportForReconnect(targetAddress: String) {
        suppressPollingErrorForReconnect = true
        watchdogJob?.cancel()
        watchdogJob = null
        pollingJob?.cancel()
        pollingJob = null

        val pSock: BluetoothSocket?
        val pTransport: ObdTransport?
        val aTransport: ObdTransport?
        synchronized(transportLock) {
            pSock = pendingSocket
            pTransport = pendingTransport
            aTransport = activeTransport
            pendingSocket = null
            pendingTransport = null
            activeTransport = null
        }
        runCatching { pSock?.close() }
        runCatching { pTransport?.close() }
        runCatching { aTransport?.close() }
        resetSessionCounters()

        _connectionState.value = ObdConnectionState.Connecting(
            deviceName = lastConnectedDeviceName,
            deviceAddress = targetAddress
        )
    }

    private fun scheduleExponentialBackoffReconnect(
        deviceAddress: String,
        initialCooldownMs: Long,
        resetAttemptCounter: Boolean
    ) {
        val normalizedAddress = deviceAddress.trim().uppercase(Locale.US)
        if (!BluetoothAdapter.checkBluetoothAddress(normalizedAddress)) return
        synchronized(reconnectLock) {
            if (manualDisconnectRequested) return
            if (reconnectJob?.isActive == true && !resetAttemptCounter) return
            reconnectJob?.cancel()
            _isAutoReconnecting.value = true
            reconnectJob = engineScope.launch {
                var lastError: ObdError = ObdError.ConnectionFailed("تعذّر استعادة اتصال OBD")
                val delaysMs = longArrayOf(
                    initialCooldownMs.coerceAtLeast(350L),
                    2_500L,
                    5_000L,
                    10_000L,
                    20_000L
                )
                try {
                    for ((index, waitMs) in delaysMs.withIndex()) {
                        if (manualDisconnectRequested || !isActive) return@launch
                        val attempt = index + 1
                        _connectionState.value = ObdConnectionState.Connecting(
                            deviceName = lastConnectedDeviceName,
                            deviceAddress = normalizedAddress
                        )
                        appendLog(
                            step = "إعادة الاتصال المتدرج (#$attempt)",
                            outcome = "تهدئة ${waitMs}ms قبل المحاولة..."
                        )
                        delay(waitMs)
                        if (manualDisconnectRequested || !isActive) return@launch
                        if (bluetoothAdapter?.isEnabled != true) {
                            appendLog(
                                step = "إعادة الاتصال المتدرج (#$attempt)",
                                outcome = "البلوتوث مغلق — الانتقال لوضع الاستعداد الهادئ"
                            )
                            _connectionState.value = ObdConnectionState.Disconnected
                            return@launch
                        }

                        val res = connectInternal(
                            deviceAddress = normalizedAddress,
                            fromAutoReconnect = true
                        )
                        if (res.isSuccess) {
                            appendLog(
                                step = "إعادة الاتصال المتدرج (#$attempt)",
                                outcome = "عادت قناة الـ OBD للعمل بنجاح",
                                isSuccess = true
                            )
                            return@launch
                        }
                        val err = (res.exceptionOrNull() as? ObdException)?.error
                        if (err != null) {
                            lastError = err
                        }
                        if (err is ObdError.BluetoothUnsupported ||
                            err is ObdError.MissingPermission ||
                            err is ObdError.InvalidDeviceAddress
                        ) {
                            break
                        }
                    }
                    if (!manualDisconnectRequested) {
                        if (autoReconnectEnabled) {
                            appendLog(
                                step = "وضع السكون (vLinker)",
                                outcome = "المحول نائم حالياً — الانتقال للمراقبة الخلفية الهادئة حتى الاستيقاظ"
                            )
                            _connectionState.value = ObdConnectionState.Disconnected
                        } else {
                            _connectionState.value = ObdConnectionState.Error(lastError)
                        }
                    }
                } finally {
                    _isAutoReconnecting.value = false
                    val currentJob = currentCoroutineContext().job
                    synchronized(reconnectLock) {
                        if (reconnectJob === currentJob) {
                            reconnectJob = null
                        }
                    }
                }
            }
        }
    }

    private fun cancelAutoReconnectLocked() {
        synchronized(reconnectLock) {
            reconnectJob?.cancel()
            reconnectJob = null
            _isAutoReconnecting.value = false
        }
    }

    private fun forceAbortConnection(cancelReconnect: Boolean = true) {
        if (cancelReconnect) {
            cancelAutoReconnectLocked()
        }
        isConnectCancelled = true
        connectJob?.cancel()
        connectJob = null
        standbyProbeJob?.cancel()
        standbyProbeJob = null
        watchdogJob?.cancel()
        watchdogJob = null
        pollingJob?.cancel()
        pollingJob = null

        val pSock: BluetoothSocket?
        val pTransport: ObdTransport?
        val aTransport: ObdTransport?
        synchronized(transportLock) {
            pSock = pendingSocket
            pTransport = pendingTransport
            aTransport = activeTransport
            pendingSocket = null
            pendingTransport = null
            activeTransport = null
        }
        runCatching { pSock?.close() }
        runCatching { pTransport?.close() }
        runCatching { aTransport?.close() }

        resetSessionCounters()
    }

    private fun closeConnectionLocked() {
        standbyProbeJob?.cancel()
        standbyProbeJob = null
        watchdogJob?.cancel()
        watchdogJob = null
        pollingJob?.cancel()
        pollingJob = null

        val pSock: BluetoothSocket?
        val pTransport: ObdTransport?
        val aTransport: ObdTransport?
        synchronized(transportLock) {
            pSock = pendingSocket
            pTransport = pendingTransport
            aTransport = activeTransport
            pendingSocket = null
            pendingTransport = null
            activeTransport = null
        }
        runCatching { pSock?.close() }
        runCatching { pTransport?.close() }
        runCatching { aTransport?.close() }

        resetSessionCounters()
    }

    private fun resetSessionCounters() {
        isFirstObdQuery = true
        highSpeedPerformanceMode = false
        sportPollingMode = false
        isCanProtocol = true
        standbyTracker.reset()
        unsupportedCommandCounts.clear()
        polledOnceCommands.clear()
        pollingScheduler.reset()
        // Never wipe _knownSupportedSensorIds here so standby / transient drops keep supported history.
        _unsupportedSensorIds.value = emptySet()
    }

    @SuppressLint("MissingPermission")
    private fun startBleScanLocked(adapter: BluetoothAdapter): Boolean {
        val scanner = runCatching { adapter.bluetoothLeScanner }.getOrNull() ?: return false
        val settings = ScanSettings.Builder()
            .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
            .build()

        val callback = object : ScanCallback() {
            override fun onScanResult(callbackType: Int, result: ScanResult?) {
                if (result != null) {
                    processBleScanResult(result)
                }
            }

            override fun onBatchScanResults(results: List<ScanResult>?) {
                results.orEmpty().forEach { result ->
                    processBleScanResult(result)
                }
            }

            override fun onScanFailed(errorCode: Int) {
                activeBleScanCallback = null
                activeBleScanner = null
            }
        }

        return try {
            scanner.startScan(emptyList<ScanFilter>(), settings, callback)
            activeBleScanner = scanner
            activeBleScanCallback = callback
            true
        } catch (_: Throwable) {
            activeBleScanCallback = null
            activeBleScanner = null
            false
        }
    }

    @SuppressLint("MissingPermission")
    private fun processBleScanResult(result: ScanResult) {
        val device = result.device ?: return
        val normalizedAddr = device.address?.trim()?.uppercase(Locale.US) ?: return
        val now = clockMillis()
        val prev = lastBleSeenMsByAddress[normalizedAddr]
        if (prev != null && (now - prev) < BLE_SCAN_THROTTLE_MS) {
            return
        }
        lastBleSeenMsByAddress[normalizedAddr] = now

        val advertisedName = runCatching { result.scanRecord?.deviceName }.getOrNull()
        val hasKnownObdService = runCatching {
            result.scanRecord?.serviceUuids.orEmpty().any { parcelUuid ->
                BleObdProfiles.isKnownObdServiceUuid(parcelUuid.uuid)
            }
        }.getOrDefault(false)

        engineScope.launch {
            val isBonded = runCatching {
                device.bondState == BluetoothDevice.BOND_BONDED
            }.getOrDefault(false)

            upsertDiscoveredDevice(
                device.toObdDevice(
                    isPaired = isBonded,
                    rssi = result.rssi,
                    fallbackName = advertisedName,
                    extraLikelyObd = hasKnownObdService,
                    observedBle = true
                )
            )
        }
    }

    @SuppressLint("MissingPermission")
    private fun stopAllScansSafely(cancelTimeoutJob: Boolean = true) {
        if (cancelTimeoutJob) {
            discoveryTimeoutJob?.cancel()
            discoveryTimeoutJob = null
        }

        val adapter = bluetoothAdapter
        if (adapter != null && ObdPermissions.hasBluetoothScanPermission(appContext)) {
            runCatching { adapter.cancelDiscovery() }
        }
        stopBleScanSafely()
        _isDiscovering.value = false
        unregisterDiscoveryReceiverSafely()
    }

    @SuppressLint("MissingPermission")
    private fun stopBleScanSafely() {
        val scanner = activeBleScanner
        val callback = activeBleScanCallback
        activeBleScanner = null
        activeBleScanCallback = null
        if (scanner != null && callback != null && ObdPermissions.hasBluetoothScanPermission(appContext)) {
            runCatching { scanner.stopScan(callback) }
        }
    }

    @SuppressLint("MissingPermission")
    private fun registerTemporaryBondReceiver(targetAddress: String) {
        unregisterBondReceiverSafely()
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                if (intent?.action != BluetoothDevice.ACTION_BOND_STATE_CHANGED) return
                val dev = extractBluetoothDevice(intent) ?: return
                if (!dev.address.equals(targetAddress, ignoreCase = true)) return
                val state = intent.getIntExtra(BluetoothDevice.EXTRA_BOND_STATE, BluetoothDevice.ERROR)
                if (state == BluetoothDevice.BOND_BONDED || state == BluetoothDevice.BOND_NONE) {
                    engineScope.launch {
                        upsertDiscoveredDevice(
                            dev.toObdDevice(isPaired = state == BluetoothDevice.BOND_BONDED, rssi = null)
                        )
                    }
                    unregisterBondReceiverSafely()
                }
            }
        }
        runCatching {
            ContextCompat.registerReceiver(
                appContext,
                receiver,
                IntentFilter(BluetoothDevice.ACTION_BOND_STATE_CHANGED),
                ContextCompat.RECEIVER_EXPORTED
            )
            bondStateReceiver = receiver
            bondCleanupJob = engineScope.launch {
                delay(BOND_OBSERVER_TIMEOUT_MS)
                unregisterBondReceiverSafely()
            }
        }
    }

    private fun unregisterBondReceiverSafely() {
        bondCleanupJob?.cancel()
        bondCleanupJob = null
        val receiver = bondStateReceiver ?: return
        bondStateReceiver = null
        runCatching { appContext.unregisterReceiver(receiver) }
    }

    private fun unregisterDiscoveryReceiverSafely() {
        val receiver = discoveryReceiver ?: return
        discoveryReceiver = null
        runCatching { appContext.unregisterReceiver(receiver) }
    }

    private fun resolveEffectiveDeviceType(
        device: BluetoothDevice,
        normalizedAddress: String
    ): ObdDeviceType {
        val hwType = device.toObdDeviceType()
        if (hwType != ObdDeviceType.UNKNOWN) return hwType
        return _discoveredDevices.value
            .firstOrNull { it.address.equals(normalizedAddress, ignoreCase = true) }
            ?.deviceType
            ?: ObdDeviceType.UNKNOWN
    }

    @SuppressLint("MissingPermission")
    private fun BluetoothDevice.toObdDeviceType(): ObdDeviceType =
        when (runCatching { type }.getOrDefault(BluetoothDevice.DEVICE_TYPE_UNKNOWN)) {
            BluetoothDevice.DEVICE_TYPE_CLASSIC -> ObdDeviceType.CLASSIC
            BluetoothDevice.DEVICE_TYPE_LE -> ObdDeviceType.BLE
            BluetoothDevice.DEVICE_TYPE_DUAL -> ObdDeviceType.DUAL
            else -> ObdDeviceType.UNKNOWN
        }

    @SuppressLint("MissingPermission")
    private fun BluetoothDevice.toObdDevice(
        isPaired: Boolean,
        rssi: Int?,
        fallbackName: String? = null,
        extraLikelyObd: Boolean = false,
        observedClassic: Boolean = false,
        observedBle: Boolean = false,
        overrideType: ObdDeviceType? = null
    ): ObdDevice {
        val normalizedAddress = address.trim().uppercase(Locale.US)
        val friendlyName = runCatching { name }
            .getOrNull()
            ?.takeIf { it.isNotBlank() }
            ?: fallbackName?.takeIf { it.isNotBlank() }
            ?: normalizedAddress

        val hwType = overrideType ?: toObdDeviceType()
        val resolvedType = when {
            overrideType != null -> overrideType
            hwType == ObdDeviceType.DUAL -> ObdDeviceType.DUAL
            observedClassic && observedBle -> ObdDeviceType.DUAL
            observedBle && hwType == ObdDeviceType.UNKNOWN -> ObdDeviceType.BLE
            observedClassic && hwType == ObdDeviceType.UNKNOWN -> ObdDeviceType.CLASSIC
            else -> hwType
        }

        return ObdDevice(
            name = friendlyName,
            address = normalizedAddress,
            isPaired = isPaired,
            rssi = rssi,
            isLikelyObdAdapter = extraLikelyObd || ObdPermissions.isLikelyObdAdapterName(friendlyName),
            deviceType = resolvedType
        )
    }

    private fun upsertDiscoveredDevice(device: ObdDevice) {
        synchronized(deviceListLock) {
            val normalizedAddr = device.address.trim().uppercase(Locale.US)
            val currentMap = _discoveredDevices.value
                .associateBy { it.address.trim().uppercase(Locale.US) }
                .toMutableMap()
            val existing = currentMap[normalizedAddr]
            val merged = if (existing != null) {
                existing.copy(
                    name = if (device.name != normalizedAddr) device.name else existing.name,
                    isPaired = existing.isPaired || device.isPaired,
                    rssi = device.rssi ?: existing.rssi,
                    isLikelyObdAdapter = existing.isLikelyObdAdapter || device.isLikelyObdAdapter,
                    deviceType = mergeDeviceTypes(existing.deviceType, device.deviceType)
                )
            } else {
                device.copy(address = normalizedAddr)
            }
            if (existing == merged) return
            currentMap[normalizedAddr] = merged
            _discoveredDevices.value = sortDevices(currentMap.values.toList())
        }
    }

    private fun mergeDeviceTypes(a: ObdDeviceType, b: ObdDeviceType): ObdDeviceType = when {
        a == ObdDeviceType.DUAL || b == ObdDeviceType.DUAL -> ObdDeviceType.DUAL
        (a == ObdDeviceType.CLASSIC && b == ObdDeviceType.BLE) ||
            (a == ObdDeviceType.BLE && b == ObdDeviceType.CLASSIC) -> ObdDeviceType.DUAL
        a == ObdDeviceType.UNKNOWN -> b
        b == ObdDeviceType.UNKNOWN -> a
        else -> a
    }

    private fun sortDevices(devices: List<ObdDevice>): List<ObdDevice> =
        devices.sortedWith(
            compareByDescending<ObdDevice> { it.isLikelyObdAdapter }
                .thenByDescending { it.isPaired }
                .thenBy { it.name.lowercase() }
        )

    private fun clearLogs() {
        synchronized(logLock) {
            _connectionLogs.value = emptyList()
        }
    }

    private fun appendLog(
        step: String,
        outcome: String,
        isError: Boolean = false,
        isSuccess: Boolean = false
    ) {
        val entry = ConnectionLogEntry(
            timestampMillis = clockMillis(),
            step = step,
            outcome = outcome,
            isError = isError,
            isSuccess = isSuccess
        )
        synchronized(logLock) {
            val existing = _connectionLogs.value
            val trimmed = if (existing.size >= MAX_LOG_ENTRIES) {
                existing.drop(existing.size - MAX_LOG_ENTRIES + 1)
            } else {
                existing
            }
            _connectionLogs.value = trimmed + entry
        }
    }

    private fun failWithError(error: ObdError): Result<Unit> {
        _connectionState.value = ObdConnectionState.Error(error)
        return Result.failure(ObdException(error))
    }

    private fun commandToSensorIds(cmd: String): Set<String> = when (cmd) {
        Elm327Protocol.CMD_RPM -> setOf("rpm")
        Elm327Protocol.CMD_SPEED -> setOf("speed")
        Elm327Protocol.CMD_COOLANT_TEMP -> setOf("coolant_temp")
        Elm327Protocol.CMD_STFT_BANK1 -> setOf("stft")
        Elm327Protocol.CMD_LTFT_BANK1 -> setOf("ltft")
        Elm327Protocol.CMD_STFT_BANK2 -> setOf("stft_bank2")
        Elm327Protocol.CMD_LTFT_BANK2 -> setOf("ltft_bank2")
        Elm327Protocol.CMD_MAF -> setOf("maf")
        Elm327Protocol.CMD_BATTERY_VOLTAGE -> setOf("battery_voltage")
        Elm327Protocol.CMD_CONTROL_MODULE_VOLTAGE -> setOf("control_module_voltage")
        Elm327Protocol.CMD_THROTTLE_POS -> setOf("tps")
        Elm327Protocol.CMD_ENGINE_LOAD -> setOf("engine_load")
        Elm327Protocol.CMD_INTAKE_AIR_TEMP -> setOf("intake_air_temp")
        Elm327Protocol.CMD_TIMING_ADVANCE -> setOf("timing_advance")
        Elm327Protocol.CMD_MAP_PRESSURE -> setOf("map_pressure")
        Elm327Protocol.CMD_BARO_PRESSURE -> setOf("baro_pressure")
        Elm327Protocol.CMD_FUEL_PRESSURE -> setOf("fuel_pressure")
        Elm327Protocol.CMD_FUEL_RAIL_PRESSURE -> setOf("fuel_rail_pressure")
        Elm327Protocol.CMD_FUEL_RAIL_GAUGE_PRESSURE -> setOf("fuel_rail_gauge_pressure")
        Elm327Protocol.CMD_O2_B1S1 -> setOf("o2_b1s1")
        Elm327Protocol.CMD_O2_B1S2 -> setOf("o2_b1s2")
        Elm327Protocol.CMD_CATALYST_TEMP -> setOf("catalyst_temp")
        Elm327Protocol.CMD_AMBIENT_AIR_TEMP -> setOf("ambient_air_temp")
        Elm327Protocol.CMD_FUEL_LEVEL -> setOf("fuel_level")
        Elm327Protocol.CMD_COMMANDED_EQUIV_RATIO -> setOf("lambda_afr")
        Elm327Protocol.CMD_ACCELERATOR_PEDAL -> setOf("accelerator_pedal")
        Elm327Protocol.CMD_ENGINE_RUNTIME -> setOf("engine_runtime")
        Elm327Protocol.CMD_MIL_DISTANCE -> setOf("mil_distance")
        Elm327Protocol.CMD_DIST_SINCE_CLEAR -> setOf("dist_since_clear")
        Elm327Protocol.CMD_ABSOLUTE_LOAD -> setOf("absolute_load")
        else -> emptySet()
    }

    private fun extractBluetoothDevice(intent: Intent): BluetoothDevice? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
        }

    companion object {
        const val DEFAULT_POLLING_INTERVAL_MS = 200L
        private const val MAX_LOG_ENTRIES = 200
        private const val BOND_OBSERVER_TIMEOUT_MS = 35_000L
        private const val BLE_SCAN_THROTTLE_MS = 600L
        private const val MIN_POLLING_INTERVAL_MS = 50L
        private const val HIGH_SPEED_POLL_DELAY_MS = 5L
        private const val UNSUPPORTED_BACKOFF_THRESHOLD = 3
        private const val UNSUPPORTED_RETRY_INTERVAL = 25
        private const val WATCHDOG_CHECK_INTERVAL_MS = 1_000L
        private const val WATCHDOG_STALE_TIMEOUT_MS = 6_000L
        private const val RECONNECT_INITIAL_COOLDOWN_MS = 1_200L
        private const val WAKEUP_RECONNECT_COOLDOWN_MS = 400L
        private const val WAKEUP_PROBE_TIMEOUT_MS = 2_000L
        private const val WAKEUP_MIN_SILENCE_TO_PROBE_MS = 1_500L
        private const val WAKEUP_DEBOUNCE_MS = 1_500L

        private val TURBO_PERFORMANCE_COMMANDS = listOf(
            Elm327Protocol.CMD_SPEED,
            Elm327Protocol.CMD_RPM
        )

        private val SPORT_PRIORITY_COMMANDS = listOf(
            Elm327Protocol.CMD_RPM,
            Elm327Protocol.CMD_SPEED,
            Elm327Protocol.CMD_THROTTLE_POS,
            Elm327Protocol.CMD_ENGINE_LOAD,
            Elm327Protocol.CMD_MAF,
            Elm327Protocol.CMD_COOLANT_TEMP
        )

        private val DEFAULT_ACTIVE_SENSOR_IDS = setOf(
            "rpm",
            "speed",
            "coolant_temp",
            "maf",
            "battery_voltage",
            "fuel_economy",
            "stft",
            "ltft",
            "engine_load",
            "intake_air_temp"
        )
    }
}

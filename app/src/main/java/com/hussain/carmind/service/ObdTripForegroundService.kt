package com.hussain.carmind.service

import android.annotation.SuppressLint
import android.app.ForegroundServiceStartNotAllowedException
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.SystemClock
import androidx.annotation.RequiresApi
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.hussain.carmind.MainActivity
import com.hussain.carmind.R
import com.hussain.carmind.appContainer
import com.hussain.carmind.data.obd.AutoLaunchGate
import com.hussain.carmind.data.obd.ObdPermissions
import com.hussain.carmind.data.preferences.AutoLaunchTarget
import com.hussain.carmind.data.preferences.CarMindPreferences
import com.hussain.carmind.data.preferences.ObdEngineMode
import com.hussain.carmind.domain.obd.ObdConnectionState
import com.hussain.carmind.domain.trip.TripRecorderPhase
import java.util.Locale
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Low-overhead silent Foreground Service keeping OBD2 polling, trip recording,
 * and critical red TTS voice alerts alive seamlessly while driving with Maps/YouTube open.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class ObdTripForegroundService : Service() {

    private var serviceScope: CoroutineScope? = null
    private var notificationUpdateJob: Job? = null
    private var bootAutoConnectJob: Job? = null
    private var backgroundDtcCheckJob: Job? = null
    private var standbyMonitorJob: Job? = null
    private var systemEventReceiver: BroadcastReceiver? = null
    private val wakeConnectMutex = Mutex()
    @Volatile
    private var isBootAutoConnecting = false
    @Volatile
    private var explicitStopRequested = false
    @Volatile
    private var standbyBackoffIndex = 0
    @Volatile
    private var lastAutoBringToForegroundMs = 0L
    private val autoLaunchGate = AutoLaunchGate()
    private var lastNotificationTitle: String = ""
    private var lastNotificationBody: String = ""

    override fun onCreate() {
        super.onCreate()
        val container = applicationContext.appContainer
        serviceScope = CoroutineScope(SupervisorJob() + container.dispatcherProvider.io)
        createSilentChannel()
        registerSystemEventReceiver()
        container.tripRecorderManager.start()
        container.criticalVoiceAlertManager.warmup()
        container.floatingHudOverlayManager.startObserving()
        startObservingStatusForNotification()
        ensureStandbyMonitorRunning()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP_SERVICE -> {
                explicitStopRequested = true
                bootAutoConnectJob?.cancel()
                backgroundDtcCheckJob?.cancel()
                standbyMonitorJob?.cancel()
                isBootAutoConnecting = false
                val container = applicationContext.appContainer
                container.floatingHudOverlayManager.hideOverlayImmediately()
                serviceScope?.launch {
                    container.userPreferencesRepository.setFloatingHudEnabled(false)
                }
                stopForegroundSafely()
                stopSelf()
                return START_NOT_STICKY
            }

            ACTION_FINISH_TRIP -> {
                explicitStopRequested = false
                promoteToForeground(buildNotification("جاري حفظ الرحلة الحالية...", "CarMind • سجل الرحلات"))
                applicationContext.appContainer.tripRecorderManager.finishAndSaveCurrentTripNow()
                ensureStandbyMonitorRunning()
                return START_STICKY
            }

            ACTION_BOOT_AUTO_START -> {
                explicitStopRequested = false
                standbyBackoffIndex = 0
                promoteToForeground(
                    buildNotification(
                        title = "CarMind • الحارس الصامت",
                        body = "جاري تجهيز الاتصال بمحول vLinker / OBD2 في الخلفية..."
                    )
                )
                triggerBootAutoConnect()
                ensureStandbyMonitorRunning()
                return START_STICKY
            }

            else -> {
                explicitStopRequested = false
                promoteToForeground(
                    buildNotification(
                        title = "CarMind • مراقبة السيارة نشطة",
                        body = "تسجيل الرحلة وحماية المحرك ومراقبة استيقاظ vLinker تعمل في الخلفية"
                    )
                )
                ensureStandbyMonitorRunning()
                return START_STICKY
            }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        unregisterSystemEventReceiver()
        standbyMonitorJob?.cancel()
        bootAutoConnectJob?.cancel()
        backgroundDtcCheckJob?.cancel()
        notificationUpdateJob?.cancel()
        serviceScope?.cancel()
        serviceScope = null
        super.onDestroy()
    }

    private fun registerSystemEventReceiver() {
        if (systemEventReceiver != null) return
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                val action = intent?.action ?: return
                val scope = serviceScope ?: return
                when (action) {
                    Intent.ACTION_SCREEN_ON,
                    Intent.ACTION_USER_PRESENT -> {
                        standbyBackoffIndex = 0
                        scope.launch {
                            handleHostScreenWakeup()
                        }
                    }

                    BluetoothAdapter.ACTION_STATE_CHANGED -> {
                        val state = intent.getIntExtra(
                            BluetoothAdapter.EXTRA_STATE,
                            BluetoothAdapter.ERROR
                        )
                        if (state == BluetoothAdapter.STATE_OFF || state == BluetoothAdapter.STATE_TURNING_OFF) {
                            scope.launch {
                                applicationContext.appContainer.bluetoothObdEngine
                                    .onBluetoothAdapterStateChanged(isEnabled = false)
                            }
                        } else if (state == BluetoothAdapter.STATE_ON) {
                            standbyBackoffIndex = 0
                            scope.launch {
                                val container = applicationContext.appContainer
                                container.bluetoothObdEngine.onBluetoothAdapterStateChanged(isEnabled = true)
                                attemptStandbyWakeConnect(forceCheckNow = true)
                            }
                        }
                    }

                    BluetoothDevice.ACTION_ACL_CONNECTED -> {
                        val btDevice = extractBluetoothDevice(intent)
                        scope.launch {
                            handleAclConnectedEvent(btDevice)
                        }
                    }

                    BluetoothDevice.ACTION_ACL_DISCONNECTED -> {
                        val btDevice = extractBluetoothDevice(intent)
                        scope.launch {
                            handleAclDisconnectedEvent(btDevice)
                        }
                    }
                }
            }
        }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_USER_PRESENT)
            addAction(BluetoothAdapter.ACTION_STATE_CHANGED)
            addAction(BluetoothDevice.ACTION_ACL_CONNECTED)
            addAction(BluetoothDevice.ACTION_ACL_DISCONNECTED)
        }
        runCatching {
            ContextCompat.registerReceiver(
                this,
                receiver,
                filter,
                ContextCompat.RECEIVER_EXPORTED
            )
            systemEventReceiver = receiver
        }
    }

    private fun unregisterSystemEventReceiver() {
        val receiver = systemEventReceiver ?: return
        systemEventReceiver = null
        runCatching { unregisterReceiver(receiver) }
    }

    private suspend fun handleHostScreenWakeup() {
        if (explicitStopRequested) return
        val container = applicationContext.appContainer
        val prefs = container.userPreferencesRepository.preferences.first()
        if (prefs.engineMode == ObdEngineMode.BLUETOOTH) {
            val btEngine = container.bluetoothObdEngine
            btEngine.setBluetoothConnectionMode(prefs.bluetoothConnectionMode)
            btEngine.setAutoReconnectEnabled(prefs.autoStartOnBoot || prefs.autoReconnect)
            val targetAddress = resolveTargetObdAddress(prefs)
            if (targetAddress != null) {
                btEngine.onHostWakeupCheck(
                    lastKnownAddress = targetAddress,
                    forceProbe = true
                )
            }
            ensureStandbyMonitorRunning()
        } else if (prefs.autoStartOnBoot && prefs.engineMode == ObdEngineMode.MOCK) {
            val mock = container.mockObdEngine
            if (mock.connectionState.value is ObdConnectionState.Disconnected) {
                mock.startDeviceDiscovery()
                mock.connect()
            }
        }
    }

    private suspend fun handleAclConnectedEvent(btDevice: BluetoothDevice?) {
        if (explicitStopRequested) return
        val container = applicationContext.appContainer
        val prefs = container.userPreferencesRepository.preferences.first()
        if (prefs.engineMode != ObdEngineMode.BLUETOOTH) return
        if (!prefs.autoReconnect && !prefs.autoStartOnBoot) return
        if (!isMatchingVLinkerOrTarget(btDevice, prefs.lastDeviceAddress)) return

        standbyBackoffIndex = 0
        val btEngine = container.bluetoothObdEngine
        btEngine.setBluetoothConnectionMode(prefs.bluetoothConnectionMode)
        btEngine.setAutoReconnectEnabled(true)

        val address = btDevice?.address?.trim()?.uppercase(Locale.US)
            ?.takeIf { BluetoothAdapter.checkBluetoothAddress(it) }
            ?: resolveTargetObdAddress(prefs)
            ?: return

        when (btEngine.connectionState.value) {
            is ObdConnectionState.Connected -> {
                btEngine.onHostWakeupCheck(lastKnownAddress = address, forceProbe = true)
            }
            is ObdConnectionState.AdapterStandbyIgnitionOff -> {
                // Keep Bluetooth connected in calm standby — never reconnect in a loop.
                Unit
            }
            is ObdConnectionState.Connecting,
            is ObdConnectionState.Initializing -> Unit
            is ObdConnectionState.Disconnected,
            is ObdConnectionState.Error -> {
                if (!ObdPermissions.hasAllBluetoothPermissions(this)) return
                val adapter = (getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager)?.adapter
                if (adapter?.isEnabled != true) return
                wakeConnectMutex.withLock {
                    if (!explicitStopRequested &&
                        (btEngine.connectionState.value is ObdConnectionState.Disconnected ||
                            btEngine.connectionState.value is ObdConnectionState.Error)
                    ) {
                        // Brief settle so vLinker UART/SPP service finishes waking after ACL link up
                        delay(ACL_CONNECT_SETTLE_MS)
                        btEngine.connect(address)
                    }
                }
            }
        }
    }

    private suspend fun handleAclDisconnectedEvent(btDevice: BluetoothDevice?) {
        val container = applicationContext.appContainer
        val prefs = container.userPreferencesRepository.preferences.first()
        if (prefs.engineMode != ObdEngineMode.BLUETOOTH) return
        if (!isMatchingVLinkerOrTarget(btDevice, prefs.lastDeviceAddress)) return

        standbyBackoffIndex = 0
        val disconnectedAddr = btDevice?.address?.trim()?.uppercase(Locale.US).orEmpty()
        container.bluetoothObdEngine.onAdapterDisconnectedBySystem(disconnectedAddr)
        if (!explicitStopRequested && (prefs.autoReconnect || prefs.autoStartOnBoot)) {
            ensureStandbyMonitorRunning()
        }
    }

    private fun ensureStandbyMonitorRunning() {
        val scope = serviceScope ?: return
        if (explicitStopRequested) return
        if (standbyMonitorJob?.isActive == true) return
        standbyMonitorJob = scope.launch {
            while (isActive && !explicitStopRequested) {
                val waitMs = STANDBY_BACKOFF_DELAYS_MS[
                    standbyBackoffIndex.coerceIn(0, STANDBY_BACKOFF_DELAYS_MS.lastIndex)
                ]
                delay(waitMs)
                if (explicitStopRequested) break

                val didAttempt = attemptStandbyWakeConnect(forceCheckNow = false)
                if (didAttempt) {
                    val conn = applicationContext.appContainer.bluetoothObdEngine.connectionState.value
                    if (conn is ObdConnectionState.Connected || conn is ObdConnectionState.AdapterStandbyIgnitionOff) {
                        standbyBackoffIndex = 0
                    } else if (standbyBackoffIndex < STANDBY_BACKOFF_DELAYS_MS.lastIndex) {
                        standbyBackoffIndex++
                    }
                }
            }
        }
    }

    private suspend fun attemptStandbyWakeConnect(forceCheckNow: Boolean): Boolean {
        if (explicitStopRequested || isBootAutoConnecting) return false
        val container = applicationContext.appContainer
        val prefs = container.userPreferencesRepository.preferences.first()
        if (prefs.engineMode != ObdEngineMode.BLUETOOTH) return false
        if (!prefs.autoReconnect && !prefs.autoStartOnBoot) return false
        if (!ObdPermissions.hasAllBluetoothPermissions(this)) return false

        val btAdapter = (getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager)?.adapter
        if (btAdapter?.isEnabled != true) return false

        val btEngine = container.bluetoothObdEngine
        btEngine.setBluetoothConnectionMode(prefs.bluetoothConnectionMode)
        btEngine.setAutoReconnectEnabled(true)

        val curState = btEngine.connectionState.value
        if (curState is ObdConnectionState.Connected || curState is ObdConnectionState.AdapterStandbyIgnitionOff) {
            standbyBackoffIndex = 0
            return false
        }
        if (!forceCheckNow && (
                curState is ObdConnectionState.Connecting ||
                    curState is ObdConnectionState.Initializing ||
                    btEngine.isAutoReconnecting.value
                )
        ) {
            return false
        }

        val targetAddress = resolveTargetObdAddress(prefs) ?: return false
        return wakeConnectMutex.withLock {
            if (explicitStopRequested) return@withLock false
            val recheck = btEngine.connectionState.value
            if (recheck is ObdConnectionState.Connected ||
                recheck is ObdConnectionState.AdapterStandbyIgnitionOff ||
                recheck is ObdConnectionState.Connecting ||
                recheck is ObdConnectionState.Initializing
            ) {
                return@withLock false
            }
            btEngine.connect(targetAddress)
            true
        }
    }

    @SuppressLint("MissingPermission")
    private fun resolveTargetObdAddress(prefs: CarMindPreferences): String? {
        val saved = prefs.lastDeviceAddress
            ?.trim()
            ?.uppercase(Locale.US)
            ?.takeIf { BluetoothAdapter.checkBluetoothAddress(it) }
        if (saved != null) return saved

        val canReadNames = ObdPermissions.hasBluetoothConnectPermission(this)
        if (canReadNames) {
            val adapter = (getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager)?.adapter
            val bondedMatch = runCatching {
                adapter?.bondedDevices.orEmpty().firstOrNull { dev ->
                    val name = runCatching { dev.name }.getOrNull().orEmpty()
                    name.contains(VLINKER_NAME_TOKEN, ignoreCase = true)
                }?.address?.trim()?.uppercase(Locale.US)
            }.getOrNull()
            if (bondedMatch != null && BluetoothAdapter.checkBluetoothAddress(bondedMatch)) {
                return bondedMatch
            }
        }

        val discoveredMatch = applicationContext.appContainer.bluetoothObdEngine.discoveredDevices.value
            .firstOrNull { it.name.contains(VLINKER_NAME_TOKEN, ignoreCase = true) }
            ?.address
            ?.trim()
            ?.uppercase(Locale.US)
        return discoveredMatch?.takeIf { BluetoothAdapter.checkBluetoothAddress(it) }
    }

    @SuppressLint("MissingPermission")
    private fun isMatchingVLinkerOrTarget(
        device: BluetoothDevice?,
        savedAddress: String?
    ): Boolean {
        if (device == null) return !savedAddress.isNullOrBlank()
        val devAddr = device.address?.trim()?.uppercase(Locale.US).orEmpty()
        if (!savedAddress.isNullOrBlank() && devAddr.equals(savedAddress.trim(), ignoreCase = true)) {
            return true
        }
        val safeName = if (ObdPermissions.hasBluetoothConnectPermission(this)) {
            runCatching { device.name }.getOrNull().orEmpty()
        } else {
            ""
        }
        if (safeName.contains(VLINKER_NAME_TOKEN, ignoreCase = true)) {
            return true
        }
        val discoveredName = applicationContext.appContainer.bluetoothObdEngine.discoveredDevices.value
            .firstOrNull { it.address.equals(devAddr, ignoreCase = true) }
            ?.name
            .orEmpty()
        return discoveredName.contains(VLINKER_NAME_TOKEN, ignoreCase = true)
    }

    @Suppress("DEPRECATION")
    private fun extractBluetoothDevice(intent: Intent): BluetoothDevice? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
        } else {
            intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
        }

    private fun triggerBootAutoConnect() {
        val scope = serviceScope ?: return
        bootAutoConnectJob?.cancel()
        isBootAutoConnecting = true
        bootAutoConnectJob = scope.launch {
            try {
                val container = applicationContext.appContainer
                val prefs = container.userPreferencesRepository.preferences.first()
                if (!prefs.autoStartOnBoot) {
                    return@launch
                }

                if (prefs.engineMode == ObdEngineMode.MOCK) {
                    val mock = container.mockObdEngine
                    if (mock.connectionState.value is ObdConnectionState.Disconnected) {
                        mock.startDeviceDiscovery()
                        mock.connect()
                    }
                    return@launch
                }

                if (!ObdPermissions.hasAllBluetoothPermissions(this@ObdTripForegroundService)) {
                    return@launch
                }

                val btEngine = container.bluetoothObdEngine
                btEngine.setAutoReconnectEnabled(prefs.autoStartOnBoot || prefs.autoReconnect)
                btEngine.setBluetoothConnectionMode(prefs.bluetoothConnectionMode)

                val btAdapter = (getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager)?.adapter
                // Head units often take a few seconds after BOOT_COMPLETED to bring up Bluetooth.
                var attempt = 0
                while (attempt < 6) {
                    if (btAdapter?.state == BluetoothAdapter.STATE_ON) {
                        val targetAddress = resolveTargetObdAddress(prefs)
                        if (targetAddress != null && (
                                btEngine.connectionState.value is ObdConnectionState.Disconnected ||
                                    btEngine.connectionState.value is ObdConnectionState.Error
                                )
                        ) {
                            val result = btEngine.connect(targetAddress)
                            if (result.isSuccess) break
                        } else if (btEngine.connectionState.value is ObdConnectionState.Connected ||
                            btEngine.connectionState.value is ObdConnectionState.AdapterStandbyIgnitionOff
                        ) {
                            break
                        }
                    }
                    attempt++
                    delay(3_000L)
                }
            } finally {
                isBootAutoConnecting = false
            }
        }
    }

    private fun startObservingStatusForNotification() {
        val scope = serviceScope ?: return
        val container = applicationContext.appContainer

        notificationUpdateJob?.cancel()
        notificationUpdateJob = scope.launch {
            val activeEngineFlow = container.userPreferencesRepository.preferences
                .map { it.engineMode }
                .distinctUntilChanged()
                .map { container.obdEngineFor(it) }

            val connFlow = activeEngineFlow.flatMapLatest { it.connectionState }
            val telFlow = activeEngineFlow.flatMapLatest { it.telemetry }
            val tripFlow = container.tripRecorderManager.liveTripState

            var lastNotifyUpdateMs = 0L
            var wasConnectedInService = false
            combine(connFlow, telFlow, tripFlow, container.userPreferencesRepository.preferences) { conn, tel, trip, prefs ->
                Quad(conn, tel, trip, prefs)
            }.collectLatest { (conn, tel, trip, prefs) ->
                if (prefs.engineMode == ObdEngineMode.BLUETOOTH) {
                    container.bluetoothObdEngine.setAutoReconnectEnabled(
                        prefs.autoStartOnBoot || prefs.autoReconnect
                    )
                }

                val isConnNow = conn is ObdConnectionState.Connected
                val shouldAutoLaunchNow = autoLaunchGate.onConnectionStateChanged(
                    state = conn,
                    autoLaunchEnabled = prefs.autoLaunchOnEngineStart,
                    isUiVisible = MainActivity.isActivityVisible
                )
                if (conn is ObdConnectionState.AdapterStandbyIgnitionOff) {
                    standbyBackoffIndex = 0
                }
                if (isConnNow && !wasConnectedInService) {
                    wasConnectedInService = true
                    standbyBackoffIndex = 0
                    val connectedDev = (conn as ObdConnectionState.Connected).device
                    if (prefs.engineMode == ObdEngineMode.BLUETOOTH &&
                        !connectedDev.address.equals(prefs.lastDeviceAddress, ignoreCase = true)
                    ) {
                        container.userPreferencesRepository.setLastConnectedDevice(
                            address = connectedDev.address,
                            name = connectedDev.name
                        )
                    }
                    if (prefs.autoLaunchOnEngineStart &&
                        prefs.autoLaunchTarget == AutoLaunchTarget.FLOATING_HUD &&
                        !prefs.floatingHudAutoOnDangerOnly &&
                        !prefs.floatingHudEnabled &&
                        ObdPermissions.hasOverlayPermission(this@ObdTripForegroundService)
                    ) {
                        container.userPreferencesRepository.setFloatingHudEnabled(true)
                    }
                    scheduleSilentDtcCheck(mode = prefs.engineMode)
                } else if (!isConnNow) {
                    wasConnectedInService = false
                }
                if (prefs.engineMode == ObdEngineMode.BLUETOOTH && shouldAutoLaunchNow) {
                    bringUiToForegroundAfterHandshakeIfEligible(prefs)
                }

                val activeEngine = container.obdEngineFor(prefs.engineMode)
                val bluetoothStandbyKeepAlive = prefs.engineMode == ObdEngineMode.BLUETOOTH &&
                    (prefs.autoStartOnBoot || prefs.autoReconnect)
                val keepSilentGuardAlive = !explicitStopRequested && (
                    prefs.floatingHudEnabled ||
                        prefs.floatingHudAutoOnDangerOnly ||
                        bluetoothStandbyKeepAlive ||
                        (prefs.autoStartOnBoot && !prefs.lastDeviceAddress.isNullOrBlank()) ||
                        activeEngine.isAutoReconnecting.value
                    )

                if (keepSilentGuardAlive && bluetoothStandbyKeepAlive) {
                    ensureStandbyMonitorRunning()
                }

                if (conn is ObdConnectionState.Disconnected &&
                    trip.phase == TripRecorderPhase.IDLE &&
                    !isBootAutoConnecting &&
                    !keepSilentGuardAlive
                ) {
                    delay(1_500L)
                    val latestPrefs = container.userPreferencesRepository.preferences.first()
                    val latestEngine = container.obdEngineFor(latestPrefs.engineMode)
                    val latestBtStandby = latestPrefs.engineMode == ObdEngineMode.BLUETOOTH &&
                        (latestPrefs.autoStartOnBoot || latestPrefs.autoReconnect)
                    val latestKeepAlive = !explicitStopRequested && (
                        latestPrefs.floatingHudEnabled ||
                            latestPrefs.floatingHudAutoOnDangerOnly ||
                            latestBtStandby ||
                            (latestPrefs.autoStartOnBoot && !latestPrefs.lastDeviceAddress.isNullOrBlank()) ||
                            latestEngine.isAutoReconnecting.value
                        )
                    if (!isBootAutoConnecting &&
                        !latestKeepAlive &&
                        container.tripRecorderManager.liveTripState.value.phase == TripRecorderPhase.IDLE
                    ) {
                        stopForegroundSafely()
                        stopSelf()
                    }
                    return@collectLatest
                }

                val mode = prefs.engineMode

                val now = System.currentTimeMillis()
                if (now - lastNotifyUpdateMs < NOTIFICATION_THROTTLE_MS &&
                    trip.phase != TripRecorderPhase.PAUSED_WAITING_RESUME
                ) {
                    return@collectLatest
                }
                lastNotifyUpdateMs = now

                val title = when {
                    trip.phase == TripRecorderPhase.PAUSED_WAITING_RESUME -> {
                        val mins = trip.resumeCountdownSeconds / 60
                        val secs = trip.resumeCountdownSeconds % 60
                        "CarMind • توقف مؤقت (إغلاق بعد ${String.format(Locale.US, "%02d:%02d", mins, secs)})"
                    }
                    conn is ObdConnectionState.Connected && mode == ObdEngineMode.MOCK ->
                        "CarMind • وضع المحاكاة نشط"
                    conn is ObdConnectionState.Connected ->
                        "CarMind • متصل بالسيارة • المحرك نشط"
                    conn is ObdConnectionState.AdapterStandbyIgnitionOff ->
                        "CarMind • القطعة متصلة • السلف مطفأ"
                    conn is ObdConnectionState.Connecting || conn is ObdConnectionState.Initializing ->
                        "CarMind • جاري الاتصال بمحول OBD2..."
                    mode == ObdEngineMode.BLUETOOTH && keepSilentGuardAlive ->
                        "CarMind • في انتظار استيقاظ vLinker / OBD2"
                    else ->
                        "CarMind • في انتظار اتصال OBD2"
                }

                val distStr = String.format(Locale.US, "%.1f", trip.distanceKm)
                val body = when {
                    conn is ObdConnectionState.Connected ->
                        "حرارة المحرك: ${tel.coolantTemp}°C • مسافة الرحلة: $distStr km • السرعة: ${tel.speed} km/h"
                    conn is ObdConnectionState.AdapterStandbyIgnitionOff -> {
                        val voltStr = conn.batteryVoltage?.let {
                            " • البطارية ${String.format(Locale.US, "%.1fV", it)}"
                        }.orEmpty()
                        "وضع السكون الهادئ$voltStr — بانتظار تشغيل المحرك"
                    }
                    trip.phase == TripRecorderPhase.PAUSED_WAITING_RESUME ->
                        "مسافة الرحلة المسجلة: $distStr km — ستُحفظ تلقائياً إذا لم يُستأنف التشغيل"
                    mode == ObdEngineMode.BLUETOOTH && keepSilentGuardAlive ->
                        "مراقبة البلوتوث نشطة في الخلفية بدون إزعاج"
                    else ->
                        "الخدمة الخلفية جاهزة لتسجيل الرحلات وحماية المحرك"
                }

                // Avoid repeated notification update spam while sitting quietly in standby.
                if (title != lastNotificationTitle || body != lastNotificationBody) {
                    lastNotificationTitle = title
                    lastNotificationBody = body
                    val notification = buildNotification(title = title, body = body)
                    val manager = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                    manager?.notify(NOTIFICATION_ID, notification)
                }
            }
        }
    }

    private fun bringUiToForegroundAfterHandshakeIfEligible(prefs: CarMindPreferences) {
        if (explicitStopRequested) return
        if (!prefs.autoLaunchOnEngineStart) return
        if (prefs.autoLaunchTarget == AutoLaunchTarget.FLOATING_HUD &&
            ObdPermissions.hasOverlayPermission(this)
        ) {
            return
        }
        if (MainActivity.isActivityVisible) return

        val nowElapsed = SystemClock.elapsedRealtime()
        if (nowElapsed - lastAutoBringToForegroundMs < AUTO_LAUNCH_COOLDOWN_MS) return
        lastAutoBringToForegroundMs = nowElapsed

        val launchIntent = Intent(this, MainActivity::class.java).apply {
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP or
                    Intent.FLAG_ACTIVITY_REORDER_TO_FRONT
            )
            putExtra(MainActivity.EXTRA_AUTO_WAKE_LAUNCH, true)
            putExtra(MainActivity.EXTRA_AUTO_LAUNCH_TARGET, prefs.autoLaunchTarget.name)
        }
        runCatching { startActivity(launchIntent) }
    }

    private fun scheduleSilentDtcCheck(mode: ObdEngineMode) {
        val scope = serviceScope ?: return
        val container = applicationContext.appContainer
        backgroundDtcCheckJob?.cancel()
        backgroundDtcCheckJob = scope.launch {
            delay(BACKGROUND_DTC_CHECK_DELAY_MS)
            val engine = container.obdEngineFor(mode)
            if (engine.connectionState.value !is ObdConnectionState.Connected) return@launch
            val result = engine.scanDtcs(includeFreezeFrame = false).getOrNull() ?: return@launch
            val activeCodes = (result.confirmed + result.pending).map { it.code }.distinct()
            container.tripRecorderManager.updateObservedDtcCodes(activeCodes)
            val newCodes = container.floatingHudOverlayManager.notifyScanDtcCodes(
                codes = activeCodes,
                triggerPopupOnNew = true
            )
            if (newCodes.isNotEmpty()) {
                val latestPrefs = container.userPreferencesRepository.preferences.first()
                if (latestPrefs.voiceAlertsEnabled) {
                    container.criticalVoiceAlertManager.speakAlertMessage(
                        "تحذير! تم رصد كود عطل جديد في كمبيوتر السيارة: ${newCodes.joinToString("، ")}"
                    )
                }
            }
        }
    }

    private fun promoteToForeground(notification: Notification) {
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val hasBt = ObdPermissions.hasBluetoothConnectPermission(this)
                val hasLoc = ObdPermissions.hasLocationPermission(this)
                val fgsType = when {
                    hasBt && hasLoc ->
                        ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE or
                            ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION
                    hasBt ->
                        ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE
                    hasLoc ->
                        ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION or
                            ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
                    else ->
                        ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
                }
                startForeground(NOTIFICATION_ID, notification, fgsType)
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
        }.onFailure {
            runCatching {
                startForeground(NOTIFICATION_ID, notification)
            }
        }
    }

    private fun stopForegroundSafely() {
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                stopForeground(STOP_FOREGROUND_REMOVE)
            } else {
                @Suppress("DEPRECATION")
                stopForeground(true)
            }
        }
    }

    private fun createSilentChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            val channel = NotificationChannel(
                CHANNEL_ID,
                "مراقبة السيارة وتسجيل الرحلات",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "إشعار خفيف وصامت يُبقي قراءة OBD2 وتسجيل الرحلة شغالين في الخلفية."
                setSound(null, null)
                enableVibration(false)
                setShowBadge(false)
            }
            manager.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(title: String, body: String): Notification {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPending = PendingIntent.getActivity(
            this,
            100,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = Intent(this, ObdTripForegroundService::class.java).apply {
            action = ACTION_STOP_SERVICE
        }
        val stopPending = PendingIntent.getService(
            this,
            101,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setOngoing(true)
            .setSilent(true)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(openPending)
            .addAction(0, "إيقاف الخلفية", stopPending)
            .build()
    }

    private data class Quad<A, B, C, D>(
        val first: A,
        val second: B,
        val third: C,
        val fourth: D
    )

    companion object {
        private const val CHANNEL_ID = "carmind_live_trip_channel"
        private const val NOTIFICATION_ID = 3011
        private const val NOTIFICATION_THROTTLE_MS = 2_000L
        private const val BACKGROUND_DTC_CHECK_DELAY_MS = 2_800L
        private const val ACL_CONNECT_SETTLE_MS = 750L
        private const val AUTO_LAUNCH_COOLDOWN_MS = 6_000L
        private const val VLINKER_NAME_TOKEN = "vlinker"
        private val STANDBY_BACKOFF_DELAYS_MS = longArrayOf(8_000L, 12_000L, 20_000L, 35_000L)

        const val ACTION_START_OR_UPDATE = "com.hussain.carmind.action.START_OR_UPDATE"
        const val ACTION_BOOT_AUTO_START = "com.hussain.carmind.action.BOOT_AUTO_START"
        const val ACTION_FINISH_TRIP = "com.hussain.carmind.action.FINISH_TRIP"
        const val ACTION_STOP_SERVICE = "com.hussain.carmind.action.STOP_SERVICE"

        fun startOrThrow(context: Context, bootAutoStart: Boolean = false) {
            val intent = Intent(context, ObdTripForegroundService::class.java).apply {
                action = if (bootAutoStart) ACTION_BOOT_AUTO_START else ACTION_START_OR_UPDATE
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun start(context: Context, bootAutoStart: Boolean = false) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                Api31ForegroundCompat.start(context, bootAutoStart)
            } else {
                try {
                    startOrThrow(context, bootAutoStart)
                } catch (_: IllegalStateException) {
                } catch (_: SecurityException) {
                }
            }
        }

        @RequiresApi(Build.VERSION_CODES.S)
        private object Api31ForegroundCompat {
            fun start(context: Context, bootAutoStart: Boolean) {
                try {
                    startOrThrow(context, bootAutoStart)
                } catch (_: ForegroundServiceStartNotAllowedException) {
                } catch (_: IllegalStateException) {
                } catch (_: SecurityException) {
                }
            }
        }

        fun stop(context: Context) {
            val intent = Intent(context, ObdTripForegroundService::class.java).apply {
                action = ACTION_STOP_SERVICE
            }
            runCatching {
                context.stopService(intent)
            }
        }
    }
}

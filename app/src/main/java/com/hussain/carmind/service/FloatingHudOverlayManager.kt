package com.hussain.carmind.service

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import androidx.compose.ui.graphics.toArgb
import com.hussain.carmind.MainActivity
import com.hussain.carmind.core.coroutines.DispatcherProvider
import com.hussain.carmind.data.alerts.ConditionalAlertEngine
import com.hussain.carmind.data.obd.ObdPermissions
import com.hussain.carmind.data.preferences.AutoLaunchTarget
import com.hussain.carmind.data.preferences.CarMindPreferences
import com.hussain.carmind.data.preferences.FloatingHudLayout
import com.hussain.carmind.data.preferences.FloatingHudSize
import com.hussain.carmind.data.preferences.ObdEngineMode
import com.hussain.carmind.data.preferences.UserPreferencesRepository
import com.hussain.carmind.domain.alerts.ActiveConditionalAlert
import com.hussain.carmind.domain.model.VehicleTelemetry
import com.hussain.carmind.domain.obd.ObdConnectionState
import com.hussain.carmind.domain.obd.ObdEngine
import com.hussain.carmind.ui.state.SensorCatalog
import com.hussain.carmind.ui.state.TelemetryAnalytics
import com.hussain.carmind.ui.state.TelemetrySeverity
import com.hussain.carmind.ui.theme.CarThemePresets
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Lightweight native Android Views (`LinearLayout` / `TextView` / `GradientDrawable`)
 * floating overlay manager for `WindowManager` (`SYSTEM_ALERT_WINDOW`).
 *
 * Intentionally avoids `ComposeView` inside a Service to guarantee zero `LifecycleOwner`
 * crashes and rock-solid performance floating over Google Maps, YouTube, or any app.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class FloatingHudOverlayManager(
    context: Context,
    private val userPreferencesRepository: UserPreferencesRepository,
    private val engineProvider: (ObdEngineMode) -> ObdEngine,
    private val dispatcherProvider: DispatcherProvider,
    private val conditionalAlertEngine: ConditionalAlertEngine? = null
) {
    private val appContext = context.applicationContext
    private val windowManager = appContext.getSystemService(Context.WINDOW_SERVICE) as? WindowManager
    private val mainHandler = Handler(Looper.getMainLooper())
    private val scope = CoroutineScope(SupervisorJob() + dispatcherProvider.main)

    private val _isShowing = MutableStateFlow(false)
    val isShowing: StateFlow<Boolean> = _isShowing.asStateFlow()

    @Volatile
    private var isSportModeActive = false

    @Volatile
    private var latestPrefs = CarMindPreferences()

    @Volatile
    private var latestConnected = false

    @Volatile
    private var latestTelemetry = VehicleTelemetry()

    @Volatile
    private var latestUnsupportedIds: Set<String> = emptySet()

    private val dtcDangerCodesFlow = MutableStateFlow<List<String>>(emptyList())
    private val baselineLock = Any()
    @Volatile
    private var knownDtcBaselineLoaded = false
    private val knownDtcBaseline = HashSet<String>()
    private var dtcDangerClearJob: Job? = null

    private var observerJob: Job? = null
    private var wasConnectedForAutoHud = false
    private var dangerHoldUntilMs: Long = 0L
    private var dangerDismissedUntilMs: Long = 0L
    private var rootLayout: LinearLayout? = null
    private var sensorsContainer: LinearLayout? = null
    private var statusDotView: View? = null
    private var brandTextView: TextView? = null
    private var closeButtonView: TextView? = null
    private var dangerBannerView: TextView? = null
    private var lastAppliedThemeKey: String = ""
    private var layoutParams: WindowManager.LayoutParams? = null
    private val sensorTextHolders = mutableListOf<SensorRowHolder>()

    private var builtSignature: String = ""
    private var isInDangerState: Boolean = false
    private var flashTogglePhase: Boolean = false
    private var isActivelyDragging: Boolean = false
    private var lastAppliedSavedPosX: Int? = null
    private var lastAppliedSavedPosY: Int? = null

    private val dangerFlashRunnable = object : Runnable {
        override fun run() {
            if (!isInDangerState || rootLayout == null) return
            flashTogglePhase = !flashTogglePhase
            applyCapsuleBackground(inDanger = true, flashHigh = flashTogglePhase)
            mainHandler.postDelayed(this, DANGER_FLASH_INTERVAL_MS)
        }
    }

    private data class SensorRowHolder(
        val sensorId: String,
        val container: LinearLayout,
        val labelView: TextView,
        val valueView: TextView
    )

    fun hasOverlayPermission(): Boolean = ObdPermissions.hasOverlayPermission(appContext)

    fun setSportModeActive(active: Boolean) {
        isSportModeActive = active
        mainHandler.post {
            if (_isShowing.value && !isInDangerState) {
                applyCapsuleBackground(inDanger = false, flashHigh = false)
            }
        }
    }

    fun notifyScanDtcCodes(codes: List<String>, triggerPopupOnNew: Boolean = true): List<String> {
        ensureDtcBaselineLoadedBlockingSafe()
        val normalized = codes.map { it.trim().uppercase() }.filter { it.isNotEmpty() }.distinct()
        val newCodes = synchronized(baselineLock) {
            val fresh = normalized.filter { it !in knownDtcBaseline }
            knownDtcBaseline.clear()
            knownDtcBaseline.addAll(normalized)
            saveDtcBaselineOnIo(knownDtcBaseline.toSet())
            fresh
        }
        if (newCodes.isNotEmpty() && triggerPopupOnNew) {
            dangerDismissedUntilMs = 0L
            dtcDangerCodesFlow.value = newCodes
            dtcDangerClearJob?.cancel()
            dtcDangerClearJob = scope.launch {
                kotlinx.coroutines.delay(DTC_DANGER_DISPLAY_MS)
                dtcDangerCodesFlow.value = emptyList()
            }
        } else if (normalized.isEmpty()) {
            dtcDangerClearJob?.cancel()
            dtcDangerCodesFlow.value = emptyList()
        }
        return newCodes
    }

    fun clearKnownDtcBaseline() {
        synchronized(baselineLock) {
            knownDtcBaseline.clear()
            knownDtcBaselineLoaded = true
            saveDtcBaselineOnIo(emptySet())
        }
        dtcDangerClearJob?.cancel()
        dtcDangerCodesFlow.value = emptyList()
    }

    private fun ensureDtcBaselineLoadedBlockingSafe() {
        synchronized(baselineLock) {
            if (knownDtcBaselineLoaded) return
            val prefs = appContext.getSharedPreferences(GUARD_PREFS_NAME, Context.MODE_PRIVATE)
            val saved = prefs.getString(KEY_KNOWN_DTC_CODES, null)
                ?.split(',')
                ?.map { it.trim().uppercase() }
                ?.filter { it.isNotEmpty() }
                .orEmpty()
            knownDtcBaseline.clear()
            knownDtcBaseline.addAll(saved)
            knownDtcBaselineLoaded = true
        }
    }

    private fun saveDtcBaselineOnIo(codes: Set<String>) {
        scope.launch(dispatcherProvider.io) {
            appContext.getSharedPreferences(GUARD_PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_KNOWN_DTC_CODES, codes.sorted().joinToString(","))
                .apply()
        }
    }

    fun startObserving() {
        if (observerJob != null) return
        scope.launch(dispatcherProvider.io) {
            ensureDtcBaselineLoadedBlockingSafe()
        }
        observerJob = scope.launch {
            val activeEngineFlow = userPreferencesRepository.preferences
                .map { it.engineMode }
                .distinctUntilChanged()
                .map { engineProvider(it) }

            val connFlow = activeEngineFlow.flatMapLatest { it.connectionState }
            val telFlow = activeEngineFlow.flatMapLatest { it.telemetry }
            val unsuppFlow = activeEngineFlow.flatMapLatest { it.unsupportedSensorIds }
            val alertBannerFlow = conditionalAlertEngine?.activeAlertBanner
                ?: MutableStateFlow<ActiveConditionalAlert?>(null)

            combine(
                userPreferencesRepository.preferences,
                connFlow,
                telFlow,
                unsuppFlow,
                alertBannerFlow,
                dtcDangerCodesFlow
            ) { values ->
                val prefs = values[0] as CarMindPreferences
                val conn = values[1] as ObdConnectionState
                val tel = values[2] as VehicleTelemetry
                @Suppress("UNCHECKED_CAST")
                val unsupp = values[3] as Set<String>
                val alertBanner = values[4] as ActiveConditionalAlert?
                @Suppress("UNCHECKED_CAST")
                val newDtcs = values[5] as List<String>
                Snapshot(
                    prefs = prefs,
                    isConnected = conn is ObdConnectionState.Connected,
                    telemetry = tel,
                    unsupported = unsupp,
                    activeConditionalAlert = alertBanner,
                    newDtcCodes = newDtcs
                )
            }.collect { snap ->
                latestPrefs = snap.prefs
                latestConnected = snap.isConnected
                latestTelemetry = snap.telemetry
                latestUnsupportedIds = snap.unsupported

                if (snap.isConnected && !wasConnectedForAutoHud) {
                    wasConnectedForAutoHud = true
                    if (snap.prefs.autoLaunchTarget == AutoLaunchTarget.FLOATING_HUD &&
                        !snap.prefs.floatingHudAutoOnDangerOnly &&
                        !snap.prefs.floatingHudEnabled &&
                        ObdPermissions.hasOverlayPermission(appContext)
                    ) {
                        scope.launch(dispatcherProvider.io) {
                            userPreferencesRepository.setFloatingHudEnabled(true)
                        }
                    }
                } else if (!snap.isConnected) {
                    wasConnectedForAutoHud = false
                }

                val now = System.currentTimeMillis()
                val dangerReason = evaluateDangerReason(snap)
                if (dangerReason != null) {
                    dangerHoldUntilMs = now + DANGER_HOLD_WINDOW_MS
                }
                val hasActiveOrRecentDanger = (dangerReason != null || now < dangerHoldUntilMs) &&
                    now >= dangerDismissedUntilMs &&
                    (snap.isConnected || snap.newDtcCodes.isNotEmpty() || snap.activeConditionalAlert != null)

                val shouldShow = ObdPermissions.hasOverlayPermission(appContext) && when {
                    snap.prefs.floatingHudAutoOnDangerOnly -> hasActiveOrRecentDanger
                    snap.prefs.floatingHudEnabled -> true
                    else -> false
                }

                if (shouldShow) {
                    ensureShownAndUpdated(snap, dangerReason)
                } else {
                    hideInternal()
                }
            }
        }
    }

    fun hideOverlayImmediately() {
        mainHandler.post { hideInternal() }
    }

    fun release() {
        observerJob?.cancel()
        observerJob = null
        mainHandler.post { hideInternal() }
        scope.cancel()
    }

    private fun ensureShownAndUpdated(snap: Snapshot, dangerReason: String?) {
        val wm = windowManager ?: return
        val prefs = snap.prefs
        val normalizedSensors = prefs.floatingHudSensorIds
            .filter { SensorCatalog.findMetadata(it) != null }
            .distinct()
            .take(4)
            .ifEmpty { CarMindPreferences.DEFAULT_FLOATING_HUD_SENSOR_IDS }

        val sig = "${normalizedSensors.joinToString(",")}|${prefs.floatingHudSize.name}|${prefs.floatingHudLayout.name}"

        if (rootLayout == null || sig != builtSignature) {
            hideInternal(keepEnabledFlag = true)
            buildAndAttachOverlay(wm, prefs, normalizedSensors)
            builtSignature = sig
        }

        val root = rootLayout ?: return
        val params = layoutParams ?: return

        root.alpha = (prefs.floatingHudOpacityPercent.coerceIn(30, 100) / 100f)

        // Sync saved position only when DataStore position actually changed externally and not dragging
        if (!isActivelyDragging &&
            (lastAppliedSavedPosX != prefs.floatingHudPosX || lastAppliedSavedPosY != prefs.floatingHudPosY)
        ) {
            lastAppliedSavedPosX = prefs.floatingHudPosX
            lastAppliedSavedPosY = prefs.floatingHudPosY
            if (params.x != prefs.floatingHudPosX || params.y != prefs.floatingHudPosY) {
                params.x = prefs.floatingHudPosX
                params.y = prefs.floatingHudPosY
                runCatching { wm.updateViewLayout(root, params) }
            }
        }

        updateSensorReadings(snap, dangerReason)
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun buildAndAttachOverlay(
        wm: WindowManager,
        prefs: CarMindPreferences,
        sensorIds: List<String>
    ) {
        if (!ObdPermissions.hasOverlayPermission(appContext)) return

        val activePalette = prefs.resolvePalette(isSportMode = isSportModeActive)
        val isSmall = prefs.floatingHudSize == FloatingHudSize.SMALL
        val isLarge = prefs.floatingHudSize == FloatingHudSize.LARGE
        val scaleFactor = prefs.carDisplayScale.scaleFactor.coerceIn(1.0f, 1.24f)
        val padH = dp(if (isSmall) 8 else if (isLarge) 14 else 11)
        val padV = dp(if (isSmall) 6 else if (isLarge) 10 else 8)
        val labelSp = (if (isSmall) 9.5f else if (isLarge) 12.5f else 11f) * scaleFactor
        val valueSp = (if (isSmall) 14f else if (isLarge) 20f else 17f) * scaleFactor

        val root = LinearLayout(appContext).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            setPadding(padH, padV, padH, padV)
        }

        // Top compact header: status dot + Mini-HUD tag + close button (×)
        val headerRow = LinearLayout(appContext).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = dp(if (isSmall) 3 else 5)
            }
        }

        val dot = View(appContext).apply {
            layoutParams = LinearLayout.LayoutParams(dp(7), dp(7)).apply {
                marginEnd = dp(5)
            }
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#10B981"))
            }
        }
        statusDotView = dot

        val brandText = TextView(appContext).apply {
            text = "CarMind"
            setTextSize(TypedValue.COMPLEX_UNIT_SP, if (isSmall) 9f else 10.5f)
            setTextColor(activePalette.textSecondary.toArgb())
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        brandTextView = brandText

        val closeBtn = TextView(appContext).apply {
            text = "✕"
            setTextSize(TypedValue.COMPLEX_UNIT_SP, if (isSmall) 12f else 14f)
            setTextColor(activePalette.textPrimary.toArgb())
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setPadding(dp(8), dp(1), dp(4), dp(2))
            setOnClickListener {
                if (latestPrefs.floatingHudAutoOnDangerOnly) {
                    dangerDismissedUntilMs = System.currentTimeMillis() + DANGER_DISMISS_SNOOZE_MS
                    dangerHoldUntilMs = 0L
                    dtcDangerCodesFlow.value = emptyList()
                    hideInternal()
                } else {
                    scope.launch(dispatcherProvider.io) {
                        userPreferencesRepository.setFloatingHudEnabled(false)
                    }
                }
            }
        }
        closeButtonView = closeBtn

        headerRow.addView(dot)
        headerRow.addView(brandText)
        headerRow.addView(closeBtn)
        root.addView(headerRow)

        val alertReasonBanner = TextView(appContext).apply {
            text = ""
            visibility = View.GONE
            setTextSize(TypedValue.COMPLEX_UNIT_SP, if (isSmall) 10f else 11.5f)
            setTextColor(Color.parseColor("#FFFFD6DC"))
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            setPadding(dp(6), dp(2), dp(6), dp(4))
            maxLines = 2
        }
        dangerBannerView = alertReasonBanner
        root.addView(alertReasonBanner)

        val container = LinearLayout(appContext).apply {
            orientation = if (prefs.floatingHudLayout == FloatingHudLayout.VERTICAL) {
                LinearLayout.VERTICAL
            } else {
                LinearLayout.HORIZONTAL
            }
            gravity = Gravity.CENTER_VERTICAL
        }

        sensorTextHolders.clear()
        sensorIds.forEachIndexed { index, sensorId ->
            val meta = SensorCatalog.findMetadata(sensorId)
            val itemLayout = LinearLayout(appContext).apply {
                orientation = if (prefs.floatingHudLayout == FloatingHudLayout.VERTICAL) {
                    LinearLayout.HORIZONTAL
                } else {
                    LinearLayout.VERTICAL
                }
                gravity = if (prefs.floatingHudLayout == FloatingHudLayout.VERTICAL) {
                    Gravity.CENTER_VERTICAL
                } else {
                    Gravity.CENTER_HORIZONTAL
                }
                val lp = LinearLayout.LayoutParams(
                    if (prefs.floatingHudLayout == FloatingHudLayout.VERTICAL) {
                        LinearLayout.LayoutParams.MATCH_PARENT
                    } else {
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    },
                    LinearLayout.LayoutParams.WRAP_CONTENT
                )
                if (prefs.floatingHudLayout == FloatingHudLayout.HORIZONTAL && index < sensorIds.lastIndex) {
                    lp.marginEnd = dp(if (isSmall) 10 else if (isLarge) 16 else 13)
                } else if (prefs.floatingHudLayout == FloatingHudLayout.VERTICAL && index < sensorIds.lastIndex) {
                    lp.bottomMargin = dp(if (isSmall) 3 else 5)
                }
                layoutParams = lp
            }

            val labelView = TextView(appContext).apply {
                text = meta?.dashboardTitleArabic ?: sensorId
                setTextSize(TypedValue.COMPLEX_UNIT_SP, labelSp)
                setTextColor(activePalette.textSecondary.toArgb())
                maxLines = 1
                if (prefs.floatingHudLayout == FloatingHudLayout.VERTICAL) {
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                        marginEnd = dp(10)
                    }
                }
            }

            val valueView = TextView(appContext).apply {
                text = "--"
                setTextSize(TypedValue.COMPLEX_UNIT_SP, valueSp)
                setTextColor(activePalette.textPrimary.toArgb())
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                fontFeatureSettings = "tnum"
                textDirection = View.TEXT_DIRECTION_LTR
                maxLines = 1
            }

            itemLayout.addView(labelView)
            itemLayout.addView(valueView)
            container.addView(itemLayout)
            sensorTextHolders.add(
                SensorRowHolder(
                    sensorId = sensorId,
                    container = itemLayout,
                    labelView = labelView,
                    valueView = valueView
                )
            )
        }

        root.addView(container)
        sensorsContainer = container

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.LEFT
            x = prefs.floatingHudPosX
            y = prefs.floatingHudPosY
        }

        val touchSlop = ViewConfiguration.get(appContext).scaledTouchSlop
        var startX = 0
        var startY = 0
        var downRawX = 0f
        var downRawY = 0f
        var isDragging = false
        var lastTapUpMs = 0L

        root.setOnTouchListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    isActivelyDragging = true
                    startX = params.x
                    startY = params.y
                    downRawX = event.rawX
                    downRawY = event.rawY
                    isDragging = false
                    true
                }

                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - downRawX).roundToInt()
                    val dy = (event.rawY - downRawY).roundToInt()
                    if (!latestPrefs.floatingHudPositionLocked &&
                        (isDragging || abs(dx) > touchSlop || abs(dy) > touchSlop)
                    ) {
                        isDragging = true
                        val dm = appContext.resources.displayMetrics
                        val maxX = (dm.widthPixels - root.width).coerceAtLeast(0)
                        val maxY = (dm.heightPixels - root.height).coerceAtLeast(0)
                        params.x = (startX + dx).coerceIn(0, maxX)
                        params.y = (startY + dy).coerceIn(0, maxY)
                        runCatching { wm.updateViewLayout(root, params) }
                    }
                    true
                }

                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    isActivelyDragging = false
                    if (isDragging && !latestPrefs.floatingHudPositionLocked) {
                        val finalX = params.x
                        val finalY = params.y
                        lastAppliedSavedPosX = finalX
                        lastAppliedSavedPosY = finalY
                        scope.launch(dispatcherProvider.io) {
                            userPreferencesRepository.setFloatingHudPosition(finalX, finalY)
                        }
                    } else if (!isDragging && event.actionMasked == MotionEvent.ACTION_UP) {
                        val now = System.currentTimeMillis()
                        if (now - lastTapUpMs <= DOUBLE_TAP_WINDOW_MS) {
                            lastTapUpMs = 0L
                            reopenCarMindApp()
                        } else {
                            lastTapUpMs = now
                        }
                    }
                    true
                }

                else -> false
            }
        }

        rootLayout = root
        layoutParams = params
        applyCapsuleBackground(inDanger = false, flashHigh = false)

        val attached = runCatching {
            wm.addView(root, params)
            true
        }.getOrDefault(false)

        if (attached) {
            _isShowing.value = true
        } else {
            rootLayout = null
            sensorsContainer = null
            layoutParams = null
            sensorTextHolders.clear()
            _isShowing.value = false
        }
    }

    private fun evaluateDangerReason(snap: Snapshot): String? {
        val prefs = snap.prefs
        val telemetry = snap.telemetry
        if (snap.newDtcCodes.isNotEmpty()) {
            return "⚠ كود عطل جديد: ${snap.newDtcCodes.joinToString(", ")}"
        }
        if (snap.activeConditionalAlert != null) {
            return "⚠ ${snap.activeConditionalAlert.titleArabic}"
        }
        if (!snap.isConnected) return null
        if (telemetry.coolantTemp >= prefs.coolantAlertThresholdC) {
            return "⚠ ارتفاع حرارة المحرك (${telemetry.coolantTemp}°C)"
        }
        if (telemetry.rpm > 400 &&
            telemetry.batteryVoltage >= 5.0f &&
            telemetry.batteryVoltage < prefs.batteryLowAlertThresholdV
        ) {
            return "⚠ ضعف الدينمو / البطارية (${String.format(java.util.Locale.US, "%.1f", telemetry.batteryVoltage)}V)"
        }
        if (telemetry.batteryVoltage > 15.1f) {
            return "⚠ جهد بطارية مرتفع (${String.format(java.util.Locale.US, "%.1f", telemetry.batteryVoltage)}V)"
        }
        val derived = TelemetryAnalytics.compute(
            telemetry = telemetry,
            preferences = prefs,
            isConnected = snap.isConnected
        )
        if (derived.rpmSeverity == TelemetrySeverity.DANGER || telemetry.rpm >= prefs.shiftLightRedlineRpm) {
            return "⚠ تجاوز حد الدورات الخط الأحمر"
        }
        if (derived.stftSeverity == TelemetrySeverity.DANGER || derived.ltftSeverity == TelemetrySeverity.DANGER) {
            return "⚠ انحراف حرج في تصحيح الوقود"
        }
        return null
    }

    private fun updateSensorReadings(snap: Snapshot, dangerReason: String?) {
        val prefs = snap.prefs
        val telemetry = snap.telemetry
        val isConnected = snap.isConnected
        val derived = TelemetryAnalytics.compute(
            telemetry = telemetry,
            preferences = prefs,
            isConnected = isConnected
        )
        val rawValues = SensorCatalog.extractRawValues(telemetry, derived)
        val activePalette = prefs.resolvePalette(isSportMode = isSportModeActive)
        val accentInt = activePalette.primaryAccent.toArgb()
        val labelColorInt = activePalette.textSecondary.toArgb()
        val primaryTextInt = activePalette.textPrimary.toArgb()
        val mutedTextInt = activePalette.textMuted.toArgb()
        val successInt = activePalette.successColor.toArgb()
        val warningInt = activePalette.warningColor.toArgb()
        val dangerInt = activePalette.dangerColor.toArgb()

        val themeKey = "${activePalette.id}:${activePalette.background.toArgb()}:$accentInt:${activePalette.textPrimary.toArgb()}"
        if (themeKey != lastAppliedThemeKey) {
            lastAppliedThemeKey = themeKey
            brandTextView?.setTextColor(labelColorInt)
            closeButtonView?.setTextColor(primaryTextInt)
            if (!isInDangerState) {
                applyCapsuleBackground(inDanger = false, flashHigh = false)
            }
        }

        statusDotView?.background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(
                when {
                    dangerReason != null -> dangerInt
                    !isConnected -> mutedTextInt
                    prefs.engineMode == ObdEngineMode.MOCK -> accentInt
                    else -> successInt
                }
            )
        }

        dangerBannerView?.let { banner ->
            if (!dangerReason.isNullOrBlank()) {
                banner.text = dangerReason
                banner.visibility = View.VISIBLE
            } else {
                banner.visibility = View.GONE
            }
        }

        var anyDanger = dangerReason != null
        if (isConnected) {
            if (telemetry.coolantTemp >= prefs.coolantAlertThresholdC) {
                anyDanger = true
            }
            if (telemetry.rpm > 400 &&
                telemetry.batteryVoltage >= 5.0f &&
                telemetry.batteryVoltage < prefs.batteryLowAlertThresholdV
            ) {
                anyDanger = true
            }
        }

        for (holder in sensorTextHolders) {
            holder.labelView.setTextColor(labelColorInt)
            val meta = SensorCatalog.findMetadata(holder.sensorId)
            val isSupported = !isConnected || holder.sensorId !in snap.unsupported
            if (!isConnected) {
                holder.valueView.text = "--"
                holder.valueView.setTextColor(mutedTextInt)
                continue
            }
            if (!isSupported) {
                holder.valueView.text = "غير مدعوم"
                holder.valueView.setTextColor(mutedTextInt)
                continue
            }

            val rawVal = rawValues[holder.sensorId] ?: 0f
            val formattedNum = SensorCatalog.formatCalibratedValue(
                value = rawVal,
                decimalPlaces = meta?.defaultDecimals ?: 0,
                signed = meta?.supportsSignedDisplay == true
            )
            val unit = meta?.defaultUnit.orEmpty()
            holder.valueView.text = if (unit.isNotEmpty()) "$formattedNum $unit" else formattedNum

            val sensorDanger = isSensorInDanger(holder.sensorId, rawVal, telemetry, derived, prefs)
            val sensorWarn = isSensorInWarning(holder.sensorId, rawVal, derived, prefs)
            if (sensorDanger) anyDanger = true

            holder.valueView.setTextColor(
                when {
                    sensorDanger -> dangerInt
                    sensorWarn -> warningInt
                    else -> primaryTextInt
                }
            )
        }

        if (anyDanger && !isInDangerState) {
            isInDangerState = true
            flashTogglePhase = true
            applyCapsuleBackground(inDanger = true, flashHigh = true)
            mainHandler.removeCallbacks(dangerFlashRunnable)
            if (!prefs.liteGraphicsMode) {
                mainHandler.postDelayed(dangerFlashRunnable, DANGER_FLASH_INTERVAL_MS)
            }
        } else if (!anyDanger && isInDangerState) {
            isInDangerState = false
            mainHandler.removeCallbacks(dangerFlashRunnable)
            applyCapsuleBackground(inDanger = false, flashHigh = false)
        } else if (anyDanger && prefs.liteGraphicsMode) {
            mainHandler.removeCallbacks(dangerFlashRunnable)
            applyCapsuleBackground(inDanger = true, flashHigh = true)
        } else if (!anyDanger) {
            applyCapsuleBackground(inDanger = false, flashHigh = false)
        }
    }

    private fun isSensorInDanger(
        sensorId: String,
        rawVal: Float,
        telemetry: VehicleTelemetry,
        derived: com.hussain.carmind.ui.state.DerivedTelemetryMetrics,
        prefs: CarMindPreferences
    ): Boolean = when (sensorId) {
        SensorCatalog.ID_COOLANT -> telemetry.coolantTemp >= prefs.coolantAlertThresholdC
        SensorCatalog.ID_BATTERY ->
            telemetry.rpm > 400 &&
                telemetry.batteryVoltage >= 5.0f &&
                telemetry.batteryVoltage < prefs.batteryLowAlertThresholdV ||
                telemetry.batteryVoltage > 15.1f
        SensorCatalog.ID_RPM -> derived.rpmSeverity == TelemetrySeverity.DANGER ||
            telemetry.rpm >= prefs.shiftLightRedlineRpm
        SensorCatalog.ID_SPEED -> telemetry.speed >= 160
        SensorCatalog.ID_STFT -> derived.stftSeverity == TelemetrySeverity.DANGER
        SensorCatalog.ID_LTFT -> derived.ltftSeverity == TelemetrySeverity.DANGER
        else -> {
            val meta = SensorCatalog.findMetadata(sensorId)
            val upperHit = meta?.defaultUpperAlert != null && rawVal >= meta.defaultUpperAlert
            val lowerHit = meta?.defaultLowerAlert != null && rawVal > 0.1f && rawVal <= meta.defaultLowerAlert
            upperHit || lowerHit
        }
    }

    private fun isSensorInWarning(
        sensorId: String,
        rawVal: Float,
        derived: com.hussain.carmind.ui.state.DerivedTelemetryMetrics,
        prefs: CarMindPreferences
    ): Boolean = when (sensorId) {
        SensorCatalog.ID_COOLANT -> rawVal >= (prefs.coolantAlertThresholdC - 6)
        SensorCatalog.ID_BATTERY -> rawVal in 5.0f..(prefs.batteryLowAlertThresholdV + 0.3f)
        SensorCatalog.ID_RPM -> derived.rpmSeverity == TelemetrySeverity.WARNING
        SensorCatalog.ID_SPEED -> rawVal >= prefs.overspeedThresholdKmh
        SensorCatalog.ID_STFT -> derived.stftSeverity == TelemetrySeverity.WARNING
        SensorCatalog.ID_LTFT -> derived.ltftSeverity == TelemetrySeverity.WARNING
        else -> false
    }

    private fun applyCapsuleBackground(inDanger: Boolean, flashHigh: Boolean) {
        val root = rootLayout ?: return
        val prefs = latestPrefs
        val activePalette = prefs.resolvePalette(isSportMode = isSportModeActive)
        val isSmall = prefs.floatingHudSize == FloatingHudSize.SMALL
        val isLarge = prefs.floatingHudSize == FloatingHudSize.LARGE
        val radiusPx = dp(if (isSmall) 14 else if (isLarge) 18 else 16).toFloat()
        val accentInt = activePalette.primaryAccent.toArgb()
        val capsuleFillInt = (activePalette.background.toArgb() and 0x00FFFFFF) or (238 shl 24)

        val bgDrawable = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = radiusPx
            if (inDanger) {
                setColor(
                    if (flashHigh) Color.parseColor("#E6C81E3A") else Color.parseColor("#E03E0B15")
                )
                setStroke(
                    dp(if (flashHigh) 3 else 2),
                    if (flashHigh) Color.parseColor("#FFFF6B81") else Color.parseColor("#FFFF2E4C")
                )
            } else {
                setColor(capsuleFillInt)
                setStroke(dp(1) + 1, accentInt)
            }
        }
        root.background = bgDrawable
    }

    private fun hideInternal(keepEnabledFlag: Boolean = false) {
        mainHandler.removeCallbacks(dangerFlashRunnable)
        isInDangerState = false
        val root = rootLayout
        if (root != null) {
            runCatching { windowManager?.removeViewImmediate(root) }
        }
        rootLayout = null
        sensorsContainer = null
        statusDotView = null
        brandTextView = null
        closeButtonView = null
        dangerBannerView = null
        lastAppliedThemeKey = ""
        layoutParams = null
        sensorTextHolders.clear()
        builtSignature = ""
        if (!keepEnabledFlag) {
            _isShowing.value = false
        }
    }

    private fun reopenCarMindApp() {
        val intent = Intent(appContext, MainActivity::class.java).apply {
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP or
                    Intent.FLAG_ACTIVITY_REORDER_TO_FRONT
            )
        }
        runCatching { appContext.startActivity(intent) }
    }

    private fun dp(value: Int): Int {
        val density = appContext.resources.displayMetrics.density
        return (value * density).roundToInt()
    }

    private data class Snapshot(
        val prefs: CarMindPreferences,
        val isConnected: Boolean,
        val telemetry: VehicleTelemetry,
        val unsupported: Set<String>,
        val activeConditionalAlert: ActiveConditionalAlert?,
        val newDtcCodes: List<String>
    )

    companion object {
        private const val DANGER_FLASH_INTERVAL_MS = 420L
        private const val DOUBLE_TAP_WINDOW_MS = 340L
        private const val DTC_DANGER_DISPLAY_MS = 20_000L
        private const val DANGER_HOLD_WINDOW_MS = 5_000L
        private const val DANGER_DISMISS_SNOOZE_MS = 45_000L
        private const val GUARD_PREFS_NAME = "carmind_guard_prefs"
        private const val KEY_KNOWN_DTC_CODES = "known_dtc_codes"
    }
}

package com.hussain.carmind.ui.viewmodel

import android.os.SystemClock
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.hussain.carmind.core.coroutines.DispatcherProvider
import com.hussain.carmind.data.ai.AiChatRepository
import com.hussain.carmind.data.ai.AiReportRepository
import com.hussain.carmind.data.ai.AiSyncManager
import com.hussain.carmind.data.ai.DualConnectionTestResult
import com.hussain.carmind.data.ai.EmergencyCaptureManager
import com.hussain.carmind.data.ai.GeminiApiClient
import com.hussain.carmind.data.ai.VoiceRecordingState
import com.hussain.carmind.data.alerts.ConditionalAlertEngine
import com.hussain.carmind.data.audio.AlertTonePlayer
import com.hussain.carmind.data.audio.CriticalVoiceAlertManager
import com.hussain.carmind.data.dashboard.DashboardDefaults
import com.hussain.carmind.data.dashboard.DashboardTemplateId
import com.hussain.carmind.data.dashboard.DashboardTemplates
import com.hussain.carmind.data.dashboard.ThemeStyleShareCodec
import com.hussain.carmind.data.diagnostics.GuidedDiagnosticEngine
import com.hussain.carmind.data.diagnostics.GuidedDiagnosticRepository
import com.hussain.carmind.data.fuel.FuelFillupRepository
import com.hussain.carmind.data.maintenance.MaintenanceRepository
import com.hussain.carmind.data.obd.CustomPidRepository
import com.hussain.carmind.data.obd.FuelEconomyCalculator
import com.hussain.carmind.data.performance.VirtualDynoRepository
import com.hussain.carmind.data.preferences.AutoLaunchTarget
import com.hussain.carmind.data.preferences.BluetoothConnectionMode
import com.hussain.carmind.data.preferences.CarDisplayScale
import com.hussain.carmind.data.preferences.CarMindBackupSerializer
import com.hussain.carmind.data.preferences.CarMindPreferences
import com.hussain.carmind.data.preferences.CustomThemeConfig
import com.hussain.carmind.data.preferences.FloatingHudLayout
import com.hussain.carmind.data.preferences.FloatingHudSize
import com.hussain.carmind.data.preferences.HomeCardIds
import com.hussain.carmind.data.preferences.HomeCardsStyle
import com.hussain.carmind.data.preferences.NavigationLayoutMode
import com.hussain.carmind.data.preferences.ObdEngineMode
import com.hussain.carmind.data.preferences.SavedUserTheme
import com.hussain.carmind.data.preferences.ShiftLightActivationMode
import com.hussain.carmind.data.preferences.UserPreferencesRepository
import com.hussain.carmind.ui.theme.CarThemeCatalog
import com.hussain.carmind.data.trip.TripRepository
import com.hussain.carmind.data.update.InAppUpdateManager
import com.hussain.carmind.data.update.OtaUpdateState
import com.hussain.carmind.data.vehicle.VehicleRepository
import com.hussain.carmind.di.AppContainer
import com.hussain.carmind.domain.alerts.ActiveConditionalAlert
import com.hussain.carmind.domain.alerts.ConditionalAlertDefaults
import com.hussain.carmind.domain.alerts.ConditionalAlertRule
import com.hussain.carmind.domain.ai.AiReportRecord
import com.hussain.carmind.domain.ai.AiReportStatus
import com.hussain.carmind.domain.ai.AiReportType
import com.hussain.carmind.domain.ai.AiSeverityLevel
import com.hussain.carmind.domain.ai.EmergencyCaptureRecord
import com.hussain.carmind.domain.ai.EmergencyCaptureStatus
import com.hussain.carmind.domain.ai.EmergencySnapshotSerializer
import com.hussain.carmind.domain.ai.EmergencyTelemetryPoint
import com.hussain.carmind.domain.ai.GeminiModelOption
import java.io.File
import com.hussain.carmind.domain.dashboard.AlertToneType
import com.hussain.carmind.domain.dashboard.CopyStyleScope
import com.hussain.carmind.domain.dashboard.CustomDashboardPreset
import com.hussain.carmind.domain.dashboard.DashboardConfig
import com.hussain.carmind.domain.dashboard.DashboardGlobalSettings
import com.hussain.carmind.domain.dashboard.DashboardLayoutStyle
import com.hussain.carmind.domain.dashboard.DashboardPage
import com.hussain.carmind.domain.dashboard.DashboardStyleCopier
import com.hussain.carmind.domain.dashboard.GaugePointerStyle
import com.hussain.carmind.domain.dashboard.GlobalBatchStyleRequest
import com.hussain.carmind.domain.dashboard.GlobalStyleBatchApplier
import com.hussain.carmind.domain.dashboard.GlobalStyleUndoSnapshot
import com.hussain.carmind.domain.dashboard.StyleCopyFlags
import com.hussain.carmind.domain.dashboard.SurfaceTexture
import com.hussain.carmind.domain.dashboard.TitleFontStyle
import com.hussain.carmind.domain.dashboard.WidgetConfig
import com.hussain.carmind.domain.dashboard.WidgetDisplayStyle
import com.hussain.carmind.domain.dashboard.WidgetOrientation
import com.hussain.carmind.domain.dashboard.WidgetRuntimeStats
import com.hussain.carmind.domain.maintenance.MaintenanceCalculator
import com.hussain.carmind.domain.maintenance.MaintenanceLog
import com.hussain.carmind.domain.maintenance.MaintenanceReminder
import com.hussain.carmind.domain.maintenance.ReminderUrgency
import com.hussain.carmind.domain.model.VehicleTelemetry
import com.hussain.carmind.domain.vehicle.VehicleProfile
import com.hussain.carmind.domain.obd.ConnectionLogEntry
import com.hussain.carmind.domain.obd.DtcScanResult
import com.hussain.carmind.domain.obd.MockSimulationControl
import com.hussain.carmind.domain.obd.ObdConnectionState
import com.hussain.carmind.domain.obd.ObdDevice
import com.hussain.carmind.domain.obd.ObdEngine
import com.hussain.carmind.domain.obd.SilentDtcBadgeState
import com.hussain.carmind.domain.performance.ActivePerformanceSpec
import com.hussain.carmind.domain.performance.ComprehensiveMilestoneDef
import com.hussain.carmind.domain.performance.PerformanceCurvePoint
import com.hussain.carmind.domain.performance.PerformancePhase
import com.hussain.carmind.domain.performance.PerformanceRunRecord
import com.hussain.carmind.domain.performance.PerformanceSplitEntry
import com.hussain.carmind.domain.performance.PerformanceTestMode
import com.hussain.carmind.domain.trip.LiveTripState
import com.hussain.carmind.domain.trip.TripRecord
import com.hussain.carmind.domain.trip.TripRecorderPhase
import com.hussain.carmind.domain.trip.TripRoutePoint
import com.hussain.carmind.domain.trip.TripSample
import com.hussain.carmind.service.FloatingHudOverlayManager
import com.hussain.carmind.service.TripRecorderManager
import com.hussain.carmind.ui.common.CarBidi
import com.hussain.carmind.ui.common.ObdErrorArabicMapper
import com.hussain.carmind.ui.state.AiUiState
import com.hussain.carmind.ui.state.CarMindAction
import com.hussain.carmind.ui.state.CarMindDestination
import com.hussain.carmind.ui.state.CarMindUiState
import com.hussain.carmind.ui.state.ChartComparisonPresets
import com.hussain.carmind.ui.state.ChartDisplayMode
import com.hussain.carmind.ui.state.ChartPreset
import com.hussain.carmind.ui.state.ChartSeriesPoint
import com.hussain.carmind.ui.state.ChartSeriesState
import com.hussain.carmind.ui.state.ChartTimeWindow
import com.hussain.carmind.ui.state.DerivedTelemetryMetrics
import com.hussain.carmind.ui.state.DiagnosticsTab
import com.hussain.carmind.ui.state.DtcFilterTab
import com.hussain.carmind.ui.state.DtcUiState
import com.hussain.carmind.ui.state.EmergencyDraftState
import com.hussain.carmind.ui.state.EndOfTripPopupState
import com.hussain.carmind.ui.state.LiveChartsUiState
import com.hussain.carmind.ui.state.MaintenanceUiState
import com.hussain.carmind.ui.state.PerformanceUiState
import java.util.Calendar
import com.hussain.carmind.ui.state.SensorCatalog
import com.hussain.carmind.ui.state.SensorCategory
import com.hussain.carmind.ui.state.ShiftLightUiState
import com.hussain.carmind.ui.state.SportModeState
import com.hussain.carmind.ui.state.TelemetryAnalytics
import com.hussain.carmind.ui.state.TelemetrySessionSummary
import com.hussain.carmind.ui.state.TripsFuelTab
import com.hussain.carmind.ui.state.TripsUiState
import com.hussain.carmind.ui.state.WarmUpBannerPhase
import com.hussain.carmind.ui.state.WarmUpBannerState
import com.hussain.carmind.ui.state.toObdErrorOrNull
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.Locale

/**
 * Clean MVVM ViewModel coordinating [ObdEngine] (Mock / Bluetooth) and [UserPreferencesRepository].
 * Holds zero references to Context, Activity, or BluetoothSocket.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class CarMindViewModel(
    private val userPreferencesRepository: UserPreferencesRepository,
    private val engineProvider: (ObdEngineMode) -> ObdEngine,
    private val dispatcherProvider: DispatcherProvider,
    private val alertTonePlayer: AlertTonePlayer? = null,
    private val tripRepository: TripRepository? = null,
    private val tripRecorderManager: TripRecorderManager? = null,
    private val criticalVoiceAlertManager: CriticalVoiceAlertManager? = null,
    private val aiReportRepository: AiReportRepository? = null,
    private val geminiApiClient: GeminiApiClient? = null,
    private val emergencyCaptureManager: EmergencyCaptureManager? = null,
    private val aiSyncManager: AiSyncManager? = null,
    private val vehicleRepository: VehicleRepository? = null,
    private val maintenanceRepository: MaintenanceRepository? = null,
    private val conditionalAlertEngine: ConditionalAlertEngine? = null,
    private val floatingHudOverlayManager: FloatingHudOverlayManager? = null,
    private val aiChatRepository: AiChatRepository? = null,
    private val customPidRepository: CustomPidRepository? = null,
    private val guidedDiagnosticRepository: GuidedDiagnosticRepository? = null,
    private val guidedDiagnosticEngine: GuidedDiagnosticEngine? = null,
    private val virtualDynoRepository: VirtualDynoRepository? = null,
    private val fuelFillupRepository: FuelFillupRepository? = null,
    private val inAppUpdateManager: InAppUpdateManager? = null,
    private val autoStartMockOnInit: Boolean = true,
    private val nanoClock: () -> Long = { runCatching { SystemClock.elapsedRealtimeNanos() }.getOrElse { System.nanoTime() } }
) : ViewModel() {

    private val actionMutex = Mutex()
    private var connectJob: Job? = null
    private var silentDtcJob: Job? = null
    private var cleanBadgeDismissJob: Job? = null

    private val currentDestination = MutableStateFlow(CarMindDestination.HOME)
    private val selectedTripsFuelTab = MutableStateFlow(TripsFuelTab.TRIPS)
    private val selectedDiagnosticsTab = MutableStateFlow(DiagnosticsTab.DTC)
    private val monitorSortSupportedFirst = MutableStateFlow(true)
    private val detectedNewVinPrompt = MutableStateFlow<String?>(null)
    private val monitorQuery = MutableStateFlow("")
    private val monitorCategory = MutableStateFlow(SensorCategory.ALL)
    private val uiNoticeMessage = MutableStateFlow<String?>(null)
    private val permissionMissing = MutableStateFlow(false)
    private val statsResetTrigger = MutableStateFlow(0L)
    private val isFullscreenMode = MutableStateFlow(false)
    private val isAlertsMuted = MutableStateFlow(false)
    private val isEditingUiOpen = MutableStateFlow(false)

    // Batch 2 state flows & jobs
    private val sportModeFlow = MutableStateFlow(SportModeState())
    private val warmUpBannerFlow = MutableStateFlow(WarmUpBannerState())
    private val endOfTripPopupFlow = MutableStateFlow<EndOfTripPopupState?>(null)
    private var warmUpReadyDismissJob: Job? = null
    private var endOfTripPopupJob: Job? = null
    private var warmUpCompletedForTrip = false
    private var warmUpWasWarming = false
    private var lastTripPhaseForWarmUp = TripRecorderPhase.IDLE
    private var lastShiftLightBeepMs = 0L

    // Phase 2: Charts controls & 5-minute time-series buffer
    private val chartSelectedSensorIds = MutableStateFlow(ChartComparisonPresets.first().sensorIds)
    private val chartDisplayMode = MutableStateFlow(ChartDisplayMode.SEPARATE)
    private val chartTimeWindow = MutableStateFlow(ChartTimeWindow.MIN_1)
    private val chartIsPaused = MutableStateFlow(false)
    private val chartResetTrigger = MutableStateFlow(0L)

    private data class ChartTimeSlice(
        val timestampMillis: Long,
        val rawValues: Map<String, Float>,
        val normalizedValues: Map<String, Float>
    )

    private val chartBufferLock = Any()
    private val chartTimeBuffer = ArrayDeque<ChartTimeSlice>(MAX_CHART_SLICES)
    private var lastChartRecordedTs: Long = -1L
    private var pausedChartSeriesSnapshot: List<ChartSeriesState>? = null

    // Phase 2: DTC state
    private val dtcUiStateFlow = MutableStateFlow(DtcUiState())

    // Phase 2: Performance (Acceleration & Braking) state + high-precision run tracker
    private val performanceStateFlow = MutableStateFlow(PerformanceUiState())

    // Phase 3 & 5.5: Selected Trip Detail, GPS Map & Mock Seeding flags
    private val selectedTripIdFlow = MutableStateFlow<Long?>(null)
    private val selectedTripMapIdFlow = MutableStateFlow<Long?>(null)
    private val selectedTripSamplesFlow = MutableStateFlow<List<TripSample>>(emptyList())
    private val selectedTripRoutePointsFlow = MutableStateFlow<List<TripRoutePoint>>(emptyList())
    private val isLoadingTripSamplesFlow = MutableStateFlow(false)
    private val isLoadingRoutePointsFlow = MutableStateFlow(false)
    private val isSeedingMockTripsFlow = MutableStateFlow(false)
    private var loadSamplesJob: Job? = null
    private var loadRoutePointsJob: Job? = null

    // Phase 4: Gemini AI transient UI state & 30-second rolling emergency telemetry buffer
    private data class AiTransientState(
        val availableModels: List<GeminiModelOption> = emptyList(),
        val isFetchingModels: Boolean = false,
        val modelsFetchMessage: String? = null,
        val isTestingConnection: Boolean = false,
        val connectionTestMessage: String? = null,
        val connectionTestSuccess: Boolean? = null,
        val dualConnectionTestResult: DualConnectionTestResult? = null,
        val analyzingTripId: Long? = null,
        val isGeneratingComprehensive: Boolean = false,
        val isSubmittingEmergency: Boolean = false,
        val emergencyDraft: EmergencyDraftState? = null,
        val selectedReportForDetail: AiReportRecord? = null
    )

    private val aiTransientFlow = MutableStateFlow(AiTransientState())
    private val emergencyBufferLock = Any()
    private val emergencyTelemetryBuffer = ArrayDeque<EmergencyTelemetryPoint>(36)
    private var lastEmergencyBufferRecordedMs: Long = 0L
    private val perfLock = Any()
    private var perfLastSampleNanos: Long = 0L
    private var perfLastSpeedKmh: Float = 0f
    private var perfStartNanos: Long = 0L
    private var perfLastElapsedSec: Double = 0.0
    private var perfDistanceMeters: Double = 0.0
    private var perfPeakRpm: Int = 0
    private var perfMaxSpeedKmh: Int = 0
    private var perfLastCurveAppendNanos: Long = 0L
    private val perfCurvePoints = ArrayList<PerformanceCurvePoint>(160)
    private val perfCapturedSplits = LinkedHashMap<String, PerformanceSplitEntry>()

    // Home screen live session summary averages & stabilized TRIP AVG
    private val sessionSummaryLock = Any()
    private var lastSummaryTs: Long = -1L
    private var lastSummaryElapsedMs: Long = -1L
    private var wasActiveRecordedTrip: Boolean = false
    private var summarySampleCount: Int = 0
    private var sessionDistKmAccum: Double = 0.0
    private var sessionFuelLitersAccum: Double = 0.0
    private var smoothedTripAvgKmPerL: Float = 0f
    private var committedTripAvgKmPerL: Float = 0f
    private var lastTripAvgCommitElapsedMs: Long = 0L
    private var summaryCoolantSum: Double = 0.0
    private var summarySpeedSum: Double = 0.0
    private var pendingEmergencyCaptureId: Long? = null
    private var lastSessionSummary = TelemetrySessionSummary()

    private val historyLock = Any()
    private val sensorHistoryBuffers = HashMap<String, ArrayDeque<Float>>()
    private val sensorRawHistoryBuffers = HashMap<String, ArrayDeque<Float>>()

    private val statsLock = Any()
    private val widgetStatsMap = HashMap<String, WidgetRuntimeStats>()
    private val lastAlertSoundTimeMs = HashMap<String, Long>()
    private var lastGlobalSoundTimeMs: Long = 0L
    private var lastAutoSwitchAlertPageTimeMs: Long = 0L

    private val preferencesFlow: StateFlow<CarMindPreferences> =
        userPreferencesRepository.preferences.stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = CarMindPreferences()
        )

    private val dashboardConfigFlow: StateFlow<DashboardConfig> =
        userPreferencesRepository.dashboardConfig.stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = DashboardDefaults.createDefaultDashboardConfig()
        )

    private val performanceRecordsFlow: StateFlow<List<PerformanceRunRecord>> =
        userPreferencesRepository.performanceRecords.stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = emptyList()
        )

    private val activeEngineFlow: Flow<ObdEngine> = preferencesFlow
        .map { it.engineMode }
        .distinctUntilChanged()
        .map { mode -> engineProvider(mode) }

    private val activeConnectionState: Flow<ObdConnectionState> = activeEngineFlow
        .flatMapLatest { it.connectionState }

    private val activeTelemetry: Flow<VehicleTelemetry> = activeEngineFlow
        .flatMapLatest { it.telemetry }

    private val activeDiscoveredDevices: Flow<List<ObdDevice>> = activeEngineFlow
        .flatMapLatest { it.discoveredDevices }

    private val activeIsDiscovering: Flow<Boolean> = activeEngineFlow
        .flatMapLatest { it.isDiscovering }

    private val activeUnsupportedSensorIds: Flow<Set<String>> = activeEngineFlow
        .flatMapLatest { it.unsupportedSensorIds }

    private val activeKnownSupportedSensorIds: Flow<Set<String>> = activeEngineFlow
        .flatMapLatest { it.knownSupportedSensorIds }

    private val globalStyleUndoSnapshot = MutableStateFlow<GlobalStyleUndoSnapshot?>(null)

    private val activeConnectionLogs: Flow<List<ConnectionLogEntry>> = activeEngineFlow
        .flatMapLatest { it.connectionLogs }

    private data class EngineBundle(
        val connectionState: ObdConnectionState,
        val telemetry: VehicleTelemetry,
        val discoveredDevices: List<ObdDevice>,
        val isDiscovering: Boolean,
        val unsupportedSensorIds: Set<String>,
        val connectionLogs: List<ConnectionLogEntry>
    )

    private data class UiControlBundle(
        val destination: CarMindDestination,
        val tripsFuelTab: TripsFuelTab,
        val diagnosticsTab: DiagnosticsTab,
        val monitorQuery: String,
        val monitorCategory: SensorCategory,
        val monitorSortSupportedFirst: Boolean,
        val detectedNewVinPrompt: String?,
        val uiNotice: String?,
        val permissionMissing: Boolean,
        val isFullscreenMode: Boolean,
        val isAlertsMuted: Boolean,
        val canUndoGlobalStyle: Boolean
    )

    private val uiTelemetryFlow: Flow<VehicleTelemetry> = batchSlowSensorsForUi(activeTelemetry)

    private val engineBundleFlow: Flow<EngineBundle> = combine(
        activeConnectionState,
        uiTelemetryFlow,
        activeDiscoveredDevices,
        activeIsDiscovering,
        combine(activeUnsupportedSensorIds, activeConnectionLogs) { unsupported, logs ->
            unsupported to logs
        }
    ) { conn, tel, devices, discovering, (unsupported, logs) ->
        EngineBundle(
            connectionState = conn,
            telemetry = tel,
            discoveredDevices = devices,
            isDiscovering = discovering,
            unsupportedSensorIds = unsupported,
            connectionLogs = logs
        )
    }

    private val uiControlBundleFlow: Flow<UiControlBundle> = combine(
        combine(currentDestination, selectedTripsFuelTab, selectedDiagnosticsTab) { dest, tfTab, diagTab ->
            Triple(dest, tfTab, diagTab)
        },
        combine(monitorQuery, monitorCategory, monitorSortSupportedFirst, detectedNewVinPrompt) { query, cat, sortSupp, vinPrompt ->
            listOf(query, cat, sortSupp, vinPrompt)
        },
        combine(
            uiNoticeMessage,
            permissionMissing,
            isFullscreenMode,
            isAlertsMuted,
            globalStyleUndoSnapshot.map { it != null }
        ) { notice, perm, fs, muted, canUndo ->
            listOf(notice, perm, fs, muted, canUndo)
        }
    ) { (dest, tfTab, diagTab), monAndVin, flags ->
        UiControlBundle(
            destination = dest,
            tripsFuelTab = tfTab,
            diagnosticsTab = diagTab,
            monitorQuery = monAndVin[0] as String,
            monitorCategory = monAndVin[1] as SensorCategory,
            monitorSortSupportedFirst = monAndVin[2] as Boolean,
            detectedNewVinPrompt = monAndVin[3] as String?,
            uiNotice = flags[0] as String?,
            permissionMissing = flags[1] as Boolean,
            isFullscreenMode = flags[2] as Boolean,
            isAlertsMuted = flags[3] as Boolean,
            canUndoGlobalStyle = flags[4] as Boolean
        )
    }

    private data class ChartControlsBundle(
        val selectedSensorIds: List<String>,
        val displayMode: ChartDisplayMode,
        val timeWindow: ChartTimeWindow,
        val isPaused: Boolean,
        val resetTrigger: Long
    )

    private data class Phase2Bundle(
        val chartControls: ChartControlsBundle,
        val dtcState: DtcUiState,
        val performanceState: PerformanceUiState,
        val performanceRecords: List<PerformanceRunRecord>
    )

    private val chartControlsBundleFlow: Flow<ChartControlsBundle> = combine(
        chartSelectedSensorIds,
        chartDisplayMode,
        chartTimeWindow,
        chartIsPaused,
        chartResetTrigger
    ) { ids, mode, window, paused, resetTick ->
        ChartControlsBundle(
            selectedSensorIds = ids,
            displayMode = mode,
            timeWindow = window,
            isPaused = paused,
            resetTrigger = resetTick
        )
    }

    private val phase2BundleFlow: Flow<Phase2Bundle> = combine(
        chartControlsBundleFlow,
        dtcUiStateFlow,
        performanceStateFlow,
        performanceRecordsFlow
    ) { chartCtrl, dtc, perf, records ->
        Phase2Bundle(
            chartControls = chartCtrl,
            dtcState = dtc,
            performanceState = perf,
            performanceRecords = records
        )
    }

    private val activeVehicleFlow: Flow<VehicleProfile> =
        vehicleRepository?.activeVehicle ?: preferencesFlow.map { prefs ->
            VehicleProfile(
                id = 1L,
                name = prefs.vehicleName,
                engineDisplacementLiters = prefs.engineDisplacementLiters,
                fuelPricePerLiter = prefs.fuelPricePerLiter,
                coolantAlertThresholdC = prefs.coolantAlertThresholdC,
                batteryLowAlertThresholdV = prefs.batteryLowAlertThresholdV,
                isActive = true
            )
        }

    private data class VehicleMaintenanceBundle(
        val vehicles: List<VehicleProfile> = emptyList(),
        val activeVehicle: VehicleProfile = VehicleProfile(name = CarMindPreferences.DEFAULT_VEHICLE_NAME),
        val maintenanceState: MaintenanceUiState = MaintenanceUiState()
    )

    private val vehicleMaintenanceFlow: Flow<VehicleMaintenanceBundle> = combine(
        vehicleRepository?.vehicles ?: flowOf(emptyList()),
        activeVehicleFlow,
        maintenanceRepository?.reminders ?: flowOf(emptyList()),
        maintenanceRepository?.logs ?: flowOf(emptyList())
    ) { vehiclesList, activeVeh, allReminders, allLogs ->
        val nowMs = System.currentTimeMillis()
        val cal = Calendar.getInstance().apply { timeInMillis = nowMs }
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        cal.set(Calendar.DAY_OF_MONTH, 1)
        val monthStartMs = cal.timeInMillis
        cal.set(Calendar.MONTH, Calendar.JANUARY)
        val yearStartMs = cal.timeInMillis

        val vehReminders = allReminders.filter { it.vehicleId == activeVeh.id }
        val vehLogs = allLogs.filter { it.vehicleId == activeVeh.id }

        var overdueCount = 0
        var dueOrSoonCount = 0
        vehReminders.forEach { rem ->
            val st = MaintenanceCalculator.evaluateProgress(rem, activeVeh.odometerKm, nowMs)
            if (st.urgency == ReminderUrgency.OVERDUE) {
                overdueCount++
                dueOrSoonCount++
            } else if (st.urgency == ReminderUrgency.DUE_SOON) {
                dueOrSoonCount++
            }
        }

        val monthCost = vehLogs.filter { it.serviceDateMs >= monthStartMs }.sumOf { it.costSar.toDouble() }.toFloat()
        val yearCost = vehLogs.filter { it.serviceDateMs >= yearStartMs }.sumOf { it.costSar.toDouble() }.toFloat()
        val totalCost = vehLogs.sumOf { it.costSar.toDouble() }.toFloat()

        VehicleMaintenanceBundle(
            vehicles = vehiclesList.ifEmpty { listOf(activeVeh) },
            activeVehicle = activeVeh,
            maintenanceState = MaintenanceUiState(
                reminders = vehReminders,
                logs = vehLogs,
                dueSoonOrOverdueCount = dueOrSoonCount,
                overdueCount = overdueCount,
                totalCostThisMonthSar = monthCost,
                totalCostThisYearSar = yearCost,
                totalCostAllTimeSar = totalCost
            )
        )
    }

    private data class TripLoadBundle(
        val samples: List<TripSample>,
        val routePoints: List<TripRoutePoint>,
        val loadingSamples: Boolean,
        val loadingRoute: Boolean,
        val seeding: Boolean
    )

    private val tripsUiStateFlow: Flow<TripsUiState> = combine(
        activeVehicleFlow,
        tripRepository?.trips ?: flowOf(emptyList()),
        tripRecorderManager?.liveTripState ?: flowOf(LiveTripState()),
        combine(selectedTripIdFlow, selectedTripMapIdFlow) { detailId, mapId ->
            detailId to mapId
        },
        combine(
            selectedTripSamplesFlow,
            selectedTripRoutePointsFlow,
            isLoadingTripSamplesFlow,
            isLoadingRoutePointsFlow,
            isSeedingMockTripsFlow
        ) { samples, routePoints, loadingSamples, loadingRoute, seeding ->
            TripLoadBundle(
                samples = samples,
                routePoints = routePoints,
                loadingSamples = loadingSamples,
                loadingRoute = loadingRoute,
                seeding = seeding
            )
        }
    ) { activeVeh, allTrips, liveTrip, (detailId, mapId), bundle ->
        val vehicleTrips = allTrips.filter { it.vehicleId == activeVeh.id }
        val selectedDetail = if (detailId != null) vehicleTrips.firstOrNull { it.id == detailId } else null
        val selectedForMap = if (mapId != null) vehicleTrips.firstOrNull { it.id == mapId } else null
        val activeTripDataId = mapId ?: detailId
        TripsUiState(
            trips = vehicleTrips,
            liveTripState = liveTrip,
            selectedTripDetail = selectedDetail,
            selectedTripSamples = if (selectedDetail != null) bundle.samples else emptyList(),
            selectedTripRoutePoints = if (activeTripDataId != null) bundle.routePoints else emptyList(),
            isLoadingTripSamples = bundle.loadingSamples,
            isLoadingRoutePoints = bundle.loadingRoute,
            selectedTripForMap = selectedForMap,
            isSeedingMockTrips = bundle.seeding
        )
    }

    private val aiUiStateFlow: Flow<AiUiState> = combine(
        activeVehicleFlow,
        aiTransientFlow,
        aiReportRepository?.reports ?: flowOf(emptyList()),
        aiReportRepository?.emergencyCaptures ?: flowOf(emptyList()),
        combine(
            aiSyncManager?.isOnline ?: flowOf(false),
            aiSyncManager?.isSyncing ?: flowOf(false),
            emergencyCaptureManager?.recordingState ?: flowOf(VoiceRecordingState())
        ) { online, syncing, recording -> Triple(online, syncing, recording) }
    ) { activeVeh, transient, allReports, allCaptures, (online, syncing, recording) ->
        val vehicleReports = allReports.filter { it.vehicleId == activeVeh.id }
        val vehicleCaptures = allCaptures.filter { it.vehicleId == activeVeh.id }
        val activeSelectedReport = transient.selectedReportForDetail?.takeIf { it.vehicleId == activeVeh.id }
        AiUiState(
            availableModels = transient.availableModels,
            isFetchingModels = transient.isFetchingModels,
            modelsFetchMessage = transient.modelsFetchMessage,
            isTestingConnection = transient.isTestingConnection,
            connectionTestMessage = transient.connectionTestMessage,
            connectionTestSuccess = transient.connectionTestSuccess,
            dualConnectionTestResult = transient.dualConnectionTestResult,
            reports = vehicleReports,
            emergencyCaptures = vehicleCaptures,
            isOnline = online,
            isSyncing = syncing,
            analyzingTripId = transient.analyzingTripId,
            isGeneratingComprehensive = transient.isGeneratingComprehensive,
            isSubmittingEmergency = transient.isSubmittingEmergency,
            voiceRecording = recording,
            emergencyDraft = transient.emergencyDraft,
            selectedReportForDetail = activeSelectedReport
        )
    }

    private data class TripsAiPhase5Bundle(
        val tripsUi: TripsUiState,
        val aiUi: AiUiState,
        val vehicleMaintenance: VehicleMaintenanceBundle,
        val otaUpdateState: OtaUpdateState
    )

    private data class Batch2Bundle(
        val sportMode: SportModeState = SportModeState(),
        val warmUpBanner: WarmUpBannerState = WarmUpBannerState(),
        val endOfTripPopup: EndOfTripPopupState? = null,
        val activeConditionalAlert: ActiveConditionalAlert? = null,
        val isFloatingHudShowing: Boolean = false
    )

    private data class RootConfigBundle(
        val prefs: CarMindPreferences,
        val dashConfig: DashboardConfig,
        val resetTick: Long,
        val batch2: Batch2Bundle,
        val batch3: com.hussain.carmind.ui.state.Batch3UiState
    )

    private val activeVehicleTripsFlow: Flow<List<TripRecord>> = combine(
        activeVehicleFlow,
        tripRepository?.trips ?: flowOf(emptyList())
    ) { veh, all ->
        all.filter { it.vehicleId == veh.id }
    }

    private val activeVehicleLogsFlow: Flow<List<MaintenanceLog>> = combine(
        activeVehicleFlow,
        maintenanceRepository?.logs ?: flowOf(emptyList())
    ) { veh, all ->
        all.filter { it.vehicleId == veh.id }
    }

    private val batch3Coordinator: CarMindBatch3Coordinator by lazy {
        CarMindBatch3Coordinator(
            scope = viewModelScope,
            dispatcherProvider = dispatcherProvider,
            preferencesFlow = preferencesFlow,
            userPreferencesRepository = userPreferencesRepository,
            activeVehicleFlow = activeVehicleFlow,
            vehicleRepository = vehicleRepository,
            activeEngineProvider = { engineProvider(preferencesFlow.value.engineMode) },
            allEngines = listOf(
                engineProvider(ObdEngineMode.MOCK),
                engineProvider(ObdEngineMode.BLUETOOTH)
            ),
            activeTelemetryFlow = activeTelemetry,
            liveTripFlow = tripRecorderManager?.liveTripState ?: flowOf(LiveTripState()),
            tripsForActiveVehicleFlow = activeVehicleTripsFlow,
            logsForActiveVehicleFlow = activeVehicleLogsFlow,
            activeDtcsProvider = {
                dtcUiStateFlow.value.lastScanResult?.let { scan ->
                    scan.confirmed + scan.pending
                }.orEmpty()
            },
            aiChatRepository = aiChatRepository,
            geminiApiClient = geminiApiClient,
            customPidRepository = customPidRepository,
            guidedDiagnosticRepository = guidedDiagnosticRepository,
            guidedDiagnosticEngine = guidedDiagnosticEngine,
            virtualDynoRepository = virtualDynoRepository,
            fuelFillupRepository = fuelFillupRepository,
            loadTripSamples = { id -> tripRepository?.getTripSamples(id).orEmpty() },
            emitNotice = { msg -> uiNoticeMessage.value = msg },
            openAiAdvisorScreen = {
                currentDestination.value = CarMindDestination.AI_ADVISOR
            }
        )
    }

    private val batch2BundleFlow: Flow<Batch2Bundle> = combine(
        sportModeFlow,
        warmUpBannerFlow,
        endOfTripPopupFlow,
        conditionalAlertEngine?.activeAlertBanner ?: flowOf(null),
        floatingHudOverlayManager?.isShowing ?: flowOf(false)
    ) { sport, warmUp, popup, condAlert, hudShowing ->
        Batch2Bundle(
            sportMode = sport,
            warmUpBanner = warmUp,
            endOfTripPopup = popup,
            activeConditionalAlert = condAlert,
            isFloatingHudShowing = hudShowing
        )
    }

    private val tripsAndAiFlow: Flow<TripsAiPhase5Bundle> = combine(
        tripsUiStateFlow,
        aiUiStateFlow,
        vehicleMaintenanceFlow,
        inAppUpdateManager?.state ?: flowOf(OtaUpdateState.Idle)
    ) { tripsUi, aiUi, vmBundle, otaState ->
        TripsAiPhase5Bundle(
            tripsUi = tripsUi,
            aiUi = aiUi,
            vehicleMaintenance = vmBundle,
            otaUpdateState = otaState
        )
    }

    val uiState: StateFlow<CarMindUiState> = combine(
        combine(
            preferencesFlow,
            dashboardConfigFlow,
            statsResetTrigger,
            batch2BundleFlow,
            batch3Coordinator.state
        ) { prefs, dash, resetTick, b2, b3 ->
            RootConfigBundle(prefs, dash, resetTick, b2, b3)
        },
        engineBundleFlow,
        uiControlBundleFlow,
        phase2BundleFlow,
        tripsAndAiFlow
    ) { rootCfg, engine, controls, phase2, (tripsUi, aiUi, vmBundle, otaUpdateState) ->
        val prefs = rootCfg.prefs
        val dashConfig = rootCfg.dashConfig
        val b2 = rootCfg.batch2
        val isConnected = engine.connectionState is ObdConnectionState.Connected
        val isStandby = engine.connectionState is ObdConnectionState.AdapterStandbyIgnitionOff
        val knownForVehicle = prefs.knownSupportedSensorsByVehicle[vmBundle.activeVehicle.id].orEmpty()
        val effectiveUnsupported = if (isStandby) {
            emptySet()
        } else {
            engine.unsupportedSensorIds - knownForVehicle
        }
        val baseDerived = TelemetryAnalytics.compute(
            telemetry = engine.telemetry,
            preferences = prefs,
            isConnected = isConnected
        )

        val sessionSummary = updateSessionSummary(
            telemetry = engine.telemetry,
            derived = baseDerived,
            preferences = prefs,
            isConnected = isConnected,
            liveTrip = tripsUi.liveTripState
        )

        val derived = baseDerived.copy(
            tripAvgFuelEconomyKmPerL = sessionSummary.avgFuelEconomyKmPerL
        )

        recordEmergencyTelemetryPoint(
            telemetry = engine.telemetry,
            derived = derived,
            isConnected = isConnected
        )

        val (historySnapshot, rawHistorySnapshot) = updateSensorHistory(
            telemetry = engine.telemetry,
            derived = derived,
            preferences = prefs,
            isConnected = isConnected
        )

        val chartSeries = updateAndBuildChartSeries(
            telemetry = engine.telemetry,
            derived = derived,
            preferences = prefs,
            isConnected = isConnected,
            chartControls = phase2.chartControls
        )

        val statsSnapshot = updateWidgetStatsAndCheckAlerts(
            dashConfig = dashConfig,
            telemetry = engine.telemetry,
            derived = derived,
            isConnected = isConnected,
            unsupportedSensorIds = effectiveUnsupported,
            suppressAudio = controls.isAlertsMuted ||
                isEditingUiOpen.value ||
                controls.destination == CarMindDestination.SETTINGS,
            isSportModeActive = b2.sportMode.isActive
        )

        val shiftLightState = computeShiftLightState(
            prefs = prefs,
            telemetry = engine.telemetry,
            isConnected = isConnected,
            destination = controls.destination,
            isSportModeActive = b2.sportMode.isActive
        )

        val monitorSensors = SensorCatalog.buildMonitorList(
            telemetry = engine.telemetry,
            derived = derived,
            preferences = prefs,
            isConnected = isConnected,
            historyBySensor = historySnapshot,
            query = controls.monitorQuery,
            selectedCategory = controls.monitorCategory,
            unsupportedSensorIds = effectiveUnsupported,
            sortSupportedFirst = controls.monitorSortSupportedFirst
        )

        val vehiclePerfRecords = phase2.performanceRecords.filter { it.vehicleId == vmBundle.activeVehicle.id }
        val bestByTestKey = vehiclePerfRecords
            .filter { it.testKey != PerformanceTestMode.COMPREHENSIVE_0_200.id }
            .groupBy { it.testKey }
            .mapValues { (_, list) -> list.minBy { it.elapsedSeconds } }

        val bestSplitsByKey = computeBestSplitsByKey(vehiclePerfRecords)

        CarMindUiState(
            currentDestination = controls.destination,
            selectedTripsFuelTab = controls.tripsFuelTab,
            selectedDiagnosticsTab = controls.diagnosticsTab,
            preferences = prefs,
            vehicles = vmBundle.vehicles,
            activeVehicle = vmBundle.activeVehicle,
            maintenanceState = vmBundle.maintenanceState,
            connectionState = engine.connectionState,
            telemetry = engine.telemetry,
            derived = derived,
            sessionSummary = sessionSummary,
            discoveredDevices = engine.discoveredDevices,
            isDiscovering = engine.isDiscovering,
            unsupportedSensorIds = effectiveUnsupported,
            connectionLogs = engine.connectionLogs,
            monitorSortSupportedFirst = controls.monitorSortSupportedFirst,
            detectedNewVinPrompt = controls.detectedNewVinPrompt,
            monitorQuery = controls.monitorQuery,
            monitorCategory = controls.monitorCategory,
            monitorSensors = monitorSensors,
            dashboardConfig = dashConfig,
            widgetStats = statsSnapshot,
            sensorRawHistory = rawHistorySnapshot,
            chartsState = LiveChartsUiState(
                selectedSensorIds = phase2.chartControls.selectedSensorIds,
                displayMode = phase2.chartControls.displayMode,
                timeWindow = phase2.chartControls.timeWindow,
                isPaused = phase2.chartControls.isPaused,
                series = chartSeries
            ),
            dtcState = phase2.dtcState,
            performanceState = phase2.performanceState.copy(
                latestResult = phase2.performanceState.latestResult?.takeIf { it.vehicleId == vmBundle.activeVehicle.id },
                records = vehiclePerfRecords,
                bestByTestKey = bestByTestKey,
                bestSplitsByKey = bestSplitsByKey
            ),
            tripsState = tripsUi,
            aiState = aiUi,
            uiNoticeMessage = controls.uiNotice,
            permissionMissingForBluetooth = controls.permissionMissing,
            isFullscreenMode = controls.isFullscreenMode,
            isAlertsMuted = controls.isAlertsMuted,
            sportMode = b2.sportMode,
            warmUpBanner = b2.warmUpBanner,
            endOfTripPopup = b2.endOfTripPopup,
            shiftLight = shiftLightState,
            activeConditionalAlert = b2.activeConditionalAlert,
            isFloatingHudShowing = b2.isFloatingHudShowing,
            otaUpdateState = otaUpdateState,
            batch3 = rootCfg.batch3,
            canUndoGlobalStyle = controls.canUndoGlobalStyle
        )
    }
        .flowOn(dispatcherProvider.default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = CarMindUiState()
        )

    init {
        observeBluetoothConnectionMode()
        observeConnectedBluetoothDevice()
        observePollingConfig()
        observeConnectionForSilentDtc()
        observePerformanceTelemetry()
        observeTripRecorderEvents()
        observeAiSyncEvents()
        observeBatch2Lifecycle()
        observeEndOfTripPopup()
        observeAutoLaunchOnConnect()
        observeKnownSupportedSensorsPersistence()
        if (autoStartMockOnInit) {
            startInitialMockSessionIfConfigured()
        }
    }

    private fun observeAiSyncEvents() {
        val events = aiSyncManager?.syncEvents ?: return
        viewModelScope.launch {
            events.collect { msg ->
                uiNoticeMessage.value = msg
            }
        }
    }

    private fun observeTripRecorderEvents() {
        tripRecorderManager?.start()
        val events = tripRecorderManager?.tripEvents ?: return
        viewModelScope.launch {
            events.collect { msg ->
                uiNoticeMessage.value = msg
            }
        }
    }

    private fun observePollingConfig() {
        viewModelScope.launch {
            val monitorFilterFlow = combine(monitorQuery, monitorCategory) { q, c -> q to c }
            val chartAndPerfFlow = combine(
                chartSelectedSensorIds,
                combine(
                    performanceStateFlow.map { it.phase }.distinctUntilChanged(),
                    batch3Coordinator.isDynoRecordingFlow
                ) { p, d -> p to d },
                sportModeFlow.map { it.isActive }.distinctUntilChanged()
            ) { chartIds, (perfPhase, isDynoRec), isSportActive ->
                Triple(chartIds, perfPhase to isDynoRec, isSportActive)
            }

            combine(
                preferencesFlow,
                dashboardConfigFlow,
                combine(currentDestination, selectedDiagnosticsTab) { d, tab -> d to tab },
                monitorFilterFlow,
                chartAndPerfFlow
            ) { prefs, dashConfig, (dest, diagTab), (query, category), (chartIds, perfAndDyno, isSportActive) ->
                val (perfPhase, isVirtualDyno) = perfAndDyno
                val isTurboPerformance = perfPhase == PerformancePhase.WAITING_PRECONDITION ||
                    perfPhase == PerformancePhase.ARMED ||
                    perfPhase == PerformancePhase.RUNNING
                val isChartsScreen = dest == CarMindDestination.DIAGNOSTICS && diagTab == DiagnosticsTab.CHARTS
                val isMonitorScreen = dest == CarMindDestination.DIAGNOSTICS && diagTab == DiagnosticsTab.MONITOR
                val isGuidedLabScreen = dest == CarMindDestination.DIAGNOSTICS && diagTab == DiagnosticsTab.GUIDED_LAB
                val isCustomPidsScreen = dest == CarMindDestination.DIAGNOSTICS && diagTab == DiagnosticsTab.CUSTOM_PIDS
                val isChartsFast = !isTurboPerformance && !isVirtualDyno && !isSportActive &&
                    (isChartsScreen || isGuidedLabScreen)

                val activeIds: Set<String> = when {
                    isTurboPerformance -> setOf(SensorCatalog.ID_SPEED, SensorCatalog.ID_RPM)
                    isVirtualDyno -> setOf(SensorCatalog.ID_SPEED, SensorCatalog.ID_RPM, SensorCatalog.ID_MAF)
                    isSportActive -> setOf(
                        SensorCatalog.ID_RPM,
                        SensorCatalog.ID_SPEED,
                        SensorCatalog.ID_TPS,
                        SensorCatalog.ID_ENGINE_LOAD,
                        SensorCatalog.ID_ESTIMATED_POWER,
                        SensorCatalog.ID_COOLANT
                    )
                    isGuidedLabScreen -> setOf(
                        SensorCatalog.ID_RPM,
                        SensorCatalog.ID_SPEED,
                        SensorCatalog.ID_COOLANT,
                        SensorCatalog.ID_BATTERY,
                        SensorCatalog.ID_CONTROL_MODULE_VOLTAGE,
                        SensorCatalog.ID_O2_B1S1,
                        SensorCatalog.ID_O2_B1S2,
                        SensorCatalog.ID_CATALYST_TEMP,
                        SensorCatalog.ID_STFT,
                        SensorCatalog.ID_LTFT,
                        SensorCatalog.ID_MAF,
                        SensorCatalog.ID_INTAKE_AIR_TEMP,
                        SensorCatalog.ID_TPS
                    )
                    isCustomPidsScreen -> setOf(SensorCatalog.ID_RPM, SensorCatalog.ID_COOLANT) +
                        batch3Coordinator.state.value.customPids.pids
                            .asSequence()
                            .filter { it.enabled }
                            .map { it.sensorId }
                            .toSet()
                    isChartsScreen -> chartIds.toSet()
                    dest == CarMindDestination.DASHBOARD -> {
                        val activePage = dashConfig.pages.firstOrNull { it.id == dashConfig.activePageId }
                            ?: dashConfig.pages.firstOrNull()
                        activePage?.widgets
                            ?.asSequence()
                            ?.filter { it.style.displayStyle != WidgetDisplayStyle.EMPTY_SPACE }
                            ?.map { it.sensorId }
                            ?.toSet()
                            .orEmpty()
                    }
                    isMonitorScreen -> {
                        val trimmed = query.trim().lowercase()
                        val pinned = prefs.pinnedSensorIds
                        SensorCatalog.allSensorMetadata
                            .asSequence()
                            .filter { meta ->
                                val catOk = when (category) {
                                    SensorCategory.ALL -> true
                                    SensorCategory.PINNED -> meta.id in pinned
                                    else -> meta.category == category
                                }
                                val queryOk = trimmed.isEmpty() ||
                                    meta.titleArabic.lowercase().contains(trimmed) ||
                                    meta.codeLabel.lowercase().contains(trimmed) ||
                                    meta.pidTag.lowercase().contains(trimmed) ||
                                    meta.defaultUnit.lowercase().contains(trimmed)
                                catOk && queryOk
                            }
                            .map { it.id }
                            .toSet()
                    }
                    else -> {
                        setOf(
                            SensorCatalog.ID_RPM,
                            SensorCatalog.ID_SPEED,
                            SensorCatalog.ID_COOLANT,
                            SensorCatalog.ID_MAF,
                            SensorCatalog.ID_BATTERY,
                            SensorCatalog.ID_STFT,
                            SensorCatalog.ID_LTFT,
                            SensorCatalog.ID_ENGINE_LOAD,
                            SensorCatalog.ID_INTAKE_AIR_TEMP
                        )
                    }
                }
                val mergedActiveIds = if (!isTurboPerformance && prefs.floatingHudEnabled) {
                    activeIds + prefs.floatingHudSensorIds
                } else {
                    activeIds
                }
                Triple(
                    prefs.engineMode,
                    if (isSportActive || isVirtualDyno) minOf(prefs.pollingIntervalMs, 50L) else prefs.pollingIntervalMs,
                    listOf(mergedActiveIds, isChartsFast, isTurboPerformance, isSportActive, isVirtualDyno)
                )
            }
                .distinctUntilChanged()
                .collect { (mode, intervalMs, configFlags) ->
                    @Suppress("UNCHECKED_CAST")
                    val activeIds = configFlags[0] as Set<String>
                    val isChartsFast = configFlags[1] as Boolean
                    val isTurboPerformance = configFlags[2] as Boolean
                    val isSportActive = configFlags[3] as Boolean
                    val isVirtualDyno = configFlags[4] as Boolean
                    val engine = engineProvider(mode)
                    engine.setHighSpeedPerformanceMode(isTurboPerformance)
                    engine.setSportPollingMode(isSportActive)
                    engine.updatePollingConfig(
                        activeSensorIds = activeIds,
                        pollingIntervalMs = intervalMs,
                        pollAllActiveFast = isChartsFast || isVirtualDyno
                    )
                }
        }
    }

    fun onAction(action: CarMindAction) {
        when (action) {
            is CarMindAction.SelectDestination -> {
                currentDestination.value = action.destination
            }
            is CarMindAction.SelectTripsFuelTab -> {
                selectedTripsFuelTab.value = action.tab
                if (action.navigateToHub) {
                    currentDestination.value = CarMindDestination.TRIPS_FUEL
                }
            }
            is CarMindAction.SelectDiagnosticsTab -> {
                selectedDiagnosticsTab.value = action.tab
                if (action.navigateToHub) {
                    currentDestination.value = CarMindDestination.DIAGNOSTICS
                }
            }
            is CarMindAction.OpenChartForSensor -> {
                val cur = chartSelectedSensorIds.value.toMutableList()
                if (action.sensorId !in cur) {
                    if (cur.size >= MAX_CHART_SENSORS) {
                        cur.removeAt(cur.lastIndex)
                    }
                    cur.add(0, action.sensorId)
                    chartSelectedSensorIds.value = cur
                }
                selectedDiagnosticsTab.value = DiagnosticsTab.CHARTS
                currentDestination.value = CarMindDestination.DIAGNOSTICS
            }
            CarMindAction.OpenDashboardWithHud -> {
                updateDashboardConfig { config ->
                    if (config.globalSettings.hudModeEnabled) {
                        config
                    } else {
                        config.copy(
                            globalSettings = config.globalSettings.copy(hudModeEnabled = true)
                        )
                    }
                }
                currentDestination.value = CarMindDestination.DASHBOARD
            }
            is CarMindAction.ShowNotice -> {
                uiNoticeMessage.value = action.message
            }

            CarMindAction.StartBluetoothScan -> startBluetoothScan()
            CarMindAction.StopBluetoothScan -> stopBluetoothScan()
            is CarMindAction.ConnectDevice -> connectToDevice(action.address)
            is CarMindAction.PairDevice -> pairBluetoothDevice(action.address)
            is CarMindAction.SelectBluetoothConnectionMode -> {
                viewModelScope.launch {
                    userPreferencesRepository.setBluetoothConnectionMode(action.mode)
                    engineProvider(ObdEngineMode.BLUETOOTH).setBluetoothConnectionMode(action.mode)
                }
            }
            CarMindAction.Disconnect -> disconnectActiveEngine()
            CarMindAction.ActivateMockModeAndConnect -> activateMockModeAndConnect()
            is CarMindAction.SetEngineMode -> switchEngineMode(action.mode)
            is CarMindAction.BluetoothPermissionStateChanged -> {
                permissionMissing.value = !action.allGranted
            }
            CarMindAction.ReportMissingBluetoothPermission -> {
                permissionMissing.value = true
                uiNoticeMessage.value = "يرجى منح صلاحيات البلوتوث للبحث عن المحول والاتصال به."
            }

            is CarMindAction.UpdateMonitorQuery -> {
                monitorQuery.value = action.query
            }
            is CarMindAction.SelectMonitorCategory -> {
                monitorCategory.value = action.category
            }
            is CarMindAction.TogglePinSensor -> {
                viewModelScope.launch {
                    userPreferencesRepository.togglePinnedSensor(action.sensorId)
                }
            }
            CarMindAction.ToggleMonitorSortSupportedFirst -> {
                monitorSortSupportedFirst.value = !monitorSortSupportedFirst.value
            }

            // Live Multi-Sensor Charts actions
            is CarMindAction.SelectChartPreset -> {
                chartSelectedSensorIds.value = action.preset.sensorIds.take(MAX_CHART_SENSORS)
            }
            is CarMindAction.ToggleChartSensor -> toggleChartSensor(action.sensorId)
            is CarMindAction.SetChartDisplayMode -> {
                chartDisplayMode.value = action.mode
            }
            is CarMindAction.SetChartTimeWindow -> {
                chartTimeWindow.value = action.window
            }
            CarMindAction.ToggleChartPause -> toggleChartPause()
            CarMindAction.ClearChartHistory -> clearChartHistory()

            // DTC & Freeze Frame actions
            CarMindAction.ScanDtcs -> scanDtcs(manual = true)
            CarMindAction.RequestClearDtcsDialog -> {
                dtcUiStateFlow.value = dtcUiStateFlow.value.copy(showClearConfirmDialog = true)
            }
            CarMindAction.DismissClearDtcsDialog -> {
                dtcUiStateFlow.value = dtcUiStateFlow.value.copy(showClearConfirmDialog = false)
            }
            CarMindAction.ConfirmClearDtcs -> confirmClearDtcs()
            is CarMindAction.SelectDtcFilter -> {
                dtcUiStateFlow.value = dtcUiStateFlow.value.copy(selectedFilter = action.filter)
            }
            CarMindAction.SimulateSampleDtcs -> simulateSampleDtcs()

            // Acceleration & Braking Performance actions
            is CarMindAction.SelectPerformanceMode -> selectPerformanceMode(action.mode)
            is CarMindAction.UpdateCustomPerformanceRange -> updateCustomPerformanceRange(
                startSpeedKmh = action.startSpeedKmh,
                endSpeedKmh = action.endSpeedKmh
            )
            CarMindAction.StartPerformanceTest -> startPerformanceTest()
            CarMindAction.FinishComprehensiveRun -> finishComprehensiveRunManually()
            CarMindAction.CancelPerformanceTest -> cancelPerformanceTest()
            CarMindAction.SimulatePerformanceRun -> triggerSimulatedPerformanceRun()
            is CarMindAction.DeletePerformanceRecord -> deletePerformanceRecord(action.recordId)
            CarMindAction.ClearPerformanceRecords -> clearPerformanceRecords()

            is CarMindAction.UpdateVehicleName -> {
                viewModelScope.launch {
                    userPreferencesRepository.setVehicleName(action.name)
                    val p = preferencesFlow.value
                    vehicleRepository?.updateActiveVehicleSpecs(
                        engineDisplacementLiters = p.engineDisplacementLiters,
                        fuelPricePerLiter = p.fuelPricePerLiter,
                        coolantDangerTempC = p.coolantAlertThresholdC,
                        batteryDangerVoltage = p.batteryLowAlertThresholdV,
                        vehicleName = action.name
                    )
                }
            }
            is CarMindAction.UpdateGeminiApiKey -> {
                viewModelScope.launch {
                    userPreferencesRepository.setGeminiApiKey(action.apiKey)
                    uiNoticeMessage.value = if (action.apiKey.isBlank()) {
                        "تم مسح مفتاح Gemini API."
                    } else {
                        "تم حفظ مفتاح Gemini API محلياً."
                    }
                }
            }
            is CarMindAction.UpdateEngineDisplacement -> {
                viewModelScope.launch {
                    userPreferencesRepository.setEngineDisplacementLiters(action.liters)
                    val p = preferencesFlow.value
                    vehicleRepository?.updateActiveVehicleSpecs(
                        engineDisplacementLiters = action.liters,
                        fuelPricePerLiter = p.fuelPricePerLiter,
                        coolantDangerTempC = p.coolantAlertThresholdC,
                        batteryDangerVoltage = p.batteryLowAlertThresholdV
                    )
                }
            }
            is CarMindAction.UpdateFuelPrice -> {
                viewModelScope.launch {
                    userPreferencesRepository.setFuelPricePerLiter(action.pricePerLiter)
                    val p = preferencesFlow.value
                    vehicleRepository?.updateActiveVehicleSpecs(
                        engineDisplacementLiters = p.engineDisplacementLiters,
                        fuelPricePerLiter = action.pricePerLiter,
                        coolantDangerTempC = p.coolantAlertThresholdC,
                        batteryDangerVoltage = p.batteryLowAlertThresholdV
                    )
                }
            }
            is CarMindAction.UpdateMafCalculationMode -> {
                viewModelScope.launch {
                    userPreferencesRepository.setMafCalculationMode(action.mode)
                }
            }
            is CarMindAction.UpdateVolumetricEfficiency -> {
                viewModelScope.launch {
                    userPreferencesRepository.setMafVolumetricEfficiencyPercent(action.percent)
                }
            }
            is CarMindAction.UpdateMafCalibrationFactor -> {
                viewModelScope.launch {
                    userPreferencesRepository.setMafCalibrationFactor(action.factor)
                }
            }
            is CarMindAction.UpdateAutoReconnect -> {
                viewModelScope.launch {
                    userPreferencesRepository.setAutoReconnect(action.enabled)
                }
            }
            is CarMindAction.UpdatePollingInterval -> {
                viewModelScope.launch {
                    userPreferencesRepository.setPollingIntervalMs(action.intervalMs)
                }
            }

            // Phase 3: Home Customization, Trips, Auto-Start & Voice Alert actions
            is CarMindAction.SaveHomeCards -> {
                viewModelScope.launch {
                    userPreferencesRepository.saveHomeCards(action.cards)
                    uiNoticeMessage.value = "تم حفظ تخصيص الصفحة الرئيسية."
                }
            }
            CarMindAction.ResetHomeCardsToDefault -> {
                viewModelScope.launch {
                    userPreferencesRepository.saveHomeCards(HomeCardIds.defaultCards())
                    uiNoticeMessage.value = "تمت استعادة بطاقات الرئيسية الافتراضية."
                }
            }
            CarMindAction.FinishAndSaveCurrentTripNow -> {
                tripRecorderManager?.finishAndSaveCurrentTripNow()
            }
            is CarMindAction.SelectTripForDetail -> {
                selectTripForDetail(action.tripId)
            }
            is CarMindAction.DeleteTrip -> {
                deleteTripById(action.tripId)
            }
            CarMindAction.GenerateMockTrips -> {
                generateMockTrips()
            }
            is CarMindAction.UpdateAutoStartOnBoot -> {
                viewModelScope.launch {
                    userPreferencesRepository.setAutoStartOnBoot(action.enabled)
                }
            }
            is CarMindAction.UpdateTripResumeGraceMinutes -> {
                viewModelScope.launch {
                    userPreferencesRepository.setTripResumeGraceMinutes(action.minutes)
                }
            }
            is CarMindAction.UpdateVoiceAlertsEnabled -> {
                viewModelScope.launch {
                    userPreferencesRepository.setVoiceAlertsEnabled(action.enabled)
                }
            }
            is CarMindAction.UpdateCoolantAlertThreshold -> {
                viewModelScope.launch {
                    userPreferencesRepository.setCoolantAlertThresholdC(action.tempC)
                    val p = preferencesFlow.value
                    vehicleRepository?.updateActiveVehicleSpecs(
                        engineDisplacementLiters = p.engineDisplacementLiters,
                        fuelPricePerLiter = p.fuelPricePerLiter,
                        coolantDangerTempC = action.tempC,
                        batteryDangerVoltage = p.batteryLowAlertThresholdV
                    )
                }
            }
            is CarMindAction.UpdateBatteryLowAlertThreshold -> {
                viewModelScope.launch {
                    userPreferencesRepository.setBatteryLowAlertThresholdV(action.voltage)
                    val p = preferencesFlow.value
                    vehicleRepository?.updateActiveVehicleSpecs(
                        engineDisplacementLiters = p.engineDisplacementLiters,
                        fuelPricePerLiter = p.fuelPricePerLiter,
                        coolantDangerTempC = p.coolantAlertThresholdC,
                        batteryDangerVoltage = action.voltage
                    )
                }
            }
            is CarMindAction.UpdateOverspeedThreshold -> {
                viewModelScope.launch {
                    userPreferencesRepository.setOverspeedThresholdKmh(action.speedKmh)
                }
            }
            is CarMindAction.UpdateDfcoDetection -> {
                viewModelScope.launch {
                    userPreferencesRepository.setDfcoDetectionEnabled(action.enabled)
                }
            }
            is CarMindAction.UpdateGpsRouteRecording -> {
                viewModelScope.launch {
                    userPreferencesRepository.setGpsRouteRecordingEnabled(action.enabled)
                }
            }
            is CarMindAction.OpenTripMap -> {
                openTripMap(action.tripId)
            }
            CarMindAction.CloseTripMap -> {
                closeTripMap()
            }
            is CarMindAction.UpdateSpeedDistanceSource -> {
                viewModelScope.launch {
                    userPreferencesRepository.setSpeedDistanceSource(action.source)
                }
            }
            CarMindAction.PreviewCriticalVoiceAlert -> {
                val p = preferencesFlow.value
                criticalVoiceAlertManager?.previewCriticalAlert(
                    coolantThresholdC = p.coolantAlertThresholdC,
                    batteryThresholdV = p.batteryLowAlertThresholdV
                )
            }

            // Customizable Dashboard actions
            is CarMindAction.SelectDashboardPage -> selectDashboardPage(action.pageId)
            is CarMindAction.AddDashboardPage -> addDashboardPage(
                title = action.title,
                rows = action.rows,
                columns = action.columns,
                autoColumns = action.autoColumns,
                layoutStyle = action.layoutStyle,
                twinDialSwapped = action.twinDialSwapped
            )
            is CarMindAction.UpdateDashboardPage -> updateDashboardPage(
                pageId = action.pageId,
                title = action.title,
                rows = action.rows,
                columns = action.columns,
                autoColumns = action.autoColumns,
                layoutStyle = action.layoutStyle,
                twinDialSwapped = action.twinDialSwapped
            )
            is CarMindAction.SwapTwinDialPositions -> swapTwinDialPositions(action.pageId)
            is CarMindAction.ApplyWidgetQuickStyleToPage -> applyWidgetQuickStyleToPage(
                pageId = action.pageId,
                updatedWidget = action.updatedWidget
            )
            is CarMindAction.DeleteDashboardPage -> deleteDashboardPage(action.pageId)
            is CarMindAction.AddDashboardWidget -> addDashboardWidget(action.pageId, action.widget)
            is CarMindAction.UpdateDashboardWidget -> updateDashboardWidget(action.pageId, action.widget)
            is CarMindAction.DeleteDashboardWidget -> deleteDashboardWidget(action.pageId, action.widgetId)
            is CarMindAction.MoveDashboardWidget -> moveDashboardWidget(action.pageId, action.fromIndex, action.toIndex)
            is CarMindAction.SwapDashboardWidgets -> swapDashboardWidgets(action.pageId, action.firstIndex, action.secondIndex)
            is CarMindAction.ChangeWidgetSensor -> changeWidgetSensor(
                pageId = action.pageId,
                widgetId = action.widgetId,
                newSensorId = action.newSensorId,
                applySensorDefaults = action.applySensorDefaults
            )
            is CarMindAction.ChangeWidgetDisplayStyle -> changeWidgetDisplayStyle(
                pageId = action.pageId,
                widgetId = action.widgetId,
                displayStyle = action.displayStyle
            )
            is CarMindAction.CopyWidgetStyle -> copyWidgetStyle(
                sourcePageId = action.sourcePageId,
                sourceWidgetId = action.sourceWidgetId,
                targetPageId = action.targetPageId,
                targetWidgetId = action.targetWidgetId
            )
            is CarMindAction.CopyWidgetStyleByScope -> copyWidgetStyleByScope(
                sourcePageId = action.sourcePageId,
                sourceWidgetId = action.sourceWidgetId,
                scope = action.scope,
                includeDisplayStyle = action.includeDisplayStyle
            )
            is CarMindAction.ResetWidgetStats -> resetWidgetStats(action.widgetId)
            is CarMindAction.UpdateDashboardGlobalSettings -> updateDashboardGlobalSettings(action.settings)
            is CarMindAction.ApplyGlobalAppearance -> applyGlobalAppearance(
                accentColorHex = action.accentColorHex,
                titleSizeSp = action.titleSizeSp,
                valueSizeSp = action.valueSizeSp,
                unitSizeSp = action.unitSizeSp
            )
            CarMindAction.ToggleHudMode -> toggleHudMode()
            CarMindAction.ToggleFullscreenMode -> {
                isFullscreenMode.value = !isFullscreenMode.value
            }
            CarMindAction.ToggleAlertsMuted -> {
                val next = !isAlertsMuted.value
                isAlertsMuted.value = next
                criticalVoiceAlertManager?.setTemporarilyMuted(next)
                conditionalAlertEngine?.setAlertsMuted(next)
                uiNoticeMessage.value = if (next) {
                    "تم كتم أصوات التنبيه مؤقتاً."
                } else {
                    "تم تفعيل أصوات التنبيه."
                }
            }
            is CarMindAction.SetEditingUiOpen -> {
                isEditingUiOpen.value = action.isOpen
            }
            CarMindAction.ResetDashboardToDefaults -> resetDashboardToDefaults()
            is CarMindAction.PreviewAlertTone -> previewAlertTone(action.toneType)

            CarMindAction.DismissNotice -> {
                uiNoticeMessage.value = null
            }
            CarMindAction.DismissDtcAlertBanner -> {
                dtcUiStateFlow.value = dtcUiStateFlow.value.copy(isAlertBannerDismissed = true)
            }

            // Home customization & backup actions
            is CarMindAction.UpdateHomeGridColumns -> {
                viewModelScope.launch {
                    userPreferencesRepository.setHomeGridColumns(action.columns)
                }
            }
            is CarMindAction.UpdateHomeCardCompact -> {
                viewModelScope.launch {
                    userPreferencesRepository.setHomeCardCompact(action.compact)
                }
            }
            is CarMindAction.UpdateShowHomeSummaryCard -> {
                viewModelScope.launch {
                    userPreferencesRepository.setShowHomeSummaryCard(action.show)
                }
            }
            is CarMindAction.SaveHomeSummaryMetrics -> {
                viewModelScope.launch {
                    userPreferencesRepository.setHomeSummaryMetrics(action.metricIds)
                    uiNoticeMessage.value = "تم تحديث بطاقات الملخص العلوية."
                }
            }
            is CarMindAction.UpdateCurrentDashboardPageColumns -> {
                updateDashboardConfig { cfg ->
                    val targetPageId = cfg.activePageId
                    val safeCols = action.columns.coerceIn(1, 6)
                    cfg.copy(
                        pages = cfg.pages.map { p ->
                            if (p.id == targetPageId) p.copy(columns = safeCols, autoColumns = false) else p
                        }
                    )
                }
            }
            is CarMindAction.LinkDetectedVinToActiveVehicle -> linkDetectedVinToActiveVehicle(action.vin)
            CarMindAction.DismissVinPrompt -> {
                detectedNewVinPrompt.value = null
            }
            CarMindAction.DeleteSimulatedTrips -> deleteSimulatedTrips()
            is CarMindAction.ImportBackupJson -> importBackupJson(action.rawJson)

            // Phase 4: Gemini AI, Sync & Emergency Voice Capture actions
            is CarMindAction.UpdateGeminiFastModel -> {
                viewModelScope.launch {
                    userPreferencesRepository.setGeminiFastModel(action.modelId)
                }
            }
            is CarMindAction.UpdateGeminiDeepModel -> {
                viewModelScope.launch {
                    userPreferencesRepository.setGeminiDeepModel(action.modelId)
                }
            }
            is CarMindAction.UpdateAiAutoSyncEnabled -> {
                viewModelScope.launch {
                    userPreferencesRepository.setAiAutoSyncEnabled(action.enabled)
                    if (action.enabled) {
                        aiSyncManager?.triggerAutoSyncIfEligible()
                    }
                }
            }
            CarMindAction.FetchGeminiModels -> fetchGeminiModels()
            CarMindAction.TestGeminiConnection -> testGeminiConnection()
            is CarMindAction.AnalyzeTripWithAi -> analyzeTripWithAi(action.tripId)
            is CarMindAction.GenerateComprehensiveAiReport -> generateComprehensiveAiReport(action.tripCount)
            is CarMindAction.DeleteAiReport -> deleteAiReport(action.reportId)
            CarMindAction.DeleteAllAiReports -> deleteAllAiReports()
            is CarMindAction.DeleteEmergencyCapture -> deleteEmergencyCapture(action.captureId)
            is CarMindAction.SelectAiReportForDetail -> {
                aiTransientFlow.value = aiTransientFlow.value.copy(selectedReportForDetail = action.report)
            }
            CarMindAction.SyncPendingAiNow -> {
                viewModelScope.launch {
                    aiSyncManager?.syncPendingNow()
                }
            }
            CarMindAction.OpenEmergencyCaptureModal -> openEmergencyCaptureModal()
            CarMindAction.TriggerInstantEmergencyCheckNoVoice -> triggerInstantEmergencyCheckNoVoice()
            CarMindAction.CloseEmergencyCaptureModal -> closeEmergencyCaptureModal()
            is CarMindAction.UpdateEmergencyDraftNote -> {
                val draft = aiTransientFlow.value.emergencyDraft
                if (draft != null) {
                    aiTransientFlow.value = aiTransientFlow.value.copy(
                        emergencyDraft = draft.copy(userNote = action.note)
                    )
                }
            }
            CarMindAction.StartEmergencyVoiceRecording -> {
                viewModelScope.launch {
                    val res = emergencyCaptureManager?.startRecording()
                    res?.exceptionOrNull()?.let { err ->
                        uiNoticeMessage.value = err.message ?: "تعذّر بدء التسجيل الصوتي."
                    }
                }
            }
            CarMindAction.StopEmergencyVoiceRecording -> {
                viewModelScope.launch {
                    emergencyCaptureManager?.stopRecording()
                }
            }
            CarMindAction.DiscardEmergencyVoiceRecording -> {
                viewModelScope.launch {
                    emergencyCaptureManager?.discardCurrentRecording()
                }
            }
            CarMindAction.SubmitEmergencyCapture -> submitEmergencyCapture()

            // Phase 5: Multi-Vehicle Profiles & Maintenance Actions
            is CarMindAction.SelectActiveVehicle -> selectActiveVehicle(action.vehicleId)
            is CarMindAction.SaveVehicleProfile -> saveVehicleProfile(action.profile)
            is CarMindAction.DeleteVehicleProfile -> deleteVehicleProfile(action.vehicleId)
            is CarMindAction.UpdateVehicleOdometer -> updateVehicleOdometer(action.odometerKm)
            is CarMindAction.SaveMaintenanceReminder -> saveMaintenanceReminder(action.reminder)
            is CarMindAction.DeleteMaintenanceReminder -> deleteMaintenanceReminder(action.reminderId)
            is CarMindAction.MarkMaintenanceServiced -> markMaintenanceServiced(action)
            is CarMindAction.SaveMaintenanceLog -> saveMaintenanceLog(action.log)
            is CarMindAction.DeleteMaintenanceLog -> deleteMaintenanceLog(action.logId)

            // Batch 2 Actions
            is CarMindAction.UpdateThemeAccentColorHex -> {
                viewModelScope.launch {
                    userPreferencesRepository.setThemeAccentColorHex(action.hex)
                }
            }
            is CarMindAction.SelectFullTheme -> {
                viewModelScope.launch {
                    actionMutex.withLock {
                        val prefs = preferencesFlow.value
                        val resolved = prefs.copy(
                            selectedThemeId = action.themeId,
                            sunlightBoostActive = false,
                            autoDayNightEnabled = false
                        ).resolvePalette(isSportMode = false)
                        userPreferencesRepository.setSelectedThemeId(action.themeId)
                        userPreferencesRepository.setSunlightBoostActive(false)
                        if (prefs.autoDayNightEnabled) {
                            userPreferencesRepository.setAutoDayNightEnabled(false)
                        }
                        userPreferencesRepository.setThemeAccentColorHex(
                            CarThemeCatalog.colorToHexRgb(resolved.primaryAccent)
                        )
                    }
                }
            }
            is CarMindAction.ApplyCustomThemeConfig -> {
                viewModelScope.launch {
                    actionMutex.withLock {
                        userPreferencesRepository.setCustomThemeConfig(action.config)
                        if (action.activate) {
                            userPreferencesRepository.setSelectedThemeId(CarThemeCatalog.THEME_CUSTOM)
                            userPreferencesRepository.setSunlightBoostActive(false)
                            if (preferencesFlow.value.autoDayNightEnabled) {
                                userPreferencesRepository.setAutoDayNightEnabled(false)
                            }
                            userPreferencesRepository.setThemeAccentColorHex(action.config.accentHex)
                        }
                    }
                }
            }
            is CarMindAction.SaveCustomTheme -> {
                val cleanName = action.name.trim().take(32)
                if (cleanName.isEmpty()) {
                    uiNoticeMessage.value = "يرجى كتابة اسم للثيم قبل الحفظ."
                } else {
                    viewModelScope.launch {
                        actionMutex.withLock {
                            val newId = "u_${System.currentTimeMillis()}_${java.util.UUID.randomUUID().toString().take(4)}"
                            val newTheme = SavedUserTheme(
                                id = newId,
                                name = cleanName,
                                config = action.config
                            )
                            val updated = listOf(newTheme) + preferencesFlow.value.savedCustomThemes
                            userPreferencesRepository.setCustomThemeConfig(action.config)
                            userPreferencesRepository.saveSavedCustomThemes(updated)
                            val fullId = "${CarThemeCatalog.SAVED_THEME_PREFIX}$newId"
                            userPreferencesRepository.setSelectedThemeId(fullId)
                            userPreferencesRepository.setSunlightBoostActive(false)
                            if (preferencesFlow.value.autoDayNightEnabled) {
                                userPreferencesRepository.setAutoDayNightEnabled(false)
                            }
                            userPreferencesRepository.setThemeAccentColorHex(action.config.accentHex)
                        }
                        uiNoticeMessage.value = "تم حفظ وتفعيل الثيم «$cleanName»."
                    }
                }
            }
            is CarMindAction.DeleteSavedCustomTheme -> {
                viewModelScope.launch {
                    actionMutex.withLock {
                        val prefs = preferencesFlow.value
                        val updated = prefs.savedCustomThemes.filterNot { it.id == action.themeId }
                        userPreferencesRepository.saveSavedCustomThemes(updated)
                        val removedFullId = "${CarThemeCatalog.SAVED_THEME_PREFIX}${action.themeId}"
                        if (prefs.selectedThemeId == removedFullId) {
                            userPreferencesRepository.setSelectedThemeId(CarThemeCatalog.DEFAULT_THEME_ID)
                        }
                        if (prefs.autoDayThemeId == removedFullId) {
                            userPreferencesRepository.setAutoDayThemeId(CarThemeCatalog.DEFAULT_DAY_THEME_ID)
                        }
                        if (prefs.autoNightThemeId == removedFullId) {
                            userPreferencesRepository.setAutoNightThemeId(CarThemeCatalog.DEFAULT_NIGHT_THEME_ID)
                        }
                    }
                    uiNoticeMessage.value = "تم حذف الثيم المحفوظ."
                }
            }
            is CarMindAction.UpdateAutoDayNight -> {
                viewModelScope.launch {
                    actionMutex.withLock {
                        userPreferencesRepository.setAutoDayNightEnabled(action.enabled)
                        userPreferencesRepository.setAutoDayThemeId(action.dayThemeId)
                        userPreferencesRepository.setAutoNightThemeId(action.nightThemeId)
                        if (action.enabled) {
                            userPreferencesRepository.setSunlightBoostActive(false)
                        }
                    }
                }
            }
            CarMindAction.ToggleSunlightBoost -> {
                viewModelScope.launch {
                    val next = !preferencesFlow.value.sunlightBoostActive
                    userPreferencesRepository.setSunlightBoostActive(next)
                    uiNoticeMessage.value = if (next) {
                        "تم تفعيل وضع الشمس الحارقة لأقصى وضوح نهاري."
                    } else {
                        "تمت استعادة الثيم السابق."
                    }
                }
            }
            is CarMindAction.UpdateCarDisplayScale -> {
                viewModelScope.launch {
                    userPreferencesRepository.setCarDisplayScale(action.scale)
                }
            }
            is CarMindAction.UpdateNavigationLayoutMode -> {
                viewModelScope.launch {
                    userPreferencesRepository.setNavigationLayoutMode(action.mode)
                }
            }
            is CarMindAction.UpdateHomeCardsStyle -> {
                viewModelScope.launch {
                    userPreferencesRepository.setHomeCardsStyle(action.style)
                }
            }
            is CarMindAction.UpdateSurfaceTexture -> {
                viewModelScope.launch {
                    userPreferencesRepository.setSurfaceTexture(action.texture)
                }
                updateDashboardConfig { config ->
                    config.copy(
                        globalSettings = config.globalSettings.copy(surfaceTexture = action.texture)
                    )
                }
            }
            is CarMindAction.UpdateThemeColorOverrides -> {
                viewModelScope.launch {
                    userPreferencesRepository.setThemeColorOverrides(
                        accentHex = action.accentHex,
                        needleHex = action.needleHex,
                        warningHex = action.warningHex,
                        dangerHex = action.dangerHex
                    )
                }
            }
            CarMindAction.ResetThemeColorOverrides -> {
                viewModelScope.launch {
                    userPreferencesRepository.setThemeColorOverrides(
                        accentHex = null,
                        needleHex = null,
                        warningHex = null,
                        dangerHex = null
                    )
                }
                uiNoticeMessage.value = "تمت استعادة ألوان الثيم الافتراضية."
            }
            is CarMindAction.AddDashboardPageFromTemplate -> addDashboardPageFromTemplate(action.templateId)

            CarMindAction.ToggleSportMode -> toggleSportMode()
            CarMindAction.ResetSportModePeaks -> {
                sportModeFlow.value = sportModeFlow.value.copy(
                    peakRpm = 0,
                    peakSpeedKmh = 0,
                    peakPowerHp = 0f
                )
            }

            is CarMindAction.UpdateShiftLightWarningRpm -> {
                viewModelScope.launch { userPreferencesRepository.setShiftLightWarningRpm(action.rpm) }
            }
            is CarMindAction.UpdateShiftLightRedlineRpm -> {
                viewModelScope.launch { userPreferencesRepository.setShiftLightRedlineRpm(action.rpm) }
            }
            is CarMindAction.UpdateShiftLightActivationMode -> {
                viewModelScope.launch { userPreferencesRepository.setShiftLightActivationMode(action.mode) }
            }
            is CarMindAction.UpdateShiftLightDisplayStyle -> {
                viewModelScope.launch { userPreferencesRepository.setShiftLightDisplayStyle(action.style) }
            }
            is CarMindAction.UpdateShiftLightFlashColor -> {
                viewModelScope.launch { userPreferencesRepository.setShiftLightFlashColor(action.color) }
            }
            is CarMindAction.UpdateShiftLightAudioEnabled -> {
                viewModelScope.launch { userPreferencesRepository.setShiftLightAudioEnabled(action.enabled) }
            }

            is CarMindAction.SetFloatingHudEnabled -> {
                viewModelScope.launch {
                    userPreferencesRepository.setFloatingHudEnabled(action.enabled)
                }
            }
            is CarMindAction.UpdateFloatingHudAutoOnDangerOnly -> {
                viewModelScope.launch {
                    userPreferencesRepository.setFloatingHudAutoOnDangerOnly(action.enabled)
                }
            }
            is CarMindAction.UpdateLiteGraphicsMode -> {
                viewModelScope.launch {
                    userPreferencesRepository.setLiteGraphicsMode(action.enabled)
                }
            }
            is CarMindAction.UpdateFloatingHudSensors -> {
                viewModelScope.launch { userPreferencesRepository.setFloatingHudSensorIds(action.sensorIds) }
            }
            is CarMindAction.UpdateFloatingHudSize -> {
                viewModelScope.launch { userPreferencesRepository.setFloatingHudSize(action.size) }
            }
            is CarMindAction.UpdateFloatingHudOpacity -> {
                viewModelScope.launch { userPreferencesRepository.setFloatingHudOpacityPercent(action.percent) }
            }
            is CarMindAction.UpdateFloatingHudLayout -> {
                viewModelScope.launch { userPreferencesRepository.setFloatingHudLayout(action.layout) }
            }
            is CarMindAction.UpdateFloatingHudPositionLocked -> {
                viewModelScope.launch { userPreferencesRepository.setFloatingHudPositionLocked(action.locked) }
            }
            CarMindAction.ResetFloatingHudPosition -> {
                viewModelScope.launch {
                    userPreferencesRepository.setFloatingHudPosition(
                        CarMindPreferences.DEFAULT_FLOATING_HUD_POS_X,
                        CarMindPreferences.DEFAULT_FLOATING_HUD_POS_Y
                    )
                    uiNoticeMessage.value = "تمت إعادة موضع النافذة العائمة للافتراضي."
                }
            }

            is CarMindAction.UpdateAutoLaunchTarget -> {
                viewModelScope.launch { userPreferencesRepository.setAutoLaunchTarget(action.target) }
            }
            is CarMindAction.UpdateAutoLaunchOnEngineStart -> {
                viewModelScope.launch { userPreferencesRepository.setAutoLaunchOnEngineStart(action.enabled) }
            }
            is CarMindAction.UpdateAppFontStyle -> {
                viewModelScope.launch { userPreferencesRepository.setAppFontStyle(action.style) }
            }
            is CarMindAction.ApplyGlobalStyleBatch -> applyGlobalStyleBatch(action.request)
            CarMindAction.UndoGlobalStyleBatch -> undoGlobalStyleBatch()
            is CarMindAction.ApplyWidgetFormatPainter -> applyWidgetFormatPainter(action)
            is CarMindAction.DuplicateDashboardPage -> duplicateDashboardPage(action.pageId)
            is CarMindAction.SavePageAsCustomPreset -> savePageAsCustomPreset(action.pageId, action.presetName)
            is CarMindAction.ApplyCustomDashboardPreset -> applyCustomDashboardPreset(action.presetId)
            is CarMindAction.RenameCustomDashboardPreset -> renameCustomDashboardPreset(action.presetId, action.newName)
            is CarMindAction.DeleteCustomDashboardPreset -> deleteCustomDashboardPreset(action.presetId)
            is CarMindAction.ImportThemeStylePackage -> importThemeStylePackage(
                rawPayload = action.rawPayload,
                importPage = action.importPage,
                importThemeAndGlobal = action.importThemeAndGlobal
            )

            is CarMindAction.UpdateWarmUpBannerEnabled -> {
                viewModelScope.launch { userPreferencesRepository.setWarmUpBannerEnabled(action.enabled) }
            }
            is CarMindAction.UpdateWarmUpTargetTempC -> {
                viewModelScope.launch { userPreferencesRepository.setWarmUpTargetTempC(action.tempC) }
            }
            is CarMindAction.UpdateEndOfTripPopupEnabled -> {
                viewModelScope.launch { userPreferencesRepository.setEndOfTripPopupEnabled(action.enabled) }
            }
            CarMindAction.DismissEndOfTripPopup -> {
                endOfTripPopupJob?.cancel()
                endOfTripPopupFlow.value = null
            }
            CarMindAction.SaveAndCloseEndOfTripPopupNow -> {
                endOfTripPopupJob?.cancel()
                endOfTripPopupFlow.value = null
                tripRecorderManager?.finishAndSaveCurrentTripNow()
            }

            is CarMindAction.SaveConditionalAlertRule -> saveConditionalAlertRule(action.rule)
            is CarMindAction.ToggleConditionalAlertRule -> toggleConditionalAlertRule(action.ruleId, action.enabled)
            is CarMindAction.DeleteConditionalAlertRule -> deleteConditionalAlertRule(action.ruleId)
            CarMindAction.ResetBuiltInConditionalAlerts -> resetBuiltInConditionalAlerts()
            CarMindAction.DismissActiveConditionalAlert -> {
                conditionalAlertEngine?.dismissBanner()
            }

            is CarMindAction.UpdateOtaManifestUrl -> {
                viewModelScope.launch {
                    userPreferencesRepository.setUpdateManifestUrl(action.url)
                    uiNoticeMessage.value = "تم حفظ رابط التحديثات بنجاح."
                }
            }
            CarMindAction.CheckForAppUpdate -> {
                val mgr = inAppUpdateManager
                if (mgr == null) {
                    uiNoticeMessage.value = "مدير التحديثات غير متاح حالياً."
                } else {
                    mgr.checkForUpdate(preferencesFlow.value.updateManifestUrl)
                }
            }
            is CarMindAction.StartOtaDownload -> {
                inAppUpdateManager?.startDownload(action.release)
            }
            CarMindAction.CancelOtaOperation -> {
                inAppUpdateManager?.cancelActiveOperation()
            }
            CarMindAction.DismissOtaError -> {
                inAppUpdateManager?.dismissError()
            }

            // Batch 3 Actions
            is CarMindAction.SelectAiAdvisorTab,
            CarMindAction.StartNewAiChat,
            is CarMindAction.OpenAiChatSession,
            is CarMindAction.DiscussReportInAiChat,
            is CarMindAction.DiscussTripInAiChat,
            is CarMindAction.DiscussEmergencyInAiChat,
            is CarMindAction.SendAiChatMessage,
            is CarMindAction.DeleteAiChatSession,
            is CarMindAction.SelectGuidedTestType,
            is CarMindAction.StartGuidedTest,
            CarMindAction.CancelGuidedTest,
            is CarMindAction.DeleteGuidedTestResult,
            is CarMindAction.SaveCustomPid,
            is CarMindAction.ToggleCustomPidEnabled,
            is CarMindAction.DeleteCustomPid,
            is CarMindAction.TestCustomPid,
            CarMindAction.ClearCustomPidTestResult,
            is CarMindAction.AskGeminiForPidFormula,
            CarMindAction.ClearPidFormulaSuggestion,
            is CarMindAction.SendElmTerminalCommand,
            CarMindAction.ClearElmTerminalLog,
            is CarMindAction.SelectPerformanceHubTab,
            CarMindAction.StartVirtualDynoPull,
            is CarMindAction.StopAndSaveVirtualDynoPull,
            CarMindAction.CancelVirtualDynoPull,
            CarMindAction.SimulateMockDynoPull,
            is CarMindAction.SelectDynoCompareRuns,
            is CarMindAction.DeleteDynoRun,
            is CarMindAction.UpdateActiveVehicleWeight,
            is CarMindAction.UpdateActiveVehicleTankCapacity,
            is CarMindAction.LogFuelFillup,
            is CarMindAction.DeleteFuelFillup,
            is CarMindAction.ApplySuggestedFuelCalibration -> {
                batch3Coordinator.handleAction(action)
            }
        }
    }

    private fun startInitialMockSessionIfConfigured() {
        viewModelScope.launch {
            val initialPrefs = userPreferencesRepository.preferences.first()
            if (initialPrefs.engineMode == ObdEngineMode.MOCK && initialPrefs.autoReconnect) {
                actionMutex.withLock {
                    val mockEngine = engineProvider(ObdEngineMode.MOCK)
                    if (mockEngine.connectionState.value is ObdConnectionState.Disconnected) {
                        mockEngine.startDeviceDiscovery()
                        mockEngine.connect()
                    }
                }
            }
        }
    }

    private fun observeBluetoothConnectionMode() {
        viewModelScope.launch {
            preferencesFlow
                .map { it.bluetoothConnectionMode }
                .distinctUntilChanged()
                .collect { mode ->
                    engineProvider(ObdEngineMode.BLUETOOTH).setBluetoothConnectionMode(mode)
                }
        }
    }

    private fun observeConnectedBluetoothDevice() {
        viewModelScope.launch {
            engineProvider(ObdEngineMode.BLUETOOTH).connectionState.collect { state ->
                if (state is ObdConnectionState.Connected &&
                    preferencesFlow.value.engineMode == ObdEngineMode.BLUETOOTH
                ) {
                    userPreferencesRepository.setLastConnectedDevice(
                        address = state.device.address,
                        name = state.device.name
                    )
                }
            }
        }
    }

    private fun startBluetoothScan() {
        viewModelScope.launch {
            actionMutex.withLock {
                val prefs = userPreferencesRepository.preferences.first()
                if (prefs.engineMode != ObdEngineMode.BLUETOOTH) {
                    engineProvider(ObdEngineMode.MOCK).disconnect()
                    userPreferencesRepository.setEngineMode(ObdEngineMode.BLUETOOTH)
                }
                permissionMissing.value = false
                val engine = engineProvider(ObdEngineMode.BLUETOOTH)
                val result = engine.startDeviceDiscovery()
                result.exceptionOrNull()?.toObdErrorOrNull()?.let { err ->
                    uiNoticeMessage.value = ObdErrorArabicMapper.toArabicMessage(err)
                }
            }
        }
    }

    private fun stopBluetoothScan() {
        viewModelScope.launch {
            engineProvider(preferencesFlow.value.engineMode).stopDeviceDiscovery()
        }
    }

    private fun connectToDevice(address: String) {
        connectJob?.cancel()
        connectJob = viewModelScope.launch {
            val prefs = userPreferencesRepository.preferences.first()
            val engine = engineProvider(prefs.engineMode)
            engine.setBluetoothConnectionMode(prefs.bluetoothConnectionMode)
            val result = engine.connect(address)
            result.exceptionOrNull()?.toObdErrorOrNull()?.let { err ->
                uiNoticeMessage.value = ObdErrorArabicMapper.toArabicMessage(err)
            }
        }
    }

    private fun pairBluetoothDevice(address: String) {
        viewModelScope.launch {
            val prefs = userPreferencesRepository.preferences.first()
            val engine = engineProvider(ObdEngineMode.BLUETOOTH)
            engine.setBluetoothConnectionMode(prefs.bluetoothConnectionMode)
            val result = engine.pairDevice(address)
            result.fold(
                onSuccess = {
                    uiNoticeMessage.value = "تم إرسال طلب الإقران — أدخل الرمز 1234 أو 0000 إذا ظهر لك."
                },
                onFailure = { throwable ->
                    uiNoticeMessage.value = throwable.toObdErrorOrNull()
                        ?.let(ObdErrorArabicMapper::toArabicMessage)
                        ?: "تعذّر بدء الإقران اليدوي. يمكنك الاتصال مباشرة بدون إقران."
                }
            )
        }
    }

    private fun disconnectActiveEngine() {
        connectJob?.cancel()
        connectJob = null
        viewModelScope.launch {
            val activeMode = preferencesFlow.value.engineMode
            engineProvider(activeMode).disconnect()
        }
    }

    private fun activateMockModeAndConnect() {
        connectJob?.cancel()
        connectJob = null
        viewModelScope.launch {
            actionMutex.withLock {
                val bluetoothEngine = engineProvider(ObdEngineMode.BLUETOOTH)
                bluetoothEngine.stopDeviceDiscovery()
                bluetoothEngine.disconnect()

                val currentMode = userPreferencesRepository.preferences.first().engineMode
                if (currentMode != ObdEngineMode.MOCK) {
                    userPreferencesRepository.setEngineMode(ObdEngineMode.MOCK)
                }
                permissionMissing.value = false
                val mockEngine = engineProvider(ObdEngineMode.MOCK)
                mockEngine.startDeviceDiscovery()
                val result = mockEngine.connect()
                if (result.isSuccess) {
                    uiNoticeMessage.value = "تم تفعيل وضع المحاكاة (Mock Mode) وبدء البث التجريبي."
                } else {
                    result.exceptionOrNull()?.toObdErrorOrNull()?.let { err ->
                        uiNoticeMessage.value = ObdErrorArabicMapper.toArabicMessage(err)
                    }
                }
            }
        }
    }

    private fun switchEngineMode(newMode: ObdEngineMode) {
        connectJob?.cancel()
        connectJob = null
        viewModelScope.launch {
            actionMutex.withLock {
                val currentMode = userPreferencesRepository.preferences.first().engineMode
                if (currentMode == newMode) return@withLock

                val oldEngine = engineProvider(currentMode)
                oldEngine.stopDeviceDiscovery()
                oldEngine.disconnect()

                userPreferencesRepository.setEngineMode(newMode)
                if (newMode == ObdEngineMode.MOCK) {
                    permissionMissing.value = false
                    val mockEngine = engineProvider(ObdEngineMode.MOCK)
                    mockEngine.startDeviceDiscovery()
                    mockEngine.connect()
                }
            }
        }
    }

    private fun updateSensorHistory(
        telemetry: VehicleTelemetry,
        derived: DerivedTelemetryMetrics,
        preferences: CarMindPreferences,
        isConnected: Boolean
    ): Pair<Map<String, List<Float>>, Map<String, List<Float>>> = synchronized(historyLock) {
        if (!isConnected) {
            sensorHistoryBuffers.clear()
            sensorRawHistoryBuffers.clear()
            return emptyMap<String, List<Float>>() to emptyMap()
        }
        val normalizedValues = SensorCatalog.extractNormalizedValues(telemetry, derived, preferences)
        val normResult = HashMap<String, List<Float>>(normalizedValues.size)
        for ((id, value) in normalizedValues) {
            val deque = sensorHistoryBuffers.getOrPut(id) { ArrayDeque(MAX_HISTORY_POINTS) }
            if (deque.size >= MAX_HISTORY_POINTS) {
                deque.removeFirst()
            }
            deque.addLast(value)
            normResult[id] = deque.toList()
        }

        val rawValues = SensorCatalog.extractRawValues(telemetry, derived)
        val rawResult = HashMap<String, List<Float>>(rawValues.size)
        for ((id, value) in rawValues) {
            val deque = sensorRawHistoryBuffers.getOrPut(id) { ArrayDeque(MAX_RAW_HISTORY_POINTS) }
            if (deque.size >= MAX_RAW_HISTORY_POINTS) {
                deque.removeFirst()
            }
            deque.addLast(value)
            rawResult[id] = deque.toList()
        }
        normResult to rawResult
    }

    fun selectDashboardPage(pageId: String) {
        updateDashboardConfig { config ->
            if (config.pages.any { it.id == pageId }) {
                config.copy(activePageId = pageId)
            } else {
                config
            }
        }
    }

    fun addDashboardPage(
        title: String,
        rows: Int = 2,
        columns: Int = 3,
        autoColumns: Boolean = true,
        layoutStyle: DashboardLayoutStyle = DashboardLayoutStyle.CARPLAY_CARDS,
        twinDialSwapped: Boolean = false
    ) {
        val cleanTitle = title.trim().ifBlank { "صفحة جديدة" }
        val newPage = DashboardPage(
            id = "page_${System.currentTimeMillis()}",
            title = cleanTitle,
            rows = rows.coerceIn(1, 10),
            columns = columns.coerceIn(1, 6),
            autoColumns = autoColumns,
            layoutStyle = layoutStyle,
            twinDialSwapped = twinDialSwapped,
            widgets = emptyList()
        )
        updateDashboardConfig { config ->
            config.copy(
                activePageId = newPage.id,
                pages = config.pages + newPage
            )
        }
    }

    fun updateDashboardPage(
        pageId: String,
        title: String,
        rows: Int,
        columns: Int,
        autoColumns: Boolean = false,
        layoutStyle: DashboardLayoutStyle? = null,
        twinDialSwapped: Boolean? = null
    ) {
        val cleanTitle = title.trim().ifBlank { "صفحة مخصصة" }
        updateDashboardConfig { config ->
            val updatedPages = config.pages.map { page ->
                if (page.id == pageId) {
                    page.copy(
                        title = cleanTitle,
                        rows = rows.coerceIn(1, 10),
                        columns = columns.coerceIn(1, 6),
                        autoColumns = autoColumns,
                        layoutStyle = layoutStyle ?: page.layoutStyle,
                        twinDialSwapped = twinDialSwapped ?: page.twinDialSwapped
                    )
                } else {
                    page
                }
            }
            config.copy(pages = updatedPages)
        }
    }

    fun swapTwinDialPositions(pageId: String) {
        updateDashboardConfig { config ->
            val updatedPages = config.pages.map { page ->
                if (page.id == pageId) {
                    page.copy(twinDialSwapped = !page.twinDialSwapped)
                } else {
                    page
                }
            }
            config.copy(pages = updatedPages)
        }
    }

    fun applyWidgetQuickStyleToPage(
        pageId: String,
        updatedWidget: WidgetConfig
    ) {
        updateDashboardConfig { config ->
            val sourceStyle = updatedWidget.style
            val updatedPages = config.pages.map { page ->
                if (page.id != pageId) {
                    page
                } else {
                    page.copy(
                        widgets = page.widgets.map { target ->
                            when {
                                target.id == updatedWidget.id -> updatedWidget
                                target.style.displayStyle == WidgetDisplayStyle.EMPTY_SPACE -> target
                                else -> target.copy(
                                    style = sourceStyle.copy(
                                        orientation = target.style.orientation,
                                        minValue = target.style.minValue,
                                        maxValue = target.style.maxValue,
                                        scaleStep = target.style.scaleStep,
                                        useScaleX1000 = target.style.useScaleX1000,
                                        decimalPlaces = target.style.decimalPlaces,
                                        calibrationOffset = target.style.calibrationOffset,
                                        zonesEnabled = target.style.zonesEnabled,
                                        zones = target.style.zones
                                    )
                                )
                            }
                        }
                    )
                }
            }
            config.copy(pages = updatedPages)
        }
        uiNoticeMessage.value = "تم تطبيق هذا النمط على الصفحة كلها."
    }

    fun deleteDashboardPage(pageId: String) {
        updateDashboardConfig { config ->
            if (config.pages.size <= 1) return@updateDashboardConfig config
            val remaining = config.pages.filterNot { it.id == pageId }
            val nextActiveId = if (config.activePageId == pageId) {
                remaining.first().id
            } else {
                config.activePageId
            }
            config.copy(activePageId = nextActiveId, pages = remaining)
        }
    }

    fun addDashboardWidget(pageId: String, widget: WidgetConfig) {
        updateDashboardConfig { config ->
            val updatedPages = config.pages.map { page ->
                if (page.id == pageId) {
                    page.copy(widgets = page.widgets + widget)
                } else {
                    page
                }
            }
            config.copy(pages = updatedPages)
        }
    }

    fun updateDashboardWidget(pageId: String, widget: WidgetConfig) {
        var shouldResetStats = false
        updateDashboardConfig { config ->
            val updatedPages = config.pages.map { page ->
                if (page.id == pageId) {
                    page.copy(
                        widgets = page.widgets.map { existing ->
                            if (existing.id == widget.id) {
                                if (existing.sensorId != widget.sensorId ||
                                    existing.style.calibrationOffset != widget.style.calibrationOffset
                                ) {
                                    shouldResetStats = true
                                }
                                widget
                            } else {
                                existing
                            }
                        }
                    )
                } else {
                    page
                }
            }
            config.copy(pages = updatedPages)
        }
        if (shouldResetStats) {
            resetWidgetStats(widget.id)
        }
    }

    fun deleteDashboardWidget(pageId: String, widgetId: String) {
        updateDashboardConfig { config ->
            val updatedPages = config.pages.map { page ->
                if (page.id == pageId) {
                    page.copy(widgets = page.widgets.filterNot { it.id == widgetId })
                } else {
                    page
                }
            }
            config.copy(pages = updatedPages)
        }
        resetWidgetStats(widgetId)
    }

    fun moveDashboardWidget(pageId: String, fromIndex: Int, toIndex: Int) {
        updateDashboardConfig { config ->
            val updatedPages = config.pages.map { page ->
                if (page.id == pageId &&
                    fromIndex in page.widgets.indices &&
                    toIndex in page.widgets.indices &&
                    fromIndex != toIndex
                ) {
                    val mutable = page.widgets.toMutableList()
                    val moved = mutable.removeAt(fromIndex)
                    mutable.add(toIndex, moved)
                    page.copy(widgets = mutable)
                } else {
                    page
                }
            }
            config.copy(pages = updatedPages)
        }
    }

    fun swapDashboardWidgets(pageId: String, firstIndex: Int, secondIndex: Int) {
        updateDashboardConfig { config ->
            val updatedPages = config.pages.map { page ->
                if (page.id == pageId &&
                    firstIndex in page.widgets.indices &&
                    secondIndex in page.widgets.indices &&
                    firstIndex != secondIndex
                ) {
                    val mutable = page.widgets.toMutableList()
                    val first = mutable[firstIndex]
                    mutable[firstIndex] = mutable[secondIndex]
                    mutable[secondIndex] = first
                    page.copy(widgets = mutable)
                } else {
                    page
                }
            }
            config.copy(pages = updatedPages)
        }
    }

    fun changeWidgetSensor(
        pageId: String,
        widgetId: String,
        newSensorId: String,
        applySensorDefaults: Boolean = true
    ) {
        val meta = SensorCatalog.findMetadata(newSensorId) ?: return
        updateDashboardConfig { config ->
            val updatedPages = config.pages.map { page ->
                if (page.id != pageId) page
                else page.copy(
                    widgets = page.widgets.map { existing ->
                        if (existing.id != widgetId) existing
                        else {
                            val nextStyle = if (applySensorDefaults) {
                                existing.style.copy(
                                    decimalPlaces = meta.defaultDecimals,
                                    calibrationOffset = 0f,
                                    minValue = meta.defaultMin,
                                    maxValue = meta.defaultMax,
                                    scaleStep = meta.defaultScaleStep,
                                    zonesEnabled = meta.defaultZones.isNotEmpty(),
                                    zones = meta.defaultZones
                                )
                            } else {
                                existing.style
                            }
                            val nextAlert = if (applySensorDefaults) {
                                existing.alert.copy(
                                    upperThreshold = meta.defaultUpperAlert,
                                    lowerThreshold = meta.defaultLowerAlert
                                )
                            } else {
                                existing.alert
                            }
                            existing.copy(
                                sensorId = newSensorId,
                                customTitle = null,
                                customUnit = null,
                                style = nextStyle,
                                alert = nextAlert
                            )
                        }
                    }
                )
            }
            config.copy(pages = updatedPages)
        }
        resetWidgetStats(widgetId)
    }

    fun changeWidgetDisplayStyle(
        pageId: String,
        widgetId: String,
        displayStyle: WidgetDisplayStyle
    ) {
        updateDashboardConfig { config ->
            val updatedPages = config.pages.map { page ->
                if (page.id != pageId) page
                else page.copy(
                    widgets = page.widgets.map { existing ->
                        if (existing.id != widgetId) existing
                        else {
                            val updatedStyle = when (displayStyle) {
                                WidgetDisplayStyle.CLASSIC_DIAL,
                                WidgetDisplayStyle.BOLD_RING -> existing.style.copy(
                                    displayStyle = displayStyle,
                                    gaugeStartAngle = 135f,
                                    gaugeSweepAngle = 270f
                                )
                                WidgetDisplayStyle.WIDE_SEMI_ARC -> existing.style.copy(
                                    displayStyle = displayStyle,
                                    gaugeStartAngle = 180f,
                                    gaugeSweepAngle = 180f
                                )
                                WidgetDisplayStyle.GRADUATED_BAR -> existing.style.copy(
                                    displayStyle = displayStyle,
                                    orientation = WidgetOrientation.HORIZONTAL
                                )
                                WidgetDisplayStyle.VERTICAL_PILL -> existing.style.copy(
                                    displayStyle = displayStyle,
                                    orientation = WidgetOrientation.VERTICAL
                                )
                                else -> existing.style.copy(displayStyle = displayStyle)
                            }
                            existing.copy(style = updatedStyle)
                        }
                    }
                )
            }
            config.copy(pages = updatedPages)
        }
    }

    fun copyWidgetStyle(
        sourcePageId: String,
        sourceWidgetId: String,
        targetPageId: String,
        targetWidgetId: String? = null
    ) {
        updateDashboardConfig { config ->
            val sourceWidget = config.pages
                .firstOrNull { it.id == sourcePageId }
                ?.widgets
                ?.firstOrNull { it.id == sourceWidgetId }
                ?: return@updateDashboardConfig config

            val copiedStyle = sourceWidget.style
            val updatedPages = config.pages.map { page ->
                if (page.id != targetPageId) {
                    page
                } else {
                    page.copy(
                        widgets = page.widgets.map { target ->
                            val shouldApply = targetWidgetId == null || target.id == targetWidgetId
                            if (shouldApply && target.id != sourceWidgetId &&
                                target.style.displayStyle != WidgetDisplayStyle.EMPTY_SPACE
                            ) {
                                // Preserve target's sensor range/min/max/decimals while copying visual styling.
                                target.copy(
                                    style = copiedStyle.copy(
                                        displayStyle = target.style.displayStyle,
                                        gaugeStartAngle = target.style.gaugeStartAngle,
                                        gaugeSweepAngle = target.style.gaugeSweepAngle,
                                        minValue = target.style.minValue,
                                        maxValue = target.style.maxValue,
                                        scaleStep = target.style.scaleStep,
                                        useScaleX1000 = target.style.useScaleX1000,
                                        decimalPlaces = target.style.decimalPlaces,
                                        calibrationOffset = target.style.calibrationOffset,
                                        zonesEnabled = target.style.zonesEnabled,
                                        zones = target.style.zones
                                    )
                                )
                            } else {
                                target
                            }
                        }
                    )
                }
            }
            config.copy(pages = updatedPages)
        }
        uiNoticeMessage.value = if (targetWidgetId == null) {
            "تم نسخ النمط إلى جميع عناصر الصفحة."
        } else {
            "تم نسخ النمط بنجاح."
        }
    }

    fun copyWidgetStyleByScope(
        sourcePageId: String,
        sourceWidgetId: String,
        scope: CopyStyleScope,
        includeDisplayStyle: Boolean = false
    ) {
        var affectedCount = 0
        updateDashboardConfig { config ->
            val sourceWidget = config.pages
                .firstOrNull { it.id == sourcePageId }
                ?.widgets
                ?.firstOrNull { it.id == sourceWidgetId }
                ?: return@updateDashboardConfig config

            val copiedStyle = sourceWidget.style
            val updatedPages = config.pages.map { page ->
                val pageMatches = when (scope) {
                    CopyStyleScope.SAME_TYPE_IN_PAGE,
                    CopyStyleScope.ALL_IN_PAGE -> page.id == sourcePageId
                    CopyStyleScope.ALL_PAGES -> true
                }
                if (!pageMatches) {
                    page
                } else {
                    page.copy(
                        widgets = page.widgets.map { target ->
                            val isSelf = page.id == sourcePageId && target.id == sourceWidgetId
                            val isNotEmpty = target.style.displayStyle != WidgetDisplayStyle.EMPTY_SPACE
                            val styleMatches = when (scope) {
                                CopyStyleScope.SAME_TYPE_IN_PAGE ->
                                    target.style.displayStyle == copiedStyle.displayStyle
                                CopyStyleScope.ALL_IN_PAGE,
                                CopyStyleScope.ALL_PAGES -> true
                            }
                            if (!isSelf && isNotEmpty && styleMatches) {
                                affectedCount++
                                target.copy(
                                    style = copiedStyle.copy(
                                        displayStyle = if (includeDisplayStyle) {
                                            copiedStyle.displayStyle
                                        } else {
                                            target.style.displayStyle
                                        },
                                        gaugeStartAngle = if (includeDisplayStyle) {
                                            copiedStyle.gaugeStartAngle
                                        } else {
                                            target.style.gaugeStartAngle
                                        },
                                        gaugeSweepAngle = if (includeDisplayStyle) {
                                            copiedStyle.gaugeSweepAngle
                                        } else {
                                            target.style.gaugeSweepAngle
                                        },
                                        minValue = target.style.minValue,
                                        maxValue = target.style.maxValue,
                                        scaleStep = target.style.scaleStep,
                                        useScaleX1000 = target.style.useScaleX1000,
                                        decimalPlaces = target.style.decimalPlaces,
                                        calibrationOffset = target.style.calibrationOffset,
                                        zonesEnabled = target.style.zonesEnabled,
                                        zones = target.style.zones
                                    )
                                )
                            } else {
                                target
                            }
                        }
                    )
                }
            }
            config.copy(pages = updatedPages)
        }
        uiNoticeMessage.value = when (scope) {
            CopyStyleScope.SAME_TYPE_IN_PAGE -> "تم نسخ النمط إلى العناصر من نفس النوع في الصفحة."
            CopyStyleScope.ALL_IN_PAGE -> "تم نسخ النمط إلى جميع عناصر الصفحة."
            CopyStyleScope.ALL_PAGES -> "تم تطبيق النمط على جميع صفحات اللوحة."
        }
    }

    fun resetWidgetStats(widgetId: String? = null) {
        synchronized(statsLock) {
            if (widgetId == null) {
                widgetStatsMap.clear()
            } else {
                widgetStatsMap.remove(widgetId)
            }
        }
        statsResetTrigger.value = System.nanoTime()
    }

    fun updateDashboardGlobalSettings(settings: DashboardGlobalSettings) {
        updateDashboardConfig { config ->
            config.copy(globalSettings = settings)
        }
    }

    fun applyGlobalAppearance(
        accentColorHex: String,
        titleSizeSp: Float,
        valueSizeSp: Float,
        unitSizeSp: Float
    ) {
        val clampedTitle = titleSizeSp.coerceIn(9f, 24f)
        val clampedValue = valueSizeSp.coerceIn(14f, 52f)
        val clampedUnit = unitSizeSp.coerceIn(8f, 22f)
        updateDashboardConfig { config ->
            val updatedSettings = config.globalSettings.copy(
                globalAccentColorHex = accentColorHex,
                globalTitleSizeSp = clampedTitle,
                globalValueSizeSp = clampedValue,
                globalUnitSizeSp = clampedUnit
            )
            val updatedPages = config.pages.map { page ->
                page.copy(
                    widgets = page.widgets.map { widget ->
                        if (widget.style.displayStyle == WidgetDisplayStyle.EMPTY_SPACE) {
                            widget
                        } else {
                            widget.copy(
                                style = widget.style.copy(
                                    gaugeAccentColorHex = accentColorHex,
                                    titleStyle = widget.style.titleStyle.copy(fontSizeSp = clampedTitle),
                                    valueStyle = widget.style.valueStyle.copy(fontSizeSp = clampedValue),
                                    unitStyle = widget.style.unitStyle.copy(
                                        colorHex = accentColorHex,
                                        fontSizeSp = clampedUnit
                                    )
                                )
                            )
                        }
                    }
                )
            }
            config.copy(
                globalSettings = updatedSettings,
                pages = updatedPages
            )
        }
    }

    fun toggleHudMode() {
        updateDashboardConfig { config ->
            val nextHud = !config.globalSettings.hudModeEnabled
            config.copy(
                globalSettings = config.globalSettings.copy(hudModeEnabled = nextHud)
            )
        }
    }

    fun resetDashboardToDefaults() {
        viewModelScope.launch {
            actionMutex.withLock {
                userPreferencesRepository.saveDashboardConfig(DashboardDefaults.createDefaultDashboardConfig())
            }
            resetWidgetStats(null)
            uiNoticeMessage.value = "تمت استعادة لوحة القيادة الافتراضية."
        }
    }

    fun previewAlertTone(toneType: AlertToneType) {
        alertTonePlayer?.previewTone(toneType)
    }

    private inline fun updateDashboardConfig(
        crossinline transform: (DashboardConfig) -> DashboardConfig
    ) {
        viewModelScope.launch {
            actionMutex.withLock {
                val current = dashboardConfigFlow.value
                val updated = transform(current)
                if (updated != current) {
                    userPreferencesRepository.saveDashboardConfig(updated)
                }
            }
        }
    }

    private fun updateWidgetStatsAndCheckAlerts(
        dashConfig: DashboardConfig,
        telemetry: VehicleTelemetry,
        derived: DerivedTelemetryMetrics,
        isConnected: Boolean,
        unsupportedSensorIds: Set<String>,
        suppressAudio: Boolean,
        isSportModeActive: Boolean = false
    ): Map<String, WidgetRuntimeStats> {
        var pageToSwitchOnAlert: String? = null
        val statsResult = synchronized(statsLock) {
            if (!isConnected) {
                return@synchronized widgetStatsMap.toMap()
            }
            val rawValues = SensorCatalog.extractRawValues(telemetry, derived)
            val nowMs = System.currentTimeMillis()

            for (page in dashConfig.pages) {
                for (widget in page.widgets) {
                    if (widget.style.displayStyle == WidgetDisplayStyle.EMPTY_SPACE) continue
                    if (widget.sensorId in unsupportedSensorIds) continue
                    val baseVal = rawValues[widget.sensorId] ?: continue
                    val isZeroUnreadySensor = widget.sensorId == SensorCatalog.ID_BATTERY ||
                        widget.sensorId == SensorCatalog.ID_CONTROL_MODULE_VOLTAGE ||
                        widget.sensorId == SensorCatalog.ID_COOLANT
                    if (isZeroUnreadySensor && baseVal <= 0f) continue

                    val calibratedVal = baseVal + widget.style.calibrationOffset

                    val existing = widgetStatsMap[widget.id]
                    widgetStatsMap[widget.id] = if (existing == null) {
                        WidgetRuntimeStats(
                            min = calibratedVal,
                            max = calibratedVal,
                            avg = calibratedVal,
                            sampleCount = 1
                        )
                    } else {
                        val nextCount = existing.sampleCount + 1
                        val nextAvg = existing.avg + ((calibratedVal - existing.avg) / nextCount)
                        WidgetRuntimeStats(
                            min = minOf(existing.min, calibratedVal),
                            max = maxOf(existing.max, calibratedVal),
                            avg = nextAvg,
                            sampleCount = nextCount
                        )
                    }

                    val alert = widget.alert
                    val suppressWidgetForSport = isSportModeActive && (
                        widget.sensorId == SensorCatalog.ID_FUEL_ECONOMY ||
                            widget.sensorId == SensorCatalog.ID_TRIP_AVG_FUEL_ECONOMY ||
                            widget.sensorId == SensorCatalog.ID_FUEL_CONSUMPTION ||
                            widget.sensorId == SensorCatalog.ID_FUEL_FLOW ||
                            widget.sensorId == SensorCatalog.ID_FUEL_COST_HOUR ||
                            widget.sensorId == SensorCatalog.ID_RPM
                        )
                    val isFuelEcoSensor = widget.sensorId == SensorCatalog.ID_FUEL_ECONOMY ||
                        widget.sensorId == SensorCatalog.ID_TRIP_AVG_FUEL_ECONOMY ||
                        widget.sensorId == SensorCatalog.ID_FUEL_CONSUMPTION
                    val suppressParkedFuelEco = isFuelEcoSensor && (telemetry.speed <= 0 || calibratedVal <= 0.05f)
                    if (alert.enabled && !suppressWidgetForSport && !suppressParkedFuelEco) {
                        val breachedUpper = alert.upperThreshold != null && calibratedVal >= alert.upperThreshold
                        val ignoreRpmMinAtOff = widget.sensorId == SensorCatalog.ID_RPM && calibratedVal <= 0.5f
                        val breachedLower = !ignoreRpmMinAtOff &&
                            alert.lowerThreshold != null &&
                            calibratedVal <= alert.lowerThreshold
                        if (breachedUpper || breachedLower) {
                            if (dashConfig.globalSettings.autoSwitchPageOnAlert &&
                                page.id != dashConfig.activePageId &&
                                pageToSwitchOnAlert == null &&
                                nowMs - lastAutoSwitchAlertPageTimeMs >= AUTO_SWITCH_ALERT_COOLDOWN_MS
                            ) {
                                lastAutoSwitchAlertPageTimeMs = nowMs
                                pageToSwitchOnAlert = page.id
                            }

                            if (alert.audioAlertEnabled && !suppressAudio) {
                                val lastPlayed = lastAlertSoundTimeMs[widget.id] ?: 0L
                                val cooldownMs = alert.cooldownSeconds * 1000L
                                val globalGapOk = nowMs - lastGlobalSoundTimeMs >= GLOBAL_AUDIO_GAP_MS
                                if (nowMs - lastPlayed >= cooldownMs && globalGapOk) {
                                    lastAlertSoundTimeMs[widget.id] = nowMs
                                    lastGlobalSoundTimeMs = nowMs
                                    alertTonePlayer?.playTone(alert.toneType)
                                }
                            }
                        }
                    }
                }
            }
            widgetStatsMap.toMap()
        }

        pageToSwitchOnAlert?.let(::selectDashboardPage)
        return statsResult
    }

    companion object {
        private const val MAX_HISTORY_POINTS = 24
        private const val MAX_RAW_HISTORY_POINTS = 120
        private const val MAX_CHART_SLICES = 2_400
        private const val MAX_CHART_RENDER_POINTS = 320
        private const val MAX_CHART_WINDOW_MS = 300_000L
        private const val MAX_CHART_SENSORS = 6
        private const val CLEAN_DTC_BADGE_TIMEOUT_MS = 7_000L
        private const val GLOBAL_AUDIO_GAP_MS = 1_200L
        private const val SLOW_UI_SENSOR_BATCH_MS = 500L
        private const val AUTO_SWITCH_ALERT_COOLDOWN_MS = 8_000L
        private const val SHIFT_LIGHT_AUDIO_COOLDOWN_MS = 1_400L
        private const val WARM_UP_READY_DISPLAY_MS = 10_000L
        private const val END_OF_TRIP_POPUP_SECONDS = 15

        private val CHART_NEON_COLORS = listOf(
            "#00E5FF",
            "#00E676",
            "#FFB300",
            "#FF3B5C",
            "#A855F7",
            "#FF6D00"
        )

        fun factory(appContainer: AppContainer): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                CarMindViewModel(
                    userPreferencesRepository = appContainer.userPreferencesRepository,
                    engineProvider = appContainer::obdEngineFor,
                    dispatcherProvider = appContainer.dispatcherProvider,
                    alertTonePlayer = appContainer.alertTonePlayer,
                    tripRepository = appContainer.tripRepository,
                    tripRecorderManager = appContainer.tripRecorderManager,
                    criticalVoiceAlertManager = appContainer.criticalVoiceAlertManager,
                    aiReportRepository = appContainer.aiReportRepository,
                    geminiApiClient = appContainer.geminiApiClient,
                    emergencyCaptureManager = appContainer.emergencyCaptureManager,
                    aiSyncManager = appContainer.aiSyncManager,
                    vehicleRepository = appContainer.vehicleRepository,
                    maintenanceRepository = appContainer.maintenanceRepository,
                    conditionalAlertEngine = appContainer.conditionalAlertEngine,
                    floatingHudOverlayManager = appContainer.floatingHudOverlayManager,
                    aiChatRepository = appContainer.aiChatRepository,
                    customPidRepository = appContainer.customPidRepository,
                    guidedDiagnosticRepository = appContainer.guidedDiagnosticRepository,
                    guidedDiagnosticEngine = appContainer.guidedDiagnosticEngine,
                    virtualDynoRepository = appContainer.virtualDynoRepository,
                    fuelFillupRepository = appContainer.fuelFillupRepository,
                    inAppUpdateManager = appContainer.inAppUpdateManager
                )
            }
        }
    }

    // =========================================================================
    // Phase 2: Live Charts Time-Series Buffer & Builder
    // =========================================================================

    private fun toggleChartSensor(sensorId: String) {
        val current = chartSelectedSensorIds.value.toMutableList()
        if (sensorId in current) {
            if (current.size <= 1) {
                uiNoticeMessage.value = "يجب بقاء حساس واحد على الأقل في الرسم البياني."
                return
            }
            current.remove(sensorId)
        } else {
            if (current.size >= MAX_CHART_SENSORS) {
                uiNoticeMessage.value = "الحد الأقصى 6 حساسات معاً للحفاظ على وضوح الرسم."
                return
            }
            current.add(sensorId)
        }
        chartSelectedSensorIds.value = current
    }

    private fun toggleChartPause() {
        val nextPaused = !chartIsPaused.value
        if (!nextPaused) {
            synchronized(chartBufferLock) {
                pausedChartSeriesSnapshot = null
            }
        }
        chartIsPaused.value = nextPaused
    }

    private fun clearChartHistory() {
        synchronized(chartBufferLock) {
            chartTimeBuffer.clear()
            lastChartRecordedTs = -1L
            pausedChartSeriesSnapshot = null
        }
        chartResetTrigger.value = System.nanoTime()
    }

    private fun updateAndBuildChartSeries(
        telemetry: VehicleTelemetry,
        derived: DerivedTelemetryMetrics,
        preferences: CarMindPreferences,
        isConnected: Boolean,
        chartControls: ChartControlsBundle
    ): List<ChartSeriesState> {
        val selectedIds = chartControls.selectedSensorIds
        if (!isConnected) {
            synchronized(chartBufferLock) {
                chartTimeBuffer.clear()
                lastChartRecordedTs = -1L
                pausedChartSeriesSnapshot = null
            }
            return buildEmptyChartSeries(selectedIds)
        }

        val sliceTs = telemetry.timestampMillis.takeIf { it > 0L } ?: System.currentTimeMillis()
        val rawMap = SensorCatalog.extractRawValues(telemetry, derived)
        val normMap = SensorCatalog.extractNormalizedValues(telemetry, derived, preferences)

        val slicesSnapshot: List<ChartTimeSlice> = synchronized(chartBufferLock) {
            if (sliceTs != lastChartRecordedTs) {
                lastChartRecordedTs = sliceTs
                chartTimeBuffer.addLast(
                    ChartTimeSlice(
                        timestampMillis = sliceTs,
                        rawValues = rawMap,
                        normalizedValues = normMap
                    )
                )
                val cutoff = sliceTs - MAX_CHART_WINDOW_MS
                while (chartTimeBuffer.isNotEmpty() &&
                    (chartTimeBuffer.size > MAX_CHART_SLICES || chartTimeBuffer.first().timestampMillis < cutoff)
                ) {
                    chartTimeBuffer.removeFirst()
                }
            }

            if (chartControls.isPaused) {
                val cached = pausedChartSeriesSnapshot
                if (cached != null && cached.map { it.sensorId } == selectedIds) {
                    return cached
                }
            }
            chartTimeBuffer.toList()
        }

        val latestTs = slicesSnapshot.lastOrNull()?.timestampMillis ?: sliceTs
        val windowStart = latestTs - chartControls.timeWindow.durationMs
        val windowed = slicesSnapshot.filter { it.timestampMillis >= windowStart }
        val sampled = downsampleSlices(windowed, MAX_CHART_RENDER_POINTS)

        val result = selectedIds.mapIndexed { index, sensorId ->
            val meta = SensorCatalog.findMetadata(sensorId)
            val colorHex = CHART_NEON_COLORS[index % CHART_NEON_COLORS.size]
            val currentRaw = rawMap[sensorId] ?: 0f
            val decimals = meta?.defaultDecimals ?: 1
            val signed = meta?.supportsSignedDisplay ?: false
            val formattedCurrent = SensorCatalog.formatCalibratedValue(
                value = currentRaw,
                decimalPlaces = decimals,
                signed = signed
            )
            val points = sampled.map { slice ->
                ChartSeriesPoint(
                    timestampMillis = slice.timestampMillis,
                    rawValue = slice.rawValues[sensorId] ?: 0f,
                    normalizedValue = slice.normalizedValues[sensorId] ?: 0f
                )
            }
            ChartSeriesState(
                sensorId = sensorId,
                titleArabic = meta?.titleArabic ?: sensorId,
                codeLabel = meta?.codeLabel ?: sensorId,
                pidTag = meta?.pidTag ?: "",
                unit = meta?.defaultUnit.orEmpty(),
                minRange = meta?.defaultMin ?: 0f,
                maxRange = meta?.defaultMax ?: 100f,
                decimals = decimals,
                signed = signed,
                currentValueFormatted = formattedCurrent,
                colorHex = colorHex,
                points = points
            )
        }

        if (chartControls.isPaused) {
            synchronized(chartBufferLock) {
                pausedChartSeriesSnapshot = result
            }
        }
        return result
    }

    private fun buildEmptyChartSeries(selectedIds: List<String>): List<ChartSeriesState> =
        selectedIds.mapIndexed { index, sensorId ->
            val meta = SensorCatalog.findMetadata(sensorId)
            ChartSeriesState(
                sensorId = sensorId,
                titleArabic = meta?.titleArabic ?: sensorId,
                codeLabel = meta?.codeLabel ?: sensorId,
                pidTag = meta?.pidTag ?: "",
                unit = meta?.defaultUnit.orEmpty(),
                minRange = meta?.defaultMin ?: 0f,
                maxRange = meta?.defaultMax ?: 100f,
                decimals = meta?.defaultDecimals ?: 1,
                signed = meta?.supportsSignedDisplay ?: false,
                currentValueFormatted = CarBidi.isolateLtr("--"),
                colorHex = CHART_NEON_COLORS[index % CHART_NEON_COLORS.size],
                points = emptyList()
            )
        }

    private fun downsampleSlices(
        slices: List<ChartTimeSlice>,
        maxPoints: Int
    ): List<ChartTimeSlice> {
        if (slices.size <= maxPoints) return slices
        val out = ArrayList<ChartTimeSlice>(maxPoints)
        val step = (slices.size - 1).toFloat() / (maxPoints - 1).toFloat()
        for (i in 0 until maxPoints) {
            val idx = (i * step).toInt().coerceIn(0, slices.lastIndex)
            out.add(slices[idx])
        }
        return out
    }

    // =========================================================================
    // Phase 2: Silent Auto-Scan & Manual DTC Diagnostics
    // =========================================================================

    private fun observeConnectionForSilentDtc() {
        viewModelScope.launch {
            var wasConnected = false
            activeConnectionState.collect { state ->
                if (state is ObdConnectionState.Connected) {
                    if (!wasConnected) {
                        wasConnected = true
                        triggerSilentDtcScan()
                    }
                } else {
                    wasConnected = false
                    silentDtcJob?.cancel()
                    cleanBadgeDismissJob?.cancel()
                    detectedNewVinPrompt.value = null
                    dtcUiStateFlow.value = DtcUiState()
                    resetPerformanceToIdle()
                }
            }
        }
    }

    private fun triggerSilentDtcScan() {
        silentDtcJob?.cancel()
        cleanBadgeDismissJob?.cancel()
        silentDtcJob = viewModelScope.launch {
            delay(450L) // Allow connection & initial telemetry to stabilize
            val engine = engineProvider(preferencesFlow.value.engineMode)
            if (engine.connectionState.value !is ObdConnectionState.Connected) return@launch

            detectVehicleVinSafely(engine)
            if (engine.connectionState.value !is ObdConnectionState.Connected) return@launch

            dtcUiStateFlow.value = dtcUiStateFlow.value.copy(
                silentBadgeState = SilentDtcBadgeState.Scanning
            )
            val quickResult = engine.scanDtcs(includeFreezeFrame = false).getOrNull() ?: run {
                dtcUiStateFlow.value = dtcUiStateFlow.value.copy(silentBadgeState = SilentDtcBadgeState.Idle)
                return@launch
            }

            if (quickResult.activeFaultCount > 0) {
                val fullResult = engine.scanDtcs(includeFreezeFrame = true).getOrNull() ?: quickResult
                tripRecorderManager?.updateObservedDtcCodes(
                    (fullResult.confirmed + fullResult.pending).map { it.code }
                )
                dtcUiStateFlow.value = dtcUiStateFlow.value.copy(
                    hasScannedOnce = true,
                    lastScanResult = fullResult,
                    isAlertBannerDismissed = false,
                    silentBadgeState = SilentDtcBadgeState.FaultsFound(
                        confirmedCount = fullResult.confirmed.size,
                        pendingCount = fullResult.pending.size,
                        permanentCount = fullResult.permanent.size,
                        primaryCode = fullResult.primaryFaultCode
                    )
                )
            } else {
                val checkedAt = System.currentTimeMillis()
                dtcUiStateFlow.value = dtcUiStateFlow.value.copy(
                    hasScannedOnce = true,
                    lastScanResult = quickResult,
                    silentBadgeState = SilentDtcBadgeState.Clean(checkedAt)
                )
                cleanBadgeDismissJob = launch {
                    delay(CLEAN_DTC_BADGE_TIMEOUT_MS)
                    val cur = dtcUiStateFlow.value.silentBadgeState
                    if (cur is SilentDtcBadgeState.Clean && cur.checkedAtMillis == checkedAt) {
                        dtcUiStateFlow.value = dtcUiStateFlow.value.copy(
                            silentBadgeState = SilentDtcBadgeState.Idle
                        )
                    }
                }
            }
        }
    }

    private fun scanDtcs(manual: Boolean) {
        viewModelScope.launch {
            val engine = engineProvider(preferencesFlow.value.engineMode)
            if (engine.connectionState.value !is ObdConnectionState.Connected) {
                if (manual) {
                    uiNoticeMessage.value = "يرجى الاتصال بالمحول أو تفعيل المحاكاة أولاً."
                }
                return@launch
            }

            cleanBadgeDismissJob?.cancel()
            dtcUiStateFlow.value = dtcUiStateFlow.value.copy(
                isScanning = true,
                errorMessage = null
            )

            val result = engine.scanDtcs(includeFreezeFrame = true)
            result.fold(
                onSuccess = { scan ->
                    val activeCodes = (scan.confirmed + scan.pending).map { it.code }.distinct()
                    tripRecorderManager?.updateObservedDtcCodes(activeCodes)
                    floatingHudOverlayManager?.notifyScanDtcCodes(
                        codes = activeCodes,
                        triggerPopupOnNew = true
                    )
                    val badge = if (scan.activeFaultCount > 0) {
                        SilentDtcBadgeState.FaultsFound(
                            confirmedCount = scan.confirmed.size,
                            pendingCount = scan.pending.size,
                            permanentCount = scan.permanent.size,
                            primaryCode = scan.primaryFaultCode
                        )
                    } else {
                        SilentDtcBadgeState.Clean(scan.scannedAtMillis)
                    }
                    dtcUiStateFlow.value = dtcUiStateFlow.value.copy(
                        isScanning = false,
                        hasScannedOnce = true,
                        lastScanResult = scan,
                        errorMessage = null,
                        isAlertBannerDismissed = false,
                        silentBadgeState = badge
                    )
                },
                onFailure = { throwable ->
                    val errMsg = throwable.toObdErrorOrNull()
                        ?.let(ObdErrorArabicMapper::toArabicMessage)
                        ?: "تعذّرت قراءة أكواد الأعطال من كمبيوتر السيارة."
                    dtcUiStateFlow.value = dtcUiStateFlow.value.copy(
                        isScanning = false,
                        errorMessage = errMsg
                    )
                }
            )
        }
    }

    private fun confirmClearDtcs() {
        viewModelScope.launch {
            val engine = engineProvider(preferencesFlow.value.engineMode)
            dtcUiStateFlow.value = dtcUiStateFlow.value.copy(
                showClearConfirmDialog = false,
                isClearing = true,
                errorMessage = null
            )
            val clearResult = engine.clearDtcs()
            clearResult.fold(
                onSuccess = {
                    floatingHudOverlayManager?.clearKnownDtcBaseline()
                    val afterClear = engine.scanDtcs(includeFreezeFrame = true).getOrNull()
                        ?: DtcScanResult(scannedAtMillis = System.currentTimeMillis())
                    val badge = if (afterClear.activeFaultCount > 0) {
                        SilentDtcBadgeState.FaultsFound(
                            confirmedCount = afterClear.confirmed.size,
                            pendingCount = afterClear.pending.size,
                            permanentCount = afterClear.permanent.size,
                            primaryCode = afterClear.primaryFaultCode
                        )
                    } else {
                        SilentDtcBadgeState.Clean(afterClear.scannedAtMillis)
                    }
                    dtcUiStateFlow.value = dtcUiStateFlow.value.copy(
                        isClearing = false,
                        hasScannedOnce = true,
                        lastScanResult = afterClear,
                        isAlertBannerDismissed = false,
                        silentBadgeState = badge
                    )
                    uiNoticeMessage.value = "تم مسح أكواد الأعطال (Mode 04) وتحديث الحالة."
                },
                onFailure = { throwable ->
                    val errMsg = throwable.toObdErrorOrNull()
                        ?.let(ObdErrorArabicMapper::toArabicMessage)
                        ?: "تعذّر مسح الأعطال. تأكد أن السويتش في وضع التشغيل (ON) والمحرك مطفأ."
                    dtcUiStateFlow.value = dtcUiStateFlow.value.copy(
                        isClearing = false,
                        errorMessage = errMsg
                    )
                }
            )
        }
    }

    private fun simulateSampleDtcs() {
        viewModelScope.launch {
            val engine = engineProvider(preferencesFlow.value.engineMode)
            val sim = engine as? MockSimulationControl ?: return@launch
            if (engine.connectionState.value !is ObdConnectionState.Connected) {
                engine.startDeviceDiscovery()
                engine.connect()
            }
            sim.injectSampleDtcs()
            scanDtcs(manual = true)
            uiNoticeMessage.value = "تم حقن أعطال تجريبية (P0171 + P0300) مع بيانات Freeze Frame."
        }
    }

    private suspend fun detectVehicleVinSafely(engine: ObdEngine) {
        val repo = vehicleRepository ?: return
        val vin = engine.readVin().getOrNull()?.takeIf { it.length == 17 } ?: return
        val allVehicles = repo.vehicles.value
        val matched = allVehicles.firstOrNull { it.vin.equals(vin, ignoreCase = true) }
        if (matched != null) {
            detectedNewVinPrompt.value = null
            if (matched.id != repo.activeVehicle.value.id) {
                val switched = repo.selectActiveVehicle(matched.id)
                if (switched != null) {
                    syncVehicleSpecsToPreferences(switched, applyMacAddress = false)
                    uiNoticeMessage.value = "تم التعرف على السيارة تلقائياً عبر رقم الهيكل (VIN): ${switched.name}"
                }
            }
        } else {
            val active = repo.activeVehicle.value
            if (!active.vin.equals(vin, ignoreCase = true)) {
                detectedNewVinPrompt.value = vin
            }
        }
    }

    private fun linkDetectedVinToActiveVehicle(vin: String) {
        val repo = vehicleRepository ?: return
        val cleanVin = vin.trim().uppercase()
        if (cleanVin.length != 17) return
        viewModelScope.launch {
            val active = repo.activeVehicle.value
            repo.updateVehicleVin(active.id, cleanVin)
            detectedNewVinPrompt.value = null
            uiNoticeMessage.value = "تم ربط رقم الهيكل (${CarBidi.isolateLtr(cleanVin)}) بالسيارة «${active.name}»."
        }
    }

    private fun updateSessionSummary(
        telemetry: VehicleTelemetry,
        derived: DerivedTelemetryMetrics,
        preferences: CarMindPreferences,
        isConnected: Boolean,
        liveTrip: LiveTripState
    ): TelemetrySessionSummary = synchronized(sessionSummaryLock) {
        if (!isConnected) {
            lastSummaryTs = -1L
            lastSummaryElapsedMs = -1L
            wasActiveRecordedTrip = false
            summarySampleCount = 0
            sessionDistKmAccum = 0.0
            sessionFuelLitersAccum = 0.0
            smoothedTripAvgKmPerL = 0f
            committedTripAvgKmPerL = 0f
            lastTripAvgCommitElapsedMs = 0L
            summaryCoolantSum = 0.0
            summarySpeedSum = 0.0
            lastSessionSummary = TelemetrySessionSummary()
            return lastSessionSummary
        }

        val tripIsActive = liveTrip.phase == TripRecorderPhase.RECORDING ||
            liveTrip.phase == TripRecorderPhase.PAUSED_WAITING_RESUME
        if (wasActiveRecordedTrip && liveTrip.phase == TripRecorderPhase.IDLE) {
            sessionDistKmAccum = 0.0
            sessionFuelLitersAccum = 0.0
            smoothedTripAvgKmPerL = 0f
            committedTripAvgKmPerL = 0f
            lastTripAvgCommitElapsedMs = 0L
        }
        wasActiveRecordedTrip = tripIsActive

        val ts = telemetry.timestampMillis
        val nowElapsedMs = nanoClock() / 1_000_000L
        if (ts > 0L && ts != lastSummaryTs) {
            val dtSec = if (lastSummaryElapsedMs > 0L) {
                ((nowElapsedMs - lastSummaryElapsedMs) / 1000.0).coerceIn(0.0, 5.0)
            } else {
                0.0
            }
            lastSummaryTs = ts
            lastSummaryElapsedMs = nowElapsedMs
            summarySampleCount++
            summaryCoolantSum += telemetry.coolantTemp
            summarySpeedSum += telemetry.speed

            val dfcoActive = preferences.dfcoDetectionEnabled && isDfcoActiveForSummary(telemetry)
            val effectiveFlowLh = if (dfcoActive) 0f else derived.fuelFlowLitersPerHour
            if (dtSec > 0.0) {
                if (telemetry.speed > 0) {
                    sessionDistKmAccum += (telemetry.speed / 3600.0) * dtSec
                }
                if (effectiveFlowLh > 0f) {
                    sessionFuelLitersAccum += (effectiveFlowLh / 3600.0) * dtSec
                }
            }

            // Compute cumulative trip distance / cumulative fuel consumed (not instantaneous moving window)
            val targetCumulativeAvg = when {
                tripIsActive &&
                    liveTrip.distanceKm >= 0.15f &&
                    liveTrip.totalFuelLiters >= 0.015f ->
                    (liveTrip.distanceKm / liveTrip.totalFuelLiters).coerceIn(1.5f, 35f)
                sessionDistKmAccum >= 0.12 && sessionFuelLitersAccum >= 0.012 ->
                    (sessionDistKmAccum / sessionFuelLitersAccum).toFloat().coerceIn(1.5f, 35f)
                else -> 0f
            }

            if (targetCumulativeAvg > 0f) {
                if (smoothedTripAvgKmPerL <= 0f) {
                    smoothedTripAvgKmPerL = targetCumulativeAvg
                    committedTripAvgKmPerL = FuelEconomyCalculator.roundToSingleDecimal(targetCumulativeAvg)
                    lastTripAvgCommitElapsedMs = nowElapsedMs
                } else {
                    val alpha = (dtSec * 0.40).toFloat().coerceIn(0.04f, 0.20f)
                    smoothedTripAvgKmPerL += (targetCumulativeAvg - smoothedTripAvgKmPerL) * alpha
                    val candidate = FuelEconomyCalculator.roundToSingleDecimal(smoothedTripAvgKmPerL)
                    if (nowElapsedMs - lastTripAvgCommitElapsedMs >= 1_000L ||
                        kotlin.math.abs(candidate - committedTripAvgKmPerL) >= 0.3f
                    ) {
                        committedTripAvgKmPerL = candidate
                        lastTripAvgCommitElapsedMs = nowElapsedMs
                    }
                }
            } else {
                smoothedTripAvgKmPerL = 0f
                committedTripAvgKmPerL = 0f
            }

            lastSessionSummary = TelemetrySessionSummary(
                avgFuelEconomyKmPerL = committedTripAvgKmPerL,
                avgCoolantTempC = (summaryCoolantSum / summarySampleCount).toFloat(),
                avgSpeedKmh = (summarySpeedSum / summarySampleCount).toFloat(),
                sampleCount = summarySampleCount
            )
        }
        return lastSessionSummary
    }

    private fun isDfcoActiveForSummary(t: VehicleTelemetry): Boolean {
        if (t.speed < 20 || t.rpm < 1200) return false
        val leanAfrCut = t.commandedAfr >= 16.5f
        val closedThrottleLowLoad = t.throttlePosition in 0.5f..14.8f &&
            t.acceleratorPedalPercent <= 2.0f &&
            t.engineLoad in 0.1f..20.5f
        return leanAfrCut || closedThrottleLowLoad
    }

    private fun computeBestSplitsByKey(
        records: List<PerformanceRunRecord>
    ): Map<String, PerformanceSplitEntry> {
        val best = HashMap<String, PerformanceSplitEntry>()
        for (record in records) {
            for (split in record.splits) {
                val existing = best[split.splitKey]
                if (existing == null || split.elapsedSeconds < existing.elapsedSeconds) {
                    best[split.splitKey] = split
                }
            }
            // Compatibility with single-mode records
            val legacyKey = when (record.testKey) {
                PerformanceTestMode.ACCEL_0_60.id -> "0_60"
                PerformanceTestMode.ACCEL_0_100.id -> "0_100"
                PerformanceTestMode.QUARTER_MILE.id -> "quarter_mile"
                else -> null
            }
            if (legacyKey != null && record.splits.isEmpty()) {
                val def = ComprehensiveMilestoneDef.ALL_MILESTONES.firstOrNull { it.splitKey == legacyKey }
                if (def != null) {
                    val existing = best[legacyKey]
                    if (existing == null || record.elapsedSeconds < existing.elapsedSeconds) {
                        best[legacyKey] = PerformanceSplitEntry(
                            splitKey = legacyKey,
                            labelArabic = def.labelArabic,
                            shortLabel = def.shortLabel,
                            elapsedSeconds = record.elapsedSeconds,
                            distanceMeters = record.distanceMeters,
                            speedAtCaptureKmh = record.maxSpeedKmh,
                            isDistanceSplit = def.isDistanceSplit
                        )
                    }
                }
            }
        }
        return best
    }

    // =========================================================================
    // Phase 2: Acceleration, Quarter-Mile & Braking Tests
    // =========================================================================

    private fun selectPerformanceMode(mode: PerformanceTestMode) {
        val current = performanceStateFlow.value
        if (current.phase == PerformancePhase.ARMED ||
            current.phase == PerformancePhase.RUNNING ||
            current.phase == PerformancePhase.WAITING_PRECONDITION
        ) {
            cancelPerformanceTest()
        }
        val spec = ActivePerformanceSpec.fromMode(
            mode = mode,
            customStartKmh = current.customStartSpeedKmh,
            customEndKmh = current.customEndSpeedKmh
        )
        synchronized(perfLock) {
            perfCapturedSplits.clear()
        }
        performanceStateFlow.value = current.copy(
            selectedMode = mode,
            activeSpec = spec,
            phase = PerformancePhase.IDLE,
            statusHintArabic = buildIdleHint(spec),
            elapsedSeconds = 0.0,
            distanceMeters = 0f,
            peakRpm = 0,
            maxSpeedKmh = 0,
            liveCurvePoints = emptyList(),
            liveComprehensiveSplits = emptyMap(),
            isTurboPollingActive = false
        )
    }

    private fun updateCustomPerformanceRange(startSpeedKmh: Int, endSpeedKmh: Int) {
        val current = performanceStateFlow.value
        val safeStart = startSpeedKmh.coerceIn(0, 240)
        val safeEnd = endSpeedKmh.coerceIn(0, 260)
        val spec = ActivePerformanceSpec.fromMode(
            mode = PerformanceTestMode.CUSTOM,
            customStartKmh = safeStart,
            customEndKmh = safeEnd
        )
        synchronized(perfLock) {
            perfCapturedSplits.clear()
        }
        performanceStateFlow.value = current.copy(
            selectedMode = PerformanceTestMode.CUSTOM,
            customStartSpeedKmh = safeStart,
            customEndSpeedKmh = safeEnd,
            activeSpec = spec,
            phase = PerformancePhase.IDLE,
            statusHintArabic = buildIdleHint(spec),
            elapsedSeconds = 0.0,
            distanceMeters = 0f,
            peakRpm = 0,
            maxSpeedKmh = 0,
            liveCurvePoints = emptyList(),
            liveComprehensiveSplits = emptyMap(),
            isTurboPollingActive = false
        )
    }

    private fun startPerformanceTest() {
        val activeMode = preferencesFlow.value.engineMode
        if (engineProvider(activeMode).connectionState.value !is ObdConnectionState.Connected) {
            uiNoticeMessage.value = "يرجى الاتصال بالسيارة أو تشغيل المحاكاة لبدء القياس."
            return
        }
        val current = performanceStateFlow.value
        val spec = current.activeSpec
        val currentSpeed = engineProvider(activeMode).telemetry.value.speed
        val now = nanoClock()

        val initialPhase = resolveInitialPhaseForSpeed(spec, currentSpeed)
        synchronized(perfLock) {
            perfLastSampleNanos = now
            perfLastSpeedKmh = currentSpeed.toFloat()
            perfStartNanos = 0L
            perfLastElapsedSec = 0.0
            perfDistanceMeters = 0.0
            perfPeakRpm = 0
            perfMaxSpeedKmh = currentSpeed
            perfLastCurveAppendNanos = 0L
            perfCurvePoints.clear()
            perfCapturedSplits.clear()
        }

        performanceStateFlow.value = current.copy(
            phase = initialPhase,
            statusHintArabic = buildPhaseHint(initialPhase, spec),
            elapsedSeconds = 0.0,
            distanceMeters = 0f,
            peakRpm = 0,
            maxSpeedKmh = 0,
            liveCurvePoints = emptyList(),
            liveComprehensiveSplits = emptyMap(),
            isTurboPollingActive = true
        )
    }

    private fun finishComprehensiveRunManually() {
        val current = performanceStateFlow.value
        if (current.phase != PerformancePhase.RUNNING || !current.activeSpec.isComprehensive) return

        var completedRecord: PerformanceRunRecord? = null
        var updatedUiState: PerformanceUiState? = null
        synchronized(perfLock) {
            if (perfCapturedSplits.isEmpty()) return
            val record = buildComprehensiveRecord(
                spec = current.activeSpec,
                elapsedSec = perfLastElapsedSec
            )
            completedRecord = record
            updatedUiState = current.copy(
                phase = PerformancePhase.COMPLETED,
                statusHintArabic = "تم حفظ ${CarBidi.formatInt(record.splits.size)} مرحلة بنجاح (أقصى سرعة ${CarBidi.formatInt(record.maxSpeedKmh)} كم/س)",
                elapsedSeconds = record.elapsedSeconds,
                distanceMeters = record.distanceMeters,
                peakRpm = record.peakRpm,
                maxSpeedKmh = record.maxSpeedKmh,
                liveCurvePoints = record.curvePoints,
                liveComprehensiveSplits = perfCapturedSplits.toMap(),
                latestResult = record,
                isTurboPollingActive = false
            )
        }
        updatedUiState?.let { performanceStateFlow.value = it }
        completedRecord?.let(::persistNewPerformanceRecord)
    }

    private fun cancelPerformanceTest() {
        resetPerformanceToIdle()
    }

    private fun resetPerformanceToIdle() {
        synchronized(perfLock) {
            perfLastSampleNanos = 0L
            perfStartNanos = 0L
            perfLastElapsedSec = 0.0
            perfDistanceMeters = 0.0
            perfPeakRpm = 0
            perfMaxSpeedKmh = 0
            perfCurvePoints.clear()
            perfCapturedSplits.clear()
        }
        val current = performanceStateFlow.value
        performanceStateFlow.value = current.copy(
            phase = PerformancePhase.IDLE,
            statusHintArabic = buildIdleHint(current.activeSpec),
            elapsedSeconds = 0.0,
            distanceMeters = 0f,
            peakRpm = 0,
            maxSpeedKmh = 0,
            liveCurvePoints = emptyList(),
            liveComprehensiveSplits = emptyMap(),
            isTurboPollingActive = false
        )
    }

    private fun triggerSimulatedPerformanceRun() {
        viewModelScope.launch {
            val engine = engineProvider(preferencesFlow.value.engineMode)
            val sim = engine as? MockSimulationControl ?: return@launch
            if (engine.connectionState.value !is ObdConnectionState.Connected) {
                engine.startDeviceDiscovery()
                engine.connect()
            }
            val current = performanceStateFlow.value
            val extendQuarterMile = current.activeSpec.isQuarterMile || current.activeSpec.isComprehensive
            sim.triggerSimulatedPerformanceRun(extendForQuarterMile = extendQuarterMile)
            startPerformanceTest()
        }
    }

    private fun observePerformanceTelemetry() {
        viewModelScope.launch(dispatcherProvider.default) {
            activeTelemetry.collect { tel ->
                val state = performanceStateFlow.value
                val phase = state.phase
                if (phase == PerformancePhase.IDLE || phase == PerformancePhase.COMPLETED) {
                    return@collect
                }
                val activeEngine = engineProvider(preferencesFlow.value.engineMode)
                if (activeEngine.connectionState.value !is ObdConnectionState.Connected) {
                    resetPerformanceToIdle()
                    return@collect
                }

                processPerformanceSample(
                    state = state,
                    speed = tel.speed,
                    rpm = tel.rpm,
                    nowNanos = nanoClock()
                )
            }
        }
    }

    private fun processPerformanceSample(
        state: PerformanceUiState,
        speed: Int,
        rpm: Int,
        nowNanos: Long
    ) {
        val spec = state.activeSpec
        var completedRecord: PerformanceRunRecord? = null
        var updatedUiState: PerformanceUiState? = null

        synchronized(perfLock) {
            val prevNanos = if (perfLastSampleNanos > 0L) perfLastSampleNanos else nowNanos
            val prevSpeed = perfLastSpeedKmh
            val dtSec = ((nowNanos - prevNanos).coerceAtLeast(0L)) / 1_000_000_000.0
            val currentSpeedF = speed.toFloat()

            when (state.phase) {
                PerformancePhase.WAITING_PRECONDITION -> {
                    val ready = isPreconditionMet(spec, speed)
                    if (ready) {
                        updatedUiState = state.copy(
                            phase = PerformancePhase.ARMED,
                            statusHintArabic = buildPhaseHint(PerformancePhase.ARMED, spec),
                            isTurboPollingActive = true
                        )
                    }
                }

                PerformancePhase.ARMED -> {
                    val triggered = isTriggerCrossed(spec, prevSpeed, speed)
                    if (triggered) {
                        val crossingFraction = computeCrossingFraction(
                            startSpeed = spec.startSpeedKmh.toFloat(),
                            prevSpeed = prevSpeed,
                            currSpeed = currentSpeedF
                        )
                        val exactStartNanos = if (spec.startSpeedKmh == 0) {
                            prevNanos
                        } else {
                            prevNanos + ((nowNanos - prevNanos) * crossingFraction).toLong()
                        }
                        val initialElapsed = ((nowNanos - exactStartNanos).coerceAtLeast(0L)) / 1_000_000_000.0
                        val avgMs = ((spec.startSpeedKmh / 3.6) + (speed / 3.6)) * 0.5
                        val initialDist = avgMs * initialElapsed

                        perfStartNanos = exactStartNanos
                        perfLastElapsedSec = initialElapsed
                        perfDistanceMeters = initialDist
                        perfPeakRpm = rpm
                        perfMaxSpeedKmh = maxOf(spec.startSpeedKmh, speed)
                        perfLastCurveAppendNanos = nowNanos
                        perfCurvePoints.clear()
                        perfCapturedSplits.clear()
                        perfCurvePoints.add(PerformanceCurvePoint(0f, spec.startSpeedKmh.toFloat()))
                        if (initialElapsed > 0.005) {
                            perfCurvePoints.add(PerformanceCurvePoint(initialElapsed.toFloat(), currentSpeedF))
                        }

                        if (spec.isComprehensive) {
                            captureComprehensiveMilestones(
                                prevSpeed = spec.startSpeedKmh.toFloat(),
                                currSpeed = speed,
                                prevDist = 0.0,
                                stepDist = initialDist,
                                prevElapsed = 0.0,
                                currElapsed = initialElapsed
                            )
                        }

                        updatedUiState = state.copy(
                            phase = PerformancePhase.RUNNING,
                            statusHintArabic = buildPhaseHint(PerformancePhase.RUNNING, spec),
                            elapsedSeconds = initialElapsed,
                            distanceMeters = initialDist.toFloat(),
                            peakRpm = perfPeakRpm,
                            maxSpeedKmh = perfMaxSpeedKmh,
                            liveCurvePoints = perfCurvePoints.toList(),
                            liveComprehensiveSplits = perfCapturedSplits.toMap(),
                            isTurboPollingActive = true
                        )
                    }
                }

                PerformancePhase.RUNNING -> {
                    val elapsedSec = ((nowNanos - perfStartNanos).coerceAtLeast(0L)) / 1_000_000_000.0
                    val stepDist = (((prevSpeed / 3.6) + (speed / 3.6)) * 0.5) * dtSec
                    perfPeakRpm = maxOf(perfPeakRpm, rpm)
                    perfMaxSpeedKmh = maxOf(perfMaxSpeedKmh, speed)

                    if (spec.isComprehensive) {
                        captureComprehensiveMilestones(
                            prevSpeed = prevSpeed,
                            currSpeed = speed,
                            prevDist = perfDistanceMeters,
                            stepDist = stepDist,
                            prevElapsed = perfLastElapsedSec,
                            currElapsed = elapsedSec
                        )
                        perfDistanceMeters += stepDist
                        perfLastElapsedSec = elapsedSec
                        if (nowNanos - perfLastCurveAppendNanos >= 65_000_000L && perfCurvePoints.size < 220) {
                            perfLastCurveAppendNanos = nowNanos
                            perfCurvePoints.add(PerformanceCurvePoint(elapsedSec.toFloat(), currentSpeedF))
                        }

                        val allMilestonesDone = perfCapturedSplits.size >= ComprehensiveMilestoneDef.ALL_MILESTONES.size
                        val deceleratedToStop = perfMaxSpeedKmh >= 20 &&
                            speed <= 1 &&
                            perfCapturedSplits.isNotEmpty() &&
                            elapsedSec >= 2.0

                        if (allMilestonesDone || deceleratedToStop) {
                            val record = buildComprehensiveRecord(
                                spec = spec,
                                elapsedSec = elapsedSec
                            )
                            completedRecord = record
                            val countStr = CarBidi.formatInt(record.splits.size)
                            val topSpeedStr = CarBidi.formatInt(record.maxSpeedKmh)
                            updatedUiState = state.copy(
                                phase = PerformancePhase.COMPLETED,
                                statusHintArabic = "اكتمل التسارع الشامل ($countStr مراحل • أقصى سرعة $topSpeedStr كم/س)",
                                elapsedSeconds = record.elapsedSeconds,
                                distanceMeters = record.distanceMeters,
                                peakRpm = record.peakRpm,
                                maxSpeedKmh = record.maxSpeedKmh,
                                liveCurvePoints = record.curvePoints,
                                liveComprehensiveSplits = perfCapturedSplits.toMap(),
                                latestResult = record,
                                isTurboPollingActive = false
                            )
                        } else {
                            updatedUiState = state.copy(
                                phase = PerformancePhase.RUNNING,
                                elapsedSeconds = elapsedSec,
                                distanceMeters = perfDistanceMeters.toFloat(),
                                peakRpm = perfPeakRpm,
                                maxSpeedKmh = perfMaxSpeedKmh,
                                liveCurvePoints = perfCurvePoints.toList(),
                                liveComprehensiveSplits = perfCapturedSplits.toMap(),
                                isTurboPollingActive = true
                            )
                        }
                    } else {
                        val targetDoneFraction = checkCompletionFraction(
                            spec = spec,
                            prevSpeed = prevSpeed,
                            currSpeed = speed,
                            prevDist = perfDistanceMeters,
                            stepDist = stepDist
                        )

                        if (targetDoneFraction != null) {
                            val exactElapsed = perfLastElapsedSec + ((elapsedSec - perfLastElapsedSec) * targetDoneFraction)
                            val exactDistance = if (spec.targetDistanceMeters != null) {
                                spec.targetDistanceMeters
                            } else {
                                (perfDistanceMeters + stepDist * targetDoneFraction).toFloat()
                            }
                            val endCurveSpeed = if (spec.targetDistanceMeters != null) {
                                currentSpeedF
                            } else {
                                spec.targetSpeedKmh.toFloat()
                            }
                            perfCurvePoints.add(PerformanceCurvePoint(exactElapsed.toFloat(), endCurveSpeed))

                            val record = PerformanceRunRecord(
                                id = "perf_${System.currentTimeMillis()}",
                                vehicleId = vehicleRepository?.activeVehicle?.value?.id ?: 1L,
                                testKey = spec.testKey,
                                testTitleArabic = spec.titleArabic,
                                elapsedSeconds = exactElapsed.coerceAtLeast(0.05),
                                distanceMeters = exactDistance.coerceAtLeast(0f),
                                peakRpm = perfPeakRpm,
                                maxSpeedKmh = perfMaxSpeedKmh,
                                startSpeedKmh = spec.startSpeedKmh,
                                targetSpeedKmh = spec.targetSpeedKmh,
                                isBraking = spec.isBraking,
                                isQuarterMile = spec.isQuarterMile,
                                isSimulated = preferencesFlow.value.engineMode == ObdEngineMode.MOCK,
                                timestampMillis = System.currentTimeMillis(),
                                curvePoints = perfCurvePoints.toList()
                            )
                            completedRecord = record
                            updatedUiState = state.copy(
                                phase = PerformancePhase.COMPLETED,
                                statusHintArabic = "اكتمل القياس بنجاح! الزمن: ${CarBidi.isolateLtr(String.format(Locale.US, "%.2fs", record.elapsedSeconds))}",
                                elapsedSeconds = record.elapsedSeconds,
                                distanceMeters = record.distanceMeters,
                                peakRpm = record.peakRpm,
                                maxSpeedKmh = record.maxSpeedKmh,
                                liveCurvePoints = record.curvePoints,
                                latestResult = record,
                                isTurboPollingActive = false
                            )
                        } else {
                            perfDistanceMeters += stepDist
                            perfLastElapsedSec = elapsedSec
                            if (nowNanos - perfLastCurveAppendNanos >= 65_000_000L && perfCurvePoints.size < 220) {
                                perfLastCurveAppendNanos = nowNanos
                                perfCurvePoints.add(PerformanceCurvePoint(elapsedSec.toFloat(), currentSpeedF))
                            }
                            updatedUiState = state.copy(
                                phase = PerformancePhase.RUNNING,
                                elapsedSeconds = elapsedSec,
                                distanceMeters = perfDistanceMeters.toFloat(),
                                peakRpm = perfPeakRpm,
                                maxSpeedKmh = perfMaxSpeedKmh,
                                liveCurvePoints = perfCurvePoints.toList(),
                                isTurboPollingActive = true
                            )
                        }
                    }
                }

                else -> Unit
            }

            perfLastSampleNanos = nowNanos
            perfLastSpeedKmh = currentSpeedF
        }

        updatedUiState?.let { performanceStateFlow.value = it }
        completedRecord?.let(::persistNewPerformanceRecord)
    }

    private fun captureComprehensiveMilestones(
        prevSpeed: Float,
        currSpeed: Int,
        prevDist: Double,
        stepDist: Double,
        prevElapsed: Double,
        currElapsed: Double
    ) {
        for (milestone in ComprehensiveMilestoneDef.ALL_MILESTONES) {
            if (perfCapturedSplits.containsKey(milestone.splitKey)) continue
            val targetDist = milestone.targetDistanceMeters
            if (targetDist != null) {
                if (prevDist + stepDist >= targetDist.toDouble()) {
                    val frac = if (stepDist > 0.0001) {
                        ((targetDist.toDouble() - prevDist) / stepDist).coerceIn(0.0, 1.0)
                    } else 1.0
                    val exactTime = (prevElapsed + ((currElapsed - prevElapsed) * frac)).coerceAtLeast(0.05)
                    perfCapturedSplits[milestone.splitKey] = PerformanceSplitEntry(
                        splitKey = milestone.splitKey,
                        labelArabic = milestone.labelArabic,
                        shortLabel = milestone.shortLabel,
                        elapsedSeconds = exactTime,
                        distanceMeters = targetDist,
                        speedAtCaptureKmh = currSpeed,
                        isDistanceSplit = true
                    )
                }
            } else if (currSpeed >= milestone.targetSpeedKmh) {
                val denom = currSpeed.toFloat() - prevSpeed
                val frac = if (denom > 0.001f) {
                    ((milestone.targetSpeedKmh.toFloat() - prevSpeed) / denom).toDouble().coerceIn(0.0, 1.0)
                } else 1.0
                val exactTime = (prevElapsed + ((currElapsed - prevElapsed) * frac)).coerceAtLeast(0.05)
                val exactDist = (prevDist + stepDist * frac).toFloat().coerceAtLeast(0f)
                perfCapturedSplits[milestone.splitKey] = PerformanceSplitEntry(
                    splitKey = milestone.splitKey,
                    labelArabic = milestone.labelArabic,
                    shortLabel = milestone.shortLabel,
                    elapsedSeconds = exactTime,
                    distanceMeters = exactDist,
                    speedAtCaptureKmh = milestone.targetSpeedKmh,
                    isDistanceSplit = false
                )
            }
        }
    }

    private fun buildComprehensiveRecord(
        spec: ActivePerformanceSpec,
        elapsedSec: Double
    ): PerformanceRunRecord {
        val orderedSplits = ComprehensiveMilestoneDef.ALL_MILESTONES.mapNotNull { perfCapturedSplits[it.splitKey] }
        val headlineTime = perfCapturedSplits["0_100"]?.elapsedSeconds
            ?: orderedSplits.lastOrNull()?.elapsedSeconds
            ?: elapsedSec
        val headlineDist = perfCapturedSplits["quarter_mile"]?.distanceMeters
            ?: orderedSplits.lastOrNull()?.distanceMeters
            ?: perfDistanceMeters.toFloat()
        return PerformanceRunRecord(
            id = "perf_${System.currentTimeMillis()}",
            vehicleId = vehicleRepository?.activeVehicle?.value?.id ?: 1L,
            testKey = spec.testKey,
            testTitleArabic = "تسارع شامل (0 → ${CarBidi.formatInt(perfMaxSpeedKmh)} كم/س)",
            elapsedSeconds = headlineTime.coerceAtLeast(0.05),
            distanceMeters = headlineDist.coerceAtLeast(0f),
            peakRpm = perfPeakRpm,
            maxSpeedKmh = perfMaxSpeedKmh,
            startSpeedKmh = 0,
            targetSpeedKmh = perfMaxSpeedKmh,
            isBraking = false,
            isQuarterMile = perfCapturedSplits.containsKey("quarter_mile"),
            isSimulated = preferencesFlow.value.engineMode == ObdEngineMode.MOCK,
            timestampMillis = System.currentTimeMillis(),
            curvePoints = perfCurvePoints.toList(),
            splits = orderedSplits
        )
    }

    private fun resolveInitialPhaseForSpeed(
        spec: ActivePerformanceSpec,
        currentSpeed: Int
    ): PerformancePhase = if (isPreconditionMet(spec, currentSpeed)) {
        PerformancePhase.ARMED
    } else {
        PerformancePhase.WAITING_PRECONDITION
    }

    private fun isPreconditionMet(spec: ActivePerformanceSpec, speed: Int): Boolean = when {
        spec.isBraking -> speed >= spec.startSpeedKmh
        spec.startSpeedKmh == 0 -> speed == 0
        else -> speed <= spec.startSpeedKmh
    }

    private fun isTriggerCrossed(
        spec: ActivePerformanceSpec,
        prevSpeed: Float,
        currSpeed: Int
    ): Boolean = when {
        spec.isBraking -> {
            currSpeed < spec.startSpeedKmh ||
                (currSpeed == spec.startSpeedKmh && prevSpeed > spec.startSpeedKmh.toFloat())
        }
        spec.startSpeedKmh == 0 -> currSpeed >= 1
        else -> {
            currSpeed > spec.startSpeedKmh ||
                (currSpeed == spec.startSpeedKmh && prevSpeed < spec.startSpeedKmh.toFloat())
        }
    }

    private fun computeCrossingFraction(
        startSpeed: Float,
        prevSpeed: Float,
        currSpeed: Float
    ): Float {
        val denom = currSpeed - prevSpeed
        if (kotlin.math.abs(denom) < 0.001f) return 0.5f
        return ((startSpeed - prevSpeed) / denom).coerceIn(0f, 1f)
    }

    private fun checkCompletionFraction(
        spec: ActivePerformanceSpec,
        prevSpeed: Float,
        currSpeed: Int,
        prevDist: Double,
        stepDist: Double
    ): Double? {
        val targetDist = spec.targetDistanceMeters
        if (targetDist != null) {
            if (prevDist + stepDist >= targetDist.toDouble()) {
                return if (stepDist > 0.0001) {
                    ((targetDist.toDouble() - prevDist) / stepDist).coerceIn(0.0, 1.0)
                } else 1.0
            }
            return null
        }

        if (spec.isBraking) {
            if (currSpeed <= spec.targetSpeedKmh) {
                val denom = prevSpeed - currSpeed.toFloat()
                return if (denom > 0.001f) {
                    ((prevSpeed - spec.targetSpeedKmh.toFloat()) / denom).toDouble().coerceIn(0.0, 1.0)
                } else 1.0
            }
            return null
        }

        if (currSpeed >= spec.targetSpeedKmh) {
            val denom = currSpeed.toFloat() - prevSpeed
            return if (denom > 0.001f) {
                ((spec.targetSpeedKmh.toFloat() - prevSpeed) / denom).toDouble().coerceIn(0.0, 1.0)
            } else 1.0
        }
        return null
    }

    private fun buildIdleHint(spec: ActivePerformanceSpec): String = when {
        spec.isComprehensive -> "توقف عند الصفر ثم اضغط «بدء الاستعداد» وانطلق لالتقاط الجدول الشامل تلقائياً"
        spec.isBraking -> "اختر «بدء الاستعداد»، تجاوز ${spec.startSpeedKmh} كم/س ثم اكبح حتى ${spec.targetSpeedKmh} كم/س"
        spec.startSpeedKmh == 0 && spec.isQuarterMile -> "توقف عند الصفر ثم اضغط «بدء الاستعداد» وانطلق لمسافة 402 متر"
        spec.startSpeedKmh == 0 -> "توقف عند الصفر ثم اضغط «بدء الاستعداد» وانطلق"
        else -> "اضغط «بدء الاستعداد» للقياس من ${spec.startSpeedKmh} إلى ${spec.targetSpeedKmh} كم/س"
    }

    private fun buildPhaseHint(phase: PerformancePhase, spec: ActivePerformanceSpec): String = when (phase) {
        PerformancePhase.IDLE -> buildIdleHint(spec)
        PerformancePhase.WAITING_PRECONDITION -> when {
            spec.isBraking -> "ارفع السرعة إلى ${spec.startSpeedKmh} كم/س أو أعلى للاستعداد..."
            spec.startSpeedKmh == 0 -> "أوقف السيارة تماماً (0 كم/س) لتفعيل الاستعداد..."
            else -> "اخفض السرعة إلى ${spec.startSpeedKmh} كم/س أو أقل للاستعداد..."
        }
        PerformancePhase.ARMED -> if (spec.isBraking) {
            "جاهز — اكبح بقوة عند عبور ${spec.startSpeedKmh} كم/س!"
        } else {
            "جاهز — انطلق الآن!"
        }
        PerformancePhase.RUNNING -> when {
            spec.isComprehensive -> "جاري التسارع الشامل — يتم تسجيل المراحل تلقائياً حتى 200 كم/س..."
            spec.isBraking -> "جاري قياس الكبح نحو ${spec.targetSpeedKmh} كم/س..."
            spec.isQuarterMile -> "جاري التسارع — المسافة نحو 402m..."
            else -> "جاري القياس نحو ${spec.targetSpeedKmh} كم/س..."
        }
        PerformancePhase.COMPLETED -> "اكتمل الاختبار!"
    }

    private fun persistNewPerformanceRecord(record: PerformanceRunRecord) {
        viewModelScope.launch {
            actionMutex.withLock {
                val existing = userPreferencesRepository.performanceRecords.first()
                val updated = listOf(record) + existing
                userPreferencesRepository.savePerformanceRecords(updated)
            }
        }
    }

    private fun deletePerformanceRecord(recordId: String) {
        viewModelScope.launch {
            actionMutex.withLock {
                val existing = userPreferencesRepository.performanceRecords.first()
                val updated = existing.filterNot { it.id == recordId }
                userPreferencesRepository.savePerformanceRecords(updated)
            }
            val currentLatest = performanceStateFlow.value.latestResult
            if (currentLatest?.id == recordId) {
                performanceStateFlow.value = performanceStateFlow.value.copy(latestResult = null)
            }
            uiNoticeMessage.value = "تم حذف المحاولة من السجل."
        }
    }

    private fun clearPerformanceRecords() {
        val activeVehicleId = vehicleRepository?.activeVehicle?.value?.id ?: 1L
        viewModelScope.launch {
            actionMutex.withLock {
                val existing = userPreferencesRepository.performanceRecords.first()
                userPreferencesRepository.savePerformanceRecords(
                    existing.filterNot { it.vehicleId == activeVehicleId }
                )
            }
            performanceStateFlow.value = performanceStateFlow.value.copy(latestResult = null)
            uiNoticeMessage.value = "تم تصفير سجل أرقام التسارع والكبح للسيارة الحالية."
        }
    }

    // =========================================================================
    // Phase 3: Trips Detail, Delete & Mock Trips Generator
    // =========================================================================

    private fun selectTripForDetail(tripId: Long?) {
        loadSamplesJob?.cancel()
        loadRoutePointsJob?.cancel()
        selectedTripIdFlow.value = tripId
        if (tripId == null) {
            selectedTripSamplesFlow.value = emptyList()
            if (selectedTripMapIdFlow.value == null) {
                selectedTripRoutePointsFlow.value = emptyList()
                isLoadingRoutePointsFlow.value = false
            }
            isLoadingTripSamplesFlow.value = false
            return
        }
        isLoadingTripSamplesFlow.value = true
        isLoadingRoutePointsFlow.value = true
        loadSamplesJob = viewModelScope.launch {
            val samples = tripRepository?.getTripSamples(tripId).orEmpty()
            selectedTripSamplesFlow.value = samples
            isLoadingTripSamplesFlow.value = false
        }
        loadRoutePointsJob = viewModelScope.launch {
            val pts = tripRepository?.getTripRoutePoints(tripId).orEmpty()
            selectedTripRoutePointsFlow.value = pts
            isLoadingRoutePointsFlow.value = false
        }
    }

    private fun openTripMap(tripId: Long) {
        selectedTripMapIdFlow.value = tripId
        selectedTripIdFlow.value = null
        currentDestination.value = CarMindDestination.TRIP_MAP
        if (selectedTripRoutePointsFlow.value.firstOrNull()?.tripId != tripId) {
            loadRoutePointsJob?.cancel()
            isLoadingRoutePointsFlow.value = true
            loadRoutePointsJob = viewModelScope.launch {
                val pts = tripRepository?.getTripRoutePoints(tripId).orEmpty()
                selectedTripRoutePointsFlow.value = pts
                isLoadingRoutePointsFlow.value = false
            }
        }
    }

    private fun closeTripMap() {
        selectedTripMapIdFlow.value = null
        if (currentDestination.value == CarMindDestination.TRIP_MAP) {
            selectedTripsFuelTab.value = TripsFuelTab.TRIPS
            currentDestination.value = CarMindDestination.TRIPS_FUEL
        }
    }

    private fun deleteTripById(tripId: Long) {
        viewModelScope.launch {
            if (selectedTripIdFlow.value == tripId) {
                selectedTripIdFlow.value = null
                selectedTripSamplesFlow.value = emptyList()
            }
            if (selectedTripMapIdFlow.value == tripId) {
                selectedTripMapIdFlow.value = null
                selectedTripRoutePointsFlow.value = emptyList()
                if (currentDestination.value == CarMindDestination.TRIP_MAP) {
                    selectedTripsFuelTab.value = TripsFuelTab.TRIPS
                    currentDestination.value = CarMindDestination.TRIPS_FUEL
                }
            }
            tripRepository?.deleteTrip(tripId)
            uiNoticeMessage.value = "تم حذف الرحلة من السجل."
        }
    }

    private fun generateMockTrips() {
        val repo = tripRepository ?: return
        if (isSeedingMockTripsFlow.value) return
        viewModelScope.launch {
            isSeedingMockTripsFlow.value = true
            try {
                val prefs = preferencesFlow.value
                val activeVeh = vehicleRepository?.activeVehicle?.value
                val count = repo.seedMockTrips(
                    fuelPricePerLiter = activeVeh?.fuelPricePerLiter ?: prefs.fuelPricePerLiter,
                    vehicleName = activeVeh?.name?.ifBlank { prefs.vehicleName } ?: prefs.vehicleName,
                    vehicleId = activeVeh?.id ?: 1L
                )
                uiNoticeMessage.value = "تم توليد ${CarBidi.formatInt(count)} رحلات تجريبية للسيارة الحالية."
            } finally {
                isSeedingMockTripsFlow.value = false
            }
        }
    }

    // =========================================================================
    // Backup Export/Import & Simulated Trips Cleanup
    // =========================================================================

    fun buildBackupJson(): String = CarMindBackupSerializer.exportToJson(
        preferences = preferencesFlow.value,
        dashboardConfig = dashboardConfigFlow.value
    )

    private fun importBackupJson(rawJson: String) {
        viewModelScope.launch {
            val parsed = withContext(dispatcherProvider.default) {
                CarMindBackupSerializer.parseBackupJson(
                    rawJson = rawJson,
                    currentPreferences = preferencesFlow.value
                )
            }
            parsed.fold(
                onSuccess = { payload ->
                    actionMutex.withLock {
                        val p = payload.preferences
                        userPreferencesRepository.setEngineMode(p.engineMode)
                        userPreferencesRepository.setBluetoothConnectionMode(p.bluetoothConnectionMode)
                        userPreferencesRepository.setVehicleName(p.vehicleName)
                        userPreferencesRepository.setPollingIntervalMs(p.pollingIntervalMs)
                        userPreferencesRepository.setAutoReconnect(p.autoReconnect)
                        userPreferencesRepository.setEngineDisplacementLiters(p.engineDisplacementLiters)
                        userPreferencesRepository.setFuelPricePerLiter(p.fuelPricePerLiter)
                        userPreferencesRepository.setMafCalculationMode(p.mafCalculationMode)
                        userPreferencesRepository.setMafVolumetricEfficiencyPercent(p.mafVolumetricEfficiencyPercent)
                        userPreferencesRepository.setMafCalibrationFactor(p.mafCalibrationFactor)
                        userPreferencesRepository.setPinnedSensors(p.pinnedSensorIds)
                        userPreferencesRepository.setAutoStartOnBoot(p.autoStartOnBoot)
                        userPreferencesRepository.setTripResumeGraceMinutes(p.tripResumeGraceMinutes)
                        userPreferencesRepository.setVoiceAlertsEnabled(p.voiceAlertsEnabled)
                        userPreferencesRepository.setCoolantAlertThresholdC(p.coolantAlertThresholdC)
                        userPreferencesRepository.setBatteryLowAlertThresholdV(p.batteryLowAlertThresholdV)
                        userPreferencesRepository.setOverspeedThresholdKmh(p.overspeedThresholdKmh)
                        userPreferencesRepository.setDfcoDetectionEnabled(p.dfcoDetectionEnabled)
                        userPreferencesRepository.setSpeedDistanceSource(p.speedDistanceSource)
                        userPreferencesRepository.saveHomeCards(p.homeCards)
                        userPreferencesRepository.setHomeGridColumns(p.homeGridColumns)
                        userPreferencesRepository.setHomeCardCompact(p.homeCardCompact)
                        userPreferencesRepository.setShowHomeSummaryCard(p.showHomeSummaryCard)
                        userPreferencesRepository.setHomeSummaryMetrics(p.homeSummaryMetricIds)
                        userPreferencesRepository.setGeminiFastModel(p.geminiFastModel)
                        userPreferencesRepository.setGeminiDeepModel(p.geminiDeepModel)
                        userPreferencesRepository.setAiAutoSyncEnabled(p.aiAutoSyncEnabled)
                        userPreferencesRepository.setThemeAccentColorHex(p.themeAccentColorHex)
                        userPreferencesRepository.setAutoLaunchTarget(p.autoLaunchTarget)
                        userPreferencesRepository.setShiftLightWarningRpm(p.shiftLightWarningRpm)
                        userPreferencesRepository.setShiftLightRedlineRpm(p.shiftLightRedlineRpm)
                        userPreferencesRepository.setShiftLightActivationMode(p.shiftLightActivationMode)
                        userPreferencesRepository.setShiftLightDisplayStyle(p.shiftLightDisplayStyle)
                        userPreferencesRepository.setShiftLightFlashColor(p.shiftLightFlashColor)
                        userPreferencesRepository.setShiftLightAudioEnabled(p.shiftLightAudioEnabled)
                        userPreferencesRepository.setFloatingHudEnabled(p.floatingHudEnabled)
                        userPreferencesRepository.setFloatingHudAutoOnDangerOnly(p.floatingHudAutoOnDangerOnly)
                        userPreferencesRepository.setLiteGraphicsMode(p.liteGraphicsMode)
                        userPreferencesRepository.setFloatingHudSensorIds(p.floatingHudSensorIds)
                        userPreferencesRepository.setFloatingHudSize(p.floatingHudSize)
                        userPreferencesRepository.setFloatingHudOpacityPercent(p.floatingHudOpacityPercent)
                        userPreferencesRepository.setFloatingHudLayout(p.floatingHudLayout)
                        userPreferencesRepository.setFloatingHudPositionLocked(p.floatingHudPositionLocked)
                        userPreferencesRepository.setFloatingHudPosition(p.floatingHudPosX, p.floatingHudPosY)
                        userPreferencesRepository.setWarmUpBannerEnabled(p.warmUpBannerEnabled)
                        userPreferencesRepository.setWarmUpTargetTempC(p.warmUpTargetTempC)
                        userPreferencesRepository.setEndOfTripPopupEnabled(p.endOfTripPopupEnabled)
                        userPreferencesRepository.saveConditionalAlertRules(p.conditionalAlertRules)
                        userPreferencesRepository.setSelectedThemeId(p.selectedThemeId)
                        userPreferencesRepository.setCustomThemeConfig(p.customThemeConfig)
                        userPreferencesRepository.saveSavedCustomThemes(p.savedCustomThemes)
                        userPreferencesRepository.setAutoDayNightEnabled(p.autoDayNightEnabled)
                        userPreferencesRepository.setAutoDayThemeId(p.autoDayThemeId)
                        userPreferencesRepository.setAutoNightThemeId(p.autoNightThemeId)
                        userPreferencesRepository.setSunlightBoostActive(p.sunlightBoostActive)
                        userPreferencesRepository.setCarDisplayScale(p.carDisplayScale)
                        userPreferencesRepository.setNavigationLayoutMode(p.navigationLayoutMode)
                        userPreferencesRepository.setHomeCardsStyle(p.homeCardsStyle)
                        userPreferencesRepository.setSurfaceTexture(p.surfaceTexture)
                        userPreferencesRepository.setThemeColorOverrides(
                            accentHex = p.customAccentOverrideHex,
                            needleHex = p.customNeedleOverrideHex,
                            warningHex = p.customWarningOverrideHex,
                            dangerHex = p.customDangerOverrideHex
                        )
                        userPreferencesRepository.setUpdateManifestUrl(p.updateManifestUrl)
                        userPreferencesRepository.setAutoLaunchOnEngineStart(p.autoLaunchOnEngineStart)
                        userPreferencesRepository.setAppFontStyle(p.appFontStyle)
                        userPreferencesRepository.saveCustomDashboardPresets(p.customDashboardPresets)
                        payload.dashboardConfig?.let { dash ->
                            userPreferencesRepository.saveDashboardConfig(dash)
                        }
                    }
                    uiNoticeMessage.value = "تم استيراد النسخة الاحتياطية وتطبيق الإعدادات واللوحة بنجاح."
                },
                onFailure = { err ->
                    uiNoticeMessage.value = err.message ?: "تعذّر قراءة ملف النسخة الاحتياطية."
                }
            )
        }
    }

    private fun deleteSimulatedTrips() {
        val repo = tripRepository ?: return
        val activeVehicleId = vehicleRepository?.activeVehicle?.value?.id
        viewModelScope.launch {
            val selectedDetail = selectedTripIdFlow.value?.let { id ->
                repo.trips.value.firstOrNull { it.id == id }
            }
            val deletedCount = repo.deleteSimulatedTrips(vehicleId = activeVehicleId)
            if (selectedDetail?.isSimulated == true) {
                selectedTripIdFlow.value = null
                selectedTripSamplesFlow.value = emptyList()
                selectedTripRoutePointsFlow.value = emptyList()
            }
            val mapTrip = selectedTripMapIdFlow.value?.let { id ->
                repo.trips.value.firstOrNull { it.id == id }
            }
            if (mapTrip?.isSimulated == true) {
                selectedTripMapIdFlow.value = null
                selectedTripRoutePointsFlow.value = emptyList()
                if (currentDestination.value == CarMindDestination.TRIP_MAP) {
                    selectedTripsFuelTab.value = TripsFuelTab.TRIPS
                    currentDestination.value = CarMindDestination.TRIPS_FUEL
                }
            }
            uiNoticeMessage.value = if (deletedCount > 0) {
                "تم مسح ${CarBidi.formatInt(deletedCount)} رحلة محاكاة مع إبقاء رحلاتك الحقيقية."
            } else {
                "لا توجد رحلات محاكاة لمسحها."
            }
        }
    }

    // =========================================================================
    // Phase 4: Rolling 30s Buffer, Gemini AI Diagnostics & Emergency Capture
    // =========================================================================

    private fun recordEmergencyTelemetryPoint(
        telemetry: VehicleTelemetry,
        derived: DerivedTelemetryMetrics,
        isConnected: Boolean
    ) {
        if (!isConnected) return
        val nowMs = System.currentTimeMillis()
        synchronized(emergencyBufferLock) {
            if (nowMs - lastEmergencyBufferRecordedMs < 900L) return
            lastEmergencyBufferRecordedMs = nowMs
            emergencyTelemetryBuffer.addLast(
                EmergencyTelemetryPoint(
                    timestampMs = nowMs,
                    rpm = telemetry.rpm,
                    speedKmh = telemetry.speed,
                    coolantC = telemetry.coolantTemp,
                    intakeAirTempC = telemetry.intakeAirTemp,
                    stftPercent = telemetry.stft,
                    ltftPercent = telemetry.ltft,
                    mafGs = derived.effectiveMafGramsPerSec,
                    engineLoadPercent = telemetry.engineLoad,
                    throttlePercent = telemetry.throttlePosition,
                    batteryVoltage = telemetry.batteryVoltage,
                    commandedAfr = telemetry.commandedAfr
                )
            )
            val cutoff = nowMs - 32_000L
            while (emergencyTelemetryBuffer.isNotEmpty() &&
                (emergencyTelemetryBuffer.size > 36 || emergencyTelemetryBuffer.first().timestampMs < cutoff)
            ) {
                emergencyTelemetryBuffer.removeFirst()
            }
        }
    }

    private fun fetchGeminiModels() {
        val client = geminiApiClient ?: return
        if (aiTransientFlow.value.isFetchingModels) return
        val apiKey = preferencesFlow.value.geminiApiKey
        viewModelScope.launch {
            aiTransientFlow.value = aiTransientFlow.value.copy(
                isFetchingModels = true,
                modelsFetchMessage = null
            )
            val res = client.fetchAvailableModels(apiKey)
            res.fold(
                onSuccess = { models ->
                    aiTransientFlow.value = aiTransientFlow.value.copy(
                        availableModels = models,
                        isFetchingModels = false,
                        modelsFetchMessage = "تم جلب ${CarBidi.formatInt(models.size)} موديلاً متاحاً من مفتاحك."
                    )
                    uiNoticeMessage.value = "تم تحديث قائمة موديلات Gemini (${CarBidi.formatInt(models.size)} موديل)."
                },
                onFailure = { err ->
                    val msg = err.message ?: "تعذّر جلب الموديلات من Gemini."
                    aiTransientFlow.value = aiTransientFlow.value.copy(
                        isFetchingModels = false,
                        modelsFetchMessage = msg
                    )
                    uiNoticeMessage.value = msg
                }
            )
        }
    }

    private fun testGeminiConnection() {
        val client = geminiApiClient ?: return
        if (aiTransientFlow.value.isTestingConnection) return
        val prefs = preferencesFlow.value
        viewModelScope.launch {
            aiTransientFlow.value = aiTransientFlow.value.copy(
                isTestingConnection = true,
                connectionTestMessage = null,
                connectionTestSuccess = null,
                dualConnectionTestResult = null
            )
            val res = client.testBothModels(
                apiKey = prefs.geminiApiKey,
                fastModelId = prefs.geminiFastModel,
                deepModelId = prefs.geminiDeepModel
            )
            res.fold(
                onSuccess = { dual ->
                    val summaryMsg = buildString {
                        append(if (dual.fastSuccess) "✅ السريع" else "❌ السريع")
                        append(" (${CarBidi.isolateLtr(dual.fastModelId)})")
                        if (dual.fastLatencyMs > 0L) {
                            append(" • ${CarBidi.isolateLtr("${dual.fastLatencyMs} ms")}")
                        }
                        if (!dual.fastSuccess) append(": ${dual.fastMessage}")
                        append("\n")
                        append(if (dual.deepSuccess) "✅ العميق" else "❌ العميق")
                        append(" (${CarBidi.isolateLtr(dual.deepModelId)})")
                        if (dual.deepLatencyMs > 0L) {
                            append(" • ${CarBidi.isolateLtr("${dual.deepLatencyMs} ms")}")
                        }
                        if (!dual.deepSuccess) append(": ${dual.deepMessage}")
                    }
                    aiTransientFlow.value = aiTransientFlow.value.copy(
                        isTestingConnection = false,
                        connectionTestMessage = summaryMsg,
                        connectionTestSuccess = dual.anySuccess,
                        dualConnectionTestResult = dual
                    )
                },
                onFailure = { err ->
                    aiTransientFlow.value = aiTransientFlow.value.copy(
                        isTestingConnection = false,
                        connectionTestMessage = err.message ?: "فشل اختبار الاتصال بـ Gemini.",
                        connectionTestSuccess = false,
                        dualConnectionTestResult = null
                    )
                }
            )
        }
    }

    private fun analyzeTripWithAi(tripId: Long) {
        val client = geminiApiClient ?: return
        val reportRepo = aiReportRepository ?: return
        val tripRepo = tripRepository ?: return
        if (aiTransientFlow.value.analyzingTripId != null) return

        val prefs = preferencesFlow.value
        if (prefs.geminiApiKey.isBlank()) {
            uiNoticeMessage.value = "يرجى إدخال مفتاح Gemini API في الإعدادات أولاً."
            return
        }
        val trip = tripRepo.trips.value.firstOrNull { it.id == tripId } ?: return

        viewModelScope.launch {
            aiTransientFlow.value = aiTransientFlow.value.copy(analyzingTripId = tripId)
            try {
                val samples = tripRepo.getTripSamples(tripId)
                val res = client.analyzeTrip(
                    apiKey = prefs.geminiApiKey,
                    modelId = prefs.geminiFastModel,
                    trip = trip,
                    preferences = prefs,
                    samples = samples
                )
                res.fold(
                    onSuccess = { output ->
                        val record = AiReportRecord(
                            vehicleId = trip.vehicleId,
                            type = AiReportType.TRIP,
                            tripId = trip.id,
                            title = "تحليل رحلة • ${CarBidi.formatDecimal(trip.distanceKm, 1)} ${CarBidi.isolateLtr("km")}",
                            severity = output.severity,
                            reportText = output.reportText,
                            modelUsed = output.modelUsed,
                            createdAtMs = System.currentTimeMillis(),
                            status = AiReportStatus.COMPLETED
                        )
                        val insertedId = reportRepo.insertReport(record)
                        tripRepo.markTripAiAnalyzed(trip.id, true)
                        uiNoticeMessage.value = "تم تحليل الرحلة وحفظ التقرير (${record.severity.titleArabic})."
                        if (selectedTripIdFlow.value != trip.id) {
                            aiTransientFlow.value = aiTransientFlow.value.copy(
                                selectedReportForDetail = record.copy(id = insertedId)
                            )
                        }
                    },
                    onFailure = { err ->
                        uiNoticeMessage.value = err.message ?: "تعذّر تحليل الرحلة عبر Gemini."
                    }
                )
            } finally {
                aiTransientFlow.value = aiTransientFlow.value.copy(analyzingTripId = null)
            }
        }
    }

    private fun generateComprehensiveAiReport(tripCount: Int) {
        val client = geminiApiClient ?: return
        val reportRepo = aiReportRepository ?: return
        val tripRepo = tripRepository ?: return
        if (aiTransientFlow.value.isGeneratingComprehensive) return

        val prefs = preferencesFlow.value
        if (prefs.geminiApiKey.isBlank()) {
            uiNoticeMessage.value = "يرجى إدخال مفتاح Gemini API في الإعدادات أولاً."
            return
        }
        val activeVehicleId = vehicleRepository?.activeVehicle?.value?.id ?: 1L
        val allTrips = tripRepo.trips.value.filter { it.vehicleId == activeVehicleId }
        if (allTrips.isEmpty()) {
            uiNoticeMessage.value = "لا توجد رحلات محفوظة لهذه السيارة لإنشاء التقرير الشامل."
            return
        }

        val safeCount = tripCount.coerceIn(1, 30)
        viewModelScope.launch {
            aiTransientFlow.value = aiTransientFlow.value.copy(isGeneratingComprehensive = true)
            try {
                val res = client.analyzeComprehensive(
                    apiKey = prefs.geminiApiKey,
                    modelId = prefs.geminiDeepModel,
                    trips = allTrips,
                    requestedCount = safeCount,
                    preferences = prefs
                )
                res.fold(
                    onSuccess = { output ->
                        val actualCount = minOf(safeCount, allTrips.size)
                        val record = AiReportRecord(
                            vehicleId = activeVehicleId,
                            type = AiReportType.COMPREHENSIVE,
                            tripId = null,
                            title = "تقرير صحة السيارة الشامل (آخر ${CarBidi.formatInt(actualCount)} رحلة)",
                            severity = output.severity,
                            reportText = output.reportText,
                            modelUsed = output.modelUsed,
                            createdAtMs = System.currentTimeMillis(),
                            status = AiReportStatus.COMPLETED
                        )
                        val id = reportRepo.insertReport(record)
                        aiTransientFlow.value = aiTransientFlow.value.copy(
                            selectedReportForDetail = record.copy(id = id)
                        )
                        uiNoticeMessage.value = "تم إنشاء التقرير الشامل وحفظه في الأرشيف."
                    },
                    onFailure = { err ->
                        uiNoticeMessage.value = err.message ?: "تعذّر إنشاء التقرير الشامل."
                    }
                )
            } finally {
                aiTransientFlow.value = aiTransientFlow.value.copy(isGeneratingComprehensive = false)
            }
        }
    }

    private fun deleteAiReport(reportId: Long) {
        val reportRepo = aiReportRepository ?: return
        viewModelScope.launch {
            reportRepo.deleteReport(reportId)
            if (aiTransientFlow.value.selectedReportForDetail?.id == reportId) {
                aiTransientFlow.value = aiTransientFlow.value.copy(selectedReportForDetail = null)
            }
            uiNoticeMessage.value = "تم حذف التقرير من الأرشيف."
        }
    }

    private fun deleteAllAiReports() {
        val reportRepo = aiReportRepository ?: return
        val activeVehicleId = vehicleRepository?.activeVehicle?.value?.id
        viewModelScope.launch {
            reportRepo.deleteAllReports(activeVehicleId)
            aiTransientFlow.value = aiTransientFlow.value.copy(selectedReportForDetail = null)
            uiNoticeMessage.value = "تم مسح أرشيف تقارير الذكاء الاصطناعي بالكامل."
        }
    }

    private fun deleteEmergencyCapture(captureId: Long) {
        val reportRepo = aiReportRepository ?: return
        viewModelScope.launch {
            reportRepo.deleteEmergencyCapture(captureId)
            uiNoticeMessage.value = "تم حذف لقطة الطوارئ المعلّقة."
        }
    }

    private fun openEmergencyCaptureModal() {
        val nowMs = System.currentTimeMillis()
        pendingEmergencyCaptureId = null
        val points = synchronized(emergencyBufferLock) {
            emergencyTelemetryBuffer.toList()
        }
        val activeDtcs = dtcUiStateFlow.value.lastScanResult?.let { scan ->
            (scan.confirmed + scan.pending).map { it.code }.distinct()
        }.orEmpty()
        val snapshotJson = EmergencySnapshotSerializer.toCompactJson(
            points = points,
            dtcCodes = activeDtcs,
            capturedAtMs = nowMs
        )
        viewModelScope.launch {
            emergencyCaptureManager?.discardCurrentRecording()
        }
        aiTransientFlow.value = aiTransientFlow.value.copy(
            emergencyDraft = EmergencyDraftState(
                capturedAtMs = nowMs,
                snapshotJson = snapshotJson,
                sampleCount = points.size,
                dtcCodes = activeDtcs,
                userNote = "",
                completedReport = null,
                savedOfflinePending = false,
                errorMessage = null,
                isNetworkMissing = false
            )
        )
    }

    private fun triggerInstantEmergencyCheckNoVoice() {
        openEmergencyCaptureModal()
        submitEmergencyCapture(forceWithoutAudio = true)
    }

    private fun closeEmergencyCaptureModal() {
        val draft = aiTransientFlow.value.emergencyDraft
        val shouldDiscardAudio = draft != null &&
            draft.completedReport == null &&
            !draft.savedOfflinePending
        if (shouldDiscardAudio) {
            viewModelScope.launch {
                emergencyCaptureManager?.discardCurrentRecording()
            }
        }
        pendingEmergencyCaptureId = null
        aiTransientFlow.value = aiTransientFlow.value.copy(emergencyDraft = null)
    }

    private fun submitEmergencyCapture(forceWithoutAudio: Boolean = false) {
        val draft = aiTransientFlow.value.emergencyDraft ?: return
        val reportRepo = aiReportRepository ?: return
        if (aiTransientFlow.value.isSubmittingEmergency) return

        viewModelScope.launch {
            aiTransientFlow.value = aiTransientFlow.value.copy(
                isSubmittingEmergency = true,
                emergencyDraft = draft.copy(errorMessage = null, savedOfflinePending = false)
            )
            try {
                val recorder = emergencyCaptureManager
                val audioPath = if (!forceWithoutAudio && recorder != null) {
                    if (recorder.recordingState.value.isRecording) {
                        recorder.stopRecording()
                    } else {
                        recorder.recordingState.value.recordedFilePath
                    }
                } else null

                val activeVehicleId = vehicleRepository?.activeVehicle?.value?.id ?: 1L
                val existingId = pendingEmergencyCaptureId
                val capture = EmergencyCaptureRecord(
                    id = existingId ?: 0L,
                    vehicleId = activeVehicleId,
                    capturedAtMs = draft.capturedAtMs,
                    audioFilePath = audioPath,
                    userNote = draft.userNote.trim(),
                    telemetrySnapshotJson = draft.snapshotJson,
                    dtcCodes = draft.dtcCodes,
                    status = EmergencyCaptureStatus.PENDING,
                    reportId = null
                )
                val captureId = existingId ?: reportRepo.insertEmergencyCapture(capture).also {
                    pendingEmergencyCaptureId = it
                }
                val savedCapture = capture.copy(id = captureId)

                val prefs = preferencesFlow.value
                val hasNetwork = aiSyncManager?.isNetworkCurrentlyAvailable() == true
                if (prefs.geminiApiKey.isBlank()) {
                    aiTransientFlow.value = aiTransientFlow.value.copy(
                        emergencyDraft = draft.copy(
                            savedOfflinePending = true,
                            isNetworkMissing = false,
                            errorMessage = "مفتاح Gemini API غير مضبوط في الإعدادات — تم حفظ اللقطة في الأرشيف."
                        )
                    )
                    uiNoticeMessage.value = "تم حفظ اللقطة محلياً (أضف مفتاح Gemini ثم اضغط مزامنة المعلّق)."
                    return@launch
                }

                if (!hasNetwork) {
                    aiTransientFlow.value = aiTransientFlow.value.copy(
                        emergencyDraft = draft.copy(
                            savedOfflinePending = true,
                            isNetworkMissing = true,
                            errorMessage = null
                        )
                    )
                    uiNoticeMessage.value = "لا يوجد اتصال بالإنترنت — حُفظت اللقطة للمزامنة التلقائية فور عودة الشبكة."
                    return@launch
                }

                val client = geminiApiClient ?: run {
                    aiTransientFlow.value = aiTransientFlow.value.copy(
                        emergencyDraft = draft.copy(
                            savedOfflinePending = false,
                            isNetworkMissing = false,
                            errorMessage = "خدمة الذكاء الاصطناعي غير مهيّأة حالياً."
                        )
                    )
                    return@launch
                }

                val audioBytes = if (forceWithoutAudio) null else recorder?.readAudioBytes(audioPath)
                val res = client.analyzeEmergency(
                    apiKey = prefs.geminiApiKey,
                    modelId = prefs.geminiDeepModel,
                    capture = savedCapture,
                    audioBytes = audioBytes,
                    preferences = prefs
                )
                res.fold(
                    onSuccess = { output ->
                        val titleText = if (draft.userNote.isNotBlank()) {
                            "طوارئ: ${draft.userNote.trim().take(44)}"
                        } else {
                            "فحص طوارئ فوري"
                        }
                        val report = AiReportRecord(
                            vehicleId = activeVehicleId,
                            type = AiReportType.EMERGENCY,
                            tripId = null,
                            title = titleText,
                            severity = output.severity,
                            reportText = output.reportText,
                            modelUsed = output.modelUsed,
                            createdAtMs = System.currentTimeMillis(),
                            status = AiReportStatus.COMPLETED
                        )
                        val reportId = reportRepo.insertReport(report)
                        val savedReport = report.copy(id = reportId)
                        reportRepo.markEmergencyCaptureSent(captureId = captureId, reportId = reportId)
                        pendingEmergencyCaptureId = null
                        if (!audioPath.isNullOrBlank()) {
                            runCatching { File(audioPath).delete() }
                        }
                        aiTransientFlow.value = aiTransientFlow.value.copy(
                            emergencyDraft = draft.copy(
                                completedReport = savedReport,
                                savedOfflinePending = false,
                                isNetworkMissing = false,
                                errorMessage = null
                            )
                        )
                        uiNoticeMessage.value = "اكتمل التشخيص الفوري وحُفظ في الأرشيف."
                    },
                    onFailure = { err ->
                        val stillOnline = aiSyncManager?.isNetworkCurrentlyAvailable() == true
                        val reason = err.message?.takeIf { it.isNotBlank() } ?: "تعذّر الحصول على استجابة من خادم Gemini"
                        aiTransientFlow.value = aiTransientFlow.value.copy(
                            emergencyDraft = draft.copy(
                                savedOfflinePending = !stillOnline,
                                isNetworkMissing = !stillOnline,
                                errorMessage = reason
                            )
                        )
                        uiNoticeMessage.value = if (stillOnline) {
                            "تعذّر التحليل الفوري: $reason"
                        } else {
                            "انقطع الإنترنت — حُفظت اللقطة للمزامنة التلقائية."
                        }
                    }
                )
            } finally {
                aiTransientFlow.value = aiTransientFlow.value.copy(isSubmittingEmergency = false)
            }
        }
    }

    // =========================================================================
    // Phase 5: Multi-Vehicle Profiles & Maintenance Management
    // =========================================================================

    private fun selectActiveVehicle(vehicleId: Long) {
        val repo = vehicleRepository ?: return
        viewModelScope.launch {
            val selected = repo.selectActiveVehicle(vehicleId) ?: return@launch
            syncVehicleSpecsToPreferences(selected, applyMacAddress = true)
            selectedTripIdFlow.value = null
            selectedTripMapIdFlow.value = null
            selectedTripSamplesFlow.value = emptyList()
            selectedTripRoutePointsFlow.value = emptyList()
            performanceStateFlow.value = performanceStateFlow.value.copy(latestResult = null)
            uiNoticeMessage.value = "تم التبديل إلى سيارة «${selected.name}»."
        }
    }

    private fun saveVehicleProfile(profile: VehicleProfile) {
        val repo = vehicleRepository ?: return
        viewModelScope.launch {
            val currentActiveId = repo.activeVehicle.value.id
            val isNew = profile.id <= 0L
            val savedId = repo.saveVehicle(profile)
            if (profile.isActive || savedId == currentActiveId) {
                val active = repo.activeVehicle.value
                syncVehicleSpecsToPreferences(active, applyMacAddress = !profile.obdMacAddress.isNullOrBlank())
            }
            uiNoticeMessage.value = if (isNew) {
                "تمت إضافة السيارة «${profile.name.ifBlank { "سيارة جديدة" }}»."
            } else {
                "تم حفظ تعديلات السيارة «${profile.name}»."
            }
        }
    }

    private fun deleteVehicleProfile(vehicleId: Long) {
        val repo = vehicleRepository ?: return
        viewModelScope.launch {
            val deleted = repo.deleteVehicle(vehicleId)
            if (deleted) {
                val active = repo.activeVehicle.value
                syncVehicleSpecsToPreferences(active, applyMacAddress = !active.obdMacAddress.isNullOrBlank())
                selectedTripIdFlow.value = null
                selectedTripMapIdFlow.value = null
                selectedTripSamplesFlow.value = emptyList()
                selectedTripRoutePointsFlow.value = emptyList()
                uiNoticeMessage.value = "تم حذف ملف السيارة والتبديل إلى «${active.name}»."
            } else {
                uiNoticeMessage.value = "يجب الإبقاء على سيارة واحدة على الأقل."
            }
        }
    }

    private fun updateVehicleOdometer(odometerKm: Float) {
        val repo = vehicleRepository ?: return
        viewModelScope.launch {
            val activeId = repo.activeVehicle.value.id
            repo.updateOdometer(activeId, odometerKm.toDouble().coerceAtLeast(0.0))
            uiNoticeMessage.value = "تم تحديث عدّاد المسافات الحالي."
        }
    }

    private suspend fun syncVehicleSpecsToPreferences(
        vehicle: VehicleProfile,
        applyMacAddress: Boolean
    ) {
        actionMutex.withLock {
            userPreferencesRepository.setVehicleName(vehicle.name)
            userPreferencesRepository.setEngineDisplacementLiters(vehicle.engineDisplacementLiters)
            userPreferencesRepository.setFuelPricePerLiter(vehicle.fuelPricePerLiter)
            userPreferencesRepository.setCoolantAlertThresholdC(vehicle.coolantAlertThresholdC)
            userPreferencesRepository.setBatteryLowAlertThresholdV(vehicle.batteryLowAlertThresholdV)
            val mac = vehicle.obdMacAddress
            if (applyMacAddress && !mac.isNullOrBlank()) {
                userPreferencesRepository.setLastConnectedDevice(
                    address = mac,
                    name = vehicle.name
                )
            }
        }
    }

    private fun saveMaintenanceReminder(reminder: MaintenanceReminder) {
        val repo = maintenanceRepository ?: return
        val activeVehicleId = vehicleRepository?.activeVehicle?.value?.id ?: 1L
        viewModelScope.launch {
            val target = reminder.copy(
                vehicleId = if (reminder.vehicleId > 0L) reminder.vehicleId else activeVehicleId
            )
            repo.saveReminder(target)
            uiNoticeMessage.value = "تم حفظ تذكير الصيانة «${target.title}»."
        }
    }

    private fun deleteMaintenanceReminder(reminderId: Long) {
        val repo = maintenanceRepository ?: return
        viewModelScope.launch {
            repo.deleteReminder(reminderId)
            uiNoticeMessage.value = "تم حذف تذكير الصيانة."
        }
    }

    private fun markMaintenanceServiced(action: CarMindAction.MarkMaintenanceServiced) {
        val repo = maintenanceRepository ?: return
        val activeVehicle = vehicleRepository?.activeVehicle?.value
        viewModelScope.launch {
            val nowMs = System.currentTimeMillis()
            val odoDouble = action.odometerKm.toDouble().coerceAtLeast(0.0)
            repo.markReminderServiced(
                reminderId = action.reminderId,
                doneAtMs = nowMs,
                currentOdometerKm = odoDouble,
                costSar = action.costSar,
                shopName = action.shopName,
                notes = action.notes
            )
            if (activeVehicle != null && odoDouble > activeVehicle.odometerKm) {
                vehicleRepository?.updateOdometer(activeVehicle.id, odoDouble)
            }
            uiNoticeMessage.value = "تم تحديث التذكير وتسجيل الصيانة في سجل المصاريف."
        }
    }

    private fun saveMaintenanceLog(log: MaintenanceLog) {
        val repo = maintenanceRepository ?: return
        val activeVehicle = vehicleRepository?.activeVehicle?.value
        val activeVehicleId = activeVehicle?.id ?: 1L
        viewModelScope.launch {
            val target = log.copy(
                vehicleId = if (log.vehicleId > 0L) log.vehicleId else activeVehicleId
            )
            repo.saveLog(target)
            if (activeVehicle != null && target.odometerKm > activeVehicle.odometerKm) {
                vehicleRepository?.updateOdometer(activeVehicle.id, target.odometerKm)
            }
            uiNoticeMessage.value = "تم حفظ سجل الصيانة والمصروف بنجاح."
        }
    }

    private fun deleteMaintenanceLog(logId: Long) {
        val repo = maintenanceRepository ?: return
        viewModelScope.launch {
            repo.deleteLog(logId)
            uiNoticeMessage.value = "تم حذف سجل المصروف."
        }
    }

    // =========================================================================
    // Batch 2: Dashboard Templates, Sport Mode, Shift Light, Warm-Up,
    // End-of-Trip Popup, Auto-Launch & Conditional Alerts
    // =========================================================================

    private fun addDashboardPageFromTemplate(templateId: DashboardTemplateId) {
        val newPage = DashboardTemplates.createPageFromTemplate(
            templateId = templateId,
            accentColorHex = preferencesFlow.value.themeAccentColorHex
        )
        updateDashboardConfig { config ->
            config.copy(
                activePageId = newPage.id,
                pages = config.pages + newPage
            )
        }
        uiNoticeMessage.value = "تمت إضافة صفحة «${newPage.title}» بنجاح."
    }

    private fun toggleSportMode() {
        val current = sportModeFlow.value
        if (!current.isActive) {
            val prevDest = currentDestination.value
            val prevPageId = dashboardConfigFlow.value.activePageId
            val existingSport = dashboardConfigFlow.value.pages.firstOrNull { DashboardTemplates.isSportPage(it) }
            val sportPageId = if (existingSport != null) {
                existingSport.id
            } else {
                val created = DashboardTemplates.createPageFromTemplate(DashboardTemplateId.SPORT_RACING)
                updateDashboardConfig { cfg ->
                    cfg.copy(
                        activePageId = created.id,
                        pages = cfg.pages + created
                    )
                }
                created.id
            }
            if (existingSport != null) {
                selectDashboardPage(sportPageId)
            }
            sportModeFlow.value = SportModeState(
                isActive = true,
                previousDestination = prevDest,
                previousDashboardPageId = prevPageId,
                peakRpm = 0,
                peakSpeedKmh = 0,
                peakPowerHp = 0f
            )
            currentDestination.value = CarMindDestination.DASHBOARD
            conditionalAlertEngine?.setSportModeActive(true)
            floatingHudOverlayManager?.setSportModeActive(true)
            uiNoticeMessage.value = "تم تفعيل مود السبورت 🏎️ — استطلاع عالي السرعة وShift Light نشط."
        } else {
            sportModeFlow.value = SportModeState(isActive = false)
            conditionalAlertEngine?.setSportModeActive(false)
            floatingHudOverlayManager?.setSportModeActive(false)
            val prevPage = current.previousDashboardPageId
            if (!prevPage.isNullOrBlank()) {
                updateDashboardConfig { cfg ->
                    if (cfg.pages.any { it.id == prevPage }) cfg.copy(activePageId = prevPage) else cfg
                }
            }
            current.previousDestination?.let { prevDest ->
                currentDestination.value = prevDest
            }
            uiNoticeMessage.value = "تم إيقاف مود السبورت والعودة للوضع الطبيعي."
        }
    }

    private fun computeShiftLightState(
        prefs: CarMindPreferences,
        telemetry: VehicleTelemetry,
        isConnected: Boolean,
        destination: CarMindDestination,
        isSportModeActive: Boolean
    ): ShiftLightUiState {
        val visible = isConnected && (
            isSportModeActive || when (prefs.shiftLightActivationMode) {
                ShiftLightActivationMode.PERFORMANCE_AND_SPORT ->
                    destination == CarMindDestination.PERFORMANCE || isSportModeActive
                ShiftLightActivationMode.PERFORMANCE_ONLY ->
                    destination == CarMindDestination.PERFORMANCE
                ShiftLightActivationMode.DASHBOARD_AND_PERFORMANCE ->
                    destination == CarMindDestination.DASHBOARD || destination == CarMindDestination.PERFORMANCE
                ShiftLightActivationMode.OFF -> false
            }
        )
        val warnRpm = prefs.shiftLightWarningRpm
        val redlineRpm = prefs.shiftLightRedlineRpm.coerceAtLeast(warnRpm + 200)
        val startRpm = (warnRpm - 1400).coerceAtLeast(2200)
        val progress = ((telemetry.rpm - startRpm).toFloat() / (redlineRpm - startRpm).coerceAtLeast(400).toFloat())
            .coerceIn(0f, 1f)

        return ShiftLightUiState(
            isVisible = visible,
            currentRpm = telemetry.rpm,
            warningRpm = warnRpm,
            redlineRpm = redlineRpm,
            startRpm = startRpm,
            progress = progress,
            isWarningZone = visible && telemetry.rpm >= warnRpm,
            isRedlineFlashing = visible && telemetry.rpm >= redlineRpm,
            displayStyle = prefs.shiftLightDisplayStyle,
            flashColorHex = prefs.shiftLightFlashColor.hex
        )
    }

    private fun observeBatch2Lifecycle() {
        viewModelScope.launch(dispatcherProvider.default) {
            combine(
                activeConnectionState,
                activeTelemetry,
                activeUnsupportedSensorIds,
                preferencesFlow,
                combine(
                    currentDestination,
                    tripRecorderManager?.liveTripState ?: flowOf(LiveTripState()),
                    sportModeFlow.map { it.isActive }.distinctUntilChanged()
                ) { dest, liveTrip, sportActive -> Triple(dest, liveTrip, sportActive) }
            ) { conn, tel, unsupported, prefs, (dest, liveTrip, sportActive) ->
                Batch2Tick(conn, tel, unsupported, prefs, dest, liveTrip, sportActive)
            }.collect { tick ->
                val isConnected = tick.conn is ObdConnectionState.Connected

                // 1. Sport Mode Peak Tracking
                if (tick.sportActive && isConnected) {
                    val derived = TelemetryAnalytics.compute(tick.tel, tick.prefs, true)
                    val cur = sportModeFlow.value
                    val nextRpm = maxOf(cur.peakRpm, tick.tel.rpm)
                    val nextSpeed = maxOf(cur.peakSpeedKmh, tick.tel.speed)
                    val nextHp = maxOf(cur.peakPowerHp, derived.estimatedPowerHp)
                    if (nextRpm != cur.peakRpm || nextSpeed != cur.peakSpeedKmh || nextHp != cur.peakPowerHp) {
                        sportModeFlow.value = cur.copy(
                            peakRpm = nextRpm,
                            peakSpeedKmh = nextSpeed,
                            peakPowerHp = nextHp
                        )
                    }
                }

                // 2. Shift Light Audio Beep at Redline
                val shiftState = computeShiftLightState(
                    prefs = tick.prefs,
                    telemetry = tick.tel,
                    isConnected = isConnected,
                    destination = tick.dest,
                    isSportModeActive = tick.sportActive
                )
                if (shiftState.isRedlineFlashing &&
                    tick.prefs.shiftLightAudioEnabled &&
                    !isAlertsMuted.value &&
                    !isEditingUiOpen.value &&
                    tick.dest != CarMindDestination.SETTINGS
                ) {
                    val now = System.currentTimeMillis()
                    if (now - lastShiftLightBeepMs >= SHIFT_LIGHT_AUDIO_COOLDOWN_MS) {
                        lastShiftLightBeepMs = now
                        alertTonePlayer?.playTone(AlertToneType.BEEP)
                    }
                }

                // 3. Smart Warm-Up Banner State Machine
                updateWarmUpBannerState(
                    isConnected = isConnected,
                    telemetry = tick.tel,
                    prefs = tick.prefs,
                    unsupportedSensorIds = tick.unsupported,
                    liveTripPhase = tick.liveTrip.phase
                )
            }
        }
    }

    private fun updateWarmUpBannerState(
        isConnected: Boolean,
        telemetry: VehicleTelemetry,
        prefs: CarMindPreferences,
        unsupportedSensorIds: Set<String>,
        liveTripPhase: TripRecorderPhase
    ) {
        if (!isConnected) {
            warmUpCompletedForTrip = false
            warmUpWasWarming = false
            warmUpReadyDismissJob?.cancel()
            warmUpReadyDismissJob = null
            warmUpBannerFlow.value = WarmUpBannerState(phase = WarmUpBannerPhase.HIDDEN)
            lastTripPhaseForWarmUp = TripRecorderPhase.IDLE
            return
        }

        if (liveTripPhase == TripRecorderPhase.RECORDING && lastTripPhaseForWarmUp == TripRecorderPhase.IDLE) {
            warmUpCompletedForTrip = false
            warmUpWasWarming = false
        }
        lastTripPhaseForWarmUp = liveTripPhase

        if (!prefs.warmUpBannerEnabled) {
            warmUpReadyDismissJob?.cancel()
            warmUpReadyDismissJob = null
            warmUpBannerFlow.value = WarmUpBannerState(phase = WarmUpBannerPhase.HIDDEN)
            return
        }

        if (SensorCatalog.ID_COOLANT in unsupportedSensorIds || telemetry.coolantTemp <= 0) {
            if (warmUpBannerFlow.value.phase == WarmUpBannerPhase.WARMING) {
                warmUpBannerFlow.value = WarmUpBannerState(phase = WarmUpBannerPhase.HIDDEN)
            }
            return
        }

        if (warmUpCompletedForTrip) return

        val target = prefs.warmUpTargetTempC
        if (telemetry.coolantTemp < target) {
            if (telemetry.rpm > 300) {
                warmUpWasWarming = true
                val progress = ((telemetry.coolantTemp - 20f) / (target - 20f).coerceAtLeast(10f))
                    .coerceIn(0.05f, 0.99f)
                warmUpBannerFlow.value = WarmUpBannerState(
                    phase = WarmUpBannerPhase.WARMING,
                    currentTempC = telemetry.coolantTemp,
                    targetTempC = target,
                    progress = progress
                )
            } else if (warmUpBannerFlow.value.phase == WarmUpBannerPhase.WARMING) {
                warmUpBannerFlow.value = WarmUpBannerState(phase = WarmUpBannerPhase.HIDDEN)
            }
        } else {
            warmUpCompletedForTrip = true
            if (warmUpWasWarming) {
                warmUpWasWarming = false
                warmUpBannerFlow.value = WarmUpBannerState(
                    phase = WarmUpBannerPhase.READY,
                    currentTempC = telemetry.coolantTemp,
                    targetTempC = target,
                    progress = 1f
                )
                warmUpReadyDismissJob?.cancel()
                warmUpReadyDismissJob = viewModelScope.launch {
                    delay(WARM_UP_READY_DISPLAY_MS)
                    if (warmUpBannerFlow.value.phase == WarmUpBannerPhase.READY) {
                        warmUpBannerFlow.value = WarmUpBannerState(phase = WarmUpBannerPhase.HIDDEN)
                    }
                }
            }
        }
    }

    private fun observeEndOfTripPopup() {
        val liveTripFlow = tripRecorderManager?.liveTripState ?: return
        viewModelScope.launch {
            var lastPhase = TripRecorderPhase.IDLE
            liveTripFlow.collect { live ->
                val prefs = preferencesFlow.value
                when (live.phase) {
                    TripRecorderPhase.PAUSED_WAITING_RESUME -> {
                        if (lastPhase != TripRecorderPhase.PAUSED_WAITING_RESUME &&
                            live.distanceKm >= 0.5f &&
                            prefs.endOfTripPopupEnabled
                        ) {
                            showEndOfTripPopup(live, prefs.tripResumeGraceMinutes)
                        }
                    }

                    TripRecorderPhase.RECORDING,
                    TripRecorderPhase.IDLE -> {
                        if (endOfTripPopupFlow.value != null) {
                            endOfTripPopupJob?.cancel()
                            endOfTripPopupJob = null
                            endOfTripPopupFlow.value = null
                        }
                    }
                }
                lastPhase = live.phase
            }
        }
    }

    private fun showEndOfTripPopup(live: LiveTripState, graceMinutes: Int) {
        endOfTripPopupJob?.cancel()
        val initial = EndOfTripPopupState(
            distanceKm = live.distanceKm,
            durationSeconds = live.durationSeconds,
            fuelCostSar = live.fuelCostSar,
            avgFuelEconomyKmPerL = live.avgFuelEconomyKmPerL,
            healthStatus = live.liveHealthStatus,
            graceMinutes = graceMinutes,
            remainingSeconds = END_OF_TRIP_POPUP_SECONDS,
            remainingProgress = 1f
        )
        endOfTripPopupFlow.value = initial
        endOfTripPopupJob = viewModelScope.launch {
            val totalMs = END_OF_TRIP_POPUP_SECONDS * 1000L
            var elapsedMs = 0L
            val stepMs = 100L
            while (elapsedMs < totalMs) {
                delay(stepMs)
                elapsedMs += stepMs
                val remainingMs = (totalMs - elapsedMs).coerceAtLeast(0L)
                val secLeft = ((remainingMs + 999L) / 1000L).toInt()
                val frac = (remainingMs.toFloat() / totalMs.toFloat()).coerceIn(0f, 1f)
                val current = endOfTripPopupFlow.value ?: break
                endOfTripPopupFlow.value = current.copy(
                    remainingSeconds = secLeft,
                    remainingProgress = frac
                )
            }
            endOfTripPopupFlow.value = null
        }
    }

    /**
     * Keeps high-priority dynamic readings (RPM, Speed, MAF, Throttle, Load, Fuel Economy, Boost)
     * at 0ms instantaneous refresh while batching slow thermal/electrical/trim sensors every 500ms.
     */
    private fun batchSlowSensorsForUi(source: Flow<VehicleTelemetry>): Flow<VehicleTelemetry> =
        kotlinx.coroutines.flow.flow {
            var lastSlowCommitElapsedMs = 0L
            var slowCarry = VehicleTelemetry()
            var hasEmittedOnce = false
            source.collect { incoming ->
                val nowElapsed = System.nanoTime() / 1_000_000L
                val shouldCommitSlow = !hasEmittedOnce ||
                    incoming.timestampMillis == 0L ||
                    (nowElapsed - lastSlowCommitElapsedMs >= SLOW_UI_SENSOR_BATCH_MS) ||
                    (incoming.rpm == 0 && incoming.speed == 0 && slowCarry.rpm > 0)
                if (shouldCommitSlow) {
                    slowCarry = incoming
                    lastSlowCommitElapsedMs = nowElapsed
                    hasEmittedOnce = true
                    emit(incoming)
                } else {
                    emit(
                        slowCarry.copy(
                            rpm = incoming.rpm,
                            speed = incoming.speed,
                            maf = incoming.maf,
                            fuelEconomy = incoming.fuelEconomy,
                            throttlePosition = incoming.throttlePosition,
                            engineLoad = incoming.engineLoad,
                            timingAdvance = incoming.timingAdvance,
                            mapPressureKpa = incoming.mapPressureKpa,
                            acceleratorPedalPercent = incoming.acceleratorPedalPercent,
                            absoluteLoadPercent = incoming.absoluteLoadPercent,
                            responsePingMs = incoming.responsePingMs,
                            customPidValues = incoming.customPidValues,
                            timestampMillis = incoming.timestampMillis
                        )
                    )
                }
            }
        }

    fun handleAutoWakeLaunch(targetName: String?) {
        if (!preferencesFlow.value.autoLaunchOnEngineStart) return
        val target = runCatching {
            targetName?.let { AutoLaunchTarget.valueOf(it) }
        }.getOrNull() ?: preferencesFlow.value.autoLaunchTarget
        when (target) {
            AutoLaunchTarget.HOME -> {
                if (currentDestination.value != CarMindDestination.HOME &&
                    currentDestination.value != CarMindDestination.DASHBOARD
                ) {
                    currentDestination.value = CarMindDestination.DASHBOARD
                }
            }
            AutoLaunchTarget.DASHBOARD -> {
                currentDestination.value = CarMindDestination.DASHBOARD
            }
            AutoLaunchTarget.DASHBOARD_FULLSCREEN -> {
                currentDestination.value = CarMindDestination.DASHBOARD
                isFullscreenMode.value = true
            }
            AutoLaunchTarget.FLOATING_HUD -> Unit
        }
    }

    private fun observeAutoLaunchOnConnect() {
        viewModelScope.launch {
            var wasConnected = false
            activeConnectionState.collect { state ->
                val isConnected = state is ObdConnectionState.Connected
                if (isConnected && !wasConnected) {
                    wasConnected = true
                    if (!preferencesFlow.value.autoLaunchOnEngineStart) {
                        return@collect
                    }
                    when (preferencesFlow.value.autoLaunchTarget) {
                        AutoLaunchTarget.HOME -> Unit
                        AutoLaunchTarget.DASHBOARD -> {
                            currentDestination.value = CarMindDestination.DASHBOARD
                        }
                        AutoLaunchTarget.DASHBOARD_FULLSCREEN -> {
                            currentDestination.value = CarMindDestination.DASHBOARD
                            isFullscreenMode.value = true
                        }
                        AutoLaunchTarget.FLOATING_HUD -> {
                            if (floatingHudOverlayManager?.hasOverlayPermission() == false) {
                                uiNoticeMessage.value = "يرجى منح إذن الظهور فوق التطبيقات لتشغيل النافذة العائمة تلقائياً."
                            }
                        }
                    }
                } else if (!isConnected && state !is ObdConnectionState.Connecting &&
                    state !is ObdConnectionState.Initializing && state !is ObdConnectionState.Error
                ) {
                    wasConnected = false
                }
            }
        }
    }

    private fun observeKnownSupportedSensorsPersistence() {
        viewModelScope.launch {
            val vehicleRepo = vehicleRepository
            if (vehicleRepo != null) {
                combine(
                    vehicleRepo.activeVehicle,
                    preferencesFlow.map { it.knownSupportedSensorsByVehicle }.distinctUntilChanged()
                ) { vehicle, map -> vehicle.id to map[vehicle.id].orEmpty() }
                    .distinctUntilChanged()
                    .collect { (_, savedSet) ->
                        if (savedSet.isNotEmpty()) {
                            engineProvider(ObdEngineMode.BLUETOOTH).setKnownSupportedSensorIds(savedSet)
                        }
                    }
            }
        }
        viewModelScope.launch {
            activeKnownSupportedSensorIds
                .distinctUntilChanged()
                .collect { discovered ->
                    if (discovered.isEmpty()) return@collect
                    val vehicleId = vehicleRepository?.activeVehicle?.value?.id ?: 0L
                    val existing = preferencesFlow.value.knownSupportedSensorsByVehicle[vehicleId].orEmpty()
                    if (!existing.containsAll(discovered)) {
                        userPreferencesRepository.setKnownSupportedSensors(vehicleId, existing + discovered)
                    }
                }
        }
    }

    private fun applyGlobalStyleBatch(request: GlobalBatchStyleRequest) {
        viewModelScope.launch {
            actionMutex.withLock {
                val curConfig = dashboardConfigFlow.value
                val curFont = preferencesFlow.value.appFontStyle
                globalStyleUndoSnapshot.value = GlobalStyleUndoSnapshot(
                    dashboardConfig = curConfig,
                    appFontStyle = curFont
                )
                val (nextConfig, nextFont) = GlobalStyleBatchApplier.applyBatch(
                    config = curConfig,
                    currentAppFont = curFont,
                    request = request
                )
                userPreferencesRepository.saveDashboardConfig(nextConfig)
                if (nextFont != curFont) {
                    userPreferencesRepository.setAppFontStyle(nextFont)
                }
            }
            uiNoticeMessage.value = "تم تطبيق التنسيق الشامل (يمكنك التراجع بضغطة واحدة)."
        }
    }

    private fun undoGlobalStyleBatch() {
        val snapshot = globalStyleUndoSnapshot.value ?: return
        viewModelScope.launch {
            actionMutex.withLock {
                userPreferencesRepository.saveDashboardConfig(snapshot.dashboardConfig)
                userPreferencesRepository.setAppFontStyle(snapshot.appFontStyle)
                globalStyleUndoSnapshot.value = null
            }
            uiNoticeMessage.value = "تم التراجع عن آخر تنسيق شامل."
        }
    }

    private fun applyWidgetFormatPainter(action: CarMindAction.ApplyWidgetFormatPainter) {
        viewModelScope.launch {
            var affected = 0
            actionMutex.withLock {
                val curConfig = dashboardConfigFlow.value
                globalStyleUndoSnapshot.value = GlobalStyleUndoSnapshot(
                    dashboardConfig = curConfig,
                    appFontStyle = preferencesFlow.value.appFontStyle
                )
                val updatedPages = curConfig.pages.map { page ->
                    val pageMatches = action.applyToAllPages || page.id == action.targetPageId
                    if (!pageMatches) {
                        page
                    } else {
                        page.copy(
                            widgets = page.widgets.map { target ->
                                val isSelf = page.id == action.sourcePageId && target.id == action.sourceWidget.id
                                val isTargeted = action.targetWidgetIds.isEmpty() || target.id in action.targetWidgetIds
                                if (!isSelf && isTargeted && target.style.displayStyle != WidgetDisplayStyle.EMPTY_SPACE) {
                                    affected++
                                    DashboardStyleCopier.applyFormatPainter(
                                        sourceStyle = action.sourceWidget.style,
                                        target = target,
                                        flags = action.flags
                                    )
                                } else {
                                    target
                                }
                            }
                        )
                    }
                }
                userPreferencesRepository.saveDashboardConfig(curConfig.copy(pages = updatedPages))
            }
            uiNoticeMessage.value = if (affected > 0) {
                "تم نسخ التنسيق إلى $affected عداد (يمكنك التراجع)."
            } else {
                "لم يتم العثور على عدادات مطابقة."
            }
        }
    }

    private fun duplicateDashboardPage(pageId: String) {
        viewModelScope.launch {
            var createdTitle = ""
            actionMutex.withLock {
                val curConfig = dashboardConfigFlow.value
                val source = curConfig.pages.firstOrNull { it.id == pageId } ?: return@withLock
                val cloned = DashboardStyleCopier.clonePage(source)
                createdTitle = cloned.title
                userPreferencesRepository.saveDashboardConfig(
                    curConfig.copy(
                        activePageId = cloned.id,
                        pages = curConfig.pages + cloned
                    )
                )
            }
            if (createdTitle.isNotEmpty()) {
                uiNoticeMessage.value = "تم استنساخ الصفحة: «$createdTitle»."
            }
        }
    }

    private fun savePageAsCustomPreset(pageId: String, presetName: String) {
        val cleanName = presetName.trim()
        if (cleanName.isEmpty()) return
        viewModelScope.launch {
            actionMutex.withLock {
                val source = dashboardConfigFlow.value.pages.firstOrNull { it.id == pageId } ?: return@withLock
                val cloned = DashboardStyleCopier.clonePage(source, newTitle = cleanName)
                val newPreset = CustomDashboardPreset(
                    id = "preset_${java.util.UUID.randomUUID().toString().replace("-", "").take(10)}",
                    name = cleanName,
                    savedAtMs = System.currentTimeMillis(),
                    page = cloned
                )
                val updated = preferencesFlow.value.customDashboardPresets + newPreset
                userPreferencesRepository.saveCustomDashboardPresets(updated)
            }
            uiNoticeMessage.value = "تم حفظ القالب الشخصي «$cleanName» داخل قوالبي الخاصة."
        }
    }

    private fun applyCustomDashboardPreset(presetId: String) {
        viewModelScope.launch {
            var createdTitle = ""
            actionMutex.withLock {
                val preset = preferencesFlow.value.customDashboardPresets.firstOrNull { it.id == presetId }
                    ?: return@withLock
                val newPage = DashboardStyleCopier.clonePage(preset.page, newTitle = preset.name)
                createdTitle = newPage.title
                val curConfig = dashboardConfigFlow.value
                userPreferencesRepository.saveDashboardConfig(
                    curConfig.copy(
                        activePageId = newPage.id,
                        pages = curConfig.pages + newPage
                    )
                )
            }
            if (createdTitle.isNotEmpty()) {
                uiNoticeMessage.value = "تمت إضافة صفحة من القالب الشخصي «$createdTitle»."
            }
        }
    }

    private fun renameCustomDashboardPreset(presetId: String, newName: String) {
        val cleanName = newName.trim()
        if (cleanName.isEmpty()) return
        viewModelScope.launch {
            actionMutex.withLock {
                val updated = preferencesFlow.value.customDashboardPresets.map { preset ->
                    if (preset.id == presetId) {
                        preset.copy(name = cleanName, page = preset.page.copy(title = cleanName))
                    } else {
                        preset
                    }
                }
                userPreferencesRepository.saveCustomDashboardPresets(updated)
            }
            uiNoticeMessage.value = "تم تحديث اسم القالب إلى «$cleanName»."
        }
    }

    private fun deleteCustomDashboardPreset(presetId: String) {
        viewModelScope.launch {
            actionMutex.withLock {
                val updated = preferencesFlow.value.customDashboardPresets.filterNot { it.id == presetId }
                userPreferencesRepository.saveCustomDashboardPresets(updated)
            }
            uiNoticeMessage.value = "تم حذف القالب الشخصي."
        }
    }

    private fun importThemeStylePackage(
        rawPayload: String,
        importPage: Boolean,
        importThemeAndGlobal: Boolean
    ) {
        viewModelScope.launch {
            val parsed = withContext(dispatcherProvider.default) {
                ThemeStyleShareCodec.fromJsonOrQrString(rawPayload)
            }
            val pkg = parsed.getOrElse { err ->
                uiNoticeMessage.value = err.message ?: "تعذّر استيراد حزمة الثيم."
                return@launch
            }
            actionMutex.withLock {
                val curConfig = dashboardConfigFlow.value
                val curFont = preferencesFlow.value.appFontStyle
                globalStyleUndoSnapshot.value = GlobalStyleUndoSnapshot(
                    dashboardConfig = curConfig,
                    appFontStyle = curFont
                )

                var nextConfig = curConfig
                if (importThemeAndGlobal) {
                    pkg.customThemeConfig?.let { userPreferencesRepository.setCustomThemeConfig(it) }
                    pkg.selectedThemeId?.let { userPreferencesRepository.setSelectedThemeId(it) }
                    pkg.appFontStyle?.let { userPreferencesRepository.setAppFontStyle(it) }
                    pkg.surfaceTexture?.let { userPreferencesRepository.setSurfaceTexture(it) }
                    val gs = curConfig.globalSettings
                    nextConfig = nextConfig.copy(
                        globalSettings = gs.copy(
                            surfaceTexture = pkg.surfaceTexture ?: gs.surfaceTexture,
                            gaugeSmoothness = pkg.gaugeSmoothness ?: gs.gaugeSmoothness,
                            gridSpacingDp = pkg.gridSpacingDp ?: gs.gridSpacingDp,
                            safeMarginHorizontalDp = pkg.safeMarginHorizontalDp ?: gs.safeMarginHorizontalDp,
                            safeMarginVerticalDp = pkg.safeMarginVerticalDp ?: gs.safeMarginVerticalDp
                        )
                    )
                }
                if (importPage && pkg.page != null) {
                    val freshPage = DashboardStyleCopier.clonePage(pkg.page, newTitle = pkg.page.title)
                    nextConfig = nextConfig.copy(
                        activePageId = freshPage.id,
                        pages = nextConfig.pages + freshPage
                    )
                }
                userPreferencesRepository.saveDashboardConfig(nextConfig)
            }
            uiNoticeMessage.value = "تم استيراد «${pkg.packageName}» بنجاح."
        }
    }

    private fun saveConditionalAlertRule(rule: ConditionalAlertRule) {
        viewModelScope.launch {
            actionMutex.withLock {
                val current = preferencesFlow.value.conditionalAlertRules
                val idx = current.indexOfFirst { it.id == rule.id }
                val updated = if (idx >= 0) {
                    current.toMutableList().apply { set(idx, rule) }
                } else {
                    current + rule
                }
                userPreferencesRepository.saveConditionalAlertRules(updated)
            }
            uiNoticeMessage.value = "تم حفظ قاعدة التنبيه «${rule.nameArabic}»."
        }
    }

    private fun toggleConditionalAlertRule(ruleId: String, enabled: Boolean) {
        viewModelScope.launch {
            actionMutex.withLock {
                val updated = preferencesFlow.value.conditionalAlertRules.map { rule ->
                    if (rule.id == ruleId) rule.copy(enabled = enabled) else rule
                }
                userPreferencesRepository.saveConditionalAlertRules(updated)
            }
        }
    }

    private fun deleteConditionalAlertRule(ruleId: String) {
        viewModelScope.launch {
            actionMutex.withLock {
                val updated = preferencesFlow.value.conditionalAlertRules.filterNot {
                    it.id == ruleId && !it.isBuiltIn
                }
                userPreferencesRepository.saveConditionalAlertRules(updated)
            }
            uiNoticeMessage.value = "تم حذف القاعدة المخصّصة."
        }
    }

    private fun resetBuiltInConditionalAlerts() {
        viewModelScope.launch {
            actionMutex.withLock {
                val customRules = preferencesFlow.value.conditionalAlertRules.filterNot { it.isBuiltIn }
                userPreferencesRepository.saveConditionalAlertRules(
                    ConditionalAlertDefaults.builtInRules() + customRules
                )
            }
            uiNoticeMessage.value = "تمت استعادة القواعد الذكية المدمجة الافتراضية."
        }
    }

    private data class Batch2Tick(
        val conn: ObdConnectionState,
        val tel: VehicleTelemetry,
        val unsupported: Set<String>,
        val prefs: CarMindPreferences,
        val dest: CarMindDestination,
        val liveTrip: LiveTripState,
        val sportActive: Boolean
    )
}

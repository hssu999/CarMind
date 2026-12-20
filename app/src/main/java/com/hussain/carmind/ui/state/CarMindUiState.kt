package com.hussain.carmind.ui.state

import com.hussain.carmind.data.ai.DualConnectionTestResult
import com.hussain.carmind.data.ai.VoiceRecordingState
import com.hussain.carmind.data.dashboard.DashboardDefaults
import com.hussain.carmind.data.dashboard.DashboardTemplateId
import com.hussain.carmind.data.preferences.AutoLaunchTarget
import com.hussain.carmind.data.preferences.BluetoothConnectionMode
import com.hussain.carmind.data.preferences.CarDisplayScale
import com.hussain.carmind.data.preferences.CarMindPreferences
import com.hussain.carmind.data.preferences.CustomThemeConfig
import com.hussain.carmind.data.preferences.FloatingHudLayout
import com.hussain.carmind.data.preferences.FloatingHudSize
import com.hussain.carmind.data.preferences.HomeCardPreference
import com.hussain.carmind.data.preferences.HomeCardsStyle
import com.hussain.carmind.data.preferences.MafCalculationMode
import com.hussain.carmind.data.preferences.NavigationLayoutMode
import com.hussain.carmind.data.preferences.ObdEngineMode
import com.hussain.carmind.data.preferences.ShiftLightActivationMode
import com.hussain.carmind.data.preferences.ShiftLightDisplayStyle
import com.hussain.carmind.data.preferences.ShiftLightFlashColor
import com.hussain.carmind.data.preferences.SpeedDistanceSource
import com.hussain.carmind.data.update.AppUpdateReleaseInfo
import com.hussain.carmind.data.update.OtaUpdateState
import com.hussain.carmind.domain.alerts.ActiveConditionalAlert
import com.hussain.carmind.domain.alerts.ConditionalAlertRule
import com.hussain.carmind.domain.ai.AiChatMessage
import com.hussain.carmind.domain.ai.AiChatSession
import com.hussain.carmind.domain.ai.AiReportRecord
import com.hussain.carmind.domain.ai.EmergencyCaptureRecord
import com.hussain.carmind.domain.ai.EmergencyCaptureStatus
import com.hussain.carmind.domain.ai.GeminiModelOption
import com.hussain.carmind.domain.dashboard.AlertToneType
import com.hussain.carmind.domain.dashboard.CopyStyleScope
import com.hussain.carmind.domain.dashboard.DashboardConfig
import com.hussain.carmind.domain.dashboard.DashboardGlobalSettings
import com.hussain.carmind.domain.dashboard.DashboardLayoutStyle
import com.hussain.carmind.domain.dashboard.GlobalBatchStyleRequest
import com.hussain.carmind.domain.dashboard.StyleCopyFlags
import com.hussain.carmind.domain.dashboard.SurfaceTexture
import com.hussain.carmind.domain.dashboard.TitleFontStyle
import com.hussain.carmind.domain.dashboard.WidgetConfig
import com.hussain.carmind.domain.dashboard.WidgetDisplayStyle
import com.hussain.carmind.domain.dashboard.WidgetRuntimeStats
import com.hussain.carmind.domain.diagnostics.GuidedTestLiveProgress
import com.hussain.carmind.domain.diagnostics.GuidedTestResultRecord
import com.hussain.carmind.domain.diagnostics.GuidedTestType
import com.hussain.carmind.domain.diagnostics.SmartDriftReport
import com.hussain.carmind.domain.fuel.FuelFillupRecord
import com.hussain.carmind.domain.fuel.TankStatusSummary
import com.hussain.carmind.domain.maintenance.MaintenanceImpactReport
import com.hussain.carmind.domain.maintenance.MaintenanceLog
import com.hussain.carmind.domain.maintenance.MaintenanceReminder
import com.hussain.carmind.domain.maintenance.MonthlyCostSummary
import com.hussain.carmind.domain.model.VehicleTelemetry
import com.hussain.carmind.domain.obd.ConnectionLogEntry
import com.hussain.carmind.domain.obd.CustomPidDefinition
import com.hussain.carmind.domain.obd.CustomPidTestResult
import com.hussain.carmind.domain.obd.DtcScanResult
import com.hussain.carmind.domain.obd.ElmTerminalEntry
import com.hussain.carmind.domain.obd.ObdConnectionState
import com.hussain.carmind.domain.obd.ObdDevice
import com.hussain.carmind.domain.obd.ObdError
import com.hussain.carmind.domain.obd.SilentDtcBadgeState
import com.hussain.carmind.domain.performance.ActivePerformanceSpec
import com.hussain.carmind.domain.performance.DynoRunRecord
import com.hussain.carmind.domain.performance.LiveDynoState
import com.hussain.carmind.domain.performance.PerformanceCurvePoint
import com.hussain.carmind.domain.performance.PerformancePhase
import com.hussain.carmind.domain.performance.PerformanceRunRecord
import com.hussain.carmind.domain.performance.PerformanceSplitEntry
import com.hussain.carmind.domain.performance.PerformanceTestMode
import com.hussain.carmind.domain.trip.LiveTripState
import com.hussain.carmind.domain.trip.TripHealthStatus
import com.hussain.carmind.domain.trip.TripRecord
import com.hussain.carmind.domain.trip.TripRoutePoint
import com.hussain.carmind.domain.trip.TripSample
import com.hussain.carmind.domain.vehicle.VehicleProfile

enum class TripsFuelTab(val titleArabic: String) {
    TRIPS("سجل الرحلات"),
    FUEL_STATS("كفاءة الوقود"),
    DRIVING_STYLE("أسلوب القيادة")
}

enum class DiagnosticsTab(val titleArabic: String) {
    DTC("الأعطال DTC"),
    GUIDED_LAB("الفحوصات الموجهة"),
    ENGINE_HISTORY("فحص المحرك"),
    MONITOR("المراقب المباشر"),
    CHARTS("المؤشرات"),
    CUSTOM_PIDS("Custom PIDs")
}

enum class AiAdvisorTab(val titleArabic: String) {
    CHAT("المحادثة 💬"),
    EMERGENCY_INSPECT("الطوارئ والفحص 🎙️"),
    REPORTS_ARCHIVE("أرشيف التقارير 📋")
}

enum class PerformanceHubTab(val titleArabic: String) {
    ACCEL_BRAKE("التسارع والكبح"),
    VIRTUAL_DYNO("الداينو الافتراضي 🏎️")
}

enum class CarMindDestination(val titleArabic: String) {
    HOME("الرئيسية"),
    DASHBOARD("لوحة القيادة"),
    TRIPS_FUEL("الرحلات والوقود"),
    DIAGNOSTICS("مركز التشخيص"),
    PERFORMANCE("مركز الأداء"),
    AI_ADVISOR("مستشار AI"),
    MAINTENANCE("الصيانة والكراج"),
    TRIP_MAP("خريطة المسار"),
    OBD_CONNECT("اتصال OBD2"),
    SETTINGS("الإعدادات");

    companion object {
        val PRIMARY_NAV_DESTINATIONS: List<CarMindDestination> = listOf(
            HOME,
            DASHBOARD,
            OBD_CONNECT,
            SETTINGS
        )
    }
}

data class TelemetrySessionSummary(
    val avgFuelEconomyKmPerL: Float = 0f,
    val avgCoolantTempC: Float = 0f,
    val avgSpeedKmh: Float = 0f,
    val sampleCount: Int = 0
)

data class SensorMonitorItem(
    val id: String,
    val titleArabic: String,
    val codeLabel: String,
    val pidTag: String,
    val formattedValue: String,
    val unit: String,
    val normalizedProgress: Float,
    val history: List<Float>,
    val severity: TelemetrySeverity,
    val statusArabic: String,
    val category: SensorCategory,
    val isPinned: Boolean,
    val isSupported: Boolean = true
)

// =========================================================================
// Live Multi-Sensor Charts State
// =========================================================================

enum class ChartDisplayMode(val titleArabic: String) {
    SEPARATE("منفصل"),
    COMBINED("موحّد")
}

enum class ChartTimeWindow(val titleArabic: String, val durationMs: Long) {
    SEC_30("30ث", 30_000L),
    MIN_1("1د", 60_000L),
    MIN_3("3د", 180_000L),
    MIN_5("5د", 300_000L)
}

data class ChartPreset(
    val id: String,
    val titleArabic: String,
    val sensorIds: List<String>
)

val ChartComparisonPresets: List<ChartPreset> = listOf(
    ChartPreset(
        id = "fuel_analysis",
        titleArabic = "تحليل الوقود",
        sensorIds = listOf(
            SensorCatalog.ID_RPM,
            SensorCatalog.ID_STFT,
            SensorCatalog.ID_LTFT,
            SensorCatalog.ID_MAF
        )
    ),
    ChartPreset(
        id = "thermal_perf",
        titleArabic = "الحرارة والأداء",
        sensorIds = listOf(
            SensorCatalog.ID_COOLANT,
            SensorCatalog.ID_INTAKE_AIR_TEMP,
            SensorCatalog.ID_ENGINE_LOAD,
            SensorCatalog.ID_TPS
        )
    ),
    ChartPreset(
        id = "speed_power",
        titleArabic = "السرعة والتسارع",
        sensorIds = listOf(
            SensorCatalog.ID_SPEED,
            SensorCatalog.ID_RPM,
            SensorCatalog.ID_TPS,
            SensorCatalog.ID_TIMING_ADVANCE
        )
    ),
    ChartPreset(
        id = "economy_afr",
        titleArabic = "كفاءة الصرف",
        sensorIds = listOf(
            SensorCatalog.ID_FUEL_ECONOMY,
            SensorCatalog.ID_FUEL_FLOW,
            SensorCatalog.ID_MAP_PRESSURE,
            SensorCatalog.ID_LAMBDA_AFR
        )
    ),
    ChartPreset(
        id = "o2_voltage",
        titleArabic = "الأكسجين والبطارية",
        sensorIds = listOf(
            SensorCatalog.ID_O2_B1S1,
            SensorCatalog.ID_O2_B1S2,
            SensorCatalog.ID_BATTERY,
            SensorCatalog.ID_CATALYST_TEMP
        )
    )
)

data class ChartSeriesPoint(
    val timestampMillis: Long,
    val rawValue: Float,
    val normalizedValue: Float
)

data class ChartSeriesState(
    val sensorId: String,
    val titleArabic: String,
    val codeLabel: String,
    val pidTag: String,
    val unit: String,
    val minRange: Float,
    val maxRange: Float,
    val decimals: Int,
    val signed: Boolean,
    val currentValueFormatted: String,
    val colorHex: String,
    val points: List<ChartSeriesPoint>
)

data class LiveChartsUiState(
    val selectedSensorIds: List<String> = ChartComparisonPresets.first().sensorIds,
    val displayMode: ChartDisplayMode = ChartDisplayMode.SEPARATE,
    val timeWindow: ChartTimeWindow = ChartTimeWindow.MIN_1,
    val isPaused: Boolean = false,
    val series: List<ChartSeriesState> = emptyList()
)

// =========================================================================
// DTC & Freeze Frame State
// =========================================================================

enum class DtcFilterTab(val titleArabic: String) {
    ALL("الكل"),
    CONFIRMED("المؤكدة"),
    PENDING("المؤقتة"),
    PERMANENT("الدائمة")
}

data class DtcUiState(
    val isScanning: Boolean = false,
    val isClearing: Boolean = false,
    val hasScannedOnce: Boolean = false,
    val lastScanResult: DtcScanResult? = null,
    val selectedFilter: DtcFilterTab = DtcFilterTab.ALL,
    val errorMessage: String? = null,
    val silentBadgeState: SilentDtcBadgeState = SilentDtcBadgeState.Idle,
    val showClearConfirmDialog: Boolean = false,
    val isAlertBannerDismissed: Boolean = false
)

// =========================================================================
// Acceleration & Braking Performance State
// =========================================================================

data class PerformanceUiState(
    val selectedMode: PerformanceTestMode = PerformanceTestMode.COMPREHENSIVE_0_200,
    val customStartSpeedKmh: Int = 0,
    val customEndSpeedKmh: Int = 100,
    val activeSpec: ActivePerformanceSpec = ActivePerformanceSpec.fromMode(
        mode = PerformanceTestMode.COMPREHENSIVE_0_200,
        customStartKmh = 0,
        customEndKmh = 100
    ),
    val phase: PerformancePhase = PerformancePhase.IDLE,
    val statusHintArabic: String = "توقف عند الصفر ثم اضغط «بدء الاستعداد» وانطلق لملء الجدول الشامل",
    val elapsedSeconds: Double = 0.0,
    val distanceMeters: Float = 0f,
    val peakRpm: Int = 0,
    val maxSpeedKmh: Int = 0,
    val liveCurvePoints: List<PerformanceCurvePoint> = emptyList(),
    val liveComprehensiveSplits: Map<String, PerformanceSplitEntry> = emptyMap(),
    val latestResult: PerformanceRunRecord? = null,
    val records: List<PerformanceRunRecord> = emptyList(),
    val bestByTestKey: Map<String, PerformanceRunRecord> = emptyMap(),
    val bestSplitsByKey: Map<String, PerformanceSplitEntry> = emptyMap(),
    val isTurboPollingActive: Boolean = false
)

// =========================================================================
// Phase 3: Trips, Fuel Stats, Driving Style & Historical Engine Inspection
// =========================================================================

enum class TripTimeFilter(val titleArabic: String, val daysBack: Int?) {
    TODAY("اليوم", 0),
    WEEK("الأسبوع", 7),
    MONTH("الشهر", 30),
    ALL("الكل", null),
    CUSTOM("مخصص", null)
}

enum class DrivingStyleFilter(val titleArabic: String, val daysBack: Int?) {
    LAST_TRIP("آخر رحلة", -1),
    WEEK("أسبوع", 7),
    MONTH("شهر", 30),
    ALL("الكل", null),
    CUSTOM("مخصص", null)
}

enum class EngineHistoryFilter(val titleArabic: String, val daysBack: Int?) {
    WEEK("أسبوع", 7),
    MONTH("شهر", 30),
    THREE_MONTHS("3 شهور", 90),
    SIX_MONTHS("6 شهور", 180),
    ALL("الكل", null),
    CUSTOM("مخصص", null)
}

// =========================================================================
// Phase 4: CarMind Gemini AI & Voice Emergency State
// =========================================================================

data class EmergencyDraftState(
    val capturedAtMs: Long,
    val snapshotJson: String,
    val sampleCount: Int,
    val dtcCodes: List<String>,
    val userNote: String = "",
    val completedReport: AiReportRecord? = null,
    val savedOfflinePending: Boolean = false,
    val errorMessage: String? = null,
    val isNetworkMissing: Boolean = false
)

data class AiUiState(
    val availableModels: List<GeminiModelOption> = emptyList(),
    val isFetchingModels: Boolean = false,
    val modelsFetchMessage: String? = null,
    val isTestingConnection: Boolean = false,
    val connectionTestMessage: String? = null,
    val connectionTestSuccess: Boolean? = null,
    val dualConnectionTestResult: DualConnectionTestResult? = null,
    val reports: List<AiReportRecord> = emptyList(),
    val emergencyCaptures: List<EmergencyCaptureRecord> = emptyList(),
    val isOnline: Boolean = false,
    val isSyncing: Boolean = false,
    val analyzingTripId: Long? = null,
    val isGeneratingComprehensive: Boolean = false,
    val isSubmittingEmergency: Boolean = false,
    val voiceRecording: VoiceRecordingState = VoiceRecordingState(),
    val emergencyDraft: EmergencyDraftState? = null,
    val selectedReportForDetail: AiReportRecord? = null
) {
    val pendingEmergencyCount: Int
        get() = emergencyCaptures.count { it.status == EmergencyCaptureStatus.PENDING }
}

data class TripsUiState(
    val trips: List<TripRecord> = emptyList(),
    val liveTripState: LiveTripState = LiveTripState(),
    val selectedTripDetail: TripRecord? = null,
    val selectedTripSamples: List<TripSample> = emptyList(),
    val selectedTripRoutePoints: List<TripRoutePoint> = emptyList(),
    val isLoadingTripSamples: Boolean = false,
    val isLoadingRoutePoints: Boolean = false,
    val selectedTripForMap: TripRecord? = null,
    val isSeedingMockTrips: Boolean = false
)

// =========================================================================
// Phase 5: Multi-Vehicle & Maintenance State
// =========================================================================

data class MaintenanceUiState(
    val reminders: List<MaintenanceReminder> = emptyList(),
    val logs: List<MaintenanceLog> = emptyList(),
    val dueSoonOrOverdueCount: Int = 0,
    val overdueCount: Int = 0,
    val totalCostThisMonthSar: Float = 0f,
    val totalCostThisYearSar: Float = 0f,
    val totalCostAllTimeSar: Float = 0f
)

// =========================================================================
// Batch 2 State: Sport Mode, Shift Light, Warm-Up Banner, End-of-Trip Popup
// =========================================================================

data class SportModeState(
    val isActive: Boolean = false,
    val previousDestination: CarMindDestination? = null,
    val previousDashboardPageId: String? = null,
    val peakRpm: Int = 0,
    val peakSpeedKmh: Int = 0,
    val peakPowerHp: Float = 0f
)

enum class WarmUpBannerPhase {
    HIDDEN,
    WARMING,
    READY
}

data class WarmUpBannerState(
    val phase: WarmUpBannerPhase = WarmUpBannerPhase.HIDDEN,
    val currentTempC: Int = 0,
    val targetTempC: Int = 78,
    val progress: Float = 0f
)

data class EndOfTripPopupState(
    val distanceKm: Float = 0f,
    val durationSeconds: Int = 0,
    val fuelCostSar: Float = 0f,
    val avgFuelEconomyKmPerL: Float = 0f,
    val healthStatus: TripHealthStatus = TripHealthStatus.HEALTHY,
    val graceMinutes: Int = 10,
    val remainingSeconds: Int = 15,
    val remainingProgress: Float = 1f
)

data class ShiftLightUiState(
    val isVisible: Boolean = false,
    val currentRpm: Int = 0,
    val warningRpm: Int = 4800,
    val redlineRpm: Int = 5800,
    val startRpm: Int = 3400,
    val progress: Float = 0f,
    val isWarningZone: Boolean = false,
    val isRedlineFlashing: Boolean = false,
    val displayStyle: ShiftLightDisplayStyle = ShiftLightDisplayStyle.F1_TOP_BAR,
    val flashColorHex: String = "#FF2E4C"
)

// =========================================================================
// Root Screen State & Actions
// =========================================================================

data class CarMindUiState(
    val currentDestination: CarMindDestination = CarMindDestination.HOME,
    val selectedTripsFuelTab: TripsFuelTab = TripsFuelTab.TRIPS,
    val selectedDiagnosticsTab: DiagnosticsTab = DiagnosticsTab.DTC,
    val preferences: CarMindPreferences = CarMindPreferences(),
    val vehicles: List<VehicleProfile> = emptyList(),
    val activeVehicle: VehicleProfile = VehicleProfile(name = CarMindPreferences.DEFAULT_VEHICLE_NAME),
    val maintenanceState: MaintenanceUiState = MaintenanceUiState(),
    val connectionState: ObdConnectionState = ObdConnectionState.Disconnected,
    val telemetry: VehicleTelemetry = VehicleTelemetry(),
    val derived: DerivedTelemetryMetrics = DerivedTelemetryMetrics(),
    val sessionSummary: TelemetrySessionSummary = TelemetrySessionSummary(),
    val discoveredDevices: List<ObdDevice> = emptyList(),
    val isDiscovering: Boolean = false,
    val unsupportedSensorIds: Set<String> = emptySet(),
    val connectionLogs: List<ConnectionLogEntry> = emptyList(),
    val monitorSortSupportedFirst: Boolean = true,
    val detectedNewVinPrompt: String? = null,
    val monitorQuery: String = "",
    val monitorCategory: SensorCategory = SensorCategory.ALL,
    val monitorSensors: List<SensorMonitorItem> = emptyList(),
    val dashboardConfig: DashboardConfig = DashboardDefaults.createDefaultDashboardConfig(),
    val widgetStats: Map<String, WidgetRuntimeStats> = emptyMap(),
    val sensorRawHistory: Map<String, List<Float>> = emptyMap(),
    val chartsState: LiveChartsUiState = LiveChartsUiState(),
    val dtcState: DtcUiState = DtcUiState(),
    val performanceState: PerformanceUiState = PerformanceUiState(),
    val tripsState: TripsUiState = TripsUiState(),
    val aiState: AiUiState = AiUiState(),
    val uiNoticeMessage: String? = null,
    val permissionMissingForBluetooth: Boolean = false,
    val isFullscreenMode: Boolean = false,
    val isAlertsMuted: Boolean = false,
    val sportMode: SportModeState = SportModeState(),
    val warmUpBanner: WarmUpBannerState = WarmUpBannerState(),
    val endOfTripPopup: EndOfTripPopupState? = null,
    val shiftLight: ShiftLightUiState = ShiftLightUiState(),
    val activeConditionalAlert: ActiveConditionalAlert? = null,
    val isFloatingHudShowing: Boolean = false,
    val otaUpdateState: OtaUpdateState = OtaUpdateState.Idle,
    val batch3: Batch3UiState = Batch3UiState(),
    val canUndoGlobalStyle: Boolean = false
) {
    val isMockMode: Boolean
        get() = preferences.engineMode == ObdEngineMode.MOCK

    val isConnected: Boolean
        get() = connectionState is ObdConnectionState.Connected

    val isAdapterStandby: Boolean
        get() = connectionState is ObdConnectionState.AdapterStandbyIgnitionOff

    val isConnectingOrInitializing: Boolean
        get() = connectionState is ObdConnectionState.Connecting ||
            connectionState is ObdConnectionState.Initializing

    val pairedDevices: List<ObdDevice>
        get() = discoveredDevices.filter { it.isPaired }

    val availableDevices: List<ObdDevice>
        get() = discoveredDevices.filter { !it.isPaired }
}

sealed interface CarMindAction {
    data class SelectDestination(val destination: CarMindDestination) : CarMindAction
    data class SelectTripsFuelTab(val tab: TripsFuelTab, val navigateToHub: Boolean = false) : CarMindAction
    data class SelectDiagnosticsTab(val tab: DiagnosticsTab, val navigateToHub: Boolean = false) : CarMindAction
    data class OpenChartForSensor(val sensorId: String) : CarMindAction
    data object OpenDashboardWithHud : CarMindAction
    data class ShowNotice(val message: String) : CarMindAction

    // OBD Connection actions
    data object StartBluetoothScan : CarMindAction
    data object StopBluetoothScan : CarMindAction
    data class ConnectDevice(val address: String) : CarMindAction
    data class PairDevice(val address: String) : CarMindAction
    data class SelectBluetoothConnectionMode(val mode: BluetoothConnectionMode) : CarMindAction
    data object Disconnect : CarMindAction
    data object ActivateMockModeAndConnect : CarMindAction
    data class SetEngineMode(val mode: ObdEngineMode) : CarMindAction
    data class BluetoothPermissionStateChanged(val allGranted: Boolean) : CarMindAction
    data object ReportMissingBluetoothPermission : CarMindAction

    // Live Monitor actions
    data class UpdateMonitorQuery(val query: String) : CarMindAction
    data class SelectMonitorCategory(val category: SensorCategory) : CarMindAction
    data class TogglePinSensor(val sensorId: String) : CarMindAction
    data object ToggleMonitorSortSupportedFirst : CarMindAction

    // Live Multi-Sensor Charts actions
    data class SelectChartPreset(val preset: ChartPreset) : CarMindAction
    data class ToggleChartSensor(val sensorId: String) : CarMindAction
    data class SetChartDisplayMode(val mode: ChartDisplayMode) : CarMindAction
    data class SetChartTimeWindow(val window: ChartTimeWindow) : CarMindAction
    data object ToggleChartPause : CarMindAction
    data object ClearChartHistory : CarMindAction

    // DTC & Freeze Frame actions
    data object ScanDtcs : CarMindAction
    data object RequestClearDtcsDialog : CarMindAction
    data object DismissClearDtcsDialog : CarMindAction
    data object ConfirmClearDtcs : CarMindAction
    data class SelectDtcFilter(val filter: DtcFilterTab) : CarMindAction
    data object SimulateSampleDtcs : CarMindAction

    // Acceleration & Braking Performance actions
    data class SelectPerformanceMode(val mode: PerformanceTestMode) : CarMindAction
    data class UpdateCustomPerformanceRange(val startSpeedKmh: Int, val endSpeedKmh: Int) : CarMindAction
    data object StartPerformanceTest : CarMindAction
    data object FinishComprehensiveRun : CarMindAction
    data object CancelPerformanceTest : CarMindAction
    data object SimulatePerformanceRun : CarMindAction
    data class DeletePerformanceRecord(val recordId: String) : CarMindAction
    data object ClearPerformanceRecords : CarMindAction

    // Settings actions
    data class UpdateVehicleName(val name: String) : CarMindAction
    data class UpdateGeminiApiKey(val apiKey: String) : CarMindAction
    data class UpdateEngineDisplacement(val liters: Float) : CarMindAction
    data class UpdateFuelPrice(val pricePerLiter: Float) : CarMindAction
    data class UpdateMafCalculationMode(val mode: MafCalculationMode) : CarMindAction
    data class UpdateVolumetricEfficiency(val percent: Int) : CarMindAction
    data class UpdateMafCalibrationFactor(val factor: Float) : CarMindAction
    data class UpdateAutoReconnect(val enabled: Boolean) : CarMindAction
    data class UpdatePollingInterval(val intervalMs: Long) : CarMindAction

    // Phase 3: Home Customization, Trips, Auto-Start & Voice Alert actions
    data class SaveHomeCards(val cards: List<HomeCardPreference>) : CarMindAction
    data object ResetHomeCardsToDefault : CarMindAction
    data object FinishAndSaveCurrentTripNow : CarMindAction
    data class SelectTripForDetail(val tripId: Long?) : CarMindAction
    data class DeleteTrip(val tripId: Long) : CarMindAction
    data object GenerateMockTrips : CarMindAction
    data class UpdateAutoStartOnBoot(val enabled: Boolean) : CarMindAction
    data class UpdateTripResumeGraceMinutes(val minutes: Int) : CarMindAction
    data class UpdateVoiceAlertsEnabled(val enabled: Boolean) : CarMindAction
    data class UpdateCoolantAlertThreshold(val tempC: Int) : CarMindAction
    data class UpdateBatteryLowAlertThreshold(val voltage: Float) : CarMindAction
    data class UpdateOverspeedThreshold(val speedKmh: Int) : CarMindAction
    data class UpdateDfcoDetection(val enabled: Boolean) : CarMindAction
    data class UpdateGpsRouteRecording(val enabled: Boolean) : CarMindAction
    data class OpenTripMap(val tripId: Long) : CarMindAction
    data object CloseTripMap : CarMindAction
    data class UpdateSpeedDistanceSource(val source: SpeedDistanceSource) : CarMindAction
    data object PreviewCriticalVoiceAlert : CarMindAction

    // Customizable Dashboard actions
    data class SelectDashboardPage(val pageId: String) : CarMindAction
    data class AddDashboardPage(
        val title: String,
        val rows: Int = 2,
        val columns: Int = 3,
        val autoColumns: Boolean = true,
        val layoutStyle: DashboardLayoutStyle = DashboardLayoutStyle.CARPLAY_CARDS,
        val twinDialSwapped: Boolean = false
    ) : CarMindAction
    data class UpdateDashboardPage(
        val pageId: String,
        val title: String,
        val rows: Int,
        val columns: Int,
        val autoColumns: Boolean = false,
        val layoutStyle: DashboardLayoutStyle? = null,
        val twinDialSwapped: Boolean? = null
    ) : CarMindAction
    data class SwapTwinDialPositions(val pageId: String) : CarMindAction
    data class ApplyWidgetQuickStyleToPage(
        val pageId: String,
        val updatedWidget: WidgetConfig
    ) : CarMindAction
    data class DeleteDashboardPage(val pageId: String) : CarMindAction
    data class AddDashboardWidget(val pageId: String, val widget: WidgetConfig) : CarMindAction
    data class UpdateDashboardWidget(val pageId: String, val widget: WidgetConfig) : CarMindAction
    data class DeleteDashboardWidget(val pageId: String, val widgetId: String) : CarMindAction
    data class MoveDashboardWidget(val pageId: String, val fromIndex: Int, val toIndex: Int) : CarMindAction
    data class SwapDashboardWidgets(val pageId: String, val firstIndex: Int, val secondIndex: Int) : CarMindAction
    data class ChangeWidgetSensor(
        val pageId: String,
        val widgetId: String,
        val newSensorId: String,
        val applySensorDefaults: Boolean = true
    ) : CarMindAction
    data class ChangeWidgetDisplayStyle(
        val pageId: String,
        val widgetId: String,
        val displayStyle: WidgetDisplayStyle
    ) : CarMindAction
    data class CopyWidgetStyle(
        val sourcePageId: String,
        val sourceWidgetId: String,
        val targetPageId: String,
        val targetWidgetId: String? = null
    ) : CarMindAction
    data class CopyWidgetStyleByScope(
        val sourcePageId: String,
        val sourceWidgetId: String,
        val scope: CopyStyleScope,
        val includeDisplayStyle: Boolean = false
    ) : CarMindAction
    data class ResetWidgetStats(val widgetId: String? = null) : CarMindAction
    data class UpdateDashboardGlobalSettings(val settings: DashboardGlobalSettings) : CarMindAction
    data class ApplyGlobalAppearance(
        val accentColorHex: String,
        val titleSizeSp: Float,
        val valueSizeSp: Float,
        val unitSizeSp: Float
    ) : CarMindAction
    data object ToggleHudMode : CarMindAction
    data object ToggleFullscreenMode : CarMindAction
    data object ToggleAlertsMuted : CarMindAction
    data class SetEditingUiOpen(val isOpen: Boolean) : CarMindAction
    data object ResetDashboardToDefaults : CarMindAction
    data class PreviewAlertTone(val toneType: AlertToneType) : CarMindAction

    data object DismissNotice : CarMindAction
    data object DismissDtcAlertBanner : CarMindAction

    // Home customization, VIN & backup actions
    data class UpdateHomeGridColumns(val columns: Int) : CarMindAction
    data class UpdateHomeCardCompact(val compact: Boolean) : CarMindAction
    data class UpdateShowHomeSummaryCard(val show: Boolean) : CarMindAction
    data class SaveHomeSummaryMetrics(val metricIds: List<String>) : CarMindAction
    data class UpdateCurrentDashboardPageColumns(val columns: Int) : CarMindAction
    data class LinkDetectedVinToActiveVehicle(val vin: String) : CarMindAction
    data object DismissVinPrompt : CarMindAction
    data object DeleteSimulatedTrips : CarMindAction
    data class ImportBackupJson(val rawJson: String) : CarMindAction

    // Phase 4: Gemini AI, Sync & Emergency Voice Capture actions
    data class UpdateGeminiFastModel(val modelId: String) : CarMindAction
    data class UpdateGeminiDeepModel(val modelId: String) : CarMindAction
    data class UpdateAiAutoSyncEnabled(val enabled: Boolean) : CarMindAction
    data object FetchGeminiModels : CarMindAction
    data object TestGeminiConnection : CarMindAction
    data class AnalyzeTripWithAi(val tripId: Long) : CarMindAction
    data class GenerateComprehensiveAiReport(val tripCount: Int) : CarMindAction
    data class DeleteAiReport(val reportId: Long) : CarMindAction
    data object DeleteAllAiReports : CarMindAction
    data class DeleteEmergencyCapture(val captureId: Long) : CarMindAction
    data class SelectAiReportForDetail(val report: AiReportRecord?) : CarMindAction
    data object SyncPendingAiNow : CarMindAction
    data object OpenEmergencyCaptureModal : CarMindAction
    data object TriggerInstantEmergencyCheckNoVoice : CarMindAction
    data object CloseEmergencyCaptureModal : CarMindAction
    data class UpdateEmergencyDraftNote(val note: String) : CarMindAction
    data object StartEmergencyVoiceRecording : CarMindAction
    data object StopEmergencyVoiceRecording : CarMindAction
    data object DiscardEmergencyVoiceRecording : CarMindAction
    data object SubmitEmergencyCapture : CarMindAction

    // Phase 5: Multi-Vehicle Profiles & Maintenance Actions
    data class SelectActiveVehicle(val vehicleId: Long) : CarMindAction
    data class SaveVehicleProfile(val profile: VehicleProfile) : CarMindAction
    data class DeleteVehicleProfile(val vehicleId: Long) : CarMindAction
    data class UpdateVehicleOdometer(val odometerKm: Float) : CarMindAction
    data class SaveMaintenanceReminder(val reminder: MaintenanceReminder) : CarMindAction
    data class DeleteMaintenanceReminder(val reminderId: Long) : CarMindAction
    data class MarkMaintenanceServiced(
        val reminderId: Long,
        val odometerKm: Float,
        val costSar: Float,
        val shopName: String,
        val notes: String
    ) : CarMindAction
    data class SaveMaintenanceLog(val log: MaintenanceLog) : CarMindAction
    data class DeleteMaintenanceLog(val logId: Long) : CarMindAction

    // Batch 2: Themes, Dashboard Templates, Sport Mode, Shift Light, Floating Mini-HUD,
    // Auto-Launch, Warm-Up Banner, End-of-Trip Popup, Smart Conditional Alerts
    data class UpdateThemeAccentColorHex(val hex: String) : CarMindAction
    data class AddDashboardPageFromTemplate(val templateId: DashboardTemplateId) : CarMindAction

    data object ToggleSportMode : CarMindAction
    data object ResetSportModePeaks : CarMindAction

    data class UpdateShiftLightWarningRpm(val rpm: Int) : CarMindAction
    data class UpdateShiftLightRedlineRpm(val rpm: Int) : CarMindAction
    data class UpdateShiftLightActivationMode(val mode: ShiftLightActivationMode) : CarMindAction
    data class UpdateShiftLightDisplayStyle(val style: ShiftLightDisplayStyle) : CarMindAction
    data class UpdateShiftLightFlashColor(val color: ShiftLightFlashColor) : CarMindAction
    data class UpdateShiftLightAudioEnabled(val enabled: Boolean) : CarMindAction

    data class SetFloatingHudEnabled(val enabled: Boolean) : CarMindAction
    data class UpdateFloatingHudAutoOnDangerOnly(val enabled: Boolean) : CarMindAction
    data class UpdateLiteGraphicsMode(val enabled: Boolean) : CarMindAction
    data class UpdateFloatingHudSensors(val sensorIds: List<String>) : CarMindAction
    data class UpdateFloatingHudSize(val size: FloatingHudSize) : CarMindAction
    data class UpdateFloatingHudOpacity(val percent: Int) : CarMindAction
    data class UpdateFloatingHudLayout(val layout: FloatingHudLayout) : CarMindAction
    data class UpdateFloatingHudPositionLocked(val locked: Boolean) : CarMindAction
    data object ResetFloatingHudPosition : CarMindAction

    data class UpdateAutoLaunchTarget(val target: AutoLaunchTarget) : CarMindAction
    data class UpdateAutoLaunchOnEngineStart(val enabled: Boolean) : CarMindAction

    // v1.5: Global Apply-All, Format Painter, Page Clone, Custom Presets & 3-Way Theme Sharing
    data class UpdateAppFontStyle(val style: TitleFontStyle) : CarMindAction
    data class ApplyGlobalStyleBatch(val request: GlobalBatchStyleRequest) : CarMindAction
    data object UndoGlobalStyleBatch : CarMindAction
    data class ApplyWidgetFormatPainter(
        val sourcePageId: String,
        val sourceWidget: WidgetConfig,
        val flags: StyleCopyFlags,
        val targetPageId: String,
        val targetWidgetIds: Set<String>,
        val applyToAllPages: Boolean
    ) : CarMindAction
    data class DuplicateDashboardPage(val pageId: String) : CarMindAction
    data class SavePageAsCustomPreset(val pageId: String, val presetName: String) : CarMindAction
    data class ApplyCustomDashboardPreset(val presetId: String) : CarMindAction
    data class RenameCustomDashboardPreset(val presetId: String, val newName: String) : CarMindAction
    data class DeleteCustomDashboardPreset(val presetId: String) : CarMindAction
    data class ImportThemeStylePackage(
        val rawPayload: String,
        val importPage: Boolean = true,
        val importThemeAndGlobal: Boolean = true
    ) : CarMindAction

    data class UpdateWarmUpBannerEnabled(val enabled: Boolean) : CarMindAction
    data class UpdateWarmUpTargetTempC(val tempC: Int) : CarMindAction
    data class UpdateEndOfTripPopupEnabled(val enabled: Boolean) : CarMindAction
    data object DismissEndOfTripPopup : CarMindAction
    data object SaveAndCloseEndOfTripPopupNow : CarMindAction

    data class SaveConditionalAlertRule(val rule: ConditionalAlertRule) : CarMindAction
    data class ToggleConditionalAlertRule(val ruleId: String, val enabled: Boolean) : CarMindAction
    data class DeleteConditionalAlertRule(val ruleId: String) : CarMindAction
    data object ResetBuiltInConditionalAlerts : CarMindAction
    data object DismissActiveConditionalAlert : CarMindAction

    // Batch 3: Multi-Turn AI Chat, Guided Lab, Custom PIDs & Terminal, Virtual Dyno, Tank Calibration
    data class SelectAiAdvisorTab(val tab: AiAdvisorTab) : CarMindAction
    data object StartNewAiChat : CarMindAction
    data class OpenAiChatSession(val sessionId: Long) : CarMindAction
    data class DiscussReportInAiChat(val report: AiReportRecord) : CarMindAction
    data class DiscussTripInAiChat(val trip: TripRecord) : CarMindAction
    data class DiscussEmergencyInAiChat(
        val capture: EmergencyCaptureRecord,
        val report: AiReportRecord? = null
    ) : CarMindAction
    data class SendAiChatMessage(val text: String) : CarMindAction
    data class DeleteAiChatSession(val sessionId: Long) : CarMindAction

    data class SelectGuidedTestType(val testType: GuidedTestType) : CarMindAction
    data class StartGuidedTest(val testType: GuidedTestType) : CarMindAction
    data object CancelGuidedTest : CarMindAction
    data class DeleteGuidedTestResult(val id: Long) : CarMindAction

    data class SaveCustomPid(val pid: CustomPidDefinition) : CarMindAction
    data class ToggleCustomPidEnabled(val id: Long, val enabled: Boolean) : CarMindAction
    data class DeleteCustomPid(val id: Long) : CarMindAction
    data class TestCustomPid(val pid: CustomPidDefinition) : CarMindAction
    data object ClearCustomPidTestResult : CarMindAction
    data class AskGeminiForPidFormula(
        val name: String,
        val commandHex: String,
        val sampleResponse: String? = null
    ) : CarMindAction
    data object ClearPidFormulaSuggestion : CarMindAction
    data class SendElmTerminalCommand(val command: String) : CarMindAction
    data object ClearElmTerminalLog : CarMindAction

    data class SelectPerformanceHubTab(val tab: PerformanceHubTab) : CarMindAction
    data object StartVirtualDynoPull : CarMindAction
    data class StopAndSaveVirtualDynoPull(val note: String = "") : CarMindAction
    data object CancelVirtualDynoPull : CarMindAction
    data object SimulateMockDynoPull : CarMindAction
    data class SelectDynoCompareRuns(val primaryId: Long?, val compareId: Long?) : CarMindAction
    data class DeleteDynoRun(val id: Long) : CarMindAction
    data class UpdateActiveVehicleWeight(val weightKg: Float) : CarMindAction

    data class UpdateActiveVehicleTankCapacity(val capacityLiters: Float) : CarMindAction
    data class LogFuelFillup(
        val pumpLiters: Float,
        val costSar: Float,
        val fullTank: Boolean
    ) : CarMindAction
    data class DeleteFuelFillup(val id: Long) : CarMindAction
    data class ApplySuggestedFuelCalibration(val factor: Float) : CarMindAction

    // Visual Upgrade Batch 1 (v1.1): Full Visual Themes, Theme Studio, Auto Day/Night, Sunlight Boost, Scale & Layouts
    data class SelectFullTheme(val themeId: String) : CarMindAction
    data class ApplyCustomThemeConfig(val config: CustomThemeConfig, val activate: Boolean = true) : CarMindAction
    data class SaveCustomTheme(val name: String, val config: CustomThemeConfig) : CarMindAction
    data class DeleteSavedCustomTheme(val themeId: String) : CarMindAction
    data class UpdateAutoDayNight(
        val enabled: Boolean,
        val dayThemeId: String,
        val nightThemeId: String
    ) : CarMindAction
    data object ToggleSunlightBoost : CarMindAction
    data class UpdateCarDisplayScale(val scale: CarDisplayScale) : CarMindAction
    data class UpdateNavigationLayoutMode(val mode: NavigationLayoutMode) : CarMindAction
    data class UpdateHomeCardsStyle(val style: HomeCardsStyle) : CarMindAction
    data class UpdateSurfaceTexture(val texture: SurfaceTexture) : CarMindAction
    data class UpdateThemeColorOverrides(
        val accentHex: String?,
        val needleHex: String?,
        val warningHex: String?,
        val dangerHex: String?
    ) : CarMindAction
    data object ResetThemeColorOverrides : CarMindAction

    // In-App OTA Updater
    data class UpdateOtaManifestUrl(val url: String) : CarMindAction
    data object CheckForAppUpdate : CarMindAction
    data class StartOtaDownload(val release: AppUpdateReleaseInfo) : CarMindAction
    data object CancelOtaOperation : CarMindAction
    data object DismissOtaError : CarMindAction
}

// =========================================================================
// Batch 3 Sub-States
// =========================================================================

data class AiChatUiState(
    val selectedTab: AiAdvisorTab = AiAdvisorTab.CHAT,
    val sessions: List<AiChatSession> = emptyList(),
    val activeSession: AiChatSession? = null,
    val activeMessages: List<AiChatMessage> = emptyList(),
    val isSending: Boolean = false,
    val errorArabic: String? = null,
    val isReportFollowUp: Boolean = false
)

data class GuidedLabUiState(
    val selectedTestType: GuidedTestType = GuidedTestType.ALTERNATOR_CHARGING,
    val liveProgress: GuidedTestLiveProgress? = null,
    val resultsHistory: List<GuidedTestResultRecord> = emptyList(),
    val latestResult: GuidedTestResultRecord? = null
)

data class CustomPidsUiState(
    val pids: List<CustomPidDefinition> = emptyList(),
    val liveTestResult: CustomPidTestResult? = null,
    val isTestingPid: Boolean = false,
    val aiFormulaSuggestion: String? = null,
    val isAskingFormulaAi: Boolean = false,
    val terminalLog: List<ElmTerminalEntry> = emptyList(),
    val isSendingTerminalCommand: Boolean = false
)

data class VirtualDynoUiState(
    val selectedTab: PerformanceHubTab = PerformanceHubTab.ACCEL_BRAKE,
    val liveDyno: LiveDynoState = LiveDynoState(),
    val runs: List<DynoRunRecord> = emptyList(),
    val primaryRunId: Long? = null,
    val compareRunId: Long? = null
)

data class FuelTankUiState(
    val fillups: List<FuelFillupRecord> = emptyList(),
    val tankStatus: TankStatusSummary = TankStatusSummary()
)

data class Batch3UiState(
    val aiChat: AiChatUiState = AiChatUiState(),
    val guidedLab: GuidedLabUiState = GuidedLabUiState(),
    val customPids: CustomPidsUiState = CustomPidsUiState(),
    val virtualDyno: VirtualDynoUiState = VirtualDynoUiState(),
    val fuelTank: FuelTankUiState = FuelTankUiState(),
    val smartDriftReport: SmartDriftReport = SmartDriftReport(
        hasEnoughData = false,
        recentCount = 0,
        baselineCount = 0,
        recentAvgIatC = 0f,
        baselineAvgIatC = 0f,
        alerts = emptyList()
    ),
    val monthlyCostSummary: MonthlyCostSummary = MonthlyCostSummary(
        currentMonthLabelArabic = "",
        previousMonthLabelArabic = "",
        currentDistanceKm = 0f,
        currentFuelCostSar = 0f,
        currentMaintenanceCostSar = 0f,
        totalCurrentCostSar = 0f,
        currentCostPerKmSar = 0f,
        previousCostPerKmSar = 0f,
        costPerKmChangePercent = null,
        hasPreviousMonthComparison = false
    ),
    val maintenanceImpactsByLogId: Map<Long, MaintenanceImpactReport> = emptyMap()
)

/**
 * Helper to translate an engine [ObdError] notice when an operation returns Result.failure.
 */
fun Throwable?.toObdErrorOrNull(): ObdError? =
    (this as? com.hussain.carmind.domain.obd.ObdException)?.error

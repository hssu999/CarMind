package com.hussain.carmind.ui.viewmodel

import com.hussain.carmind.core.coroutines.DispatcherProvider
import com.hussain.carmind.data.ai.AiChatRepository
import com.hussain.carmind.data.ai.GeminiApiClient
import com.hussain.carmind.data.diagnostics.GuidedDiagnosticEngine
import com.hussain.carmind.data.diagnostics.GuidedDiagnosticRepository
import com.hussain.carmind.data.fuel.FuelFillupRepository
import com.hussain.carmind.data.obd.CustomPidRepository
import com.hussain.carmind.data.obd.Elm327Protocol
import com.hussain.carmind.data.obd.PidFormulaEvaluator
import com.hussain.carmind.data.performance.VirtualDynoRepository
import com.hussain.carmind.data.preferences.CarMindPreferences
import com.hussain.carmind.data.preferences.UserPreferencesRepository
import com.hussain.carmind.data.vehicle.VehicleRepository
import com.hussain.carmind.domain.ai.AiChatRole
import com.hussain.carmind.domain.ai.AiReportRecord
import com.hussain.carmind.domain.ai.EmergencyCaptureRecord
import com.hussain.carmind.domain.diagnostics.GuidedTestType
import com.hussain.carmind.domain.diagnostics.SmartDriftDetector
import com.hussain.carmind.domain.fuel.FuelFillupRecord
import com.hussain.carmind.domain.fuel.FuelTankCalculator
import com.hussain.carmind.domain.maintenance.MaintenanceImpactAnalyzer
import com.hussain.carmind.domain.maintenance.MaintenanceLog
import com.hussain.carmind.domain.maintenance.MonthlyCostAnalyzer
import com.hussain.carmind.domain.model.VehicleTelemetry
import com.hussain.carmind.domain.obd.CustomPidDefinition
import com.hussain.carmind.domain.obd.DtcRecord
import com.hussain.carmind.domain.obd.ElmTerminalEntry
import com.hussain.carmind.domain.obd.ObdConnectionState
import com.hussain.carmind.domain.obd.ObdEngine
import com.hussain.carmind.domain.performance.DynoCurvePoint
import com.hussain.carmind.domain.performance.DynoRunRecord
import com.hussain.carmind.domain.performance.LiveDynoState
import com.hussain.carmind.domain.performance.VirtualDynoCalculator
import com.hussain.carmind.domain.trip.LiveTripState
import com.hussain.carmind.domain.trip.TripRecord
import com.hussain.carmind.domain.trip.TripSample
import com.hussain.carmind.domain.trip.TripTimelineAnalyzer
import com.hussain.carmind.domain.vehicle.VehicleProfile
import com.hussain.carmind.ui.common.CarBidi
import com.hussain.carmind.ui.state.AiAdvisorTab
import com.hussain.carmind.ui.state.AiChatUiState
import com.hussain.carmind.ui.state.Batch3UiState
import com.hussain.carmind.ui.state.CarMindAction
import com.hussain.carmind.ui.state.CustomPidsUiState
import com.hussain.carmind.ui.state.FuelTankUiState
import com.hussain.carmind.ui.state.GuidedLabUiState
import com.hussain.carmind.ui.state.PerformanceHubTab
import com.hussain.carmind.ui.state.SensorCatalog
import com.hussain.carmind.ui.state.VirtualDynoUiState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Clean modular coordinator inside ViewModel scope handling all Batch 3 features:
 * - Multi-turn CarMind AI Chat & context injection + offline archive
 * - 5-Test Guided Diagnostic Lab + Adaptive Smart Drift Baseline
 * - Custom PIDs (Mode 22 / formula parser / SensorCatalog sync) & ELM327 Terminal
 * - Virtual Dyno curve recorder & SQLite comparison
 * - Smart Fuel Tank Calculator, Pump Fill-Up Calibration, Monthly Cost-Per-Km & Maintenance Impact.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class CarMindBatch3Coordinator(
    private val scope: CoroutineScope,
    private val dispatcherProvider: DispatcherProvider,
    private val preferencesFlow: StateFlow<CarMindPreferences>,
    private val userPreferencesRepository: UserPreferencesRepository,
    private val activeVehicleFlow: Flow<VehicleProfile>,
    private val vehicleRepository: VehicleRepository?,
    private val activeEngineProvider: () -> ObdEngine,
    private val allEngines: List<ObdEngine>,
    private val activeTelemetryFlow: Flow<VehicleTelemetry>,
    private val liveTripFlow: Flow<LiveTripState>,
    private val tripsForActiveVehicleFlow: Flow<List<TripRecord>>,
    private val logsForActiveVehicleFlow: Flow<List<MaintenanceLog>>,
    private val activeDtcsProvider: () -> List<DtcRecord>,
    private val aiChatRepository: AiChatRepository?,
    private val geminiApiClient: GeminiApiClient?,
    private val customPidRepository: CustomPidRepository?,
    private val guidedDiagnosticRepository: GuidedDiagnosticRepository?,
    private val guidedDiagnosticEngine: GuidedDiagnosticEngine?,
    private val virtualDynoRepository: VirtualDynoRepository?,
    private val fuelFillupRepository: FuelFillupRepository?,
    private val loadTripSamples: (suspend (Long) -> List<TripSample>)? = null,
    private val emitNotice: (String) -> Unit,
    private val openAiAdvisorScreen: () -> Unit
) {
    private val selectedAiTab = MutableStateFlow(AiAdvisorTab.CHAT)
    private val activeChatSessionId = MutableStateFlow<Long?>(null)
    private val isChatSending = MutableStateFlow(false)
    private val chatError = MutableStateFlow<String?>(null)

    private val selectedGuidedTest = MutableStateFlow(GuidedTestType.ALTERNATOR_CHARGING)
    private val guidedProgress = MutableStateFlow<com.hussain.carmind.domain.diagnostics.GuidedTestLiveProgress?>(null)
    private val latestGuidedResult = MutableStateFlow<com.hussain.carmind.domain.diagnostics.GuidedTestResultRecord?>(null)
    private var guidedJob: Job? = null

    private val liveTestResult = MutableStateFlow<com.hussain.carmind.domain.obd.CustomPidTestResult?>(null)
    private val isTestingPid = MutableStateFlow(false)
    private val aiFormulaSuggestion = MutableStateFlow<String?>(null)
    private val isAskingFormulaAi = MutableStateFlow(false)
    private val terminalLog = MutableStateFlow<List<ElmTerminalEntry>>(emptyList())
    private val isSendingTerminal = MutableStateFlow(false)
    private var terminalEntrySeq = 0L

    private val selectedPerfTab = MutableStateFlow(PerformanceHubTab.ACCEL_BRAKE)
    private val liveDynoFlow = MutableStateFlow(LiveDynoState())
    private val primaryDynoRunId = MutableStateFlow<Long?>(null)
    private val compareDynoRunId = MutableStateFlow<Long?>(null)
    private val rawDynoPoints = ArrayList<DynoCurvePoint>(180)
    private var lastDynoSpeedKmh = 0
    private var lastDynoSampleMs = 0L

    private val activeVehicleIdFlow: Flow<Long> = activeVehicleFlow.map { it.id }.distinctUntilChanged()

    private val chatSessionsFlow = activeVehicleIdFlow.flatMapLatest { vid ->
        aiChatRepository?.observeSessionsForVehicle(vid) ?: flowOf(emptyList())
    }

    private val activeChatMessagesFlow = activeChatSessionId.flatMapLatest { sid ->
        if (sid == null || sid <= 0L) flowOf(emptyList())
        else aiChatRepository?.observeMessages(sid) ?: flowOf(emptyList())
    }

    private val customPidsFlow = activeVehicleIdFlow.flatMapLatest { vid ->
        customPidRepository?.observePidsForVehicle(vid) ?: flowOf(emptyList())
    }

    private val guidedResultsFlow = activeVehicleIdFlow.flatMapLatest { vid ->
        guidedDiagnosticRepository?.observeResultsForVehicle(vid) ?: flowOf(emptyList())
    }

    private val dynoRunsFlow = activeVehicleIdFlow.flatMapLatest { vid ->
        virtualDynoRepository?.observeRunsForVehicle(vid) ?: flowOf(emptyList())
    }

    private val fuelFillupsFlow = activeVehicleIdFlow.flatMapLatest { vid ->
        fuelFillupRepository?.observeFillupsForVehicle(vid) ?: flowOf(emptyList())
    }

    private val aiChatUiFlow: Flow<AiChatUiState> = combine(
        selectedAiTab,
        chatSessionsFlow,
        activeChatSessionId,
        activeChatMessagesFlow,
        combine(isChatSending, chatError) { s, e -> s to e }
    ) { tab, sessions, activeId, messages, (sending, err) ->
        val activeSession = activeId?.let { id -> sessions.firstOrNull { it.id == id } }
        AiChatUiState(
            selectedTab = tab,
            sessions = sessions,
            activeSession = activeSession,
            activeMessages = messages,
            isSending = sending,
            errorArabic = err,
            isReportFollowUp = activeSession?.reportId != null ||
                activeSession?.contextSnapshotJson?.isNotBlank() == true
        )
    }

    private val guidedLabUiFlow: Flow<GuidedLabUiState> = combine(
        selectedGuidedTest,
        guidedProgress,
        guidedResultsFlow,
        latestGuidedResult
    ) { selectedType, prog, history, latest ->
        GuidedLabUiState(
            selectedTestType = selectedType,
            liveProgress = prog,
            resultsHistory = history,
            latestResult = latest
        )
    }

    private val customPidsUiFlow: Flow<CustomPidsUiState> = combine(
        customPidsFlow,
        liveTestResult,
        combine(isTestingPid, aiFormulaSuggestion, isAskingFormulaAi) { t, sug, ask -> Triple(t, sug, ask) },
        terminalLog,
        isSendingTerminal
    ) { pids, testRes, (testing, sug, asking), term, sendingTerm ->
        CustomPidsUiState(
            pids = pids,
            liveTestResult = testRes,
            isTestingPid = testing,
            aiFormulaSuggestion = sug,
            isAskingFormulaAi = asking,
            terminalLog = term,
            isSendingTerminalCommand = sendingTerm
        )
    }

    private val virtualDynoUiFlow: Flow<VirtualDynoUiState> = combine(
        selectedPerfTab,
        liveDynoFlow,
        dynoRunsFlow,
        primaryDynoRunId,
        compareDynoRunId
    ) { tab, live, runs, primaryId, cmpId ->
        val resolvedPrimary = primaryId?.takeIf { id -> runs.any { it.id == id } } ?: runs.firstOrNull()?.id
        val resolvedCompare = cmpId?.takeIf { id -> id != resolvedPrimary && runs.any { it.id == id } }
        VirtualDynoUiState(
            selectedTab = tab,
            liveDyno = live,
            runs = runs,
            primaryRunId = resolvedPrimary,
            compareRunId = resolvedCompare
        )
    }

    private val fuelTankAndAnalyticsFlow = combine(
        activeVehicleFlow,
        preferencesFlow,
        tripsForActiveVehicleFlow,
        logsForActiveVehicleFlow,
        combine(fuelFillupsFlow, liveTripFlow, activeTelemetryFlow.map { it.fuelLevelPercent }.distinctUntilChanged()) { f, l, ecuFuel ->
            Triple(f, l, ecuFuel)
        }
    ) { vehicle, prefs, trips, logs, (fillups, liveTrip, ecuFuel) ->
        val tank = FuelTankCalculator.computeTankStatus(
            tankCapacityLiters = vehicle.tankCapacityLiters,
            fillups = fillups,
            trips = trips,
            currentLiveFuelLiters = liveTrip.totalFuelLiters,
            fallbackAvgEconomyKmPerL = liveTrip.avgFuelEconomyKmPerL,
            currentMafFactor = prefs.mafCalibrationFactor,
            ecuFuelLevelPercent = ecuFuel
        )
        val drift = SmartDriftDetector.analyze(trips)
        val monthly = MonthlyCostAnalyzer.calculate(trips = trips, logs = logs)
        val impacts = logs
            .sortedByDescending { it.serviceDateMs }
            .take(25)
            .associate { log -> log.id to MaintenanceImpactAnalyzer.analyze(log, trips) }
        AnalyticsBundle(
            fuelTank = FuelTankUiState(fillups = fillups, tankStatus = tank),
            smartDrift = drift,
            monthlyCost = monthly,
            impacts = impacts
        )
    }.flowOn(dispatcherProvider.default)

    val isDynoRecordingFlow: Flow<Boolean> = liveDynoFlow.map { it.isRecording }.distinctUntilChanged()

    val state: StateFlow<Batch3UiState> = combine(
        aiChatUiFlow,
        guidedLabUiFlow,
        customPidsUiFlow,
        virtualDynoUiFlow,
        fuelTankAndAnalyticsFlow
    ) { aiChat, guided, custom, dyno, analytics ->
        Batch3UiState(
            aiChat = aiChat,
            guidedLab = guided,
            customPids = custom,
            virtualDyno = dyno,
            fuelTank = analytics.fuelTank,
            smartDriftReport = analytics.smartDrift,
            monthlyCostSummary = analytics.monthlyCost,
            maintenanceImpactsByLogId = analytics.impacts
        )
    }.flowOn(dispatcherProvider.default).stateIn(
        scope = scope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = Batch3UiState()
    )

    init {
        // Keep SensorCatalog & all OBD engines synchronized with enabled Custom PIDs.
        scope.launch {
            customPidsFlow.collect { pids ->
                SensorCatalog.updateCustomPids(pids)
                allEngines.forEach { it.updateCustomPids(pids) }
            }
        }
        // Sample telemetry continuously when Virtual Dyno recording is armed/active.
        scope.launch(dispatcherProvider.default) {
            combine(activeTelemetryFlow, activeVehicleFlow) { tel, veh -> tel to veh }
                .collect { (tel, veh) ->
                    val dyno = liveDynoFlow.value
                    if (!dyno.isRecording) return@collect
                    val now = if (tel.timestampMillis > 0L) tel.timestampMillis else System.currentTimeMillis()
                    val dtSec = if (lastDynoSampleMs > 0L) {
                        ((now - lastDynoSampleMs).coerceAtLeast(30L) / 1000f)
                    } else 0.12f
                    val (hp, tq) = VirtualDynoCalculator.estimateInstantPower(
                        rpm = tel.rpm,
                        speedKmh = tel.speed,
                        prevSpeedKmh = lastDynoSpeedKmh,
                        deltaSeconds = dtSec,
                        mafGs = tel.maf,
                        vehicleWeightKg = veh.vehicleWeightKg
                    )
                    lastDynoSpeedKmh = tel.speed
                    lastDynoSampleMs = now

                    if (tel.rpm >= 1000 && hp > 1f) {
                        val pt = DynoCurvePoint(
                            rpm = tel.rpm,
                            speedKmh = tel.speed,
                            hp = hp,
                            torqueNm = tq
                        )
                        synchronized(rawDynoPoints) {
                            rawDynoPoints.add(pt)
                        }
                    }
                    val smoothed = synchronized(rawDynoPoints) {
                        VirtualDynoCalculator.buildSmoothedCurve(rawDynoPoints.toList())
                    }
                    liveDynoFlow.value = dyno.copy(
                        sampleCount = synchronized(rawDynoPoints) { rawDynoPoints.size },
                        currentRpm = tel.rpm,
                        currentHp = hp,
                        currentTorqueNm = tq,
                        peakHpSoFar = maxOf(dyno.peakHpSoFar, hp),
                        peakTorqueSoFar = maxOf(dyno.peakTorqueSoFar, tq),
                        livePoints = smoothed
                    )
                }
        }
    }

    fun handleAction(action: CarMindAction): Boolean {
        when (action) {
            is CarMindAction.SelectAiAdvisorTab -> {
                selectedAiTab.value = action.tab
                return true
            }
            CarMindAction.StartNewAiChat -> {
                startNewChat(title = "محادثة جديدة", reportId = null, contextJson = "")
                return true
            }
            is CarMindAction.OpenAiChatSession -> {
                activeChatSessionId.value = action.sessionId
                chatError.value = null
                selectedAiTab.value = AiAdvisorTab.CHAT
                return true
            }
            is CarMindAction.DiscussReportInAiChat -> {
                openReportFollowUpChat(action.report)
                return true
            }
            is CarMindAction.DiscussTripInAiChat -> {
                openTripFollowUpChat(action.trip)
                return true
            }
            is CarMindAction.DiscussEmergencyInAiChat -> {
                openEmergencyFollowUpChat(action.capture, action.report)
                return true
            }
            is CarMindAction.SendAiChatMessage -> {
                sendChatMessage(action.text)
                return true
            }
            is CarMindAction.DeleteAiChatSession -> {
                deleteChatSession(action.sessionId)
                return true
            }

            is CarMindAction.SelectGuidedTestType -> {
                if (guidedProgress.value?.isRunning != true) {
                    selectedGuidedTest.value = action.testType
                }
                return true
            }
            is CarMindAction.StartGuidedTest -> {
                startGuidedTest(action.testType)
                return true
            }
            CarMindAction.CancelGuidedTest -> {
                cancelGuidedTest()
                return true
            }
            is CarMindAction.DeleteGuidedTestResult -> {
                scope.launch { guidedDiagnosticRepository?.deleteResult(action.id) }
                return true
            }

            is CarMindAction.SaveCustomPid -> {
                saveCustomPid(action.pid)
                return true
            }
            is CarMindAction.ToggleCustomPidEnabled -> {
                scope.launch { customPidRepository?.toggleCustomPidEnabled(action.id, action.enabled) }
                return true
            }
            is CarMindAction.DeleteCustomPid -> {
                scope.launch { customPidRepository?.deleteCustomPid(action.id) }
                return true
            }
            is CarMindAction.TestCustomPid -> {
                testCustomPid(action.pid)
                return true
            }
            CarMindAction.ClearCustomPidTestResult -> {
                liveTestResult.value = null
                return true
            }
            is CarMindAction.AskGeminiForPidFormula -> {
                askGeminiForPidFormula(action.name, action.commandHex, action.sampleResponse)
                return true
            }
            CarMindAction.ClearPidFormulaSuggestion -> {
                aiFormulaSuggestion.value = null
                return true
            }
            is CarMindAction.SendElmTerminalCommand -> {
                sendTerminalCommand(action.command)
                return true
            }
            CarMindAction.ClearElmTerminalLog -> {
                terminalLog.value = emptyList()
                return true
            }

            is CarMindAction.SelectPerformanceHubTab -> {
                selectedPerfTab.value = action.tab
                return true
            }
            CarMindAction.StartVirtualDynoPull -> {
                startVirtualDynoPull()
                return true
            }
            is CarMindAction.StopAndSaveVirtualDynoPull -> {
                stopAndSaveVirtualDynoPull(action.note)
                return true
            }
            CarMindAction.CancelVirtualDynoPull -> {
                cancelVirtualDynoPull()
                return true
            }
            CarMindAction.SimulateMockDynoPull -> {
                simulateMockDynoPull()
                return true
            }
            is CarMindAction.SelectDynoCompareRuns -> {
                primaryDynoRunId.value = action.primaryId
                compareDynoRunId.value = action.compareId
                return true
            }
            is CarMindAction.DeleteDynoRun -> {
                scope.launch { virtualDynoRepository?.deleteRun(action.id) }
                return true
            }
            is CarMindAction.UpdateActiveVehicleWeight -> {
                scope.launch {
                    val v = latestActiveVehicle()
                    vehicleRepository?.updateVehicleTankAndWeight(v.id, vehicleWeightKg = action.weightKg)
                    emitNotice("تم حفظ وزن السيارة (${action.weightKg.roundToInt()} كجم)")
                }
                return true
            }

            is CarMindAction.UpdateActiveVehicleTankCapacity -> {
                scope.launch {
                    val v = latestActiveVehicle()
                    vehicleRepository?.updateVehicleTankAndWeight(v.id, tankCapacityLiters = action.capacityLiters)
                    emitNotice("تم تحديث سعة التانكي (${CarBidi.formatDecimal(action.capacityLiters, 0)} لتر)")
                }
                return true
            }
            is CarMindAction.LogFuelFillup -> {
                logFuelFillup(action.pumpLiters, action.costSar, action.fullTank)
                return true
            }
            is CarMindAction.DeleteFuelFillup -> {
                scope.launch { fuelFillupRepository?.deleteFillup(action.id) }
                return true
            }
            is CarMindAction.ApplySuggestedFuelCalibration -> {
                scope.launch {
                    userPreferencesRepository.setMafCalibrationFactor(action.factor.coerceIn(0.6f, 1.5f))
                    emitNotice("تمت معايرة معامل الوقود تلقائياً (${CarBidi.formatDecimal(action.factor, 3)})")
                }
                return true
            }

            else -> return false
        }
    }

    private fun latestActiveVehicle(): VehicleProfile =
        vehicleRepository?.activeVehicle?.value ?: VehicleProfile(name = "سيارتي")

    private fun latestActiveEngine(): ObdEngine = activeEngineProvider()

    private fun startNewChat(title: String, reportId: Long?, contextJson: String) {
        scope.launch {
            val repo = aiChatRepository ?: return@launch
            val v = latestActiveVehicle()
            val created = repo.createSession(
                vehicleId = v.id,
                title = title,
                reportId = reportId,
                contextSnapshotJson = contextJson
            )
            activeChatSessionId.value = created.id
            chatError.value = null
            selectedAiTab.value = AiAdvisorTab.CHAT
            openAiAdvisorScreen()
        }
    }

    private fun openReportFollowUpChat(report: AiReportRecord) {
        scope.launch {
            val repo = aiChatRepository ?: return@launch
            val existing = repo.findLatestSessionForReport(report.vehicleId, report.id)
            if (existing != null) {
                activeChatSessionId.value = existing.id
            } else {
                val snapshot = "نوع التقرير: ${report.type.titleArabic}\n" +
                    "مستوى الخطورة: ${report.severity.titleArabic}\n" +
                    "ملخص التقرير:\n${report.reportText.take(3000)}"
                val created = repo.createSession(
                    vehicleId = report.vehicleId,
                    title = "متابعة: ${report.title.take(40)}",
                    reportId = report.id,
                    contextSnapshotJson = snapshot
                )
                activeChatSessionId.value = created.id
            }
            chatError.value = null
            selectedAiTab.value = AiAdvisorTab.CHAT
            openAiAdvisorScreen()
        }
    }

    private fun openTripFollowUpChat(trip: TripRecord) {
        scope.launch {
            val samples = runCatching { loadTripSamples?.invoke(trip.id).orEmpty() }.getOrDefault(emptyList())
            val timelineText = if (samples.isNotEmpty()) {
                TripTimelineAnalyzer.formatTimelineTextSection(
                    analysis = TripTimelineAnalyzer.analyze(samples),
                    batteryLowThresholdV = preferencesFlow.value.batteryLowAlertThresholdV
                )
            } else {
                TripTimelineAnalyzer.formatCompactEventsFallbackArabic(trip.aiSummaryJson).orEmpty()
            }
            val snapshot = buildString {
                appendLine("بيانات الرحلة #${trip.id}:")
                appendLine("المسافة: ${fmt1(trip.distanceKm)} كم | المدة: ${trip.durationSeconds / 60} دقيقة")
                appendLine("اقتصاد الوقود: ${fmt1(trip.avgFuelEconomyKmPerL)} km/L | أقصى سرعة: ${trip.maxSpeedKmh} km/h | أقصى RPM: ${trip.maxRpm}")
                appendLine("حرارة التبريد (متوسط/أقصى): ${fmt1(trip.avgCoolantC)}°C / ${trip.maxCoolantC}°C | هواء السحب IAT: ${fmt1(trip.avgIatC)}°C")
                appendLine("تصحيح الوقود STFT/LTFT: ${fmt1(trip.avgStft)}% / ${fmt1(trip.avgLtft)}%")
                appendLine("أكواد أعطال الرحلة: ${if (trip.dtcCodes.isEmpty()) "لا توجد" else trip.dtcCodes.joinToString("، ")}")
                appendLine("تقييم الفحص الذاتي: ${trip.healthStatus.titleArabic}")
                appendLine(trip.healthReasons.joinToString(" • "))
                if (timelineText.isNotBlank()) {
                    appendLine()
                    appendLine(timelineText)
                }
            }.trim()
            startNewChat(
                title = "مناقشة رحلة ${fmt1(trip.distanceKm)} كم",
                reportId = null,
                contextJson = snapshot
            )
        }
    }

    private fun openEmergencyFollowUpChat(capture: EmergencyCaptureRecord, report: AiReportRecord?) {
        val snapshot = buildString {
            appendLine("حالة طوارئ مسجلة بتاريخ ${capture.capturedAtMs}:")
            appendLine("الوصف المرفق: ${capture.userNote.ifBlank { "تسجيل صوتي / قراءة أعطال" }}")
            appendLine("الأكواد المرصودة: ${if (capture.dtcCodes.isEmpty()) "بدون أكواد مسجلة" else capture.dtcCodes.joinToString("، ")}")
            appendLine("ملخص اللقطة الحية: ${capture.telemetrySnapshotJson.take(1500)}")
            if (report != null) {
                appendLine("\nتقرير الطوارئ المسبق:\n${report.reportText.take(2200)}")
            }
        }
        startNewChat(
            title = "متابعة حالة طوارئ",
            reportId = report?.id,
            contextJson = snapshot
        )
    }

    private fun sendChatMessage(rawText: String) {
        val clean = rawText.trim()
        if (clean.isEmpty() || isChatSending.value) return
        val repo = aiChatRepository ?: return
        val client = geminiApiClient ?: return

        scope.launch {
            isChatSending.value = true
            chatError.value = null
            try {
                val v = latestActiveVehicle()
                var session = activeChatSessionId.value?.let { repo.getSession(it) }
                val isFirstTurnInAutoSession: Boolean
                if (session == null) {
                    session = repo.createSession(
                        vehicleId = v.id,
                        title = clean.take(45),
                        reportId = null,
                        contextSnapshotJson = ""
                    )
                    activeChatSessionId.value = session.id
                    isFirstTurnInAutoSession = false
                } else {
                    isFirstTurnInAutoSession = session.title == "محادثة جديدة"
                }

                repo.appendMessage(
                    sessionId = session.id,
                    role = AiChatRole.USER,
                    text = clean,
                    updatedTitleIfAuto = if (isFirstTurnInAutoSession) clean.take(45) else null
                )

                val history = repo.getMessagesOnce(session.id)
                val engine = latestActiveEngine()
                val isConnected = engine.connectionState.value is ObdConnectionState.Connected
                val tel = engine.telemetry.value
                val prefs = preferencesFlow.value
                val apiKey = prefs.geminiApiKey

                val replyRes = client.chatMultiTurn(
                    apiKey = apiKey,
                    preferences = prefs,
                    activeVehicle = v,
                    liveTelemetry = tel,
                    isObdConnected = isConnected,
                    activeDtcs = activeDtcsProvider(),
                    historyMessages = history,
                    sessionContextSnapshot = session.contextSnapshotJson
                )
                replyRes.fold(
                    onSuccess = { (replyText, _) ->
                        repo.appendMessage(
                            sessionId = session.id,
                            role = AiChatRole.MODEL,
                            text = replyText
                        )
                    },
                    onFailure = { err ->
                        chatError.value = err.message ?: "تعذّر الحصول على رد من Gemini."
                    }
                )
            } finally {
                isChatSending.value = false
            }
        }
    }

    private fun deleteChatSession(sessionId: Long) {
        scope.launch {
            aiChatRepository?.deleteSession(sessionId)
            if (activeChatSessionId.value == sessionId) {
                activeChatSessionId.value = null
                chatError.value = null
            }
        }
    }

    private fun startGuidedTest(testType: GuidedTestType) {
        val engineRunner = guidedDiagnosticEngine ?: return
        val repo = guidedDiagnosticRepository ?: return
        guidedJob?.cancel()
        selectedGuidedTest.value = testType
        latestGuidedResult.value = null

        guidedJob = scope.launch {
            val obdEngine = latestActiveEngine()
            if (obdEngine.connectionState.value !is ObdConnectionState.Connected) {
                emitNotice("يرجى الاتصال بقطعة OBD أو تفعيل المحاكي قبل بدء الفحص الموجه.")
                return@launch
            }
            val vehicle = latestActiveVehicle()
            val result = engineRunner.runTest(
                vehicleId = vehicle.id,
                testType = testType,
                engine = obdEngine,
                onProgress = { progress -> guidedProgress.value = progress }
            )
            val savedId = repo.saveResult(result)
            val persisted = result.copy(id = savedId)
            guidedProgress.value = null
            latestGuidedResult.value = persisted
            emitNotice("اكتمل ${testType.titleArabic}: ${result.status.labelArabic}")
        }
    }

    private fun cancelGuidedTest() {
        guidedJob?.cancel()
        guidedJob = null
        guidedProgress.value = null
    }

    private fun saveCustomPid(pid: CustomPidDefinition) {
        val validationErr = PidFormulaEvaluator.validate(pid.formula)
        if (validationErr != null) {
            emitNotice(validationErr)
            return
        }
        if (pid.normalizedCommandHex.length < 4) {
            emitNotice("يرجى إدخال كود HEX صحيح (مثل 221E1C أو 015C)")
            return
        }
        scope.launch {
            val vid = latestActiveVehicle().id
            customPidRepository?.saveCustomPid(pid.copy(vehicleId = vid))
            emitNotice("تم حفظ الحساس المخصص «${pid.name.trim()}»")
        }
    }

    private fun testCustomPid(pid: CustomPidDefinition) {
        val validationErr = PidFormulaEvaluator.validate(pid.formula)
        if (validationErr != null) {
            emitNotice(validationErr)
            return
        }
        scope.launch {
            val engine = latestActiveEngine()
            if (engine.connectionState.value !is ObdConnectionState.Connected) {
                emitNotice("يرجى الاتصال بمحول OBD أو المحاكي أولاً لاختبار الكود.")
                return@launch
            }
            isTestingPid.value = true
            try {
                val res = engine.testCustomPid(pid)
                res.fold(
                    onSuccess = { liveTestResult.value = it },
                    onFailure = { emitNotice(it.message ?: "تعذّر اختبار الـ PID") }
                )
            } finally {
                isTestingPid.value = false
            }
        }
    }

    private fun askGeminiForPidFormula(name: String, commandHex: String, sampleResp: String?) {
        val client = geminiApiClient ?: return
        scope.launch {
            isAskingFormulaAi.value = true
            try {
                val v = latestActiveVehicle()
                val res = client.suggestCustomPidFormula(
                    apiKey = preferencesFlow.value.geminiApiKey,
                    preferences = preferencesFlow.value,
                    vehicle = v,
                    pidName = name.ifBlank { "حساس سيارة مخصص" },
                    commandHex = commandHex.ifBlank { "22xxxx" },
                    sampleResponseRaw = sampleResp
                )
                res.fold(
                    onSuccess = { aiFormulaSuggestion.value = it },
                    onFailure = { emitNotice(it.message ?: "تعذّرت استشارة Gemini") }
                )
            } finally {
                isAskingFormulaAi.value = false
            }
        }
    }

    private fun sendTerminalCommand(rawCommand: String) {
        val clean = rawCommand.trim().uppercase(Locale.US)
        if (clean.isBlank() || isSendingTerminal.value) return
        scope.launch {
            val engine = latestActiveEngine()
            if (engine.connectionState.value !is ObdConnectionState.Connected) {
                emitNotice("يرجى الاتصال بقطعة OBD أو المحاكي قبل إرسال أوامر الطرفية.")
                return@launch
            }
            isSendingTerminal.value = true
            try {
                val res = engine.sendRawCommand(clean)
                val reply = res.getOrElse { it.message ?: "ERROR" }
                val isErr = res.isFailure || Elm327Protocol.isErrorResponse(reply)
                val entry = ElmTerminalEntry(
                    id = ++terminalEntrySeq,
                    command = clean,
                    response = reply.ifBlank { "(رد فارغ)" },
                    isError = isErr
                )
                terminalLog.value = (listOf(entry) + terminalLog.value).take(40)
            } finally {
                isSendingTerminal.value = false
            }
        }
    }

    private fun startVirtualDynoPull() {
        scope.launch {
            val engine = latestActiveEngine()
            if (engine.connectionState.value !is ObdConnectionState.Connected) {
                emitNotice("يرجى الاتصال بمحول OBD أو تفعيل المحاكي لبدء قياس الداينو.")
                return@launch
            }
            synchronized(rawDynoPoints) { rawDynoPoints.clear() }
            val snap = engine.telemetry.value
            lastDynoSpeedKmh = snap.speed
            lastDynoSampleMs = if (snap.timestampMillis > 0L) snap.timestampMillis else System.currentTimeMillis()
            liveDynoFlow.value = LiveDynoState(
                isRecording = true,
                sampleCount = 0,
                currentRpm = snap.rpm
            )
            emitNotice("بدأ تسجيل الداينو الافتراضي — ادعس دعسة تسارع كاملة ثم اضغط «إيقاف وحفظ».")
        }
    }

    private fun stopAndSaveVirtualDynoPull(note: String) {
        val captured = synchronized(rawDynoPoints) {
            VirtualDynoCalculator.buildSmoothedCurve(rawDynoPoints.toList()).also { rawDynoPoints.clear() }
        }
        liveDynoFlow.value = LiveDynoState(isRecording = false)
        if (captured.size < 2) {
            emitNotice("نقاط التسارع المسجلة غير كافية — جرّب دعسة أطول من RPM منخفض لعالٍ.")
            return
        }
        scope.launch {
            saveDynoCurve(captured, note)
        }
    }

    private fun cancelVirtualDynoPull() {
        synchronized(rawDynoPoints) { rawDynoPoints.clear() }
        liveDynoFlow.value = LiveDynoState(isRecording = false)
    }

    private fun simulateMockDynoPull() {
        scope.launch {
            val vehicle = latestActiveVehicle()
            val simulated = VirtualDynoCalculator.generateMockPullPoints(vehicle.vehicleWeightKg)
            saveDynoCurve(simulated, "محاكاة داينو افتراضي")
        }
    }

    private suspend fun saveDynoCurve(points: List<DynoCurvePoint>, note: String) {
        val repo = virtualDynoRepository ?: return
        val vehicle = latestActiveVehicle()
        val peakHpPt = points.maxByOrNull { it.hp } ?: return
        val peakTqPt = points.maxByOrNull { it.torqueNm } ?: peakHpPt
        val savedId = repo.saveRun(
            DynoRunRecord(
                vehicleId = vehicle.id,
                timestampMs = System.currentTimeMillis(),
                peakHp = peakHpPt.hp,
                peakTorqueNm = peakTqPt.torqueNm,
                peakHpRpm = peakHpPt.rpm,
                peakTorqueRpm = peakTqPt.rpm,
                vehicleWeightKg = vehicle.vehicleWeightKg,
                points = points,
                note = note.trim()
            )
        )
        primaryDynoRunId.value = savedId
        emitNotice(
            "تم حفظ قياس الداينو: ${CarBidi.isolateLtr("${peakHpPt.hp.roundToInt()} HP @ ${peakHpPt.rpm} RPM")}"
        )
    }

    private fun logFuelFillup(pumpLiters: Float, costSar: Float, fullTank: Boolean) {
        if (pumpLiters <= 0.5f) {
            emitNotice("يرجى إدخال كمية اللترات من الفاتورة بشكل صحيح.")
            return
        }
        val repo = fuelFillupRepository ?: return
        scope.launch {
            val vehicle = latestActiveVehicle()
            val existingTank = state.value.fuelTank.tankStatus
            val appEstimated = existingTank.litersUsedSinceLastFillup
            val currentFactor = preferencesFlow.value.mafCalibrationFactor
            val suggested = if (fullTank && appEstimated >= 3f) {
                FuelTankCalculator.computeSuggestedFactor(
                    currentFactor = currentFactor,
                    pumpLiters = pumpLiters,
                    appEstimatedLiters = appEstimated
                )
            } else currentFactor

            repo.saveFillup(
                FuelFillupRecord(
                    vehicleId = vehicle.id,
                    timestampMs = System.currentTimeMillis(),
                    odometerKm = vehicle.odometerKm,
                    pumpLiters = pumpLiters,
                    appEstimatedLiters = appEstimated,
                    costSar = costSar.coerceAtLeast(0f),
                    fullTankFlag = fullTank,
                    suggestedFactor = suggested
                )
            )
            emitNotice("تم تسجيل تعبئة ${CarBidi.formatDecimal(pumpLiters, 1)} لتر وتحديث التانكي ⛽")
        }
    }

    private fun fmt1(v: Float): String = String.format(Locale.US, "%.1f", v)

    private data class AnalyticsBundle(
        val fuelTank: FuelTankUiState,
        val smartDrift: com.hussain.carmind.domain.diagnostics.SmartDriftReport,
        val monthlyCost: com.hussain.carmind.domain.maintenance.MonthlyCostSummary,
        val impacts: Map<Long, com.hussain.carmind.domain.maintenance.MaintenanceImpactReport>
    )
}

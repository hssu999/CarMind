package com.hussain.carmind.service

import com.hussain.carmind.core.coroutines.DispatcherProvider
import com.hussain.carmind.data.alerts.ConditionalAlertEngine
import com.hussain.carmind.data.audio.CriticalVoiceAlertManager
import com.hussain.carmind.data.gps.GpsTripTracker
import com.hussain.carmind.data.gps.KhobarCornicheRoute
import com.hussain.carmind.data.obd.CustomPidRepository
import com.hussain.carmind.data.obd.FuelEconomyCalculator
import com.hussain.carmind.data.preferences.CarMindPreferences
import com.hussain.carmind.data.preferences.ObdEngineMode
import com.hussain.carmind.data.preferences.UserPreferencesRepository
import com.hussain.carmind.data.trip.TripRepository
import com.hussain.carmind.data.vehicle.VehicleRepository
import com.hussain.carmind.domain.model.VehicleTelemetry
import com.hussain.carmind.domain.obd.ObdConnectionState
import com.hussain.carmind.domain.obd.ObdEngine
import com.hussain.carmind.domain.trip.DrivingScoreCalculator
import com.hussain.carmind.domain.trip.LiveTripState
import com.hussain.carmind.domain.trip.OfflineHealthGuard
import com.hussain.carmind.domain.trip.RegimeStatsSummary
import com.hussain.carmind.domain.trip.TripHealthInput
import com.hussain.carmind.domain.trip.TripHealthStatus
import com.hussain.carmind.domain.trip.TripRecord
import com.hussain.carmind.domain.trip.TripRecorderPhase
import com.hussain.carmind.domain.trip.TripRouteEventType
import com.hussain.carmind.domain.trip.TripRoutePoint
import com.hussain.carmind.domain.trip.TripSample
import com.hussain.carmind.domain.trip.TripTimelineAnalyzer
import com.hussain.carmind.ui.state.TelemetryAnalytics
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Process-scoped intelligent trip lifecycle manager:
 * - Auto-starts recording on `RPM > 300` or vehicle movement (`speed > 0`).
 * - Supports configurable smart resume grace period (default 10 min) across short stops or disconnects.
 * - Accumulates 3-second [TripSample] snapshots, DFCO fuel cut-off detection, driving events, and regime statistics.
 * - Evaluates [OfflineHealthGuard] + builds compact `< 2KB` AI summary JSON upon trip finalization.
 * - Evaluates [CriticalVoiceAlertManager] in both foreground and background.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class TripRecorderManager(
    private val userPreferencesRepository: UserPreferencesRepository,
    private val engineProvider: (ObdEngineMode) -> ObdEngine,
    private val tripRepository: TripRepository,
    private val vehicleRepository: VehicleRepository,
    private val criticalVoiceAlertManager: CriticalVoiceAlertManager? = null,
    private val dispatcherProvider: DispatcherProvider,
    private val gpsTripTracker: GpsTripTracker? = null,
    private val conditionalAlertEngine: ConditionalAlertEngine? = null,
    private val customPidRepository: CustomPidRepository? = null,
    private val clockMillis: () -> Long = System::currentTimeMillis,
    private val onPriorityTripSaved: (() -> Unit)? = null
) {
    private val scope = CoroutineScope(SupervisorJob() + dispatcherProvider.io)
    private val sessionMutex = Mutex()

    private val _liveTripState = MutableStateFlow(LiveTripState())
    val liveTripState: StateFlow<LiveTripState> = _liveTripState.asStateFlow()

    private val _tripEvents = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val tripEvents: SharedFlow<String> = _tripEvents.asSharedFlow()

    @Volatile
    private var observedDtcCodes: List<String> = emptyList()

    @Volatile
    private var activeTftSensorIds: Set<String> = emptySet()

    private val preferencesFlow: StateFlow<CarMindPreferences> =
        userPreferencesRepository.preferences.stateIn(
            scope = scope,
            started = SharingStarted.Eagerly,
            initialValue = CarMindPreferences()
        )

    private var graceTimerJob: Job? = null
    private var activeSession: TripSessionAccumulator? = null
    private var lastLiveSampleTs: Long = -1L
    private var engineOffZeroSinceMs: Long = 0L
    private var recentPreStartCrankingVoltage: Float = 0f
    private var recentPreStartCrankingTsMs: Long = 0L
    private var started = false

    fun start() {
        if (started) return
        started = true

        if (customPidRepository != null) {
            scope.launch {
                vehicleRepository.activeVehicle
                    .map { it.id }
                    .distinctUntilChanged()
                    .flatMapLatest { vehicleId ->
                        customPidRepository.observePidsForVehicle(vehicleId)
                    }
                    .collect { pids ->
                        activeTftSensorIds = TripTimelineAnalyzer.resolveTftSensorIds(pids)
                    }
            }
        }

        val activeEngineFlow: Flow<ObdEngine> = preferencesFlow
            .map { it.engineMode }
            .distinctUntilChanged()
            .map { engineProvider(it) }

        val activeConnFlow = activeEngineFlow.flatMapLatest { it.connectionState }
        val activeTelemetryFlow = activeEngineFlow.flatMapLatest { it.telemetry }
        val activeUnsupportedFlow = activeEngineFlow.flatMapLatest { it.unsupportedSensorIds }

        scope.launch {
            combine(
                activeConnFlow,
                activeTelemetryFlow,
                activeUnsupportedFlow,
                preferencesFlow
            ) { conn, tel, unsupported, prefs ->
                TickBundle(conn, tel, unsupported, prefs)
            }.collect { (conn, tel, unsupported, prefs) ->
                val isConnected = conn is ObdConnectionState.Connected
                criticalVoiceAlertManager?.evaluateTelemetry(
                    telemetry = tel,
                    isConnected = isConnected,
                    preferences = prefs
                )
                conditionalAlertEngine?.let { alertEngine ->
                    val derived = TelemetryAnalytics.compute(
                        telemetry = tel,
                        preferences = prefs,
                        isConnected = isConnected
                    )
                    alertEngine.evaluate(
                        telemetry = tel,
                        derived = derived,
                        preferences = prefs,
                        isConnected = isConnected,
                        unsupportedSensorIds = unsupported
                    )
                }
                handleTelemetryTick(
                    isConnected = isConnected,
                    telemetry = tel,
                    preferences = prefs
                )
            }
        }
    }

    private data class TickBundle(
        val conn: ObdConnectionState,
        val tel: VehicleTelemetry,
        val unsupported: Set<String>,
        val prefs: CarMindPreferences
    )

    fun updateObservedDtcCodes(codes: List<String>) {
        observedDtcCodes = codes.distinct()
    }

    fun finishAndSaveCurrentTripNow() {
        scope.launch {
            val savedMsg = sessionMutex.withLock {
                graceTimerJob?.cancel()
                graceTimerJob = null
                val session = activeSession ?: return@withLock null
                activeSession = null
                lastLiveSampleTs = -1L
                engineOffZeroSinceMs = 0L
                val prefs = preferencesFlow.value
                finalizeSessionLocked(session = session, preferences = prefs, manual = true)
            }
            if (savedMsg != null) {
                _tripEvents.tryEmit(savedMsg)
            } else {
                _tripEvents.tryEmit("لا توجد رحلة نشطة للحفظ حالياً.")
            }
        }
    }

    fun release() {
        graceTimerJob?.cancel()
        graceTimerJob = null
        gpsTripTracker?.stopTracking()
        scope.cancel()
    }

    private suspend fun handleTelemetryTick(
        isConnected: Boolean,
        telemetry: VehicleTelemetry,
        preferences: CarMindPreferences
    ) {
        val nowMs = clockMillis()
        var pendingFinalizeEvent: String? = null
        sessionMutex.withLock {
            // Wall-clock guard: finalize any stale trip across Android Doze / overnight ignition-OFF gaps
            val staleCheckSession = activeSession
            if (staleCheckSession != null) {
                val anchorMs = if (staleCheckSession.phase == TripRecorderPhase.PAUSED_WAITING_RESUME &&
                    staleCheckSession.pausedAtMs > 0L
                ) {
                    staleCheckSession.pausedAtMs
                } else {
                    staleCheckSession.lastActiveTimeMs
                }
                val elapsedGapMs = (nowMs - anchorMs).coerceAtLeast(0L)
                if (elapsedGapMs >= effectiveResumeGraceMs(preferences)) {
                    graceTimerJob?.cancel()
                    graceTimerJob = null
                    activeSession = null
                    lastLiveSampleTs = -1L
                    engineOffZeroSinceMs = 0L
                    pendingFinalizeEvent = finalizeSessionLocked(
                        session = staleCheckSession,
                        preferences = preferences,
                        manual = false
                    )
                }
            }

            if (!isConnected) {
                engineOffZeroSinceMs = 0L
                val session = activeSession
                if (session != null && session.phase == TripRecorderPhase.RECORDING) {
                    transitionToPausedLocked(session, preferences, nowMs)
                }
                return@withLock
            }

            val isEngineRunning = telemetry.rpm > START_RPM_THRESHOLD || telemetry.speed > 0
            val effectiveVoltage = resolveEffectiveBatteryVoltage(telemetry)
            if (telemetry.rpm <= TripTimelineAnalyzer.RUNNING_RPM_THRESHOLD && effectiveVoltage in 4.0f..17.0f) {
                recentPreStartCrankingVoltage = effectiveVoltage
                recentPreStartCrankingTsMs = nowMs
            }

            val existing = activeSession
            if (existing == null) {
                if (isEngineRunning) {
                    val activeVehicle = vehicleRepository.activeVehicle.value
                    val created = TripSessionAccumulator(
                        startTimeMs = nowMs,
                        lastActiveTimeMs = nowMs,
                        isSimulated = preferences.engineMode == ObdEngineMode.MOCK,
                        vehicleId = activeVehicle.id,
                        vehicleName = activeVehicle.name.ifBlank { preferences.vehicleName }
                    )
                    if (recentPreStartCrankingVoltage in 4.0f..17.0f &&
                        (nowMs - recentPreStartCrankingTsMs) in 0L..15_000L
                    ) {
                        created.minCrankingBatteryV = recentPreStartCrankingVoltage
                        if (created.minBatteryV <= 0f || recentPreStartCrankingVoltage < created.minBatteryV) {
                            created.minBatteryV = recentPreStartCrankingVoltage
                        }
                        if (recentPreStartCrankingVoltage < 12.2f) {
                            created.samples.add(
                                TripSample(
                                    timestampMs = recentPreStartCrankingTsMs,
                                    speedKmh = 0,
                                    rpm = 0,
                                    coolantC = telemetry.coolantTemp,
                                    stft = telemetry.stft,
                                    ltft = telemetry.ltft,
                                    mafGs = 0f,
                                    engineLoad = 0f,
                                    fuelEconomyKmPerL = 0f,
                                    batteryVoltage = recentPreStartCrankingVoltage,
                                    intakeAirTempC = telemetry.intakeAirTemp,
                                    throttlePos = telemetry.throttlePosition,
                                    transmissionTempC = TripTimelineAnalyzer.extractTftFromTelemetry(
                                        telemetry = telemetry,
                                        tftSensorIds = activeTftSensorIds
                                    )
                                )
                            )
                        }
                        recentPreStartCrankingVoltage = 0f
                        recentPreStartCrankingTsMs = 0L
                    }
                    observedDtcCodes.forEach { created.dtcCodes.add(it) }
                    activeSession = created
                    lastLiveSampleTs = telemetry.timestampMillis
                    engineOffZeroSinceMs = 0L
                    syncGpsTrackingStateLocked(created, preferences)
                    processSampleIntoSessionLocked(created, telemetry, preferences, nowMs)
                    publishLiveStateLocked(created, preferences)
                }
                return@withLock
            }

            if (existing.phase == TripRecorderPhase.PAUSED_WAITING_RESUME) {
                if (isEngineRunning) {
                    graceTimerJob?.cancel()
                    graceTimerJob = null
                    existing.phase = TripRecorderPhase.RECORDING
                    existing.lastTickTimeMs = nowMs
                    existing.prevSpeedKmh = telemetry.speed.toFloat()
                    engineOffZeroSinceMs = 0L
                    syncGpsTrackingStateLocked(existing, preferences)
                    processSampleIntoSessionLocked(existing, telemetry, preferences, nowMs)
                    publishLiveStateLocked(existing, preferences)
                }
                return@withLock
            }

            syncGpsTrackingStateLocked(existing, preferences)

            // Phase == RECORDING
            if (telemetry.rpm <= STOP_RPM_THRESHOLD && telemetry.speed == 0) {
                if (engineOffZeroSinceMs == 0L) {
                    engineOffZeroSinceMs = nowMs
                } else if (nowMs - engineOffZeroSinceMs >= ENGINE_OFF_CONFIRM_MS) {
                    transitionToPausedLocked(existing, preferences, nowMs)
                    return@withLock
                }
            } else {
                engineOffZeroSinceMs = 0L
            }

            val ts = telemetry.timestampMillis
            if (ts > 0L && ts != lastLiveSampleTs) {
                lastLiveSampleTs = ts
                processSampleIntoSessionLocked(existing, telemetry, preferences, nowMs)
                publishLiveStateLocked(existing, preferences)
            }
        }
        pendingFinalizeEvent?.let { _tripEvents.tryEmit(it) }
    }

    private fun effectiveResumeGraceMs(preferences: CarMindPreferences): Long {
        val configuredMs = preferences.tripResumeGraceMinutes.coerceAtLeast(1) * 60_000L
        return configuredMs.coerceAtMost(MAX_OFFLINE_RESUME_GAP_MS).coerceAtLeast(10_000L)
    }

    private fun transitionToPausedLocked(
        session: TripSessionAccumulator,
        preferences: CarMindPreferences,
        nowMs: Long
    ) {
        if (session.phase == TripRecorderPhase.PAUSED_WAITING_RESUME) return
        session.phase = TripRecorderPhase.PAUSED_WAITING_RESUME
        session.pausedAtMs = nowMs
        gpsTripTracker?.stopTracking()
        val graceMs = effectiveResumeGraceMs(preferences)
        val graceSec = (graceMs / 1_000L).toInt().coerceAtLeast(10)
        session.resumeCountdownSeconds = graceSec
        publishLiveStateLocked(session, preferences)

        graceTimerJob?.cancel()
        graceTimerJob = scope.launch {
            while (isActive) {
                delay(1_000L)
                val shouldFinalize = sessionMutex.withLock {
                    val current = activeSession
                    if (current == null || current !== session ||
                        current.phase != TripRecorderPhase.PAUSED_WAITING_RESUME
                    ) {
                        return@withLock false
                    }
                    val currentGraceMs = effectiveResumeGraceMs(preferencesFlow.value)
                    val elapsedMs = (clockMillis() - current.pausedAtMs).coerceAtLeast(0L)
                    val remaining = (((currentGraceMs - elapsedMs) + 999L) / 1_000L).toInt().coerceAtLeast(0)
                    current.resumeCountdownSeconds = remaining
                    publishLiveStateLocked(current, preferencesFlow.value)
                    elapsedMs >= currentGraceMs || remaining <= 0
                }
                if (shouldFinalize) {
                    val msg = sessionMutex.withLock {
                        val current = activeSession
                        if (current != null && current === session &&
                            current.phase == TripRecorderPhase.PAUSED_WAITING_RESUME
                        ) {
                            activeSession = null
                            lastLiveSampleTs = -1L
                            finalizeSessionLocked(
                                session = current,
                                preferences = preferencesFlow.value,
                                manual = false
                            )
                        } else {
                            null
                        }
                    }
                    if (msg != null) {
                        _tripEvents.tryEmit(msg)
                    }
                    break
                }
            }
        }
    }

    private fun processSampleIntoSessionLocked(
        session: TripSessionAccumulator,
        telemetry: VehicleTelemetry,
        preferences: CarMindPreferences,
        nowMs: Long
    ) {
        val derived = TelemetryAnalytics.compute(
            telemetry = telemetry,
            preferences = preferences,
            isConnected = true
        )

        val dtSec = if (session.lastTickTimeMs > 0L) {
            ((nowMs - session.lastTickTimeMs).coerceIn(0L, 3_000L)) / 1000.0
        } else {
            0.25
        }
        session.lastTickTimeMs = nowMs
        session.lastActiveTimeMs = nowMs
        session.sampleCount++

        val dfcoActive = preferences.dfcoDetectionEnabled && isDfcoActive(telemetry)
        val effectiveFuelFlowLh = if (dfcoActive) 0f else derived.fuelFlowLitersPerHour
        val effectiveEconKmL = if (dfcoActive && telemetry.speed >= 15) {
            MAX_DISPLAY_ECONOMY_KML
        } else {
            derived.fuelEconomyKmPerL
        }

        val stepFuelLiters = (effectiveFuelFlowLh / 3600.0) * dtSec
        val stepDistanceKm = (telemetry.speed / 3600.0) * dtSec

        session.durationSecondsAccum += dtSec
        session.distanceKmAccum += stepDistanceKm
        session.totalFuelLitersAccum += stepFuelLiters
        session.lastInstantFuelFlowLh = effectiveFuelFlowLh
        session.lastDfcoActive = dfcoActive

        val isIdle = telemetry.speed < 2 && telemetry.rpm > START_RPM_THRESHOLD
        if (isIdle) {
            session.idleSecondsAccum += dtSec
            session.idleFuelLitersAccum += stepFuelLiters
        }

        // Driving events (harsh accel / brake / overspeed / high RPM)
        var detectedRouteEvent = TripRouteEventType.NONE
        if (dtSec >= 0.04) {
            val accelKmhPerSec = (telemetry.speed.toFloat() - session.prevSpeedKmh) / dtSec.toFloat()
            if (accelKmhPerSec >= HARSH_ACCEL_KMH_PER_SEC &&
                nowMs - session.lastHarshAccelEventMs >= EVENT_DEBOUNCE_MS
            ) {
                session.harshAccelCount++
                session.lastHarshAccelEventMs = nowMs
                detectedRouteEvent = TripRouteEventType.RAPID_ACCEL
            } else if (accelKmhPerSec <= HARSH_BRAKE_KMH_PER_SEC &&
                nowMs - session.lastHarshBrakeEventMs >= EVENT_DEBOUNCE_MS
            ) {
                session.harshBrakeCount++
                session.lastHarshBrakeEventMs = nowMs
                detectedRouteEvent = TripRouteEventType.HARD_BRAKE
            }
        }
        session.prevSpeedKmh = telemetry.speed.toFloat()

        if (telemetry.speed > preferences.overspeedThresholdKmh) {
            session.overspeedSecondsAccum += dtSec
            if (nowMs - session.lastOverspeedEventMs >= OVERSPEED_EVENT_DEBOUNCE_MS) {
                session.overspeedCount++
                session.lastOverspeedEventMs = nowMs
                if (detectedRouteEvent == TripRouteEventType.NONE) {
                    detectedRouteEvent = TripRouteEventType.SPEEDING
                }
            }
        }

        session.lastTelemetrySnapshot = telemetry
        session.lastEffectiveFuelEconomy = effectiveEconKmL

        if (preferences.gpsRouteRecordingEnabled && session.routePoints.size < MAX_ROUTE_POINTS) {
            if (session.isSimulated) {
                val movedEnough = (session.distanceKmAccum - session.lastSimulatedRouteDistKm) >= SIMULATED_ROUTE_STEP_KM
                if (detectedRouteEvent != TripRouteEventType.NONE || movedEnough || session.routePoints.isEmpty()) {
                    session.lastSimulatedRouteDistKm = session.distanceKmAccum
                    val progress = (session.distanceKmAccum / SIMULATED_LOOP_DISTANCE_KM).toFloat()
                    val seed = ((session.startTimeMs / 1_000L) % 5L).toInt()
                    val (lat, lng) = KhobarCornicheRoute.interpolatePosition(progress, seedOffset = seed)
                    session.routePoints.add(
                        TripRoutePoint(
                            timestampMs = nowMs,
                            lat = lat,
                            lng = lng,
                            speedKmh = telemetry.speed,
                            rpm = telemetry.rpm,
                            coolantTemp = telemetry.coolantTemp,
                            fuelEconomy = effectiveEconKmL,
                            eventType = detectedRouteEvent
                        )
                    )
                }
            } else if (detectedRouteEvent != TripRouteEventType.NONE) {
                gpsTripTracker?.consumeLatestLocationForEvent()?.let { (lat, lng) ->
                    session.routePoints.add(
                        TripRoutePoint(
                            timestampMs = nowMs,
                            lat = lat,
                            lng = lng,
                            speedKmh = telemetry.speed,
                            rpm = telemetry.rpm,
                            coolantTemp = telemetry.coolantTemp,
                            fuelEconomy = effectiveEconKmL,
                            eventType = detectedRouteEvent
                        )
                    )
                }
            }
        }

        if (telemetry.speed > 5 && telemetry.rpm >= HIGH_RPM_THRESHOLD) {
            session.highRpmSecondsAccum += dtSec
        }

        // Aggregates
        session.speedSum += telemetry.speed
        if (telemetry.speed > session.maxSpeedKmh) session.maxSpeedKmh = telemetry.speed
        session.rpmSum += telemetry.rpm
        if (telemetry.rpm > session.maxRpm) session.maxRpm = telemetry.rpm
        session.coolantSum += telemetry.coolantTemp
        if (telemetry.coolantTemp > session.maxCoolantC) session.maxCoolantC = telemetry.coolantTemp
        session.iatSum += telemetry.intakeAirTemp
        if (telemetry.intakeAirTemp > session.maxIatC) session.maxIatC = telemetry.intakeAirTemp
        session.mafSum += derived.effectiveMafGramsPerSec
        if (derived.effectiveMafGramsPerSec > session.maxMafGs) {
            session.maxMafGs = derived.effectiveMafGramsPerSec
        }
        session.loadSum += telemetry.engineLoad
        if (telemetry.engineLoad > session.maxEngineLoad) {
            session.maxEngineLoad = telemetry.engineLoad
        }
        session.stftSum += telemetry.stft
        session.ltftSum += telemetry.ltft
        if (abs(telemetry.stft) > session.maxAbsStft) session.maxAbsStft = abs(telemetry.stft)
        if (abs(telemetry.ltft) > session.maxAbsLtft) session.maxAbsLtft = abs(telemetry.ltft)
        val effectiveBatteryV = resolveEffectiveBatteryVoltage(telemetry)
        if (effectiveBatteryV in 4.0f..20.0f) {
            if (session.minBatteryV <= 0f || effectiveBatteryV < session.minBatteryV) {
                session.minBatteryV = effectiveBatteryV
            }
            if (telemetry.rpm > TripTimelineAnalyzer.RUNNING_RPM_THRESHOLD) {
                if (session.minRunningBatteryV <= 0f || effectiveBatteryV < session.minRunningBatteryV) {
                    session.minRunningBatteryV = effectiveBatteryV
                }
            } else {
                if (session.minCrankingBatteryV <= 0f || effectiveBatteryV < session.minCrankingBatteryV) {
                    session.minCrankingBatteryV = effectiveBatteryV
                }
            }
        }
        if (telemetry.speed >= 4 && effectiveEconKmL > 0f && effectiveEconKmL > session.maxFuelEconomyKmPerL) {
            session.maxFuelEconomyKmPerL = effectiveEconKmL
        }

        // Regime segmentation (Idle / Cruise / High Load)
        val regime = when {
            isIdle -> session.idleRegime
            telemetry.engineLoad >= 65f || telemetry.rpm >= 3200 || telemetry.throttlePosition >= 45f ->
                session.highLoadRegime
            else -> session.cruiseRegime
        }
        regime.add(
            speed = telemetry.speed,
            rpm = telemetry.rpm,
            stft = telemetry.stft,
            ltft = telemetry.ltft,
            maf = derived.effectiveMafGramsPerSec,
            load = telemetry.engineLoad,
            coolant = telemetry.coolantTemp,
            iat = telemetry.intakeAirTemp
        )

        // Downsampled 3-second SQLite sample buffer (cap in-memory at 6000 pts = 5 hours)
        if (nowMs - session.lastSampleSavedMs >= SAMPLE_INTERVAL_MS && session.samples.size < MAX_TRIP_SAMPLES) {
            session.lastSampleSavedMs = nowMs
            session.samples.add(
                TripSample(
                    timestampMs = nowMs,
                    speedKmh = telemetry.speed,
                    rpm = telemetry.rpm,
                    coolantC = telemetry.coolantTemp,
                    stft = telemetry.stft,
                    ltft = telemetry.ltft,
                    mafGs = derived.effectiveMafGramsPerSec,
                    engineLoad = telemetry.engineLoad,
                    fuelEconomyKmPerL = effectiveEconKmL,
                    batteryVoltage = effectiveBatteryV,
                    intakeAirTempC = telemetry.intakeAirTemp,
                    throttlePos = telemetry.throttlePosition,
                    transmissionTempC = TripTimelineAnalyzer.extractTftFromTelemetry(
                        telemetry = telemetry,
                        tftSensorIds = activeTftSensorIds
                    )
                )
            )
        }
    }

    private fun publishLiveStateLocked(
        session: TripSessionAccumulator,
        preferences: CarMindPreferences
    ) {
        val distKm = session.distanceKmAccum.toFloat()
        val totalFuel = session.totalFuelLitersAccum.toFloat()
        val avgEcon = if (totalFuel > 0.01f && distKm > 0.02f) {
            FuelEconomyCalculator.roundToSingleDecimal((distKm / totalFuel).coerceIn(0f, 50f))
        } else 0f

        val liveHealth = computeLiveHealthStatusLocked(session, preferences)

        _liveTripState.value = LiveTripState(
            phase = session.phase,
            activeStartTimeMs = session.startTimeMs,
            durationSeconds = session.durationSecondsAccum.roundToInt(),
            idleSeconds = session.idleSecondsAccum.roundToInt(),
            distanceKm = ((distKm * 100f).roundToInt() / 100f),
            totalFuelLiters = ((totalFuel * 100f).roundToInt() / 100f),
            idleFuelLiters = ((session.idleFuelLitersAccum * 100.0).roundToInt() / 100f),
            fuelCostSar = ((totalFuel * preferences.fuelPricePerLiter) * 100f).roundToInt() / 100f,
            avgFuelEconomyKmPerL = avgEcon,
            instantFuelFlowLPerH = session.lastInstantFuelFlowLh,
            isDfcoActive = session.lastDfcoActive,
            resumeCountdownSeconds = if (session.phase == TripRecorderPhase.PAUSED_WAITING_RESUME) {
                session.resumeCountdownSeconds
            } else 0,
            sampleCount = session.samples.size,
            liveHealthStatus = liveHealth
        )
    }

    private fun computeLiveHealthStatusLocked(
        session: TripSessionAccumulator,
        preferences: CarMindPreferences
    ): TripHealthStatus {
        val dtcActive = observedDtcCodes.isNotEmpty() || session.dtcCodes.isNotEmpty()
        val coolantCritical = session.maxCoolantC >= preferences.coolantAlertThresholdC
        val batteryCritical = session.minRunningBatteryV > 4.0f &&
            session.minRunningBatteryV < preferences.batteryLowAlertThresholdV
        val trimDanger = session.maxAbsStft >= 15f || session.maxAbsLtft >= 14f
        if (dtcActive || coolantCritical || batteryCritical || trimDanger) {
            return TripHealthStatus.WARNING
        }
        val coolantWatch = session.maxCoolantC >= (preferences.coolantAlertThresholdC - 5)
        val trimWatch = session.maxAbsStft >= 9f || session.maxAbsLtft >= 9f
        if (coolantWatch || trimWatch) {
            return TripHealthStatus.WATCH
        }
        return TripHealthStatus.HEALTHY
    }

    private suspend fun finalizeSessionLocked(
        session: TripSessionAccumulator,
        preferences: CarMindPreferences,
        manual: Boolean
    ): String? {
        gpsTripTracker?.stopTracking()
        _liveTripState.value = LiveTripState()

        val durationSec = session.durationSecondsAccum.roundToInt().coerceAtLeast(1)
        val distanceKm = ((session.distanceKmAccum * 100.0).roundToInt() / 100.0).toFloat()

        // Skip meaningless accidental 1-second ignition flickers unless triggered manually
        if (!manual && session.sampleCount < 4 && durationSec < 5) {
            return null
        }

        val count = session.sampleCount.coerceAtLeast(1)
        val totalFuel = ((session.totalFuelLitersAccum * 100.0).roundToInt() / 100.0).toFloat()
        val idleFuel = ((session.idleFuelLitersAccum * 100.0).roundToInt() / 100.0).toFloat()
        val idleSec = session.idleSecondsAccum.roundToInt()
        val fuelCost = ((totalFuel * preferences.fuelPricePerLiter) * 100f).roundToInt() / 100f
        val avgFuelEcon = if (totalFuel > 0.005f && distanceKm >= 0.02f) {
            FuelEconomyCalculator.roundToSingleDecimal((distanceKm / totalFuel).coerceIn(0f, 50f))
        } else 0f
        val avgSpeed = FuelEconomyCalculator.roundToSingleDecimal((session.speedSum / count).toFloat())
        val avgRpm = (session.rpmSum / count).roundToInt()
        val avgCoolant = FuelEconomyCalculator.roundToSingleDecimal((session.coolantSum / count).toFloat())
        val avgIat = FuelEconomyCalculator.roundToSingleDecimal((session.iatSum / count).toFloat())
        val avgMaf = FuelEconomyCalculator.roundToTwoDecimals((session.mafSum / count).toFloat())
        val avgLoad = FuelEconomyCalculator.roundToSingleDecimal((session.loadSum / count).toFloat())
        val avgStft = FuelEconomyCalculator.roundToSingleDecimal((session.stftSum / count).toFloat())
        val avgLtft = FuelEconomyCalculator.roundToSingleDecimal((session.ltftSum / count).toFloat())
        val overspeedSec = session.overspeedSecondsAccum.roundToInt()
        val highRpmSec = session.highRpmSecondsAccum.roundToInt()
        val co2Kg = ((totalFuel * 2.31f) * 100f).roundToInt() / 100f

        val scores = DrivingScoreCalculator.computeTripScores(
            durationSeconds = durationSec,
            idleSeconds = idleSec,
            distanceKm = distanceKm,
            harshAccelCount = session.harshAccelCount,
            harshBrakeCount = session.harshBrakeCount,
            overspeedCount = session.overspeedCount,
            overspeedSeconds = overspeedSec,
            highRpmSeconds = highRpmSec,
            maxSpeedKmh = session.maxSpeedKmh,
            overspeedThresholdKmh = preferences.overspeedThresholdKmh
        )

        observedDtcCodes.forEach { session.dtcCodes.add(it) }
        val dtcList = session.dtcCodes.toList()
        val timelineAnalysis = TripTimelineAnalyzer.analyze(session.samples)
        val healthEval = OfflineHealthGuard.evaluate(
            TripHealthInput(
                durationSeconds = durationSec,
                distanceKm = distanceKm,
                idleSeconds = idleSec,
                totalFuelLiters = totalFuel,
                avgFuelEconomyKmPerL = avgFuelEcon,
                avgSpeedKmh = avgSpeed,
                maxSpeedKmh = session.maxSpeedKmh,
                avgRpm = avgRpm,
                maxRpm = session.maxRpm,
                avgCoolantC = avgCoolant,
                maxCoolantC = session.maxCoolantC,
                avgIatC = avgIat,
                maxIatC = session.maxIatC,
                avgMafGs = avgMaf,
                maxMafGs = session.maxMafGs,
                avgEngineLoad = avgLoad,
                avgStft = avgStft,
                avgLtft = avgLtft,
                maxAbsStft = session.maxAbsStft,
                maxAbsLtft = session.maxAbsLtft,
                minBatteryVoltage = session.minBatteryV,
                dtcCodes = dtcList,
                idleStats = session.idleRegime.toSummary(),
                cruiseStats = session.cruiseRegime.toSummary(),
                highLoadStats = session.highLoadRegime.toSummary(),
                coolantCriticalThresholdC = preferences.coolantAlertThresholdC,
                minRunningBatteryVoltage = session.minRunningBatteryV,
                minCrankingBatteryVoltage = session.minCrankingBatteryV,
                batteryLowThresholdV = preferences.batteryLowAlertThresholdV,
                timelineAnalysis = timelineAnalysis
            )
        )

        val record = TripRecord(
            startTimeMs = session.startTimeMs,
            endTimeMs = session.lastActiveTimeMs.coerceAtLeast(session.startTimeMs + 1_000L),
            distanceKm = distanceKm,
            durationSeconds = durationSec,
            idleSeconds = idleSec,
            totalFuelLiters = totalFuel,
            idleFuelLiters = idleFuel,
            fuelCostSar = fuelCost,
            avgFuelEconomyKmPerL = avgFuelEcon,
            maxFuelEconomyKmPerL = session.maxFuelEconomyKmPerL,
            avgSpeedKmh = avgSpeed,
            maxSpeedKmh = session.maxSpeedKmh,
            avgRpm = avgRpm,
            maxRpm = session.maxRpm,
            avgCoolantC = avgCoolant,
            maxCoolantC = session.maxCoolantC,
            avgIatC = avgIat,
            maxIatC = session.maxIatC,
            avgMafGs = avgMaf,
            maxMafGs = session.maxMafGs,
            avgEngineLoad = avgLoad,
            maxEngineLoad = session.maxEngineLoad,
            avgStft = avgStft,
            avgLtft = avgLtft,
            harshAccelCount = session.harshAccelCount,
            harshBrakeCount = session.harshBrakeCount,
            overspeedCount = session.overspeedCount,
            overspeedSeconds = overspeedSec,
            highRpmSeconds = highRpmSec,
            co2Kg = co2Kg,
            safeScore = scores.safeScore,
            ecoScore = scores.ecoScore,
            healthStatus = healthEval.status,
            healthReasons = healthEval.reasonsArabic,
            aiSummaryJson = healthEval.aiSummaryJson,
            aiAnalyzed = false,
            isSimulated = session.isSimulated,
            vehicleId = session.vehicleId,
            vehicleName = session.vehicleName,
            dtcCodes = dtcList
        )

        tripRepository.insertTripWithSamples(record, session.samples.toList(), session.routePoints.toList())
        vehicleRepository.addOdometerDistance(record.vehicleId, distanceKm)
        if (healthEval.status != com.hussain.carmind.domain.trip.TripHealthStatus.HEALTHY) {
            onPriorityTripSaved?.invoke()
        }
        val distStr = String.format(Locale.US, "%.2f", distanceKm)
        return "تم حفظ الرحلة في السجل ($distStr كم • ${healthEval.status.titleArabic})"
    }

    private fun isDfcoActive(t: VehicleTelemetry): Boolean {
        if (t.speed < 20 || t.rpm < 1200) return false
        val leanAfrCut = t.commandedAfr >= 16.5f
        val closedThrottleLowLoad = t.throttlePosition in 0.5f..14.8f &&
            t.acceleratorPedalPercent <= 2.0f &&
            t.engineLoad in 0.1f..20.5f
        return leanAfrCut || closedThrottleLowLoad
    }

    private class RegimeAccumulator {
        var count = 0
        var speedSum = 0.0
        var rpmSum = 0.0
        var maxRpm = 0
        var rpmMean = 0.0
        var rpmM2 = 0.0
        var stftSum = 0.0
        var ltftSum = 0.0
        var mafSum = 0.0
        var maxMaf = 0f
        var loadSum = 0.0
        var coolantSum = 0.0
        var maxCoolant = 0
        var iatSum = 0.0

        fun add(
            speed: Int,
            rpm: Int,
            stft: Float,
            ltft: Float,
            maf: Float,
            load: Float,
            coolant: Int,
            iat: Int
        ) {
            count++
            speedSum += speed
            rpmSum += rpm
            if (rpm > maxRpm) maxRpm = rpm
            val delta = rpm - rpmMean
            rpmMean += delta / count
            val delta2 = rpm - rpmMean
            rpmM2 += delta * delta2
            stftSum += stft
            ltftSum += ltft
            mafSum += maf
            if (maf > maxMaf) maxMaf = maf
            loadSum += load
            coolantSum += coolant
            if (coolant > maxCoolant) maxCoolant = coolant
            iatSum += iat
        }

        fun toSummary(): RegimeStatsSummary {
            if (count == 0) return RegimeStatsSummary()
            val variance = if (count > 1) rpmM2 / (count - 1) else 0.0
            val stdDev = sqrt(variance.coerceAtLeast(0.0)).toFloat()
            return RegimeStatsSummary(
                sampleCount = count,
                avgSpeedKmh = (speedSum / count).toFloat(),
                avgRpm = (rpmSum / count).toFloat(),
                maxRpm = maxRpm,
                rpmStdDev = stdDev,
                avgStft = (stftSum / count).toFloat(),
                avgLtft = (ltftSum / count).toFloat(),
                avgMafGs = (mafSum / count).toFloat(),
                maxMafGs = maxMaf,
                avgEngineLoad = (loadSum / count).toFloat(),
                avgCoolantC = (coolantSum / count).toFloat(),
                maxCoolantC = maxCoolant,
                avgIatC = (iatSum / count).toFloat()
            )
        }
    }

    private class TripSessionAccumulator(
        val startTimeMs: Long,
        var lastActiveTimeMs: Long,
        val isSimulated: Boolean,
        val vehicleId: Long,
        val vehicleName: String
    ) {
        var phase: TripRecorderPhase = TripRecorderPhase.RECORDING
        var pausedAtMs: Long = 0L
        var resumeCountdownSeconds: Int = 0
        var lastTickTimeMs: Long = 0L
        var lastSampleSavedMs: Long = 0L

        var sampleCount: Int = 0
        var durationSecondsAccum: Double = 0.0
        var idleSecondsAccum: Double = 0.0
        var distanceKmAccum: Double = 0.0
        var totalFuelLitersAccum: Double = 0.0
        var idleFuelLitersAccum: Double = 0.0
        var lastInstantFuelFlowLh: Float = 0f
        var lastDfcoActive: Boolean = false

        var prevSpeedKmh: Float = 0f
        var harshAccelCount: Int = 0
        var harshBrakeCount: Int = 0
        var overspeedCount: Int = 0
        var overspeedSecondsAccum: Double = 0.0
        var highRpmSecondsAccum: Double = 0.0
        var lastHarshAccelEventMs: Long = 0L
        var lastHarshBrakeEventMs: Long = 0L
        var lastOverspeedEventMs: Long = 0L

        var speedSum: Double = 0.0
        var maxSpeedKmh: Int = 0
        var rpmSum: Double = 0.0
        var maxRpm: Int = 0
        var coolantSum: Double = 0.0
        var maxCoolantC: Int = 0
        var iatSum: Double = 0.0
        var maxIatC: Int = 0
        var mafSum: Double = 0.0
        var maxMafGs: Float = 0f
        var loadSum: Double = 0.0
        var maxEngineLoad: Float = 0f
        var stftSum: Double = 0.0
        var ltftSum: Double = 0.0
        var maxAbsStft: Float = 0f
        var maxAbsLtft: Float = 0f
        var minBatteryV: Float = 0f
        var minRunningBatteryV: Float = 0f
        var minCrankingBatteryV: Float = 0f
        var maxFuelEconomyKmPerL: Float = 0f

        val dtcCodes = LinkedHashSet<String>()
        val idleRegime = RegimeAccumulator()
        val cruiseRegime = RegimeAccumulator()
        val highLoadRegime = RegimeAccumulator()
        val samples = ArrayList<TripSample>(256)
        val routePoints = ArrayList<TripRoutePoint>(256)
        var lastTelemetrySnapshot: VehicleTelemetry? = null
        var lastEffectiveFuelEconomy: Float = 0f
        var lastSimulatedRouteDistKm: Double = -0.05
    }

    private fun syncGpsTrackingStateLocked(
        session: TripSessionAccumulator,
        preferences: CarMindPreferences
    ) {
        val tracker = gpsTripTracker ?: return
        if (!session.isSimulated && session.phase == TripRecorderPhase.RECORDING && preferences.gpsRouteRecordingEnabled) {
            tracker.startTracking { lat, lng, ts ->
                enqueueRealGpsRoutePoint(
                    targetSession = session,
                    lat = lat,
                    lng = lng,
                    timestampMs = ts
                )
            }
        } else {
            tracker.stopTracking()
        }
    }

    private fun enqueueRealGpsRoutePoint(
        targetSession: TripSessionAccumulator,
        lat: Double,
        lng: Double,
        timestampMs: Long
    ) {
        scope.launch {
            sessionMutex.withLock {
                val current = activeSession
                if (current == null || current !== targetSession ||
                    current.phase != TripRecorderPhase.RECORDING ||
                    !preferencesFlow.value.gpsRouteRecordingEnabled ||
                    current.routePoints.size >= MAX_ROUTE_POINTS
                ) {
                    return@withLock
                }
                val tel = current.lastTelemetrySnapshot ?: return@withLock
                if (tel.speed < 3) return@withLock
                val event = if (tel.speed > preferencesFlow.value.overspeedThresholdKmh) {
                    TripRouteEventType.SPEEDING
                } else {
                    TripRouteEventType.NONE
                }
                current.routePoints.add(
                    TripRoutePoint(
                        timestampMs = timestampMs,
                        lat = lat,
                        lng = lng,
                        speedKmh = tel.speed,
                        rpm = tel.rpm,
                        coolantTemp = tel.coolantTemp,
                        fuelEconomy = current.lastEffectiveFuelEconomy,
                        eventType = event
                    )
                )
            }
        }
    }

    private fun resolveEffectiveBatteryVoltage(telemetry: VehicleTelemetry): Float = when {
        telemetry.batteryVoltage in 4.0f..20.0f -> telemetry.batteryVoltage
        telemetry.controlModuleVoltage in 4.0f..20.0f -> telemetry.controlModuleVoltage
        else -> 0f
    }

    companion object {
        private const val START_RPM_THRESHOLD = 300
        private const val STOP_RPM_THRESHOLD = 150
        private const val ENGINE_OFF_CONFIRM_MS = 4_000L
        internal const val MAX_OFFLINE_RESUME_GAP_MS = 20L * 60_000L // Hard 20-minute ceiling across ignition-OFF/standby gaps
        private const val SAMPLE_INTERVAL_MS = 3_000L
        private const val MAX_TRIP_SAMPLES = 6_000
        private const val MAX_ROUTE_POINTS = 6_000
        private const val SIMULATED_ROUTE_STEP_KM = 0.03
        private const val SIMULATED_LOOP_DISTANCE_KM = 9.5
        private const val HARSH_ACCEL_KMH_PER_SEC = 11.0f
        private const val HARSH_BRAKE_KMH_PER_SEC = -12.0f
        private const val EVENT_DEBOUNCE_MS = 3_000L
        private const val OVERSPEED_EVENT_DEBOUNCE_MS = 10_000L
        private const val HIGH_RPM_THRESHOLD = 4_500
        private const val MAX_DISPLAY_ECONOMY_KML = 50f
    }
}

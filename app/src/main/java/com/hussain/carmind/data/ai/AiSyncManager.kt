package com.hussain.carmind.data.ai

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import com.hussain.carmind.core.coroutines.DispatcherProvider
import com.hussain.carmind.data.preferences.CarMindPreferences
import com.hussain.carmind.data.preferences.UserPreferencesRepository
import com.hussain.carmind.data.trip.TripRepository
import com.hussain.carmind.domain.ai.AiReportRecord
import com.hussain.carmind.domain.ai.AiReportStatus
import com.hussain.carmind.domain.ai.AiReportType
import com.hussain.carmind.domain.trip.TripHealthStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.File

data class AiSyncResultSummary(
    val syncedEmergencyCount: Int = 0,
    val syncedTripsCount: Int = 0,
    val errorMessage: String? = null
)

/**
 * Background connectivity monitor & automatic Gemini AI sync engine built on
 * Android's built-in [ConnectivityManager.NetworkCallback].
 *
 * When internet is restored (and `aiAutoSyncEnabled == true`), it automatically:
 * 1) Uploads all `PENDING` emergency voice/telemetry captures using the Deep model.
 * 2) Analyzes unanalyzed `WATCH` / `WARNING` trips using the Fast model (leaving `HEALTHY` trips
 *    for manual user analysis to conserve quota).
 */
class AiSyncManager(
    context: Context,
    private val userPreferencesRepository: UserPreferencesRepository,
    private val tripRepository: TripRepository,
    private val aiReportRepository: AiReportRepository,
    private val geminiApiClient: GeminiApiClient,
    private val emergencyCaptureManager: EmergencyCaptureManager,
    private val dispatcherProvider: DispatcherProvider
) {
    private val appContext = context.applicationContext
    private val connectivityManager =
        appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager

    private val scope = CoroutineScope(SupervisorJob() + dispatcherProvider.io)
    private val syncMutex = Mutex()

    private val preferencesFlow: StateFlow<CarMindPreferences> =
        userPreferencesRepository.preferences.stateIn(
            scope = scope,
            started = SharingStarted.Eagerly,
            initialValue = CarMindPreferences()
        )

    private val _isOnline = MutableStateFlow(checkCurrentConnectivity())
    val isOnline: StateFlow<Boolean> = _isOnline.asStateFlow()

    private val _isSyncing = MutableStateFlow(false)
    val isSyncing: StateFlow<Boolean> = _isSyncing.asStateFlow()

    private val _syncEvents = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val syncEvents: SharedFlow<String> = _syncEvents.asSharedFlow()

    private var started = false
    private var networkCallback: ConnectivityManager.NetworkCallback? = null

    fun start() {
        if (started) return
        started = true
        _isOnline.value = checkCurrentConnectivity()

        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                updateConnectivityAndMaybeSync()
            }

            override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
                updateConnectivityAndMaybeSync()
            }

            override fun onLost(network: Network) {
                _isOnline.value = checkCurrentConnectivity()
            }
        }
        networkCallback = callback
        runCatching {
            connectivityManager?.registerDefaultNetworkCallback(callback)
        }

        // Initial check in case device booted/opened already online with pending captures
        if (_isOnline.value) {
            scope.launch {
                delay(2_500L)
                if (preferencesFlow.value.aiAutoSyncEnabled) {
                    syncPendingInternal(manual = false)
                }
            }
        }
    }

    fun isNetworkCurrentlyAvailable(): Boolean {
        val current = checkCurrentConnectivity()
        _isOnline.value = current
        return current
    }

    suspend fun syncPendingNow(): AiSyncResultSummary =
        syncPendingInternal(manual = true)

    fun triggerAutoSyncIfEligible() {
        if (!preferencesFlow.value.aiAutoSyncEnabled) return
        if (!isNetworkCurrentlyAvailable()) return
        scope.launch {
            syncPendingInternal(manual = false)
        }
    }

    private fun updateConnectivityAndMaybeSync() {
        val online = checkCurrentConnectivity()
        val wasOffline = !_isOnline.value
        _isOnline.value = online
        if (online && (wasOffline || preferencesFlow.value.aiAutoSyncEnabled)) {
            scope.launch {
                delay(1_200L)
                if (_isOnline.value && preferencesFlow.value.aiAutoSyncEnabled) {
                    syncPendingInternal(manual = false)
                }
            }
        }
    }

    private suspend fun syncPendingInternal(manual: Boolean): AiSyncResultSummary {
        if (syncMutex.isLocked && !manual) {
            return AiSyncResultSummary()
        }
        return syncMutex.withLock {
            val prefs = preferencesFlow.value
            if (prefs.geminiApiKey.isBlank()) {
                if (manual) {
                    _syncEvents.tryEmit("يرجى إدخال مفتاح Gemini API في الإعدادات أولاً للمزامنة.")
                }
                return@withLock AiSyncResultSummary(errorMessage = "مفتاح Gemini API غير مضبوط.")
            }
            if (!isNetworkCurrentlyAvailable()) {
                if (manual) {
                    _syncEvents.tryEmit("لا يوجد اتصال بالإنترنت حالياً. ستتم المزامنة تلقائياً فور عودة الشبكة.")
                }
                return@withLock AiSyncResultSummary(errorMessage = "لا يوجد اتصال بالإنترنت.")
            }

            _isSyncing.value = true
            var emergencySynced = 0
            var tripsSynced = 0
            var processedInBatch = 0
            var lastError: String? = null

            try {
                // 1) Process PENDING emergency captures first (capped per batch with cooldown)
                val pendingCaptures = aiReportRepository.getPendingEmergencyCaptures()
                for (capture in pendingCaptures) {
                    if (processedInBatch >= MAX_ITEMS_PER_SYNC_BATCH) break
                    if (processedInBatch > 0) {
                        delay(REQUEST_COOLDOWN_MS)
                    }
                    val audioBytes = emergencyCaptureManager.readAudioBytes(capture.audioFilePath)
                    val result = geminiApiClient.analyzeEmergency(
                        apiKey = prefs.geminiApiKey,
                        modelId = prefs.geminiDeepModel,
                        capture = capture,
                        audioBytes = audioBytes,
                        preferences = prefs
                    )
                    val output = result.getOrElse { err ->
                        lastError = err.message ?: "تعذّرت مزامنة لقطة الطوارئ."
                        if (err is GeminiApiException && err.isRetryableNetworkOrQuota) {
                            break
                        }
                        continue
                    }

                    val reportId = aiReportRepository.insertReport(
                        AiReportRecord(
                            vehicleId = capture.vehicleId,
                            type = AiReportType.EMERGENCY,
                            tripId = null,
                            title = if (capture.userNote.isNotBlank()) {
                                "طوارئ: ${capture.userNote.take(48)}"
                            } else {
                                "تشخيص طوارئ فوري"
                            },
                            severity = output.severity,
                            reportText = output.reportText,
                            modelUsed = output.modelUsed,
                            createdAtMs = System.currentTimeMillis(),
                            status = AiReportStatus.COMPLETED
                        )
                    )
                    aiReportRepository.markEmergencyCaptureSent(
                        captureId = capture.id,
                        reportId = reportId
                    )
                    if (!capture.audioFilePath.isNullOrBlank()) {
                        runCatching { File(capture.audioFilePath).delete() }
                    }
                    emergencySynced++
                    processedInBatch++
                }

                // 2) Auto-analyze WATCH or WARNING trips that have not been analyzed yet
                if (lastError == null && processedInBatch < MAX_ITEMS_PER_SYNC_BATCH) {
                    val remainingQuota = (MAX_ITEMS_PER_SYNC_BATCH - processedInBatch).coerceAtLeast(0)
                    val unanalyzedPriorityTrips = tripRepository.trips.value
                        .filter {
                            !it.aiAnalyzed &&
                                (it.healthStatus == TripHealthStatus.WARNING ||
                                    it.healthStatus == TripHealthStatus.WATCH)
                        }
                        .sortedByDescending { it.startTimeMs }
                        .take(remainingQuota)

                    for (trip in unanalyzedPriorityTrips) {
                        if (processedInBatch >= MAX_ITEMS_PER_SYNC_BATCH) break
                        if (processedInBatch > 0) {
                            delay(REQUEST_COOLDOWN_MS)
                        }
                        val samples = tripRepository.getTripSamples(trip.id)
                        val result = geminiApiClient.analyzeTrip(
                            apiKey = prefs.geminiApiKey,
                            modelId = prefs.geminiFastModel,
                            trip = trip,
                            preferences = prefs,
                            samples = samples
                        )
                        val output = result.getOrElse { err ->
                            lastError = err.message ?: "تعذّر تحليل الرحلة تلقائياً."
                            if (err is GeminiApiException && err.isRetryableNetworkOrQuota) {
                                break
                            }
                            continue
                        }

                        aiReportRepository.insertReport(
                            AiReportRecord(
                                vehicleId = trip.vehicleId,
                                type = AiReportType.TRIP,
                                tripId = trip.id,
                                title = "تحليل رحلة (${trip.healthStatus.titleArabic})",
                                severity = output.severity,
                                reportText = output.reportText,
                                modelUsed = output.modelUsed,
                                createdAtMs = System.currentTimeMillis(),
                                status = AiReportStatus.COMPLETED
                            )
                        )
                        tripRepository.markTripAiAnalyzed(trip.id, true)
                        tripsSynced++
                        processedInBatch++
                    }
                }

                val total = emergencySynced + tripsSynced
                val errMsg = lastError
                if (total > 0) {
                    _syncEvents.tryEmit(
                        "تمت مزامنة $total عنصر مع Gemini ($emergencySynced طوارئ، $tripsSynced رحلات)."
                    )
                } else if (manual && errMsg == null) {
                    _syncEvents.tryEmit("كل لقطات الطوارئ والرحلات الهامة محللة ومحدّثة بالفعل.")
                } else if (manual && errMsg != null) {
                    _syncEvents.tryEmit(errMsg)
                }
            } finally {
                _isSyncing.value = false
            }

            AiSyncResultSummary(
                syncedEmergencyCount = emergencySynced,
                syncedTripsCount = tripsSynced,
                errorMessage = lastError
            )
        }
    }

    private fun checkCurrentConnectivity(): Boolean {
        val cm = connectivityManager ?: return false
        val activeNetwork = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(activeNetwork) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    }

    fun release() {
        runCatching {
            networkCallback?.let { connectivityManager?.unregisterNetworkCallback(it) }
        }
        networkCallback = null
        scope.cancel()
    }

    companion object {
        private const val MAX_ITEMS_PER_SYNC_BATCH = 3
        private const val REQUEST_COOLDOWN_MS = 3_500L
    }
}

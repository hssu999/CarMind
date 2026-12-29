package com.hussain.carmind.di

import android.content.Context
import com.hussain.carmind.core.coroutines.DefaultDispatcherProvider
import com.hussain.carmind.core.coroutines.DispatcherProvider
import com.hussain.carmind.data.ai.AiChatRepository
import com.hussain.carmind.data.ai.AiReportRepository
import com.hussain.carmind.data.ai.AiSyncManager
import com.hussain.carmind.data.ai.EmergencyCaptureManager
import com.hussain.carmind.data.ai.GeminiApiClient
import com.hussain.carmind.data.ai.SqliteAiChatRepository
import com.hussain.carmind.data.ai.SqliteAiReportRepository
import com.hussain.carmind.data.alerts.ConditionalAlertEngine
import com.hussain.carmind.data.audio.AlertTonePlayer
import com.hussain.carmind.data.audio.CriticalVoiceAlertManager
import com.hussain.carmind.data.diagnostics.GuidedDiagnosticEngine
import com.hussain.carmind.data.diagnostics.GuidedDiagnosticRepository
import com.hussain.carmind.data.diagnostics.SqliteGuidedDiagnosticRepository
import com.hussain.carmind.data.fuel.FuelFillupRepository
import com.hussain.carmind.data.fuel.SqliteFuelFillupRepository
import com.hussain.carmind.data.gps.GpsTripTracker
import com.hussain.carmind.data.maintenance.MaintenanceRepository
import com.hussain.carmind.data.maintenance.SqliteMaintenanceRepository
import com.hussain.carmind.data.obd.BluetoothObdEngine
import com.hussain.carmind.data.obd.CustomPidRepository
import com.hussain.carmind.data.obd.MockObdEngine
import com.hussain.carmind.data.obd.SqliteCustomPidRepository
import com.hussain.carmind.data.performance.SqliteVirtualDynoRepository
import com.hussain.carmind.data.performance.VirtualDynoRepository
import com.hussain.carmind.data.preferences.DataStoreUserPreferencesRepository
import com.hussain.carmind.data.preferences.ObdEngineMode
import com.hussain.carmind.data.preferences.UserPreferencesRepository
import com.hussain.carmind.data.preferences.carMindDataStore
import com.hussain.carmind.data.trip.CarMindDatabaseHelper
import com.hussain.carmind.data.trip.SqliteTripRepository
import com.hussain.carmind.data.trip.TripRepository
import com.hussain.carmind.data.transfer.WiFiTransferServer
import com.hussain.carmind.data.update.InAppUpdateManager
import com.hussain.carmind.data.vehicle.SqliteVehicleRepository
import com.hussain.carmind.data.vehicle.VehicleRepository
import com.hussain.carmind.domain.obd.ObdEngine
import com.hussain.carmind.service.FloatingHudOverlayManager
import com.hussain.carmind.service.TripRecorderManager

/**
 * Manual Dependency Injection container following Clean MVVM without Hilt.
 */
interface AppContainer {
    val dispatcherProvider: DispatcherProvider
    val userPreferencesRepository: UserPreferencesRepository
    val alertTonePlayer: AlertTonePlayer
    val criticalVoiceAlertManager: CriticalVoiceAlertManager
    val conditionalAlertEngine: ConditionalAlertEngine
    val floatingHudOverlayManager: FloatingHudOverlayManager
    val wifiTransferServer: WiFiTransferServer
    val inAppUpdateManager: InAppUpdateManager
    val databaseHelper: CarMindDatabaseHelper
    val gpsTripTracker: GpsTripTracker
    val vehicleRepository: VehicleRepository
    val maintenanceRepository: MaintenanceRepository
    val tripRepository: TripRepository
    val tripRecorderManager: TripRecorderManager
    val aiReportRepository: AiReportRepository
    val aiChatRepository: AiChatRepository
    val customPidRepository: CustomPidRepository
    val guidedDiagnosticRepository: GuidedDiagnosticRepository
    val guidedDiagnosticEngine: GuidedDiagnosticEngine
    val virtualDynoRepository: VirtualDynoRepository
    val fuelFillupRepository: FuelFillupRepository
    val geminiApiClient: GeminiApiClient
    val emergencyCaptureManager: EmergencyCaptureManager
    val aiSyncManager: AiSyncManager
    val mockObdEngine: ObdEngine
    val bluetoothObdEngine: ObdEngine

    fun obdEngineFor(mode: ObdEngineMode): ObdEngine
    fun release()
}

/**
 * Default singleton container owned by [com.hussain.carmind.CarMindApplication].
 */
class DefaultAppContainer(context: Context) : AppContainer {

    private val appContext = context.applicationContext

    override val dispatcherProvider: DispatcherProvider by lazy {
        DefaultDispatcherProvider()
    }

    override val userPreferencesRepository: UserPreferencesRepository by lazy {
        DataStoreUserPreferencesRepository(
            dataStore = appContext.carMindDataStore,
            dispatcherProvider = dispatcherProvider
        )
    }

    override val alertTonePlayer: AlertTonePlayer by lazy {
        AlertTonePlayer(dispatcherProvider = dispatcherProvider)
    }

    override val criticalVoiceAlertManager: CriticalVoiceAlertManager by lazy {
        CriticalVoiceAlertManager(
            context = appContext,
            dispatcherProvider = dispatcherProvider
        )
    }

    override val conditionalAlertEngine: ConditionalAlertEngine by lazy {
        ConditionalAlertEngine(
            alertTonePlayer = alertTonePlayer,
            criticalVoiceAlertManager = criticalVoiceAlertManager,
            dispatcherProvider = dispatcherProvider
        )
    }

    override val floatingHudOverlayManager: FloatingHudOverlayManager by lazy {
        FloatingHudOverlayManager(
            context = appContext,
            userPreferencesRepository = userPreferencesRepository,
            engineProvider = ::obdEngineFor,
            dispatcherProvider = dispatcherProvider,
            conditionalAlertEngine = conditionalAlertEngine
        )
    }

    override val wifiTransferServer: WiFiTransferServer by lazy {
        WiFiTransferServer(dispatcherProvider = dispatcherProvider)
    }

    override val inAppUpdateManager: InAppUpdateManager by lazy {
        InAppUpdateManager(
            context = appContext,
            dispatcherProvider = dispatcherProvider
        )
    }

    override val databaseHelper: CarMindDatabaseHelper by lazy {
        CarMindDatabaseHelper(context = appContext)
    }

    override val gpsTripTracker: GpsTripTracker by lazy {
        GpsTripTracker(
            context = appContext,
            dispatcherProvider = dispatcherProvider
        )
    }

    override val vehicleRepository: VehicleRepository by lazy {
        SqliteVehicleRepository(
            dbHelper = databaseHelper,
            preferencesRepository = userPreferencesRepository,
            dispatcherProvider = dispatcherProvider
        )
    }

    override val maintenanceRepository: MaintenanceRepository by lazy {
        SqliteMaintenanceRepository(
            dbHelper = databaseHelper,
            dispatcherProvider = dispatcherProvider
        )
    }

    override val tripRepository: TripRepository by lazy {
        SqliteTripRepository(
            dbHelper = databaseHelper,
            dispatcherProvider = dispatcherProvider
        )
    }

    override val aiReportRepository: AiReportRepository by lazy {
        SqliteAiReportRepository(
            dbHelper = databaseHelper,
            dispatcherProvider = dispatcherProvider
        )
    }

    override val aiChatRepository: AiChatRepository by lazy {
        SqliteAiChatRepository(
            dbHelper = databaseHelper,
            dispatcherProvider = dispatcherProvider
        )
    }

    override val customPidRepository: CustomPidRepository by lazy {
        SqliteCustomPidRepository(
            dbHelper = databaseHelper,
            dispatcherProvider = dispatcherProvider
        )
    }

    override val guidedDiagnosticRepository: GuidedDiagnosticRepository by lazy {
        SqliteGuidedDiagnosticRepository(
            dbHelper = databaseHelper,
            dispatcherProvider = dispatcherProvider
        )
    }

    override val guidedDiagnosticEngine: GuidedDiagnosticEngine by lazy {
        GuidedDiagnosticEngine(dispatcherProvider = dispatcherProvider)
    }

    override val virtualDynoRepository: VirtualDynoRepository by lazy {
        SqliteVirtualDynoRepository(
            dbHelper = databaseHelper,
            dispatcherProvider = dispatcherProvider
        )
    }

    override val fuelFillupRepository: FuelFillupRepository by lazy {
        SqliteFuelFillupRepository(
            dbHelper = databaseHelper,
            dispatcherProvider = dispatcherProvider
        )
    }

    override val geminiApiClient: GeminiApiClient by lazy {
        GeminiApiClient(dispatcherProvider = dispatcherProvider)
    }

    override val emergencyCaptureManager: EmergencyCaptureManager by lazy {
        EmergencyCaptureManager(
            context = appContext,
            dispatcherProvider = dispatcherProvider
        )
    }

    override val aiSyncManager: AiSyncManager by lazy {
        AiSyncManager(
            context = appContext,
            userPreferencesRepository = userPreferencesRepository,
            tripRepository = tripRepository,
            aiReportRepository = aiReportRepository,
            geminiApiClient = geminiApiClient,
            emergencyCaptureManager = emergencyCaptureManager,
            dispatcherProvider = dispatcherProvider
        )
    }

    override val mockObdEngine: ObdEngine by lazy {
        MockObdEngine(dispatcherProvider = dispatcherProvider)
    }

    override val bluetoothObdEngine: ObdEngine by lazy {
        BluetoothObdEngine(
            context = appContext,
            dispatcherProvider = dispatcherProvider
        )
    }

    override val tripRecorderManager: TripRecorderManager by lazy {
        TripRecorderManager(
            userPreferencesRepository = userPreferencesRepository,
            engineProvider = ::obdEngineFor,
            tripRepository = tripRepository,
            vehicleRepository = vehicleRepository,
            criticalVoiceAlertManager = criticalVoiceAlertManager,
            dispatcherProvider = dispatcherProvider,
            gpsTripTracker = gpsTripTracker,
            conditionalAlertEngine = conditionalAlertEngine,
            customPidRepository = customPidRepository,
            onPriorityTripSaved = { aiSyncManager.triggerAutoSyncIfEligible() }
        )
    }

    override fun obdEngineFor(mode: ObdEngineMode): ObdEngine = when (mode) {
        ObdEngineMode.MOCK -> mockObdEngine
        ObdEngineMode.BLUETOOTH -> bluetoothObdEngine
    }

    override fun release() {
        inAppUpdateManager.release()
        wifiTransferServer.release()
        floatingHudOverlayManager.release()
        conditionalAlertEngine.release()
        aiSyncManager.release()
        emergencyCaptureManager.release()
        tripRecorderManager.release()
        gpsTripTracker.release()
        mockObdEngine.release()
        bluetoothObdEngine.release()
        alertTonePlayer.release()
        criticalVoiceAlertManager.release()
        tripRepository.release()
        vehicleRepository.release()
        maintenanceRepository.release()
        aiReportRepository.release()
        runCatching { databaseHelper.close() }
    }
}

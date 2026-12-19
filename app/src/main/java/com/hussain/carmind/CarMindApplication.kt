package com.hussain.carmind

import android.app.Application
import android.content.Context
import com.hussain.carmind.di.AppContainer
import com.hussain.carmind.di.DefaultAppContainer
import org.maplibre.android.MapLibre

/**
 * Application entry point initializing the manual [AppContainer] without Hilt.
 */
class CarMindApplication : Application() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        MapLibre.getInstance(this)
        container = DefaultAppContainer(this)
        // Auto-prune heavy 3-second trip_samples older than 30 days on Dispatchers.IO while keeping trips forever
        container.tripRepository.pruneOldSamplesAsync(maxAgeDays = 30)
        container.tripRecorderManager.start()
        container.aiSyncManager.start()
        container.floatingHudOverlayManager.startObserving()
    }

    override fun onTerminate() {
        if (::container.isInitialized) {
            container.release()
        }
        super.onTerminate()
    }
}

val Context.appContainer: AppContainer
    get() = (applicationContext as CarMindApplication).container

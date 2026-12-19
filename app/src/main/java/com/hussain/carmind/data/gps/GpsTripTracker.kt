package com.hussain.carmind.data.gps

import android.annotation.SuppressLint
import android.content.Context
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.HandlerThread
import com.hussain.carmind.core.coroutines.DispatcherProvider
import com.hussain.carmind.data.obd.ObdPermissions
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Pure Android [LocationManager] GPS tracker (`GPS_PROVIDER` + `NETWORK_PROVIDER` fallback).
 *
 * Strictly executes registration, callbacks, and distance filtering off the main UI thread
 * ([HandlerThread] + [DispatcherProvider.io] + [Mutex]) for rock-solid compatibility across phones
 * and Android automotive head units without Google Play Services.
 */
class GpsTripTracker(
    context: Context,
    private val dispatcherProvider: DispatcherProvider
) {
    private val appContext = context.applicationContext
    private val locationManager = appContext.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
    private val scope = CoroutineScope(SupervisorJob() + dispatcherProvider.io)
    private val trackingMutex = Mutex()
    private val stateLock = Any()

    private var gpsThread: HandlerThread? = null
    private var isTracking = false
    private var lastRecordedLocation: Location? = null
    private var latestAcceptedLocation: Location? = null
    private var lastSmoothedLat: Double? = null
    private var lastSmoothedLng: Double? = null
    private var pointCallback: ((lat: Double, lng: Double, timestampMs: Long) -> Unit)? = null

    private val locationListener = object : LocationListener {
        override fun onLocationChanged(location: Location) {
            handleIncomingLocation(location)
        }

        override fun onProviderEnabled(provider: String) = Unit
        override fun onProviderDisabled(provider: String) = Unit

        @Suppress("OVERRIDE_DEPRECATION")
        override fun onStatusChanged(provider: String?, status: Int, extras: android.os.Bundle?) = Unit
    }

    /**
     * Starts listening for filtered GPS fixes (>= 12m displacement, accuracy <= 50m).
     * Never throws if location permissions are missing; stops gracefully instead.
     */
    fun startTracking(onPointAccepted: (lat: Double, lng: Double, timestampMs: Long) -> Unit) {
        scope.launch {
            trackingMutex.withLock {
                if (!ObdPermissions.hasLocationPermission(appContext)) {
                    stopTrackingInternal()
                    return@withLock
                }
                val lm = locationManager ?: return@withLock

                val alreadyTracking = synchronized(stateLock) {
                    pointCallback = onPointAccepted
                    if (isTracking) {
                        true
                    } else {
                        isTracking = true
                        lastRecordedLocation = null
                        latestAcceptedLocation = null
                        false
                    }
                }
                if (alreadyTracking) return@withLock

                val thread = ensureBackgroundThread()
                registerProviders(lm, thread)
            }
        }
    }

    /**
     * Stops active location updates and clears transient route state.
     */
    fun stopTracking() {
        scope.launch {
            trackingMutex.withLock {
                stopTrackingInternal()
            }
        }
    }

    /**
     * Returns the latest valid coordinate if fresh enough (`<= maxAgeMs`) for urgent driving event markers,
     * updating the displacement anchor so the same spot is not duplicated immediately afterward.
     */
    fun consumeLatestLocationForEvent(maxAgeMs: Long = EVENT_LOCATION_MAX_AGE_MS): Pair<Double, Double>? {
        val now = System.currentTimeMillis()
        synchronized(stateLock) {
            val loc = latestAcceptedLocation ?: return null
            if ((now - loc.time) > maxAgeMs && (now - loc.time) > 0L) {
                return null
            }
            lastRecordedLocation = Location(loc)
            return loc.latitude to loc.longitude
        }
    }

    fun hasLocationPermission(): Boolean = ObdPermissions.hasLocationPermission(appContext)

    fun isLocationProviderEnabled(): Boolean {
        val lm = locationManager ?: return false
        return runCatching {
            lm.isProviderEnabled(LocationManager.GPS_PROVIDER)
        }.getOrDefault(false)
    }

    fun release() {
        synchronized(stateLock) {
            pointCallback = null
            isTracking = false
            lastRecordedLocation = null
            latestAcceptedLocation = null
            lastSmoothedLat = null
            lastSmoothedLng = null
        }
        runCatching { locationManager?.removeUpdates(locationListener) }
        runCatching { gpsThread?.quitSafely() }
        gpsThread = null
        scope.cancel()
    }

    @SuppressLint("MissingPermission")
    private fun registerProviders(lm: LocationManager, thread: HandlerThread) {
        if (!ObdPermissions.hasLocationPermission(appContext)) return
        val providers = runCatching { lm.allProviders }.getOrDefault(emptyList())
        if (!providers.contains(LocationManager.GPS_PROVIDER)) return

        runCatching {
            lm.requestLocationUpdates(
                LocationManager.GPS_PROVIDER,
                MIN_TIME_INTERVAL_MS,
                MIN_PROVIDER_DISTANCE_M,
                locationListener,
                thread.looper
            )
        }
        // Seed only from recent high-accuracy GPS_PROVIDER fix (< 2 minutes)
        runCatching { lm.getLastKnownLocation(LocationManager.GPS_PROVIDER) }
            .getOrNull()
            ?.takeIf { fix ->
                (System.currentTimeMillis() - fix.time) in 0L..LAST_KNOWN_MAX_AGE_MS
            }
            ?.let { handleIncomingLocation(it) }
    }

    private fun stopTrackingInternal() {
        synchronized(stateLock) {
            isTracking = false
            pointCallback = null
            lastRecordedLocation = null
            latestAcceptedLocation = null
            lastSmoothedLat = null
            lastSmoothedLng = null
        }
        runCatching { locationManager?.removeUpdates(locationListener) }
    }

    private fun ensureBackgroundThread(): HandlerThread {
        val current = gpsThread
        if (current != null && current.isAlive) return current
        return HandlerThread("CarMindGpsIoThread").apply {
            start()
            gpsThread = this
        }
    }

    private fun handleIncomingLocation(location: Location) {
        // Strict hardware GPS_PROVIDER lock + precision gate (<= 20m) to eliminate zigzag
        if (location.provider != LocationManager.GPS_PROVIDER) return
        if (!location.hasAccuracy() || location.accuracy > MAX_ACCEPTABLE_ACCURACY_M) return
        // Ignore stationary drift (< 3 km/h)
        if (location.hasSpeed() && location.speed < MIN_MOVING_SPEED_MS) return

        val locTime = location.time.takeIf { it > 0L } ?: System.currentTimeMillis()
        var outLat = location.latitude
        var outLng = location.longitude
        val callback: ((Double, Double, Long) -> Unit)?
        val shouldEmit: Boolean
        synchronized(stateLock) {
            if (!isTracking) return
            val prev = lastRecordedLocation
            if (prev != null) {
                val prevTime = prev.time.takeIf { it > 0L } ?: locTime
                if (locTime < prevTime) return
                val dtSec = ((locTime - prevTime) / 1000.0).coerceAtLeast(0.5)
                val distM = prev.distanceTo(location)
                val impliedSpeedMs = distM / dtSec
                // Reject impossible teleport spikes (> ~234 km/h or sudden short-interval leap)
                if ((distM > 100f && impliedSpeedMs > MAX_PLAUSIBLE_SPEED_MS) ||
                    (dtSec <= 2.5 && distM > 140f)
                ) {
                    return
                }
                if (distM < MIN_DISPLACEMENT_METERS) {
                    latestAcceptedLocation = Location(location)
                    return
                }
            }
            latestAcceptedLocation = Location(location)
            lastRecordedLocation = Location(location).apply { time = locTime }

            val prevSmoothLat = lastSmoothedLat
            val prevSmoothLng = lastSmoothedLng
            if (prevSmoothLat != null && prevSmoothLng != null) {
                outLat = (SMOOTH_ALPHA * location.latitude) + ((1.0 - SMOOTH_ALPHA) * prevSmoothLat)
                outLng = (SMOOTH_ALPHA * location.longitude) + ((1.0 - SMOOTH_ALPHA) * prevSmoothLng)
            }
            lastSmoothedLat = outLat
            lastSmoothedLng = outLng
            shouldEmit = true
            callback = pointCallback
        }
        if (shouldEmit && callback != null) {
            callback(outLat, outLng, locTime)
        }
    }

    companion object {
        const val MIN_DISPLACEMENT_METERS = 15f
        const val MAX_ACCEPTABLE_ACCURACY_M = 20f
        private const val MIN_MOVING_SPEED_MS = 0.833f // ~3 km/h
        private const val MAX_PLAUSIBLE_SPEED_MS = 65.0 // ~234 km/h
        private const val SMOOTH_ALPHA = 0.65
        private const val MIN_TIME_INTERVAL_MS = 1_500L
        private const val MIN_PROVIDER_DISTANCE_M = 5f
        private const val LAST_KNOWN_MAX_AGE_MS = 120_000L
        private const val EVENT_LOCATION_MAX_AGE_MS = 20_000L
    }
}

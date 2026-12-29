package com.hussain.carmind.service

import android.app.ForegroundServiceStartNotAllowedException
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.annotation.RequiresApi
import com.hussain.carmind.appContainer
import com.hussain.carmind.data.preferences.ObdEngineMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Automatically starts [ObdTripForegroundService] silently in the background on Android
 * car head-unit boot/power-on when auto-start is enabled and an OBD adapter is saved.
 */
class BootAutoStartReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context?, intent: Intent?) {
        val ctx = context?.applicationContext ?: return
        val action = intent?.action ?: return
        if (action != Intent.ACTION_BOOT_COMPLETED &&
            action != ACTION_QUICKBOOT_POWERON &&
            action != ACTION_HTC_QUICKBOOT_POWERON
        ) {
            return
        }

        val pendingResult = goAsync()
        val container = ctx.appContainer
        val scope = CoroutineScope(SupervisorJob() + container.dispatcherProvider.io)
        scope.launch {
            try {
                val prefs = container.userPreferencesRepository.preferences.first()
                val canAutoStart = prefs.autoStartOnBoot && (
                    prefs.engineMode == ObdEngineMode.MOCK ||
                        prefs.engineMode == ObdEngineMode.BLUETOOTH
                    )
                if (canAutoStart) {
                    startForegroundServiceSafely(ctx)
                }
            } finally {
                scope.cancel()
                runCatching { pendingResult.finish() }
            }
        }
    }

    private fun startForegroundServiceSafely(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            Api31StartCompat.start(context)
        } else {
            try {
                ObdTripForegroundService.startOrThrow(context, bootAutoStart = true)
            } catch (_: IllegalStateException) {
                // Ignore background restriction gracefully on reboot
            } catch (_: SecurityException) {
                // Ignore missing FGS/runtime permission safely without crashing
            }
        }
    }

    @RequiresApi(Build.VERSION_CODES.S)
    private object Api31StartCompat {
        fun start(context: Context) {
            try {
                ObdTripForegroundService.startOrThrow(context, bootAutoStart = true)
            } catch (_: ForegroundServiceStartNotAllowedException) {
                // Android 12/14/15 denied background FGS launch on this device
            } catch (_: IllegalStateException) {
                // Fallback illegal state protection
            } catch (_: SecurityException) {
                // Missing runtime permission on targetSdk 35
            }
        }
    }

    companion object {
        private const val ACTION_QUICKBOOT_POWERON = "android.intent.action.QUICKBOOT_POWERON"
        private const val ACTION_HTC_QUICKBOOT_POWERON = "com.htc.intent.action.QUICKBOOT_POWERON"
    }
}

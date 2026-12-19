package com.hussain.carmind.data.audio

import android.content.Context
import android.media.AudioAttributes
import android.os.SystemClock
import android.speech.tts.TextToSpeech
import com.hussain.carmind.core.coroutines.DispatcherProvider
import com.hussain.carmind.data.preferences.CarMindPreferences
import com.hussain.carmind.domain.model.VehicleTelemetry
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.util.Locale

/**
 * Arabic-only TextToSpeech critical red alert manager.
 * Remains completely silent on trip start/end or mild warnings; speaks ONLY on real
 * danger conditions (coolant overheat >= threshold or alternator/battery drop < threshold
 * while the engine is running), with smart cooldown and hysteresis.
 */
class CriticalVoiceAlertManager(
    context: Context,
    dispatcherProvider: DispatcherProvider
) {
    private val appContext = context.applicationContext
    private val mainScope = CoroutineScope(SupervisorJob() + dispatcherProvider.main)
    private val lock = Any()

    private var tts: TextToSpeech? = null
    @Volatile
    private var isInitialized = false
    @Volatile
    private var isInitializing = false
    @Volatile
    private var isTemporarilyMuted = false

    private var coolantDangerSinceMs: Long = 0L
    private var lastCoolantSpokenMs: Long = 0L
    private var coolantNeedsRecovery = false

    private var batteryDangerSinceMs: Long = 0L
    private var lastBatterySpokenMs: Long = 0L
    private var batteryNeedsRecovery = false

    private var lastAnySpokenMs: Long = 0L

    fun setTemporarilyMuted(muted: Boolean) {
        isTemporarilyMuted = muted
    }

    fun warmup() {
        ensureInitialized()
    }

    fun evaluateTelemetry(
        telemetry: VehicleTelemetry,
        isConnected: Boolean,
        preferences: CarMindPreferences
    ) {
        if (!isConnected || !preferences.voiceAlertsEnabled || isTemporarilyMuted) {
            resetTracking()
            return
        }

        val now = SystemClock.elapsedRealtime()
        val coolantThreshold = preferences.coolantAlertThresholdC
        val batteryThreshold = preferences.batteryLowAlertThresholdV

        // 1. Critical Coolant Overheat check (default >= 103°C)
        if (telemetry.coolantTemp >= coolantThreshold) {
            if (coolantDangerSinceMs == 0L) {
                coolantDangerSinceMs = now
            }
            val sustained = now - coolantDangerSinceMs >= SUSTAINED_CONDITION_MS
            val cooldownElapsed = now - lastCoolantSpokenMs >= ALERT_REPEAT_COOLDOWN_MS
            val globalGapOk = now - lastAnySpokenMs >= GLOBAL_SPEECH_GAP_MS
            if (sustained && (!coolantNeedsRecovery || cooldownElapsed) && globalGapOk) {
                coolantNeedsRecovery = true
                lastCoolantSpokenMs = now
                lastAnySpokenMs = now
                speakArabic(
                    "تحذير خطر! حرارة سائل التبريد مرتفعة جداً، ${telemetry.coolantTemp} درجة مئوية"
                )
            }
        } else {
            coolantDangerSinceMs = 0L
            if (telemetry.coolantTemp <= coolantThreshold - COOLANT_RECOVERY_HYSTERESIS_C) {
                coolantNeedsRecovery = false
            }
        }

        // 2. Critical Low Battery Voltage while Engine is Running (default < 12.2V at RPM > 400)
        val batteryValid = telemetry.batteryVoltage >= 5.0f
        val engineRunning = telemetry.rpm > 400
        if (engineRunning && batteryValid && telemetry.batteryVoltage < batteryThreshold) {
            if (batteryDangerSinceMs == 0L) {
                batteryDangerSinceMs = now
            }
            val sustained = now - batteryDangerSinceMs >= SUSTAINED_CONDITION_MS
            val cooldownElapsed = now - lastBatterySpokenMs >= ALERT_REPEAT_COOLDOWN_MS
            val globalGapOk = now - lastAnySpokenMs >= GLOBAL_SPEECH_GAP_MS
            if (sustained && (!batteryNeedsRecovery || cooldownElapsed) && globalGapOk) {
                batteryNeedsRecovery = true
                lastBatterySpokenMs = now
                lastAnySpokenMs = now
                val formattedVoltage = String.format(Locale.US, "%.1f", telemetry.batteryVoltage)
                speakArabic(
                    "تحذير خطر! جهد البطارية منخفض والمحرك يعمل، $formattedVoltage فولت"
                )
            }
        } else {
            batteryDangerSinceMs = 0L
            if (telemetry.batteryVoltage >= batteryThreshold + BATTERY_RECOVERY_HYSTERESIS_V || !engineRunning) {
                batteryNeedsRecovery = false
            }
        }
    }

    fun previewCriticalAlert(coolantThresholdC: Int, batteryThresholdV: Float = 12.2f) {
        val battStr = String.format(Locale.US, "%.1f", batteryThresholdV)
        speakArabic(
            "تنبيه خطر تجريبي! حرارة التبريد تجاوزت $coolantThresholdC درجة مئوية، وكذلك هبوط جهد البطارية عن $battStr فولت، يرجى التوقف الآمن وفحص المحرك"
        )
    }

    fun speakAlertMessage(message: String) {
        if (isTemporarilyMuted || message.isBlank()) return
        val now = SystemClock.elapsedRealtime()
        if (now - lastAnySpokenMs < GLOBAL_SPEECH_GAP_MS) return
        lastAnySpokenMs = now
        speakArabic(message)
    }

    fun resetTracking() {
        coolantDangerSinceMs = 0L
        batteryDangerSinceMs = 0L
        coolantNeedsRecovery = false
        batteryNeedsRecovery = false
    }

    fun release() {
        mainScope.launch {
            synchronized(lock) {
                runCatching {
                    tts?.stop()
                    tts?.shutdown()
                }
                tts = null
                isInitialized = false
                isInitializing = false
            }
            mainScope.cancel()
        }
    }

    private fun ensureInitialized(onReadySpeak: (() -> Unit)? = null) {
        if (isInitialized) {
            onReadySpeak?.invoke()
            return
        }
        mainScope.launch {
            val shouldCreate = synchronized(lock) {
                if (isInitialized) {
                    false
                } else if (isInitializing) {
                    false
                } else {
                    isInitializing = true
                    true
                }
            }
            if (!shouldCreate) {
                if (isInitialized) onReadySpeak?.invoke()
                return@launch
            }

            runCatching {
                val holder = arrayOfNulls<TextToSpeech>(1)
                val created = TextToSpeech(appContext) { status ->
                    mainScope.launch {
                        val instance = holder[0]
                        synchronized(lock) {
                            isInitializing = false
                            if (status == TextToSpeech.SUCCESS && instance != null) {
                                configureArabicTts(instance)
                                tts = instance
                                isInitialized = true
                            } else {
                                runCatching { instance?.shutdown() }
                                isInitialized = false
                            }
                        }
                        if (isInitialized) {
                            onReadySpeak?.invoke()
                        }
                    }
                }
                holder[0] = created
            }.onFailure {
                synchronized(lock) {
                    isInitializing = false
                    isInitialized = false
                }
            }
        }
    }

    private fun configureArabicTts(instance: TextToSpeech) {
        runCatching {
            instance.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
            )
        }
        runCatching {
            val saLocale = Locale("ar", "SA")
            val saRes = instance.setLanguage(saLocale)
            if (saRes == TextToSpeech.LANG_MISSING_DATA || saRes == TextToSpeech.LANG_NOT_SUPPORTED) {
                instance.setLanguage(Locale("ar"))
            }
        }
        runCatching {
            instance.setSpeechRate(0.96f)
        }
    }

    private fun speakArabic(message: String) {
        if (isInitialized) {
            mainScope.launch {
                runCatching {
                    tts?.speak(
                        message,
                        TextToSpeech.QUEUE_FLUSH,
                        null,
                        "carmind_critical_${System.currentTimeMillis()}"
                    )
                }
            }
        } else {
            ensureInitialized {
                mainScope.launch {
                    runCatching {
                        tts?.speak(
                            message,
                            TextToSpeech.QUEUE_FLUSH,
                            null,
                            "carmind_critical_${System.currentTimeMillis()}"
                        )
                    }
                }
            }
        }
    }

    companion object {
        private const val SUSTAINED_CONDITION_MS = 2_000L
        private const val ALERT_REPEAT_COOLDOWN_MS = 45_000L
        private const val GLOBAL_SPEECH_GAP_MS = 6_000L
        private const val COOLANT_RECOVERY_HYSTERESIS_C = 4
        private const val BATTERY_RECOVERY_HYSTERESIS_V = 0.3f
    }
}

package com.hussain.carmind.data.audio

import android.media.AudioManager
import android.media.ToneGenerator
import com.hussain.carmind.core.coroutines.DispatcherProvider
import com.hussain.carmind.domain.dashboard.AlertToneType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Zero-dependency automotive alert tone player built on Android's [ToneGenerator].
 * Provides 5 distinct alert tones with immediate preview support.
 */
class AlertTonePlayer(
    dispatcherProvider: DispatcherProvider
) {
    private val playerScope = CoroutineScope(SupervisorJob() + dispatcherProvider.io)
    private val generatorLock = Any()
    private var toneGenerator: ToneGenerator? = null
    private var activePlaybackJob: Job? = null

    fun playTone(toneType: AlertToneType) {
        activePlaybackJob?.cancel()
        activePlaybackJob = playerScope.launch {
            playToneInternal(toneType)
        }
    }

    fun previewTone(toneType: AlertToneType) {
        playTone(toneType)
    }

    fun release() {
        activePlaybackJob?.cancel()
        activePlaybackJob = null
        synchronized(generatorLock) {
            runCatching { toneGenerator?.release() }
            toneGenerator = null
        }
        playerScope.cancel()
    }

    private suspend fun playToneInternal(toneType: AlertToneType) {
        val generator = getOrCreateGenerator() ?: return
        when (toneType) {
            AlertToneType.BEEP -> {
                startToneSafely(generator, ToneGenerator.TONE_PROP_BEEP, 220)
            }

            AlertToneType.CHIME -> {
                startToneSafely(generator, ToneGenerator.TONE_PROP_ACK, 300)
            }

            AlertToneType.ALARM -> {
                startToneSafely(generator, ToneGenerator.TONE_CDMA_EMERGENCY_RINGBACK, 450)
            }

            AlertToneType.DOUBLE_ALERT -> {
                startToneSafely(generator, ToneGenerator.TONE_PROP_BEEP2, 160)
                delay(210L)
                startToneSafely(generator, ToneGenerator.TONE_PROP_BEEP2, 180)
            }

            AlertToneType.WHISTLE -> {
                startToneSafely(generator, ToneGenerator.TONE_CDMA_HIGH_SS, 380)
            }
        }
    }

    private fun getOrCreateGenerator(): ToneGenerator? = synchronized(generatorLock) {
        toneGenerator ?: runCatching {
            ToneGenerator(AudioManager.STREAM_ALARM, DEFAULT_VOLUME_PERCENT)
        }.getOrNull()?.also { toneGenerator = it }
    }

    private fun startToneSafely(generator: ToneGenerator, tone: Int, durationMs: Int) {
        synchronized(generatorLock) {
            runCatching {
                generator.startTone(tone, durationMs)
            }
        }
    }

    companion object {
        private const val DEFAULT_VOLUME_PERCENT = 85
    }
}

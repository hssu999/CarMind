package com.hussain.carmind.data.ai

import android.content.Context
import android.media.MediaRecorder
import android.os.Build
import com.hussain.carmind.core.coroutines.DispatcherProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File

data class VoiceRecordingState(
    val isRecording: Boolean = false,
    val elapsedSeconds: Int = 0,
    val maxSeconds: Int = EmergencyCaptureManager.MAX_DURATION_SECONDS,
    val recordedFilePath: String? = null,
    val errorMessage: String? = null
)

/**
 * Built-in `MediaRecorder` wrapper recording lightweight AAC `.m4a` clips (max 30 seconds)
 * for quick one-handed emergency diagnostics ("في شي مو طبيعي الحين!").
 */
class EmergencyCaptureManager(
    context: Context,
    private val dispatcherProvider: DispatcherProvider
) {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + dispatcherProvider.io)
    private val recorderMutex = Mutex()

    private var recorder: MediaRecorder? = null
    private var timerJob: Job? = null
    private var activeFilePath: String? = null

    private val _recordingState = MutableStateFlow(VoiceRecordingState())
    val recordingState: StateFlow<VoiceRecordingState> = _recordingState.asStateFlow()

    suspend fun startRecording(): Result<String> = withContext(dispatcherProvider.io) {
        recorderMutex.withLock {
            stopAndReleaseInternal(keepFile = false)
            runCatching {
                val audioDir = File(appContext.filesDir, AUDIO_FOLDER).apply {
                    if (!exists()) mkdirs()
                }
                val file = File(audioDir, "emergency_${System.currentTimeMillis()}.m4a")
                val rec = createMediaRecorder().apply {
                    setAudioSource(MediaRecorder.AudioSource.MIC)
                    setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                    setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                    setAudioSamplingRate(16_000)
                    setAudioEncodingBitRate(32_000)
                    setAudioChannels(1)
                    setMaxDuration(MAX_DURATION_SECONDS * 1_000)
                    setOutputFile(file.absolutePath)
                    setOnInfoListener { _, what, _ ->
                        if (what == MediaRecorder.MEDIA_RECORDER_INFO_MAX_DURATION_REACHED) {
                            scope.launch { stopRecording() }
                        }
                    }
                    prepare()
                    start()
                }
                recorder = rec
                activeFilePath = file.absolutePath
                _recordingState.value = VoiceRecordingState(
                    isRecording = true,
                    elapsedSeconds = 0,
                    recordedFilePath = null,
                    errorMessage = null
                )
                startElapsedTimer()
                file.absolutePath
            }.onFailure { err ->
                stopAndReleaseInternal(keepFile = false)
                _recordingState.value = VoiceRecordingState(
                    isRecording = false,
                    elapsedSeconds = 0,
                    recordedFilePath = null,
                    errorMessage = "تعذّر بدء التسجيل الصوتي: ${err.localizedMessage ?: "تحقق من صلاحية المايكروفون"}"
                )
            }
        }
    }

    suspend fun stopRecording(): String? = withContext(dispatcherProvider.io) {
        recorderMutex.withLock {
            val savedPath = stopAndReleaseInternal(keepFile = true)
            val currentElapsed = _recordingState.value.elapsedSeconds
            _recordingState.value = VoiceRecordingState(
                isRecording = false,
                elapsedSeconds = currentElapsed,
                recordedFilePath = savedPath,
                errorMessage = null
            )
            savedPath
        }
    }

    suspend fun discardCurrentRecording() {
        withContext(dispatcherProvider.io) {
            recorderMutex.withLock {
                stopAndReleaseInternal(keepFile = false)
                _recordingState.value = VoiceRecordingState()
            }
        }
    }

    suspend fun readAudioBytes(filePath: String?): ByteArray? = withContext(dispatcherProvider.io) {
        if (filePath.isNullOrBlank()) return@withContext null
        val f = File(filePath)
        if (!f.exists() || !f.isFile || f.length() <= 0L) return@withContext null
        runCatching { f.readBytes() }.getOrNull()
    }

    fun release() {
        timerJob?.cancel()
        timerJob = null
        runCatching { recorder?.stop() }
        runCatching { recorder?.release() }
        recorder = null
        scope.cancel()
    }

    private fun startElapsedTimer() {
        timerJob?.cancel()
        timerJob = scope.launch {
            var sec = 0
            while (isActive && sec < MAX_DURATION_SECONDS) {
                delay(1_000L)
                sec++
                val cur = _recordingState.value
                if (!cur.isRecording) break
                _recordingState.value = cur.copy(elapsedSeconds = sec)
                if (sec >= MAX_DURATION_SECONDS) {
                    stopRecording()
                    break
                }
            }
        }
    }

    private fun stopAndReleaseInternal(keepFile: Boolean): String? {
        timerJob?.cancel()
        timerJob = null

        val rec = recorder
        recorder = null
        val path = activeFilePath
        if (!keepFile) {
            activeFilePath = null
        }

        var stoppedCleanly = false
        if (rec != null) {
            stoppedCleanly = runCatching {
                rec.stop()
                true
            }.getOrDefault(false)
            runCatching { rec.release() }
        }

        if (!keepFile || !stoppedCleanly || path == null) {
            if (path != null) {
                runCatching { File(path).delete() }
            }
            if (!keepFile) {
                _recordingState.value = VoiceRecordingState()
            }
            return null
        }

        val f = File(path)
        return if (f.exists() && f.length() > 256L) path else {
            runCatching { f.delete() }
            null
        }
    }

    @Suppress("DEPRECATION")
    private fun createMediaRecorder(): MediaRecorder =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            MediaRecorder(appContext)
        } else {
            MediaRecorder()
        }

    companion object {
        const val MAX_DURATION_SECONDS = 30
        private const val AUDIO_FOLDER = "emergency_audio"
    }
}

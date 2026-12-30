package com.mzs.app.data.media

import android.content.Context
import android.media.MediaRecorder
import android.os.Build
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

data class RecordedVoiceNote(
    val file: File,
    val durationSeconds: Int,
)

@Singleton
class VoiceRecorder @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private var recorder: MediaRecorder? = null
    private var outputFile: File? = null
    private var startTimeMs: Long = 0L

    fun startRecording(): Result<File> = runCatching {
        cancelRecording()

        val dir = File(context.cacheDir, "voice_notes").apply { mkdirs() }
        val file = File(dir, "note_${UUID.randomUUID()}.m4a")
        val mediaRecorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            MediaRecorder(context)
        } else {
            @Suppress("DEPRECATION")
            MediaRecorder()
        }

        mediaRecorder.apply {
            setAudioSource(MediaRecorder.AudioSource.MIC)
            setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            setAudioEncodingBitRate(64_000)
            setAudioSamplingRate(44_100)
            setOutputFile(file.absolutePath)
            prepare()
            start()
        }

        recorder = mediaRecorder
        outputFile = file
        startTimeMs = System.currentTimeMillis()
        file
    }

    fun stopRecording(): RecordedVoiceNote? {
        val activeRecorder = recorder ?: return null
        val file = outputFile
        val elapsedMs = (System.currentTimeMillis() - startTimeMs).coerceAtLeast(0L)
        recorder = null
        outputFile = null
        startTimeMs = 0L

        val stoppedCleanly = runCatching {
            activeRecorder.stop()
        }.isSuccess
        runCatching { activeRecorder.release() }

        if (!stoppedCleanly || file == null || !file.exists() || elapsedMs < MIN_DURATION_MS) {
            file?.delete()
            return null
        }

        val durationSecs = (elapsedMs / 1000L).toInt().coerceAtLeast(1)
        return RecordedVoiceNote(file = file, durationSeconds = durationSecs)
    }

    fun cancelRecording() {
        val activeRecorder = recorder
        val file = outputFile
        recorder = null
        outputFile = null
        startTimeMs = 0L

        if (activeRecorder != null) {
            runCatching { activeRecorder.stop() }
            runCatching { activeRecorder.release() }
        }
        file?.delete()
    }

    private companion object {
        const val MIN_DURATION_MS = 500L
    }
}

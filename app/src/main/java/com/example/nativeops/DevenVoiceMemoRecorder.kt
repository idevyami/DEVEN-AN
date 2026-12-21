package com.example.nativeops

import android.content.Context
import android.media.MediaRecorder
import android.os.Build
import android.util.Log
import com.example.cloud.MAX_INLINE_AUDIO_BYTES
import com.example.models.DevenDateFormats
import com.example.models.PendingConsoleAudio
import java.io.File

private const val RECORDER_TAG = "DevenVoiceMemoRecorder"

/**
 * Abstraction over Android MediaRecorder so ViewModel & Robolectric unit tests can exercise
 * recording lifecycle cleanly without requiring microphone hardware on JVM.
 */
interface VoiceMemoRecorderController {
    fun startRecording(context: Context): Result<File>
    fun stopRecording(elapsedSec: Int): Result<PendingConsoleAudio>
    fun cancelAndRelease()
}

/**
 * Real Android M4A/AAC voice memo recorder writing into app-private `cacheDir/voice_memos/`.
 * Requires runtime `android.permission.RECORD_AUDIO` granted by the caller before invoking [startRecording].
 */
class AndroidMediaVoiceMemoRecorder : VoiceMemoRecorderController {

    private var recorder: MediaRecorder? = null
    private var outputFile: File? = null

    override fun startRecording(context: Context): Result<File> {
        cancelAndRelease()
        return try {
            val dir = File(context.cacheDir, "voice_memos").apply { mkdirs() }
            val stamp = DevenDateFormats.nowCompactFileStamp()
            val target = File(dir, "deven_memo_$stamp.m4a")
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
                setAudioEncodingBitRate(96_000)
                setAudioSamplingRate(44_100)
                setOutputFile(target.absolutePath)
                prepare()
                start()
            }
            recorder = mediaRecorder
            outputFile = target
            Result.success(target)
        } catch (e: Exception) {
            Log.e(RECORDER_TAG, "Failed to start MediaRecorder: ${e.message}", e)
            cancelAndRelease()
            Result.failure(e)
        }
    }

    override fun stopRecording(elapsedSec: Int): Result<PendingConsoleAudio> {
        val activeRecorder = recorder
        val file = outputFile
        recorder = null
        outputFile = null
        if (activeRecorder == null || file == null) {
            return Result.failure(IllegalStateException("No active voice memo recording."))
        }
        return try {
            try {
                activeRecorder.stop()
            } catch (stopErr: RuntimeException) {
                Log.w(RECORDER_TAG, "MediaRecorder stop threw (recording too short): ${stopErr.message}")
                runCatching { file.delete() }
                return Result.failure(IllegalStateException("Recording was too short. Hold for at least 1 second."))
            } finally {
                runCatching { activeRecorder.reset() }
                runCatching { activeRecorder.release() }
            }
            if (!file.exists() || file.length() <= 0L) {
                return Result.failure(IllegalStateException("Recorded audio file is empty."))
            }
            if (file.length() > MAX_INLINE_AUDIO_BYTES) {
                return Result.failure(IllegalStateException("Recorded audio exceeds 12 MB limit."))
            }
            val bytes = file.readBytes()
            Result.success(
                PendingConsoleAudio(
                    uri = null,
                    filePath = file.absolutePath,
                    displayName = file.name,
                    mimeType = "audio/mp4",
                    sizeBytes = bytes.size.toLong(),
                    durationSec = elapsedSec.coerceAtLeast(1),
                    audioBytes = bytes
                )
            )
        } catch (e: Exception) {
            Log.e(RECORDER_TAG, "Failed finalizing voice memo: ${e.message}", e)
            Result.failure(e)
        }
    }

    override fun cancelAndRelease() {
        val activeRecorder = recorder
        val file = outputFile
        recorder = null
        outputFile = null
        if (activeRecorder != null) {
            runCatching { activeRecorder.stop() }
            runCatching { activeRecorder.reset() }
            runCatching { activeRecorder.release() }
        }
        if (file != null && file.exists()) {
            runCatching { file.delete() }
        }
    }
}

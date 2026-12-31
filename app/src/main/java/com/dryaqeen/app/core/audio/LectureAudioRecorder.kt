package com.dryaqeen.app.core.audio

import android.content.Context
import android.media.MediaRecorder
import android.os.Build
import android.os.SystemClock
import com.dryaqeen.app.core.common.AppResult
import com.dryaqeen.app.core.common.ErrorCode
import com.dryaqeen.app.core.common.FileStorageManager
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

enum class RecordingState { IDLE, RECORDING, PAUSED }

data class FinishedRecording(
    val file: File,
    val durationMs: Long,
)

/**
 * Offline lecture audio recorder using AAC/M4A encoding.
 * Tracks monotonic elapsed duration excluding pause intervals so Ink strokes
 * can be accurately anchored to their spoken moment in the lecture.
 */
@Singleton
class LectureAudioRecorder @Inject constructor(
    @ApplicationContext private val context: Context,
    private val storage: FileStorageManager,
) {
    private var recorder: MediaRecorder? = null
    private var outputFile: File? = null
    private var segmentStartElapsedMs: Long = 0L
    private var accumulatedMs: Long = 0L

    private val _state = MutableStateFlow(RecordingState.IDLE)
    val state: StateFlow<RecordingState> = _state.asStateFlow()

    fun start(documentId: Long): AppResult<File> = runCatching {
        stopSilently()
        val file = storage.newAudioFile(documentId)
        val mr = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            MediaRecorder(context)
        } else {
            @Suppress("DEPRECATION")
            MediaRecorder()
        }
        mr.apply {
            setAudioSource(MediaRecorder.AudioSource.MIC)
            setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            setAudioEncodingBitRate(96_000)
            setAudioSamplingRate(44_100)
            setOutputFile(file.absolutePath)
            prepare()
            start()
        }
        recorder = mr
        outputFile = file
        accumulatedMs = 0L
        segmentStartElapsedMs = SystemClock.elapsedRealtime()
        _state.value = RecordingState.RECORDING
        file
    }.fold(
        onSuccess = { AppResult.Success(it) },
        onFailure = {
            stopSilently()
            AppResult.Error(
                "تعذر بدء التسجيل الصوتي. تحققي من إذن الميكروفون.",
                cause = it,
                code = ErrorCode.RECORDING_FAILED,
            )
        },
    )

    fun pause(): AppResult<Unit> = runCatching {
        val mr = recorder ?: return AppResult.Success(Unit)
        if (_state.value == RecordingState.RECORDING) {
            mr.pause()
            accumulatedMs += (SystemClock.elapsedRealtime() - segmentStartElapsedMs).coerceAtLeast(0L)
            _state.value = RecordingState.PAUSED
        }
    }.fold(
        onSuccess = { AppResult.Success(Unit) },
        onFailure = { AppResult.Error("تعذر إيقاف التسجيل مؤقتاً.", it, ErrorCode.RECORDING_FAILED) },
    )

    fun resume(): AppResult<Unit> = runCatching {
        val mr = recorder ?: return AppResult.Success(Unit)
        if (_state.value == RecordingState.PAUSED) {
            mr.resume()
            segmentStartElapsedMs = SystemClock.elapsedRealtime()
            _state.value = RecordingState.RECORDING
        }
    }.fold(
        onSuccess = { AppResult.Success(Unit) },
        onFailure = { AppResult.Error("تعذر استئناف التسجيل.", it, ErrorCode.RECORDING_FAILED) },
    )

    fun stop(): AppResult<FinishedRecording> {
        val file = outputFile
            ?: return AppResult.Error("لا يوجد تسجيل نشط.", code = ErrorCode.RECORDING_FAILED)
        val duration = currentElapsedMs()
        return runCatching {
            recorder?.run {
                runCatching { stop() }
                release()
            }
            recorder = null
            outputFile = null
            accumulatedMs = 0L
            _state.value = RecordingState.IDLE
            FinishedRecording(file = file, durationMs = duration)
        }.fold(
            onSuccess = { AppResult.Success(it) },
            onFailure = {
                stopSilently()
                AppResult.Error("تعذر إنهاء وحفظ التسجيل الصوتي.", it, ErrorCode.RECORDING_FAILED)
            },
        )
    }

    /**
     * Exact lecture recording timestamp in milliseconds for syncing a newly finished Ink stroke.
     */
    fun currentElapsedMs(): Long = when (_state.value) {
        RecordingState.RECORDING ->
            accumulatedMs + (SystemClock.elapsedRealtime() - segmentStartElapsedMs).coerceAtLeast(0L)
        RecordingState.PAUSED -> accumulatedMs
        RecordingState.IDLE -> 0L
    }

    private fun stopSilently() {
        runCatching { recorder?.stop() }
        runCatching { recorder?.release() }
        recorder = null
        outputFile = null
        accumulatedMs = 0L
        _state.value = RecordingState.IDLE
    }
}

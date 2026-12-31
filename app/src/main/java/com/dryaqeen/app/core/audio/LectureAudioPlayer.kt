package com.dryaqeen.app.core.audio

import android.media.MediaPlayer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

data class PlaybackState(
    val activeRecordingId: Long? = null,
    val filePath: String? = null,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
)

/**
 * Offline lecture audio player supporting tap-on-stroke timestamp seeking.
 */
@Singleton
class LectureAudioPlayer @Inject constructor() {
    private var player: MediaPlayer? = null
    private val _state = MutableStateFlow(PlaybackState())
    val state: StateFlow<PlaybackState> = _state.asStateFlow()

    fun playOrSeek(
        recordingId: Long,
        filePath: String,
        seekToMs: Long = 0L,
    ): Boolean {
        val file = File(filePath)
        if (!file.exists()) return false

        return runCatching {
            val current = _state.value
            if (current.activeRecordingId == recordingId && player != null) {
                player?.seekTo(seekToMs.toInt().coerceAtLeast(0))
                if (player?.isPlaying == false) player?.start()
                _state.value = current.copy(isPlaying = true, positionMs = seekToMs)
                return@runCatching true
            }

            release()
            val mp = MediaPlayer().apply {
                setDataSource(file.absolutePath)
                prepare()
                setOnCompletionListener {
                    _state.value = _state.value.copy(isPlaying = false, positionMs = duration.toLong())
                }
                if (seekToMs > 0L) {
                    seekTo(seekToMs.toInt().coerceIn(0, duration))
                }
                start()
            }
            player = mp
            _state.value = PlaybackState(
                activeRecordingId = recordingId,
                filePath = filePath,
                isPlaying = true,
                positionMs = seekToMs,
                durationMs = mp.duration.toLong(),
            )
            true
        }.getOrDefault(false)
    }

    fun togglePlayPause() {
        val mp = player ?: return
        runCatching {
            if (mp.isPlaying) {
                mp.pause()
                _state.value = _state.value.copy(isPlaying = false, positionMs = mp.currentPosition.toLong())
            } else {
                mp.start()
                _state.value = _state.value.copy(isPlaying = true, positionMs = mp.currentPosition.toLong())
            }
        }
    }

    fun seekTo(ms: Long) {
        val mp = player ?: return
        runCatching {
            val clamped = ms.toInt().coerceIn(0, mp.duration.coerceAtLeast(0))
            mp.seekTo(clamped)
            _state.value = _state.value.copy(positionMs = clamped.toLong())
        }
    }

    fun refreshPosition() {
        val mp = player ?: return
        runCatching {
            if (mp.isPlaying) {
                _state.value = _state.value.copy(positionMs = mp.currentPosition.toLong())
            }
        }
    }

    fun release() {
        runCatching { player?.release() }
        player = null
        _state.value = PlaybackState()
    }
}

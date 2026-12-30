package com.mzs.app.data.media

import android.content.Context
import android.net.Uri
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class VoicePlaybackState(
    val activeId: String? = null,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
) {
    val progress: Float
        get() = if (durationMs > 0L) (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f
}

/**
 * Single-instance voice note audio player backed by Media3 ExoPlayer.
 */
@Singleton
class VoicePlayerManager @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var player: ExoPlayer? = null
    private var tickerJob: Job? = null

    private val _state = MutableStateFlow(VoicePlaybackState())
    val state: StateFlow<VoicePlaybackState> = _state.asStateFlow()

    fun togglePlay(id: String, uriString: String) {
        val current = _state.value
        if (current.activeId == id && player != null) {
            val active = player ?: return
            if (active.isPlaying) {
                active.pause()
            } else {
                if (active.playbackState == Player.STATE_ENDED) {
                    active.seekTo(0L)
                }
                active.play()
            }
            return
        }

        val exo = ensurePlayer()
        _state.value = VoicePlaybackState(activeId = id, isPlaying = false, positionMs = 0L, durationMs = 0L)
        exo.setMediaItem(MediaItem.fromUri(Uri.parse(uriString)))
        exo.prepare()
        exo.play()
    }

    fun stop() {
        tickerJob?.cancel()
        player?.stop()
        _state.value = VoicePlaybackState()
    }

    private fun ensurePlayer(): ExoPlayer {
        player?.let { return it }
        return ExoPlayer.Builder(context).build().also { exo ->
            exo.addListener(
                object : Player.Listener {
                    override fun onIsPlayingChanged(isPlaying: Boolean) {
                        _state.update {
                            it.copy(
                                isPlaying = isPlaying,
                                durationMs = exo.duration.coerceAtLeast(0L),
                            )
                        }
                        if (isPlaying) startTicker(exo) else tickerJob?.cancel()
                    }

                    override fun onPlaybackStateChanged(playbackState: Int) {
                        if (playbackState == Player.STATE_READY) {
                            _state.update { it.copy(durationMs = exo.duration.coerceAtLeast(0L)) }
                        } else if (playbackState == Player.STATE_ENDED) {
                            tickerJob?.cancel()
                            _state.update { it.copy(isPlaying = false, positionMs = 0L) }
                        }
                    }
                },
            )
            player = exo
        }
    }

    private fun startTicker(exo: ExoPlayer) {
        tickerJob?.cancel()
        tickerJob = scope.launch {
            while (isActive && exo.isPlaying) {
                _state.update {
                    it.copy(
                        positionMs = exo.currentPosition.coerceAtLeast(0L),
                        durationMs = exo.duration.coerceAtLeast(it.durationMs),
                    )
                }
                delay(100L)
            }
        }
    }
}

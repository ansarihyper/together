package com.mzs.app.ui.screens.movie

import android.net.Uri
import androidx.lifecycle.ViewModel
import com.mzs.app.data.media.MoviePlayerState
import com.mzs.app.data.media.MovieSyncController
import com.mzs.app.data.media.PipStateHolder
import com.mzs.app.domain.model.MovieAspectRatio
import com.mzs.app.domain.model.MovieFileInfo
import com.mzs.app.domain.model.SubtitleSizeOption
import com.mzs.app.domain.model.TrackOption
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.StateFlow

@HiltViewModel
class MovieViewModel @Inject constructor(
    private val syncController: MovieSyncController,
    private val pipStateHolder: PipStateHolder,
) : ViewModel() {

    val playerState: StateFlow<MoviePlayerState> = syncController.state
    val isInPipMode: StateFlow<Boolean> = pipStateHolder.isInPipMode
    val exoPlayer get() = syncController.exoPlayer

    init {
        syncController.ensureInitialized()
    }

    fun refresh() = syncController.ensureInitialized(forceRefresh = true)
    fun selectLocalMovie(file: MovieFileInfo, resumeFromMs: Long? = null) =
        syncController.selectLocalMovie(file, resumeFromMs)

    fun dismissMismatchAndContinue() = syncController.dismissMismatchAndContinue()
    fun dismissMismatchWarningOnly() = syncController.dismissMismatchWarningOnly()
    fun ensurePlayerAttached() = syncController.ensurePlayerAttachedToCurrentFile()
    fun onPlayerResumed() = syncController.onPlayerScreenResumed()
    fun onPlayerExited() = syncController.onPlayerScreenExited()
    fun togglePlayPause() = syncController.togglePlayPause()
    fun seekTo(positionMs: Long) = syncController.seekTo(positionMs)
    fun seekBy(deltaMs: Long) = syncController.seekBy(deltaMs)
    fun setPlaybackSpeed(speed: Float) = syncController.setPlaybackSpeed(speed)
    fun cycleAspectRatio() = syncController.cycleAspectRatio()
    fun setAspectRatio(ratio: MovieAspectRatio) = syncController.setAspectRatio(ratio)
    fun setSubtitleSize(size: SubtitleSizeOption) = syncController.setSubtitleSize(size)
    fun setDuckingEnabled(enabled: Boolean) = syncController.setDuckingEnabled(enabled)
    fun setAudioDuckingLevel(ducked: Boolean) = syncController.setAudioDuckingLevel(ducked)
    fun setCallActive(active: Boolean) = syncController.setCallActive(active)
    fun selectAudioTrack(option: TrackOption) = syncController.selectAudioTrack(option)
    fun disableSubtitles() = syncController.disableSubtitles()
    fun selectSubtitleTrack(option: TrackOption) = syncController.selectSubtitleTrack(option)
    fun loadExternalSubtitle(uri: Uri, displayName: String) =
        syncController.loadExternalSubtitle(uri, displayName)

    fun sendReaction(emoji: String) = syncController.sendReaction(emoji)
    fun clearError() = syncController.clearError()
    fun removeRecentMovie(uriString: String) = syncController.removeRecentMovie(uriString)
}

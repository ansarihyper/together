package com.mzs.app.ui.screens.music

import androidx.lifecycle.ViewModel
import com.mzs.app.data.media.MusicPlayerState
import com.mzs.app.data.media.MusicSyncController
import com.mzs.app.data.remote.ExtractedAudioMetadata
import com.mzs.app.domain.model.Song
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

@HiltViewModel
class MusicViewModel @Inject constructor(
    private val syncController: MusicSyncController,
) : ViewModel() {

    val playerState: StateFlow<MusicPlayerState> = syncController.state

    private val _showQueueSheet = MutableStateFlow(false)
    val showQueueSheet: StateFlow<Boolean> = _showQueueSheet.asStateFlow()

    init {
        syncController.ensureInitialized()
    }

    fun refresh() = syncController.refreshLibrary()

    fun setQueueSheetVisible(visible: Boolean) {
        _showQueueSheet.value = visible
    }

    fun playSong(song: Song) = syncController.playSong(song)
    fun togglePlayPause() = syncController.togglePlayPause()
    fun seekTo(positionMs: Long) = syncController.seekTo(positionMs)
    fun skipNext() = syncController.skipNext()
    fun skipPrevious() = syncController.skipPrevious()
    fun toggleShuffle() = syncController.toggleShuffle()
    fun cycleRepeatMode() = syncController.cycleRepeatMode()
    fun uploadSong(metadata: ExtractedAudioMetadata) = syncController.uploadSong(metadata)
    fun reportUploadError(message: String) = syncController.reportUploadError(message)
    fun clearUploadError() = syncController.clearUploadError()
    fun deleteSong(song: Song) = syncController.deleteSong(song)
    fun addToQueue(song: Song) = syncController.addToQueue(song)
    fun removeFromQueue(queueItemId: String) = syncController.removeFromQueue(queueItemId)
    fun moveQueueItem(fromIndex: Int, toIndex: Int) = syncController.moveQueueItem(fromIndex, toIndex)
}

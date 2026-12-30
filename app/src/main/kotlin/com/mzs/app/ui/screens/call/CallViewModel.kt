package com.mzs.app.ui.screens.call

import androidx.lifecycle.ViewModel
import com.mzs.app.data.media.CallController
import com.mzs.app.data.media.CallUiState
import com.mzs.app.data.media.PipStateHolder
import com.mzs.app.domain.model.CallType
import dagger.hilt.android.lifecycle.HiltViewModel
import io.livekit.android.room.Room
import io.livekit.android.room.participant.LocalParticipant
import io.livekit.android.room.participant.RemoteParticipant
import javax.inject.Inject
import kotlinx.coroutines.flow.StateFlow

@HiltViewModel
class CallViewModel @Inject constructor(
    private val callController: CallController,
    private val pipStateHolder: PipStateHolder,
) : ViewModel() {

    val callState: StateFlow<CallUiState> = callController.state
    val isInPipMode: StateFlow<Boolean> = pipStateHolder.isInPipMode
    val room: StateFlow<Room?> = callController.liveKitRoom
    val localParticipant: StateFlow<LocalParticipant?> = callController.localParticipant
    val remoteParticipant: StateFlow<RemoteParticipant?> = callController.remoteParticipant

    init {
        callController.ensureInitialized()
    }

    fun startOutgoingCall(type: CallType) = callController.startOutgoingCall(type)
    fun acceptIncomingCall() = callController.acceptIncomingCall()
    fun declineIncomingCall() = callController.declineIncomingCall()
    fun endCall() = callController.endCall()
    fun toggleMicMute() = callController.toggleMicMute()
    fun toggleCamera() = callController.toggleCamera()
    fun flipCamera() = callController.flipCamera()
    fun toggleSpeaker() = callController.toggleSpeaker()
    fun togglePartnerCamSize() = callController.togglePartnerCamSize()
    fun setPartnerCamHiddenInMovie(hidden: Boolean) = callController.setPartnerCamHiddenInMovie(hidden)
    fun clearError() = callController.clearError()
}

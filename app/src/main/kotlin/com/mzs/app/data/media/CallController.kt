package com.mzs.app.data.media

import android.content.Context
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import android.util.Log
import com.mzs.app.di.ApplicationScope
import com.mzs.app.domain.model.CallPhase
import com.mzs.app.domain.model.CallQualityLevel
import com.mzs.app.domain.model.CallSession
import com.mzs.app.domain.model.CallStatus
import com.mzs.app.domain.model.CallType
import com.mzs.app.domain.model.PartnerCamSize
import com.mzs.app.domain.repository.CallRepository
import com.mzs.app.domain.repository.RoomRepository
import com.mzs.app.domain.util.CallTimerFormatter
import dagger.hilt.android.qualifiers.ApplicationContext
import io.livekit.android.LiveKit
import io.livekit.android.events.RoomEvent
import io.livekit.android.events.collect
import io.livekit.android.room.Room
import io.livekit.android.room.participant.ConnectionQuality
import io.livekit.android.room.participant.LocalParticipant
import io.livekit.android.room.participant.RemoteParticipant
import io.livekit.android.room.track.LocalVideoTrack
import io.livekit.android.room.track.Track
import io.livekit.android.room.track.VideoTrack
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class CallUiState(
    val phase: CallPhase = CallPhase.IDLE,
    val callType: CallType = CallType.VIDEO,
    val session: CallSession? = null,
    val roomId: String = "",
    val currentUserId: String = "",
    val partnerId: String = "",
    val partnerName: String = "Partner",
    val partnerAvatarUrl: String? = null,
    val isPartnerOnline: Boolean = false,
    val isMicMuted: Boolean = false,
    val isCameraEnabled: Boolean = true,
    val isSpeakerOn: Boolean = true,
    val isFrontCamera: Boolean = true,
    val isPartnerJoined: Boolean = false,
    val isPartnerCameraOn: Boolean = false,
    val isSomeoneSpeaking: Boolean = false,
    val callDurationSeconds: Long = 0L,
    val connectionQuality: CallQualityLevel = CallQualityLevel.UNKNOWN,
    val bannerMessage: String? = null,
    val errorMessage: String? = null,
    val partnerCamSize: PartnerCamSize = PartnerCamSize.SMALL,
    val isPartnerCamHiddenInMovie: Boolean = false,
) {
    val isCallInProgress: Boolean
        get() = phase == CallPhase.OUTGOING_RINGING ||
            phase == CallPhase.CONNECTING ||
            phase == CallPhase.ACTIVE ||
            phase == CallPhase.RECONNECTING
}

/**
 * Singleton LiveKit call coordinator handling Supabase Realtime call signaling,
 * ringtone/vibration, 30s no-answer timeout, foreground call service, speaker routing,
 * and shared video track flows for both CallScreen and MoviePlayerScreen.
 */
@Singleton
class CallController @Inject constructor(
    @ApplicationContext private val context: Context,
    private val roomRepository: RoomRepository,
    private val callRepository: CallRepository,
    private val callRinger: CallRinger,
    @ApplicationScope private val appScope: CoroutineScope,
) {
    private val _state = MutableStateFlow(CallUiState())
    val state: StateFlow<CallUiState> = _state.asStateFlow()

    private val _liveKitRoom = MutableStateFlow<Room?>(null)
    val liveKitRoom: StateFlow<Room?> = _liveKitRoom.asStateFlow()

    private val _localVideoTrack = MutableStateFlow<VideoTrack?>(null)
    val localVideoTrack: StateFlow<VideoTrack?> = _localVideoTrack.asStateFlow()

    private val _remoteVideoTrack = MutableStateFlow<VideoTrack?>(null)
    val remoteVideoTrack: StateFlow<VideoTrack?> = _remoteVideoTrack.asStateFlow()

    private val _remoteParticipant = MutableStateFlow<RemoteParticipant?>(null)
    val remoteParticipant: StateFlow<RemoteParticipant?> = _remoteParticipant.asStateFlow()

    private val _localParticipant = MutableStateFlow<LocalParticipant?>(null)
    val localParticipant: StateFlow<LocalParticipant?> = _localParticipant.asStateFlow()

    private var signalingJob: Job? = null
    private var roomEventsJob: Job? = null
    private var timerJob: Job? = null
    private var ringTimeoutJob: Job? = null
    private var resetEndedJob: Job? = null

    @Volatile
    private var initializedRoomId: String? = null

    @Volatile
    private var handledSessionIds = mutableSetOf<String>()

    fun ensureInitialized(forceRefresh: Boolean = false) {
        appScope.launch {
            if (!forceRefresh && initializedRoomId != null && signalingJob?.isActive == true) {
                return@launch
            }
            roomRepository.getCurrentRoomMembership()
                .onSuccess { membership ->
                    val partner = membership?.partner ?: return@onSuccess
                    if (!membership.room.isPaired) return@onSuccess
                    val roomChanged = initializedRoomId != membership.room.id
                    initializedRoomId = membership.room.id
                    _state.update {
                        it.copy(
                            roomId = membership.room.id,
                            currentUserId = membership.currentUser.id,
                            partnerId = partner.id,
                            partnerName = partner.displayName,
                            partnerAvatarUrl = partner.avatarUrl,
                        )
                    }
                    if (roomChanged || signalingJob?.isActive != true) {
                        startSignalingObserver(membership.room.id, membership.currentUser.id)
                    }
                    // Check if partner is already ringing us right as we opened the app.
                    val open = callRepository.getOpenCallSession(membership.room.id).getOrNull()
                    if (open != null) {
                        handleSignalingSession(open, membership.currentUser.id)
                    }
                }
        }
    }

    // -----------------------------------------------------------------------
    // Outgoing / Incoming actions
    // -----------------------------------------------------------------------

    fun startOutgoingCall(type: CallType) {
        val current = _state.value
        if (current.isCallInProgress) return
        ensureInitialized()

        resetEndedJob?.cancel()
        _state.update {
            it.copy(
                phase = CallPhase.OUTGOING_RINGING,
                callType = type,
                isCameraEnabled = type == CallType.VIDEO,
                isSpeakerOn = type == CallType.VIDEO,
                isMicMuted = false,
                isPartnerJoined = false,
                isPartnerCameraOn = false,
                callDurationSeconds = 0L,
                errorMessage = null,
                bannerMessage = "Calling ${it.partnerName}...",
            )
        }

        appScope.launch {
            if (_state.value.roomId.isBlank()) {
                roomRepository.getCurrentRoomMembership().onSuccess { m ->
                    val p = m?.partner ?: return@onSuccess
                    _state.update {
                        it.copy(
                            roomId = m.room.id,
                            currentUserId = m.currentUser.id,
                            partnerId = p.id,
                            partnerName = p.displayName,
                            partnerAvatarUrl = p.avatarUrl,
                        )
                    }
                }
            }
            val snapshot = _state.value
            if (snapshot.roomId.isBlank() || snapshot.currentUserId.isBlank()) {
                finishLocally("Pair with a partner before calling.")
                return@launch
            }

            val sessionResult = callRepository.createCallSession(
                roomId = snapshot.roomId,
                startedBy = snapshot.currentUserId,
                type = type,
            )
            val session = sessionResult.getOrElse { err ->
                finishLocally(err.message ?: "Could not start call.")
                return@launch
            }
            handledSessionIds.add(session.id)
            _state.update { it.copy(session = session) }

            startRingTimeout(session)
            connectLiveKit(
                roomId = snapshot.roomId,
                type = type,
                partnerName = snapshot.partnerName,
            )
        }
    }

    fun acceptIncomingCall() {
        val session = _state.value.session ?: return
        callRinger.stopRinging()
        ringTimeoutJob?.cancel()
        resetEndedJob?.cancel()

        _state.update {
            it.copy(
                phase = CallPhase.CONNECTING,
                callType = session.type,
                isCameraEnabled = session.type == CallType.VIDEO,
                isSpeakerOn = session.type == CallType.VIDEO,
                isMicMuted = false,
                callDurationSeconds = 0L,
                errorMessage = null,
                bannerMessage = "Connecting...",
            )
        }

        appScope.launch {
            callRepository.updateCallStatus(session.id, CallStatus.ACTIVE)
            connectLiveKit(
                roomId = session.roomId,
                type = session.type,
                partnerName = _state.value.partnerName,
            )
        }
    }

    fun declineIncomingCall() {
        val session = _state.value.session
        callRinger.stopRinging()
        ringTimeoutJob?.cancel()
        if (session != null) {
            appScope.launch {
                callRepository.updateCallStatus(session.id, CallStatus.ENDED, markEndedNow = true)
            }
        }
        finishLocally("Call declined")
    }

    fun endCall() {
        val session = _state.value.session
        val wasRingingOutgoing = _state.value.phase == CallPhase.OUTGOING_RINGING
        callRinger.stopRinging()
        ringTimeoutJob?.cancel()

        if (session != null) {
            appScope.launch {
                val targetStatus = if (wasRingingOutgoing) CallStatus.MISSED else CallStatus.ENDED
                callRepository.updateCallStatus(session.id, targetStatus, markEndedNow = true)
                if (wasRingingOutgoing && _state.value.currentUserId.isNotBlank()) {
                    callRepository.insertMissedCallChatMessage(
                        roomId = session.roomId,
                        senderId = _state.value.currentUserId,
                        type = session.type,
                    )
                }
            }
        }
        finishLocally("Call ended")
    }

    // -----------------------------------------------------------------------
    // In-call controls
    // -----------------------------------------------------------------------

    fun toggleMicMute() {
        val nextMuted = !_state.value.isMicMuted
        _state.update { it.copy(isMicMuted = nextMuted) }
        appScope.launch(Dispatchers.Main.immediate) {
            runCatching { _liveKitRoom.value?.localParticipant?.setMicrophoneEnabled(!nextMuted) }
        }
    }

    fun toggleCamera() {
        val nextEnabled = !_state.value.isCameraEnabled
        _state.update { it.copy(isCameraEnabled = nextEnabled) }
        appScope.launch(Dispatchers.Main.immediate) {
            runCatching {
                _liveKitRoom.value?.localParticipant?.setCameraEnabled(nextEnabled)
                refreshTracks()
            }
        }
    }

    fun flipCamera() {
        val nextFront = !_state.value.isFrontCamera
        _state.update { it.copy(isFrontCamera = nextFront) }
        appScope.launch(Dispatchers.Main.immediate) {
            runCatching {
                val pub = _liveKitRoom.value?.localParticipant?.getTrackPublication(Track.Source.CAMERA)
                val videoTrack = pub?.track as? LocalVideoTrack
                videoTrack?.switchCamera()
            }
        }
    }

    fun toggleSpeaker() {
        val nextSpeaker = !_state.value.isSpeakerOn
        _state.update { it.copy(isSpeakerOn = nextSpeaker) }
        applySpeakerRouting(nextSpeaker)
    }

    fun togglePartnerCamSize() {
        _state.update { it.copy(partnerCamSize = it.partnerCamSize.toggle()) }
    }

    fun setPartnerCamHiddenInMovie(hidden: Boolean) {
        _state.update { it.copy(isPartnerCamHiddenInMovie = hidden) }
    }

    fun clearError() {
        _state.update { it.copy(errorMessage = null) }
    }

    // -----------------------------------------------------------------------
    // LiveKit room connection & events
    // -----------------------------------------------------------------------

    private suspend fun connectLiveKit(
        roomId: String,
        type: CallType,
        partnerName: String,
    ) {
        val tokenResult = callRepository.fetchLiveKitToken(roomId)
        val tokenData = tokenResult.getOrElse { err ->
            finishLocally(err.message ?: "Unable to fetch LiveKit token.")
            return
        }

        MzsCallService.start(
            context = context,
            partnerName = partnerName,
            isVideo = type == CallType.VIDEO,
        )

        withContext(Dispatchers.Main.immediate) {
            runCatching {
                disconnectRoomLocked()
                val room = LiveKit.create(appContext = context.applicationContext)
                _liveKitRoom.value = room
                _localParticipant.value = room.localParticipant

                observeRoomEvents(room)
                applySpeakerRouting(type == CallType.VIDEO)
                room.connect(tokenData.url, tokenData.token)

                room.localParticipant.setMicrophoneEnabled(!_state.value.isMicMuted)
                if (type == CallType.VIDEO) {
                    room.localParticipant.setCameraEnabled(_state.value.isCameraEnabled)
                }
                refreshTracks()
                if (_state.value.phase == CallPhase.CONNECTING) {
                    _state.update { it.copy(phase = CallPhase.ACTIVE, bannerMessage = null) }
                    startCallTimer()
                }
            }.onFailure { err ->
                Log.e(TAG, "LiveKit connect failed", err)
                finishLocally("Could not connect call: ${err.message ?: "Network error"}")
            }
        }
    }

    private fun observeRoomEvents(room: Room) {
        roomEventsJob?.cancel()
        roomEventsJob = appScope.launch {
            room.events.collect { event ->
                when (event) {
                    is RoomEvent.Reconnecting -> {
                        _state.update {
                            it.copy(
                                phase = CallPhase.RECONNECTING,
                                bannerMessage = "Reconnecting...",
                            )
                        }
                    }

                    is RoomEvent.Reconnected -> {
                        _state.update {
                            it.copy(
                                phase = CallPhase.ACTIVE,
                                bannerMessage = null,
                            )
                        }
                    }

                    is RoomEvent.Disconnected -> {
                        if (_state.value.isCallInProgress) {
                            finishLocally("Call disconnected")
                        }
                    }

                    is RoomEvent.ParticipantConnected -> {
                        ringTimeoutJob?.cancel()
                        _remoteParticipant.value = event.participant
                        _state.update {
                            it.copy(
                                phase = CallPhase.ACTIVE,
                                isPartnerJoined = true,
                                bannerMessage = null,
                            )
                        }
                        startCallTimer()
                        refreshTracks()
                    }

                    is RoomEvent.ParticipantDisconnected -> {
                        _remoteParticipant.value = null
                        _remoteVideoTrack.value = null
                        _state.update {
                            it.copy(
                                isPartnerJoined = false,
                                isPartnerCameraOn = false,
                                bannerMessage = "${it.partnerName} left the call",
                            )
                        }
                    }

                    is RoomEvent.TrackSubscribed,
                    is RoomEvent.TrackUnsubscribed,
                    is RoomEvent.TrackPublished,
                    is RoomEvent.TrackUnpublished,
                    is RoomEvent.TrackMuted,
                    is RoomEvent.TrackUnmuted,
                    -> {
                        refreshTracks()
                    }

                    is RoomEvent.ConnectionQualityChanged -> {
                        val mapped = when (event.quality) {
                            ConnectionQuality.EXCELLENT -> CallQualityLevel.EXCELLENT
                            ConnectionQuality.GOOD -> CallQualityLevel.GOOD
                            ConnectionQuality.POOR -> CallQualityLevel.POOR
                            ConnectionQuality.LOST -> CallQualityLevel.LOST
                            else -> CallQualityLevel.UNKNOWN
                        }
                        _state.update {
                            it.copy(
                                connectionQuality = mapped,
                                bannerMessage = if (mapped == CallQualityLevel.POOR || mapped == CallQualityLevel.LOST) {
                                    "Poor network connection"
                                } else if (it.phase == CallPhase.ACTIVE && it.bannerMessage == "Poor network connection") {
                                    null
                                } else {
                                    it.bannerMessage
                                },
                            )
                        }
                    }

                    is RoomEvent.ActiveSpeakersChanged -> {
                        val speaking = event.speakers.isNotEmpty()
                        _state.update { it.copy(isSomeoneSpeaking = speaking) }
                    }

                    else -> Unit
                }
            }
        }
    }

    private fun refreshTracks() {
        val room = _liveKitRoom.value ?: return
        val localTrack = room.localParticipant
            .getTrackPublication(Track.Source.CAMERA)
            ?.takeUnless { it.muted }
            ?.track as? VideoTrack
        _localParticipant.value = room.localParticipant
        _localVideoTrack.value = localTrack

        val remote = room.remoteParticipants.values.firstOrNull()
        _remoteParticipant.value = remote
        val remoteTrack = remote
            ?.getTrackPublication(Track.Source.CAMERA)
            ?.takeUnless { it.muted }
            ?.track as? VideoTrack
        _remoteVideoTrack.value = remoteTrack

        _state.update {
            it.copy(
                isPartnerJoined = remote != null,
                isPartnerCameraOn = remoteTrack != null,
            )
        }
    }

    // -----------------------------------------------------------------------
    // Signaling via call_sessions Realtime
    // -----------------------------------------------------------------------

    private fun startSignalingObserver(roomId: String, currentUserId: String) {
        signalingJob?.cancel()
        signalingJob = appScope.launch {
            callRepository.observeCallSessions(roomId)
                .catch { /* Keep current state */ }
                .collect { session ->
                    if (session != null) {
                        handleSignalingSession(session, currentUserId)
                    }
                }
        }
    }

    private fun handleSignalingSession(session: CallSession, currentUserId: String) {
        val state = _state.value
        val isMine = session.startedBy == currentUserId

        when (session.status) {
            CallStatus.RINGING -> {
                if (!isMine && !state.isCallInProgress && session.id !in handledSessionIds) {
                    handledSessionIds.add(session.id)
                    resetEndedJob?.cancel()
                    _state.update {
                        it.copy(
                            phase = CallPhase.INCOMING_RINGING,
                            callType = session.type,
                            session = session,
                            bannerMessage = null,
                            errorMessage = null,
                        )
                    }
                    callRinger.startRinging()
                }
            }

            CallStatus.ACTIVE -> {
                if (state.session?.id == session.id && state.phase == CallPhase.OUTGOING_RINGING) {
                    ringTimeoutJob?.cancel()
                    _state.update {
                        it.copy(
                            phase = CallPhase.ACTIVE,
                            bannerMessage = null,
                        )
                    }
                    startCallTimer()
                }
            }

            CallStatus.ENDED, CallStatus.MISSED -> {
                if (state.session?.id == session.id && state.phase != CallPhase.IDLE) {
                    callRinger.stopRinging()
                    ringTimeoutJob?.cancel()
                    val msg = if (session.status == CallStatus.MISSED) "Missed call" else "Call ended"
                    finishLocally(msg)
                }
            }
        }
    }

    private fun startRingTimeout(session: CallSession) {
        ringTimeoutJob?.cancel()
        ringTimeoutJob = appScope.launch {
            delay(CallTimerFormatter.RING_TIMEOUT_MS)
            if (_state.value.session?.id == session.id && _state.value.phase == CallPhase.OUTGOING_RINGING) {
                callRepository.updateCallStatus(session.id, CallStatus.MISSED, markEndedNow = true)
                if (_state.value.currentUserId.isNotBlank()) {
                    callRepository.insertMissedCallChatMessage(
                        roomId = session.roomId,
                        senderId = _state.value.currentUserId,
                        type = session.type,
                    )
                }
                finishLocally("No answer")
            }
        }
    }

    private fun startCallTimer() {
        if (timerJob?.isActive == true) return
        timerJob = appScope.launch {
            while (isActive) {
                delay(1_000L)
                if (_state.value.phase == CallPhase.ACTIVE || _state.value.phase == CallPhase.RECONNECTING) {
                    _state.update { it.copy(callDurationSeconds = it.callDurationSeconds + 1L) }
                }
            }
        }
    }

    private fun applySpeakerRouting(speakerOn: Boolean) {
        runCatching {
            val audio = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            audio.mode = AudioManager.MODE_IN_COMMUNICATION
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                if (speakerOn) {
                    val speaker = audio.availableCommunicationDevices
                        .firstOrNull { it.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER }
                    if (speaker != null) {
                        audio.setCommunicationDevice(speaker)
                    }
                } else {
                    audio.clearCommunicationDevice()
                }
            } else {
                @Suppress("DEPRECATION")
                audio.isSpeakerphoneOn = speakerOn
            }
        }
    }

    private fun finishLocally(reason: String) {
        callRinger.stopRinging()
        ringTimeoutJob?.cancel()
        timerJob?.cancel()
        roomEventsJob?.cancel()
        MzsCallService.stop(context)

        appScope.launch(Dispatchers.Main.immediate) {
            disconnectRoomLocked()
        }

        _state.update {
            it.copy(
                phase = CallPhase.ENDED,
                bannerMessage = reason,
                isSomeoneSpeaking = false,
                isPartnerJoined = false,
                isPartnerCameraOn = false,
                errorMessage = if (reason.startsWith("Could not") || reason.startsWith("Pair") || reason.startsWith("Unable")) {
                    reason
                } else {
                    null
                },
            )
        }

        resetEndedJob?.cancel()
        resetEndedJob = appScope.launch {
            delay(1_200L)
            if (_state.value.phase == CallPhase.ENDED) {
                _state.update {
                    CallUiState(
                        roomId = it.roomId,
                        currentUserId = it.currentUserId,
                        partnerId = it.partnerId,
                        partnerName = it.partnerName,
                        partnerAvatarUrl = it.partnerAvatarUrl,
                        isPartnerOnline = it.isPartnerOnline,
                        partnerCamSize = it.partnerCamSize,
                    )
                }
            }
        }
    }

    private fun disconnectRoomLocked() {
        val room = _liveKitRoom.value
        _liveKitRoom.value = null
        _localVideoTrack.value = null
        _remoteVideoTrack.value = null
        _remoteParticipant.value = null
        _localParticipant.value = null
        if (room != null) {
            runCatching { room.disconnect() }
            runCatching { room.release() }
        }
        runCatching {
            val audio = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                audio.clearCommunicationDevice()
            }
            audio.mode = AudioManager.MODE_NORMAL
        }
    }

    private companion object {
        const val TAG = "CallController"
    }
}

package com.mzs.app.ui.screens.chat

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mzs.app.data.media.VoicePlaybackState
import com.mzs.app.data.media.VoicePlayerManager
import com.mzs.app.data.media.VoiceRecorder
import com.mzs.app.domain.model.ChatMessage
import com.mzs.app.domain.model.ChatRealtimeEvent
import com.mzs.app.domain.model.MessageDeliveryStatus
import com.mzs.app.domain.model.MessageReaction
import com.mzs.app.domain.model.MessageType
import com.mzs.app.domain.repository.ChatRepository
import com.mzs.app.domain.repository.RoomRepository
import com.mzs.app.domain.util.TimeFormatUtils
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Instant
import java.util.UUID
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

@HiltViewModel
class ChatViewModel @Inject constructor(
    private val roomRepository: RoomRepository,
    private val chatRepository: ChatRepository,
    private val voiceRecorder: VoiceRecorder,
    private val voicePlayerManager: VoicePlayerManager,
) : ViewModel() {

    private val _uiState = MutableStateFlow(ChatUiState())
    val uiState: StateFlow<ChatUiState> = _uiState.asStateFlow()

    val playbackState: StateFlow<VoicePlaybackState> = voicePlayerManager.state

    private var chatEventsJob: Job? = null
    private var presenceJob: Job? = null
    private var typingStopJob: Job? = null
    private var partnerTypingTimeoutJob: Job? = null
    private var recordingTimerJob: Job? = null
    private var isCurrentlyBroadcastingTyping = false

    init {
        loadChat()
    }

    fun loadChat() {
        chatEventsJob?.cancel()
        presenceJob?.cancel()
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null, isOffline = false) }
            roomRepository.getCurrentRoomMembership()
                .onSuccess { membership ->
                    val partner = membership?.partner
                    if (membership == null || !membership.room.isPaired || partner == null) {
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                errorMessage = "Pair with a partner to start chatting.",
                            )
                        }
                        return@onSuccess
                    }

                    val roomId = membership.room.id
                    val userId = membership.currentUser.id

                    _uiState.update {
                        it.copy(
                            roomId = roomId,
                            currentUserId = userId,
                            partnerId = partner.id,
                            partnerName = partner.displayName,
                            partnerAvatarUrl = partner.avatarUrl,
                            partnerLastSeenLabel = TimeFormatUtils.formatLastSeen(partner.lastSeen),
                        )
                    }

                    chatRepository.getMessages(roomId = roomId, limit = PAGE_SIZE)
                        .onSuccess { initialMessages ->
                            _uiState.update {
                                it.copy(
                                    isLoading = false,
                                    messages = initialMessages,
                                    hasMoreMessages = initialMessages.size >= PAGE_SIZE,
                                    errorMessage = null,
                                )
                            }
                            chatRepository.markMessagesRead(roomId, userId)
                        }
                        .onFailure { err ->
                            _uiState.update {
                                it.copy(
                                    isLoading = false,
                                    isOffline = true,
                                    errorMessage = err.message ?: "Unable to load messages.",
                                )
                            }
                        }

                    startRealtime(roomId, userId)
                    startPresence(roomId, userId, partner.id)
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            isOffline = true,
                            errorMessage = err.message ?: "Unable to connect to your room.",
                        )
                    }
                }
        }
    }

    fun loadOlderMessages() {
        val state = _uiState.value
        if (state.isLoading || state.isLoadingOlder || !state.hasMoreMessages || state.roomId.isBlank()) {
            return
        }
        val oldest = state.messages.lastOrNull { !it.id.startsWith(TEMP_ID_PREFIX) } ?: return

        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingOlder = true) }
            chatRepository.getMessages(
                roomId = state.roomId,
                limit = PAGE_SIZE,
                beforeCreatedAt = oldest.createdAt,
            )
                .onSuccess { older ->
                    _uiState.update { current ->
                        val existingIds = current.messages.map { it.id }.toSet()
                        val uniqueOlder = older.filterNot { it.id in existingIds }
                        current.copy(
                            isLoadingOlder = false,
                            messages = current.messages + uniqueOlder,
                            hasMoreMessages = older.size >= PAGE_SIZE,
                        )
                    }
                }
                .onFailure {
                    _uiState.update { it.copy(isLoadingOlder = false, isOffline = true) }
                }
        }
    }

    fun onMessageInputChange(text: String) {
        _uiState.update { it.copy(messageInput = text, bannerMessage = null) }
        val state = _uiState.value
        if (state.roomId.isBlank() || state.currentUserId.isBlank()) return

        if (text.isNotBlank()) {
            if (!isCurrentlyBroadcastingTyping) {
                isCurrentlyBroadcastingTyping = true
                viewModelScope.launch {
                    chatRepository.sendTypingIndicator(state.roomId, state.currentUserId, true)
                }
            }
            typingStopJob?.cancel()
            typingStopJob = viewModelScope.launch {
                delay(TYPING_DEBOUNCE_MS)
                stopTypingBroadcast()
            }
        } else {
            stopTypingBroadcast()
        }
    }

    fun sendQuickHello() {
        val state = _uiState.value
        if (state.roomId.isBlank() || state.currentUserId.isBlank()) return
        sendTextInternal("Hi ${state.partnerName}! 💜")
    }

    fun onSendTextClick() {
        val text = _uiState.value.messageInput.trim()
        if (text.isEmpty()) return
        _uiState.update { it.copy(messageInput = "") }
        stopTypingBroadcast()
        sendTextInternal(text)
    }

    private fun sendTextInternal(text: String) {
        val state = _uiState.value
        if (state.roomId.isBlank() || state.currentUserId.isBlank()) return

        val replyId = state.replyingTo?.id?.takeUnless { it.startsWith(TEMP_ID_PREFIX) }
        val tempId = "$TEMP_ID_PREFIX${UUID.randomUUID()}"
        val optimistic = ChatMessage(
            id = tempId,
            roomId = state.roomId,
            senderId = state.currentUserId,
            type = MessageType.TEXT,
            content = text,
            replyToId = replyId,
            createdAt = Instant.now().toString(),
            deliveryStatus = MessageDeliveryStatus.SENDING,
        )

        _uiState.update {
            it.copy(
                messages = listOf(optimistic) + it.messages,
                replyingTo = null,
                bannerMessage = null,
            )
        }

        viewModelScope.launch {
            chatRepository.sendTextMessage(
                roomId = state.roomId,
                senderId = state.currentUserId,
                content = text,
                replyToId = replyId,
            )
                .onSuccess { saved ->
                    replaceOptimisticMessage(tempId, saved)
                    _uiState.update { it.copy(isOffline = false) }
                }
                .onFailure { err ->
                    markMessageFailed(tempId, err.message ?: "Message failed to send.")
                }
        }
    }

    fun sendImageBytes(bytes: ByteArray) {
        val state = _uiState.value
        if (state.roomId.isBlank() || state.currentUserId.isBlank()) return

        val replyId = state.replyingTo?.id?.takeUnless { it.startsWith(TEMP_ID_PREFIX) }
        val tempId = "$TEMP_ID_PREFIX${UUID.randomUUID()}"
        val optimistic = ChatMessage(
            id = tempId,
            roomId = state.roomId,
            senderId = state.currentUserId,
            type = MessageType.IMAGE,
            content = "",
            replyToId = replyId,
            createdAt = Instant.now().toString(),
            deliveryStatus = MessageDeliveryStatus.SENDING,
            localBytes = bytes,
        )

        _uiState.update {
            it.copy(
                messages = listOf(optimistic) + it.messages,
                replyingTo = null,
                bannerMessage = null,
            )
        }

        viewModelScope.launch {
            chatRepository.sendImageMessage(
                roomId = state.roomId,
                senderId = state.currentUserId,
                bytes = bytes,
                replyToId = replyId,
            )
                .onSuccess { saved ->
                    replaceOptimisticMessage(tempId, saved)
                    _uiState.update { it.copy(isOffline = false) }
                }
                .onFailure { err ->
                    markMessageFailed(tempId, err.message ?: "Photo failed to send.")
                }
        }
    }

    fun onStartVoiceRecording() {
        if (_uiState.value.isRecordingVoice || _uiState.value.recordedVoicePreview != null) return
        voiceRecorder.startRecording()
            .onSuccess {
                _uiState.update {
                    it.copy(
                        isRecordingVoice = true,
                        recordingSeconds = 0,
                        bannerMessage = null,
                    )
                }
                recordingTimerJob?.cancel()
                recordingTimerJob = viewModelScope.launch {
                    while (isActive) {
                        delay(1000L)
                        _uiState.update { it.copy(recordingSeconds = it.recordingSeconds + 1) }
                    }
                }
            }
            .onFailure { err ->
                _uiState.update {
                    it.copy(bannerMessage = err.message ?: "Microphone unavailable.")
                }
            }
    }

    fun onStopVoiceRecording() {
        recordingTimerJob?.cancel()
        if (!_uiState.value.isRecordingVoice) return
        val note = voiceRecorder.stopRecording()
        if (note == null) {
            _uiState.update {
                it.copy(
                    isRecordingVoice = false,
                    recordingSeconds = 0,
                    bannerMessage = "Hold longer to record a voice note.",
                )
            }
        } else {
            _uiState.update {
                it.copy(
                    isRecordingVoice = false,
                    recordingSeconds = 0,
                    recordedVoicePreview = note,
                )
            }
        }
    }

    fun onCancelVoicePreview() {
        voicePlayerManager.stop()
        val preview = _uiState.value.recordedVoicePreview
        preview?.file?.delete()
        _uiState.update { it.copy(recordedVoicePreview = null) }
    }

    fun onTogglePreviewPlayback() {
        val preview = _uiState.value.recordedVoicePreview ?: return
        voicePlayerManager.togglePlay(
            id = PREVIEW_AUDIO_ID,
            uriString = Uri.fromFile(preview.file).toString(),
        )
    }

    fun onSendVoicePreview() {
        val state = _uiState.value
        val preview = state.recordedVoicePreview ?: return
        if (state.roomId.isBlank() || state.currentUserId.isBlank()) return

        voicePlayerManager.stop()
        val bytes = runCatching { preview.file.readBytes() }.getOrNull()
        val durationSeconds = preview.durationSeconds
        preview.file.delete()
        _uiState.update { it.copy(recordedVoicePreview = null) }

        if (bytes == null || bytes.isEmpty()) {
            _uiState.update { it.copy(bannerMessage = "Could not read recorded audio.") }
            return
        }

        val replyId = state.replyingTo?.id?.takeUnless { it.startsWith(TEMP_ID_PREFIX) }
        val tempId = "$TEMP_ID_PREFIX${UUID.randomUUID()}"
        val optimistic = ChatMessage(
            id = tempId,
            roomId = state.roomId,
            senderId = state.currentUserId,
            type = MessageType.VOICE,
            content = durationSeconds.toString(),
            replyToId = replyId,
            createdAt = Instant.now().toString(),
            deliveryStatus = MessageDeliveryStatus.SENDING,
            localBytes = bytes,
            voiceDurationSeconds = durationSeconds,
        )

        _uiState.update {
            it.copy(
                messages = listOf(optimistic) + it.messages,
                replyingTo = null,
                bannerMessage = null,
            )
        }

        viewModelScope.launch {
            chatRepository.sendVoiceMessage(
                roomId = state.roomId,
                senderId = state.currentUserId,
                bytes = bytes,
                durationSeconds = durationSeconds,
                replyToId = replyId,
            )
                .onSuccess { saved ->
                    replaceOptimisticMessage(tempId, saved)
                    _uiState.update { it.copy(isOffline = false) }
                }
                .onFailure { err ->
                    markMessageFailed(tempId, err.message ?: "Voice note failed to send.")
                }
        }
    }

    fun onToggleVoiceMessagePlayback(message: ChatMessage) {
        val url = message.mediaUrl ?: return
        voicePlayerManager.togglePlay(id = message.id, uriString = url)
    }

    fun retryMessage(message: ChatMessage) {
        if (message.deliveryStatus != MessageDeliveryStatus.FAILED) return
        _uiState.update { state ->
            state.copy(
                messages = state.messages.map {
                    if (it.id == message.id) it.copy(deliveryStatus = MessageDeliveryStatus.SENDING) else it
                },
                bannerMessage = null,
            )
        }

        viewModelScope.launch {
            val result = when (message.type) {
                MessageType.TEXT -> chatRepository.sendTextMessage(
                    roomId = message.roomId,
                    senderId = message.senderId,
                    content = message.content,
                    replyToId = message.replyToId,
                )
                MessageType.IMAGE -> {
                    val bytes = message.localBytes
                    if (bytes == null) {
                        Result.failure(IllegalStateException("Image data expired. Pick again."))
                    } else {
                        chatRepository.sendImageMessage(
                            roomId = message.roomId,
                            senderId = message.senderId,
                            bytes = bytes,
                            replyToId = message.replyToId,
                        )
                    }
                }
                MessageType.VOICE -> {
                    val bytes = message.localBytes
                    if (bytes == null) {
                        Result.failure(IllegalStateException("Audio data expired. Record again."))
                    } else {
                        chatRepository.sendVoiceMessage(
                            roomId = message.roomId,
                            senderId = message.senderId,
                            bytes = bytes,
                            durationSeconds = message.voiceDurationSeconds ?: 1,
                            replyToId = message.replyToId,
                        )
                    }
                }
            }

            result
                .onSuccess { saved ->
                    replaceOptimisticMessage(message.id, saved)
                    _uiState.update { it.copy(isOffline = false) }
                }
                .onFailure { err ->
                    markMessageFailed(message.id, err.message ?: "Retry failed.")
                }
        }
    }

    fun onStartReply(message: ChatMessage) {
        _uiState.update {
            it.copy(
                replyingTo = message,
                selectedMessageForActions = null,
            )
        }
    }

    fun onCancelReply() {
        _uiState.update { it.copy(replyingTo = null) }
    }

    fun onSelectMessageForActions(message: ChatMessage?) {
        _uiState.update { it.copy(selectedMessageForActions = message) }
    }

    fun onViewImage(url: String?) {
        _uiState.update { it.copy(viewingImageUrl = url) }
    }

    fun onToggleReaction(message: ChatMessage, emoji: String) {
        val userId = _uiState.value.currentUserId
        if (userId.isBlank() || message.id.startsWith(TEMP_ID_PREFIX)) return

        val existing = message.reactions.firstOrNull { it.userId == userId && it.emoji == emoji }
        val currentlyReacted = existing != null

        _uiState.update { state ->
            state.copy(
                selectedMessageForActions = null,
                messages = state.messages.map { item ->
                    if (item.id != message.id) return@map item
                    val updatedReactions = if (currentlyReacted) {
                        item.reactions.filterNot { it.userId == userId && it.emoji == emoji }
                    } else {
                        item.reactions + MessageReaction(
                            id = "opt_${UUID.randomUUID()}",
                            messageId = item.id,
                            userId = userId,
                            emoji = emoji,
                        )
                    }
                    item.copy(reactions = updatedReactions)
                },
            )
        }

        viewModelScope.launch {
            chatRepository.toggleReaction(
                messageId = message.id,
                userId = userId,
                emoji = emoji,
                currentlyReacted = currentlyReacted,
            ).onFailure { err ->
                // Revert optimistic change on failure
                _uiState.update { state ->
                    state.copy(
                        bannerMessage = err.message ?: "Could not update reaction.",
                        messages = state.messages.map { item ->
                            if (item.id != message.id) return@map item
                            item.copy(reactions = message.reactions)
                        },
                    )
                }
            }
        }
    }

    fun onDeleteMessage(message: ChatMessage) {
        _uiState.update { it.copy(selectedMessageForActions = null) }
        if (message.senderId != _uiState.value.currentUserId) return

        // Remove local unsent/failed messages immediately without a network call.
        if (message.id.startsWith(TEMP_ID_PREFIX)) {
            _uiState.update { state ->
                state.copy(messages = state.messages.filterNot { it.id == message.id })
            }
            return
        }

        val previousList = _uiState.value.messages
        _uiState.update { state ->
            state.copy(messages = state.messages.filterNot { it.id == message.id })
        }

        viewModelScope.launch {
            chatRepository.deleteMessage(message.id)
                .onFailure { err ->
                    _uiState.update { state ->
                        state.copy(
                            messages = previousList,
                            bannerMessage = err.message ?: "Could not delete message.",
                        )
                    }
                }
        }
    }

    fun dismissBanner() {
        _uiState.update { it.copy(bannerMessage = null) }
    }

    fun markVisibleAsRead() {
        val state = _uiState.value
        if (state.roomId.isBlank() || state.currentUserId.isBlank()) return
        viewModelScope.launch {
            chatRepository.markMessagesRead(state.roomId, state.currentUserId)
        }
    }

    private fun startRealtime(roomId: String, currentUserId: String) {
        chatEventsJob?.cancel()
        chatEventsJob = viewModelScope.launch {
            chatRepository.observeChatEvents(roomId, currentUserId)
                .catch {
                    _uiState.update { it.copy(isOffline = true) }
                }
                .collect { event ->
                    _uiState.update { it.copy(isOffline = false) }
                    when (event) {
                        is ChatRealtimeEvent.MessageUpserted -> {
                            val incoming = event.message
                            _uiState.update { state ->
                                val idx = state.messages.indexOfFirst { it.id == incoming.id }
                                val updatedList = if (idx >= 0) {
                                    state.messages.toMutableList().apply {
                                        val existing = this[idx]
                                        this[idx] = incoming.copy(
                                            reactions = existing.reactions,
                                            mediaUrl = incoming.mediaUrl ?: existing.mediaUrl,
                                        )
                                    }
                                } else {
                                    (listOf(incoming) + state.messages)
                                        .sortedByDescending { it.createdAt }
                                }
                                state.copy(messages = updatedList)
                            }
                            if (incoming.senderId != currentUserId && incoming.readAt == null) {
                                chatRepository.markMessagesRead(roomId, currentUserId)
                            }
                        }

                        is ChatRealtimeEvent.MessageDeleted -> {
                            _uiState.update { state ->
                                state.copy(
                                    messages = state.messages.filterNot { it.id == event.messageId },
                                    replyingTo = state.replyingTo?.takeUnless { it.id == event.messageId },
                                )
                            }
                        }

                        is ChatRealtimeEvent.ReactionInserted -> {
                            val rx = event.reaction
                            _uiState.update { state ->
                                state.copy(
                                    messages = state.messages.map { msg ->
                                        if (msg.id != rx.messageId) return@map msg
                                        val cleaned = msg.reactions.filterNot {
                                            it.id == rx.id ||
                                                (it.id.startsWith("opt_") && it.userId == rx.userId && it.emoji == rx.emoji)
                                        }
                                        msg.copy(reactions = cleaned + rx)
                                    },
                                )
                            }
                        }

                        is ChatRealtimeEvent.ReactionDeleted -> {
                            _uiState.update { state ->
                                state.copy(
                                    messages = state.messages.map { msg ->
                                        if (event.messageId != null && msg.id != event.messageId) {
                                            msg
                                        } else {
                                            msg.copy(
                                                reactions = msg.reactions.filterNot { it.id == event.reactionId },
                                            )
                                        }
                                    },
                                )
                            }
                        }

                        is ChatRealtimeEvent.TypingChanged -> {
                            partnerTypingTimeoutJob?.cancel()
                            _uiState.update { it.copy(isPartnerTyping = event.isTyping) }
                            if (event.isTyping) {
                                partnerTypingTimeoutJob = viewModelScope.launch {
                                    delay(PARTNER_TYPING_TIMEOUT_MS)
                                    _uiState.update { it.copy(isPartnerTyping = false) }
                                }
                            }
                        }
                    }
                }
        }
    }

    private fun startPresence(roomId: String, currentUserId: String, partnerId: String) {
        presenceJob?.cancel()
        presenceJob = viewModelScope.launch {
            roomRepository.observePartnerPresence(roomId, currentUserId, partnerId)
                .catch { _uiState.update { state -> state.copy(isPartnerOnline = false) } }
                .collect { online ->
                    _uiState.update { it.copy(isPartnerOnline = online) }
                }
        }
    }

    private fun replaceOptimisticMessage(tempId: String, saved: ChatMessage) {
        _uiState.update { state ->
            val withoutTemp = state.messages.filterNot { it.id == tempId }
            val existingIdx = withoutTemp.indexOfFirst { it.id == saved.id }
            val merged = if (existingIdx >= 0) {
                withoutTemp.toMutableList().apply {
                    val existing = this[existingIdx]
                    this[existingIdx] = saved.copy(
                        reactions = existing.reactions,
                        readAt = existing.readAt ?: saved.readAt,
                        deliveryStatus = if (existing.readAt != null) {
                            MessageDeliveryStatus.READ
                        } else {
                            saved.deliveryStatus
                        },
                    )
                }
            } else {
                listOf(saved) + withoutTemp
            }
            state.copy(messages = merged.sortedByDescending { it.createdAt })
        }
    }

    private fun markMessageFailed(tempId: String, error: String) {
        _uiState.update { state ->
            state.copy(
                bannerMessage = error,
                messages = state.messages.map {
                    if (it.id == tempId) it.copy(deliveryStatus = MessageDeliveryStatus.FAILED) else it
                },
            )
        }
    }

    private fun stopTypingBroadcast() {
        typingStopJob?.cancel()
        if (!isCurrentlyBroadcastingTyping) return
        isCurrentlyBroadcastingTyping = false
        val state = _uiState.value
        if (state.roomId.isBlank() || state.currentUserId.isBlank()) return
        viewModelScope.launch {
            chatRepository.sendTypingIndicator(state.roomId, state.currentUserId, false)
        }
    }

    override fun onCleared() {
        stopTypingBroadcast()
        chatEventsJob?.cancel()
        presenceJob?.cancel()
        recordingTimerJob?.cancel()
        partnerTypingTimeoutJob?.cancel()
        voiceRecorder.cancelRecording()
        voicePlayerManager.stop()
        super.onCleared()
    }

    companion object {
        const val PAGE_SIZE = 30
        const val PREVIEW_AUDIO_ID = "__voice_preview__"
        private const val TEMP_ID_PREFIX = "temp_"
        private const val TYPING_DEBOUNCE_MS = 2500L
        private const val PARTNER_TYPING_TIMEOUT_MS = 4500L
        val QUICK_EMOJIS = listOf("❤️", "💜", "😂", "😮", "😢", "👍")
    }
}

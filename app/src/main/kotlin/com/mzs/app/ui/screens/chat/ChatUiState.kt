package com.mzs.app.ui.screens.chat

import com.mzs.app.data.media.RecordedVoiceNote
import com.mzs.app.domain.model.ChatMessage

data class ChatUiState(
    val isLoading: Boolean = true,
    val isOffline: Boolean = false,
    val errorMessage: String? = null,
    val bannerMessage: String? = null,
    val roomId: String = "",
    val currentUserId: String = "",
    val partnerId: String = "",
    val partnerName: String = "Partner",
    val partnerAvatarUrl: String? = null,
    val isPartnerOnline: Boolean = false,
    val partnerLastSeenLabel: String = "Offline",
    val isPartnerTyping: Boolean = false,
    /** Stored newest-first to match LazyColumn(reverseLayout = true). */
    val messages: List<ChatMessage> = emptyList(),
    val isLoadingOlder: Boolean = false,
    val hasMoreMessages: Boolean = true,
    val messageInput: String = "",
    val replyingTo: ChatMessage? = null,
    val selectedMessageForActions: ChatMessage? = null,
    val viewingImageUrl: String? = null,
    val isRecordingVoice: Boolean = false,
    val recordingSeconds: Int = 0,
    val recordedVoicePreview: RecordedVoiceNote? = null,
)

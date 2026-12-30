package com.mzs.app.domain.model

enum class MessageType(val wireValue: String) {
    TEXT("text"),
    IMAGE("image"),
    VOICE("voice");

    companion object {
        fun fromWire(raw: String?): MessageType = when (raw?.lowercase()) {
            "image" -> IMAGE
            "voice" -> VOICE
            else -> TEXT
        }
    }
}

enum class MessageDeliveryStatus {
    SENDING,
    SENT,
    DELIVERED,
    READ,
    FAILED,
}

data class MessageReaction(
    val id: String,
    val messageId: String,
    val userId: String,
    val emoji: String,
)

data class ChatMessage(
    val id: String,
    val roomId: String,
    val senderId: String,
    val type: MessageType,
    val content: String = "",
    val mediaPath: String? = null,
    val mediaUrl: String? = null,
    val replyToId: String? = null,
    val createdAt: String,
    val readAt: String? = null,
    val reactions: List<MessageReaction> = emptyList(),
    val deliveryStatus: MessageDeliveryStatus = MessageDeliveryStatus.SENT,
    val localBytes: ByteArray? = null,
    val voiceDurationSeconds: Int? = null,
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is ChatMessage) return false
        return id == other.id &&
            roomId == other.roomId &&
            senderId == other.senderId &&
            type == other.type &&
            content == other.content &&
            mediaPath == other.mediaPath &&
            mediaUrl == other.mediaUrl &&
            replyToId == other.replyToId &&
            createdAt == other.createdAt &&
            readAt == other.readAt &&
            reactions == other.reactions &&
            deliveryStatus == other.deliveryStatus &&
            voiceDurationSeconds == other.voiceDurationSeconds
    }

    override fun hashCode(): Int {
        var result = id.hashCode()
        result = 31 * result + roomId.hashCode()
        result = 31 * result + senderId.hashCode()
        result = 31 * result + type.hashCode()
        result = 31 * result + content.hashCode()
        result = 31 * result + (mediaPath?.hashCode() ?: 0)
        result = 31 * result + (mediaUrl?.hashCode() ?: 0)
        result = 31 * result + (replyToId?.hashCode() ?: 0)
        result = 31 * result + createdAt.hashCode()
        result = 31 * result + (readAt?.hashCode() ?: 0)
        result = 31 * result + reactions.hashCode()
        result = 31 * result + deliveryStatus.hashCode()
        result = 31 * result + (voiceDurationSeconds ?: 0)
        return result
    }
}

data class ChatSummary(
    val lastMessagePreview: String? = null,
    val lastMessageSenderId: String? = null,
    val lastMessageTimeIso: String? = null,
    val unreadCount: Int = 0,
)

sealed interface ChatRealtimeEvent {
    data class MessageUpserted(val message: ChatMessage) : ChatRealtimeEvent
    data class MessageDeleted(val messageId: String) : ChatRealtimeEvent
    data class ReactionInserted(val reaction: MessageReaction) : ChatRealtimeEvent
    data class ReactionDeleted(val reactionId: String, val messageId: String?) : ChatRealtimeEvent
    data class TypingChanged(val userId: String, val isTyping: Boolean) : ChatRealtimeEvent
}

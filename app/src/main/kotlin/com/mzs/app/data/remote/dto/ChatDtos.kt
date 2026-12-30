package com.mzs.app.data.remote.dto

import com.mzs.app.domain.model.ChatMessage
import com.mzs.app.domain.model.MessageDeliveryStatus
import com.mzs.app.domain.model.MessageReaction
import com.mzs.app.domain.model.MessageType
import com.mzs.app.domain.util.ChatTimeFormatter
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class MessageDto(
    val id: String,
    @SerialName("room_id")
    val roomId: String,
    @SerialName("sender_id")
    val senderId: String,
    val type: String = "text",
    val content: String = "",
    @SerialName("media_url")
    val mediaUrl: String? = null,
    @SerialName("reply_to")
    val replyTo: String? = null,
    @SerialName("created_at")
    val createdAt: String = "",
    @SerialName("read_at")
    val readAt: String? = null,
) {
    fun toDomain(
        resolvedMediaUrl: String? = null,
        reactions: List<MessageReaction> = emptyList(),
    ): ChatMessage {
        val msgType = MessageType.fromWire(type)
        val status = if (!readAt.isNullOrBlank()) {
            MessageDeliveryStatus.READ
        } else {
            MessageDeliveryStatus.SENT
        }
        return ChatMessage(
            id = id,
            roomId = roomId,
            senderId = senderId,
            type = msgType,
            content = content,
            mediaPath = mediaUrl,
            mediaUrl = resolvedMediaUrl ?: mediaUrl?.takeIf { it.startsWith("http") },
            replyToId = replyTo,
            createdAt = createdAt,
            readAt = readAt,
            reactions = reactions,
            deliveryStatus = status,
            voiceDurationSeconds = if (msgType == MessageType.VOICE) {
                ChatTimeFormatter.parseVoiceDurationSeconds(content)
            } else {
                null
            },
        )
    }
}

@Serializable
data class MessageReactionDto(
    val id: String,
    @SerialName("message_id")
    val messageId: String,
    @SerialName("user_id")
    val userId: String,
    val emoji: String,
) {
    fun toDomain(): MessageReaction = MessageReaction(
        id = id,
        messageId = messageId,
        userId = userId,
        emoji = emoji,
    )
}

@Serializable
data class TypingBroadcastDto(
    @SerialName("user_id")
    val userId: String,
    @SerialName("is_typing")
    val isTyping: Boolean,
)

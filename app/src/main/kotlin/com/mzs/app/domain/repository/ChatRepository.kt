package com.mzs.app.domain.repository

import com.mzs.app.domain.model.ChatMessage
import com.mzs.app.domain.model.ChatRealtimeEvent
import com.mzs.app.domain.model.ChatSummary
import kotlinx.coroutines.flow.Flow

interface ChatRepository {
    suspend fun getMessages(
        roomId: String,
        limit: Int = 30,
        beforeCreatedAt: String? = null,
    ): Result<List<ChatMessage>>

    suspend fun sendTextMessage(
        roomId: String,
        senderId: String,
        content: String,
        replyToId: String?,
    ): Result<ChatMessage>

    suspend fun sendImageMessage(
        roomId: String,
        senderId: String,
        bytes: ByteArray,
        replyToId: String?,
    ): Result<ChatMessage>

    suspend fun sendVoiceMessage(
        roomId: String,
        senderId: String,
        bytes: ByteArray,
        durationSeconds: Int,
        replyToId: String?,
    ): Result<ChatMessage>

    suspend fun markMessagesRead(
        roomId: String,
        currentUserId: String,
    ): Result<Unit>

    suspend fun toggleReaction(
        messageId: String,
        userId: String,
        emoji: String,
        currentlyReacted: Boolean,
    ): Result<Unit>

    suspend fun deleteMessage(messageId: String): Result<Unit>

    suspend fun getChatSummary(
        roomId: String,
        currentUserId: String,
    ): Result<ChatSummary>

    suspend fun resolveMediaUrl(pathOrUrl: String): String?

    fun observeChatEvents(
        roomId: String,
        currentUserId: String,
    ): Flow<ChatRealtimeEvent>

    suspend fun sendTypingIndicator(
        roomId: String,
        userId: String,
        isTyping: Boolean,
    )
}

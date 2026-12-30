package com.mzs.app.data.repository

import android.util.Log
import com.mzs.app.data.remote.SupabaseConfig
import com.mzs.app.data.remote.SupabaseErrorMapper
import com.mzs.app.data.remote.dto.MessageDto
import com.mzs.app.data.remote.dto.MessageReactionDto
import com.mzs.app.data.remote.dto.TypingBroadcastDto
import com.mzs.app.data.remote.runSuspendCatching
import com.mzs.app.domain.model.ChatMessage
import com.mzs.app.domain.model.ChatRealtimeEvent
import com.mzs.app.domain.model.ChatSummary
import com.mzs.app.domain.model.MessageReaction
import com.mzs.app.domain.model.MessageType
import com.mzs.app.domain.repository.ChatRepository
import com.mzs.app.domain.util.ChatTimeFormatter
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Count
import io.github.jan.supabase.postgrest.query.Order
import io.github.jan.supabase.postgrest.query.filter.FilterOperation
import io.github.jan.supabase.postgrest.query.filter.FilterOperator
import io.github.jan.supabase.realtime.PostgresAction
import io.github.jan.supabase.realtime.RealtimeChannel
import io.github.jan.supabase.realtime.broadcast
import io.github.jan.supabase.realtime.broadcastFlow
import io.github.jan.supabase.realtime.channel
import io.github.jan.supabase.realtime.decodeOldRecord
import io.github.jan.supabase.realtime.decodeRecord
import io.github.jan.supabase.realtime.postgresChangeFlow
import io.github.jan.supabase.realtime.realtime
import io.github.jan.supabase.storage.storage
import io.ktor.http.ContentType
import java.time.Instant
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Provider
import javax.inject.Singleton
import kotlin.time.Duration.Companion.hours
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

@Singleton
class ChatRepositoryImpl @Inject constructor(
    private val supabaseConfig: SupabaseConfig,
    private val supabaseClientProvider: Provider<SupabaseClient>,
) : ChatRepository {

    private data class CachedUrl(val url: String, val expiresAtMs: Long)

    private val signedUrlCache = ConcurrentHashMap<String, CachedUrl>()

    @Volatile
    private var activeChannel: RealtimeChannel? = null

    @Volatile
    private var activeRoomId: String? = null

    override suspend fun getMessages(
        roomId: String,
        limit: Int,
        beforeCreatedAt: String?,
    ): Result<List<ChatMessage>> {
        if (!supabaseConfig.isConfigured) return Result.failure(unconfiguredError())
        return runSuspendCatching {
            val client = supabaseClientProvider.get()
            val messageDtos = client.postgrest.from(MESSAGES_TABLE)
                .select {
                    filter {
                        eq("room_id", roomId)
                        if (!beforeCreatedAt.isNullOrBlank()) {
                            lt("created_at", beforeCreatedAt)
                        }
                    }
                    order("created_at", Order.DESCENDING)
                    limit(limit.toLong())
                }
                .decodeList<MessageDto>()

            if (messageDtos.isEmpty()) return@runSuspendCatching emptyList()

            val messageIds = messageDtos.map { it.id }
            val reactionsByMsg = runCatching {
                client.postgrest.from(REACTIONS_TABLE)
                    .select {
                        filter {
                            isIn("message_id", messageIds)
                        }
                    }
                    .decodeList<MessageReactionDto>()
                    .map { it.toDomain() }
                    .groupBy { it.messageId }
            }.getOrDefault(emptyMap())

            messageDtos.map { dto ->
                val resolvedUrl = dto.mediaUrl?.let { resolveMediaUrl(it) }
                dto.toDomain(
                    resolvedMediaUrl = resolvedUrl,
                    reactions = reactionsByMsg[dto.id].orEmpty(),
                )
            }
        }.mapUserError("Could not load messages.")
    }

    override suspend fun sendTextMessage(
        roomId: String,
        senderId: String,
        content: String,
        replyToId: String?,
    ): Result<ChatMessage> {
        if (!supabaseConfig.isConfigured) return Result.failure(unconfiguredError())
        val cleaned = content.trim()
        if (cleaned.isEmpty()) return Result.failure(IllegalArgumentException("Message cannot be empty."))

        return runSuspendCatching {
            val client = supabaseClientProvider.get()
            val payload = buildJsonObject {
                put("room_id", roomId)
                put("sender_id", senderId)
                put("type", MessageType.TEXT.wireValue)
                put("content", cleaned)
                if (replyToId != null) put("reply_to", replyToId) else put("reply_to", JsonNull)
            }
            client.postgrest.from(MESSAGES_TABLE)
                .insert(payload) { select() }
                .decodeSingle<MessageDto>()
                .toDomain()
        }.mapUserError("Failed to send message.")
    }

    override suspend fun sendImageMessage(
        roomId: String,
        senderId: String,
        bytes: ByteArray,
        replyToId: String?,
    ): Result<ChatMessage> {
        if (!supabaseConfig.isConfigured) return Result.failure(unconfiguredError())
        return runSuspendCatching {
            val client = supabaseClientProvider.get()
            val objectPath = "$roomId/$senderId/${UUID.randomUUID()}.jpg"
            val bucket = client.storage.from(CHAT_MEDIA_BUCKET)
            bucket.upload(path = objectPath, data = bytes) {
                upsert = false
                contentType = ContentType.Image.JPEG
            }

            val payload = buildJsonObject {
                put("room_id", roomId)
                put("sender_id", senderId)
                put("type", MessageType.IMAGE.wireValue)
                put("content", "")
                put("media_url", objectPath)
                if (replyToId != null) put("reply_to", replyToId) else put("reply_to", JsonNull)
            }
            val dto = client.postgrest.from(MESSAGES_TABLE)
                .insert(payload) { select() }
                .decodeSingle<MessageDto>()

            val signedUrl = resolveMediaUrl(objectPath)
            dto.toDomain(resolvedMediaUrl = signedUrl)
        }.mapUserError("Failed to send image.")
    }

    override suspend fun sendVoiceMessage(
        roomId: String,
        senderId: String,
        bytes: ByteArray,
        durationSeconds: Int,
        replyToId: String?,
    ): Result<ChatMessage> {
        if (!supabaseConfig.isConfigured) return Result.failure(unconfiguredError())
        return runSuspendCatching {
            val client = supabaseClientProvider.get()
            val objectPath = "$roomId/$senderId/${UUID.randomUUID()}.m4a"
            val bucket = client.storage.from(CHAT_MEDIA_BUCKET)
            bucket.upload(path = objectPath, data = bytes) {
                upsert = false
                contentType = ContentType("audio", "mp4")
            }

            val payload = buildJsonObject {
                put("room_id", roomId)
                put("sender_id", senderId)
                put("type", MessageType.VOICE.wireValue)
                put("content", durationSeconds.coerceAtLeast(1).toString())
                put("media_url", objectPath)
                if (replyToId != null) put("reply_to", replyToId) else put("reply_to", JsonNull)
            }
            val dto = client.postgrest.from(MESSAGES_TABLE)
                .insert(payload) { select() }
                .decodeSingle<MessageDto>()

            val signedUrl = resolveMediaUrl(objectPath)
            dto.toDomain(resolvedMediaUrl = signedUrl)
        }.mapUserError("Failed to send voice note.")
    }

    override suspend fun markMessagesRead(
        roomId: String,
        currentUserId: String,
    ): Result<Unit> {
        if (!supabaseConfig.isConfigured) return Result.success(Unit)
        return runSuspendCatching {
            val client = supabaseClientProvider.get()
            client.postgrest.from(MESSAGES_TABLE)
                .update(buildJsonObject { put("read_at", Instant.now().toString()) }) {
                    filter {
                        eq("room_id", roomId)
                        neq("sender_id", currentUserId)
                        exact("read_at", null)
                    }
                }
            Unit
        }.onFailure { err ->
            Log.w(TAG, "markMessagesRead failed", err)
        }
    }

    override suspend fun toggleReaction(
        messageId: String,
        userId: String,
        emoji: String,
        currentlyReacted: Boolean,
    ): Result<Unit> {
        if (!supabaseConfig.isConfigured) return Result.failure(unconfiguredError())
        return runSuspendCatching {
            val client = supabaseClientProvider.get()
            if (currentlyReacted) {
                client.postgrest.from(REACTIONS_TABLE)
                    .delete {
                        filter {
                            eq("message_id", messageId)
                            eq("user_id", userId)
                            eq("emoji", emoji)
                        }
                    }
            } else {
                val payload = buildJsonObject {
                    put("message_id", messageId)
                    put("user_id", userId)
                    put("emoji", emoji)
                }
                client.postgrest.from(REACTIONS_TABLE).insert(payload)
            }
            Unit
        }.mapUserError("Could not update reaction.")
    }

    override suspend fun deleteMessage(messageId: String): Result<Unit> {
        if (!supabaseConfig.isConfigured) return Result.failure(unconfiguredError())
        return runSuspendCatching {
            val client = supabaseClientProvider.get()
            client.postgrest.from(MESSAGES_TABLE)
                .delete {
                    filter { eq("id", messageId) }
                }
            Unit
        }.mapUserError("Could not delete message.")
    }

    override suspend fun getChatSummary(
        roomId: String,
        currentUserId: String,
    ): Result<ChatSummary> {
        if (!supabaseConfig.isConfigured) return Result.success(ChatSummary())
        return runSuspendCatching {
            val client = supabaseClientProvider.get()
            val latestDto = client.postgrest.from(MESSAGES_TABLE)
                .select {
                    filter { eq("room_id", roomId) }
                    order("created_at", Order.DESCENDING)
                    limit(1)
                }
                .decodeSingleOrNull<MessageDto>()

            val unreadCount = client.postgrest.from(MESSAGES_TABLE)
                .select {
                    count(Count.EXACT)
                    filter {
                        eq("room_id", roomId)
                        neq("sender_id", currentUserId)
                        exact("read_at", null)
                    }
                }
                .countOrNull()
                ?.toInt()
                ?: 0

            val preview = latestDto?.toDomain()?.let { ChatTimeFormatter.previewTextForMessage(it) }
            ChatSummary(
                lastMessagePreview = preview,
                lastMessageSenderId = latestDto?.senderId,
                lastMessageTimeIso = latestDto?.createdAt,
                unreadCount = unreadCount,
            )
        }.onFailure { err ->
            Log.w(TAG, "getChatSummary skipped (run supabase/schema_phase4.sql?)", err)
        }
    }

    override suspend fun resolveMediaUrl(pathOrUrl: String): String? {
        if (pathOrUrl.isBlank()) return null
        if (pathOrUrl.startsWith("http://") || pathOrUrl.startsWith("https://")) {
            return pathOrUrl
        }
        val now = System.currentTimeMillis()
        val cached = signedUrlCache[pathOrUrl]
        if (cached != null && cached.expiresAtMs > now) {
            return cached.url
        }
        if (!supabaseConfig.isConfigured) return null

        return runCatching {
            val signed = supabaseClientProvider.get().storage
                .from(CHAT_MEDIA_BUCKET)
                .createSignedUrl(path = pathOrUrl, expiresIn = 1.hours)
            signedUrlCache[pathOrUrl] = CachedUrl(
                url = signed,
                expiresAtMs = now + SIGNED_URL_CACHE_MS,
            )
            signed
        }.onFailure { err ->
            Log.w(TAG, "Failed to sign chat-media url for $pathOrUrl", err)
        }.getOrNull()
    }

    override fun observeChatEvents(
        roomId: String,
        currentUserId: String,
    ): Flow<ChatRealtimeEvent> {
        if (!supabaseConfig.isConfigured) return emptyFlow()
        return channelFlow {
            val client = supabaseClientProvider.get()
            val channel = client.realtime.channel("chat-room-$roomId") {
                broadcast {
                    receiveOwnBroadcasts = false
                }
            }
            activeChannel = channel
            activeRoomId = roomId

            try {
                val messageChanges = channel.postgresChangeFlow<PostgresAction>(schema = "public") {
                    table = MESSAGES_TABLE
                    filter(FilterOperation("room_id", FilterOperator.EQ, roomId))
                }
                val reactionChanges = channel.postgresChangeFlow<PostgresAction>(schema = "public") {
                    table = REACTIONS_TABLE
                }
                val typingFlow = channel.broadcastFlow<TypingBroadcastDto>(event = TYPING_EVENT)

                channel.subscribe(blockUntilSubscribed = true)

                val messagesJob = launch {
                    messageChanges.collect { action ->
                        when (action) {
                            is PostgresAction.Insert -> {
                                val dto = action.decodeRecord<MessageDto>()
                                val url = dto.mediaUrl?.let { resolveMediaUrl(it) }
                                send(ChatRealtimeEvent.MessageUpserted(dto.toDomain(resolvedMediaUrl = url)))
                            }
                            is PostgresAction.Update -> {
                                val dto = action.decodeRecord<MessageDto>()
                                val url = dto.mediaUrl?.let { resolveMediaUrl(it) }
                                send(ChatRealtimeEvent.MessageUpserted(dto.toDomain(resolvedMediaUrl = url)))
                            }
                            is PostgresAction.Delete -> {
                                val old = runCatching { action.decodeOldRecord<MessageDto>() }.getOrNull()
                                val deletedId = old?.id ?: action.oldRecord["id"]?.toString()?.trim('"')
                                if (!deletedId.isNullOrBlank()) {
                                    send(ChatRealtimeEvent.MessageDeleted(deletedId))
                                }
                            }
                            is PostgresAction.Select -> Unit
                        }
                    }
                }

                val reactionsJob = launch {
                    reactionChanges.collect { action ->
                        when (action) {
                            is PostgresAction.Insert -> {
                                val dto = action.decodeRecord<MessageReactionDto>()
                                send(ChatRealtimeEvent.ReactionInserted(dto.toDomain()))
                            }
                            is PostgresAction.Update -> {
                                val dto = action.decodeRecord<MessageReactionDto>()
                                send(ChatRealtimeEvent.ReactionInserted(dto.toDomain()))
                            }
                            is PostgresAction.Delete -> {
                                val old = runCatching { action.decodeOldRecord<MessageReactionDto>() }.getOrNull()
                                val reactionId = old?.id ?: action.oldRecord["id"]?.toString()?.trim('"')
                                if (!reactionId.isNullOrBlank()) {
                                    send(ChatRealtimeEvent.ReactionDeleted(reactionId, old?.messageId))
                                }
                            }
                            is PostgresAction.Select -> Unit
                        }
                    }
                }

                val typingJob = launch {
                    typingFlow.collect { dto ->
                        if (dto.userId != currentUserId) {
                            send(ChatRealtimeEvent.TypingChanged(dto.userId, dto.isTyping))
                        }
                    }
                }

                messagesJob.join()
                reactionsJob.join()
                typingJob.join()
            } finally {
                withContext(NonCancellable) {
                    if (activeChannel === channel) {
                        activeChannel = null
                        activeRoomId = null
                    }
                    runCatching {
                        channel.unsubscribe()
                        client.realtime.removeChannel(channel)
                    }.onFailure { err ->
                        Log.w(TAG, "Failed cleaning up chat channel", err)
                    }
                }
            }
        }
    }

    override suspend fun sendTypingIndicator(
        roomId: String,
        userId: String,
        isTyping: Boolean,
    ) {
        if (!supabaseConfig.isConfigured) return
        val channel = activeChannel ?: return
        if (activeRoomId != roomId) return
        runCatching {
            channel.broadcast(
                event = TYPING_EVENT,
                message = TypingBroadcastDto(userId = userId, isTyping = isTyping),
            )
        }.onFailure { err ->
            Log.w(TAG, "Typing broadcast skipped", err)
        }
    }

    private fun <T> Result<T>.mapUserError(fallback: String): Result<T> = fold(
        onSuccess = { Result.success(it) },
        onFailure = { err ->
            Result.failure(
                IllegalStateException(
                    SupabaseErrorMapper.toUserMessage(err, fallback),
                    err,
                ),
            )
        },
    )

    private fun unconfiguredError(): IllegalStateException = IllegalStateException(
        "Supabase is not configured. Add SUPABASE_URL and SUPABASE_ANON_KEY to local.properties.",
    )

    private companion object {
        const val TAG = "ChatRepositoryImpl"
        const val MESSAGES_TABLE = "messages"
        const val REACTIONS_TABLE = "message_reactions"
        const val CHAT_MEDIA_BUCKET = "chat-media"
        const val TYPING_EVENT = "typing"
        const val SIGNED_URL_CACHE_MS = 50L * 60L * 1000L // 50 minutes (< 1h expiry)
    }
}

package com.mzs.app.data.repository

import android.util.Log
import com.mzs.app.data.remote.SupabaseConfig
import com.mzs.app.data.remote.SupabaseErrorMapper
import com.mzs.app.data.remote.dto.MusicSyncBroadcastDto
import com.mzs.app.data.remote.dto.QueueItemDto
import com.mzs.app.data.remote.dto.SongDto
import com.mzs.app.data.remote.runSuspendCatching
import com.mzs.app.domain.model.MusicDataEvent
import com.mzs.app.domain.model.MusicSyncEvent
import com.mzs.app.domain.model.QueueItem
import com.mzs.app.domain.model.Song
import com.mzs.app.domain.repository.MusicRepository
import com.mzs.app.domain.util.MusicSyncMath
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Order
import io.github.jan.supabase.postgrest.query.filter.FilterOperation
import io.github.jan.supabase.postgrest.query.filter.FilterOperator
import io.github.jan.supabase.postgrest.rpc
import io.github.jan.supabase.realtime.PostgresAction
import io.github.jan.supabase.realtime.RealtimeChannel
import io.github.jan.supabase.realtime.broadcast
import io.github.jan.supabase.realtime.broadcastFlow
import io.github.jan.supabase.realtime.channel
import io.github.jan.supabase.realtime.postgresChangeFlow
import io.github.jan.supabase.realtime.realtime
import io.github.jan.supabase.storage.storage
import io.ktor.http.ContentType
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
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

@Singleton
class MusicRepositoryImpl @Inject constructor(
    private val supabaseConfig: SupabaseConfig,
    private val supabaseClientProvider: Provider<SupabaseClient>,
) : MusicRepository {

    private data class CachedUrl(val url: String, val expiresAtMs: Long)

    private val signedUrlCache = ConcurrentHashMap<String, CachedUrl>()

    @Volatile
    private var activeSyncChannel: RealtimeChannel? = null

    @Volatile
    private var activeSyncRoomId: String? = null

    override suspend fun getSongs(roomId: String): Result<List<Song>> {
        if (!supabaseConfig.isConfigured) return Result.failure(unconfiguredError())
        return runSuspendCatching {
            val client = supabaseClientProvider.get()
            val dtos = client.postgrest.from(SONGS_TABLE)
                .select {
                    filter { eq("room_id", roomId) }
                    order("created_at", Order.DESCENDING)
                }
                .decodeList<SongDto>()

            dtos.map { dto ->
                dto.toDomain(
                    resolvedCoverUrl = dto.coverUrl?.let { resolveMediaUrl(it) },
                    resolvedAudioUrl = resolveMediaUrl(dto.audioUrl),
                )
            }
        }.mapUserError("Could not load music library.")
    }

    override suspend fun getQueue(roomId: String): Result<List<QueueItem>> {
        if (!supabaseConfig.isConfigured) return Result.failure(unconfiguredError())
        return runSuspendCatching {
            val client = supabaseClientProvider.get()
            val queueDtos = client.postgrest.from(QUEUE_TABLE)
                .select {
                    filter { eq("room_id", roomId) }
                    order("position", Order.ASCENDING)
                }
                .decodeList<QueueItemDto>()
            if (queueDtos.isEmpty()) return@runSuspendCatching emptyList()

            val songIds = queueDtos.map { it.songId }.distinct()
            val songsById = client.postgrest.from(SONGS_TABLE)
                .select {
                    filter { isIn("id", songIds) }
                }
                .decodeList<SongDto>()
                .associate { dto ->
                    dto.id to dto.toDomain(
                        resolvedCoverUrl = dto.coverUrl?.let { resolveMediaUrl(it) },
                        resolvedAudioUrl = resolveMediaUrl(dto.audioUrl),
                    )
                }

            queueDtos.map { it.toDomain(song = songsById[it.songId]) }
        }.mapUserError("Could not load queue.")
    }

    override suspend fun uploadSong(
        roomId: String,
        uploaderId: String,
        title: String,
        artist: String,
        audioBytes: ByteArray,
        audioExtension: String,
        audioContentType: String,
        coverBytes: ByteArray?,
        durationMs: Long,
        onProgress: (Float) -> Unit,
    ): Result<Song> {
        if (!supabaseConfig.isConfigured) return Result.failure(unconfiguredError())
        return runSuspendCatching {
            onProgress(0.08f)
            val client = supabaseClientProvider.get()
            val bucket = client.storage.from(MUSIC_BUCKET)
            val fileId = UUID.randomUUID().toString()
            val audioPath = "$roomId/audio/$fileId.$audioExtension"
            val parsedAudioType = runCatching { ContentType.parse(audioContentType) }
                .getOrDefault(ContentType.Audio.MPEG)

            onProgress(0.25f)
            bucket.upload(path = audioPath, data = audioBytes) {
                upsert = false
                contentType = parsedAudioType
            }
            onProgress(0.72f)

            var coverPath: String? = null
            if (coverBytes != null && coverBytes.isNotEmpty()) {
                val path = "$roomId/covers/$fileId.jpg"
                runCatching {
                    bucket.upload(path = path, data = coverBytes) {
                        upsert = false
                        contentType = ContentType.Image.JPEG
                    }
                    coverPath = path
                }.onFailure { err ->
                    Log.w(TAG, "Cover art upload failed; continuing without cover", err)
                }
            }
            onProgress(0.88f)

            val payload = buildJsonObject {
                put("room_id", roomId)
                put("uploaded_by", uploaderId)
                put("title", title.trim().ifBlank { "Untitled Track" })
                put("artist", artist.trim().ifBlank { "Unknown Artist" })
                if (coverPath != null) put("cover_url", coverPath) else put("cover_url", JsonNull)
                put("audio_url", audioPath)
                put("duration_ms", durationMs.coerceAtLeast(0L))
            }

            val savedDto = client.postgrest.from(SONGS_TABLE)
                .insert(payload) { select() }
                .decodeSingle<SongDto>()

            onProgress(1f)
            savedDto.toDomain(
                resolvedCoverUrl = coverPath?.let { resolveMediaUrl(it) },
                resolvedAudioUrl = resolveMediaUrl(audioPath),
            )
        }.mapUserError("Could not upload song. Confirm supabase/schema_phase5.sql has been run.")
    }

    override suspend fun deleteSong(song: Song): Result<Unit> {
        if (!supabaseConfig.isConfigured) return Result.failure(unconfiguredError())
        return runSuspendCatching {
            val client = supabaseClientProvider.get()
            client.postgrest.from(SONGS_TABLE).delete {
                filter { eq("id", song.id) }
            }
            runCatching {
                val bucket = client.storage.from(MUSIC_BUCKET)
                val paths = buildList {
                    add(song.audioPath)
                    song.coverPath?.let(::add)
                }
                bucket.delete(paths)
            }
            Unit
        }.mapUserError("Could not delete song.")
    }

    override suspend fun addToQueue(
        roomId: String,
        songId: String,
        addedBy: String,
        position: Int,
    ): Result<QueueItem> {
        if (!supabaseConfig.isConfigured) return Result.failure(unconfiguredError())
        return runSuspendCatching {
            val client = supabaseClientProvider.get()
            val payload = buildJsonObject {
                put("room_id", roomId)
                put("song_id", songId)
                put("position", position.coerceAtLeast(0))
                put("added_by", addedBy)
            }
            client.postgrest.from(QUEUE_TABLE)
                .insert(payload) { select() }
                .decodeSingle<QueueItemDto>()
                .toDomain()
        }.mapUserError("Could not add song to queue.")
    }

    override suspend fun removeFromQueue(queueItemId: String): Result<Unit> {
        if (!supabaseConfig.isConfigured) return Result.failure(unconfiguredError())
        return runSuspendCatching {
            val client = supabaseClientProvider.get()
            client.postgrest.from(QUEUE_TABLE).delete {
                filter { eq("id", queueItemId) }
            }
            Unit
        }.mapUserError("Could not remove song from queue.")
    }

    override suspend fun reorderQueue(roomId: String, orderedQueueIds: List<String>): Result<Unit> {
        if (!supabaseConfig.isConfigured) return Result.failure(unconfiguredError())
        return runSuspendCatching {
            val client = supabaseClientProvider.get()
            val params = buildJsonObject {
                put("p_room_id", roomId)
                put("p_queue_ids", JsonArray(orderedQueueIds.map(::JsonPrimitive)))
            }
            client.postgrest.rpc(RPC_REORDER_QUEUE, params)
            Unit
        }.mapUserError("Could not reorder queue.")
    }

    override suspend fun fetchServerClockOffsetMs(): Long {
        if (!supabaseConfig.isConfigured) return 0L
        return runCatching {
            val t0 = System.currentTimeMillis()
            val serverMs = supabaseClientProvider.get().postgrest
                .rpc(RPC_SERVER_TIME_MS)
                .decodeAs<Long>()
            val t1 = System.currentTimeMillis()
            MusicSyncMath.estimateClockOffsetMs(t0, t1, serverMs)
        }.onFailure { err ->
            Log.w(TAG, "server_time_ms RPC unavailable; using local clock", err)
        }.getOrDefault(0L)
    }

    override suspend fun resolveMediaUrl(path: String): String? {
        if (path.isBlank()) return null
        if (path.startsWith("http://") || path.startsWith("https://")) return path

        val now = System.currentTimeMillis()
        val cached = signedUrlCache[path]
        if (cached != null && cached.expiresAtMs > now) return cached.url
        if (!supabaseConfig.isConfigured) return null

        return runCatching {
            val signed = supabaseClientProvider.get().storage
                .from(MUSIC_BUCKET)
                .createSignedUrl(path = path, expiresIn = 1.hours)
            signedUrlCache[path] = CachedUrl(signed, now + SIGNED_URL_CACHE_MS)
            signed
        }.onFailure { err ->
            Log.w(TAG, "Failed signing music url for $path", err)
        }.getOrNull()
    }

    override fun observeMusicDataEvents(roomId: String): Flow<MusicDataEvent> {
        if (!supabaseConfig.isConfigured) return emptyFlow()
        return channelFlow {
            val client = supabaseClientProvider.get()
            val channel = client.realtime.channel("music-data-$roomId")
            try {
                val songsFlow = channel.postgresChangeFlow<PostgresAction>(schema = "public") {
                    table = SONGS_TABLE
                    filter(FilterOperation("room_id", FilterOperator.EQ, roomId))
                }
                val queueFlow = channel.postgresChangeFlow<PostgresAction>(schema = "public") {
                    table = QUEUE_TABLE
                    filter(FilterOperation("room_id", FilterOperator.EQ, roomId))
                }
                channel.subscribe(blockUntilSubscribed = true)

                val songsJob = launch {
                    songsFlow.collect { send(MusicDataEvent.SongsChanged) }
                }
                val queueJob = launch {
                    queueFlow.collect { send(MusicDataEvent.QueueChanged) }
                }
                songsJob.join()
                queueJob.join()
            } finally {
                withContext(NonCancellable) {
                    runCatching {
                        channel.unsubscribe()
                        client.realtime.removeChannel(channel)
                    }
                }
            }
        }
    }

    override fun observeSyncEvents(roomId: String, currentUserId: String): Flow<MusicSyncEvent> {
        if (!supabaseConfig.isConfigured) return emptyFlow()
        return channelFlow {
            val client = supabaseClientProvider.get()
            val channel = client.realtime.channel("music-room-$roomId") {
                broadcast {
                    receiveOwnBroadcasts = false
                }
            }
            activeSyncChannel = channel
            activeSyncRoomId = roomId
            try {
                val syncFlow = channel.broadcastFlow<MusicSyncBroadcastDto>(event = SYNC_EVENT)
                channel.subscribe(blockUntilSubscribed = true)
                syncFlow.collect { dto ->
                    val event = dto.toDomain() ?: return@collect
                    if (event.senderId != currentUserId) {
                        send(event)
                    }
                }
            } finally {
                withContext(NonCancellable) {
                    if (activeSyncChannel === channel) {
                        activeSyncChannel = null
                        activeSyncRoomId = null
                    }
                    runCatching {
                        channel.unsubscribe()
                        client.realtime.removeChannel(channel)
                    }
                }
            }
        }
    }

    override suspend fun broadcastSyncEvent(roomId: String, event: MusicSyncEvent) {
        if (!supabaseConfig.isConfigured) return
        val channel = activeSyncChannel ?: return
        if (activeSyncRoomId != roomId) return
        runCatching {
            channel.broadcast(
                event = SYNC_EVENT,
                message = MusicSyncBroadcastDto.fromDomain(event),
            )
        }.onFailure { err ->
            Log.w(TAG, "Music sync broadcast skipped", err)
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
        const val TAG = "MusicRepositoryImpl"
        const val SONGS_TABLE = "songs"
        const val QUEUE_TABLE = "queue"
        const val MUSIC_BUCKET = "music"
        const val SYNC_EVENT = "music_sync"
        const val RPC_SERVER_TIME_MS = "server_time_ms"
        const val RPC_REORDER_QUEUE = "reorder_queue"
        const val SIGNED_URL_CACHE_MS = 50L * 60L * 1000L
    }
}

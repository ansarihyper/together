package com.mzs.app.data.repository

import android.util.Log
import com.mzs.app.data.remote.SupabaseConfig
import com.mzs.app.data.remote.SupabaseErrorMapper
import com.mzs.app.data.remote.dto.MovieSyncBroadcastDto
import com.mzs.app.data.remote.dto.WatchSessionDto
import com.mzs.app.data.remote.runSuspendCatching
import com.mzs.app.domain.model.MovieSyncEvent
import com.mzs.app.domain.model.WatchSession
import com.mzs.app.domain.repository.MovieRepository
import com.mzs.app.domain.util.MovieSyncMath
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
import java.time.Instant
import javax.inject.Inject
import javax.inject.Provider
import javax.inject.Singleton
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

@Singleton
class MovieRepositoryImpl @Inject constructor(
    private val supabaseConfig: SupabaseConfig,
    private val supabaseClientProvider: Provider<SupabaseClient>,
) : MovieRepository {

    @Volatile
    private var activeSyncChannel: RealtimeChannel? = null

    @Volatile
    private var activeSyncRoomId: String? = null

    override suspend fun getLatestActiveSession(roomId: String): Result<WatchSession?> {
        if (!supabaseConfig.isConfigured) return Result.failure(unconfiguredError())
        return runSuspendCatching {
            val client = supabaseClientProvider.get()
            client.postgrest.from(WATCH_SESSIONS_TABLE)
                .select {
                    filter {
                        eq("room_id", roomId)
                        exact("ended_at", null)
                    }
                    order("started_at", Order.DESCENDING)
                    limit(1)
                }
                .decodeList<WatchSessionDto>()
                .firstOrNull()
                ?.toDomain()
        }.mapUserError("Could not load watch session.")
    }

    override suspend fun startWatchSession(
        roomId: String,
        startedBy: String,
        fileName: String,
        fileSize: Long,
        durationMs: Long,
    ): Result<WatchSession> {
        if (!supabaseConfig.isConfigured) return Result.failure(unconfiguredError())
        return runSuspendCatching {
            val client = supabaseClientProvider.get()
            val payload = buildJsonObject {
                put("room_id", roomId)
                put("started_by", startedBy)
                put("file_name", fileName.trim().ifBlank { "Movie" })
                put("file_size", fileSize.coerceAtLeast(0L))
                put("duration_ms", durationMs.coerceAtLeast(0L))
            }
            client.postgrest.from(WATCH_SESSIONS_TABLE)
                .insert(payload) { select() }
                .decodeSingle<WatchSessionDto>()
                .toDomain()
        }.mapUserError("Could not create watch session. Confirm supabase/schema_phase6.sql has been run.")
    }

    override suspend fun endWatchSession(sessionId: String): Result<Unit> {
        if (!supabaseConfig.isConfigured) return Result.failure(unconfiguredError())
        return runSuspendCatching {
            val client = supabaseClientProvider.get()
            val updatePayload = buildJsonObject {
                put("ended_at", Instant.now().toString())
            }
            client.postgrest.from(WATCH_SESSIONS_TABLE).update(updatePayload) {
                filter { eq("id", sessionId) }
            }
            Unit
        }.mapUserError("Could not end watch session.")
    }

    override suspend fun fetchServerClockOffsetMs(): Long {
        if (!supabaseConfig.isConfigured) return 0L
        return runCatching {
            val t0 = System.currentTimeMillis()
            val serverMs = supabaseClientProvider.get().postgrest
                .rpc(RPC_SERVER_TIME_MS)
                .decodeAs<Long>()
            val t1 = System.currentTimeMillis()
            MovieSyncMath.estimateClockOffsetMs(t0, t1, serverMs)
        }.onFailure { err ->
            Log.w(TAG, "server_time_ms RPC unavailable; using local clock", err)
        }.getOrDefault(0L)
    }

    override fun observeSessionUpdates(roomId: String): Flow<WatchSession?> {
        if (!supabaseConfig.isConfigured) return emptyFlow()
        return channelFlow {
            val client = supabaseClientProvider.get()
            val channel = client.realtime.channel("movie-session-$roomId")
            try {
                val changes = channel.postgresChangeFlow<PostgresAction>(schema = "public") {
                    table = WATCH_SESSIONS_TABLE
                    filter(FilterOperation("room_id", FilterOperator.EQ, roomId))
                }
                channel.subscribe(blockUntilSubscribed = true)
                changes.collect {
                    val latest = getLatestActiveSession(roomId).getOrNull()
                    send(latest)
                }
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

    override fun observeSyncEvents(roomId: String, currentUserId: String): Flow<MovieSyncEvent> {
        if (!supabaseConfig.isConfigured) return emptyFlow()
        return channelFlow {
            val client = supabaseClientProvider.get()
            val channel = client.realtime.channel("movie-room-$roomId") {
                broadcast {
                    receiveOwnBroadcasts = false
                }
            }
            activeSyncChannel = channel
            activeSyncRoomId = roomId
            try {
                val syncFlow = channel.broadcastFlow<MovieSyncBroadcastDto>(event = SYNC_EVENT)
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

    override suspend fun broadcastSyncEvent(roomId: String, event: MovieSyncEvent) {
        if (!supabaseConfig.isConfigured) return
        val channel = activeSyncChannel ?: return
        if (activeSyncRoomId != roomId) return
        runCatching {
            channel.broadcast(
                event = SYNC_EVENT,
                message = MovieSyncBroadcastDto.fromDomain(event),
            )
        }.onFailure { err ->
            Log.w(TAG, "Movie sync broadcast skipped", err)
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
        const val TAG = "MovieRepositoryImpl"
        const val WATCH_SESSIONS_TABLE = "watch_sessions"
        const val SYNC_EVENT = "movie_sync"
        const val RPC_SERVER_TIME_MS = "server_time_ms"
    }
}

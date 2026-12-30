package com.mzs.app.data.repository

import android.util.Log
import com.mzs.app.data.remote.LiveKitConfig
import com.mzs.app.data.remote.SupabaseConfig
import com.mzs.app.data.remote.SupabaseErrorMapper
import com.mzs.app.data.remote.dto.CallSessionDto
import com.mzs.app.data.remote.dto.LiveKitTokenResponseDto
import com.mzs.app.data.remote.runSuspendCatching
import com.mzs.app.domain.model.CallSession
import com.mzs.app.domain.model.CallStatus
import com.mzs.app.domain.model.CallTokenResponse
import com.mzs.app.domain.model.CallType
import com.mzs.app.domain.repository.CallRepository
import com.mzs.app.domain.util.CallTimerFormatter
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Order
import io.github.jan.supabase.postgrest.query.filter.FilterOperation
import io.github.jan.supabase.postgrest.query.filter.FilterOperator
import io.github.jan.supabase.realtime.PostgresAction
import io.github.jan.supabase.realtime.channel
import io.github.jan.supabase.realtime.postgresChangeFlow
import io.github.jan.supabase.realtime.realtime
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import java.time.Instant
import javax.inject.Inject
import javax.inject.Provider
import javax.inject.Singleton
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

@Singleton
class CallRepositoryImpl @Inject constructor(
    private val supabaseConfig: SupabaseConfig,
    private val liveKitConfig: LiveKitConfig,
    private val supabaseClientProvider: Provider<SupabaseClient>,
) : CallRepository {

    private val json = Json { ignoreUnknownKeys = true }
    private val httpClient by lazy { HttpClient(OkHttp) }

    override suspend fun fetchLiveKitToken(roomId: String): Result<CallTokenResponse> {
        if (!supabaseConfig.isConfigured) return Result.failure(unconfiguredError())
        return runSuspendCatching {
            val client = supabaseClientProvider.get()
            val jwt = client.auth.currentAccessTokenOrNull()
                ?: throw IllegalStateException("Please log in again before starting a call.")

            val endpoint = "${supabaseConfig.url.trimEnd('/')}/functions/v1/$TOKEN_FUNCTION_NAME"
            val requestBody = buildJsonObject { put("roomId", roomId) }.toString()

            val response = httpClient.post(endpoint) {
                header("Authorization", "Bearer $jwt")
                header("apikey", supabaseConfig.anonKey)
                contentType(ContentType.Application.Json)
                setBody(requestBody)
            }
            val rawBody = response.bodyAsText()
            val dto = runCatching { json.decodeFromString<LiveKitTokenResponseDto>(rawBody) }
                .getOrNull()

            if (!response.status.isSuccess() || dto == null || dto.token.isBlank()) {
                val detail = dto?.error?.takeIf { it.isNotBlank() }
                    ?: "Token service error (${response.status.value}). Deploy supabase/functions/livekit-token and set LiveKit secrets."
                throw IllegalStateException(detail)
            }

            val resolved = dto.toDomain(fallbackUrl = liveKitConfig.url)
            if (resolved.url.isBlank()) {
                throw IllegalStateException("LIVEKIT_URL is not configured yet.")
            }
            resolved
        }.mapUserError("Could not start call. Ensure livekit-token Edge Function is deployed.")
    }

    override suspend fun createCallSession(
        roomId: String,
        startedBy: String,
        type: CallType,
    ): Result<CallSession> {
        if (!supabaseConfig.isConfigured) return Result.failure(unconfiguredError())
        return runSuspendCatching {
            val client = supabaseClientProvider.get()
            val payload = buildJsonObject {
                put("room_id", roomId)
                put("started_by", startedBy)
                put("type", type.wireValue)
                put("status", CallStatus.RINGING.wireValue)
            }
            client.postgrest.from(CALL_SESSIONS_TABLE)
                .insert(payload) { select() }
                .decodeSingle<CallSessionDto>()
                .toDomain()
        }.mapUserError("Could not initiate call. Confirm supabase/schema_phase7.sql has been run.")
    }

    override suspend fun updateCallStatus(
        sessionId: String,
        status: CallStatus,
        markEndedNow: Boolean,
    ): Result<Unit> {
        if (!supabaseConfig.isConfigured) return Result.failure(unconfiguredError())
        return runSuspendCatching {
            val client = supabaseClientProvider.get()
            val payload = buildJsonObject {
                put("status", status.wireValue)
                if (markEndedNow) {
                    put("ended_at", Instant.now().toString())
                }
            }
            client.postgrest.from(CALL_SESSIONS_TABLE).update(payload) {
                filter { eq("id", sessionId) }
            }
            Unit
        }.mapUserError("Could not update call status.")
    }

    override suspend fun getOpenCallSession(roomId: String): Result<CallSession?> {
        if (!supabaseConfig.isConfigured) return Result.failure(unconfiguredError())
        return runSuspendCatching {
            val client = supabaseClientProvider.get()
            client.postgrest.from(CALL_SESSIONS_TABLE)
                .select {
                    filter {
                        eq("room_id", roomId)
                        isIn("status", listOf(CallStatus.RINGING.wireValue, CallStatus.ACTIVE.wireValue))
                    }
                    order("started_at", Order.DESCENDING)
                    limit(1)
                }
                .decodeList<CallSessionDto>()
                .firstOrNull()
                ?.toDomain()
        }.mapUserError("Could not check active call.")
    }

    override fun observeCallSessions(roomId: String): Flow<CallSession?> {
        if (!supabaseConfig.isConfigured) return emptyFlow()
        return channelFlow {
            val client = supabaseClientProvider.get()
            val channel = client.realtime.channel("call-sessions-$roomId")
            try {
                val changes = channel.postgresChangeFlow<PostgresAction>(schema = "public") {
                    table = CALL_SESSIONS_TABLE
                    filter(FilterOperation("room_id", FilterOperator.EQ, roomId))
                }
                channel.subscribe(blockUntilSubscribed = true)
                changes.collect { action ->
                    val latest = when (action) {
                        is PostgresAction.Insert -> runCatching {
                            json.decodeFromString<CallSessionDto>(action.record.toString()).toDomain()
                        }.getOrNull() ?: getLatestSessionByRoom(roomId)

                        is PostgresAction.Update -> runCatching {
                            json.decodeFromString<CallSessionDto>(action.record.toString()).toDomain()
                        }.getOrNull() ?: getLatestSessionByRoom(roomId)

                        is PostgresAction.Delete -> null
                        else -> getLatestSessionByRoom(roomId)
                    }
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

    override suspend fun insertMissedCallChatMessage(
        roomId: String,
        senderId: String,
        type: CallType,
    ): Result<Unit> {
        if (!supabaseConfig.isConfigured) return Result.failure(unconfiguredError())
        return runSuspendCatching {
            val client = supabaseClientProvider.get()
            val payload = buildJsonObject {
                put("room_id", roomId)
                put("sender_id", senderId)
                put("type", "text")
                put("content", CallTimerFormatter.missedCallChatText(type))
            }
            client.postgrest.from(MESSAGES_TABLE).insert(payload)
            Unit
        }.onFailure { err ->
            Log.w(TAG, "Missed call chat entry failed", err)
        }
    }

    private suspend fun getLatestSessionByRoom(roomId: String): CallSession? = runCatching {
        supabaseClientProvider.get().postgrest.from(CALL_SESSIONS_TABLE)
            .select {
                filter { eq("room_id", roomId) }
                order("started_at", Order.DESCENDING)
                limit(1)
            }
            .decodeList<CallSessionDto>()
            .firstOrNull()
            ?.toDomain()
    }.getOrNull()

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
        const val TAG = "CallRepositoryImpl"
        const val TOKEN_FUNCTION_NAME = "livekit-token"
        const val CALL_SESSIONS_TABLE = "call_sessions"
        const val MESSAGES_TABLE = "messages"
    }
}

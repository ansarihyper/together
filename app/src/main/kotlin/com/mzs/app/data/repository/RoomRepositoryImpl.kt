package com.mzs.app.data.repository

import android.util.Log
import com.mzs.app.data.remote.SupabaseConfig
import com.mzs.app.data.remote.SupabaseErrorMapper
import com.mzs.app.data.remote.dto.PresencePayloadDto
import com.mzs.app.data.remote.dto.ProfileDto
import com.mzs.app.data.remote.dto.RoomDto
import com.mzs.app.data.remote.runSuspendCatching
import com.mzs.app.domain.model.Room
import com.mzs.app.domain.model.RoomMembership
import com.mzs.app.domain.model.UserProfile
import com.mzs.app.domain.repository.RoomRepository
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.filter.FilterOperation
import io.github.jan.supabase.postgrest.query.filter.FilterOperator
import io.github.jan.supabase.postgrest.rpc
import io.github.jan.supabase.realtime.PostgresAction
import io.github.jan.supabase.realtime.channel
import io.github.jan.supabase.realtime.decodeRecord
import io.github.jan.supabase.realtime.postgresChangeFlow
import io.github.jan.supabase.realtime.realtime
import io.github.jan.supabase.realtime.track
import io.github.jan.supabase.realtime.decodeJoinsAs
import io.github.jan.supabase.realtime.decodeLeavesAs
import javax.inject.Inject
import javax.inject.Provider
import javax.inject.Singleton
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

@Singleton
class RoomRepositoryImpl @Inject constructor(
    private val supabaseConfig: SupabaseConfig,
    private val supabaseClientProvider: Provider<SupabaseClient>,
) : RoomRepository {

    override suspend fun getCurrentRoomMembership(): Result<RoomMembership?> {
        if (!supabaseConfig.isConfigured) return Result.failure(unconfiguredError())
        return runSuspendCatching {
            val client = supabaseClientProvider.get()
            val userId = client.auth.currentUserOrNull()?.id
                ?: throw IllegalStateException("NOT_AUTHENTICATED")

            val roomDto = client.postgrest.from(ROOMS_TABLE)
                .select {
                    filter {
                        or {
                            eq("owner_id", userId)
                            eq("partner_id", userId)
                        }
                    }
                }
                .decodeSingleOrNull<RoomDto>()
                ?: return@runSuspendCatching null

            buildMembership(client, roomDto.toDomain(), userId)
        }.mapUserError("Could not load room status.")
    }

    override suspend fun createRoom(): Result<Room> {
        if (!supabaseConfig.isConfigured) return Result.failure(unconfiguredError())
        return runSuspendCatching {
            val client = supabaseClientProvider.get()
            client.postgrest
                .rpc(RPC_CREATE_ROOM)
                .decodeAs<RoomDto>()
                .toDomain()
        }.mapUserError("Could not create a room. Please try again.")
    }

    override suspend fun joinRoomByCode(code: String): Result<RoomMembership> {
        if (!supabaseConfig.isConfigured) return Result.failure(unconfiguredError())
        val normalized = code.trim()
        return runSuspendCatching {
            val client = supabaseClientProvider.get()
            val userId = client.auth.currentUserOrNull()?.id
                ?: throw IllegalStateException("NOT_AUTHENTICATED")

            val roomDto = client.postgrest
                .rpc(
                    function = RPC_JOIN_ROOM_BY_CODE,
                    parameters = buildJsonObject {
                        put("room_code", normalized)
                    },
                )
                .decodeAs<RoomDto>()

            buildMembership(client, roomDto.toDomain(), userId)
        }.mapUserError("Could not join that room. Please check the code and try again.")
    }

    override suspend fun unpairRoom(): Result<Unit> {
        if (!supabaseConfig.isConfigured) return Result.failure(unconfiguredError())
        return runSuspendCatching {
            val client = supabaseClientProvider.get()
            client.postgrest.rpc(RPC_UNPAIR_ROOM)
            Unit
        }.mapUserError("Could not unpair right now. Please try again.")
    }

    override fun observeRoomUpdates(roomId: String): Flow<Room?> {
        if (!supabaseConfig.isConfigured) return emptyFlow()
        return flow {
            val client = supabaseClientProvider.get()
            val channel = client.realtime.channel("room-changes-$roomId")
            try {
                val changes = channel.postgresChangeFlow<PostgresAction>(schema = "public") {
                    table = ROOMS_TABLE
                    filter(FilterOperation("id", FilterOperator.EQ, roomId))
                }
                channel.subscribe(blockUntilSubscribed = true)
                changes.collect { action ->
                    when (action) {
                        is PostgresAction.Update -> {
                            emit(action.decodeRecord<RoomDto>().toDomain())
                        }
                        is PostgresAction.Insert -> {
                            emit(action.decodeRecord<RoomDto>().toDomain())
                        }
                        is PostgresAction.Delete -> {
                            emit(null)
                        }
                        is PostgresAction.Select -> Unit
                    }
                }
            } finally {
                withContext(NonCancellable) {
                    runCatching {
                        channel.unsubscribe()
                        client.realtime.removeChannel(channel)
                    }.onFailure { err ->
                        Log.w(TAG, "Failed cleaning up room changes channel", err)
                    }
                }
            }
        }
    }

    override fun observePartnerPresence(
        roomId: String,
        currentUserId: String,
        partnerId: String,
    ): Flow<Boolean> {
        if (!supabaseConfig.isConfigured) return flowOf(false)
        return flow {
            emit(false)
            val client = supabaseClientProvider.get()
            val channel = client.realtime.channel("room-presence-$roomId") {
                presence {
                    key = currentUserId
                }
            }
            val partnerSessions = mutableSetOf<String>()
            var partnerSessionCount = 0
            try {
                val presenceFlow = channel.presenceChangeFlow()
                channel.subscribe(blockUntilSubscribed = true)
                channel.track(PresencePayloadDto(userId = currentUserId))

                presenceFlow.collect { action ->
                    val joinedPayloads = runCatching {
                        action.decodeJoinsAs<PresencePayloadDto>()
                    }.getOrDefault(emptyList())
                    val leftPayloads = runCatching {
                        action.decodeLeavesAs<PresencePayloadDto>()
                    }.getOrDefault(emptyList())

                    val joinedMatches = joinedPayloads.count { it.userId == partnerId }
                    val leftMatches = leftPayloads.count { it.userId == partnerId }

                    if (joinedMatches > 0 || leftMatches > 0) {
                        partnerSessionCount = (partnerSessionCount + joinedMatches - leftMatches).coerceAtLeast(0)
                    }

                    // Key-based presence fallback in case payload decode is omitted by a client
                    if (action.joins.containsKey(partnerId)) {
                        partnerSessions.add(partnerId)
                    }
                    if (action.leaves.containsKey(partnerId)) {
                        partnerSessions.remove(partnerId)
                    }

                    emit(partnerSessionCount > 0 || partnerSessions.contains(partnerId))
                }
            } finally {
                withContext(NonCancellable) {
                    runCatching {
                        channel.untrack()
                        channel.unsubscribe()
                        client.realtime.removeChannel(channel)
                    }.onFailure { err ->
                        Log.w(TAG, "Failed cleaning up presence channel", err)
                    }
                }
            }
        }
    }

    private suspend fun buildMembership(
        client: SupabaseClient,
        room: Room,
        currentUserId: String,
    ): RoomMembership {
        val currentProfile = fetchProfile(client, currentUserId)
            ?: UserProfile(
                id = currentUserId,
                displayName = client.auth.currentUserOrNull()?.email?.substringBefore('@') ?: "You",
            )

        val partnerUserId = when (currentUserId) {
            room.ownerId -> room.partnerId
            room.partnerId -> room.ownerId
            else -> null
        }

        val partnerProfile = if (!partnerUserId.isNullOrBlank()) {
            fetchProfile(client, partnerUserId)
                ?: UserProfile(id = partnerUserId, displayName = "Partner")
        } else {
            null
        }

        return RoomMembership(
            room = room,
            currentUser = currentProfile,
            partner = partnerProfile,
        )
    }

    private suspend fun fetchProfile(client: SupabaseClient, userId: String): UserProfile? {
        return client.postgrest.from(PROFILES_TABLE)
            .select {
                filter {
                    eq("id", userId)
                }
            }
            .decodeSingleOrNull<ProfileDto>()
            ?.toDomain()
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
        const val TAG = "RoomRepositoryImpl"
        const val PROFILES_TABLE = "profiles"
        const val ROOMS_TABLE = "rooms"
        const val RPC_CREATE_ROOM = "create_room"
        const val RPC_JOIN_ROOM_BY_CODE = "join_room_by_code"
        const val RPC_UNPAIR_ROOM = "unpair_room"
    }
}

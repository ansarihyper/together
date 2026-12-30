package com.mzs.app.data.repository

import android.util.Log
import com.mzs.app.data.remote.SupabaseConfig
import com.mzs.app.data.remote.SupabaseErrorMapper
import com.mzs.app.data.remote.dto.ProfileDto
import com.mzs.app.data.remote.runSuspendCatching
import com.mzs.app.domain.model.UserProfile
import com.mzs.app.domain.repository.ProfileRepository
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.rpc
import io.github.jan.supabase.storage.storage
import io.ktor.http.ContentType
import javax.inject.Inject
import javax.inject.Provider
import javax.inject.Singleton
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

@Singleton
class ProfileRepositoryImpl @Inject constructor(
    private val supabaseConfig: SupabaseConfig,
    private val supabaseClientProvider: Provider<SupabaseClient>,
) : ProfileRepository {

    override suspend fun getCurrentProfile(): Result<UserProfile> {
        if (!supabaseConfig.isConfigured) return Result.failure(unconfiguredError())
        return runSuspendCatching {
            val client = supabaseClientProvider.get()
            val userId = client.auth.currentUserOrNull()?.id
                ?: throw IllegalStateException("NOT_AUTHENTICATED")
            client.postgrest.from(PROFILES_TABLE)
                .select {
                    filter { eq("id", userId) }
                }
                .decodeSingleOrNull<ProfileDto>()
                ?.toDomain()
                ?: UserProfile(
                    id = userId,
                    displayName = client.auth.currentUserOrNull()?.email?.substringBefore('@') ?: "Member",
                )
        }.mapUserError("Could not load profile.")
    }

    override suspend fun updateDisplayName(displayName: String): Result<UserProfile> {
        if (!supabaseConfig.isConfigured) return Result.failure(unconfiguredError())
        val cleaned = displayName.trim()
        if (cleaned.length < 2) {
            return Result.failure(IllegalArgumentException("Display name must be at least 2 characters."))
        }
        return runSuspendCatching {
            val client = supabaseClientProvider.get()
            val userId = client.auth.currentUserOrNull()?.id
                ?: throw IllegalStateException("NOT_AUTHENTICATED")

            client.postgrest.from(PROFILES_TABLE)
                .update(buildJsonObject { put("display_name", cleaned) }) {
                    filter { eq("id", userId) }
                    select()
                }
                .decodeSingle<ProfileDto>()
                .toDomain()
        }.mapUserError("Could not update display name. Please try again.")
    }

    override suspend fun uploadAvatar(bytes: ByteArray, contentType: String): Result<UserProfile> {
        if (!supabaseConfig.isConfigured) return Result.failure(unconfiguredError())
        return runSuspendCatching {
            val client = supabaseClientProvider.get()
            val userId = client.auth.currentUserOrNull()?.id
                ?: throw IllegalStateException("NOT_AUTHENTICATED")

            val extension = when {
                contentType.contains("png", ignoreCase = true) -> "png"
                contentType.contains("webp", ignoreCase = true) -> "webp"
                else -> "jpg"
            }
            val parsedContentType = runCatching { ContentType.parse(contentType) }
                .getOrDefault(ContentType.Image.JPEG)
            val objectPath = "$userId/avatar.$extension"

            val bucket = client.storage.from(AVATARS_BUCKET)
            bucket.upload(path = objectPath, data = bytes) {
                upsert = true
                this.contentType = parsedContentType
            }

            // Append version query param so Coil refreshes the cached image immediately.
            val publicUrl = "${bucket.publicUrl(objectPath)}?v=${System.currentTimeMillis()}"

            client.postgrest.from(PROFILES_TABLE)
                .update(buildJsonObject { put("avatar_url", publicUrl) }) {
                    filter { eq("id", userId) }
                    select()
                }
                .decodeSingle<ProfileDto>()
                .toDomain()
        }.mapUserError("Could not upload avatar. Confirm supabase/schema_phase3.sql has been run.")
    }

    override suspend fun touchLastSeen(): Result<Unit> {
        if (!supabaseConfig.isConfigured) return Result.success(Unit)
        return runSuspendCatching {
            val client = supabaseClientProvider.get()
            client.postgrest.rpc(RPC_TOUCH_LAST_SEEN)
            Unit
        }.onFailure { err ->
            Log.w(TAG, "touch_last_seen skipped (run supabase/schema_phase3.sql?)", err)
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
        const val TAG = "ProfileRepositoryImpl"
        const val PROFILES_TABLE = "profiles"
        const val AVATARS_BUCKET = "avatars"
        const val RPC_TOUCH_LAST_SEEN = "touch_last_seen"
    }
}

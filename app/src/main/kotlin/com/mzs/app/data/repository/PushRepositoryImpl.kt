package com.mzs.app.data.repository

import android.content.Context
import com.google.firebase.FirebaseApp
import com.google.firebase.messaging.FirebaseMessaging
import com.mzs.app.data.remote.MzsLogger
import com.mzs.app.data.remote.SupabaseConfig
import com.mzs.app.data.remote.runSuspendCatching
import com.mzs.app.domain.repository.PushRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.postgrest
import java.time.Instant
import javax.inject.Inject
import javax.inject.Provider
import javax.inject.Singleton
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

@Singleton
class PushRepositoryImpl @Inject constructor(
    @ApplicationContext private val context: Context,
    private val supabaseConfig: SupabaseConfig,
    private val supabaseClientProvider: Provider<SupabaseClient>,
) : PushRepository {

    override suspend fun saveToken(token: String): Result<Unit> {
        if (!supabaseConfig.isConfigured || token.isBlank()) return Result.success(Unit)
        return runSuspendCatching {
            val client = supabaseClientProvider.get()
            val userId = client.auth.currentUserOrNull()?.id ?: return@runSuspendCatching
            val payload = buildJsonObject {
                put("user_id", userId)
                put("token", token.trim())
                put("updated_at", Instant.now().toString())
            }
            client.postgrest.from(FCM_TOKENS_TABLE).upsert(payload) {
                onConflict = "user_id"
            }
            MzsLogger.d(TAG, "FCM token synced for current user")
        }.onFailure { err ->
            MzsLogger.w(TAG, "Could not sync FCM token (ensure schema_phase8.sql is applied)", err)
        }
    }

    override suspend fun refreshAndSyncCurrentToken(): Result<Unit> {
        if (!supabaseConfig.isConfigured) return Result.success(Unit)
        if (runCatching { FirebaseApp.getApps(context).isEmpty() }.getOrDefault(true)) {
            return Result.success(Unit)
        }
        return runSuspendCatching {
            val token = suspendCancellableCoroutine { cont ->
                FirebaseMessaging.getInstance().token
                    .addOnSuccessListener { if (cont.isActive) cont.resume(it) }
                    .addOnFailureListener { err -> if (cont.isActive) cont.resumeWithException(err) }
            }
            if (!token.isNullOrBlank()) {
                saveToken(token).getOrThrow()
            }
        }.onFailure { err ->
            MzsLogger.w(TAG, "FCM token fetch skipped", err)
        }
    }

    override suspend fun deleteCurrentToken(): Result<Unit> {
        if (!supabaseConfig.isConfigured) return Result.success(Unit)
        return runSuspendCatching {
            val client = supabaseClientProvider.get()
            val userId = client.auth.currentUserOrNull()?.id ?: return@runSuspendCatching
            client.postgrest.from(FCM_TOKENS_TABLE).delete {
                filter { eq("user_id", userId) }
            }
            MzsLogger.d(TAG, "FCM token removed on logout")
        }.onFailure { err ->
            MzsLogger.w(TAG, "FCM token cleanup failed during logout", err)
        }
    }

    private companion object {
        const val TAG = "PushRepositoryImpl"
        const val FCM_TOKENS_TABLE = "fcm_tokens"
    }
}

package com.mzs.app.data.repository

import com.mzs.app.data.remote.SupabaseConfig
import com.mzs.app.data.remote.SupabaseErrorMapper
import com.mzs.app.data.remote.runSuspendCatching
import com.mzs.app.di.ApplicationScope
import com.mzs.app.domain.model.AuthSessionState
import com.mzs.app.domain.model.SignUpResult
import com.mzs.app.domain.repository.AuthRepository
import com.mzs.app.domain.repository.PushRepository
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.providers.builtin.Email
import io.github.jan.supabase.auth.status.SessionStatus
import javax.inject.Inject
import javax.inject.Provider
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

@Singleton
class AuthRepositoryImpl @Inject constructor(
    private val supabaseConfig: SupabaseConfig,
    private val supabaseClientProvider: Provider<SupabaseClient>,
    private val pushRepository: PushRepository,
    @ApplicationScope private val applicationScope: CoroutineScope,
) : AuthRepository {

    private val _sessionState = MutableStateFlow<AuthSessionState>(
        if (supabaseConfig.isConfigured) {
            AuthSessionState.Loading
        } else {
            AuthSessionState.Unconfigured
        },
    )
    override val sessionState: StateFlow<AuthSessionState> = _sessionState.asStateFlow()

    init {
        if (supabaseConfig.isConfigured) {
            observeSessionStatus()
        }
    }

    private fun observeSessionStatus() {
        applicationScope.launch {
            val auth = supabaseClientProvider.get().auth
            auth.sessionStatus.collect { status ->
                _sessionState.value = status.toDomainState()
            }
        }
    }

    override suspend fun awaitInitialSession(): AuthSessionState {
        if (!supabaseConfig.isConfigured) {
            return AuthSessionState.Unconfigured
        }
        return withTimeoutOrNull(SESSION_INIT_TIMEOUT_MS) {
            sessionState.first { it !is AuthSessionState.Loading }
        } ?: AuthSessionState.Unauthenticated
    }

    override fun currentUserId(): String? {
        if (!supabaseConfig.isConfigured) return null
        return supabaseClientProvider.get().auth.currentUserOrNull()?.id
    }

    override suspend fun signIn(email: String, password: String): Result<Unit> {
        if (!supabaseConfig.isConfigured) {
            return Result.failure(unconfiguredError())
        }
        return runSuspendCatching {
            val auth = supabaseClientProvider.get().auth
            auth.signInWith(Email) {
                this.email = email.trim()
                this.password = password
            }
            applicationScope.launch { pushRepository.refreshAndSyncCurrentToken() }
        }.fold(
            onSuccess = { Result.success(Unit) },
            onFailure = { err ->
                Result.failure(
                    IllegalStateException(
                        SupabaseErrorMapper.toUserMessage(err, "Unable to sign in. Please try again."),
                        err,
                    ),
                )
            },
        )
    }

    override suspend fun signUp(
        displayName: String,
        email: String,
        password: String,
    ): Result<SignUpResult> {
        if (!supabaseConfig.isConfigured) {
            return Result.failure(unconfiguredError())
        }
        val cleanEmail = email.trim()
        val cleanName = displayName.trim()
        return runSuspendCatching {
            val auth = supabaseClientProvider.get().auth
            auth.signUpWith(Email) {
                this.email = cleanEmail
                this.password = password
                data = buildJsonObject {
                    put("display_name", cleanName)
                }
            }
            if (auth.currentSessionOrNull() != null) {
                applicationScope.launch { pushRepository.refreshAndSyncCurrentToken() }
                SignUpResult.SignedIn
            } else {
                SignUpResult.EmailConfirmationRequired(cleanEmail)
            }
        }.fold(
            onSuccess = { Result.success(it) },
            onFailure = { err ->
                Result.failure(
                    IllegalStateException(
                        SupabaseErrorMapper.toUserMessage(err, "Unable to create account. Please try again."),
                        err,
                    ),
                )
            },
        )
    }

    override suspend fun signOut(): Result<Unit> {
        if (!supabaseConfig.isConfigured) {
            return Result.success(Unit)
        }
        return runSuspendCatching {
            // Delete FCM token before signing out while auth.uid() is still valid for RLS.
            pushRepository.deleteCurrentToken()
            supabaseClientProvider.get().auth.signOut()
        }.fold(
            onSuccess = { Result.success(Unit) },
            onFailure = { err ->
                Result.failure(
                    IllegalStateException(
                        SupabaseErrorMapper.toUserMessage(err, "Unable to sign out right now."),
                        err,
                    ),
                )
            },
        )
    }

    private fun SessionStatus.toDomainState(): AuthSessionState = when (this) {
        is SessionStatus.Initializing -> AuthSessionState.Loading
        is SessionStatus.Authenticated -> {
            val user = session.user
            if (user != null) {
                AuthSessionState.Authenticated(
                    userId = user.id,
                    email = user.email,
                )
            } else {
                AuthSessionState.Unauthenticated
            }
        }
        is SessionStatus.NotAuthenticated -> AuthSessionState.Unauthenticated
        is SessionStatus.RefreshFailure -> {
            val user = supabaseClientProvider.get().auth.currentUserOrNull()
            if (user != null) {
                AuthSessionState.Authenticated(
                    userId = user.id,
                    email = user.email,
                )
            } else {
                AuthSessionState.Unauthenticated
            }
        }
    }

    private fun unconfiguredError(): IllegalStateException = IllegalStateException(
        "Supabase is not configured. Add SUPABASE_URL and SUPABASE_ANON_KEY to local.properties.",
    )

    private companion object {
        const val SESSION_INIT_TIMEOUT_MS = 5000L
    }
}

package com.mzs.app.domain.repository

import com.mzs.app.domain.model.AuthSessionState
import com.mzs.app.domain.model.SignUpResult
import kotlinx.coroutines.flow.StateFlow

interface AuthRepository {
    val sessionState: StateFlow<AuthSessionState>

    suspend fun awaitInitialSession(): AuthSessionState
    fun currentUserId(): String?
    suspend fun signIn(email: String, password: String): Result<Unit>
    suspend fun signUp(displayName: String, email: String, password: String): Result<SignUpResult>
    suspend fun signOut(): Result<Unit>
}

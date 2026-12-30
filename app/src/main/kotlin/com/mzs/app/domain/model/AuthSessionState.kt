package com.mzs.app.domain.model

sealed interface AuthSessionState {
    data object Loading : AuthSessionState
    data object Unconfigured : AuthSessionState
    data object Unauthenticated : AuthSessionState
    data class Authenticated(
        val userId: String,
        val email: String?,
    ) : AuthSessionState
}

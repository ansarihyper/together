package com.mzs.app.domain.model

sealed interface SignUpResult {
    data object SignedIn : SignUpResult
    data class EmailConfirmationRequired(val email: String) : SignUpResult
}

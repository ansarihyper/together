package com.mzs.app.ui.screens.login

enum class AuthMode {
    SignIn,
    SignUp,
}

data class LoginUiState(
    val mode: AuthMode = AuthMode.SignIn,
    val displayName: String = "",
    val email: String = "",
    val password: String = "",
    val displayNameError: String? = null,
    val emailError: String? = null,
    val passwordError: String? = null,
    val generalError: String? = null,
    val confirmationSentToEmail: String? = null,
    val isLoading: Boolean = false,
    val isSupabaseConfigured: Boolean = false,
    val supabaseHostLabel: String = "",
    val authenticatedIsPaired: Boolean? = null,
)

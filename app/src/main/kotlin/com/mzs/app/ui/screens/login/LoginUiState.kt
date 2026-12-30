package com.mzs.app.ui.screens.login

data class LoginUiState(
    val email: String = "",
    val password: String = "",
    val isSupabaseConfigured: Boolean = false,
    val supabaseHostLabel: String = "",
)

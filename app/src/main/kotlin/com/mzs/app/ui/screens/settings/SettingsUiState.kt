package com.mzs.app.ui.screens.settings

sealed interface SettingsEvent {
    data object LoggedOut : SettingsEvent
    data object Unpaired : SettingsEvent
}

data class SettingsUiState(
    val isLoading: Boolean = true,
    val displayName: String = "",
    val email: String = "",
    val avatarUrl: String? = null,
    val partnerName: String? = null,
    val roomCode: String? = null,
    val hasRoom: Boolean = false,
    val isUnpairing: Boolean = false,
    val isLoggingOut: Boolean = false,
    val showUnpairSheet: Boolean = false,
    val showLogoutSheet: Boolean = false,
    val errorMessage: String? = null,
    val event: SettingsEvent? = null,
)

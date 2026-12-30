package com.mzs.app.ui.screens.settings

sealed interface SettingsEvent {
    data object LoggedOut : SettingsEvent
    data object Unpaired : SettingsEvent
}

data class SettingsUiState(
    val isLoading: Boolean = true,
    val savedDisplayName: String = "",
    val editedDisplayName: String = "",
    val email: String = "",
    val avatarUrl: String? = null,
    val partnerName: String? = null,
    val roomCode: String? = null,
    val hasRoom: Boolean = false,
    val isSavingName: Boolean = false,
    val isUploadingAvatar: Boolean = false,
    val isUnpairing: Boolean = false,
    val isLoggingOut: Boolean = false,
    val showUnpairSheet: Boolean = false,
    val showLogoutSheet: Boolean = false,
    val nameError: String? = null,
    val successMessage: String? = null,
    val errorMessage: String? = null,
    val event: SettingsEvent? = null,
) {
    val canSaveDisplayName: Boolean
        get() = !isSavingName &&
            editedDisplayName.trim().length >= 2 &&
            editedDisplayName.trim() != savedDisplayName.trim()
}

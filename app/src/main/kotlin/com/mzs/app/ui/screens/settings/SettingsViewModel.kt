package com.mzs.app.ui.screens.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mzs.app.data.local.AppPreferences
import com.mzs.app.data.media.MovieSyncController
import com.mzs.app.domain.model.AuthSessionState
import com.mzs.app.domain.model.VideoQualityPreset
import com.mzs.app.domain.repository.AuthRepository
import com.mzs.app.domain.repository.ProfileRepository
import com.mzs.app.domain.repository.RoomRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val roomRepository: RoomRepository,
    private val profileRepository: ProfileRepository,
    private val appPreferences: AppPreferences,
    private val movieSyncController: MovieSyncController,
) : ViewModel() {

    private val _uiState = MutableStateFlow(SettingsUiState())
    val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            appPreferences.state.collect { prefs ->
                _uiState.update {
                    it.copy(
                        notifyChat = prefs.notifyChat,
                        notifyCalls = prefs.notifyCalls,
                        notifyMedia = prefs.notifyMedia,
                        videoQuality = prefs.videoQuality,
                        autoDuckingEnabled = prefs.autoDuckingEnabled,
                        hapticsEnabled = prefs.hapticsEnabled,
                    )
                }
            }
        }
        loadSettings()
    }

    fun loadSettings() {
        viewModelScope.launch {
            val session = authRepository.sessionState.value
            val email = (session as? AuthSessionState.Authenticated)?.email.orEmpty()
            _uiState.update { it.copy(isLoading = true, email = email, errorMessage = null) }

            val membershipResult = roomRepository.getCurrentRoomMembership()
            val membership = membershipResult.getOrNull()
            val fallbackProfile = if (membership == null) {
                profileRepository.getCurrentProfile().getOrNull()
            } else {
                null
            }

            val profileName = membership?.currentUser?.displayName
                ?: fallbackProfile?.displayName
                ?: email.substringBefore('@').ifBlank { "Member" }
            val avatarUrl = membership?.currentUser?.avatarUrl ?: fallbackProfile?.avatarUrl

            _uiState.update {
                it.copy(
                    isLoading = false,
                    savedDisplayName = profileName,
                    editedDisplayName = profileName,
                    avatarUrl = avatarUrl,
                    partnerName = membership?.partner?.displayName,
                    roomCode = membership?.room?.code,
                    hasRoom = membership != null,
                    errorMessage = membershipResult.exceptionOrNull()?.message,
                )
            }
        }
    }

    fun onDisplayNameChange(value: String) {
        _uiState.update {
            it.copy(
                editedDisplayName = value,
                nameError = null,
                successMessage = null,
                errorMessage = null,
            )
        }
    }

    fun saveDisplayName() {
        val cleaned = _uiState.value.editedDisplayName.trim()
        if (cleaned.length < 2) {
            _uiState.update { it.copy(nameError = "Display name must be at least 2 characters.") }
            return
        }
        if (_uiState.value.isSavingName) return

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isSavingName = true,
                    nameError = null,
                    successMessage = null,
                    errorMessage = null,
                )
            }
            profileRepository.updateDisplayName(cleaned)
                .onSuccess { updated ->
                    _uiState.update {
                        it.copy(
                            isSavingName = false,
                            savedDisplayName = updated.displayName,
                            editedDisplayName = updated.displayName,
                            successMessage = "Display name updated.",
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isSavingName = false,
                            errorMessage = err.message ?: "Unable to update display name.",
                        )
                    }
                }
        }
    }

    fun onAvatarEncoded(bytes: ByteArray) {
        if (_uiState.value.isUploadingAvatar) return
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isUploadingAvatar = true,
                    successMessage = null,
                    errorMessage = null,
                )
            }
            profileRepository.uploadAvatar(bytes, contentType = "image/jpeg")
                .onSuccess { updated ->
                    _uiState.update {
                        it.copy(
                            isUploadingAvatar = false,
                            avatarUrl = updated.avatarUrl,
                            successMessage = "Avatar updated.",
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isUploadingAvatar = false,
                            errorMessage = err.message ?: "Unable to upload avatar.",
                        )
                    }
                }
        }
    }

    fun onAvatarPickError(message: String) {
        _uiState.update { it.copy(errorMessage = message, isUploadingAvatar = false) }
    }

    fun setNotifyChat(enabled: Boolean) = appPreferences.setNotifyChat(enabled)
    fun setNotifyCalls(enabled: Boolean) = appPreferences.setNotifyCalls(enabled)
    fun setNotifyMedia(enabled: Boolean) = appPreferences.setNotifyMedia(enabled)
    fun setVideoQuality(preset: VideoQualityPreset) = appPreferences.setVideoQuality(preset)
    fun setHapticsEnabled(enabled: Boolean) = appPreferences.setHapticsEnabled(enabled)
    fun setAutoDuckingEnabled(enabled: Boolean) {
        appPreferences.setAutoDuckingEnabled(enabled)
        movieSyncController.setDuckingEnabled(enabled)
    }

    fun setUnpairSheetVisible(visible: Boolean) {
        _uiState.update { it.copy(showUnpairSheet = visible) }
    }

    fun setLogoutSheetVisible(visible: Boolean) {
        _uiState.update { it.copy(showLogoutSheet = visible) }
    }

    fun setAboutSheetVisible(visible: Boolean) {
        _uiState.update { it.copy(showAboutSheet = visible) }
    }

    fun confirmUnpair() {
        if (_uiState.value.isUnpairing) return
        viewModelScope.launch {
            _uiState.update { it.copy(isUnpairing = true, errorMessage = null) }
            roomRepository.unpairRoom()
                .onSuccess {
                    _uiState.update {
                        it.copy(
                            isUnpairing = false,
                            showUnpairSheet = false,
                            event = SettingsEvent.Unpaired,
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isUnpairing = false,
                            showUnpairSheet = false,
                            errorMessage = err.message ?: "Unable to unpair right now.",
                        )
                    }
                }
        }
    }

    fun confirmLogout() {
        if (_uiState.value.isLoggingOut) return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoggingOut = true, errorMessage = null) }
            authRepository.signOut()
                .onSuccess {
                    _uiState.update {
                        it.copy(
                            isLoggingOut = false,
                            showLogoutSheet = false,
                            event = SettingsEvent.LoggedOut,
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isLoggingOut = false,
                            showLogoutSheet = false,
                            errorMessage = err.message ?: "Unable to log out right now.",
                        )
                    }
                }
        }
    }

    fun onEventHandled() {
        _uiState.update { it.copy(event = null) }
    }
}

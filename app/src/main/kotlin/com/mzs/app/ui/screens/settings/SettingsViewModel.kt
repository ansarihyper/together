package com.mzs.app.ui.screens.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mzs.app.domain.model.AuthSessionState
import com.mzs.app.domain.repository.AuthRepository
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
) : ViewModel() {

    private val _uiState = MutableStateFlow(SettingsUiState())
    val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()

    init {
        loadSettings()
    }

    fun loadSettings() {
        viewModelScope.launch {
            val session = authRepository.sessionState.value
            val email = (session as? AuthSessionState.Authenticated)?.email.orEmpty()
            _uiState.update { it.copy(isLoading = true, email = email, errorMessage = null) }

            roomRepository.getCurrentRoomMembership()
                .onSuccess { membership ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            displayName = membership?.currentUser?.displayName
                                ?: email.substringBefore('@').ifBlank { "Member" },
                            avatarUrl = membership?.currentUser?.avatarUrl,
                            partnerName = membership?.partner?.displayName,
                            roomCode = membership?.room?.code,
                            hasRoom = membership != null,
                        )
                    }
                }
                .onFailure {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            displayName = email.substringBefore('@').ifBlank { "Member" },
                            hasRoom = false,
                        )
                    }
                }
        }
    }

    fun setUnpairSheetVisible(visible: Boolean) {
        _uiState.update { it.copy(showUnpairSheet = visible) }
    }

    fun setLogoutSheetVisible(visible: Boolean) {
        _uiState.update { it.copy(showLogoutSheet = visible) }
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

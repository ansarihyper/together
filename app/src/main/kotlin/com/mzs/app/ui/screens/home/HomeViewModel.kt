package com.mzs.app.ui.screens.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mzs.app.domain.repository.RoomRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val roomRepository: RoomRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(HomeUiState())
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    private var presenceJob: Job? = null
    private var roomUpdatesJob: Job? = null

    init {
        loadHome()
    }

    fun loadHome() {
        presenceJob?.cancel()
        roomUpdatesJob?.cancel()
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            roomRepository.getCurrentRoomMembership()
                .onSuccess { membership ->
                    val partner = membership?.partner
                    if (membership == null || !membership.room.isPaired || partner == null) {
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                isUnpairedRedirect = true,
                            )
                        }
                        return@onSuccess
                    }

                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = null,
                            currentUserName = membership.currentUser.displayName,
                            currentUserAvatarUrl = membership.currentUser.avatarUrl,
                            partnerName = partner.displayName,
                            partnerAvatarUrl = partner.avatarUrl,
                            roomCode = membership.room.code,
                        )
                    }

                    startPresence(
                        roomId = membership.room.id,
                        currentUserId = membership.currentUser.id,
                        partnerId = partner.id,
                    )
                    startRoomUpdates(membership.room.id)
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = err.message ?: "Unable to load your room.",
                        )
                    }
                }
        }
    }

    fun setSheetVisible(visible: Boolean) {
        _uiState.update { it.copy(isSheetVisible = visible) }
    }

    fun onUnpairedHandled() {
        _uiState.update { it.copy(isUnpairedRedirect = false) }
    }

    private fun startPresence(
        roomId: String,
        currentUserId: String,
        partnerId: String,
    ) {
        presenceJob?.cancel()
        presenceJob = viewModelScope.launch {
            roomRepository.observePartnerPresence(
                roomId = roomId,
                currentUserId = currentUserId,
                partnerId = partnerId,
            )
                .catch { _uiState.update { state -> state.copy(isPartnerOnline = false) } }
                .collect { online ->
                    _uiState.update { it.copy(isPartnerOnline = online) }
                }
        }
    }

    private fun startRoomUpdates(roomId: String) {
        roomUpdatesJob?.cancel()
        roomUpdatesJob = viewModelScope.launch {
            roomRepository.observeRoomUpdates(roomId)
                .catch { /* Keep current view; pull/retry available */ }
                .collect { updated ->
                    if (updated == null || !updated.isPaired) {
                        _uiState.update { it.copy(isUnpairedRedirect = true) }
                    }
                }
        }
    }

    override fun onCleared() {
        presenceJob?.cancel()
        roomUpdatesJob?.cancel()
        super.onCleared()
    }
}

package com.mzs.app.ui.screens.pair

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mzs.app.domain.repository.RoomRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@HiltViewModel
class PairViewModel @Inject constructor(
    private val roomRepository: RoomRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(PairUiState())
    val uiState: StateFlow<PairUiState> = _uiState.asStateFlow()

    private var roomObserverJob: Job? = null

    init {
        loadRoomState()
    }

    fun loadRoomState() {
        roomObserverJob?.cancel()
        viewModelScope.launch {
            _uiState.update { it.copy(mode = PairUiMode.Loading, actionError = null, joinError = null) }
            roomRepository.getCurrentRoomMembership()
                .onSuccess { membership ->
                    when {
                        membership == null -> {
                            _uiState.update { it.copy(mode = PairUiMode.Choose) }
                        }
                        membership.room.isPaired -> {
                            val partnerName = membership.partner?.displayName ?: "your partner"
                            _uiState.update { it.copy(mode = PairUiMode.Connected(partnerName)) }
                        }
                        else -> {
                            _uiState.update { it.copy(mode = PairUiMode.WaitingForPartner(membership.room)) }
                            startObservingRoom(membership.room.id)
                        }
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            mode = PairUiMode.Error(err.message ?: "Unable to check your room status."),
                        )
                    }
                }
        }
    }

    fun onCreateRoomClick() {
        if (_uiState.value.isSubmitting) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, actionError = null) }
            roomRepository.createRoom()
                .onSuccess { room ->
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            mode = PairUiMode.WaitingForPartner(room),
                        )
                    }
                    startObservingRoom(room.id)
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            actionError = err.message ?: "Could not create room.",
                        )
                    }
                }
        }
    }

    fun onShowJoinInput() {
        _uiState.update {
            it.copy(
                mode = PairUiMode.JoinInput,
                joinCode = "",
                joinError = null,
                actionError = null,
            )
        }
    }

    fun onBackToChoose() {
        _uiState.update {
            it.copy(
                mode = PairUiMode.Choose,
                joinError = null,
                actionError = null,
            )
        }
    }

    fun onJoinCodeChange(raw: String) {
        val digitsOnly = raw.filter(Char::isDigit).take(CODE_LENGTH)
        _uiState.update {
            it.copy(
                joinCode = digitsOnly,
                joinError = null,
            )
        }
    }

    fun onJoinRoomSubmit() {
        val state = _uiState.value
        if (state.isSubmitting) return

        val code = state.joinCode
        if (code.length != CODE_LENGTH || !code.all(Char::isDigit)) {
            _uiState.update { it.copy(joinError = "Enter all 6 digits of your partner's code.") }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, joinError = null) }
            roomRepository.joinRoomByCode(code)
                .onSuccess { membership ->
                    val partnerName = membership.partner?.displayName ?: "your partner"
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            mode = PairUiMode.Connected(partnerName),
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            joinError = err.message ?: "Could not join room.",
                        )
                    }
                }
        }
    }

    fun onCancelRoom() {
        if (_uiState.value.isCancelling) return
        roomObserverJob?.cancel()
        viewModelScope.launch {
            _uiState.update { it.copy(isCancelling = true, actionError = null) }
            roomRepository.unpairRoom()
                .onSuccess {
                    _uiState.update {
                        it.copy(
                            isCancelling = false,
                            mode = PairUiMode.Choose,
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isCancelling = false,
                            actionError = err.message ?: "Could not cancel room.",
                        )
                    }
                }
        }
    }

    private fun startObservingRoom(roomId: String) {
        roomObserverJob?.cancel()
        roomObserverJob = viewModelScope.launch {
            roomRepository.observeRoomUpdates(roomId)
                .catch { /* Keep waiting screen active; user can pull/retry if offline */ }
                .collect { updatedRoom ->
                    when {
                        updatedRoom == null -> {
                            _uiState.update { it.copy(mode = PairUiMode.Choose) }
                        }
                        updatedRoom.isPaired -> {
                            // Fetch partner's profile name now that RLS grants access to partner profile.
                            val partnerName = roomRepository.getCurrentRoomMembership()
                                .getOrNull()
                                ?.partner
                                ?.displayName
                                ?: "your partner"
                            delay(250L)
                            _uiState.update { it.copy(mode = PairUiMode.Connected(partnerName)) }
                            roomObserverJob?.cancel()
                        }
                    }
                }
        }
    }

    override fun onCleared() {
        roomObserverJob?.cancel()
        super.onCleared()
    }

    companion object {
        const val CODE_LENGTH = 6
    }
}

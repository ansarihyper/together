package com.mzs.app.ui.screens.splash

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mzs.app.domain.model.AuthSessionState
import com.mzs.app.domain.repository.AuthRepository
import com.mzs.app.domain.repository.RoomRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@HiltViewModel
class SplashViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val roomRepository: RoomRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(SplashUiState())
    val uiState: StateFlow<SplashUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            val startedAt = System.currentTimeMillis()
            val session = authRepository.awaitInitialSession()

            val next = when (session) {
                is AuthSessionState.Authenticated -> {
                    val membership = roomRepository.getCurrentRoomMembership().getOrNull()
                    if (membership?.room?.isPaired == true) {
                        SplashDestination.Home
                    } else {
                        SplashDestination.Pair
                    }
                }
                AuthSessionState.Unauthenticated,
                AuthSessionState.Unconfigured,
                AuthSessionState.Loading,
                -> SplashDestination.Login
            }

            val elapsed = System.currentTimeMillis() - startedAt
            val remaining = MIN_SPLASH_MS - elapsed
            if (remaining > 0L) {
                delay(remaining)
            }
            _uiState.update { it.copy(destination = next) }
        }
    }

    private companion object {
        const val MIN_SPLASH_MS = 950L
    }
}

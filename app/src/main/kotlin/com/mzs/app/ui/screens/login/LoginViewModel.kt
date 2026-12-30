package com.mzs.app.ui.screens.login

import android.util.Patterns
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mzs.app.domain.model.SignUpResult
import com.mzs.app.domain.repository.AppConfigRepository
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
class LoginViewModel @Inject constructor(
    appConfigRepository: AppConfigRepository,
    private val authRepository: AuthRepository,
    private val roomRepository: RoomRepository,
) : ViewModel() {

    private val configStatus = appConfigRepository.getConfigStatus()

    private val _uiState = MutableStateFlow(
        LoginUiState(
            isSupabaseConfigured = configStatus.isSupabaseConfigured,
            supabaseHostLabel = configStatus.supabaseHostLabel,
        ),
    )
    val uiState: StateFlow<LoginUiState> = _uiState.asStateFlow()

    fun onModeChange(mode: AuthMode) {
        _uiState.update {
            it.copy(
                mode = mode,
                displayNameError = null,
                emailError = null,
                passwordError = null,
                generalError = null,
                confirmationSentToEmail = null,
            )
        }
    }

    fun onDisplayNameChange(value: String) {
        _uiState.update { it.copy(displayName = value, displayNameError = null, generalError = null) }
    }

    fun onEmailChange(value: String) {
        _uiState.update { it.copy(email = value, emailError = null, generalError = null) }
    }

    fun onPasswordChange(value: String) {
        _uiState.update { it.copy(password = value, passwordError = null, generalError = null) }
    }

    fun onSubmit() {
        val state = _uiState.value
        if (state.isLoading) return

        val nameErr = if (state.mode == AuthMode.SignUp && state.displayName.trim().length < 2) {
            "Enter a display name (at least 2 characters)."
        } else {
            null
        }
        val emailTrimmed = state.email.trim()
        val emailErr = when {
            emailTrimmed.isEmpty() -> "Email is required."
            !Patterns.EMAIL_ADDRESS.matcher(emailTrimmed).matches() -> "Enter a valid email address."
            else -> null
        }
        val passErr = when {
            state.password.isEmpty() -> "Password is required."
            state.password.length < 6 -> "Password must be at least 6 characters."
            else -> null
        }

        if (nameErr != null || emailErr != null || passErr != null) {
            _uiState.update {
                it.copy(
                    displayNameError = nameErr,
                    emailError = emailErr,
                    passwordError = passErr,
                )
            }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, generalError = null, confirmationSentToEmail = null) }

            when (state.mode) {
                AuthMode.SignIn -> {
                    authRepository.signIn(emailTrimmed, state.password)
                        .onSuccess { routeAfterAuth() }
                        .onFailure { err ->
                            _uiState.update {
                                it.copy(
                                    isLoading = false,
                                    generalError = err.message ?: "Unable to sign in.",
                                )
                            }
                        }
                }
                AuthMode.SignUp -> {
                    authRepository.signUp(state.displayName.trim(), emailTrimmed, state.password)
                        .onSuccess { result ->
                            when (result) {
                                SignUpResult.SignedIn -> routeAfterAuth()
                                is SignUpResult.EmailConfirmationRequired -> {
                                    _uiState.update {
                                        it.copy(
                                            isLoading = false,
                                            confirmationSentToEmail = result.email,
                                            mode = AuthMode.SignIn,
                                            password = "",
                                        )
                                    }
                                }
                            }
                        }
                        .onFailure { err ->
                            _uiState.update {
                                it.copy(
                                    isLoading = false,
                                    generalError = err.message ?: "Unable to create account.",
                                )
                            }
                        }
                }
            }
        }
    }

    fun onNavigationHandled() {
        _uiState.update { it.copy(authenticatedIsPaired = null) }
    }

    private suspend fun routeAfterAuth() {
        val isPaired = roomRepository.getCurrentRoomMembership().getOrNull()?.room?.isPaired == true
        _uiState.update {
            it.copy(
                isLoading = false,
                authenticatedIsPaired = isPaired,
            )
        }
    }
}

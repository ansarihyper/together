package com.mzs.app.ui.screens.login

import androidx.lifecycle.ViewModel
import com.mzs.app.domain.repository.AppConfigRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

@HiltViewModel
class LoginViewModel @Inject constructor(
    appConfigRepository: AppConfigRepository,
) : ViewModel() {

    private val configStatus = appConfigRepository.getConfigStatus()

    private val _uiState = MutableStateFlow(
        LoginUiState(
            isSupabaseConfigured = configStatus.isSupabaseConfigured,
            supabaseHostLabel = configStatus.supabaseHostLabel,
        ),
    )
    val uiState: StateFlow<LoginUiState> = _uiState.asStateFlow()

    fun onEmailChange(value: String) {
        _uiState.update { it.copy(email = value) }
    }

    fun onPasswordChange(value: String) {
        _uiState.update { it.copy(password = value) }
    }
}

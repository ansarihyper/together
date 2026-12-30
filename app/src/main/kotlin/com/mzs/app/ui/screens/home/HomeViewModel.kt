package com.mzs.app.ui.screens.home

import androidx.lifecycle.ViewModel
import com.mzs.app.domain.repository.AppConfigRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

@HiltViewModel
class HomeViewModel @Inject constructor(
    appConfigRepository: AppConfigRepository,
) : ViewModel() {

    private val configStatus = appConfigRepository.getConfigStatus()

    private val _uiState = MutableStateFlow(
        HomeUiState(
            isSupabaseConfigured = configStatus.isSupabaseConfigured,
            supabaseHostLabel = configStatus.supabaseHostLabel,
        ),
    )
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    fun setSheetVisible(visible: Boolean) {
        _uiState.update { it.copy(isSheetVisible = visible) }
    }
}

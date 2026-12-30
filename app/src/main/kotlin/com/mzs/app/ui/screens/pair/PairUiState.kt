package com.mzs.app.ui.screens.pair

import com.mzs.app.domain.model.Room

sealed interface PairUiMode {
    data object Loading : PairUiMode
    data object Choose : PairUiMode
    data object JoinInput : PairUiMode
    data class WaitingForPartner(val room: Room) : PairUiMode
    data class Connected(val partnerName: String) : PairUiMode
    data class Error(val message: String) : PairUiMode
}

data class PairUiState(
    val mode: PairUiMode = PairUiMode.Loading,
    val joinCode: String = "",
    val joinError: String? = null,
    val actionError: String? = null,
    val isSubmitting: Boolean = false,
    val isCancelling: Boolean = false,
)

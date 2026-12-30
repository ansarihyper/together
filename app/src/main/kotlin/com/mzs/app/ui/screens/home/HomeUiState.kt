package com.mzs.app.ui.screens.home

data class HomeUiState(
    val isLoading: Boolean = true,
    val errorMessage: String? = null,
    val isUnpairedRedirect: Boolean = false,
    val currentUserName: String = "",
    val currentUserAvatarUrl: String? = null,
    val partnerName: String = "",
    val partnerAvatarUrl: String? = null,
    val roomCode: String = "",
    val isPartnerOnline: Boolean = false,
    val isSheetVisible: Boolean = false,
)

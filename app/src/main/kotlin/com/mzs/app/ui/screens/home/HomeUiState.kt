package com.mzs.app.ui.screens.home

data class HomeUiState(
    val isSheetVisible: Boolean = false,
    val isSupabaseConfigured: Boolean = false,
    val supabaseHostLabel: String = "",
)

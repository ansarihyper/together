package com.mzs.app.ui.screens.splash

sealed interface SplashDestination {
    data object Login : SplashDestination
    data object Pair : SplashDestination
    data object Home : SplashDestination
}

data class SplashUiState(
    val destination: SplashDestination? = null,
)

package com.mzs.app.ui.navigation

import kotlinx.serialization.Serializable

sealed interface MzsRoute {
    @Serializable
    data object Splash : MzsRoute

    @Serializable
    data object Login : MzsRoute

    @Serializable
    data object Pair : MzsRoute

    @Serializable
    data object Home : MzsRoute

    @Serializable
    data object Settings : MzsRoute
}

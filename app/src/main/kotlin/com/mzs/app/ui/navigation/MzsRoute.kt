package com.mzs.app.ui.navigation

import kotlinx.serialization.Serializable

sealed interface MzsRoute {
    // Top-level flow routes
    @Serializable
    data object Splash : MzsRoute

    @Serializable
    data object Login : MzsRoute

    @Serializable
    data object Pair : MzsRoute

    @Serializable
    data object PairSettings : MzsRoute

    @Serializable
    data object Main : MzsRoute

    // 4-tab main shell routes
    @Serializable
    data object HomeTab : MzsRoute

    @Serializable
    data object ChatTab : MzsRoute

    @Serializable
    data object TogetherTab : MzsRoute

    @Serializable
    data object SettingsTab : MzsRoute

    // Dedicated sub-routes launched from Home / Together
    @Serializable
    data object WatchMovie : MzsRoute

    @Serializable
    data object MovieHub : MzsRoute

    @Serializable
    data object MoviePlayer : MzsRoute

    @Serializable
    data object ListenMusic : MzsRoute

    @Serializable
    data object NowPlaying : MzsRoute

    @Serializable
    data object MusicLibrary : MzsRoute

    @Serializable
    data object VideoCall : MzsRoute

    @Serializable
    data class Call(
        val type: String = "video",
        val autoStart: Boolean = true,
    ) : MzsRoute
}

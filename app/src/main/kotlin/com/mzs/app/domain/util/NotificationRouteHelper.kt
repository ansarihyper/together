package com.mzs.app.domain.util

import com.mzs.app.domain.model.PushType
import com.mzs.app.domain.model.UserPreferences

object NotificationRouteHelper {

    const val SCREEN_HOME = "home"
    const val SCREEN_CHAT = "chat"
    const val SCREEN_CALL = "call"
    const val SCREEN_MOVIE = "movie"
    const val SCREEN_MUSIC = "music"
    const val SCREEN_SETTINGS = "settings"

    const val ROUTE_CHAT = "chat"
    const val ROUTE_INCOMING_CALL = "incoming_call"
    const val ROUTE_MOVIE = "movie"
    const val ROUTE_MUSIC = "music"

    /**
     * Suppresses notifications when disabled in user preferences OR when the user
     * is already looking at that exact screen in the foreground.
     */
    fun shouldShowNotification(
        type: PushType,
        prefs: UserPreferences,
        isAppInForeground: Boolean,
        activeScreen: String,
    ): Boolean {
        val enabled = when (type) {
            PushType.CHAT_MESSAGE -> prefs.notifyChat
            PushType.INCOMING_CALL, PushType.MISSED_CALL -> prefs.notifyCalls
            PushType.WATCH_STARTED, PushType.SONG_STARTED -> prefs.notifyMedia
        }
        if (!enabled) return false

        if (!isAppInForeground) return true

        return when (type) {
            PushType.CHAT_MESSAGE -> activeScreen != SCREEN_CHAT
            PushType.INCOMING_CALL -> activeScreen != SCREEN_CALL
            PushType.MISSED_CALL -> activeScreen != SCREEN_CHAT && activeScreen != SCREEN_CALL
            PushType.WATCH_STARTED -> activeScreen != SCREEN_MOVIE
            PushType.SONG_STARTED -> activeScreen != SCREEN_MUSIC
        }
    }

    fun targetRouteFor(type: PushType): String = when (type) {
        PushType.CHAT_MESSAGE, PushType.MISSED_CALL -> ROUTE_CHAT
        PushType.INCOMING_CALL -> ROUTE_INCOMING_CALL
        PushType.WATCH_STARTED -> ROUTE_MOVIE
        PushType.SONG_STARTED -> ROUTE_MUSIC
    }
}

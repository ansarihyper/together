package com.mzs.app.domain.util

import com.mzs.app.domain.model.PushType
import com.mzs.app.domain.model.UserPreferences
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NotificationRouteHelperTest {

    @Test
    fun shouldShowNotification_suppressesWhenUserViewingSameScreenInForeground() {
        val prefs = UserPreferences()
        assertFalse(
            NotificationRouteHelper.shouldShowNotification(
                type = PushType.CHAT_MESSAGE,
                prefs = prefs,
                isAppInForeground = true,
                activeScreen = NotificationRouteHelper.SCREEN_CHAT,
            ),
        )
        assertTrue(
            NotificationRouteHelper.shouldShowNotification(
                type = PushType.CHAT_MESSAGE,
                prefs = prefs,
                isAppInForeground = true,
                activeScreen = NotificationRouteHelper.SCREEN_HOME,
            ),
        )
        assertFalse(
            NotificationRouteHelper.shouldShowNotification(
                type = PushType.INCOMING_CALL,
                prefs = prefs,
                isAppInForeground = true,
                activeScreen = NotificationRouteHelper.SCREEN_CALL,
            ),
        )
        assertFalse(
            NotificationRouteHelper.shouldShowNotification(
                type = PushType.WATCH_STARTED,
                prefs = prefs,
                isAppInForeground = true,
                activeScreen = NotificationRouteHelper.SCREEN_MOVIE,
            ),
        )
        assertFalse(
            NotificationRouteHelper.shouldShowNotification(
                type = PushType.SONG_STARTED,
                prefs = prefs,
                isAppInForeground = true,
                activeScreen = NotificationRouteHelper.SCREEN_MUSIC,
            ),
        )
    }

    @Test
    fun shouldShowNotification_respectsPreferencesAndBackground() {
        val mutedChat = UserPreferences(notifyChat = false, notifyCalls = false, notifyMedia = false)
        assertFalse(
            NotificationRouteHelper.shouldShowNotification(
                type = PushType.CHAT_MESSAGE,
                prefs = mutedChat,
                isAppInForeground = false,
                activeScreen = NotificationRouteHelper.SCREEN_HOME,
            ),
        )
        assertFalse(
            NotificationRouteHelper.shouldShowNotification(
                type = PushType.INCOMING_CALL,
                prefs = mutedChat,
                isAppInForeground = false,
                activeScreen = NotificationRouteHelper.SCREEN_HOME,
            ),
        )
        assertTrue(
            NotificationRouteHelper.shouldShowNotification(
                type = PushType.WATCH_STARTED,
                prefs = UserPreferences(notifyMedia = true),
                isAppInForeground = false,
                activeScreen = NotificationRouteHelper.SCREEN_MOVIE,
            ),
        )
    }

    @Test
    fun targetRouteFor_mapsEveryPushType() {
        assertEquals(NotificationRouteHelper.ROUTE_CHAT, NotificationRouteHelper.targetRouteFor(PushType.CHAT_MESSAGE))
        assertEquals(NotificationRouteHelper.ROUTE_CHAT, NotificationRouteHelper.targetRouteFor(PushType.MISSED_CALL))
        assertEquals(NotificationRouteHelper.ROUTE_INCOMING_CALL, NotificationRouteHelper.targetRouteFor(PushType.INCOMING_CALL))
        assertEquals(NotificationRouteHelper.ROUTE_MOVIE, NotificationRouteHelper.targetRouteFor(PushType.WATCH_STARTED))
        assertEquals(NotificationRouteHelper.ROUTE_MUSIC, NotificationRouteHelper.targetRouteFor(PushType.SONG_STARTED))
    }
}

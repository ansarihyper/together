package com.mzs.app.data.remote

import com.mzs.app.domain.util.NotificationRouteHelper
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Tracks foreground state, currently visible screen (for push suppression), and
 * pending notification tap routes (deep links inside MainScreen).
 */
@Singleton
class ForegroundScreenTracker @Inject constructor() {
    @Volatile
    var isAppInForeground: Boolean = false
        private set

    @Volatile
    var activeScreen: String = NotificationRouteHelper.SCREEN_HOME
        private set

    private val _pendingRoute = MutableStateFlow<String?>(null)
    val pendingRoute: StateFlow<String?> = _pendingRoute.asStateFlow()

    fun setAppInForeground(foreground: Boolean) {
        isAppInForeground = foreground
    }

    fun setActiveScreen(screen: String) {
        activeScreen = screen
    }

    fun enqueueRoute(route: String?) {
        if (!route.isNullOrBlank()) {
            _pendingRoute.value = route
        }
    }

    fun consumePendingRoute() {
        _pendingRoute.value = null
    }
}

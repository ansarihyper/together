package com.mzs.app.data.remote

import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import com.mzs.app.data.local.AppPreferences
import com.mzs.app.di.ApplicationScope
import com.mzs.app.domain.model.PushPayload
import com.mzs.app.domain.model.PushType
import com.mzs.app.domain.repository.PushRepository
import com.mzs.app.domain.util.NotificationRouteHelper
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

@AndroidEntryPoint
class MzsMessagingService : FirebaseMessagingService() {

    @Inject
    lateinit var pushRepository: PushRepository

    @Inject
    lateinit var notificationHelper: MzsNotificationHelper

    @Inject
    lateinit var appPreferences: AppPreferences

    @Inject
    lateinit var foregroundScreenTracker: ForegroundScreenTracker

    @Inject
    @ApplicationScope
    lateinit var appScope: CoroutineScope

    @Suppress("OVERRIDE_DEPRECATION")
    override fun onNewToken(token: String) {
        super.onNewToken(token)
        appScope.launch {
            pushRepository.saveToken(token)
        }
    }

    override fun onMessageReceived(message: RemoteMessage) {
        super.onMessageReceived(message)
        val data = message.data
        val type = PushType.fromWire(data["type"]) ?: return
        val payload = PushPayload(
            type = type,
            roomId = data["room_id"].orEmpty(),
            title = data["title"].orEmpty().ifBlank { "MZS" },
            body = data["body"].orEmpty(),
            senderName = data["sender_name"].orEmpty().ifBlank { "Partner" },
            messageId = data["message_id"].orEmpty(),
            callSessionId = data["call_session_id"].orEmpty(),
            callType = data["call_type"].orEmpty().ifBlank { "video" },
        )

        val shouldShow = NotificationRouteHelper.shouldShowNotification(
            type = payload.type,
            prefs = appPreferences.state.value,
            isAppInForeground = foregroundScreenTracker.isAppInForeground,
            activeScreen = foregroundScreenTracker.activeScreen,
        )
        if (!shouldShow) {
            MzsLogger.d(TAG, "Suppressed ${payload.type} notification (foreground or disabled)")
            return
        }

        notificationHelper.showNotification(payload)
    }

    private companion object {
        const val TAG = "MzsMessagingService"
    }
}

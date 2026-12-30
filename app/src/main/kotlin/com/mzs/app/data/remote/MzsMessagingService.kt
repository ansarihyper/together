package com.mzs.app.data.remote

import android.util.Log
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage

/**
 * Push-notification-only FCM stub. Token syncing and notification display
 * will be wired in a later phase once Firebase config is added.
 */
class MzsMessagingService : FirebaseMessagingService() {

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        Log.d(TAG, "FCM token refreshed")
    }

    override fun onMessageReceived(message: RemoteMessage) {
        super.onMessageReceived(message)
        Log.d(TAG, "FCM message received from=${message.from}")
    }

    private companion object {
        const val TAG = "MzsMessagingService"
    }
}

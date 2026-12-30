package com.mzs.app.data.remote

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.RemoteInput
import androidx.core.content.ContextCompat
import com.mzs.app.MainActivity
import com.mzs.app.R
import com.mzs.app.domain.model.PushPayload
import com.mzs.app.domain.model.PushType
import com.mzs.app.domain.util.NotificationRouteHelper
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class MzsNotificationHelper @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    fun ensureChannels() {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        val chatChannel = NotificationChannel(
            CHANNEL_CHAT,
            "Chat Messages",
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = "New messages and missed calls from your partner"
            enableVibration(true)
        }

        val ringtoneUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
        val callChannel = NotificationChannel(
            CHANNEL_CALLS,
            "Incoming Calls",
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = "Incoming voice and video calls"
            enableVibration(true)
            vibrationPattern = longArrayOf(0L, 650L, 500L, 650L)
            setSound(
                ringtoneUri,
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_NOTIFICATION_RINGTONE)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build(),
            )
            lockscreenVisibility = NotificationCompat.VISIBILITY_PUBLIC
        }

        val mediaChannel = NotificationChannel(
            CHANNEL_MEDIA,
            "Watch & Listen Together",
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = "When your partner starts a movie or shares a song"
        }

        manager.createNotificationChannels(listOf(chatChannel, callChannel, mediaChannel))
    }

    fun showNotification(payload: PushPayload) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }

        ensureChannels()
        val notification = when (payload.type) {
            PushType.CHAT_MESSAGE -> buildChatNotification(payload)
            PushType.INCOMING_CALL -> buildIncomingCallNotification(payload)
            PushType.MISSED_CALL -> buildMissedCallNotification(payload)
            PushType.WATCH_STARTED, PushType.SONG_STARTED -> buildMediaNotification(payload)
        }

        val notifId = when (payload.type) {
            PushType.INCOMING_CALL -> NOTIF_ID_CALL
            PushType.CHAT_MESSAGE -> NOTIF_ID_CHAT
            PushType.MISSED_CALL -> NOTIF_ID_MISSED_CALL
            PushType.WATCH_STARTED, PushType.SONG_STARTED -> NOTIF_ID_MEDIA
        }

        runCatching {
            NotificationManagerCompat.from(context).notify(notifId, notification)
        }.onFailure { err ->
            MzsLogger.w(TAG, "Failed posting notification", err)
        }
    }

    fun cancelCallNotification() {
        NotificationManagerCompat.from(context).cancel(NOTIF_ID_CALL)
    }

    private fun buildChatNotification(payload: PushPayload) =
        NotificationCompat.Builder(context, CHANNEL_CHAT)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(payload.title)
            .setContentText(payload.body)
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(openRoutePendingIntent(NotificationRouteHelper.ROUTE_CHAT, 101))
            .addAction(buildReplyAction(payload))
            .build()

    private fun buildReplyAction(payload: PushPayload): NotificationCompat.Action {
        val remoteInput = RemoteInput.Builder(KEY_REPLY_TEXT)
            .setLabel("Reply to ${payload.senderName}")
            .build()
        val replyIntent = Intent(context, MzsNotificationActionReceiver::class.java).apply {
            action = ACTION_REPLY_CHAT
            putExtra(EXTRA_ROOM_ID, payload.roomId)
            putExtra(EXTRA_NOTIFICATION_ID, NOTIF_ID_CHAT)
        }
        val pending = PendingIntent.getBroadcast(
            context,
            201,
            replyIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE,
        )
        return NotificationCompat.Action.Builder(
            android.R.drawable.ic_menu_send,
            "Reply",
            pending,
        ).addRemoteInput(remoteInput).build()
    }

    private fun buildIncomingCallNotification(payload: PushPayload): android.app.Notification {
        val fullScreenIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_DEEP_LINK_ROUTE, NotificationRouteHelper.ROUTE_INCOMING_CALL)
            putExtra(EXTRA_CALL_SESSION_ID, payload.callSessionId)
            putExtra(EXTRA_CALL_TYPE, payload.callType)
        }
        val fullScreenPending = PendingIntent.getActivity(
            context,
            301,
            fullScreenIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val acceptIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_DEEP_LINK_ROUTE, NotificationRouteHelper.ROUTE_INCOMING_CALL)
            putExtra(EXTRA_CALL_ACCEPT_NOW, true)
            putExtra(EXTRA_CALL_SESSION_ID, payload.callSessionId)
            putExtra(EXTRA_CALL_TYPE, payload.callType)
        }
        val acceptPending = PendingIntent.getActivity(
            context,
            302,
            acceptIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val declineIntent = Intent(context, MzsNotificationActionReceiver::class.java).apply {
            action = ACTION_DECLINE_CALL
            putExtra(EXTRA_CALL_SESSION_ID, payload.callSessionId)
            putExtra(EXTRA_NOTIFICATION_ID, NOTIF_ID_CALL)
        }
        val declinePending = PendingIntent.getBroadcast(
            context,
            303,
            declineIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        return NotificationCompat.Builder(context, CHANNEL_CALLS)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(payload.senderName)
            .setContentText(payload.body.ifBlank { "Incoming call" })
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setOngoing(true)
            .setAutoCancel(false)
            .setFullScreenIntent(fullScreenPending, true)
            .setContentIntent(fullScreenPending)
            .addAction(0, "Decline", declinePending)
            .addAction(0, "Accept", acceptPending)
            .build()
    }

    private fun buildMissedCallNotification(payload: PushPayload) =
        NotificationCompat.Builder(context, CHANNEL_CHAT)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("Missed call")
            .setContentText("${payload.senderName} · ${payload.body}")
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(openRoutePendingIntent(NotificationRouteHelper.ROUTE_CHAT, 102))
            .build()

    private fun buildMediaNotification(payload: PushPayload) =
        NotificationCompat.Builder(context, CHANNEL_MEDIA)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(payload.title)
            .setContentText(payload.body)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(
                openRoutePendingIntent(
                    NotificationRouteHelper.targetRouteFor(payload.type),
                    if (payload.type == PushType.WATCH_STARTED) 103 else 104,
                ),
            )
            .build()

    private fun openRoutePendingIntent(route: String, requestCode: Int): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_DEEP_LINK_ROUTE, route)
        }
        return PendingIntent.getActivity(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    companion object {
        private const val TAG = "MzsNotificationHelper"
        const val CHANNEL_CHAT = "mzs_chat"
        const val CHANNEL_CALLS = "mzs_calls"
        const val CHANNEL_MEDIA = "mzs_media"

        const val NOTIF_ID_CHAT = 8001
        const val NOTIF_ID_CALL = 8002
        const val NOTIF_ID_MISSED_CALL = 8003
        const val NOTIF_ID_MEDIA = 8004

        const val KEY_REPLY_TEXT = "mzs_reply_text"
        const val ACTION_REPLY_CHAT = "com.mzs.app.action.REPLY_CHAT"
        const val ACTION_DECLINE_CALL = "com.mzs.app.action.DECLINE_CALL"

        const val EXTRA_ROOM_ID = "room_id"
        const val EXTRA_NOTIFICATION_ID = "notification_id"
        const val EXTRA_DEEP_LINK_ROUTE = "mzs_deep_link_route"
        const val EXTRA_CALL_SESSION_ID = "call_session_id"
        const val EXTRA_CALL_TYPE = "call_type"
        const val EXTRA_CALL_ACCEPT_NOW = "call_accept_now"
    }
}

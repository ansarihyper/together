package com.mzs.app.data.media

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.mzs.app.MainActivity
import com.mzs.app.R

/**
 * Foreground service keeping LiveKit voice/video calls active while the app is backgrounded or in PiP.
 */
class MzsCallService : Service() {

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
                return START_NOT_STICKY
            }

            else -> {
                val partnerName = intent?.getStringExtra(EXTRA_PARTNER_NAME).orEmpty().ifBlank { "Partner" }
                val isVideo = intent?.getBooleanExtra(EXTRA_IS_VIDEO, true) ?: true
                ensureChannel()
                val notification = buildNotification(partnerName, isVideo)

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    val fgType = if (isVideo) {
                        ServiceInfo.FOREGROUND_SERVICE_TYPE_CAMERA or
                            ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
                    } else {
                        ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
                    }
                    runCatching { startForeground(NOTIFICATION_ID, notification, fgType) }
                        .onFailure {
                            runCatching {
                                startForeground(
                                    NOTIFICATION_ID,
                                    notification,
                                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE,
                                )
                            }
                        }
                } else {
                    startForeground(NOTIFICATION_ID, notification)
                }
            }
        }
        return START_NOT_STICKY
    }

    private fun ensureChannel() {
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Active Calls",
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = "Shows while you are in a voice or video call on MZS."
            setShowBadge(false)
        }
        manager.createNotificationChannel(channel)
    }

    private fun buildNotification(partnerName: String, isVideo: Boolean): Notification {
        val launchIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPending = PendingIntent.getActivity(
            this,
            0,
            launchIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

        val title = if (isVideo) "Video call with $partnerName" else "Voice call with $partnerName"
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle(title)
            .setContentText("Tap to return to call")
            .setSmallIcon(R.mipmap.ic_launcher)
            .setOngoing(true)
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setContentIntent(contentPending)
            .build()
    }

    companion object {
        private const val CHANNEL_ID = "mzs_active_calls"
        private const val NOTIFICATION_ID = 4070
        private const val ACTION_START = "com.mzs.app.action.CALL_START"
        private const val ACTION_STOP = "com.mzs.app.action.CALL_STOP"
        private const val EXTRA_PARTNER_NAME = "partner_name"
        private const val EXTRA_IS_VIDEO = "is_video"

        fun start(context: Context, partnerName: String, isVideo: Boolean) {
            val intent = Intent(context, MzsCallService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_PARTNER_NAME, partnerName)
                putExtra(EXTRA_IS_VIDEO, isVideo)
            }
            runCatching { ContextCompat.startForegroundService(context, intent) }
        }

        fun stop(context: Context) {
            val intent = Intent(context, MzsCallService::class.java).apply {
                action = ACTION_STOP
            }
            runCatching { context.stopService(intent) }
        }
    }
}

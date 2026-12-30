package com.mzs.app.data.remote

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.RemoteInput
import com.mzs.app.data.media.CallRinger
import com.mzs.app.domain.model.CallStatus
import com.mzs.app.domain.repository.AuthRepository
import com.mzs.app.domain.repository.CallRepository
import com.mzs.app.domain.repository.ChatRepository
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@AndroidEntryPoint
class MzsNotificationActionReceiver : BroadcastReceiver() {

    @Inject
    lateinit var authRepository: AuthRepository

    @Inject
    lateinit var chatRepository: ChatRepository

    @Inject
    lateinit var callRepository: CallRepository

    @Inject
    lateinit var callRinger: CallRinger

    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        val scope = CoroutineScope(Dispatchers.IO)

        scope.launch {
            try {
                when (intent.action) {
                    MzsNotificationHelper.ACTION_REPLY_CHAT -> {
                        val replyText = RemoteInput.getResultsFromIntent(intent)
                            ?.getCharSequence(MzsNotificationHelper.KEY_REPLY_TEXT)
                            ?.toString()
                            ?.trim()
                            .orEmpty()
                        val roomId = intent.getStringExtra(MzsNotificationHelper.EXTRA_ROOM_ID).orEmpty()
                        val userId = authRepository.currentUserId().orEmpty()
                        if (replyText.isNotBlank() && roomId.isNotBlank() && userId.isNotBlank()) {
                            chatRepository.sendTextMessage(roomId, userId, replyText, replyToId = null)
                        }
                        val notifId = intent.getIntExtra(
                            MzsNotificationHelper.EXTRA_NOTIFICATION_ID,
                            MzsNotificationHelper.NOTIF_ID_CHAT,
                        )
                        NotificationManagerCompat.from(context).cancel(notifId)
                    }

                    MzsNotificationHelper.ACTION_DECLINE_CALL -> {
                        callRinger.stopRinging()
                        val sessionId = intent.getStringExtra(MzsNotificationHelper.EXTRA_CALL_SESSION_ID).orEmpty()
                        if (sessionId.isNotBlank()) {
                            callRepository.updateCallStatus(sessionId, CallStatus.ENDED, markEndedNow = true)
                        }
                        NotificationManagerCompat.from(context).cancel(MzsNotificationHelper.NOTIF_ID_CALL)
                    }
                }
            } catch (err: Exception) {
                MzsLogger.w(TAG, "Notification action failed", err)
            } finally {
                pending.finish()
            }
        }
    }

    private companion object {
        const val TAG = "MzsNotifActionReceiver"
    }
}

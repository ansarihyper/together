package com.mzs.app.data.media

import android.content.Context
import android.media.AudioAttributes
import android.media.Ringtone
import android.media.RingtoneManager
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Plays the device ringtone and vibration pattern while an incoming call is ringing in-app.
 */
@Singleton
class CallRinger @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private var activeRingtone: Ringtone? = null
    private var activeVibrator: Vibrator? = null
    private var isRinging = false

    @Synchronized
    fun startRinging() {
        if (isRinging) return
        isRinging = true

        runCatching {
            val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
            val ringtone = RingtoneManager.getRingtone(context, uri)?.apply {
                audioAttributes = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_NOTIFICATION_RINGTONE)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    isLooping = true
                }
            }
            activeRingtone = ringtone
            ringtone?.play()
        }

        runCatching {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val mgr = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
                mgr.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
            }
            activeVibrator = vibrator
            if (vibrator.hasVibrator()) {
                val pattern = longArrayOf(0L, 650L, 500L, 650L, 1_100L)
                vibrator.vibrate(VibrationEffect.createWaveform(pattern, 0))
            }
        }
    }

    @Synchronized
    fun stopRinging() {
        isRinging = false
        runCatching { activeRingtone?.stop() }
        activeRingtone = null
        runCatching { activeVibrator?.cancel() }
        activeVibrator = null
    }
}

package com.mzs.app.domain.util

import com.mzs.app.domain.model.CallType

object CallTimerFormatter {

    const val RING_TIMEOUT_MS = 30_000L

    fun formatDuration(totalSeconds: Long): String {
        val safe = totalSeconds.coerceAtLeast(0L)
        val hours = safe / 3600L
        val minutes = (safe % 3600L) / 60L
        val seconds = safe % 60L
        return if (hours > 0L) {
            "$hours:${minutes.toString().padStart(2, '0')}:${seconds.toString().padStart(2, '0')}"
        } else {
            "${minutes.toString().padStart(2, '0')}:${seconds.toString().padStart(2, '0')}"
        }
    }

    fun missedCallChatText(type: CallType): String = when (type) {
        CallType.VIDEO -> "Missed video call"
        CallType.VOICE -> "Missed voice call"
    }

    fun hasRingExpired(elapsedMs: Long, timeoutMs: Long = RING_TIMEOUT_MS): Boolean =
        elapsedMs >= timeoutMs

    fun shouldDuckMovie(duckingEnabled: Boolean, isAnyoneSpeaking: Boolean): Boolean =
        duckingEnabled && isAnyoneSpeaking
}

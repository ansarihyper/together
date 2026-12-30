package com.mzs.app.domain.util

import kotlin.math.abs

object MusicSyncMath {

    const val DRIFT_THRESHOLD_MS = 300L
    const val VISIBLE_SYNC_CHIP_THRESHOLD_MS = 1200L
    private const val MAX_LATENCY_COMPENSATION_MS = 10_000L

    /**
     * Estimates server_time - local_time using the RPC round-trip midpoint.
     */
    fun estimateClockOffsetMs(
        requestLocalMs: Long,
        responseLocalMs: Long,
        serverTimestampMs: Long,
    ): Long {
        val midpoint = requestLocalMs + ((responseLocalMs - requestLocalMs).coerceAtLeast(0L) / 2L)
        return serverTimestampMs - midpoint
    }

    /**
     * Computes target playback position compensating for network delay while playing.
     */
    fun compensatedPositionMs(
        basePositionMs: Long,
        eventServerTimestampMs: Long,
        nowServerTimestampMs: Long,
        isPlaying: Boolean,
        durationMs: Long = 0L,
    ): Long {
        val safeBase = basePositionMs.coerceAtLeast(0L)
        val raw = if (!isPlaying || eventServerTimestampMs <= 0L) {
            safeBase
        } else {
            val elapsed = (nowServerTimestampMs - eventServerTimestampMs)
                .coerceIn(0L, MAX_LATENCY_COMPENSATION_MS)
            safeBase + elapsed
        }
        return if (durationMs > 0L) raw.coerceIn(0L, durationMs) else raw
    }

    /**
     * Returns true when follower differs from expected playback position by more than 300 ms.
     */
    fun shouldCorrectDrift(
        localPositionMs: Long,
        expectedPositionMs: Long,
        thresholdMs: Long = DRIFT_THRESHOLD_MS,
    ): Boolean = abs(localPositionMs - expectedPositionMs) > thresholdMs

    fun formatTrackTime(durationMs: Long): String {
        val totalSeconds = (durationMs.coerceAtLeast(0L) / 1000L)
        val mins = totalSeconds / 60L
        val secs = totalSeconds % 60L
        return "$mins:${secs.toString().padStart(2, '0')}"
    }
}

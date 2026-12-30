package com.mzs.app.domain.util

import com.mzs.app.domain.model.MovieMatchStatus
import kotlin.math.abs
import kotlin.math.max

object MovieSyncMath {

    const val DRIFT_THRESHOLD_MS = 400L
    const val VISIBLE_SYNC_CHIP_THRESHOLD_MS = 1_500L
    const val DURATION_TOLERANCE_MS = 3_000L
    const val MIN_SIZE_TOLERANCE_BYTES = 5L * 1024L * 1024L
    const val SIZE_TOLERANCE_RATIO = 0.02
    private const val MAX_LATENCY_COMPENSATION_MS = 10_000L

    val SPEED_PRESETS: List<Float> = listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f)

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
     * Computes target playback position compensating for network delay scaled by playback speed.
     */
    fun compensatedPositionMs(
        basePositionMs: Long,
        eventServerTimestampMs: Long,
        nowServerTimestampMs: Long,
        isPlaying: Boolean,
        playbackSpeed: Float = 1f,
        durationMs: Long = 0L,
    ): Long {
        val safeBase = basePositionMs.coerceAtLeast(0L)
        val safeSpeed = playbackSpeed.coerceIn(0.25f, 3.0f)
        val raw = if (!isPlaying || eventServerTimestampMs <= 0L) {
            safeBase
        } else {
            val elapsed = (nowServerTimestampMs - eventServerTimestampMs)
                .coerceIn(0L, MAX_LATENCY_COMPENSATION_MS)
            safeBase + (elapsed * safeSpeed).toLong()
        }
        return if (durationMs > 0L) raw.coerceIn(0L, durationMs) else raw
    }

    /**
     * Returns true when follower differs from expected playback position by more than 400 ms.
     */
    fun shouldCorrectDrift(
        localPositionMs: Long,
        expectedPositionMs: Long,
        thresholdMs: Long = DRIFT_THRESHOLD_MS,
    ): Boolean = abs(localPositionMs - expectedPositionMs) > thresholdMs

    /**
     * Compares local and partner movie file metadata allowing a small tolerance for remux/metadata variance.
     */
    fun compareMovieFiles(
        localSizeBytes: Long,
        localDurationMs: Long,
        partnerSizeBytes: Long,
        partnerDurationMs: Long,
    ): MovieMatchStatus {
        if (partnerSizeBytes <= 0L && partnerDurationMs <= 0L) {
            return MovieMatchStatus.WAITING_FOR_PARTNER
        }
        val durationMatches = if (localDurationMs > 0L && partnerDurationMs > 0L) {
            abs(localDurationMs - partnerDurationMs) <= DURATION_TOLERANCE_MS
        } else {
            true
        }
        val sizeMatches = if (localSizeBytes > 0L && partnerSizeBytes > 0L) {
            val allowedDiff = max(
                MIN_SIZE_TOLERANCE_BYTES,
                (max(localSizeBytes, partnerSizeBytes) * SIZE_TOLERANCE_RATIO).toLong(),
            )
            abs(localSizeBytes - partnerSizeBytes) <= allowedDiff
        } else {
            true
        }
        return if (durationMatches && sizeMatches) {
            MovieMatchStatus.MATCHED
        } else {
            MovieMatchStatus.MISMATCH
        }
    }

    fun formatMovieTime(durationMs: Long): String {
        val totalSeconds = durationMs.coerceAtLeast(0L) / 1000L
        val hours = totalSeconds / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L
        return if (hours > 0L) {
            "$hours:${minutes.toString().padStart(2, '0')}:${seconds.toString().padStart(2, '0')}"
        } else {
            "$minutes:${seconds.toString().padStart(2, '0')}"
        }
    }

    fun formatFileSize(bytes: Long): String {
        val safe = bytes.coerceAtLeast(0L)
        return when {
            safe >= 1024L * 1024L * 1024L -> "%.2f GB".format(safe / (1024.0 * 1024.0 * 1024.0))
            safe >= 1024L * 1024L -> "%.0f MB".format(safe / (1024.0 * 1024.0))
            safe >= 1024L -> "%.0f KB".format(safe / 1024.0)
            else -> "$safe B"
        }
    }

    fun formatSpeed(speed: Float): String {
        val rounded = (speed * 100).toInt()
        return when {
            rounded % 100 == 0 -> "${rounded / 100}x"
            rounded % 10 == 0 -> "%.1fx".format(speed)
            else -> "%.2fx".format(speed)
        }
    }
}

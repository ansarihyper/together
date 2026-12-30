package com.mzs.app.domain.util

import com.mzs.app.domain.model.MovieMatchStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MovieSyncMathTest {

    @Test
    fun compensatedPositionMs_scalesElapsedByPlaybackSpeed() {
        val normal = MovieSyncMath.compensatedPositionMs(
            basePositionMs = 20_000L,
            eventServerTimestampMs = 1_000L,
            nowServerTimestampMs = 1_600L,
            isPlaying = true,
            playbackSpeed = 1.0f,
            durationMs = 120_000L,
        )
        assertEquals(20_600L, normal)

        val fast = MovieSyncMath.compensatedPositionMs(
            basePositionMs = 20_000L,
            eventServerTimestampMs = 1_000L,
            nowServerTimestampMs = 1_600L,
            isPlaying = true,
            playbackSpeed = 1.5f,
            durationMs = 120_000L,
        )
        assertEquals(20_900L, fast)
    }

    @Test
    fun compensatedPositionMs_doesNotAdvanceWhenPausedOrClampsDuration() {
        val paused = MovieSyncMath.compensatedPositionMs(
            basePositionMs = 45_000L,
            eventServerTimestampMs = 1_000L,
            nowServerTimestampMs = 5_000L,
            isPlaying = false,
            playbackSpeed = 2.0f,
            durationMs = 120_000L,
        )
        assertEquals(45_000L, paused)

        val clamped = MovieSyncMath.compensatedPositionMs(
            basePositionMs = 119_500L,
            eventServerTimestampMs = 1_000L,
            nowServerTimestampMs = 5_000L,
            isPlaying = true,
            playbackSpeed = 1.5f,
            durationMs = 120_000L,
        )
        assertEquals(120_000L, clamped)
    }

    @Test
    fun shouldCorrectDrift_respects400MsThreshold() {
        assertFalse(MovieSyncMath.shouldCorrectDrift(10_000L, 10_400L))
        assertFalse(MovieSyncMath.shouldCorrectDrift(10_400L, 10_000L))
        assertTrue(MovieSyncMath.shouldCorrectDrift(10_000L, 10_401L))
        assertTrue(MovieSyncMath.shouldCorrectDrift(10_401L, 10_000L))
    }

    @Test
    fun compareMovieFiles_handlesMatchToleranceMismatchAndWaiting() {
        assertEquals(
            MovieMatchStatus.WAITING_FOR_PARTNER,
            MovieSyncMath.compareMovieFiles(1_000_000L, 100_000L, 0L, 0L),
        )
        assertEquals(
            MovieMatchStatus.MATCHED,
            MovieSyncMath.compareMovieFiles(
                localSizeBytes = 2_000_000_000L,
                localDurationMs = 7_200_000L,
                partnerSizeBytes = 2_015_000_000L,
                partnerDurationMs = 7_202_000L,
            ),
        )
        assertEquals(
            MovieMatchStatus.MISMATCH,
            MovieSyncMath.compareMovieFiles(
                localSizeBytes = 2_000_000_000L,
                localDurationMs = 7_200_000L,
                partnerSizeBytes = 2_000_000_000L,
                partnerDurationMs = 7_210_000L,
            ),
        )
        assertEquals(
            MovieMatchStatus.MISMATCH,
            MovieSyncMath.compareMovieFiles(
                localSizeBytes = 1_000_000_000L,
                localDurationMs = 7_200_000L,
                partnerSizeBytes = 1_500_000_000L,
                partnerDurationMs = 7_200_000L,
            ),
        )
    }

    @Test
    fun formatHelpers_formatTimesSizesAndSpeeds() {
        assertEquals("0:05", MovieSyncMath.formatMovieTime(5_200L))
        assertEquals("1:02:09", MovieSyncMath.formatMovieTime(3_729_000L))
        assertEquals("1.50 GB", MovieSyncMath.formatFileSize((1.5 * 1024 * 1024 * 1024).toLong()))
        assertEquals("1x", MovieSyncMath.formatSpeed(1.0f))
        assertEquals("1.5x", MovieSyncMath.formatSpeed(1.5f))
        assertEquals("1.25x", MovieSyncMath.formatSpeed(1.25f))
    }
}

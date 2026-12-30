package com.mzs.app.domain.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MusicSyncMathTest {

    @Test
    fun estimateClockOffsetMs_usesRoundTripMidpoint() {
        val offset = MusicSyncMath.estimateClockOffsetMs(
            requestLocalMs = 1_000L,
            responseLocalMs = 1_200L,
            serverTimestampMs = 1_600L,
        )
        assertEquals(500L, offset)
    }

    @Test
    fun compensatedPositionMs_addsElapsedWhenPlayingAndClamps() {
        val result = MusicSyncMath.compensatedPositionMs(
            basePositionMs = 10_000L,
            eventServerTimestampMs = 5_000L,
            nowServerTimestampMs = 5_450L,
            isPlaying = true,
            durationMs = 200_000L,
        )
        assertEquals(10_450L, result)

        val clampedMaxLatency = MusicSyncMath.compensatedPositionMs(
            basePositionMs = 10_000L,
            eventServerTimestampMs = 5_000L,
            nowServerTimestampMs = 30_000L,
            isPlaying = true,
            durationMs = 200_000L,
        )
        assertEquals(20_000L, clampedMaxLatency)

        val clampedDuration = MusicSyncMath.compensatedPositionMs(
            basePositionMs = 99_500L,
            eventServerTimestampMs = 5_000L,
            nowServerTimestampMs = 6_000L,
            isPlaying = true,
            durationMs = 100_000L,
        )
        assertEquals(100_000L, clampedDuration)
    }

    @Test
    fun compensatedPositionMs_doesNotAdvanceWhenPausedOrMissingTimestamp() {
        val paused = MusicSyncMath.compensatedPositionMs(
            basePositionMs = 42_000L,
            eventServerTimestampMs = 1_000L,
            nowServerTimestampMs = 5_000L,
            isPlaying = false,
            durationMs = 200_000L,
        )
        assertEquals(42_000L, paused)

        val missingTs = MusicSyncMath.compensatedPositionMs(
            basePositionMs = 42_000L,
            eventServerTimestampMs = 0L,
            nowServerTimestampMs = 5_000L,
            isPlaying = true,
            durationMs = 200_000L,
        )
        assertEquals(42_000L, missingTs)
    }

    @Test
    fun shouldCorrectDrift_respects300MsThreshold() {
        assertFalse(MusicSyncMath.shouldCorrectDrift(10_000L, 10_300L))
        assertFalse(MusicSyncMath.shouldCorrectDrift(10_300L, 10_000L))
        assertTrue(MusicSyncMath.shouldCorrectDrift(10_000L, 10_301L))
        assertTrue(MusicSyncMath.shouldCorrectDrift(10_301L, 10_000L))
    }

    @Test
    fun formatTrackTime_formatsMinutesAndSeconds() {
        assertEquals("0:00", MusicSyncMath.formatTrackTime(-500L))
        assertEquals("0:09", MusicSyncMath.formatTrackTime(9_400L))
        assertEquals("3:56", MusicSyncMath.formatTrackTime(236_000L))
    }
}

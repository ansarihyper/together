package com.mzs.app.domain.util

import com.mzs.app.domain.model.CallType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CallTimerFormatterTest {

    @Test
    fun formatDuration_formatsMmSsAndHhMmSs() {
        assertEquals("00:00", CallTimerFormatter.formatDuration(-5L))
        assertEquals("00:09", CallTimerFormatter.formatDuration(9L))
        assertEquals("04:12", CallTimerFormatter.formatDuration(252L))
        assertEquals("1:02:05", CallTimerFormatter.formatDuration(3_725L))
    }

    @Test
    fun missedCallChatText_matchesCallType() {
        assertEquals("Missed video call", CallTimerFormatter.missedCallChatText(CallType.VIDEO))
        assertEquals("Missed voice call", CallTimerFormatter.missedCallChatText(CallType.VOICE))
    }

    @Test
    fun hasRingExpired_respects30SecondTimeout() {
        assertFalse(CallTimerFormatter.hasRingExpired(29_999L))
        assertTrue(CallTimerFormatter.hasRingExpired(30_000L))
        assertTrue(CallTimerFormatter.hasRingExpired(45_000L))
    }

    @Test
    fun shouldDuckMovie_requiresToggleAndActiveSpeech() {
        assertTrue(CallTimerFormatter.shouldDuckMovie(duckingEnabled = true, isAnyoneSpeaking = true))
        assertFalse(CallTimerFormatter.shouldDuckMovie(duckingEnabled = true, isAnyoneSpeaking = false))
        assertFalse(CallTimerFormatter.shouldDuckMovie(duckingEnabled = false, isAnyoneSpeaking = true))
    }
}

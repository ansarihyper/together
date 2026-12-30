package com.mzs.app.domain.util

import com.mzs.app.domain.model.ChatMessage
import com.mzs.app.domain.model.MessageType
import java.time.LocalDate
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Test

class ChatTimeFormatterTest {

    @Test
    fun formatDateSeparator_handlesTodayYesterdayAndOlder() {
        val today = LocalDate.of(2026, 12, 30)
        assertEquals("Today", ChatTimeFormatter.formatDateSeparator("2026-12-30T10:00:00Z", today, ZoneOffset.UTC))
        assertEquals("Yesterday", ChatTimeFormatter.formatDateSeparator("2026-12-29T18:00:00Z", today, ZoneOffset.UTC))
        assertEquals("Dec 20", ChatTimeFormatter.formatDateSeparator("2026-12-20T12:00:00Z", today, ZoneOffset.UTC))
        assertEquals("Dec 20, 2025", ChatTimeFormatter.formatDateSeparator("2025-12-20T12:00:00Z", today, ZoneOffset.UTC))
    }

    @Test
    fun formatDuration_formatsMinutesAndSeconds() {
        assertEquals("0:00", ChatTimeFormatter.formatDuration(0))
        assertEquals("0:09", ChatTimeFormatter.formatDuration(9))
        assertEquals("1:05", ChatTimeFormatter.formatDuration(65))
    }

    @Test
    fun previewTextForMessage_handlesAllTypes() {
        val text = ChatMessage("1", "r", "u", MessageType.TEXT, content = "  Hey there  ", createdAt = "")
        val image = ChatMessage("2", "r", "u", MessageType.IMAGE, createdAt = "")
        val voice = ChatMessage("3", "r", "u", MessageType.VOICE, voiceDurationSeconds = 12, createdAt = "")

        assertEquals("Hey there", ChatTimeFormatter.previewTextForMessage(text))
        assertEquals("Photo", ChatTimeFormatter.previewTextForMessage(image))
        assertEquals("Voice note (0:12)", ChatTimeFormatter.previewTextForMessage(voice))
    }
}

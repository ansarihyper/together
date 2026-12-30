package com.mzs.app.domain.util

import com.mzs.app.domain.model.ChatMessage
import com.mzs.app.domain.model.MessageType
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

object ChatTimeFormatter {

    private val timeFormatter = DateTimeFormatter.ofPattern("h:mm a", Locale.getDefault())
    private val dayMonthFormatter = DateTimeFormatter.ofPattern("MMM d", Locale.getDefault())
    private val fullDateFormatter = DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.getDefault())

    fun formatTimestamp(iso: String?, zoneId: ZoneId = ZoneId.systemDefault()): String {
        val instant = TimeFormatUtils.parseInstant(iso) ?: return ""
        return timeFormatter.format(instant.atZone(zoneId))
    }

    fun formatDateSeparator(
        iso: String?,
        today: LocalDate = LocalDate.now(),
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): String {
        val instant = TimeFormatUtils.parseInstant(iso) ?: return ""
        val date = instant.atZone(zoneId).toLocalDate()
        return when {
            date == today -> "Today"
            date == today.minusDays(1) -> "Yesterday"
            date.year == today.year -> dayMonthFormatter.format(date)
            else -> fullDateFormatter.format(date)
        }
    }

    fun localDateKey(iso: String?, zoneId: ZoneId = ZoneId.systemDefault()): LocalDate? {
        return TimeFormatUtils.parseInstant(iso)?.atZone(zoneId)?.toLocalDate()
    }

    fun formatDuration(seconds: Int): String {
        val safe = seconds.coerceAtLeast(0)
        val mins = safe / 60
        val secs = safe % 60
        return "$mins:${secs.toString().padStart(2, '0')}"
    }

    fun previewTextForMessage(message: ChatMessage): String = when (message.type) {
        MessageType.IMAGE -> "Photo"
        MessageType.VOICE -> {
            val dur = message.voiceDurationSeconds
            if (dur != null && dur > 0) "Voice note (${formatDuration(dur)})" else "Voice note"
        }
        MessageType.TEXT -> message.content.trim().ifBlank { "Message" }
    }

    fun parseVoiceDurationSeconds(content: String?): Int? {
        if (content.isNullOrBlank()) return null
        return content.trim().toIntOrNull()
    }
}

package com.mzs.app.domain.util

import java.time.Duration
import java.time.Instant
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

object TimeFormatUtils {

    private val shortDateFormatter = DateTimeFormatter.ofPattern("MMM d", Locale.getDefault())
    private val fullDateFormatter = DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.getDefault())

    fun greetingForHour(hourOfDay: Int, name: String): String {
        val prefix = when (hourOfDay) {
            in 5..11 -> "Good morning"
            in 12..16 -> "Good afternoon"
            in 17..21 -> "Good evening"
            else -> "Good night"
        }
        val cleanName = name.trim().ifBlank { "there" }
        return "$prefix, $cleanName"
    }

    fun daysTogether(
        createdAtIso: String?,
        now: Instant = Instant.now(),
    ): Long {
        val created = parseInstant(createdAtIso) ?: return 1L
        val elapsedDays = Duration.between(created, now).toDays()
        return (elapsedDays + 1L).coerceAtLeast(1L)
    }

    fun formatPairedSince(
        createdAtIso: String?,
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): String? {
        val instant = parseInstant(createdAtIso) ?: return null
        return "Since ${fullDateFormatter.format(instant.atZone(zoneId))}"
    }

    fun formatLastSeen(
        lastSeenIso: String?,
        now: Instant = Instant.now(),
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): String {
        val lastSeen = parseInstant(lastSeenIso) ?: return "Offline"
        val minutes = Duration.between(lastSeen, now).toMinutes()
        return when {
            minutes < 2 -> "Last seen just now"
            minutes < 60 -> "Last seen ${minutes}m ago"
            minutes < 60 * 24 -> "Last seen ${minutes / 60}h ago"
            minutes < 60 * 48 -> "Last seen yesterday"
            else -> "Last seen ${shortDateFormatter.format(lastSeen.atZone(zoneId))}"
        }
    }

    internal fun parseInstant(iso: String?): Instant? {
        if (iso.isNullOrBlank()) return null
        return runCatching { Instant.parse(iso) }.getOrNull()
            ?: runCatching { OffsetDateTime.parse(iso).toInstant() }.getOrNull()
    }
}

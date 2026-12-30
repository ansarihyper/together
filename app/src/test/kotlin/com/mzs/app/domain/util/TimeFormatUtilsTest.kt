package com.mzs.app.domain.util

import java.time.Instant
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Test

class TimeFormatUtilsTest {

    @Test
    fun greetingForHour_coversAllDayPeriods() {
        assertEquals("Good morning, Alex", TimeFormatUtils.greetingForHour(8, "Alex"))
        assertEquals("Good afternoon, Alex", TimeFormatUtils.greetingForHour(14, "Alex"))
        assertEquals("Good evening, Alex", TimeFormatUtils.greetingForHour(19, "Alex"))
        assertEquals("Good night, Alex", TimeFormatUtils.greetingForHour(23, "Alex"))
    }

    @Test
    fun daysTogether_countsStartDayAsDayOne() {
        val now = Instant.parse("2026-12-30T10:00:00Z")
        assertEquals(1L, TimeFormatUtils.daysTogether("2026-12-30T08:00:00Z", now))
        assertEquals(42L, TimeFormatUtils.daysTogether("2026-11-19T08:00:00Z", now))
        assertEquals(1L, TimeFormatUtils.daysTogether(null, now))
    }

    @Test
    fun formatLastSeen_handlesRelativeAndNull() {
        val now = Instant.parse("2026-12-30T10:00:00Z")
        assertEquals("Offline", TimeFormatUtils.formatLastSeen(null, now, ZoneOffset.UTC))
        assertEquals("Last seen just now", TimeFormatUtils.formatLastSeen("2026-12-30T09:59:30Z", now, ZoneOffset.UTC))
        assertEquals("Last seen 15m ago", TimeFormatUtils.formatLastSeen("2026-12-30T09:45:00Z", now, ZoneOffset.UTC))
        assertEquals("Last seen 3h ago", TimeFormatUtils.formatLastSeen("2026-12-30T07:00:00Z", now, ZoneOffset.UTC))
        assertEquals("Last seen yesterday", TimeFormatUtils.formatLastSeen("2026-12-29T07:00:00Z", now, ZoneOffset.UTC))
    }
}

package com.hoangnm27.englishdaily.data

import kotlinx.datetime.TimeZone
import kotlin.test.Test
import kotlin.test.assertEquals

/** epochDayOf agrees with java.time, the implementation before 3.11.0, every half hour across 2026. */
class DayBoundaryJavaTimeTest {
    @Test fun matchesJavaTimeEveryHalfHourOfTheYear() {
        for (zone in listOf("Asia/Ho_Chi_Minh", "America/Los_Angeles", "Europe/London", "Australia/Lord_Howe")) {
            val jz = java.time.ZoneId.of(zone)
            val kz = TimeZone.of(zone)
            var t = 1767225600000L // 2026-01-01T00:00Z
            val end = 1798761600000L // 2027-01-01T00:00Z
            while (t < end) {
                val expected = java.time.Instant.ofEpochMilli(t).atZone(jz).toLocalDate().toEpochDay()
                assertEquals(expected, epochDayOf(t, kz), "$zone at $t")
                t += 30 * 60 * 1000
            }
        }
    }
}

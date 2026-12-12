package com.hoangnm27.englishdaily.data

import kotlinx.datetime.TimeZone
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * The calendar day that counts for streaks, the daily plan and reviews, at the edges of a day and across daylight
 * saving changes. Expected values are literal epoch days, so the same cases check any implementation.
 */
class DayBoundaryTest {
    private val hcm = TimeZone.of("Asia/Ho_Chi_Minh")
    private val la = TimeZone.of("America/Los_Angeles")

    @Test fun lastAndFirstMillisecondOfADayInVietnam() {
        assertEquals(20798L, epochDayOf(1797008399999, hcm)) // 2026-12-11 23:59:59.999 +07
        assertEquals(20799L, epochDayOf(1797008400000, hcm)) // 2026-12-12 00:00:00.000 +07
    }

    @Test fun springForwardDayKeepsItsOwnDate() {
        assertEquals(20520L, epochDayOf(1772956800000, la)) // 2026-03-08 00:00 -08
        assertEquals(20520L, epochDayOf(1773039599999, la)) // 2026-03-08 23:59:59.999 -07
        assertEquals(20521L, epochDayOf(1773039600000, la)) // 2026-03-09 00:00 -07
    }

    @Test fun fallBackDayKeepsItsOwnDate() {
        assertEquals(20758L, epochDayOf(1793516400000, la)) // 2026-11-01 00:00 -07
        assertEquals(20758L, epochDayOf(1793606399999, la)) // 2026-11-01 23:59:59.999 -08
        assertEquals(20759L, epochDayOf(1793606400000, la)) // 2026-11-02 00:00 -08
    }

    @Test fun millisToTheNextMidnight() {
        assertEquals(1L, millisToNextDay(1797008399999, hcm))                 // 1 ms before 2026-12-12 00:00 +07
        assertEquals(86_400_000L, millisToNextDay(1797008400000, hcm))        // the first millisecond of a day
        assertEquals(3_600_000L + 1, millisToNextDay(1773039600000 - 3_600_001, la)) // across the day of the spring change
        assertEquals(23 * 3_600_000L, millisToNextDay(1772956800000, la)) // 2026-03-08 00:00 -08: a 23-hour day
    }

    @Test fun todayIsTheDayOfNowInTheZone() {
        assertEquals(20798L, today(hcm, 1797008399999))
        assertEquals(20799L, today(hcm, 1797008400000))
    }
}

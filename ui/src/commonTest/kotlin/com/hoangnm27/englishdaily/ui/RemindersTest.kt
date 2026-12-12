package com.hoangnm27.englishdaily.ui

import com.hoangnm27.englishdaily.data.DayLog
import com.hoangnm27.englishdaily.data.Profile
import kotlin.test.Test
import kotlin.test.assertEquals

class RemindersTest {
    private val today = 20_000L

    @Test fun sevenDaysWhenTodayIsStillAhead() {
        assertEquals((0L..6L).map { today + it }, reminderDays(today, 19 * 60, 20, 0, 0))
    }

    @Test fun todayIsSkippedAtTwentyXpOrMore() {
        assertEquals((1L..6L).map { today + it }, reminderDays(today, 8 * 60, 20, 0, 20))
        assertEquals((1L..6L).map { today + it }, reminderDays(today, 8 * 60, 20, 0, 55))
        assertEquals(7, reminderDays(today, 8 * 60, 20, 0, 19).size)
    }

    @Test fun todayIsSkippedWhenTheTimeHasPassed() {
        assertEquals((1L..6L).map { today + it }, reminderDays(today, 20 * 60 + 1, 20, 0, 0))
        // The same minute counts as passed: a request for "now" would fire at once or be refused.
        assertEquals((1L..6L).map { today + it }, reminderDays(today, 20 * 60, 20, 0, 0))
    }

    @Test fun midnightEdges() {
        // Just before midnight with a late reminder: today is still ahead.
        assertEquals(7, reminderDays(today, 23 * 60 + 58, 23, 59, 0).size)
        assertEquals(6, reminderDays(today, 23 * 60 + 59, 23, 59, 0).size)
        // A midnight reminder is already past at any time of the day.
        assertEquals(6, reminderDays(today, 0, 0, 0, 0).size)
        // Just after midnight: yesterday's skip does not carry over, the new day starts at the list again.
        assertEquals((0L..6L).map { today + 1 + it }, reminderDays(today + 1, 0, 7, 30, 0))
    }

    private fun day(d: Long, xp: Int) = DayLog(d, xp = xp)

    @Test fun streakCountsBackFromYesterdayLikeTheAndroidWorker() {
        // Yesterday and the two days before count; a 19 XP day breaks it. Today's own XP is not part of it.
        val days = listOf(day(today, 40), day(today - 1, 20), day(today - 2, 35), day(today - 3, 25), day(today - 4, 19), day(today - 5, 50))
        assertEquals(3, reminderStreak(days, today))
        assertEquals(0, reminderStreak(listOf(day(today, 90), day(today - 2, 90)), today))
        assertEquals(0, reminderStreak(emptyList(), today))
        // For tomorrow's reminder, today counts when it reached 20 XP.
        assertEquals(4, reminderStreak(days, today + 1))
    }

    @Test fun actionByPermissionAndGates() {
        assertEquals(ReminderAction.AskThenSchedule, reminderAction(NotifStatus.NotDetermined, on = true, onboarded = true, isKid = false))
        assertEquals(ReminderAction.Nothing, reminderAction(NotifStatus.Denied, on = true, onboarded = true, isKid = false))
        assertEquals(ReminderAction.Schedule, reminderAction(NotifStatus.Authorized, on = true, onboarded = true, isKid = false))
    }

    @Test fun turningItOffCancelsWithoutAskingForAnything() {
        NotifStatus.entries.forEach {
            assertEquals(ReminderAction.Cancel, reminderAction(it, on = false, onboarded = true, isKid = false), "$it")
        }
    }

    @Test fun notOnboardedOrKidChangesNothing() {
        NotifStatus.entries.forEach { s ->
            listOf(true, false).forEach { on ->
                assertEquals(ReminderAction.Nothing, reminderAction(s, on, onboarded = false, isKid = false), "$s $on")
                assertEquals(ReminderAction.Nothing, reminderAction(s, on, onboarded = true, isKid = true), "$s $on")
            }
        }
    }

    @Test fun textsMatchTheAndroidWorker() {
        assertEquals("Giữ chuỗi 3 ngày nhé - 30 phút hôm nay đang chờ.", reminderBody(3, first = true))
        assertEquals("Đến giờ luyện tiếng Anh 30 phút rồi.", reminderBody(0, first = true))
        assertEquals("Đến giờ luyện tiếng Anh 30 phút rồi.", reminderBody(3, first = false))
    }

    private val prof = Profile(reminderOn = true, reminderHour = 20, reminderMinute = 0, onboarded = true)

    @Test fun moreXpOnceStudiedDoesNotChangeTheKey() {
        assertEquals(reminderKey(prof, false, 20), reminderKey(prof, false, 55))
        assertEquals(reminderKey(prof, false, 0), reminderKey(prof, false, 19))
    }

    @Test fun reachingTwentyXpChangesTheKey() {
        assertEquals(false, reminderKey(prof, false, 19) == reminderKey(prof, false, 20))
    }

    @Test fun theSettingsThatDecideTheScheduleChangeTheKey() {
        val base = reminderKey(prof, false, 0)
        assertEquals(false, base == reminderKey(prof.copy(reminderOn = false), false, 0))
        assertEquals(false, base == reminderKey(prof.copy(reminderHour = 21), false, 0))
        assertEquals(false, base == reminderKey(prof.copy(reminderMinute = 5), false, 0))
        assertEquals(false, base == reminderKey(prof.copy(onboarded = false), false, 0))
        assertEquals(false, base == reminderKey(prof, true, 0))
        // Anything else in the profile (the name, the level) leaves it alone.
        assertEquals(base, reminderKey(prof.copy(name = "Lan", level = "B1"), false, 0))
    }
}

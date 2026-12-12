package com.hoangnm27.englishdaily.data

import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.test.Test

class StreakTest {
    private val t = 20_000L

    @Test fun firstPlannedLessonOfTheDayExtendsTheStreak() {
        // Yesterday counted; today one shadowing lesson (10 XP, task "pron") is done.
        val days = listOf(DayLog(t - 1, xp = 40, tasks = "pron,grammar"), DayLog(t, xp = 10, tasks = "pron"))
        val s = ProgressRepository.statsOf(days, t)
        assertEquals(2, s.streak)
        assertTrue(s.todayCounts)
    }

    @Test fun ipaLessonWithFiveXpStillCountsBecauseItIsAPlanTask() {
        val s = ProgressRepository.statsOf(listOf(DayLog(t, xp = 5, tasks = "pron")), t)
        assertEquals(1, s.streak)
    }

    @Test fun nothingDoneTodayKeepsYesterdaysStreakWithoutCountingToday() {
        val days = listOf(DayLog(t - 2, xp = 10, tasks = "vocab"), DayLog(t - 1, xp = 10, tasks = "vocab"))
        val s = ProgressRepository.statsOf(days, t)
        assertEquals(2, s.streak)
        assertFalse(s.todayCounts)
    }

    @Test fun aMissedDayBreaksTheStreak() {
        val days = listOf(DayLog(t - 3, xp = 30, tasks = "vocab"), DayLog(t - 1, xp = 30, tasks = "vocab"), DayLog(t, xp = 10, tasks = "pron"))
        assertEquals(2, ProgressRepository.statsOf(days, t).streak)
    }

    @Test fun studyTimeAloneDoesNotCount() {
        val s = ProgressRepository.statsOf(listOf(DayLog(t, seconds = 600)), t)
        assertEquals(0, s.streak)
    }

    @Test fun aStreakOfTheWholeWindowReadsFourHundredPlus() {
        val full = (0 until 400).map { DayLog(t - it, xp = 10) }
        val s = ProgressRepository.statsOf(full, t)
        assertEquals(400, s.streak)
        assertTrue(s.streakCapped)
        assertEquals("400+", s.streakText)
        val shorter = ProgressRepository.statsOf(full.take(399), t)
        assertFalse(shorter.streakCapped)
        assertEquals("399", shorter.streakText)
    }

    @Test fun tenXpOfFreePracticeCounts() {
        assertEquals(1, ProgressRepository.statsOf(listOf(DayLog(t, xp = 10)), t).streak)
    }
}

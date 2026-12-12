package com.hoangnm27.englishdaily.core

import com.hoangnm27.englishdaily.data.DayLog
import com.hoangnm27.englishdaily.data.LevelTest
import com.hoangnm27.englishdaily.data.Pillar
import com.hoangnm27.englishdaily.data.PlanTask
import com.hoangnm27.englishdaily.data.Profile
import com.hoangnm27.englishdaily.data.ProgressRepository
import com.hoangnm27.englishdaily.data.isWeakScore
import com.hoangnm27.englishdaily.data.Stats
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class HomeLogicTest {
    // 2026-12-12, a Saturday.
    private val sat = 20799L
    private val now = sat * 86_400_000L + 10 * 3_600_000L

    @Test fun weekdayIndexStartsOnMonday() {
        assertEquals(3, weekdayOf(0))          // 1970-01-01, Thursday
        assertEquals(5, weekdayOf(sat))        // 2026-12-12, Saturday
        assertEquals(0, weekdayOf(sat - 5))    // 2026-12-07, Monday
        assertEquals(6, weekdayOf(sat + 1))    // 2026-12-13, Sunday
        assertEquals(6, weekdayOf(-4))         // 1969-12-28, Sunday: negative days too
    }

    @Test fun weekStripRunsMondayToSundayOfTodaysWeek() {
        val w = weekStrip(emptyList(), sat)
        assertEquals((sat - 5..sat + 1).toList(), w.map { it.day })
        assertEquals((0..6).toList(), w.map { it.weekday })
        assertEquals(listOf(sat), w.filter { it.isToday }.map { it.day })
        assertEquals(listOf(sat + 1), w.filter { it.isFuture }.map { it.day })
    }

    @Test fun weekStripWhenTodayIsMondayOrSunday() {
        val mon = sat - 5
        val wm = weekStrip(emptyList(), mon)
        assertEquals(mon, wm.first().day)
        assertEquals(6, wm.count { it.isFuture })
        val sun = sat + 1
        val ws = weekStrip(emptyList(), sun)
        assertEquals(sun, ws.last().day)
        assertEquals(0, ws.count { it.isFuture })
    }

    @Test fun aDayWithOnlyStudyTimeIsNotDone() {
        val days = listOf(DayLog(sat - 1, xp = 0, seconds = 900), DayLog(sat - 2, xp = 10), DayLog(sat, tasks = "pron"))
        val done = weekStrip(days, sat).filter { it.done }.map { it.day }
        assertEquals(listOf(sat - 2, sat), done)
    }

    @Test fun goalProgressClampsAndHandlesZeroGoal() {
        assertEquals(0f, goalProgress(0, 30))
        assertEquals(0.5f, goalProgress(15 * 60, 30))
        assertEquals(1f, goalProgress(90 * 60, 30))
        assertEquals(0f, goalProgress(600, 0))
    }

    private fun task(id: String, done: Boolean, minutes: Int = 5) =
        PlanTask(id, Pillar.GRAMMAR, "t-$id", "s", "grammar", minutes, done)

    private val plan = listOf(task("a", true, 10), task("b", false), task("c", false))
    private val loaded = Triple("B2", 30, "C1")

    private fun ui(
        profile: Profile? = Profile(name = "Henry", level = "B2", goalMinutes = 45),
        plan: List<PlanTask>? = this.plan,
        tests: List<LevelTest>? = emptyList(),
        days: List<DayLog>? = emptyList(),
        stats: Stats? = ProgressRepository.statsOf(days ?: emptyList(), sat),
        level: Triple<String, Int, String?>? = loaded,
        errors: Int? = 0,
    ) = homeUi(profile, plan, tests, days, stats, level, errors, sat, now)

    @Test fun nullUntilEverySourceHasLoaded() {
        assertNull(ui(profile = null))
        assertNull(ui(plan = null))
        assertNull(ui(tests = null))
        assertNull(ui(days = null))
        assertNull(ui(stats = null))
        assertNull(ui(level = null))
        assertNull(ui(errors = null))
        assertTrue(ui() != null)
    }

    @Test fun nextIsTheFirstUndoneTask() {
        val u = ui()!!
        assertEquals("b", u.next?.id)
        assertEquals(1, u.doneCount)
        assertEquals(20, u.planMinutes)
        assertNull(ui(plan = plan.map { it.copy(done = true) })!!.next)
    }

    private fun test(daysAgo: Int) = LevelTest(at = now - daysAgo * 86_400_000L, kind = "weekly", cefr = "B2", grammar = 1, vocab = 1, listening = 1, speaking = 1)

    @Test fun testPromptRules() {
        assertEquals(TestPrompt.Placement, ui(tests = emptyList())!!.testPrompt)
        assertEquals(TestPrompt.LevelUp("B2", 85, "C1"), ui(tests = listOf(test(1)), level = Triple("B2", 85, "C1"))!!.testPrompt)
        assertEquals(TestPrompt.Weekly, ui(tests = listOf(test(7)), level = Triple("C1", 90, null))!!.testPrompt)
        assertEquals(TestPrompt.Weekly, ui(tests = listOf(test(8)))!!.testPrompt)
        assertNull(ui(tests = listOf(test(6)))!!.testPrompt)
        // Newest test first, as the DAO returns them.
        assertNull(ui(tests = listOf(test(2), test(30)))!!.testPrompt)
    }

    @Test fun minutesXpAndStreakComeFromTheDayLogs() {
        val days = listOf(DayLog(sat, xp = 20, seconds = 12 * 60 + 59, tasks = "a"), DayLog(sat - 1, xp = 15))
        val u = ui(days = days)!!
        assertEquals(12, u.minutesToday)
        assertEquals(20, u.xpToday)
        assertEquals(2, u.streak)
        assertFalse(u.week.first { it.day == sat - 2 }.done)
    }

    @Test fun streakAndXpComeFromTheSharedStatsNotTheWeekList() {
        // Stats cover all history (a 70-day streak), while Home's list holds only a few days.
        val stats = Stats(streak = 70, totalXp = 900, todayXp = 12, daysLearned = 80, todayCounts = true)
        val u = ui(days = listOf(DayLog(sat, xp = 12, tasks = "a")), stats = stats)!!
        assertEquals(70, u.streak)
        assertEquals("70", u.streakText)
        assertEquals(12, u.xpToday)
        assertEquals("400+", ui(stats = stats.copy(streak = 400))!!.streakText)
    }

    @Test fun weakScoreBoundaryIsFifty() {
        assertTrue(isWeakScore(12))
        assertTrue(isWeakScore(49))
        assertFalse(isWeakScore(50))
        assertFalse(isWeakScore(100))
        assertFalse(isWeakScore(null))
    }

    @Test fun aWeakFinishedTaskStaysDoneInThePlanProgress() {
        val weak = PlanTask("grammar", Pillar.GRAMMAR, "t", "s", "grammar/g01", 6, true, weak = true)
        val u = ui(plan = listOf(weak, PlanTask("vocab", Pillar.VOCAB, "v", "s", "vocab/session", 6, false)))!!
        assertEquals(1, u.doneCount, "a weak lesson still counts as done")
        assertTrue(u.tasks.first().weak)
        assertEquals("vocab", u.next?.id)
    }

    @Test fun theDayCountAndTheBarSegmentsComeFromThePlanTasksOnly() {
        // No tests yet, so the placement prompt row shows on Home; it is not a plan task, so it is not in x or N.
        val tasks = listOf(task("pron", true), task("grammar", false), task("vocab", true), task("check", false))
        val u = ui(plan = tasks, tests = emptyList())!!
        assertEquals(TestPrompt.Placement, u.testPrompt)
        assertEquals(4, u.tasks.size, "N and the number of segments")
        assertEquals(2, u.doneCount, "x")
    }
}

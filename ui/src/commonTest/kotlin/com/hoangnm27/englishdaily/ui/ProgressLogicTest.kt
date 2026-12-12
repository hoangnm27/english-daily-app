package com.hoangnm27.englishdaily.ui

import com.hoangnm27.englishdaily.core.weekdayOf
import com.hoangnm27.englishdaily.data.CardState
import com.hoangnm27.englishdaily.data.DayLog
import com.hoangnm27.englishdaily.data.ErrorNote
import com.hoangnm27.englishdaily.data.LatencyRow
import com.hoangnm27.englishdaily.data.LevelTest
import com.hoangnm27.englishdaily.data.Pillar
import com.hoangnm27.englishdaily.data.PlanTask
import com.hoangnm27.englishdaily.data.Profile
import com.hoangnm27.englishdaily.data.ProgressRepository
import com.hoangnm27.englishdaily.data.Srs
import com.hoangnm27.englishdaily.data.Stats
import com.hoangnm27.englishdaily.data.dayStartMillis
import com.hoangnm27.englishdaily.ui.screens.CALENDAR_WEEKS
import com.hoangnm27.englishdaily.ui.screens.ChartData
import com.hoangnm27.englishdaily.ui.screens.TestDelta
import com.hoangnm27.englishdaily.ui.screens.Trend
import com.hoangnm27.englishdaily.ui.screens.chartX
import com.hoangnm27.englishdaily.ui.screens.roundedPercent
import com.hoangnm27.englishdaily.ui.screens.testDeltaText
import com.hoangnm27.englishdaily.ui.screens.calendarRows
import com.hoangnm27.englishdaily.ui.screens.calendarStart
import com.hoangnm27.englishdaily.ui.screens.calendarSummary
import com.hoangnm27.englishdaily.ui.screens.chartAxis
import com.hoangnm27.englishdaily.ui.screens.chartSummary
import com.hoangnm27.englishdaily.ui.screens.dayMonthPadded
import com.hoangnm27.englishdaily.ui.screens.dayMonthShort
import com.hoangnm27.englishdaily.ui.screens.latencyTrend
import com.hoangnm27.englishdaily.ui.screens.progressUi
import com.hoangnm27.englishdaily.ui.screens.vocabUi
import com.hoangnm27.englishdaily.ui.screens.xpLevel
import kotlinx.datetime.TimeZone
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The pure logic of the Tiến bộ tab (docs/plans/v3.17.0-progress.md). */
class ProgressLogicTest {
    // 2026-12-12, a Saturday.
    private val sat = 20799L
    private val hcm = TimeZone.of("Asia/Ho_Chi_Minh")

    /** A moment of local day [day] at [h]:[m] in Vietnam. */
    private fun at(day: Long, h: Int, m: Int = 0) = dayStartMillis(day, hcm) + (h * 60L + m) * 60_000L
    private fun row(day: Long, ms: Long, h: Int = 12) = LatencyRow(at(day, h), ms)

    // ---------- latencyTrend ----------

    @Test fun answersJustAfterMidnightCountOnTheLocalDay() {
        // 00:30 and 06:59 in UTC+7 are both on the previous UTC day: a UTC grouping would merge them with sat-1.
        val rows = listOf(row(sat - 1, 6000), LatencyRow(at(sat, 0, 30), 2000), LatencyRow(at(sat, 6, 59), 4000))
        val t = latencyTrend(rows, sat, hcm)!!
        val s = assertNotNull(t.sparkline)
        assertEquals(listOf(6f, 3f), s.values)
        assertEquals(sat - 1, s.firstDay)
        assertEquals(sat, s.lastDay)
    }

    @Test fun windowEdgesAreSixAndSevenDaysBack() {
        val thisWeek = List(3) { row(sat - 6, 1000) }
        val lastWeek = List(3) { row(sat - 7, 2000) }
        val t = latencyTrend(thisWeek + lastWeek, sat, hcm)!!
        assertEquals(Trend.Faster, t.headline!!.trend)
        assertEquals(50, t.headline!!.percent)
        assertEquals(1.0, t.windowAvgSec!!, 1e-9)
        // One day further and the same answers fall out of this week.
        val shifted = List(3) { row(sat - 7, 1000) } + List(3) { row(sat - 8, 2000) }
        assertNull(latencyTrend(shifted, sat, hcm)!!.headline)
        // Thirteen days back is still last week, fourteen is nobody's.
        val old = List(3) { row(sat - 13, 2000) } + List(3) { row(sat, 1000) }
        assertEquals(Trend.Faster, latencyTrend(old, sat, hcm)!!.headline!!.trend)
        val older = List(3) { row(sat - 14, 2000) } + List(3) { row(sat, 1000) }
        assertNull(latencyTrend(older, sat, hcm)!!.headline)
    }

    @Test fun eachWindowNeedsThreeAnswers() {
        val this3 = List(3) { row(sat, 1000) }
        assertNull(latencyTrend(this3 + List(2) { row(sat - 8, 2000) }, sat, hcm)!!.headline)
        assertNull(latencyTrend(List(2) { row(sat, 1000) } + List(3) { row(sat - 8, 2000) }, sat, hcm)!!.headline)
        assertNotNull(latencyTrend(this3 + List(3) { row(sat - 8, 2000) }, sat, hcm)!!.headline)
        assertNull(latencyTrend(emptyList(), sat, hcm))
    }

    private fun headline(lastMs: Long, thisMs: Long) =
        latencyTrend(List(3) { row(sat, thisMs) } + List(3) { row(sat - 8, lastMs) }, sat, hcm)!!.headline!!

    @Test fun percentIsRoundedAndOnePercentBreaksTheBand() {
        assertEquals(Trend.Faster, headline(10_000, 8_800).trend)
        assertEquals(12, headline(10_000, 8_800).percent)
        assertEquals(Trend.Faster, headline(10_000, 9_840).trend)   // 1.6 rounds to 2
        assertEquals(2, headline(10_000, 9_840).percent)
        assertEquals(Trend.Faster, headline(10_000, 9_900).trend)   // exactly 1
        assertEquals(1, headline(10_000, 9_900).percent)
        assertEquals(Trend.Same, headline(10_000, 9_960).trend)     // 0.4 rounds to 0
        assertEquals(Trend.Same, headline(10_000, 10_040).trend)    // -0.4 rounds to 0
        assertEquals(Trend.Slower, headline(10_000, 10_100).trend)  // exactly -1
        assertEquals(1, headline(10_000, 10_100).percent)
        assertEquals(Trend.Slower, headline(10_000, 12_000).trend)
        assertEquals(20, headline(10_000, 12_000).percent)
    }

    @Test fun sparklineNeedsTwoDaysAndTheFallbackAveragesTheNewest20() {
        val one = latencyTrend(List(5) { row(sat, 2000) }, sat, hcm)!!
        assertNull(one.sparkline)
        assertNull(one.headline)
        assertEquals(2.0, one.recentAvgSec, 1e-9)
        // 25 answers: the first 5 are 10 s, the newest 20 are 2 s.
        val many = List(5) { row(sat - 3, 10_000, h = 8) } + List(20) { row(sat, 2000, h = 9 + it / 10) }
        assertEquals(2.0, latencyTrend(many, sat, hcm)!!.recentAvgSec, 1e-9)
        assertEquals(25, latencyTrend(many, sat, hcm)!!.answers)
        assertNotNull(latencyTrend(many, sat, hcm)!!.sparkline)
    }

    @Test fun onlyTheLast30DaysAndRealLatenciesCount() {
        val rows = listOf(row(sat - 30, 1000), row(sat - 29, 3000), LatencyRow(at(sat, 10), 0))
        val t = latencyTrend(rows, sat, hcm)!!
        assertEquals(1, t.answers)
    }

    @Test fun everyKindThatRecordsALatencyIsRead() {
        val k = ProgressRepository.LATENCY_KINDS
        listOf("quick", "vien", "roleplay", "story", "check", "tutor", "test").forEach { assertTrue(it in k, it) }
        listOf("ipa", "shadow", "kid", "pronlab", "pronpair").forEach { assertFalse(it in k, it) }
    }

    // ---------- calendar ----------

    @Test fun firstCellIsAMondayForEveryWeekdayOfToday() {
        (0..6).forEach { off ->
            val today = sat - 5 + off // Monday .. Sunday
            val rows = calendarRows(emptyList(), today)
            val cells = rows.flatMap { it.cells }
            assertEquals(CALENDAR_WEEKS, rows.size)
            assertEquals(35, cells.size)
            assertEquals(0, weekdayOf(cells.first().day), "first cell, today weekday $off")
            assertEquals(6, weekdayOf(cells.last().day), "last cell, today weekday $off")
            assertEquals(calendarStart(today), cells.first().day)
            assertEquals((cells.first().day until cells.first().day + 35).toList(), cells.map { it.day })
            assertEquals(today, cells.single { it.isToday }.day)
            // Today is in the last row, and every later cell is future.
            assertTrue(rows.last().cells.any { it.isToday })
            assertEquals(6 - off, cells.count { it.isFuture })
        }
    }

    @Test fun futureCellsCarryNoXp() {
        val days = (sat - 5..sat + 3).map { DayLog(it, xp = 30) }
        val cells = calendarRows(days, sat).flatMap { it.cells }
        assertTrue(cells.filter { it.isFuture }.all { it.xp == 0 && it.level == 0 })
        assertEquals(30, cells.single { it.isToday }.xp)
    }

    @Test fun levelEdges() {
        assertEquals(listOf(0, 1, 1, 2, 2, 3, 3), listOf(0, 1, 19, 20, 59, 60, 400).map { xpLevel(it) })
    }

    @Test fun rowDescriptionAndCardSummary() {
        val monday = sat - 5
        val days = listOf(
            DayLog(monday, xp = 60), DayLog(monday + 1, xp = 25), DayLog(monday + 2, xp = 0, seconds = 300),
            DayLog(monday + 3, xp = 5), DayLog(sat, xp = 90),
        )
        val rows = calendarRows(days, sat)
        assertEquals("Tuần 7/12 - 13/12: học 4 ngày, 180 XP", rows.last().description)
        assertEquals("Tuần 9/11 - 15/11: học 0 ngày, 0 XP", rows.first().description)
        assertEquals("5 tuần gần nhất: học 4 ngày, 180 XP", calendarSummary(rows))
    }

    // ---------- chart text ----------

    @Test fun chartSummaryWording() {
        assertEquals("Điểm kiểm tra từ 6 lên 8 trong 12 ngày", chartSummary("Điểm kiểm tra", 6.0, 8.0, 12, sep = '.'))
        assertEquals("Điểm kiểm tra từ 80 xuống 60 trong 3 ngày", chartSummary("Điểm kiểm tra", 80.0, 60.0, 3, sep = '.'))
        assertEquals("Điểm kiểm tra giữ ở 70 trong 4 ngày", chartSummary("Điểm kiểm tra", 70.2, 69.8, 4, sep = '.'))
        assertEquals(
            "Thời gian phản xạ từ 5.2 xuống 3.1 giây trong 12 ngày",
            chartSummary("Thời gian phản xạ", 5.2, 3.1, 12, digits = 1, unit = " giây", sep = '.'),
        )
        assertEquals("Thời gian phản xạ từ 5,2 xuống 3,1 giây trong 2 ngày", chartSummary("Thời gian phản xạ", 5.2, 3.1, 2, 1, " giây", ','))
    }

    @Test fun axisIsRoundedAndNeverFlat() {
        assertEquals(6.0, chartAxis(listOf(6.4f, 8f, 7f), 0).lo)
        assertEquals(8.0, chartAxis(listOf(6.4f, 7.2f), 0).hi)
        val flat = chartAxis(listOf(5f, 5f), 0)
        assertEquals(listOf(4.0, 5.0, 6.0), listOf(flat.lo, flat.mid, flat.hi))
        val sec = chartAxis(listOf(2.34f, 3.91f), 1)
        assertEquals(2.3, sec.lo, 1e-9)
        assertEquals(4.1, sec.hi, 1e-9) // 4.0 would be an odd 17 steps
    }

    @Test fun middleGridlineLandsOnAStep() {
        listOf(0, 1).forEach { digits ->
            val step = if (digits == 0) 1.0 else 0.1
            val k = if (digits == 0) 1.0 else 10.0
            for (lo in 0..40) for (span in 0..25) {
                val a = (lo + 0.37f) / k.toFloat()
                val b = a + span * 0.31f
                val axis = chartAxis(listOf(a, b), digits)
                val steps = kotlin.math.round((axis.hi - axis.lo) / step).toLong()
                assertEquals(0L, steps % 2, "even number of steps for $a..$b digits $digits")
                assertEquals(axis.mid * k, kotlin.math.round(axis.mid * k).toDouble(), 1e-6, "mid on a step for $a..$b digits $digits")
                assertTrue(axis.lo <= a + 1e-6 && axis.hi >= b - 1e-6)
            }
        }
        // 2.3 .. 4.0 is 17 tenths: hi grows to 4.1 so the middle is 3.2, not 3.15.
        val sec = chartAxis(listOf(2.34f, 3.91f), 1)
        assertEquals(4.1, sec.hi, 1e-9)
        assertEquals(3.2, sec.mid, 1e-9)
    }

    @Test fun testDeltaKeepsSmallChangesAndTheirSign() {
        assertEquals("-0.3", testDeltaText(TestDelta("B1", -1), '.'))
        assertEquals("-0.8", testDeltaText(TestDelta("B1", -3), '.'))
        assertEquals("+0.3", testDeltaText(TestDelta("B1", 1), '.'))
        assertEquals("+20.0", testDeltaText(TestDelta("B1", 80), '.'))
        assertEquals("-2,5", testDeltaText(TestDelta("B1", -10), ','))
        assertEquals("0", testDeltaText(TestDelta("B1", 0), '.'))
        // One point lost in one skill is a drop, not "+0".
        val t = { g: Int -> LevelTest(at = 1, kind = "weekly", cefr = "B1", grammar = g, vocab = 50, listening = 50, speaking = 50) }
        val u = progressUi(checks, stats, listOf(t(59), t(60)), answers, cards, errors, profile, plan, sat, hcm)!!
        assertEquals(-1, u.testDelta!!.rawDiff)
    }

    @Test fun aLearnerWhoSkippedTheTestStillGetsACardThatOffersIt() {
        val u = ui(tests = emptyList())!!
        assertEquals("test/placement", u.levelAction.route)
        assertEquals("Làm bài kiểm tra đầu vào", u.levelAction.label)
        assertEquals("test/weekly", ui()!!.levelAction.route)
    }

    @Test fun percentRoundsHalfAwayFromZeroOnBothSides() {
        listOf(0.4 to 0, 0.5 to 1, 0.6 to 1, 1.4 to 1, 1.5 to 2, 2.5 to 3, 12.0 to 12).forEach { (x, r) ->
            assertEquals(r, roundedPercent(x), "+$x")
            assertEquals(-r, roundedPercent(-x), "-$x")
        }
    }

    @Test fun pointsSitAtTheirDayNotTheirIndex() {
        assertEquals(0f, chartX(10, 10, 20))
        assertEquals(0.3f, chartX(13, 10, 20), 1e-6f)
        assertEquals(1f, chartX(20, 10, 20))
        assertEquals(0f, chartX(10, 10, 10))
        val c = ChartData(listOf(1f, 2f, 3f), listOf(sat - 8, sat - 7, sat))
        assertEquals(listOf(0f, 0.125f, 1f), listOf(0, 1, 2).map { c.xFraction(it) })
        assertEquals(9, c.spanDays)
        // The check chart built by progressUi: a missed day leaves a gap on the axis.
        val gap = listOf(sat - 4, sat - 3, sat).map { DayLog(it, xp = 10, checkScore = 60) }
        val chart = progressUi(gap, stats, tests, answers, cards, errors, profile, plan, sat, hcm)!!.checkChart!!
        assertEquals(listOf(sat - 4, sat - 3, sat), chart.days)
        assertEquals(0.25f, chart.xFraction(1), 1e-6f)
        // The reaction sparkline too: answers on days 0, 1 and 7 back.
        val rows = listOf(0L, 1L, 7L).map { row(sat - it, 3000) }
        val s = latencyTrend(rows, sat, hcm)!!.sparkline!!
        assertEquals(listOf(sat - 7, sat - 1, sat), s.days)
        assertEquals(6f / 7f, s.xFraction(1), 1e-6f)
    }

    @Test fun dates() {
        assertEquals("12/12", dayMonthPadded(sat))
        assertEquals("1/12", dayMonthShort(sat - 11))
        assertEquals("01/12", dayMonthPadded(sat - 11))
    }

    // ---------- vocabulary ----------

    @Test fun vocabularyCountsStagesAndDueCards() {
        assertNull(vocabUi(emptyList(), sat))
        val cards = listOf(
            CardState("a", "t", 1, sat - 1), CardState("b", "t", 1, sat + 3), CardState("c", "t", 2, sat),
            CardState("d", "t", 5, sat + 9), CardState("e", "t", Srs.MASTERED, Long.MAX_VALUE / 2), CardState("f", "t", 0, sat),
        )
        val v = vocabUi(cards, sat)!!
        assertEquals(listOf(3, 1, 0, 0, 1, 1), v.counts)
        assertEquals(6, v.total)
        assertEquals(3, v.due) // a, c, f are due; the mastered card never is; b and d are later
    }

    // ---------- progressUi ----------

    private val stats = Stats(streak = 3, totalXp = 500, todayXp = 10, daysLearned = 12, todayCounts = true)
    private val profile = Profile(level = "B1", goalMinutes = 30, hesitationSec = 4)
    private fun task(id: String, done: Boolean, route: String = "r-$id") = PlanTask(id, Pillar.GRAMMAR, "t", "s", route, 5, done)
    private val plan = listOf(task("a", true), task("b", false), task("c", false))
    private fun test(at: Long, g: Int) = LevelTest(at = at, kind = "weekly", cefr = "B1", grammar = g, vocab = g, listening = g, speaking = g)
    private val tests = listOf(test(2, 80), test(1, 60))
    private val checks = (sat - 4..sat).map { DayLog(it, xp = 20, checkScore = 50 + (it - sat + 4).toInt() * 10) }
    private val cards = listOf(CardState("a", "t", 1, sat - 1))
    private val errors = List(7) { ErrorNote(id = it + 1L, source = "grammar", wrong = "w$it", correct = "c$it") }
    private val answers = List(4) { row(sat, 2000) }

    private fun ui(
        days: List<DayLog>? = checks,
        stats: Stats? = this.stats,
        tests: List<LevelTest>? = this.tests,
        latency: List<LatencyRow>? = answers,
        cards: List<CardState>? = this.cards,
        errors: List<ErrorNote>? = this.errors,
        profile: Profile? = this.profile,
        plan: List<PlanTask>? = this.plan,
    ) = progressUi(days, stats, tests, latency, cards, errors, profile, plan, sat, hcm)

    @Test fun nullUntilEverySourceHasLoaded() {
        assertNull(ui(days = null))
        assertNull(ui(stats = null))
        assertNull(ui(tests = null))
        assertNull(ui(latency = null))
        assertNull(ui(cards = null))
        assertNull(ui(errors = null))
        assertNull(ui(profile = null))
        assertNull(ui(plan = null))
        assertNotNull(ui())
    }

    @Test fun newLearnerBelowTwoDaysEvenWithATestRow() {
        val one = ui(stats = stats.copy(daysLearned = 1))!!
        assertTrue(one.newLearner)
        assertNotNull(one.latestTest)
        assertEquals("r-b", one.startRoute)
        assertNull(one.checkChart); assertNull(one.latency); assertNull(one.vocab); assertNull(one.errors); assertNull(one.calendar)
        assertTrue(ui(stats = stats.copy(daysLearned = 0))!!.newLearner)
        val two = ui(stats = stats.copy(daysLearned = 2))!!
        assertFalse(two.newLearner)
        assertNotNull(two.calendar)
    }

    @Test fun theEmptyCardGoesToQuickWhenThePlanIsDone() {
        assertEquals("quick", ui(plan = plan.map { it.copy(done = true) })!!.startRoute)
        assertEquals("quick", ui(plan = emptyList())!!.startRoute)
    }

    @Test fun cardsAppearAtTheirThresholds() {
        val u = ui()!!
        assertEquals(5, u.checkChart!!.values.size)
        assertEquals(listOf(50f, 60f, 70f, 80f, 90f), u.checkChart!!.values)
        assertEquals(sat - 4, u.checkChart!!.firstDay)
        assertNotNull(u.latency)
        assertEquals(1, u.vocab!!.total)
        assertEquals(7, u.errors!!.count)
        assertEquals(5, u.errors!!.preview.size)
        // A chart needs 2 points, the vocabulary 1 card, the error book 1 error.
        assertNull(ui(days = checks.take(1))!!.checkChart)
        assertNotNull(ui(days = checks.take(2))!!.checkChart)
        assertNull(ui(days = checks.map { it.copy(checkScore = null) })!!.checkChart)
        assertNull(ui(cards = emptyList())!!.vocab)
        assertNull(ui(errors = emptyList())!!.errors)
        assertEquals(1, ui(errors = errors.take(1))!!.errors!!.count)
        assertNull(ui(latency = emptyList())!!.latency)
        assertNull(ui(latency = answers.take(1))!!.latency!!.sparkline)
    }

    @Test fun checkChartKeepsTheLatest30Days() {
        val many = (sat - 40..sat).map { DayLog(it, xp = 10, checkScore = 70) }
        val c = ui(days = many.reversed())!!.checkChart!!
        assertEquals(30, c.values.size)
        assertEquals(sat - 29, c.firstDay)
        assertEquals(sat, c.lastDay)
        assertEquals(30, c.spanDays)
    }

    @Test fun levelCardComparesTheTwoNewestTests() {
        val u = ui()!!
        assertEquals(80, u.latestTest!!.grammar)
        assertEquals(80, u.testDelta!!.rawDiff)
        assertEquals(20.0, u.testDelta!!.averagePoints, 1e-9)
        assertEquals("B1", u.testDelta!!.previousCefr)
        assertNull(ui(tests = tests.take(1))!!.testDelta)
        assertNull(ui(tests = emptyList())!!.latestTest)
    }

    @Test fun statsAndGoalCarryOver() {
        val u = ui(days = checks.dropLast(1) + DayLog(sat, xp = 30, seconds = 20 * 60 + 59))!!
        assertEquals("3", u.streakText)
        assertEquals(500, u.totalXp)
        assertEquals(12, u.daysLearned)
        assertEquals(20, u.minutesToday)
        assertEquals(30, u.goalMinutes)
        assertEquals(4, u.hesitationSec)
        assertEquals("B1", u.level)
        assertEquals("400+", ui(stats = stats.copy(streak = 400))!!.streakText)
    }
}

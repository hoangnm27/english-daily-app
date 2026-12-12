package com.hoangnm27.englishdaily.ui.screens

import com.hoangnm27.englishdaily.core.weekdayOf
import com.hoangnm27.englishdaily.data.CardState
import com.hoangnm27.englishdaily.data.DayLog
import com.hoangnm27.englishdaily.data.ErrorNote
import com.hoangnm27.englishdaily.data.LatencyRow
import com.hoangnm27.englishdaily.data.LevelTest
import com.hoangnm27.englishdaily.data.PlanTask
import com.hoangnm27.englishdaily.data.Profile
import com.hoangnm27.englishdaily.data.Srs
import com.hoangnm27.englishdaily.data.Stats
import com.hoangnm27.englishdaily.data.epochDayOf
import com.hoangnm27.englishdaily.ui.decimalSeparator
import com.hoangnm27.englishdaily.ui.fmtDecimal
import com.hoangnm27.englishdaily.ui.twoDigits
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.number
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.pow
import kotlin.math.sign
import kotlin.math.roundToLong

// Pure logic of the Tiến bộ tab: what it shows, from which numbers, and when a card is hidden.

/** Fewer learned days than this and the tab shows the new-learner view. */
const val NEW_LEARNER_BELOW = 2

/** A chart needs this many points. */
const val MIN_CHART_POINTS = 2

/** A speed window needs this many answers before the headline compares it with the other one. */
const val MIN_WINDOW_ANSWERS = 3

/** The reaction card reads this many days of answers. */
const val LATENCY_DAYS = 30

/** The calendar is this many whole weeks, Monday to Sunday, the last one being this week. */
const val CALENDAR_WEEKS = 5

/** The newest answers the fallback line averages. */
const val RECENT_ANSWERS = 20

/** Points of a chart in day order: [values] and the local epoch [days] they belong to (same length, ascending). */
data class ChartData(val values: List<Float>, val days: List<Long>) {
    val firstDay: Long get() = days.first()
    val lastDay: Long get() = days.last()

    /** Days from the first to the last point, both counted. */
    val spanDays: Int get() = (lastDay - firstDay + 1).toInt()

    /** Where point [i] sits along the X axis, 0 (first day) to 1 (last day), by its day and not its index. */
    fun xFraction(i: Int): Float = chartX(days[i], firstDay, lastDay)
}

/** Position of [day] between [firstDay] (0) and [lastDay] (1); a one-day chart puts it at 0. */
fun chartX(day: Long, firstDay: Long, lastDay: Long): Float =
    if (lastDay <= firstDay) 0f else (day - firstDay).toFloat() / (lastDay - firstDay).toFloat()

/** The Y axis of a chart: [lo] at one end, [hi] at the other, [mid] between. Rounded to the decimals shown. */
data class ChartAxis(val lo: Double, val hi: Double) {
    val mid: Double get() = (lo + hi) / 2
}

/**
 * Axis for [values] shown with [digits] decimals: the minimum rounded down and the maximum rounded up. A flat or
 * nearly flat series is widened by one step on each side, so the three gridline labels always differ.
 */
fun chartAxis(values: List<Float>, digits: Int): ChartAxis {
    val k = 10.0.pow(digits)
    val step = 1.0 / k
    var lo = floor((values.minOrNull() ?: 0f) * k) / k
    var hi = ceil((values.maxOrNull() ?: 0f) * k) / k
    if (hi - lo < 2 * step) { lo -= step; hi += step }
    // An even number of steps puts the middle gridline exactly on a step, so its rounded label is its value.
    if ((((hi - lo) / step).roundToLong()) % 2L != 0L) hi += step
    return ChartAxis(lo, hi)
}

/**
 * The one sentence a screen reader gets for a chart: "Điểm kiểm tra từ 6 lên 8 trong 12 ngày". Values are compared as
 * shown, so two points that print the same read "giữ ở".
 */
fun chartSummary(
    name: String, first: Double, last: Double, spanDays: Int,
    digits: Int = 0, unit: String = "", sep: Char = decimalSeparator(),
): String {
    val k = 10.0.pow(digits)
    val a = (first * k).roundToLong()
    val b = (last * k).roundToLong()
    val f = fmtDecimal(first, digits, sep)
    val l = fmtDecimal(last, digits, sep)
    return when {
        b > a -> "$name từ $f lên $l$unit trong $spanDays ngày"
        b < a -> "$name từ $f xuống $l$unit trong $spanDays ngày"
        else -> "$name giữ ở $f$unit trong $spanDays ngày"
    }
}

/** An epoch day as "d/M" (no leading zeros), for a calendar row. */
fun dayMonthShort(day: Long): String = LocalDate.fromEpochDays(day).let { "${it.day}/${it.month.number}" }

/** An epoch day as "dd/MM", for a chart axis. */
fun dayMonthPadded(day: Long): String = LocalDate.fromEpochDays(day).let { twoDigits(it.day) + "/" + twoDigits(it.month.number) }

// ---------- reaction speed ----------

enum class Trend { Faster, Slower, Same }

/** "Nhanh hơn 12% so với 7 ngày trước": [percent] is the size of the change, never negative. */
data class LatencyHeadline(val trend: Trend, val percent: Int)

/** Average seconds of the answers of one local day. */
data class LatencyDay(val day: Long, val sec: Double)

/**
 * The reaction-speed card. [headline] is set only when each of the two windows has [MIN_WINDOW_ANSWERS] answers;
 * [windowAvgSec] is then the average of this week's window. [sparkline] needs two days. [recentAvgSec] is the average
 * of the newest [RECENT_ANSWERS] answers.
 */
data class LatencyTrend(
    val headline: LatencyHeadline?,
    val windowAvgSec: Double?,
    val sparkline: ChartData?,
    val recentAvgSec: Double,
    val answers: Int,
)

/** Rounds half away from zero, so +x and -x give mirrored results (roundToInt rounds ties up, round() ties to even). */
fun roundedPercent(raw: Double): Int = (sign(raw) * floor(abs(raw) + 0.5)).toInt()

/**
 * Reaction speed from [rows] (answers with a real latency), on local days of [zone]. This week is [today]-6..[today],
 * last week [today]-13..[today]-7. Returns null when there are no answers at all.
 */
fun latencyTrend(rows: List<LatencyRow>, today: Long, zone: TimeZone): LatencyTrend? {
    val inRange = rows.filter { it.latencyMs > 0 }
        .map { epochDayOf(it.at, zone) to it }
        .filter { (d, _) -> d in (today - LATENCY_DAYS + 1)..today }
        .sortedBy { it.second.at }
    if (inRange.isEmpty()) return null
    fun avg(from: Long, to: Long): Pair<Int, Double> {
        val l = inRange.filter { (d, _) -> d in from..to }.map { it.second.latencyMs / 1000.0 }
        return l.size to (if (l.isEmpty()) 0.0 else l.average())
    }
    val (thisN, thisAvg) = avg(today - 6, today)
    val (lastN, lastAvg) = avg(today - 13, today - 7)
    val headline = if (thisN >= MIN_WINDOW_ANSWERS && lastN >= MIN_WINDOW_ANSWERS) {
        val pct = roundedPercent((lastAvg - thisAvg) / lastAvg * 100)
        when {
            pct >= 1 -> LatencyHeadline(Trend.Faster, pct)
            pct <= -1 -> LatencyHeadline(Trend.Slower, -pct)
            else -> LatencyHeadline(Trend.Same, 0)
        }
    } else null
    val daily = inRange.groupBy({ it.first }, { it.second.latencyMs / 1000.0 }).entries
        .sortedBy { it.key }.map { LatencyDay(it.key, it.value.average()) }
    val sparkline = if (daily.size >= MIN_CHART_POINTS) {
        ChartData(daily.map { it.sec.toFloat() }, daily.map { it.day })
    } else null
    return LatencyTrend(
        headline = headline,
        windowAvgSec = if (headline != null) thisAvg else null,
        sparkline = sparkline,
        recentAvgSec = inRange.takeLast(RECENT_ANSWERS).map { it.second.latencyMs / 1000.0 }.average(),
        answers = inRange.size,
    )
}

// ---------- calendar ----------

/** 0 = no XP, 1 = 1..19, 2 = 20..59, 3 = 60 or more. */
fun xpLevel(xp: Int): Int = when {
    xp >= 60 -> 3
    xp >= 20 -> 2
    xp >= 1 -> 1
    else -> 0
}

data class CalendarCell(val day: Long, val xp: Int, val level: Int, val isToday: Boolean, val isFuture: Boolean)

/** One week of the calendar, Monday first. [index] counts from 1, oldest first. */
data class CalendarRow(val index: Int, val cells: List<CalendarCell>) {
    val firstDay: Long get() = cells.first().day
    val lastDay: Long get() = cells.last().day
    val daysLearned: Int get() = cells.count { it.xp > 0 }
    val xp: Int get() = cells.sumOf { it.xp }

    /** What a screen reader says for the whole row: "Tuần 1/12 - 7/12: học 5 ngày, 180 XP". */
    val description: String get() = "Tuần ${dayMonthShort(firstDay)} - ${dayMonthShort(lastDay)}: học $daysLearned ngày, $xp XP"
}

/** The Monday of the first row: this week's Monday minus the weeks before it. */
fun calendarStart(today: Long): Long = today - weekdayOf(today) - 7L * (CALENDAR_WEEKS - 1)

/**
 * [CALENDAR_WEEKS] whole rows, Monday to Sunday, the last one being [today]'s week. Cells after [today] are future
 * and carry no XP.
 */
fun calendarRows(days: List<DayLog>, today: Long): List<CalendarRow> {
    val byDay = days.associateBy { it.day }
    val start = calendarStart(today)
    return (0 until CALENDAR_WEEKS).map { w ->
        CalendarRow(w + 1, (0..6).map { i ->
            val d = start + 7L * w + i
            val xp = if (d > today) 0 else byDay[d]?.xp ?: 0
            CalendarCell(d, xp, xpLevel(xp), isToday = d == today, isFuture = d > today)
        })
    }
}

/** The one line for the whole calendar card: "5 tuần gần nhất: học 20 ngày, 540 XP". */
fun calendarSummary(rows: List<CalendarRow>): String =
    "$CALENDAR_WEEKS tuần gần nhất: học ${rows.sumOf { it.daysLearned }} ngày, ${rows.sumOf { it.xp }} XP"

// ---------- vocabulary ----------

/** Cards per stage (index 0 = stage 1 ... index 5 = mastered), and how many are due. */
data class VocabUi(val counts: List<Int>, val total: Int, val due: Int)

fun vocabUi(cards: List<CardState>, today: Long): VocabUi? {
    if (cards.isEmpty()) return null
    val counts = MutableList(6) { 0 }
    cards.forEach { counts[(if (it.stage >= Srs.MASTERED) 6 else it.stage.coerceAtLeast(1)) - 1]++ }
    return VocabUi(counts, cards.size, cards.count { it.dueDay <= today && it.stage < Srs.MASTERED })
}

// ---------- the tab ----------

/**
 * How the latest placement or weekly test compares with the one before it. [rawDiff] is the difference of the four
 * skill scores added up, so a small change is never lost to integer division; sign and colour come from it.
 */
data class TestDelta(val previousCefr: String, val rawDiff: Int) {
    /** The change in the average score of the four skills. */
    val averagePoints: Double get() = rawDiff / 4.0
}

/** "+2,5", "-0,3" or "0": the average change with its sign, from the raw difference. */
fun testDeltaText(d: TestDelta, sep: Char = decimalSeparator()): String = when {
    d.rawDiff > 0 -> "+" + fmtDecimal(d.averagePoints, 1, sep)
    d.rawDiff < 0 -> fmtDecimal(d.averagePoints, 1, sep)
    else -> "0"
}

data class ErrorBookUi(val count: Int, val preview: List<ErrorNote>)

/**
 * Everything the Tiến bộ tab draws. In the new-learner view ([newLearner]) every card but the level card is null.
 * [startRoute] is where the empty card's button goes: the next open task of today's plan, or "quick" when it is done.
 */
data class ProgressUi(
    val streakText: String,
    val totalXp: Int,
    val daysLearned: Int,
    val newLearner: Boolean,
    val startRoute: String,
    val level: String,
    val latestTest: LevelTest?,
    /** The level card's one filled button: the placement test for a learner who has none, else the weekly retake. */
    val levelAction: LevelCardAction,
    val testDelta: TestDelta?,
    val checkChart: ChartData?,
    val latency: LatencyTrend?,
    val vocab: VocabUi?,
    val errors: ErrorBookUi?,
    val calendar: List<CalendarRow>?,
    val goalMinutes: Int,
    val minutesToday: Int,
    val hesitationSec: Int,
)

/** Daily-check points on the chart: the latest [MAX_CHECK_POINTS] days with a score. */
const val MAX_CHECK_POINTS = 30

/** The error book shows this many of the newest errors. */
const val ERROR_PREVIEW = 5

/**
 * The tab's state, or null while any source is still loading (every source starts as null), so it never draws zeros
 * first and then fills in. [tests] and [errors] are newest first, as the DAO returns them; [latency] holds the answers
 * of the last [LATENCY_DAYS] days.
 */
fun progressUi(
    days: List<DayLog>?,
    stats: Stats?,
    tests: List<LevelTest>?,
    latency: List<LatencyRow>?,
    cards: List<CardState>?,
    errors: List<ErrorNote>?,
    profile: Profile?,
    plan: List<PlanTask>?,
    today: Long,
    zone: TimeZone = TimeZone.currentSystemDefault(),
): ProgressUi? {
    if (days == null || stats == null || tests == null || latency == null || cards == null || errors == null ||
        profile == null || plan == null) return null
    val newLearner = stats.daysLearned < NEW_LEARNER_BELOW
    val latest = tests.firstOrNull()
    val prev = tests.getOrNull(1)
    val delta = if (latest != null && prev != null) {
        fun sum(t: LevelTest) = t.grammar + t.vocab + t.listening + t.speaking
        TestDelta(prev.cefr, sum(latest) - sum(prev))
    } else null
    val checks = days.filter { it.checkScore != null }.sortedBy { it.day }.takeLast(MAX_CHECK_POINTS)
    return ProgressUi(
        streakText = stats.streakText,
        totalXp = stats.totalXp,
        daysLearned = stats.daysLearned,
        newLearner = newLearner,
        startRoute = plan.firstOrNull { !it.done }?.route ?: "quick",
        level = profile.level,
        latestTest = latest,
        levelAction = levelCardAction(tests),
        testDelta = delta,
        checkChart = if (newLearner || checks.size < MIN_CHART_POINTS) null
        else ChartData(checks.map { it.checkScore!!.toFloat() }, checks.map { it.day }),
        latency = if (newLearner) null else latencyTrend(latency, today, zone),
        vocab = if (newLearner) null else vocabUi(cards, today),
        errors = if (newLearner || errors.isEmpty()) null else ErrorBookUi(errors.size, errors.take(ERROR_PREVIEW)),
        calendar = if (newLearner) null else calendarRows(days, today),
        goalMinutes = profile.goalMinutes,
        minutesToday = (days.firstOrNull { it.day == today }?.seconds ?: 0) / 60,
        hesitationSec = profile.hesitationSec,
    )
}

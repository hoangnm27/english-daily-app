package com.hoangnm27.englishdaily.core

import com.hoangnm27.englishdaily.data.DayLog
import com.hoangnm27.englishdaily.data.LevelTest
import com.hoangnm27.englishdaily.data.PlanTask
import com.hoangnm27.englishdaily.data.Profile
import com.hoangnm27.englishdaily.data.ProgressRepository
import com.hoangnm27.englishdaily.data.Stats

/** One day of the current week on Home: Monday first. */
data class WeekDot(val day: Long, val weekday: Int, val done: Boolean, val isToday: Boolean, val isFuture: Boolean)

/** The single low-weight test prompt on Home, or none. */
sealed interface TestPrompt {
    data object Placement : TestPrompt
    data class LevelUp(val level: String, val percent: Int, val next: String) : TestPrompt
    data object Weekly : TestPrompt
}

/** Everything Home draws, built only when every source has loaded (see [homeUi]). */
data class HomeUi(
    val name: String,
    val level: String,
    val goalMinutes: Int,
    val minutesToday: Int,
    val xpToday: Int,
    val streak: Int,
    /** The streak as drawn: "400+" when it is longer than the days it is counted over. */
    val streakText: String,
    val week: List<WeekDot>,
    val tasks: List<PlanTask>,
    val next: PlanTask?,
    val doneCount: Int,
    val planMinutes: Int,
    val testPrompt: TestPrompt?,
    val errorCount: Int,
)

/** 0 = Monday ... 6 = Sunday. Epoch day 0 (1970-01-01) was a Thursday. */
fun weekdayOf(epochDay: Long): Int = (epochDay + 3).mod(7L).toInt()

/** Short Vietnamese weekday names, Monday first, indexed like [weekdayOf]. */
val weekdayShortVi = listOf("T2", "T3", "T4", "T5", "T6", "T7", "CN")

/** Monday..Sunday of the week that contains [today]; a day is done when it counts toward the streak. */
fun weekStrip(days: List<DayLog>, today: Long): List<WeekDot> {
    val byDay = days.associateBy { it.day }
    val monday = today - weekdayOf(today)
    return (0..6).map { i ->
        val d = monday + i
        WeekDot(
            day = d, weekday = i,
            done = byDay[d]?.let { ProgressRepository.countsForStreak(it) } ?: false,
            isToday = d == today, isFuture = d > today,
        )
    }
}

/** Share of today's goal, 0..1. A goal of 0 shows nothing, so it is 0. */
fun goalProgress(secondsToday: Int, goalMinutes: Int): Float =
    if (goalMinutes <= 0) 0f else (secondsToday / 60f / goalMinutes).coerceIn(0f, 1f)

private const val DAY_MS = 86_400_000L

/**
 * Home's state, or null while any source is still loading. Home draws nothing from partial data, so the hero
 * never says "Xong bài hôm nay" before the plan arrives and the test row never changes kind after it appears.
 * [stats] is `ProgressRepository.stats`, the same source Tiến bộ and the lesson-complete screen read.
 */
fun homeUi(
    profile: Profile?,
    plan: List<PlanTask>?,
    tests: List<LevelTest>?,
    days: List<DayLog>?,
    stats: Stats?,
    levelProgress: Triple<String, Int, String?>?,
    errorCount: Int?,
    today: Long,
    now: Long,
): HomeUi? {
    if (profile == null || plan == null || tests == null || days == null || stats == null || levelProgress == null || errorCount == null) return null
    val todayLog = days.firstOrNull { it.day == today }
    val (lv, pct, nextLevel) = levelProgress
    val daysSinceTest = tests.firstOrNull()?.let { (now - it.at) / DAY_MS }
    val prompt = when {
        tests.isEmpty() -> TestPrompt.Placement
        pct >= 80 && nextLevel != null -> TestPrompt.LevelUp(lv, pct, nextLevel)
        daysSinceTest != null && daysSinceTest >= 7 -> TestPrompt.Weekly
        else -> null
    }
    return HomeUi(
        name = profile.name,
        level = profile.level,
        goalMinutes = profile.goalMinutes,
        minutesToday = (todayLog?.seconds ?: 0) / 60,
        xpToday = stats.todayXp,
        streak = stats.streak,
        streakText = stats.streakText,
        week = weekStrip(days, today),
        tasks = plan,
        next = plan.firstOrNull { !it.done },
        doneCount = plan.count { it.done },
        planMinutes = plan.sumOf { it.minutes },
        testPrompt = prompt,
        errorCount = errorCount,
    )
}

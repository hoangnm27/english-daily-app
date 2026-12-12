package com.hoangnm27.englishdaily.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runComposeUiTest
import com.hoangnm27.englishdaily.data.CardState
import com.hoangnm27.englishdaily.data.DayLog
import com.hoangnm27.englishdaily.data.ErrorNote
import com.hoangnm27.englishdaily.data.LatencyRow
import com.hoangnm27.englishdaily.data.LevelTest
import com.hoangnm27.englishdaily.data.Pillar
import com.hoangnm27.englishdaily.data.PlanTask
import com.hoangnm27.englishdaily.data.Profile
import com.hoangnm27.englishdaily.data.Stats
import com.hoangnm27.englishdaily.data.dayStartMillis
import com.hoangnm27.englishdaily.ui.screens.ProgressContent
import com.hoangnm27.englishdaily.ui.screens.ProgressUi
import com.hoangnm27.englishdaily.ui.screens.calendarRows
import com.hoangnm27.englishdaily.ui.screens.calendarSummary
import com.hoangnm27.englishdaily.ui.screens.chartSummary
import com.hoangnm27.englishdaily.ui.screens.progressUi
import kotlinx.datetime.TimeZone
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Renders the Tiến bộ tab from a fixed [ProgressUi] on iOS (docs/plans/v3.17.0-progress.md, R1-6): the chart and
 * calendar nodes exist with their screen-reader descriptions. Visual layout on iOS is checked on the iPad.
 */
@OptIn(ExperimentalTestApi::class)
class ProgressContentUiTest {
    // 2026-12-12, a Saturday, in Vietnam.
    private val sat = 20799L
    private val hcm = TimeZone.of("Asia/Ho_Chi_Minh")
    private fun answer(day: Long, ms: Long) = LatencyRow(dayStartMillis(day, hcm) + 12 * 3_600_000L, ms)

    private val days = (sat - 12..sat).map { DayLog(it, xp = if (it % 3L == 0L) 0 else 30, checkScore = 50 + (it - sat + 12).toInt() * 3) }
    private val latency = (0..12).flatMap { d -> List(3) { answer(sat - d, 3000L + d * 100) } }
    private val plan = listOf(PlanTask("grammar", Pillar.GRAMMAR, "t", "s", "grammar/g01", 5, false))

    private fun ui(daysLearned: Int): ProgressUi = progressUi(
        days = days,
        stats = Stats(streak = 2, totalXp = 330, todayXp = 30, daysLearned = daysLearned, todayCounts = true),
        tests = listOf(LevelTest(at = 2, kind = "weekly", cefr = "A2", grammar = 70, vocab = 60, listening = 50, speaking = 40)),
        latency = latency,
        cards = listOf(CardState("a", "t", 1, sat - 1), CardState("b", "t", 3, sat + 5)),
        errors = listOf(ErrorNote(id = 1, source = "grammar", wrong = "I goed", correct = "I went")),
        profile = Profile(level = "A2"),
        plan = plan,
        today = sat,
        zone = hcm,
    )!!

    @Test fun chartAndCalendarNodesCarryTheirDescriptions() = runComposeUiTest {
        val u = ui(daysLearned = 8)
        setContent { MaterialTheme { ProgressContent(u, {}) } }

        val check = u.checkChart!!
        onNodeWithContentDescription(
            chartSummary("Điểm kiểm tra", check.values.first().toDouble(), check.values.last().toDouble(), check.spanDays),
        ).assertExists()
        val speed = u.latency!!.sparkline!!
        onNodeWithContentDescription(
            chartSummary("Thời gian phản xạ", speed.values.first().toDouble(), speed.values.last().toDouble(), speed.spanDays, digits = 1, unit = " giây"),
        ).assertExists()

        val rows = calendarRows(days, sat)
        assertEquals(5, rows.size)
        onNodeWithContentDescription(calendarSummary(rows)).assertExists()
        rows.forEach { onNodeWithContentDescription(it.description).assertExists() }
        onNodeWithContentDescription("Từ vựng theo giai đoạn: Mới học 1, 3 ngày 0, 1 tuần 1, 2 tuần 0, 3 tuần 0, Đã thuộc 0").assertExists()
        onNodeWithText("Ôn ngay (1)").assertExists()
    }

    @Test fun newLearnerViewShowsTheEmptyCardAndItsButton() = runComposeUiTest {
        val u = ui(daysLearned = 1)
        var opened = ""
        setContent { MaterialTheme { ProgressContent(u) { opened = it } } }
        onNodeWithText("Học vài ngày để thấy tiến bộ ở đây").assertExists()
        onNodeWithText("Trình độ: A2").assertExists()
        onNodeWithText("Học bài hôm nay").performClick()
        assertEquals("grammar/g01", opened)
    }
}

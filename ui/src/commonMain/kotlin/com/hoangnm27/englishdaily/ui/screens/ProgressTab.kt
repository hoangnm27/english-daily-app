package com.hoangnm27.englishdaily.ui.screens

import androidx.compose.animation.Crossfade
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.hoangnm27.englishdaily.core.weekdayShortVi
import com.hoangnm27.englishdaily.data.Srs
import com.hoangnm27.englishdaily.data.dayStartMillis
import com.hoangnm27.englishdaily.data.today
import com.hoangnm27.englishdaily.ui.ReadingMax
import com.hoangnm27.englishdaily.ui.components.DelayedSkeleton
import com.hoangnm27.englishdaily.ui.components.HostAction
import com.hoangnm27.englishdaily.ui.components.HostState
import com.hoangnm27.englishdaily.ui.components.InfoCard
import com.hoangnm27.englishdaily.ui.components.LocalApp
import com.hoangnm27.englishdaily.ui.components.StateHost
import com.hoangnm27.englishdaily.ui.fmtDecimal
import com.hoangnm27.englishdaily.ui.tabInsets
import com.hoangnm27.englishdaily.ui.tabPadding
import com.hoangnm27.englishdaily.ui.theme.Gold
import com.hoangnm27.englishdaily.ui.theme.Good
import com.hoangnm27.englishdaily.ui.theme.Warn

// ======================= PROGRESS =======================

/**
 * Loads every source of the tab as null first, then draws [ProgressContent] only once [progressUi] has all of them, so
 * the tab never shows zeros and then fills in. A short load shows the plain background, a long one a skeleton.
 */
@Composable
fun ProgressScreen(go: (String) -> Unit) {
    val app = LocalApp.current
    val day = today()
    val days by app.progress.recentDays.collectAsState(initial = null)
    val stats by app.progress.stats.collectAsState(initial = null)
    val tests by app.progress.tests.collectAsState(initial = null)
    val latency by remember(day) { app.progress.latencySince(dayStartMillis(day - LATENCY_DAYS + 1)) }.collectAsState(initial = null)
    val cards by app.progress.allCards.collectAsState(initial = null)
    val errors by app.progress.errors.collectAsState(initial = null)
    val profile by app.prefs.profile.collectAsState(initial = null)
    val plan by remember { app.progress.plan() }.collectAsState(initial = null)
    val ui = progressUi(days, stats, tests, latency, cards, errors, profile, plan, day)

    Crossfade(targetState = ui != null, label = "progress") { ready ->
        if (ready && ui != null) ProgressContent(ui, go)
        else DelayedSkeleton { ProgressSkeleton() }
    }
}

/** Grey shapes where the tiles and cards will be; [DelayedSkeleton] shows them only when loading is slow. */
@Composable
private fun ProgressSkeleton() {
    val c = MaterialTheme.colorScheme.surfaceVariant
    BoxWithConstraints(Modifier.fillMaxSize().tabInsets()) {
        Column(Modifier.fillMaxSize().padding(tabPadding(maxWidth, ReadingMax)), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.fillMaxWidth(0.4f).height(32.dp).clip(RoundedCornerShape(8.dp)).background(c))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                repeat(3) { Box(Modifier.weight(1f).height(96.dp).clip(RoundedCornerShape(16.dp)).background(c)) }
            }
            repeat(3) { Box(Modifier.fillMaxWidth().height(120.dp).clip(RoundedCornerShape(16.dp)).background(c)) }
        }
    }
}

/** The tab for a fixed [ui]: no flows, no clock, so a test can render it. [go] opens a route. */
@Composable
fun ProgressContent(ui: ProgressUi, go: (String) -> Unit) {
    BoxWithConstraints(Modifier.fillMaxSize().tabInsets()) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(tabPadding(maxWidth, ReadingMax)),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("Tiến bộ", style = MaterialTheme.typography.headlineMedium)
            Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatTile(Icons.Filled.LocalFireDepartment, Warn, ui.streakText, "chuỗi ngày", Modifier.weight(1f).fillMaxHeight())
                StatTile(Icons.Filled.Bolt, Gold, "${ui.totalXp}", "tổng XP", Modifier.weight(1f).fillMaxHeight())
                StatTile(Icons.Filled.CheckCircle, Good, "${ui.daysLearned}", "ngày đã học", Modifier.weight(1f).fillMaxHeight())
            }
            if (ui.newLearner) {
                InfoCard {
                    StateHost(
                        HostState.Empty(Icons.Filled.Insights, "Học vài ngày để thấy tiến bộ ở đây", HostAction("Học bài hôm nay") { go(ui.startRoute) }),
                    ) { }
                }
            }
            LevelCard(ui, go)
            ui.checkChart?.let { c ->
                InfoCard {
                    Text("Điểm kiểm tra hằng ngày", style = MaterialTheme.typography.titleMedium)
                    LineChart(
                        c, MaterialTheme.colorScheme.primary,
                        chartSummary("Điểm kiểm tra", c.values.first().toDouble(), c.values.last().toDouble(), c.spanDays),
                    )
                }
            }
            ui.latency?.let { LatencyCard(it, ui.hesitationSec) }
            ui.vocab?.let { VocabCard(it, go) }
            ui.errors?.let { e ->
                InfoCard(onClick = { go("errors") }) {
                    Text("Sổ lỗi (${e.count})", style = MaterialTheme.typography.titleMedium)
                    e.preview.forEach { n ->
                        HorizontalDivider(Modifier.padding(vertical = 6.dp))
                        Text("Bạn nói: ${n.wrong}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
                        Text("Nên nói: ${n.correct}", style = MaterialTheme.typography.bodyMedium, color = Good)
                    }
                    Text("Bấm để ôn lại", style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(top = 6.dp))
                }
            }
            ui.calendar?.let { CalendarCard(it, ui.minutesToday, ui.goalMinutes) }
        }
    }
}

@Composable
private fun LevelCard(ui: ProgressUi, go: (String) -> Unit) {
    InfoCard {
        Text("Trình độ: ${ui.level}", style = MaterialTheme.typography.titleMedium)
        val t = ui.latestTest
        if (t != null) {
            SkillBar("Ngữ pháp", t.grammar); SkillBar("Từ vựng", t.vocab); SkillBar("Nghe", t.listening); SkillBar("Nói (ước lượng)", t.speaking)
            ui.testDelta?.let { d ->
                Text(
                    "So với lần trước (${d.previousCefr}): ${testDeltaText(d)} điểm trung bình",
                    color = when { d.rawDiff > 0 -> Good; d.rawDiff < 0 -> Warn; else -> MaterialTheme.colorScheme.onSurfaceVariant }, modifier = Modifier.padding(top = 6.dp),
                )
            }
            Text(
                "Điểm nói hiện chỉ ước lượng theo nội dung và độ dài câu trả lời, chưa chấm phát âm.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp),
            )
        } else Text("Chưa có bài kiểm tra - trình độ đang lấy theo lựa chọn lúc đầu")
        // The one filled primary button of the tab (the empty card's action is a text button).
        Button(onClick = { go(if (t == null) "test/placement" else "test/weekly") }, modifier = Modifier.padding(top = 8.dp)) {
            Text(if (t == null) "Làm bài kiểm tra đầu vào" else "Kiểm tra lại ngay")
        }
    }
}

@Composable
private fun LatencyCard(l: LatencyTrend, hesitationSec: Int) {
    InfoCard {
        Text("Phản xạ nói", style = MaterialTheme.typography.titleMedium)
        val h = l.headline
        if (h != null) {
            Text(
                when (h.trend) {
                    Trend.Faster -> "Nhanh hơn ${h.percent}% so với 7 ngày trước"
                    Trend.Slower -> "Chậm hơn ${h.percent}% so với 7 ngày trước"
                    Trend.Same -> "Giữ nguyên tốc độ"
                },
                style = MaterialTheme.typography.titleSmall,
                color = if (h.trend == Trend.Faster) Good else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(top = 4.dp),
            )
            Text(
                "Trung bình 7 ngày gần nhất: ${fmtDecimal(l.windowAvgSec ?: 0.0, 1)}s",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else Text(
            "Trung bình ${RECENT_ANSWERS} câu gần nhất: ${fmtDecimal(l.recentAvgSec, 1)}s - ngưỡng ngập ngừng ${hesitationSec}s",
            style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 4.dp),
        )
        l.sparkline?.let { s ->
            LineChart(
                s, MaterialTheme.colorScheme.tertiary,
                chartSummary("Thời gian phản xạ", s.values.first().toDouble(), s.values.last().toDouble(), s.spanDays, digits = 1, unit = " giây"),
                invert = true, digits = 1,
            )
            Text("Giây mỗi câu - nhanh hơn ở trên", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** Colours of the six vocabulary stages, from "new" to "mastered": the neutral outline towards the good colour. */
@Composable
private fun stageColors(): List<Color> {
    val from = MaterialTheme.colorScheme.outline
    val to = Good
    return (0..5).map { lerp(from, to, it / 5f) }
}

@Composable
private fun VocabCard(v: VocabUi, go: (String) -> Unit) {
    InfoCard {
        Text("Từ vựng (${v.total} từ)", style = MaterialTheme.typography.titleMedium)
        val colors = stageColors()
        val labels = (1..6).map { Srs.stageLabel(it) }
        val description = "Từ vựng theo giai đoạn: " + labels.indices.joinToString(", ") { "${labels[it]} ${v.counts[it]}" }
        Row(
            Modifier.fillMaxWidth().padding(top = 8.dp).height(14.dp).clip(RoundedCornerShape(7.dp))
                .semantics { contentDescription = description },
        ) {
            v.counts.forEachIndexed { i, n -> if (n > 0) Box(Modifier.weight(n.toFloat()).fillMaxHeight().background(colors[i])) }
        }
        // The bar already says everything to a screen reader, so the legend is for the eyes only.
        Column(Modifier.padding(top = 10.dp).clearAndSetSemantics { }, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            (0..1).forEach { r ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    (0..2).forEach { c ->
                        val i = r * 3 + c
                        Column(Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.size(12.dp).clip(RoundedCornerShape(3.dp)).background(colors[i]))
                                Spacer(Modifier.width(6.dp))
                                Text("${v.counts[i]}", fontWeight = FontWeight.Bold)
                            }
                            Text(labels[i], style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
        if (v.due > 0) FilledTonalButton(onClick = { go("vocab/session") }, modifier = Modifier.padding(top = 10.dp)) { Text("Ôn ngay (${v.due})") }
        else Text("Không có từ đến hạn hôm nay", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 10.dp))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CalendarCard(rows: List<CalendarRow>, minutesToday: Int, goalMinutes: Int) {
    InfoCard {
        // One node for the card, one per row below it: 35 cells are not 35 stops for a screen reader.
        Text(
            "$CALENDAR_WEEKS tuần gần nhất", style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.semantics { contentDescription = calendarSummary(rows) },
        )
        Row(Modifier.fillMaxWidth().padding(top = 8.dp).clearAndSetSemantics { }, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            weekdayShortVi.forEach { d ->
                Text(d, Modifier.weight(1f), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
            }
        }
        rows.forEach { row ->
            Row(
                Modifier.fillMaxWidth().padding(top = 4.dp).clearAndSetSemantics { contentDescription = row.description },
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                row.cells.forEach { CalendarDot(it, Modifier.weight(1f)) }
            }
        }
        FlowRow(
            Modifier.padding(top = 10.dp).semantics(mergeDescendants = true) { },
            horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text("XP mỗi ngày:", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            listOf(0 to "0", 1 to "1-19", 2 to "20-59", 3 to "60+").forEach { (level, text) ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(14.dp).clip(RoundedCornerShape(3.dp)).background(cellFill(level)), contentAlignment = Alignment.Center) {
                        CellDot(level)
                    }
                    Spacer(Modifier.width(4.dp))
                    Text(text, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        Text(
            "Hôm nay đã học $minutesToday phút / mục tiêu $goalMinutes phút",
            style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 6.dp),
        )
    }
}

@Composable
private fun cellFill(level: Int): Color = when (level) {
    3 -> Good
    2 -> Good.copy(alpha = 0.55f)
    1 -> Good.copy(alpha = 0.25f)
    else -> MaterialTheme.colorScheme.surfaceVariant
}

/** The dot of a calendar cell: bigger for more XP, so the level shows without colour too. */
@Composable
private fun CellDot(level: Int) {
    val size = when (level) { 3 -> 8.dp; 2 -> 6.dp; 1 -> 4.dp; else -> return }
    Box(Modifier.size(size).clip(CircleShape).background(if (level >= 3) MaterialTheme.colorScheme.surface else Good))
}

@Composable
private fun CalendarDot(c: CalendarCell, modifier: Modifier) {
    val shape = RoundedCornerShape(6.dp)
    if (c.isFuture) { Box(modifier.height(32.dp)); return }
    Box(
        modifier.height(32.dp).clip(shape).background(cellFill(c.level))
            .then(if (c.isToday) Modifier.border(2.dp, MaterialTheme.colorScheme.primary, shape) else Modifier),
        contentAlignment = Alignment.Center,
    ) { CellDot(c.level) }
}

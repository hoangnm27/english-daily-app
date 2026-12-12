package com.hoangnm27.englishdaily.ui.screens

import androidx.compose.animation.Crossfade
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.ui.unit.LayoutDirection
import com.hoangnm27.englishdaily.ui.HomeWideMax
import com.hoangnm27.englishdaily.ui.LocalWidthClass
import com.hoangnm27.englishdaily.ui.ReadingMax
import com.hoangnm27.englishdaily.ui.homeColumns
import com.hoangnm27.englishdaily.ui.tabInsets
import com.hoangnm27.englishdaily.ui.tabPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import kotlinx.datetime.toLocalDateTime
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hoangnm27.englishdaily.core.HomeUi
import com.hoangnm27.englishdaily.core.TestPrompt
import com.hoangnm27.englishdaily.core.WeekDot
import com.hoangnm27.englishdaily.core.goalProgress
import com.hoangnm27.englishdaily.core.homeUi
import com.hoangnm27.englishdaily.core.weekdayShortVi
import com.hoangnm27.englishdaily.data.Emoji
import com.hoangnm27.englishdaily.data.LearnerProfile
import com.hoangnm27.englishdaily.data.ProfilesState
import com.hoangnm27.englishdaily.data.nowMillis
import com.hoangnm27.englishdaily.data.today
import com.hoangnm27.englishdaily.ui.LocalTabNavigator
import com.hoangnm27.englishdaily.ui.components.LocalApp
import com.hoangnm27.englishdaily.ui.components.LocalProfileSwitcher
import com.hoangnm27.englishdaily.ui.components.DelayedSkeleton
import com.hoangnm27.englishdaily.ui.components.Pill
import com.hoangnm27.englishdaily.ui.components.WEAK_LABEL
import com.hoangnm27.englishdaily.ui.components.RetroStripes
import com.hoangnm27.englishdaily.ui.theme.Good
import com.hoangnm27.englishdaily.ui.theme.TitanRed
import com.hoangnm27.englishdaily.ui.theme.Warn
import com.hoangnm27.englishdaily.ui.theme.pillarColor

// ======================= HOME =======================

/** The diameter of the daily-goal ring on Hôm nay. */
private val RING_DIAMETER = 56.dp

/** The largest font scale the ring label follows; above it the label stays this size. */
internal const val RING_LABEL_MAX_FONT_SCALE = 1.15f

internal fun ringLabelFontScale(systemScale: Float): Float = minOf(systemScale, RING_LABEL_MAX_FONT_SCALE)

/** Font size (sp at font scale 1) of the minutes in the ring: 28 percent of the ring's diameter. */
internal fun ringNumberSp(diameter: Dp): Float = diameter.value * 0.28f

/** Font size (sp at font scale 1) of the "/30p" under it: 19 percent of the ring's diameter. */
internal fun ringUnitSp(diameter: Dp): Float = diameter.value * 0.19f

/**
 * The subtitle of a plan row: the pillar name and the plan's own text. When the title already starts with the pillar name
 * ("Ngữ pháp: am / is / are") the name is not repeated.
 */
internal fun planRowSubtitle(title: String, pillarName: String, subtitle: String): String {
    val repeated = title.startsWith(pillarName) && (title.length == pillarName.length || !title[pillarName.length].isLetter())
    return if (repeated) subtitle else "$pillarName - $subtitle"
}

private val weekdayLong = listOf("thứ 2", "thứ 3", "thứ 4", "thứ 5", "thứ 6", "thứ 7", "chủ nhật")

@Composable
fun HomeScreen(go: (String) -> Unit) {
    val app = LocalApp.current
    // Every source starts as null: Home draws only when all of them have loaded (see homeUi), so nothing on it
    // shows a wrong state for a frame and then changes.
    val profile by app.prefs.profile.collectAsState(initial = null)
    val plan by remember { app.progress.plan() }.collectAsState(initial = null)
    val tests by app.progress.tests.collectAsState(initial = null)
    val days by app.progress.recentDays.collectAsState(initial = null)
    val stats by app.progress.stats.collectAsState(initial = null)
    val levelProg by remember { app.progress.levelProgress() }.collectAsState(initial = null)
    val errors by app.progress.errors.collectAsState(initial = null)
    val profiles by app.profiles.state.collectAsState()
    val ui = homeUi(profile, plan, tests, days, stats, levelProg, errors?.size, today(), nowMillis())

    // A skeleton only when loading is slow enough to be seen; a short load shows the plain background.
    Crossfade(targetState = ui != null, label = "home") { ready ->
        if (ready && ui != null) HomeContent(ui, profiles, go)
        else DelayedSkeleton { HomeSkeleton() }
    }
}

@Composable
private fun HomeContent(ui: HomeUi, profiles: ProfilesState, go: (String) -> Unit) {
    val tab = LocalTabNavigator.current
    var sheet by remember { mutableStateOf(false) }
    val hello = greetingFor(currentHour())

    // The same items in one list on a phone, or split into two lists on a wide window.
    val summary: LazyListScope.() -> Unit = {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("$hello${if (ui.name.isNotBlank()) ", ${ui.name}" else ""}", style = MaterialTheme.typography.headlineMedium)
                    Text("Trình độ ${ui.level}", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (profiles.profiles.size >= 2) {
                    IconButton(onClick = { sheet = true }, modifier = Modifier.semantics { contentDescription = "Đổi hồ sơ" }) {
                        Text(Emoji.of(profiles.active.avatar), fontSize = 24.sp, modifier = Modifier.clearAndSetSemantics { })
                    }
                }
                IconButton(onClick = { go("settings") }) { Icon(Icons.Filled.Settings, "Cài đặt") }
            }
        }
        item { RetroStripes(Modifier.padding(bottom = 4.dp)) }
        item { TodaySummary(ui) { tab("progress") } }
        item {
            // One tap to keep going: opens the first unfinished task of today's plan.
            val next = ui.next
            Button(
                onClick = { go(next?.route ?: "errors") },
                modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp),
                shape = MaterialTheme.shapes.large,
                colors = ButtonDefaults.buttonColors(containerColor = TitanRed, contentColor = Color(0xFFFFF4E6)),
            ) {
                Column(Modifier.fillMaxWidth()) {
                    Text(
                        if (next != null) (if (ui.doneCount == 0) "Bắt đầu học hôm nay" else "Học tiếp") else "Xong bài hôm nay - ôn lỗi cũ",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    if (next != null) Text("${next.title} - ${next.minutes} phút", style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
    val planItems: LazyListScope.() -> Unit = {
        item { PlanHeader(ui) }
        item { PlanCard(ui, go) }
    }
    BoxWithConstraints(Modifier.fillMaxSize().tabInsets()) {
        if (homeColumns(LocalWidthClass.current) == 2) {
            // Wide window: today's summary on the left, the plan on the right, centred, at most HomeWideMax.
            val pad = tabPadding(maxWidth, HomeWideMax)
            val v = PaddingValues(top = pad.calculateTopPadding(), bottom = pad.calculateBottomPadding())
            Row(
                Modifier.fillMaxSize().padding(start = pad.calculateLeftPadding(LayoutDirection.Ltr), end = pad.calculateRightPadding(LayoutDirection.Ltr)),
                horizontalArrangement = Arrangement.spacedBy(24.dp),
            ) {
                LazyColumn(Modifier.weight(1f).fillMaxHeight(), contentPadding = v, verticalArrangement = Arrangement.spacedBy(12.dp), content = summary)
                LazyColumn(Modifier.weight(1.2f).fillMaxHeight(), contentPadding = v, verticalArrangement = Arrangement.spacedBy(12.dp), content = planItems)
            }
        } else LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = tabPadding(maxWidth, ReadingMax),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            summary()
            planItems()
        }
    }

    if (sheet) ProfileSheet(profiles, ui.name, onDismiss = { sheet = false }, go = go)
}

/** Goal ring, streak and the week, in one card: how today is going at a glance. */
@Composable
private fun TodaySummary(ui: HomeUi, openProgress: () -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            if (ui.goalMinutes > 0) {
                Box(
                    Modifier.size(64.dp).clip(CircleShape)
                        .clickable(role = Role.Button, onClickLabel = "Xem tiến bộ", onClick = openProgress)
                        .clearAndSetSemantics {
                            contentDescription = "Hôm nay ${ui.minutesToday} trên ${ui.goalMinutes} phút"
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(
                        progress = { goalProgress(ui.minutesToday * 60, ui.goalMinutes) },
                        modifier = Modifier.size(RING_DIAMETER),
                        strokeWidth = 6.dp,
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.outlineVariant,
                    )
                    // The ring has a full content description, so its label does not grow with the system font: a fixed ring
                    // cannot hold an uncapped label. The label is sized from the ring, and its font scale stops at 1.15.
                    val density = LocalDensity.current
                    CompositionLocalProvider(LocalDensity provides Density(density.density, ringLabelFontScale(density.fontScale))) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("${ui.minutesToday}", fontSize = ringNumberSp(RING_DIAMETER).sp, lineHeight = ringNumberSp(RING_DIAMETER).sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                            Text("/${ui.goalMinutes}p", fontSize = ringUnitSp(RING_DIAMETER).sp, lineHeight = ringUnitSp(RING_DIAMETER).sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, softWrap = false)
                        }
                    }
                }
                Spacer(Modifier.width(16.dp))
            }
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.LocalFireDepartment, null, tint = Warn, modifier = Modifier.size(22.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        if (ui.streak > 0) "Chuỗi ${ui.streakText} ngày" else "Bắt đầu chuỗi hôm nay",
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
                if (ui.xpToday > 0) Text("+${ui.xpToday} XP hôm nay", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(8.dp))
                WeekStrip(ui.week)
            }
        }
    }
}

@Composable
private fun WeekStrip(week: List<WeekDot>) {
    val doneNames = week.filter { it.done }.map { weekdayLong[it.weekday] }
    val summary = if (doneNames.isEmpty()) "Tuần này chưa học ngày nào"
        else "Tuần này đã học ${doneNames.size} ngày: ${doneNames.joinToString(", ")}"
    Row(Modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = summary }, horizontalArrangement = Arrangement.SpaceBetween) {
        week.forEach { d ->
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    weekdayShortVi[d.weekday], style = MaterialTheme.typography.labelSmall,
                    color = if (d.isToday) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = if (d.isToday) FontWeight.Bold else null,
                )
                Spacer(Modifier.height(4.dp))
                Box(
                    Modifier.size(22.dp).clip(CircleShape)
                        .background(if (d.done) Good else MaterialTheme.colorScheme.surfaceVariant)
                        .then(if (d.isToday) Modifier.border(2.dp, MaterialTheme.colorScheme.primary, CircleShape) else Modifier),
                    contentAlignment = Alignment.Center,
                ) {
                    if (d.done) Icon(Icons.Filled.CheckCircle, null, tint = MaterialTheme.colorScheme.surface, modifier = Modifier.size(16.dp))
                }
            }
        }
    }
}

@Composable
private fun PlanHeader(ui: HomeUi) {
    Column {
        Text(
            "Bài hôm nay ${ui.doneCount}/${ui.tasks.size} - khoảng ${ui.planMinutes} phút",
            style = MaterialTheme.typography.titleMedium,
        )
        if (ui.tasks.isNotEmpty()) Row(
            Modifier.fillMaxWidth().padding(top = 8.dp).height(6.dp).clearAndSetSemantics { },
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            ui.tasks.forEach { t ->
                Box(
                    Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(3.dp))
                        .background(if (t.done) Good else MaterialTheme.colorScheme.surfaceVariant)
                )
            }
        }
    }
}

/** Today's tasks as rows of one card, with the test prompt first and the error review last. */
@Composable
private fun PlanCard(ui: HomeUi, go: (String) -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
        Column(Modifier.fillMaxWidth()) {
            var first = true
            @Composable fun divider() { if (!first) HorizontalDivider(Modifier.padding(start = 16.dp)); first = false }
            ui.testPrompt?.let { p ->
                divider()
                val (title, sub, route) = when (p) {
                    TestPrompt.Placement -> Triple("Kiểm tra trình độ đầu vào", "Để app chọn bài hợp với bạn", "test/placement")
                    is TestPrompt.LevelUp -> Triple("Sẵn sàng lên ${p.next}?", "Đã xong ${p.percent}% bài cấp ${p.level}", "test/weekly")
                    TestPrompt.Weekly -> Triple("Kiểm tra tuần", "Đã 7 ngày - xem trình độ thay đổi thế nào", "test/weekly")
                }
                TaskRow(Icons.Filled.Quiz, pillarColor(null), title, sub, "10 phút", done = null) { go(route) }
            }
            ui.tasks.forEach { t ->
                divider()
                TaskRow(
                    if (t.done && t.weak) Icons.Filled.Refresh else if (t.done) Icons.Filled.CheckCircle else Icons.Filled.RadioButtonUnchecked,
                    pillarColor(t.pillar), t.title, planRowSubtitle(t.title, t.pillar?.vi ?: "Kiểm tra", t.subtitle),
                    if (t.done && t.weak) WEAK_LABEL else if (t.done) "Đã xong" else "${t.minutes} phút", done = t.done, weak = t.weak,
                ) { go(t.route) }
            }
            divider()
            TaskRow(
                Icons.Filled.Replay, MaterialTheme.colorScheme.primary,
                if (ui.errorCount > 0) "Ôn lỗi cũ - ${ui.errorCount} câu trong sổ" else "Ôn lỗi cũ",
                "Nói lại đúng các câu từng sai", "5 phút", done = null,
            ) { go("errors") }
        }
    }
}

/** One plan row: pillar bar, state icon, title, subtitle, minutes or "Đã xong". [done] null = no state. */
@Composable
private fun TaskRow(icon: ImageVector, color: Color, title: String, sub: String, trailing: String, done: Boolean?, weak: Boolean = false, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 64.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics(mergeDescendants = true) { if (done != null) stateDescription = if (done && weak) "cần ôn" else if (done) "đã xong" else "chưa làm" }
            .padding(end = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.width(4.dp).height(40.dp).clip(RoundedCornerShape(topEnd = 2.dp, bottomEnd = 2.dp)).background(color))
        Spacer(Modifier.width(12.dp))
        Icon(icon, null, tint = if (done == true && weak) Warn else if (done == true) Good else color, modifier = Modifier.size(24.dp))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f).padding(vertical = 10.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        Spacer(Modifier.width(8.dp))
        Text(trailing, style = MaterialTheme.typography.bodySmall, color = if (done == true && weak) Warn else if (done == true) Good else MaterialTheme.colorScheme.onSurfaceVariant)
        Icon(Icons.Filled.ChevronRight, null)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ProfileSheet(profiles: ProfilesState, myName: String, onDismiss: () -> Unit, go: (String) -> Unit) {
    val switch = LocalProfileSwitcher.current
    var confirmKid by remember { mutableStateOf<LearnerProfile?>(null) }
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.navigationBarsPadding().padding(bottom = 16.dp)) {
            Text("Đổi hồ sơ", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp))
            profiles.profiles.forEach { p ->
                val active = p.id == profiles.activeId
                ListItem(
                    headlineContent = { Text(if (p.id == 1 && p.name.isBlank()) myName.ifBlank { p.displayName() } else p.displayName()) },
                    supportingContent = { Text(p.age.labelVi) },
                    leadingContent = { Avatar(p.avatar) },
                    trailingContent = if (active) ({ Pill("Đang dùng", MaterialTheme.colorScheme.tertiary) }) else null,
                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                    modifier = if (active) Modifier else Modifier.clickable(role = Role.Button) {
                        if (p.age.isKid) confirmKid = p else { onDismiss(); switch(p.id) }
                    },
                )
            }
            TextButton(onClick = { onDismiss(); go("profiles") }, modifier = Modifier.padding(horizontal = 12.dp)) { Text("Quản lý hồ sơ") }
        }
    }
    confirmKid?.let { k ->
        KidSwitchConfirm(k, profiles.hasPin, onDismiss = { confirmKid = null }) { confirmKid = null; onDismiss(); switch(k.id) }
    }
}

/** Grey shapes where the summary, hero and rows will be; [DelayedSkeleton] shows them only when loading is slow. */
@Composable
private fun HomeSkeleton() {
    val c = MaterialTheme.colorScheme.surfaceVariant
    BoxWithConstraints(Modifier.fillMaxSize().tabInsets()) {
        Column(Modifier.fillMaxSize().padding(tabPadding(maxWidth, ReadingMax)), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.fillMaxWidth(0.6f).height(32.dp).clip(RoundedCornerShape(8.dp)).background(c))
            Box(Modifier.fillMaxWidth().height(96.dp).clip(RoundedCornerShape(16.dp)).background(c))
            Box(Modifier.fillMaxWidth().height(64.dp).clip(RoundedCornerShape(16.dp)).background(c))
            repeat(3) { Box(Modifier.fillMaxWidth().height(64.dp).clip(RoundedCornerShape(12.dp)).background(c)) }
        }
    }

}

/** "Chào buổi sáng" from 4:00 to 10:59, "Chào buổi chiều" from 11:00 to 17:59, else "Chào buổi tối". */
fun greetingFor(hour: Int): String = when (hour) { in 4..10 -> "Chào buổi sáng"; in 11..17 -> "Chào buổi chiều"; else -> "Chào buổi tối" }

/** The hour of the day on the phone's clock and time zone. */
fun currentHour(): Int = kotlin.time.Instant.fromEpochMilliseconds(com.hoangnm27.englishdaily.data.nowMillis())
    .toLocalDateTime(kotlinx.datetime.TimeZone.currentSystemDefault()).hour

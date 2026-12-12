package com.hoangnm27.englishdaily.ui.screens

import androidx.compose.animation.Crossfade
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.hoangnm27.englishdaily.data.LevelTest
import com.hoangnm27.englishdaily.ui.ReadingMax
import com.hoangnm27.englishdaily.ui.components.InfoCard
import com.hoangnm27.englishdaily.ui.components.LevelChips
import com.hoangnm27.englishdaily.ui.components.LevelFilter
import com.hoangnm27.englishdaily.ui.components.LocalApp
import com.hoangnm27.englishdaily.ui.components.Pill
import com.hoangnm27.englishdaily.ui.components.rememberLevelFilterState
import com.hoangnm27.englishdaily.ui.tabInsets
import com.hoangnm27.englishdaily.ui.tabPadding
import com.hoangnm27.englishdaily.ui.theme.Good
import com.hoangnm27.englishdaily.ui.theme.OnPillar
import com.hoangnm27.englishdaily.ui.theme.pillarColor
import kotlinx.coroutines.delay

// ======================= LEARN (roadmap) =======================

@Composable
fun LearnScreen(go: (String) -> Unit) {
    val app = LocalApp.current
    // Every source starts as null and the screen draws only when all of them are in (see roadmapUi), so the first
    // frame is never "all levels" or an empty path that then jumps.
    val profile by app.prefs.profile.collectAsState(initial = null)
    val lessons by app.progress.lessons.collectAsState(initial = null)
    val cards by app.progress.allCards.collectAsState(initial = null)
    val plan by remember { app.progress.plan() }.collectAsState(initial = null)
    val levelProg by remember { app.progress.levelProgress() }.collectAsState(initial = null)
    val tests by app.progress.tests.collectAsState(initial = null)
    var filter by rememberLevelFilterState()
    val c = app.content
    val p = profile
    val l = lessons
    val k = cards
    val counts = remember(p?.tracks, l, k, filter) {
        if (p == null || l == null || k == null || !filter.initialised) null
        else roadmapCounts(
            filter.value, p.tracks, l.map { it.id }.toSet(), k,
            c.ipa, c.shadowing, c.grammar, c.vocab, c.listening, c.speaking.roleplays, c.speaking.stories, c.global,
        )
    }
    val ui = roadmapUi(p?.level, filter, counts, plan, levelProg)

    // A skeleton only when loading is slow enough to be seen; a short load shows the plain background.
    var slow by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { delay(200); slow = true }
    // The test button depends on the tests list, so the screen waits for it too: the button never pops in.
    val t = tests
    Crossfade(targetState = ui != null && t != null, label = "roadmap") { ready ->
        if (ready && ui != null && t != null) RoadmapContent(ui, filter.value, t, go) { filter = LevelFilter(true, it) }
        else if (slow) RoadmapSkeleton()
        else Box(Modifier.fillMaxSize())
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RoadmapContent(ui: RoadmapUi, level: String?, tests: List<LevelTest>, go: (String) -> Unit, onLevel: (String?) -> Unit) {
    var credits by remember { mutableStateOf(false) }
    var speakSheet by remember { mutableStateOf(false) }
    BoxWithConstraints(Modifier.fillMaxSize().tabInsets()) {
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = tabPadding(maxWidth, ReadingMax),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Row(verticalAlignment = Alignment.Top) {
                    Column(Modifier.weight(1f)) {
                        Text("Lộ trình A1 - C1", style = MaterialTheme.typography.headlineMedium)
                        Text("Phát âm -> Ngữ pháp -> Từ vựng -> Nghe -> Nói", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    IconButton(onClick = { credits = true }) { Icon(Icons.Filled.Info, "Nguồn học") }
                }
            }
            item { RoadmapHeader(ui, tests, go) }
            item { LevelChips(level, onLevel) }
            item {
                Column {
                    ui.steps.forEachIndexed { i, s ->
                        PathItem(s, ui.learnerLevel, first = i == 0, last = i == ui.steps.lastIndex,
                            onOpen = { if (s.n == 6) speakSheet = true else go(s.route ?: "") }, go = go)
                    }
                }
            }
        }
    }
    if (credits) CreditsSheet(level, onDismiss = { credits = false }, onSources = { credits = false; go("sources") })
    if (speakSheet) SpeakSheet(ui, onDismiss = { speakSheet = false }) { route -> speakSheet = false; go(route) }
}

/** Ring of the learner's level progress, what comes next, and today's line. */
@Composable
private fun RoadmapHeader(ui: RoadmapUi, tests: List<LevelTest>, go: (String) -> Unit) {
    val next = ui.nextLevel
    InfoCard {
        // One stop for a screen reader: the ring, the text and the notes are read as one sentence ("->" is not read aloud).
        Row(Modifier.clearAndSetSemantics { contentDescription = headerDescription(ui) }, verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(64.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(
                    progress = { ui.percent / 100f }, modifier = Modifier.size(64.dp), strokeWidth = 6.dp,
                    color = MaterialTheme.colorScheme.primary, trackColor = MaterialTheme.colorScheme.surfaceVariant,
                )
                Text("${ui.percent}%", style = MaterialTheme.typography.titleSmall)
            }
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    if (next != null) "${ui.learnerLevel} -> $next: ${ui.percent}%" else "${ui.learnerLevel}: ${ui.percent}%",
                    style = MaterialTheme.typography.titleMedium,
                )
                when (headerNote(ui)) {
                    HeaderNote.Highest -> Text("Cấp cao nhất", style = MaterialTheme.typography.bodyMedium)
                    HeaderNote.LevelDone -> Text("Đã xong lộ trình ${ui.learnerLevel}", style = MaterialTheme.typography.bodyMedium)
                    HeaderNote.NeedEighty -> Text("Xong 80% để làm bài kiểm tra lên cấp", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    HeaderNote.None -> {}
                }
                if (ui.planFinished) {
                    Text("Xong bài hôm nay", style = MaterialTheme.typography.labelLarge, color = Good, modifier = Modifier.padding(top = 2.dp))
                }
            }
        }
        // Tonal, so the "Học bài hôm nay" button stays the one primary action on the screen.
        if (next != null && showsTestButton(ui)) {
            FilledTonalButton(
                onClick = { go(if (tests.isEmpty()) "test/placement" else "test/weekly") },
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
            ) { Text("Kiểm tra lên $next") }
        }
    }
}

private val NodeSize = 36.dp
private val NodeTop = 12.dp

/** One step of the path: the node and its connector in a 48 dp column, then the card (and today's button). */
@Composable
private fun PathItem(s: RoadmapStep, learnerLevel: String, first: Boolean, last: Boolean, onOpen: () -> Unit, go: (String) -> Unit) {
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
        PathNode(s, first, last)
        Column(Modifier.weight(1f).padding(bottom = if (last) 0.dp else 12.dp)) {
            RoadmapCard(s, learnerLevel, onOpen)
            s.today?.let { t ->
                Button(onClick = { go(t.route) }, modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) { Text("Học bài hôm nay") }
            }
        }
    }
}

/** The 36 dp node with a 2 dp connector from the top of the item to the node and from the node to the item's end. */
@Composable
private fun PathNode(s: RoadmapStep, first: Boolean, last: Boolean) {
    val line = MaterialTheme.colorScheme.outlineVariant
    val pillar = pillarColor(s.pillar)
    val grey = s.state == StepState.Empty || s.state == StepState.Skipped || s.count.total == 0
    val done = s.state == StepState.Done
    Box(
        Modifier.width(48.dp).fillMaxHeight().clearAndSetSemantics { }.drawBehind {
            val w = 2.dp.toPx()
            val x = (size.width - w) / 2
            val top = NodeTop.toPx()
            val bottom = top + NodeSize.toPx()
            if (!first) drawRect(line, Offset(x, 0f), Size(w, top))
            if (!last) drawRect(line, Offset(x, bottom), Size(w, size.height - bottom))
        },
        contentAlignment = Alignment.TopCenter,
    ) {
        val node = Modifier.padding(top = NodeTop).size(NodeSize).clip(CircleShape)
        Box(
            when {
                grey -> node.border(2.dp, line, CircleShape)
                done -> node.background(pillar)
                else -> node.border(2.dp, pillar, CircleShape)
            },
            contentAlignment = Alignment.Center,
        ) {
            if (done) Icon(Icons.Filled.Check, null, tint = OnPillar)
            else Text(
                "${s.n}", fontWeight = FontWeight.Bold,
                color = if (grey) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

/** One card, one action. A screen reader gets one sentence; the Hôm nay card has a primary border and a lifted surface. */
@Composable
private fun RoadmapCard(s: RoadmapStep, learnerLevel: String, onOpen: () -> Unit) {
    val today = s.today != null
    val empty = s.count.total == 0
    InfoCard(
        modifier = Modifier.semantics { contentDescription = stepDescription(s) },
        color = if (today) MaterialTheme.colorScheme.surfaceContainerHigh else null,
        border = if (today) BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null,
        onClick = onOpen,
    ) {
        Column(Modifier.clearAndSetSemantics { }) {
            if (today) Pill("Hôm nay", MaterialTheme.colorScheme.primary, Modifier.padding(bottom = 6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(s.title, style = MaterialTheme.typography.titleMedium)
                    Text(s.benefit, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
                Icon(Icons.Filled.ChevronRight, null)
            }
            if (!empty) {
                LinearProgressIndicator(
                    progress = { s.count.done.toFloat() / s.count.total }, color = pillarColor(s.pillar),
                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.padding(top = 10.dp).fillMaxWidth().height(8.dp).clip(RoundedCornerShape(8.dp)),
                )
            }
            CounterText(s, learnerLevel, empty, today)
        }
    }
}

@Composable
private fun CounterText(s: RoadmapStep, learnerLevel: String, empty: Boolean, today: Boolean) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val pad = Modifier.padding(top = 4.dp)
    when {
        // On an empty step the marker wins: say where today's work is instead.
        empty && today -> Text("Chưa có bài ở $learnerLevel - hôm nay học bài cấp khác", style = MaterialTheme.typography.labelMedium, color = muted, modifier = pad)
        empty -> Text("Chưa có bài ở cấp này", style = MaterialTheme.typography.labelMedium, color = muted, modifier = pad)
        s.state == StepState.Skipped -> Text(
            "Bỏ qua từ $IPA_SKIPPED_FROM" + if (s.count.done > 0) " - ${s.count.done} / ${s.count.total}" else "",
            style = MaterialTheme.typography.labelMedium, color = muted, modifier = pad,
        )
        s.state == StepState.NotStarted -> Text("Chưa bắt đầu", style = MaterialTheme.typography.labelMedium, color = muted, modifier = pad)
        else -> Text("${s.count.done} / ${s.count.total}", style = MaterialTheme.typography.bodySmall, color = muted, modifier = pad)
    }
}

/** Every credit, step by step, and a way to the full list of sources. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CreditsSheet(level: String?, onDismiss: () -> Unit, onSources: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.navigationBarsPadding().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp).padding(bottom = 16.dp)) {
            Text("Nguồn học", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(vertical = 8.dp))
            roadmapCredits(level).forEachIndexed { i, (title, text) ->
                Column(Modifier.padding(vertical = 6.dp)) {
                    Text("Bước ${i + 1}. $title", style = MaterialTheme.typography.labelLarge)
                    Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            TextButton(onClick = onSources) { Text("Xem danh sách nguồn học") }
        }
    }
}

/** Step 6 in place: the mini story and the role-plays, each with its own counter. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SpeakSheet(ui: RoadmapUi, onDismiss: () -> Unit, open: (String) -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.navigationBarsPadding().padding(bottom = 16.dp)) {
            Text("Phản xạ nói", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp))
            SpeakRow("Mini story", ui.story) { open("story") }
            SpeakRow("Role-play công việc", ui.roleplay) { open("roleplay") }
        }
    }
}

@Composable
private fun SpeakRow(title: String, c: StepCount, onClick: () -> Unit) {
    val text = if (c.total == 0) "Chưa có bài ở cấp này" else "${c.done} / ${c.total}"
    Row(
        Modifier.fillMaxWidth().semantics(mergeDescendants = true) { contentDescription = "$title, $text" }
            .clickable(role = Role.Button, onClick = onClick).padding(horizontal = 24.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Icon(Icons.Filled.ChevronRight, null)
    }
}

/** Grey shapes where the header and the path will be; shown only when loading takes over 200 ms. */
@Composable
private fun RoadmapSkeleton() {
    val c = MaterialTheme.colorScheme.surfaceVariant
    BoxWithConstraints(Modifier.fillMaxSize().tabInsets()) {
        Column(
            Modifier.fillMaxSize().padding(tabPadding(maxWidth, ReadingMax)).clearAndSetSemantics { contentDescription = "Đang tải" },
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(Modifier.fillMaxWidth(0.6f).height(32.dp).clip(RoundedCornerShape(8.dp)).background(c))
            Box(Modifier.fillMaxWidth().height(96.dp).clip(RoundedCornerShape(16.dp)).background(c))
            repeat(4) { Box(Modifier.fillMaxWidth().height(88.dp).clip(RoundedCornerShape(16.dp)).background(c)) }
        }
    }
}

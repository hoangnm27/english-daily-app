package com.hoangnm27.englishdaily.ui.screens

import com.hoangnm27.englishdaily.ui.components.LessonScaffold
import com.hoangnm27.englishdaily.ui.components.LessonActions
import com.hoangnm27.englishdaily.ui.components.MainAction
import com.hoangnm27.englishdaily.ui.components.SecondaryAction
import com.hoangnm27.englishdaily.ui.components.LessonComplete
import com.hoangnm27.englishdaily.ui.components.SpokenFeedback
import com.hoangnm27.englishdaily.ui.components.rememberOnceSaver
import com.hoangnm27.englishdaily.ui.components.stepLabel
import androidx.compose.runtime.key
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.platform.LocalContext
import com.hoangnm27.englishdaily.EnglishDailyApp
import com.hoangnm27.englishdaily.ui.components.rememberExitGuard
import com.hoangnm27.englishdaily.data.Cefr
import com.hoangnm27.englishdaily.ui.components.TappableSentence
import com.hoangnm27.englishdaily.ui.components.rememberLevelFilter
import com.hoangnm27.englishdaily.ui.components.LevelChips
import com.hoangnm27.englishdaily.ui.components.trackView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.hoangnm27.englishdaily.ai.AiSource
import com.hoangnm27.englishdaily.ai.AiStatus
import com.hoangnm27.englishdaily.ai.ChatMsg
import com.hoangnm27.englishdaily.core.Scoring
import com.hoangnm27.englishdaily.data.Profile
import com.hoangnm27.englishdaily.data.QuickQ
import com.hoangnm27.englishdaily.ui.components.InfoCard
import com.hoangnm27.englishdaily.ui.components.LocalApp
import com.hoangnm27.englishdaily.ui.components.MicButton
import com.hoangnm27.englishdaily.ui.components.Pill
import com.hoangnm27.englishdaily.ui.components.Screen
import com.hoangnm27.englishdaily.ui.components.SpeakButton
import com.hoangnm27.englishdaily.ui.components.StepProgress
import com.hoangnm27.englishdaily.ui.components.putAt
import com.hoangnm27.englishdaily.ui.components.VideoChip
import com.hoangnm27.englishdaily.ui.components.latencyText
import com.hoangnm27.englishdaily.ui.components.rememberListener
import com.hoangnm27.englishdaily.ui.components.scoreColor
import com.hoangnm27.englishdaily.ui.theme.Good
import com.hoangnm27.englishdaily.ui.theme.Warn
import kotlinx.coroutines.launch
import com.hoangnm27.englishdaily.ui.components.appOutlinedColors

private fun catVi(c: String) = when (c) {
    "standup" -> "Daily standup"
    "bug" -> "Bug / test với dev, PO"
    "smalltalk" -> "Small talk"
    "travel" -> "Đời sống / du lịch"
    "demo" -> "Demo sản phẩm"
    "meeting" -> "Họp, thương lượng"
    "career" -> "Sự nghiệp, phỏng vấn"
    "global" -> "Giao tiếp quốc tế"
    "persona" -> "Đồng nghiệp các nước"
    "purchasing" -> "Mua hàng, nhà cung cấp"
    "office" -> "Văn phòng"
    else -> c
}

/** Result of one spoken answer. */
private data class Answer(val heard: String, val score: Int, val latencyMs: Long, val ai: String? = null)

/** Detail lines of a spoken answer, inside a [SpokenFeedback]: reaction time, the sample answer, the AI comment. */
@Composable
private fun AnswerDetail(a: Answer, sample: String, hesitationSec: Int, onAskAi: (() -> Unit)?) {
    val app = LocalApp.current
    val slow = a.latencyMs > hesitationSec * 1000L
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Pill("Phản xạ ${latencyText(a.latencyMs)}", if (slow) Warn else Good)
    }
    if (slow) Text("Hơi ngập ngừng - lần sau trả lời ngay bằng câu ngắn.")
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("Câu mẫu: ", fontWeight = FontWeight.SemiBold)
        Text(sample, modifier = Modifier.weight(1f))
        SpeakButton { app.tts.speak(sample) }
    }
    a.ai?.let { Text(it) }
    if (a.ai == null && onAskAi != null) TextButton(onClick = onAskAi) { Icon(Icons.Filled.SmartToy, null); Text(" AI nhận xét câu này") }
}

// ======================= ROLE-PLAY =======================

@Composable
fun RoleplayListScreen(back: () -> Unit, go: (String) -> Unit) {
    val app = LocalApp.current
    var lvl by rememberLevelFilter()
    val done by app.progress.lessons.collectAsState(initial = emptyList())
    val best = done.associate { it.id to it.bestScore }
    val tv = trackView(app.content.speaking.roleplays) { it.tracks }
    Screen("Role-play", back) { pad ->
        LazyColumn(
            Modifier.fillMaxSize().padding(pad),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            tv.chips?.let { item { it() } }
            item { LevelChips(lvl, { lvl = it }, tv.items.groupingBy { it.level }.eachCount()) }
            tv.items.filter { lvl == null || it.level == lvl }.groupBy { it.category }.forEach { (cat, list) ->
                item { Text(catVi(cat), style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 8.dp)) }
                items(list, key = { it.id }) { r ->
                    InfoCard(onClick = { go("roleplay/${r.id}") }) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(r.situation, style = MaterialTheme.typography.titleMedium)
                                Text("${r.situationVi} - với ${r.partnerRole}", style = MaterialTheme.typography.bodySmall)
                            }
                            best[r.id]?.let { Text("$it", color = scoreColor(it), fontWeight = FontWeight.Bold) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun RoleplayScreen(id: String, back: () -> Unit, goNext: (String) -> Unit) {
    val app = LocalApp.current
    val scope = rememberCoroutineScope()
    val profile by app.prefs.profile.collectAsState(initial = Profile())
    val aiStatus by app.tutor.status.collectAsState()
    val r = app.content.speaking.roleplays.first { it.id == id }
    // Persona role-plays are read in that person's country voice (e.g. en-IN for the Pakistani product owner).
    val voice = remember(id) { app.content.personas.firstOrNull { id in it.roleplayIds }?.voice }
    val listener = rememberListener()
    var idx by remember(id) { mutableIntStateOf(0) }
    var showText by remember(id) { mutableStateOf(false) }
    var showHint by remember(id) { mutableStateOf(false) }
    var answer by remember(id) { mutableStateOf<Answer?>(null) }
    val results = remember(id) { mutableStateListOf<Answer>() }
    var round by remember(id) { mutableIntStateOf(0) } // "Làm lại" starts a new round, which pays again as before
    LaunchedEffect(Unit) { app.tutor.refresh() }
    val n = r.turns.size
    // Created outside the completion branch: a branch that leaves and comes back must not get a fresh saver and pay again.
    val saver = rememberOnceSaver(id, round)

    if (idx >= n) {
        val avg = if (results.isEmpty()) 0 else results.map { it.score }.average().toInt()
        val lat = if (results.isEmpty()) 0L else results.map { it.latencyMs }.filter { it > 0 }.ifEmpty { listOf(0L) }.average().toLong()
        val slow = results.count { it.latencyMs > profile.hesitationSec * 1000L }
        LaunchedEffect(saver) { saver.run { app.progress.completeLesson(r.id, "roleplay", avg, 12, "speak") } }
        LessonComplete(
            title = "Xong role-play", xp = 12, score = "$avg%", taskId = "speak", saved = saver.done,
            goNext = goNext, onDone = back, onRetry = { idx = 0; results.clear(); answer = null; round++ },
        ) {
            Text("Phản xạ trung bình: ${latencyText(lat)} - ngập ngừng $slow/${results.size} câu", textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        }
        return
    }

    val t = r.turns[idx]
    LaunchedEffect(idx) { showText = false; showHint = false; answer = results.getOrNull(idx); app.tts.speak(t.partner, voiceTag = voice) }
    LessonScaffold(
        title = r.situation, progress = idx.toFloat() / n, progressLabel = stepLabel(idx, n),
        dirty = results.isNotEmpty() || answer != null, onExit = back,
        bottomBar = {
            val a = answer
            if (a != null) key(idx) {
                SpokenFeedback(
                    title = "Ý chính ${a.score}%", score = a.score, heard = a.heard,
                    actionText = "Tiếp", onAction = { results.putAt(idx, a); answer = null; idx++ },
                    onSecondary = { answer = null },
                ) {
                    AnswerDetail(
                        a, t.sample, profile.hesitationSec,
                        onAskAi = if (aiStatus is AiStatus.Ready) ({
                            scope.launch {
                                // The reply may come after "Nói lại", a new answer or "Tiếp": it goes only to the
                                // answer it was asked for (still on screen, or already saved), never to another one.
                                val pending = a.copy(ai = "AI đang nghĩ...")
                                answer = pending
                                val reply = app.tutor.feedback(t.partner, a.heard, t.sample, profile.level).ifBlank { "AI chưa trả lời được." }
                                if (answer === pending) answer = pending.copy(ai = reply)
                                else results.indexOfFirst { it === pending }.takeIf { it >= 0 }?.let { results[it] = pending.copy(ai = reply) }
                            }
                        }) else null,
                    )
                }
            } else if (idx > 0) LessonActions { SecondaryAction("Câu trước") { idx-- } }
        },
    ) {
        Text(r.partnerRole, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        InfoCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (showText) TappableSentence(t.partner, Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
                else Text("Nghe câu hỏi...", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                SpeakButton { app.tts.speak(t.partner, voiceTag = voice) }
            }
            Row {
                TextButton(onClick = { showText = !showText }) { Text(if (showText) "Ẩn chữ" else "Hiện chữ") }
                TextButton(onClick = { showHint = !showHint }) { Text("Gợi ý") }
            }
            if (showHint) Text(t.hintVi, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.tertiary)
        }
        MicButton(listener, enabled = answer == null, beforeStart = { app.tts.stop() }) { res ->
            val sc = Scoring.keywordScore(res.text, t.keywords)
            answer = Answer(res.text, sc, res.latencyMs)
            scope.launch {
                app.progress.logSpeech("roleplay", t.partner, res.text, sc, res.latencyMs)
                if (sc < 50) app.progress.logError("speaking", res.text, t.sample, "Trả lời: ${t.partner}")
            }
        }
    }
}

// ======================= MINI STORY (A.J. Hoge style) =======================

@Composable
fun StoryListScreen(back: () -> Unit, go: (String) -> Unit) {
    val app = LocalApp.current
    var lvl by rememberLevelFilter()
    val done by app.progress.lessons.collectAsState(initial = emptyList())
    val best = done.associate { it.id to it.bestScore }
    val tv = trackView(app.content.speaking.stories) { it.tracks }
    Screen("Mini story", back) { pad ->
        LazyColumn(
            Modifier.fillMaxSize().padding(pad),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                InfoCard {
                    Text("Phương pháp mini story", style = MaterialTheme.typography.titleMedium)
                    Text("Nghe một chuyện ngắn, rồi trả lời liên tục nhiều câu hỏi dễ - trả lời nhanh, câu ngắn. Học tầm 10 bài là phản xạ nhanh hơn rõ.", style = MaterialTheme.typography.bodySmall)
                    Spacer(Modifier.height(8.dp))
                    VideoChip("A.J. Hoge - Effortless English (kênh chính chủ)", "https://www.youtube.com/channel/UCfYYi6aJNg70mFYnbBKcMQw")
                }
            }
            tv.chips?.let { item { it() } }
            item { LevelChips(lvl, { lvl = it }, tv.items.groupingBy { it.level }.eachCount()) }
            items(tv.items.filter { lvl == null || it.level == lvl }, key = { it.id }) { s ->
                InfoCard(onClick = { go("story/${s.id}") }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(s.title, style = MaterialTheme.typography.titleMedium)
                            Text("${s.level} - ${s.questions.size} câu hỏi", style = MaterialTheme.typography.bodySmall)
                        }
                        best[s.id]?.let { Text("$it", color = scoreColor(it), fontWeight = FontWeight.Bold) }
                    }
                }
            }
        }
    }
}

@Composable
fun StoryScreen(id: String, back: () -> Unit, goNext: (String) -> Unit) {
    val app = LocalApp.current
    val scope = rememberCoroutineScope()
    val profile by app.prefs.profile.collectAsState(initial = Profile())
    val aiStatus by app.tutor.status.collectAsState()
    val s = app.content.speaking.stories.first { it.id == id }
    val sentences = remember(id) { s.story.split(Regex("(?<=[.!?])\\s+")).filter { it.isNotBlank() } }
    val listener = rememberListener()
    var phase by remember(id) { mutableIntStateOf(0) } // 0 listen, 1 questions, 2 retell, 3 done
    var showText by remember(id) { mutableStateOf(false) }
    var idx by remember(id) { mutableIntStateOf(0) }
    var answer by remember(id) { mutableStateOf<Answer?>(null) }
    val results = remember(id) { mutableStateListOf<Answer>() }
    var retell by remember(id) { mutableStateOf<String?>(null) }
    var retellAi by remember(id) { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) { app.tutor.refresh() }
    val nq = s.questions.size
    // Created outside the completion branch: a branch that leaves and comes back must not get a fresh saver and pay again.
    val saver = rememberOnceSaver(id)

    if (phase >= 3) {
        val avg = if (results.isEmpty()) 0 else results.map { it.score }.average().toInt()
        val lat = if (results.isEmpty()) 0L else results.map { it.latencyMs }.filter { it > 0 }.ifEmpty { listOf(0L) }.average().toLong()
        LaunchedEffect(saver) { saver.run { app.progress.completeLesson(s.id, "story", avg, 12, "speak") } }
        LessonComplete(
            title = "Xong mini story", xp = 12, score = "$avg%", taskId = "speak", saved = saver.done,
            goNext = goNext, onDone = back,
        ) {
            Text("Phản xạ trung bình: ${latencyText(lat)}", textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            Text(
                "Nghe lại chuyện này vài ngày liên tiếp - lặp lại là chìa khoá.",
                style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth(),
            )
        }
        return
    }

    val (progress, label) = when (phase) {
        0 -> 0f to "Nghe"
        1 -> (1f + idx.toFloat() / nq) / 3f to "Câu ${stepLabel(idx, nq)}"
        else -> 2f / 3f to "Kể lại"
    }
    if (phase == 1) LaunchedEffect(idx) { answer = results.getOrNull(idx); app.tts.speak(s.questions[idx].q) }
    LessonScaffold(
        title = s.title, progress = progress, progressLabel = label,
        dirty = phase in 1..2 && (results.isNotEmpty() || answer != null || retell != null), onExit = back,
        bottomBar = {
            when (phase) {
                0 -> LessonActions { MainAction("Bắt đầu trả lời câu hỏi") { phase = 1; app.tts.stop() } }
                1 -> {
                    val q = s.questions[idx]
                    val a = answer
                    if (a != null) key(idx) {
                        SpokenFeedback(
                            title = "Ý chính ${a.score}%", score = a.score, heard = a.heard,
                            actionText = "Tiếp",
                            onAction = { results.putAt(idx, a); answer = null; if (idx + 1 >= nq) phase = 2 else idx++ },
                            onSecondary = { answer = null },
                        ) { AnswerDetail(a, q.answer, profile.hesitationSec, null) }
                    } else if (idx > 0) LessonActions { SecondaryAction("Câu trước") { idx-- } }
                }
                else -> LessonActions { MainAction(if (retell == null) "Bỏ qua" else "Hoàn thành") { app.tts.stop(); phase = 3 } }
            }
        },
    ) {
        when (phase) {
            0 -> {
                Text("Bước 1 - Nghe câu chuyện", style = MaterialTheme.typography.titleLarge)
                Text("Nghe 2-3 lần. Cố hiểu bằng tai trước, chỉ xem chữ khi cần.", style = MaterialTheme.typography.bodySmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SpeakButton(Icons.AutoMirrored.Filled.VolumeUp, "Nghe chuyện") { app.tts.playAll(sentences) }
                    SpeakButton(Icons.AutoMirrored.Filled.VolumeUp, "Chậm") { app.tts.playAll(sentences, slow = true) }
                }
                TextButton(onClick = { showText = !showText }) { Text(if (showText) "Ẩn chữ" else "Xem chữ") }
                if (showText) InfoCard { TappableSentence(s.story) }
            }
            1 -> {
                val q = s.questions[idx]
                Text("Bước 2 - Trả lời câu hỏi", style = MaterialTheme.typography.titleLarge)
                InfoCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(q.q, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                        SpeakButton { app.tts.speak(q.q) }
                    }
                }
                MicButton(listener, enabled = answer == null, beforeStart = { app.tts.stop() }) { res ->
                    val sc = Scoring.keywordScore(res.text, q.keywords)
                    answer = Answer(res.text, sc, res.latencyMs)
                    scope.launch {
                        app.progress.logSpeech("story", q.q, res.text, sc, res.latencyMs)
                        if (sc < 50) app.progress.logError("speaking", res.text, q.answer, "Mini story: ${q.q}")
                    }
                }
            }
            else -> {
                Text("Bước 3 - Kể lại", style = MaterialTheme.typography.titleLarge)
                InfoCard { Text(s.povRetell.ifBlank { "Retell the story in your own words." }, style = MaterialTheme.typography.titleMedium) }
                Text("Nói liền một mạch 30-60 giây, không cần hoàn hảo.", style = MaterialTheme.typography.bodySmall)
                MicButton(listener, beforeStart = { app.tts.stop() }) { res -> retell = res.text; retellAi = null }
                retell?.let { t ->
                    InfoCard {
                        Text("Bạn kể: $t")
                        Text("${Scoring.words(t).size} từ", style = MaterialTheme.typography.labelSmall)
                        retellAi?.let { Text(it, modifier = Modifier.padding(top = 6.dp)) }
                        if (retellAi == null && aiStatus is AiStatus.Ready) TextButton(onClick = {
                            scope.launch {
                                retellAi = "AI đang nghĩ..."
                                val reply = app.tutor.feedback(s.povRetell, t, s.story, profile.level)
                                // A new retell meanwhile makes this reply stale: keep it only for the text it was asked about.
                                if (retell == t) retellAi = reply
                            }
                        }) { Text("AI nhận xét") }
                    }
                }
            }
        }
    }
}

// ======================= QUICK REFLEX =======================

@Composable
fun QuickScreen(back: () -> Unit, goNext: (String) -> Unit) {
    val app = LocalApp.current
    val scope = rememberCoroutineScope()
    val profile by app.prefs.profile.collectAsState(initial = Profile())
    // Questions at the learner's level and one level below, so the drill stays fast but not too easy.
    val all = remember(profile.level, profile.tracks) {
        val r = Cefr.rank(profile.level)
        val quick = com.hoangnm27.englishdaily.data.Tracks.filter(app.content.speaking.quick, profile.tracks) { it.tracks }
        quick.filter { Cefr.rank(it.level) in (r - 1)..r }.ifEmpty { quick }
    }
    var topic by remember { mutableStateOf("all") }
    var queue by remember { mutableStateOf<List<QuickQ>>(all.shuffled().take(10)) }
    var idx by remember { mutableIntStateOf(0) }
    val listener = rememberListener()
    val round = remember { mutableStateListOf<Pair<QuickQ, Answer>>() }
    var last by remember { mutableStateOf<Answer?>(null) }
    LaunchedEffect(all) { if (round.isEmpty() && idx == 0) queue = all.shuffled().take(10) }
    val newRound = { c: String ->
        queue = (if (c == "all") all else all.filter { it.topic == c }).shuffled().take(10)
        idx = 0; round.clear(); last = null
    }

    if (idx >= queue.size && queue.isNotEmpty()) {
        // Quick earns no XP and has nothing to save; it is a warm-up drill.
        LessonComplete(
            title = "Xong ${round.size} câu hỏi nhanh", xp = null, score = null, taskId = null, saved = true,
            goNext = goNext, onDone = back, onRetry = { newRound(topic) }, retryText = "Vòng mới",
        ) { QuickSummary(round, profile.hesitationSec) }
        return
    }

    val n = queue.size
    val dirty = (round.isNotEmpty() || last != null) && idx < n
    val q = queue.getOrNull(idx)
    if (q != null) LaunchedEffect(idx, queue) { last = round.getOrNull(idx)?.second; app.tts.speak(q.q) }
    LessonScaffold(
        title = "Hỏi nhanh", progress = if (n == 0) 0f else idx.toFloat() / n, progressLabel = stepLabel(idx, n),
        dirty = dirty, onExit = back,
        bottomBar = {
            val a = last
            if (q != null && a != null) key(idx) {
                val slow = a.latencyMs > profile.hesitationSec * 1000L
                SpokenFeedback(
                    title = "Phản xạ ${latencyText(a.latencyMs)}", score = null, heard = a.heard,
                    actionText = "Câu tiếp", onAction = { round.putAt(idx, q to a); last = null; idx++ },
                    onSecondary = { last = null },
                ) {
                    Text(if (slow) "Hơi ngập ngừng - lần sau trả lời ngay bằng câu ngắn." else "Trả lời nhanh.", color = if (slow) Warn else Good)
                }
            } else if (idx > 0) LessonActions { SecondaryAction("Câu trước") { idx-- } }
        },
    ) {
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(listOf("all") + all.map { it.topic }.distinct()) { c ->
                // A topic starts a new round, so it is locked while a round is under way.
                FilterChip(topic == c, { topic = c; newRound(c) }, enabled = !dirty, label = { Text(if (c == "all") "Tất cả" else catVi(c)) })
            }
        }
        if (q == null) {
            Text("Chưa có câu hỏi cho chủ đề này.", style = MaterialTheme.typography.bodyLarge)
            return@LessonScaffold
        }
        InfoCard {
            Pill(catVi(q.topic), MaterialTheme.colorScheme.primary)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(q.q, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f).padding(top = 6.dp))
                SpeakButton { app.tts.speak(q.q) }
            }
        }
        MicButton(listener, enabled = last == null, beforeStart = { app.tts.stop() }) { res ->
            val sc = Scoring.keywordScore(res.text, emptyList())
            last = Answer(res.text, sc, res.latencyMs)
            scope.launch { app.progress.logSpeech("quick", q.q, res.text, sc, res.latencyMs) }
        }
        // after 5 answers: one combined comment, like the coach's rhythm
        if (round.size == 5 && last == null && idx == 5) QuickSummary(round, profile.hesitationSec)
    }
}

@Composable
private fun QuickSummary(round: List<Pair<QuickQ, Answer>>, hesitationSec: Int) {
    val slow = round.filter { it.second.latencyMs > hesitationSec * 1000L }
    val short = round.filter { Scoring.words(it.second.heard).size < 3 }
    InfoCard {
        Text("Nhận xét ${round.size} câu", style = MaterialTheme.typography.titleMedium)
        if (round.isNotEmpty()) Text("Phản xạ trung bình: ${latencyText(round.map { it.second.latencyMs }.average().toLong())}")
        if (slow.isNotEmpty()) {
            Text("Ngập ngừng (> ${hesitationSec}s):", fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 6.dp))
            slow.forEach { Text("- ${it.first.q} (${latencyText(it.second.latencyMs)})", style = MaterialTheme.typography.bodySmall) }
        }
        if (short.isNotEmpty()) {
            Text("Trả lời quá ngắn - thêm 1 chi tiết (because..., and...):", fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 6.dp))
            short.forEach { Text("- ${it.first.q}: \"${it.second.heard}\"", style = MaterialTheme.typography.bodySmall) }
        }
        if (slow.isEmpty() && short.isEmpty() && round.isNotEmpty()) Text("Trả lời nhanh và đủ ý. Thử chủ đề khác hoặc dùng AI tutor để nói dài hơn.", color = Good)
    }
}

// ======================= AI TUTOR =======================

private val tutorTopics = listOf(
    "Free talk about my day", "Daily standup meeting", "Discussing a bug with a developer",
    "Small talk with a colleague", "Travel and hotel", "Product demo to a customer", "Job interview",
)

@Composable
fun TutorScreen(back: () -> Unit, go: (String) -> Unit, personaId: String? = null) {
    val app = LocalApp.current
    val persona = remember(personaId) { app.content.personas.firstOrNull { it.id == personaId } }
    val scope = rememberCoroutineScope()
    val status by app.tutor.status.collectAsState()
    val profile by app.prefs.profile.collectAsState(initial = Profile())
    var topic by remember { mutableStateOf(persona?.let { "Work chat with ${it.nameEn}" } ?: tutorTopics[0]) }
    val msgs = remember { mutableStateListOf<ChatMsg>() }
    var input by remember { mutableStateOf("") }
    var thinking by remember { mutableStateOf(false) }
    val listener = rememberListener()
    val listState = rememberLazyListState()
    LaunchedEffect(Unit) { app.tutor.refresh() }
    LaunchedEffect(msgs.size) { if (msgs.isNotEmpty()) listState.animateScrollToItem(msgs.size - 1) }

    fun send(text: String, latencyMs: Long) {
        if (text.isBlank() || thinking) return
        msgs += ChatMsg(true, text.trim())
        input = ""
        thinking = true
        scope.launch {
            if (latencyMs > 0) app.progress.logSpeech("tutor", topic, text, 100, latencyMs)
            val reply = runCatching { app.tutor.chat(topic, profile.level, msgs.toList(), persona?.systemPrompt, com.hoangnm27.englishdaily.data.Tracks.jobsEnglish(profile.tracks)) }.getOrElse { ChatMsg(false, "Lỗi AI: ${it.message}") }
            // attach the correction to the learner's message
            val better = reply.better
            if (better != null && msgs.isNotEmpty()) {
                val i = msgs.lastIndex
                msgs[i] = msgs[i].copy(better = better)
                app.progress.logError("tutor", msgs[i].text, better, "AI tutor sửa")
            }
            msgs += reply.copy(better = null)
            thinking = false
            app.tts.speak(reply.text, voiceTag = persona?.voice)
            app.progress.addXp(2, if (msgs.count { it.fromUser } >= 5) "speak" else null)
        }
    }

    Screen(persona?.let { "Chat với ${it.nameEn}" } ?: "AI tutor", back) { pad ->
        Column(Modifier.fillMaxSize().padding(pad).imePadding()) {
            when (val st = status) {
                is AiStatus.Ready -> {}
                else -> {
                    // The download outlives this screen; a composable scope would cancel its progress loop on leaving.
                    val appScope = (androidx.compose.ui.platform.LocalContext.current.applicationContext as com.hoangnm27.englishdaily.EnglishDailyApp).appScope
                    AiStatusCard(st, onDownload = { appScope.launch { app.tutor.download() } }, onRetry = { appScope.launch { app.tutor.reload() } })
                    if (st is AiStatus.NeedDownload || st is AiStatus.Failed) {
                        Text("Chưa có AI? Vẫn luyện nói được bằng role-play và mini story.", style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(horizontal = 16.dp))
                        TextButton(onClick = { go("roleplay") }, modifier = Modifier.padding(horizontal = 8.dp)) { Text("Mở role-play") }
                    }
                    return@Column
                }
            }
            val src = (status as AiStatus.Ready).source
            Text(
                if (src == AiSource.GEMINI_NANO) "Gemini Nano trên máy" else "Qwen2.5 1.5B chạy offline trên máy",
                style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 16.dp),
            )
            if (persona == null) LazyRow(Modifier.padding(vertical = 6.dp), contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(tutorTopics) { t -> FilterChip(topic == t, { topic = t; msgs.clear() }, label = { Text(t) }) }
            }
            LazyColumn(Modifier.weight(1f).fillMaxWidth(), state = listState, contentPadding = androidx.compose.foundation.layout.PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (msgs.isEmpty() && persona != null) item {
                    InfoCard {
                        Text("${persona.nameEn} - ${persona.roleEn}", style = MaterialTheme.typography.titleMedium)
                        Text("Chào và nói bạn đang làm gì, ví dụ: \"Hi ${persona.nameEn}, I am testing the login fix today.\"", style = MaterialTheme.typography.bodyMedium)
                        Text("AI nhỏ nên nhập vai còn đơn giản. Dòng xanh là câu của bạn đã sửa.", style = MaterialTheme.typography.bodySmall)
                    }
                } else if (msgs.isEmpty()) item {
                    InfoCard {
                        Text("Bắt đầu bằng một câu đơn giản, ví dụ:", style = MaterialTheme.typography.bodyMedium)
                        Text("\"Hi! Today I tested the login page.\"", style = MaterialTheme.typography.titleMedium)
                        Text("AI sẽ sửa câu của bạn (dòng xanh) và hỏi lại một câu.", style = MaterialTheme.typography.bodySmall)
                    }
                }
                items(msgs) { m -> Bubble(m, persona?.voice) }
                if (thinking) item { Row(verticalAlignment = Alignment.CenterVertically) { CircularProgressIndicator(Modifier.height(20.dp)); Text("  AI đang trả lời...") } }
            }
            Column(Modifier.padding(12.dp)) {
                MicButton(listener, allowTyping = false, enabled = !thinking, beforeStart = { app.tts.stop() }) { res -> send(res.text, res.latencyMs) }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(input, { input = it }, Modifier.weight(1f), placeholder = { Text("Hoặc gõ tiếng Anh...") }, singleLine = true)
                    IconButton(onClick = { send(input, 0) }, enabled = !thinking) { Icon(Icons.AutoMirrored.Filled.Send, "Gửi") }
                }
            }
        }
    }
}

@Composable
private fun Bubble(m: ChatMsg, voiceTag: String? = null) {
    val app = LocalApp.current
    Box(Modifier.fillMaxWidth(), contentAlignment = if (m.fromUser) Alignment.CenterEnd else Alignment.CenterStart) {
        Column(
            Modifier.widthIn(max = 320.dp).clip(RoundedCornerShape(16.dp))
                .background(if (m.fromUser) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant)
                .padding(12.dp),
        ) {
            Text(m.text, style = MaterialTheme.typography.bodyLarge)
            m.better?.let { Text("Nên nói: $it", color = Good, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 4.dp)) }
            if (!m.fromUser) TextButton(onClick = { app.tts.speak(m.text, voiceTag = voiceTag) }) { Text("Nghe lại") }
        }
    }
}

@Composable
fun AiStatusCard(st: AiStatus, onDownload: () -> Unit, onRetry: () -> Unit) {
    InfoCard(Modifier.padding(16.dp)) {
        Text("AI tutor offline", style = MaterialTheme.typography.titleMedium)
        when (st) {
            AiStatus.Checking -> Text("Đang kiểm tra AI trên máy...")
            AiStatus.Loading -> { Text("Đang nạp model vào bộ nhớ (vài giây)..."); LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = 6.dp)) }
            AiStatus.NeedDownload -> {
                Text(
                    "Máy này chưa mở Gemini Nano cho app ngoài, nên app dùng model mở Qwen2.5 1.5B chạy hoàn toàn trên máy. " +
                        "Cần tải 1 lần khoảng 1.6 GB (nên dùng Wi-Fi). Sau đó không cần mạng.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Button(onClick = onDownload, modifier = Modifier.padding(top = 8.dp)) { Icon(Icons.Filled.Download, null); Text(" Tải model (1.6 GB)") }
            }
            is AiStatus.Downloading -> {
                Text("Đang tải model: ${st.percent}%")
                LinearProgressIndicator(progress = { st.percent / 100f }, modifier = Modifier.fillMaxWidth().padding(top = 6.dp))
            }
            is AiStatus.Failed -> { Text(st.message, color = MaterialTheme.colorScheme.error); OutlinedButton(colors = appOutlinedColors(), onClick = onRetry) { Text("Thử lại") } }
            is AiStatus.Ready -> Text("Sẵn sàng")
        }
    }
}

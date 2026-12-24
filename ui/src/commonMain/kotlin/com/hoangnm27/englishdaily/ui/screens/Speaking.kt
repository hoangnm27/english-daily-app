package com.hoangnm27.englishdaily.ui.screens

import com.hoangnm27.englishdaily.ui.components.appFilterChipColors
import com.hoangnm27.englishdaily.ui.components.rememberHowTo
import com.hoangnm27.englishdaily.ui.components.HowToCard
import com.hoangnm27.englishdaily.ui.components.ListKind
import com.hoangnm27.englishdaily.ui.components.ListProgressHeader
import com.hoangnm27.englishdaily.ui.components.StateRow
import com.hoangnm27.englishdaily.ui.components.doneCount
import com.hoangnm27.englishdaily.ui.components.rowState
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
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
import com.hoangnm27.englishdaily.ai.AiStatus
import com.hoangnm27.englishdaily.ui.components.noAi
import com.hoangnm27.englishdaily.ai.ChatMsg
import com.hoangnm27.englishdaily.core.Scoring
import com.hoangnm27.englishdaily.data.Profile
import com.hoangnm27.englishdaily.data.QuickQ
import com.hoangnm27.englishdaily.ui.components.InfoCard
import com.hoangnm27.englishdaily.ui.components.LocalApp
import com.hoangnm27.englishdaily.ui.components.KeepAwake
import com.hoangnm27.englishdaily.ui.components.MicButton
import com.hoangnm27.englishdaily.ui.components.Pill
import com.hoangnm27.englishdaily.ui.components.Screen
import com.hoangnm27.englishdaily.ui.components.SpeakButton
import com.hoangnm27.englishdaily.ui.components.StepProgress
import com.hoangnm27.englishdaily.ui.components.putAt
import com.hoangnm27.englishdaily.ui.components.VideoChip
import com.hoangnm27.englishdaily.ui.components.WordMarks
import com.hoangnm27.englishdaily.ui.components.latencyText
import com.hoangnm27.englishdaily.ui.components.rememberListener
import com.hoangnm27.englishdaily.ui.components.scoreColor
import com.hoangnm27.englishdaily.ui.theme.Good
import com.hoangnm27.englishdaily.ui.theme.Warn
import kotlinx.coroutines.launch
import com.hoangnm27.englishdaily.ui.components.appOutlinedColors

/**
 * Row text under a group header without the group's own name: "Daily standup - normal day" under "Daily standup" reads
 * "Normal day". Text that does not start with the group name, or would be empty without it, stays as it is.
 */
internal fun withoutGroupName(text: String, group: String): String {
    val prefix = "$group - "
    if (!text.startsWith(prefix, ignoreCase = true)) return text
    val rest = text.substring(prefix.length).trim()
    return if (rest.isEmpty()) text else rest.replaceFirstChar { it.uppercase() }
}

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
private fun AnswerDetail(a: Answer, sample: String, hesitationSec: Int, onAskAi: (() -> Unit)?, keywords: List<String> = emptyList()) {
    val app = LocalApp.current
    val slow = a.latencyMs > hesitationSec * 1000L
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Pill("Phản xạ ${latencyText(a.latencyMs)}", if (slow) Warn else Good)
    }
    if (slow) Text("Hơi ngập ngừng - lần sau trả lời ngay bằng câu ngắn.")
    // The score is the share of these key words in the answer, so show which ones were there (not a diff against the sample).
    if (keywords.isNotEmpty()) {
        Text("Ý chính:", fontWeight = FontWeight.SemiBold)
        WordMarks(Scoring.keywordMarks(a.heard, keywords))
    }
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
    val done by app.progress.lessons.collectAsState(initial = null)
    val best = done?.associate { it.id to it.bestScore }
    val tv = trackView(app.content.speaking.roleplays) { it.tracks }
    val shown = tv.items.filter { lvl == null || it.level == lvl }
    Screen("Role-play", back) { pad ->
        LazyColumn(
            Modifier.fillMaxSize().padding(pad),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            tv.chips?.let { item { it() } }
            item { LevelChips(lvl, { lvl = it }, tv.items.groupingBy { it.level }.eachCount()) }
            best?.let { b -> item { ListProgressHeader(doneCount(shown.map { it.id }, b), shown.size) } }
            shown.groupBy { it.category }.forEach { (cat, list) ->
                item { Text(catVi(cat), style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 8.dp)) }
                items(list, key = { it.id }) { r ->
                    StateRow(
                        r.situation, best?.let { rowState(ListKind.Roleplay, r.id, it) }, onClick = { go("roleplay/${r.id}") },
                        details = listOf(r.situationVi, r.partnerRole),
                    ) {
                        // Under the group header the group's name is not repeated; the screen reader still gets the full name.
                        val group = catVi(cat)
                        Text(withoutGroupName(r.situation, group), style = MaterialTheme.typography.titleMedium)
                        Text("${withoutGroupName(r.situationVi, group)} - với ${r.partnerRole}", style = MaterialTheme.typography.bodySmall)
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
    val aiStatus by (app.ai?.status ?: noAi).collectAsState()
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
    LaunchedEffect(Unit) { app.ai?.refresh() }
    LaunchedEffect(aiStatus is AiStatus.Ready, profile.level) { if (aiStatus is AiStatus.Ready) app.ai?.prewarmFeedback(profile.level) }
    KeepAwake({ answer.takeIf { aiStatus is AiStatus.Ready } }) { app.ai?.wakeFeedback(profile.level) }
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
                                val reply = app.ai!!.feedback(t.partner, a.heard, t.sample, profile.level).ifBlank { "AI chưa trả lời được." }
                                if (answer === pending) answer = pending.copy(ai = reply)
                                else results.indexOfFirst { it === pending }.takeIf { it >= 0 }?.let { results[it] = pending.copy(ai = reply) }
                            }
                        }) else null,
                        keywords = t.keywords,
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
    val howTo = rememberHowTo("story")
    val done by app.progress.lessons.collectAsState(initial = null)
    val best = done?.associate { it.id to it.bestScore }
    val tv = trackView(app.content.speaking.stories) { it.tracks }
    val shown = tv.items.filter { lvl == null || it.level == lvl }
    Screen("Mini story", back) { pad ->
        LazyColumn(
            Modifier.fillMaxSize().padding(pad),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                HowToCard(howTo, "Phương pháp mini story") {
                    Text("Nghe một chuyện ngắn, rồi trả lời liên tục nhiều câu hỏi dễ - trả lời nhanh, câu ngắn. Học tầm 10 bài là phản xạ nhanh hơn rõ.", style = MaterialTheme.typography.bodySmall)
                    Spacer(Modifier.height(8.dp))
                    VideoChip("A.J. Hoge - Effortless English (kênh chính chủ)", "https://www.youtube.com/channel/UCfYYi6aJNg70mFYnbBKcMQw")
                }
            }
            tv.chips?.let { item { it() } }
            item { LevelChips(lvl, { lvl = it }, tv.items.groupingBy { it.level }.eachCount()) }
            best?.let { b -> item { ListProgressHeader(doneCount(shown.map { it.id }, b), shown.size) } }
            items(shown, key = { it.id }) { s ->
                StateRow(
                    s.title, best?.let { rowState(ListKind.Story, s.id, it) }, onClick = { go("story/${s.id}") },
                    details = listOf(s.level, "${s.questions.size} câu hỏi"),
                ) {
                    Text(s.title, style = MaterialTheme.typography.titleMedium)
                    Text("${s.level} - ${s.questions.size} câu hỏi", style = MaterialTheme.typography.bodySmall)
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
    val aiStatus by (app.ai?.status ?: noAi).collectAsState()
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
    LaunchedEffect(Unit) { app.ai?.refresh() }
    LaunchedEffect(aiStatus is AiStatus.Ready, profile.level) { if (aiStatus is AiStatus.Ready) app.ai?.prewarmFeedback(profile.level) }
    KeepAwake({ retell.takeIf { aiStatus is AiStatus.Ready && retellAi == null } }) { app.ai?.wakeFeedback(profile.level) }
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
                        ) { AnswerDetail(a, q.answer, profile.hesitationSec, null, q.keywords) }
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
                                val reply = app.ai!!.feedback(s.povRetell, t, s.story, profile.level)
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
    var checkpoint by remember { mutableStateOf(false) }
    LaunchedEffect(all) { if (round.isEmpty() && idx == 0) queue = all.shuffled().take(10) }
    val newRound = { c: String ->
        queue = (if (c == "all") all else all.filter { it.topic == c }).shuffled().take(10)
        idx = 0; round.clear(); last = null; checkpoint = false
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
                    actionText = "Câu tiếp", onAction = {
                        round.putAt(idx, q to a); last = null; idx++
                        // After the fifth answer the five-answer comment opens as a sheet, once, before the sixth question.
                        if (idx == QUICK_CHECKPOINT && round.size == QUICK_CHECKPOINT && idx < n) checkpoint = true
                    },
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
                FilterChip(topic == c, { topic = c; newRound(c) }, enabled = !dirty, label = { Text(if (c == "all") "Tất cả" else catVi(c)) }, colors = appFilterChipColors())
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
    }
    if (checkpoint) QuickCheckpoint(round, profile.hesitationSec) { checkpoint = false }
}

/** The answer after which Hỏi nhanh stops for a short comment. */
private const val QUICK_CHECKPOINT = 5

/** The comment on the first five answers, in a sheet: closing it by any means is the same as "Tiếp tục". */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun QuickCheckpoint(round: List<Pair<QuickQ, Answer>>, hesitationSec: Int, onContinue: () -> Unit) {
    androidx.compose.material3.ModalBottomSheet(onDismissRequest = onContinue) {
        Column(
            Modifier.navigationBarsPadding().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp).padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("$QUICK_CHECKPOINT câu đầu", style = MaterialTheme.typography.titleLarge)
            QuickSummary(round.take(QUICK_CHECKPOINT), hesitationSec)
            Button(onClick = onContinue, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) { Text("Tiếp tục") }
        }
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


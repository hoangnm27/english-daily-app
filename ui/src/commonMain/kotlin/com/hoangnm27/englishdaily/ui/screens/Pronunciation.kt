package com.hoangnm27.englishdaily.ui.screens

import androidx.compose.ui.platform.LocalDensity
import com.hoangnm27.englishdaily.ui.components.rememberHowTo
import com.hoangnm27.englishdaily.ui.StudyActivityWhile
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.CircularProgressIndicator
import com.hoangnm27.englishdaily.data.Cefr
import com.hoangnm27.englishdaily.data.IpaSound
import com.hoangnm27.englishdaily.data.nextSounds
import com.hoangnm27.englishdaily.ui.ipaColumns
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
import com.hoangnm27.englishdaily.ui.components.stepLabel
import com.hoangnm27.englishdaily.ui.components.MicBlockedNotice
import androidx.compose.runtime.key
import androidx.compose.ui.text.style.TextAlign
import com.hoangnm27.englishdaily.ui.components.rememberExitGuard
import com.hoangnm27.englishdaily.ui.components.rememberOnceSaver
import com.hoangnm27.englishdaily.ui.components.TappableSentence
import com.hoangnm27.englishdaily.ui.components.rememberLevelFilter
import com.hoangnm27.englishdaily.ui.components.LevelChips
import com.hoangnm27.englishdaily.ui.components.trackView
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SlowMotionVideo
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hoangnm27.englishdaily.core.MatchResult
import com.hoangnm27.englishdaily.core.Scoring
import com.hoangnm27.englishdaily.data.Profile
import com.hoangnm27.englishdaily.ui.components.InfoCard
import com.hoangnm27.englishdaily.ui.components.LocalApp
import com.hoangnm27.englishdaily.core.ListenState
import androidx.compose.ui.graphics.Color
import com.hoangnm27.englishdaily.ui.components.MicButton
import com.hoangnm27.englishdaily.ui.components.OptionButton
import com.hoangnm27.englishdaily.ui.components.Pill
import com.hoangnm27.englishdaily.ui.components.Screen
import com.hoangnm27.englishdaily.ui.components.SectionTitle
import com.hoangnm27.englishdaily.ui.components.SpeakButton
import com.hoangnm27.englishdaily.ui.components.StepProgress
import com.hoangnm27.englishdaily.ui.components.VideoChip
import com.hoangnm27.englishdaily.ui.components.WordMarks
import com.hoangnm27.englishdaily.ui.components.rememberListener
import com.hoangnm27.englishdaily.ui.components.scoreColor
import com.hoangnm27.englishdaily.ui.components.youtube
import com.hoangnm27.englishdaily.ui.theme.Good
import kotlinx.coroutines.launch
import com.hoangnm27.englishdaily.ui.components.appOutlinedColors

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun IpaListScreen(back: () -> Unit, go: (String) -> Unit) {
    val app = LocalApp.current
    val howTo = rememberHowTo("ipa")
    // Both start null: until they have loaded, no ring, no done marks and no "Hôm nay" labels are drawn.
    val done by app.progress.lessons.collectAsState(initial = null)
    val profile by app.prefs.profile.collectAsState(initial = null)
    val ids = done?.map { it.id }?.toSet()
    val level = profile?.level
    // The same function as today's plan, so the tiles marked "Hôm nay" are the sounds the plan asks for.
    val todayIds = if (ids == null || level == null) emptySet() else nextSounds(app.content.ipa, ids, level).map { it.id }.toSet()
    val fromB2 = level != null && Cefr.rank(level) >= Cefr.rank("B2")
    val total = app.content.ipa.size
    val doneN = ids?.let { ipaDoneCount(app.content.ipa, it) } ?: 0
    Screen("IPA - 44 âm", back) { pad ->
        BoxWithConstraints(Modifier.fillMaxSize().padding(pad)) {
            val cols = ipaColumns(maxWidth, LocalDensity.current.fontScale)
            LazyColumn(Modifier.fillMaxSize(), contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp)) {
                item {
                    HowToCard(howTo, "Giai đoạn 1 - phát âm đúng từng âm") {
                        Text("Phát âm có thể chưa hay nhưng phải rõ ràng. Học đúng chuẩn 44 âm, mỗi ngày 3 âm.", style = MaterialTheme.typography.bodySmall)
                        Spacer(Modifier.height(8.dp))
                        VideoChip("Rachel's English - IPA (giọng Mỹ)", "https://www.youtube.com/playlist?list=PL76E3034895AF6FF4")
                        Spacer(Modifier.height(6.dp))
                        VideoChip("English with Lucy - British pronunciation", "https://www.youtube.com/playlist?list=PLzMXToX8KzqgABZmT_LcYdED98Ixuc2Fx")
                    }
                }
                if (ids != null) item {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth().padding(top = 12.dp)
                            .clearAndSetSemantics { contentDescription = ipaRingDescription(doneN, total) },
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.size(72.dp)) {
                            CircularProgressIndicator(
                                progress = { if (total == 0) 0f else doneN.toFloat() / total }, modifier = Modifier.size(72.dp),
                                trackColor = MaterialTheme.colorScheme.outlineVariant,
                            )
                            Text(ipaRingText(doneN, total), style = MaterialTheme.typography.labelMedium)
                        }
                        Spacer(Modifier.width(16.dp))
                        if (level != null) Text(
                            if (fromB2) IPA_B2_NOTE else IPA_DAILY_NOTE,
                            style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f),
                        )
                    }
                }
                listOf("short_vowel", "long_vowel", "diphthong", "consonant").forEach { g ->
                    item {
                        SectionTitle(groupVi(g))
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            app.content.ipa.filter { it.group == g }.chunked(cols).forEach { row ->
                                Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    row.forEach { s ->
                                        IpaTile(s, ids?.let { ipaDone(s, it) }, s.id in todayIds, Modifier.weight(1f).fillMaxHeight()) { go("ipa/${s.id}") }
                                    }
                                    // The last row of a group keeps its tiles the same width as the rows above it.
                                    repeat(cols - row.size) { Spacer(Modifier.weight(1f)) }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** One sound: symbol at 24 sp, example word at 14 sp on one line, a check when done, "Hôm nay" when the plan asks for it. */
@Composable
private fun IpaTile(s: IpaSound, done: Boolean?, today: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(12.dp)
    val scheme = MaterialTheme.colorScheme
    val bg = when {
        today -> scheme.primaryContainer
        done == true -> Good.copy(alpha = 0.12f)
        else -> scheme.surfaceContainerHigh
    }
    Box(
        modifier = modifier.heightIn(min = 72.dp).clip(shape).background(bg)
            .border(1.dp, if (today) scheme.primary else scheme.outlineVariant, shape)
            .clickable(role = Role.Button, onClick = onClick),
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 8.dp)
                .clearAndSetSemantics { contentDescription = ipaTileDescription(s, done, today) },
        ) {
            if (today) Text("Hôm nay", style = MaterialTheme.typography.labelSmall, color = scheme.primary, maxLines = 1)
            Text("/${s.symbol}/", fontSize = 24.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                s.examples.firstOrNull().orEmpty(), fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                color = scheme.onSurfaceVariant,
            )
        }
        if (done == true) Icon(
            Icons.Filled.CheckCircle, null, tint = Good,
            modifier = Modifier.align(Alignment.TopEnd).padding(4.dp).size(16.dp),
        )
    }
}

/**
 * The tip of a sound as a flow of words, each one its own no-wrap [Text], so an IPA token like "/ɪ/" never breaks inside
 * and no invisible characters are needed. A screen reader reads the whole tip once.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun IpaTipText(tip: String, modifier: Modifier = Modifier) {
    FlowRow(modifier.clearAndSetSemantics { contentDescription = tip }) {
        ipaTipPieces(tip).forEach { Text(it, style = MaterialTheme.typography.bodyMedium, softWrap = false) }
    }
}

@Composable
fun IpaSoundScreen(id: String, back: () -> Unit, go: (String) -> Unit, goNext: (String) -> Unit) {
    val app = LocalApp.current
    val scope = rememberCoroutineScope()
    val profile by app.prefs.profile.collectAsState(initial = Profile())
    val sounds = app.content.ipa
    val s = sounds.first { it.id == id }
    val listener = rememberListener()
    val results = remember(id) { mutableStateMapOf<String, MatchResult>() }
    var target by remember(id) { mutableStateOf(s.examples.first()) }
    // minimal pair listening quiz
    var quizWord by remember(id) { mutableStateOf<String?>(null) }
    var quizPick by remember(id) { mutableStateOf<String?>(null) }
    var finished by remember(id) { mutableStateOf(false) }
    val saver = rememberOnceSaver(id)

    if (finished) {
        // Pays even with no attempt (avg 60), as before: the sound page itself is the lesson.
        val avg = if (results.isEmpty()) 60 else results.values.map { it.score }.average().toInt()
        LaunchedEffect(saver) { saver.run { app.progress.completeLesson("ipa:${s.id}", "ipa", avg, xp = 5, taskId = "pron") } }
        val next = sounds.getOrNull(sounds.indexOf(s) + 1)
        LessonComplete(
            title = "Xong âm /${s.symbol}/", xp = 5, score = if (results.isEmpty()) null else "$avg",
            taskId = "pron", saved = saver.done, goNext = goNext, onDone = back,
        ) {
            if (next != null) OutlinedButton(colors = appOutlinedColors(), 
                onClick = { back(); go("ipa/${next.id}") }, enabled = saver.done, modifier = Modifier.fillMaxWidth(),
            ) { Text("Học âm tiếp: /${next.symbol}/") }
        }
        return
    }

    LessonScaffold(
        title = "/${s.symbol}/", progress = null, progressLabel = null,
        dirty = results.isNotEmpty(), onExit = back,
        bottomBar = { LessonActions { MainAction("Xong âm này") { app.tts.stop(); finished = true } } },
    ) {
            InfoCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("/${s.symbol}/", fontSize = 48.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(16.dp))
                    Column(Modifier.weight(1f)) {
                        Pill(groupVi(s.group), MaterialTheme.colorScheme.primary)
                        IpaTipText(s.tipVi, Modifier.padding(top = 6.dp))
                    }
                }
                Spacer(Modifier.height(10.dp))
                val us = VideoLink("Video giọng Mỹ - Rachel's English", youtube(s.videoUs))
                val uk = VideoLink("Video giọng Anh - English with Lucy", youtube(s.videoUk))
                (if (profile.accent == "UK") listOf(uk, us) else listOf(us, uk)).forEach {
                    VideoChip(it.label, it.url); Spacer(Modifier.height(6.dp))
                }
            }

            SectionTitle("1. Nghe và nói từng từ")
            s.examples.forEach { w ->
                val r = results[w]
                InfoCard(onClick = { target = w; app.tts.speak(w) }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(w, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f),
                            color = if (w == target) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface)
                        SpeakButton { app.tts.speak(w) }
                        SpeakButton(Icons.Filled.SlowMotionVideo, description = "Nghe chậm") { app.tts.speak(w, slow = true) }
                        r?.let { Text("${it.score}", color = scoreColor(it.score), fontWeight = FontWeight.Bold) }
                    }
                }
            }
            val listenState by listener.state.collectAsState()
            val listening = listenState == ListenState.LISTENING || listenState == ListenState.HEARING
            Text(
                if (listening) "Đang nghe bạn nói: \"$target\"" else "Đang luyện: \"$target\"",
                style = MaterialTheme.typography.bodyMedium, color = if (listening) MaterialTheme.colorScheme.primary else Color.Unspecified,
            )
            MicButton(
                listener, allowTyping = false, expected = target, beforeStart = { app.tts.stop() },
                onUnavailable = { s.examples.firstOrNull { it != target && it !in results.keys }?.let { target = it } },
            ) { res ->
                val (heard, m) = Scoring.bestMatch(target, res.alternatives)
                results[target] = m
                scope.launch { app.progress.logSpeech("ipa", target, heard, m.score, res.latencyMs) }
                val next = s.examples.firstOrNull { it !in results.keys }
                if (next != null && m.score >= 70) target = next
            }

            if (s.pairs.isNotEmpty()) {
                SectionTitle("2. Cặp từ dễ nhầm - nghe và chọn")
                s.pairs.forEach { p ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        p.forEach { w -> OutlinedButton(colors = appOutlinedColors(), onClick = { app.tts.speak(w) }) { Text(w) } }
                    }
                }
                FilledTonalButton(onClick = {
                    quizWord = s.pairs.random().random(); quizPick = null
                    app.tts.speak(quizWord!!)
                }) { Icon(Icons.AutoMirrored.Filled.VolumeUp, null); Spacer(Modifier.width(6.dp)); Text("Đố: app đọc 1 từ, bạn chọn") }
                quizWord?.let { qw ->
                    val pair = s.pairs.first { qw in it }
                    Column(Modifier.selectableGroup()) { pair.forEach { w ->
                        OptionButton(w, state = when { quizPick == null -> null; w == qw -> true; w == quizPick -> false; else -> null }, enabled = quizPick == null, selected = w == quizPick) {
                            quizPick = w
                        }
                    } }
                }
            }

            SectionTitle("3. Thu âm giọng mình, so với mẫu")
            RecordCompare(text = s.examples.joinToString(", "))
    }
}

private data class VideoLink(val label: String, val url: String)

/**
 * Record yourself, then play your voice and the model one after the other.
 * [showText] is false where the sentence is already on screen above, so it is not printed twice.
 */
@Composable
fun RecordCompare(text: String, showText: Boolean = true) {
    val app = LocalApp.current
    val recorder = remember { app.platform.recorder() }
    DisposableEffect(Unit) { onDispose { recorder.release() } }
    val recording by recorder.recording.collectAsState()
    val playing by recorder.playing.collectAsState()
    StudyActivityWhile(playing)
    // Keyed by the sentence: moving to the next sentence must not offer the previous recording.
    var has by remember(text) { mutableStateOf(false) }
    val mic = app.platform.rememberMicPermission(onGranted = { app.tts.stop(); recorder.start() })
    InfoCard {
        if (showText) {
            Text(text, style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
        }
        // A flow row: the longer labels wrap to a second line on a narrow phone or a large font instead of squeezing.
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(colors = appOutlinedColors(), onClick = { app.tts.speak(text) }) { Icon(Icons.AutoMirrored.Filled.VolumeUp, null); Text(" Nghe mẫu") }
            Button(onClick = {
                if (!app.platform.hasMic()) { mic.request(); return@Button }
                if (recording) { recorder.stop(); has = recorder.hasRecording() } else { app.tts.stop(); recorder.start() }
            }) {
                Icon(if (recording) Icons.Filled.Stop else Icons.Filled.FiberManualRecord, null)
                Text(if (recording) " Dừng" else " Thu âm")
            }
            OutlinedButton(colors = appOutlinedColors(), onClick = { if (playing) recorder.stopPlay() else recorder.play() }, enabled = has && !recording) {
                Icon(Icons.Filled.PlayArrow, null); Text(" Nghe lại bản thu")
            }
        }
        Text(
            "Nghe mẫu, thu âm, nghe lại giọng mình, tìm chỗ khác mẫu, rồi sửa và thu lại.",
            style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 6.dp),
        )
        if (mic.blocked) MicBlockedNotice()
    }
}

// ======================= SHADOWING =======================

@Composable
fun ShadowListScreen(back: () -> Unit, go: (String) -> Unit) {
    val app = LocalApp.current
    var lvl by rememberLevelFilter()
    val howTo = rememberHowTo("shadow")
    val done by app.progress.lessons.collectAsState(initial = null)
    val best = done?.associate { it.id to it.bestScore }
    val tv = trackView(app.content.shadowing) { it.tracks }
    val shown = tv.items.filter { lvl == null || it.level == lvl }
    Screen("Shadowing - ngữ điệu", back) { pad ->
        LazyColumn(
            Modifier.fillMaxSize().padding(pad),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                HowToCard(howTo, "Giai đoạn 2 - đọc tự nhiên") {
                    Text("Nghe 1 câu, bấm dừng, rồi nhại lại y chang: lên xuống, nhanh chậm, cảm xúc. Thu âm giọng mình rồi so với băng.", style = MaterialTheme.typography.bodySmall)
                    Spacer(Modifier.height(8.dp))
                    VideoChip("English Singsing - Theme playlist", "https://www.youtube.com/playlist?list=PLii5rkhsE0LecNHNQfsrFcxoG0ki_KVo_")
                }
            }
            tv.chips?.let { item { it() } }
            item { LevelChips(lvl, { lvl = it }, tv.items.groupingBy { it.level }.eachCount()) }
            best?.let { b -> item { ListProgressHeader(doneCount(shown.map { it.id }, b), shown.size) } }
            items(shown, key = { it.id }) { s ->
                StateRow(
                    s.theme, best?.let { rowState(ListKind.Shadowing, s.id, it) }, onClick = { go("shadow/${s.id}") },
                    details = listOf(s.themeVi, s.keyPhrase, s.level),
                ) {
                    Text(s.theme, style = MaterialTheme.typography.titleMedium)
                    Text("${s.themeVi} - ${s.keyPhrase}", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

@Composable
fun ShadowScreen(id: String, back: () -> Unit, goNext: (String) -> Unit) {
    val app = LocalApp.current
    val scope = rememberCoroutineScope()
    val set = app.content.shadowing.first { it.id == id }
    val listener = rememberListener()
    var idx by remember(id) { mutableIntStateOf(0) }
    // Score per sentence, so a sentence redone after going back replaces its earlier score.
    val scores = remember(id) { mutableStateMapOf<Int, Int>() }
    var last by remember(id) { mutableStateOf<MatchResult?>(null) }
    var showVi by remember(id) { mutableStateOf(false) }
    var compare by remember(id) { mutableStateOf(false) }
    // Saved once, when the set is first finished; "Luyện lại" is practice and does not pay again.
    val saver = rememberOnceSaver(id)
    val n = set.sentences.size

    if (idx >= n) {
        val avg = if (scores.isEmpty()) 0 else scores.values.average().toInt()
        LaunchedEffect(saver) { saver.run { app.progress.completeLesson(set.id, "shadowing", avg, 10, "pron") } }
        LessonComplete(
            title = "Xong: ${set.theme}", xp = 10, score = "$avg", taskId = "pron", saved = saver.done,
            goNext = goNext, onDone = back, onRetry = { idx = 0; scores.clear(); last = null; showVi = false },
            retryText = "Luyện lại",
        ) {
            Text(
                "Điểm là độ rõ trung bình. Luyện lại tới khi đọc y như băng, kể cả lên xuống giọng.",
                style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth(),
            )
        }
        return
    }

    val sen = set.sentences[idx]
    LessonScaffold(
        title = set.theme, progress = idx.toFloat() / n, progressLabel = stepLabel(idx, n),
        dirty = scores.isNotEmpty() || last != null, onExit = back,
        bottomBar = {
            val m = last
            if (m != null) key(idx) {
                SpokenFeedback(
                    title = "Rõ ràng ${m.score} - ${Scoring.verdict(m.score)}", score = m.score, heard = null,
                    actionText = "Câu tiếp", onAction = { scores[idx] = m.score; last = null; showVi = false; compare = false; idx++ },
                    secondaryText = "Thử lại", onSecondary = { last = null },
                ) {
                    WordMarks(m.marks)
                    if (m.marks.any { !it.ok }) Text("Từ đỏ: máy chưa nghe ra - nghe mẫu chậm rồi nói lại rõ hơn.")
                }
            } else if (idx > 0) LessonActions {
                SecondaryAction("Câu trước") { idx--; last = null; showVi = false; compare = false }
            }
        },
    ) {
        if (set.videoId.isNotBlank()) VideoChip("Xem video gốc: ${set.theme} (English Singsing)", youtube(set.videoId))
        else {
            Text(
                "Cấp ${set.level}: nghe giọng đọc của app từng câu, dừng, nhại lại y chang cả lên xuống giọng. " +
                    "Muốn nghe người bản xứ nói tự nhiên ở tốc độ thật: kênh Rachel's English.",
                style = MaterialTheme.typography.bodySmall,
            )
            VideoChip("Rachel's English - hội thoại thật", "https://www.youtube.com/@rachelsenglish")
        }
        InfoCard {
            TappableSentence(sen.en, style = MaterialTheme.typography.headlineMedium.copy(fontSize = 24.sp))
            TextButton(onClick = { showVi = !showVi }) { Text(if (showVi) sen.vi else "Xem nghĩa") }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SpeakButton(Icons.AutoMirrored.Filled.VolumeUp, "Nghe") { app.tts.speak(sen.en) }
                SpeakButton(Icons.Filled.SlowMotionVideo, "Chậm") { app.tts.speak(sen.en, slow = true) }
            }
        }
        Text("Bước 1 - nhại lại y chang rồi bấm micro để chấm độ rõ:", style = MaterialTheme.typography.bodyMedium)
        MicButton(
            listener, enabled = last == null, allowTyping = false, expected = sen.en, beforeStart = { app.tts.stop() },
            // No score for a skipped sentence: the average counts only the sentences said.
            onUnavailable = { last = null; showVi = false; compare = false; idx++ },
        ) { res ->
            val (heard, m) = Scoring.bestMatch(sen.en, res.alternatives)
            last = m
            scope.launch { app.progress.logSpeech("shadow", sen.en, heard, m.score, res.latencyMs) }
        }
        // Optional second step, collapsed by default so there is one obvious recording control.
        if (app.platform.features.speech) TextButton(onClick = { compare = !compare }) {
            Text(if (compare) "Ẩn phần tự so giọng" else "Bước 2 (tuỳ chọn) - thu âm, nghe lại giọng mình so với mẫu")
        }
        if (compare) RecordCompare(sen.en, showText = false)
    }
}

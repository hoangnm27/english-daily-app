package com.hoangnm27.englishdaily.ui.screens


import com.hoangnm27.englishdaily.ui.studyInput
import com.hoangnm27.englishdaily.ui.components.SpokenFeedback
import com.hoangnm27.englishdaily.ui.components.HostState
import com.hoangnm27.englishdaily.ui.components.StateHost
import androidx.compose.runtime.key
import com.hoangnm27.englishdaily.ui.PlatformBackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hoangnm27.englishdaily.core.Scoring
import com.hoangnm27.englishdaily.data.ErrorNote
import com.hoangnm27.englishdaily.data.Exercise
import com.hoangnm27.englishdaily.data.Profile
import com.hoangnm27.englishdaily.ui.components.LessonScaffold
import com.hoangnm27.englishdaily.ui.components.LessonActions
import com.hoangnm27.englishdaily.ui.components.MainAction
import com.hoangnm27.englishdaily.ui.components.SecondaryAction
import com.hoangnm27.englishdaily.ui.components.FeedbackPanel
import com.hoangnm27.englishdaily.ui.components.LessonComplete
import com.hoangnm27.englishdaily.ui.components.rememberOnceSaver
import com.hoangnm27.englishdaily.ui.components.stepLabel
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import com.hoangnm27.englishdaily.ui.components.InfoCard
import com.hoangnm27.englishdaily.ui.components.LocalApp
import com.hoangnm27.englishdaily.ui.components.LocalSnackbar
import com.hoangnm27.englishdaily.ui.components.TOUCH_TARGET
import com.hoangnm27.englishdaily.ui.components.MicButton
import com.hoangnm27.englishdaily.ui.components.OptionButton
import com.hoangnm27.englishdaily.ui.components.Pill
import com.hoangnm27.englishdaily.ui.components.Screen
import com.hoangnm27.englishdaily.ui.components.SectionTitle
import com.hoangnm27.englishdaily.ui.components.SpeakButton
import com.hoangnm27.englishdaily.ui.components.StepProgress
import com.hoangnm27.englishdaily.ui.components.WordMarks
import com.hoangnm27.englishdaily.ui.components.latencyText
import com.hoangnm27.englishdaily.ui.components.rememberListener
import com.hoangnm27.englishdaily.ui.components.scoreColor
import com.hoangnm27.englishdaily.ui.theme.Good
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import com.hoangnm27.englishdaily.ui.components.appOutlinedColors

// ======================= DAILY CHECK =======================

private sealed interface CheckItem {
    val skill: String
    data class Vocab(val word: String, val options: List<String>, val answer: String) : CheckItem { override val skill = "vocab" }
    data class Grammar(val ex: Exercise) : CheckItem { override val skill = "grammar" }
    data class Listen(val sentence: String) : CheckItem { override val skill = "listening" }
    data class Speak(val question: String) : CheckItem { override val skill = "speaking" }
    data class Pron(val sentence: String) : CheckItem { override val skill = "pronunciation" }
}

@Composable
fun CheckScreen(back: () -> Unit, goNext: (String) -> Unit) {
    val app = LocalApp.current
    val scope = rememberCoroutineScope()
    val profile by app.prefs.profile.collectAsState(initial = Profile())
    var items by remember { mutableStateOf<List<CheckItem>?>(null) }
    var idx by remember { mutableIntStateOf(0) }
    val scores = remember { mutableStateListOf<Pair<String, Int>>() }
    val listener = rememberListener()

    LaunchedEffect(Unit) {
        val c = app.content
        val done = app.progress.lessonsNowIds()
        val lv = app.prefs.profile.first().level
        val r = com.hoangnm27.englishdaily.data.Cefr.rank(lv)
        // vocabulary: a word already learned if any, else from the first topic
        val learned = app.progress.dueCards(50).mapNotNull { c.findWord(it.key) }.ifEmpty { c.allWords().filter { it.first.level == lv }.take(30).ifEmpty { c.allWords().take(30) } }
        val (_, w) = learned.random()
        val wrong = c.allWords().map { it.second.vi }.filter { it != w.vi }.shuffled().take(3)
        val vocab = CheckItem.Vocab(w.word, (wrong + w.vi).shuffled(), w.vi)
        // grammar: an mcq / fill from a lesson already done, else from lesson 1-3
        val lessons = c.grammar.filter { it.id in done && it.level == lv }.ifEmpty { c.grammar.filter { it.level == lv }.take(3) }.ifEmpty { c.grammar.take(3) }
        val ex = lessons.random().exercises.filter { it.type != "order" }.random()
        // listening: one sentence from a unit
        val units = c.listening.filter { it.id in done && it.level == lv }.ifEmpty { c.listening.filter { it.level == lv }.take(2) }.ifEmpty { c.listening.take(2) }
        val sentence = stripSpeaker(units.random().sentences.random())
        // speaking: a quick reflex question
        val q = c.speaking.quick.filter { com.hoangnm27.englishdaily.data.Cefr.rank(it.level) in (r - 1)..r }.ifEmpty { c.speaking.quick }.random().q
        // pronunciation: a shadowing sentence
        val pron = c.shadowing.filter { it.id in done && it.level == lv }.ifEmpty { c.shadowing.filter { it.level == lv }.take(3) }.ifEmpty { c.shadowing.take(3) }.random().sentences.random().en
        // Without speech recognition (first iPhone build) the read-aloud item cannot be scored, so it is left out.
        items = listOfNotNull(vocab, CheckItem.Grammar(ex), CheckItem.Listen(sentence), CheckItem.Speak(q), CheckItem.Pron(pron).takeIf { app.platform.features.speech })
    }

    val list = items
    if (list != null && idx >= list.size) {
        // A skipped item (mic not usable right now) is left out instead of counting as 0.
        val counted = scores.filter { it.second >= 0 }
        val total = if (counted.isEmpty()) 0 else counted.map { it.second }.average().toInt()
        val detail = counted.joinToString(",") { "${it.first}:${it.second}" }
        val saver = rememberOnceSaver(Unit)
        LaunchedEffect(saver) { saver.run { app.progress.saveCheck(total, detail) } }
        LessonComplete(
            title = "Xong kiểm tra hôm nay", xp = 15, score = "$total điểm", taskId = "check", saved = saver.done,
            goNext = goNext, onDone = back,
        ) {
            InfoCard {
                counted.forEach { (sk, v) ->
                    SkillBar(when (sk) { "vocab" -> "Từ vựng"; "grammar" -> "Ngữ pháp"; "listening" -> "Nghe"; "speaking" -> "Nói (phản xạ)"; else -> "Phát âm" }, v)
                }
                Text("Làm mỗi ngày để thấy biểu đồ tiến bộ ở tab Tiến bộ.", style = MaterialTheme.typography.bodyMedium)
            }
        }
        return
    }

    val cur = list?.getOrNull(idx)
    // Answer state of the current item, held here so the bottom bar and the exit guard can see it.
    var vSel by remember(idx) { mutableStateOf<String?>(null) }
    var vPick by remember(idx) { mutableStateOf<String?>(null) }
    val gState = (cur as? CheckItem.Grammar)?.let { rememberExerciseState(it.ex, "check-$idx") }
    var lTyped by remember(idx) { mutableStateOf("") }
    var lRes by remember(idx) { mutableStateOf<Int?>(null) }
    var said by remember(idx) { mutableStateOf<Pair<String, Long>?>(null) }
    var pm by remember(idx) { mutableStateOf<com.hoangnm27.englishdaily.core.MatchResult?>(null) }
    val answeredNow = vPick != null || gState?.answered != null || lRes != null || said != null || pm != null
    val next: (Int) -> Unit = { sc -> scores += list!![idx].skill to sc; idx++ }

    LessonScaffold(
        title = "Kiểm tra hôm nay",
        progress = if (list == null) null else idx.toFloat() / list.size,
        progressLabel = if (list == null) null else stepLabel(idx, list.size),
        dirty = list != null && (idx > 0 || answeredNow),
        onExit = back,
        bottomBar = {
            when (val it = cur) {
                null -> {}
                is CheckItem.Vocab -> {
                    val p = vPick
                    if (p == null) LessonActions { MainAction("Kiểm tra", enabled = vSel != null) { vPick = vSel } }
                    else FeedbackPanel(
                        correct = p == it.answer, title = if (p == it.answer) "Chính xác!" else "Chưa đúng",
                        actionText = "Tiếp", onAction = { next(if (p == it.answer) 100 else 0) },
                    ) { if (p != it.answer) Text("Đáp án: ${it.answer}", style = MaterialTheme.typography.titleMedium) }
                }
                is CheckItem.Grammar -> if (gState!!.answered != null) ExerciseFeedback(gState) { next(if (gState.answered == true) 100 else 0) }
                    else LessonActions { MainAction("Kiểm tra", enabled = gState.canCheck) { gState.check(app) } }
                is CheckItem.Listen -> {
                    val r = lRes
                    if (r == null) LessonActions { MainAction("Kiểm tra", enabled = lTyped.isNotBlank()) { lRes = Scoring.match(it.sentence, lTyped).score } }
                    else FeedbackPanel(correct = null, title = "Khớp $r%", actionText = "Tiếp", onAction = { next(r) }) {
                        WordMarks(Scoring.match(it.sentence, lTyped).marks)
                    }
                }
                is CheckItem.Speak -> said?.let { (t, l) ->
                    val sc = speakingScore(t, l, profile.hesitationSec)
                    FeedbackPanel(correct = null, title = "Điểm $sc", actionText = "Tiếp", onAction = { next(sc) }) {
                        Text("Bạn nói: $t")
                        Text("Phản xạ ${latencyText(l)}", color = scoreColor(sc))
                    }
                }
                is CheckItem.Pron -> {
                    val r = pm
                    if (r == null) LessonActions { SecondaryAction("Không nói được - bỏ qua") { listener.stop(); next(-1) } }
                    else FeedbackPanel(correct = null, title = "Rõ ràng ${r.score}%", actionText = "Xem kết quả", onAction = { next(r.score) }) {
                        WordMarks(r.marks)
                    }
                }
            }
        },
    ) {
        StateHost(if (list == null) HostState.Loading else HostState.Ready) {
            when (val it = cur) {
                null -> {}
                is CheckItem.Vocab -> {
                    Text("Từ vựng: nghĩa của từ này là gì?", style = MaterialTheme.typography.labelLarge)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(it.word, style = MaterialTheme.typography.headlineMedium)
                        SpeakButton { app.tts.speak(it.word) }
                    }
                    Column(Modifier.selectableGroup()) { it.options.forEach { o ->
                        OptionButton(
                            o, enabled = vPick == null, selected = o == (vPick ?: vSel),
                            state = when { vPick == null -> null; o == it.answer -> true; o == vPick -> false; else -> null },
                        ) { vSel = o }
                    } }
                }
                is CheckItem.Grammar -> ExerciseBody(gState!!)
                is CheckItem.Listen -> {
                    LaunchedEffect(idx) { app.tts.speak(it.sentence) }
                    Text("Nghe và chép lại câu", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SpeakButton(Icons.AutoMirrored.Filled.VolumeUp, "Nghe") { app.tts.speak(it.sentence) }
                        SpeakButton(Icons.AutoMirrored.Filled.VolumeUp, "Chậm") { app.tts.speak(it.sentence, slow = true) }
                    }
                    OutlinedTextField(
                        lTyped, studyInput { lTyped = it }, modifier = Modifier.fillMaxWidth(), enabled = lRes == null, minLines = 2,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.None, autoCorrectEnabled = false, imeAction = ImeAction.Done),
                    )
                }
                is CheckItem.Speak -> {
                    LaunchedEffect(idx) { app.tts.speak(it.question) }
                    Text("Nói: trả lời ngay", style = MaterialTheme.typography.labelLarge)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(it.question, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                        SpeakButton { app.tts.speak(it.question) }
                    }
                    if (said == null) MicButton(listener, beforeStart = { app.tts.stop() }) { r ->
                        said = r.text to r.latencyMs
                        scope.launch { app.progress.logSpeech("check", it.question, r.text, 0, r.latencyMs) }
                    }
                }
                is CheckItem.Pron -> {
                    Text("Phát âm: đọc to câu này", style = MaterialTheme.typography.labelLarge)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(it.sentence, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                        SpeakButton { app.tts.speak(it.sentence) }
                    }
                    if (pm == null) MicButton(listener, allowTyping = false, expected = it.sentence, beforeStart = { app.tts.stop() }) { r ->
                        pm = Scoring.bestMatch(it.sentence, r.alternatives).second
                    }
                }
            }
        }
    }
}

// ======================= ERROR REVIEW =======================

@Composable
fun ErrorReviewScreen(back: () -> Unit, goNext: (String) -> Unit) {
    val app = LocalApp.current
    val scope = rememberCoroutineScope()
    val all by app.progress.errors.collectAsState(initial = emptyList())
    var queue by remember { mutableStateOf<List<ErrorNote>?>(null) }
    var idx by remember { mutableIntStateOf(0) }
    var result by remember { mutableStateOf<com.hoangnm27.englishdaily.core.MatchResult?>(null) }
    var right by remember { mutableIntStateOf(0) }
    // The notebook is its own screen (an unbounded list cannot sit in the lesson's scrolling column); the review
    // state stays here, so opening it and coming back keeps the review where it was.
    var showBook by remember { mutableStateOf(false) }
    val listener = rememberListener()
    val snackbar = LocalSnackbar.current
    // Created outside the completion branch: a branch that leaves and comes back must not get a fresh saver and pay again.
    val saver = rememberOnceSaver()
    LaunchedEffect(Unit) { queue = app.progress.errorsToReview(5) }
    val q = queue

    if (q == null) {
        Screen("Ôn lỗi cũ", back) { pad -> Column(Modifier.padding(pad).padding(16.dp)) { StateHost(HostState.Loading) { } } }
        return
    }
    if (showBook || q.isEmpty()) {
        val fromReview = showBook && q.isNotEmpty()
        val close = { showBook = false }
        PlatformBackHandler(enabled = fromReview) { close() }
        Screen("Sổ lỗi (${all.size})", if (fromReview) close else back) { pad ->
            LazyColumn(
                Modifier.fillMaxSize().padding(pad),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (all.isEmpty()) item {
                    StateHost(HostState.Empty(Icons.Filled.CheckCircle, "Hôm nay không có lỗi cần ôn. Lỗi khi làm bài và luyện nói sẽ tự vào đây.")) { }
                } else if (q.isEmpty()) item {
                    StateHost(HostState.Empty(Icons.Filled.CheckCircle, "Hôm nay không có lỗi cần ôn.")) { }
                }
                items(all, key = { it.id }) { e ->
                    InfoCard {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("Sai: ${e.wrong}", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                                Text("Đúng: ${e.correct}", color = Good, style = MaterialTheme.typography.bodyMedium)
                                Text("${e.source} - đã ôn ${e.reviews} lần", style = MaterialTheme.typography.labelSmall)
                            }
                            IconButton(onClick = {
                                scope.launch { app.progress.deleteError(e.id) }
                                snackbar("Đã xoá một lỗi", "Hoàn tác", onAction = { app.scope.launch { app.progress.restoreError(e) } })
                            }, modifier = Modifier.size(TOUCH_TARGET)) { Icon(Icons.Filled.Delete, "Xoá lỗi này") }
                        }
                    }
                }
            }
        }
        return
    }

    if (idx >= q.size) {
        LaunchedEffect(saver) {
            saver.run {
                app.progress.addXp(5)
                // Practice stops suggesting the error review for the rest of today.
                app.prefs.setErrorsReviewedDay(com.hoangnm27.englishdaily.data.today())
            }
        }
        LessonComplete(
            title = "Xong lượt ôn hôm nay", xp = 5, score = "$right/${q.size} đúng", taskId = null, saved = saver.done,
            goNext = goNext, onDone = back,
        ) {
            OutlinedButton(colors = appOutlinedColors(), onClick = { showBook = true }, modifier = Modifier.fillMaxWidth()) { Text("Xem sổ lỗi (${all.size})") }
        }
        return
    }

    val e = q[idx]
    LessonScaffold(
        title = "Ôn lỗi cũ", progress = idx.toFloat() / q.size, progressLabel = stepLabel(idx, q.size),
        dirty = idx > 0 || result != null, onExit = back,
        exitText = "Các câu đã ôn vẫn được lưu, nhưng chưa tính XP.",
        actions = { TextButton(onClick = { showBook = true }) { Text("Sổ lỗi") } },
        bottomBar = {
            val r = result
            if (r != null) key(idx) {
                val ok = r.score >= 80
                SpokenFeedback(
                    title = if (ok) "Đúng" else "Chưa khớp", score = r.score, heard = null,
                    actionText = if (ok) "Đúng - tiếp" else "Tiếp",
                    onAction = {
                        // Marked in the app scope, so leaving right after does not lose it.
                        if (ok) { right++; app.scope.launch { app.progress.markErrorReviewed(e) } }
                        result = null; idx++
                    },
                    onSecondary = { result = null },
                ) {
                    Text("Câu đúng: ${e.correct}", fontWeight = FontWeight.SemiBold)
                    WordMarks(r.marks)
                    Row { SpeakButton(Icons.AutoMirrored.Filled.VolumeUp, "Nghe câu đúng") { app.tts.speak(e.correct) } }
                }
            }
        },
    ) {
        InfoCard {
            Pill(e.source, MaterialTheme.colorScheme.primary)
            if (e.noteVi.isNotBlank()) Text(e.noteVi, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 6.dp))
            Text("Lần trước bạn nói: ${e.wrong}", color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(top = 6.dp))
            Text("Hãy nói lại câu đúng:", fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 6.dp))
        }
        MicButton(listener, enabled = result == null, beforeStart = { app.tts.stop() }) { r ->
            result = Scoring.bestMatch(e.correct, r.alternatives).second
        }
        if (result == null) TextButton(onClick = { app.tts.speak(e.correct) }) { Text("Không nhớ - nghe câu đúng") }
    }
}

// ======================= SOURCES =======================

@Composable
fun SourcesScreen(back: () -> Unit) {
    val app = LocalApp.current
    Screen("Nguồn học", back) { pad ->
        LazyColumn(
            Modifier.fillMaxSize().padding(pad),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                Text(
                    "Lộ trình của app theo video \"Lấy lại gốc rễ từ đầu\" (Handsome English). Video YouTube mở bằng app YouTube. " +
                        "Sách có bản quyền nên không có trong app - nội dung bài học được viết riêng theo cùng lộ trình.",
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            items(app.content.sources, key = { it.id }) { s ->
                InfoCard(onClick = { app.platform.openUrl(s.url) }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Row { Pill(if (s.free) "Miễn phí" else "Sách có bản quyền", if (s.free) Good else MaterialTheme.colorScheme.tertiary) }
                            Text(s.title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 4.dp))
                            Text(s.author, style = MaterialTheme.typography.labelMedium)
                            Text(s.noteVi, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 4.dp))
                        }
                        Icon(Icons.AutoMirrored.Filled.OpenInNew, "Mở trong trình duyệt")
                    }
                }
            }
        }
    }
}

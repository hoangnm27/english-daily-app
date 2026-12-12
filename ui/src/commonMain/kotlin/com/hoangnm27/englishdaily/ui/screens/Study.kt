package com.hoangnm27.englishdaily.ui.screens

import com.hoangnm27.englishdaily.ui.theme.levelColor
import com.hoangnm27.englishdaily.ui.components.rememberHowTo
import com.hoangnm27.englishdaily.ui.studyInput
import com.hoangnm27.englishdaily.ui.components.HowToCard
import com.hoangnm27.englishdaily.ui.components.ListKind
import com.hoangnm27.englishdaily.ui.components.ListProgressHeader
import com.hoangnm27.englishdaily.ui.components.StateRow
import com.hoangnm27.englishdaily.ui.components.doneCount
import com.hoangnm27.englishdaily.ui.components.rowState
import kotlinx.datetime.toLocalDateTime
import kotlinx.datetime.plus
import kotlinx.datetime.number
import com.hoangnm27.englishdaily.ui.components.TappableSentence
import com.hoangnm27.englishdaily.ui.components.LessonScaffold
import com.hoangnm27.englishdaily.ui.components.LessonActions
import com.hoangnm27.englishdaily.ui.components.MainAction
import com.hoangnm27.englishdaily.ui.components.SecondaryAction
import com.hoangnm27.englishdaily.ui.components.FeedbackPanel
import com.hoangnm27.englishdaily.ui.components.LessonComplete
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import com.hoangnm27.englishdaily.ui.components.HostState
import com.hoangnm27.englishdaily.ui.components.StateHost
import com.hoangnm27.englishdaily.ui.components.rememberOnceSaver
import com.hoangnm27.englishdaily.ui.components.stepLabel
import com.hoangnm27.englishdaily.ui.components.nextTask
import androidx.compose.runtime.Stable
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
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
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.material3.Surface
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.mutableStateMapOf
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
import com.hoangnm27.englishdaily.data.CardState
import com.hoangnm27.englishdaily.data.Exercise
import com.hoangnm27.englishdaily.data.Srs
import com.hoangnm27.englishdaily.data.VocabTopic
import com.hoangnm27.englishdaily.data.Word
import com.hoangnm27.englishdaily.ui.components.InfoCard
import com.hoangnm27.englishdaily.ui.components.LocalApp
import com.hoangnm27.englishdaily.ui.components.MicButton
import com.hoangnm27.englishdaily.ui.components.OptionButton
import com.hoangnm27.englishdaily.ui.components.Pill
import com.hoangnm27.englishdaily.ui.components.Screen
import com.hoangnm27.englishdaily.ui.components.SectionTitle
import com.hoangnm27.englishdaily.ui.components.SpeakButton
import com.hoangnm27.englishdaily.ui.components.StepProgress
import com.hoangnm27.englishdaily.ui.components.rememberListener
import com.hoangnm27.englishdaily.ui.components.scoreColor
import com.hoangnm27.englishdaily.ui.theme.Bad
import com.hoangnm27.englishdaily.ui.theme.Good
import com.hoangnm27.englishdaily.ui.theme.pillarColor
import com.hoangnm27.englishdaily.data.Pillar
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.material3.Icon
import com.hoangnm27.englishdaily.ui.components.appOutlinedColors
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.filled.Mic
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.IntOffset
import com.hoangnm27.englishdaily.data.Grade
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

// ======================= GRAMMAR =======================

@Composable
fun GrammarListScreen(back: () -> Unit, go: (String) -> Unit) {
    val app = LocalApp.current
    var lvl by rememberLevelFilter()
    val howTo = rememberHowTo("grammar")
    // Null until the progress has loaded: no header and no marks for that frame.
    val done by app.progress.lessons.collectAsState(initial = null)
    val best = done?.associate { it.id to it.bestScore }
    val shown = app.content.grammar.filter { lvl == null || it.level == lvl }
    Screen("Ngữ pháp A1 - C1", back) { pad ->
        LazyColumn(
            Modifier.fillMaxSize().padding(pad),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                HowToCard(howTo, "Mất gốc: Elementary (A1-A2) là đủ để nói chuyện.") {
                    Text(
                        "A1-A2 theo Essential Grammar in Use. Vững rồi thì lên B1-B2 (Grammar in Use Intermediate) " +
                            "và C1 (Advanced Grammar in Use). Mỗi bài 1 điểm ngữ pháp: đọc giải thích, xem ví dụ, làm 8 câu.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
            item { LevelChips(lvl, { lvl = it }, app.content.grammar.groupingBy { it.level }.eachCount()) }
            best?.let { b -> item { ListProgressHeader(doneCount(shown.map { it.id }, b), shown.size) } }
            items(shown, key = { it.id }) { g ->
                StateRow(
                    g.title, best?.let { rowState(ListKind.Grammar, g.id, it) }, onClick = { go("grammar/${g.id}") },
                    details = listOf(g.titleVi, g.level, g.unitRef),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Pill(g.level, levelColor(g.level))
                        if (g.unitRef.isNotBlank()) Text("  ${g.unitRef}", style = MaterialTheme.typography.labelSmall)
                    }
                    Text(g.title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 4.dp))
                    Text(g.titleVi, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

@Composable
fun GrammarLessonScreen(id: String, back: () -> Unit, goNext: (String) -> Unit) {
    val app = LocalApp.current
    val scope = rememberCoroutineScope()
    val g = app.content.grammar.first { it.id == id }
    val n = g.exercises.size
    var phase by remember(id) { mutableIntStateOf(0) } // 0 learn, 1 practice, 2 result
    var idx by remember(id) { mutableIntStateOf(0) }
    var round by remember(id) { mutableIntStateOf(0) } // "Làm lại" starts a new round, which is saved again as before
    // Result per exercise, so an exercise redone after going back replaces its earlier result.
    val results = remember(id) { mutableStateMapOf<Int, Boolean>() }
    val correct = results.values.count { it }

    if (phase == 2) {
        val score = correct * 100 / n
        val saver = rememberOnceSaver(id, round)
        LaunchedEffect(saver) { saver.run { app.progress.completeLesson(g.id, "grammar", score, 10, "grammar") } }
        LessonComplete(
            title = "Xong bài ngữ pháp", xp = 10, score = "$correct/$n", taskId = "grammar", saved = saver.done,
            goNext = goNext, onDone = back, onRetry = { phase = 0; idx = 0; results.clear(); round++ },
        ) {
            Text(
                if (score >= 80) "Tốt - bài này đã chắc." else "Câu sai đã vào sổ lỗi. Làm lại sau vài ngày nhé.",
                style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth(),
            )
        }
        return
    }

    val st = if (phase == 1) rememberExerciseState(g.exercises[idx], "$id-$round-$idx") else null
    LessonScaffold(
        title = g.title,
        progress = if (phase == 1) idx.toFloat() / n else null,
        progressLabel = if (phase == 1) stepLabel(idx, n) else null,
        dirty = phase == 1 && (results.isNotEmpty() || st?.answered != null),
        onExit = back,
        bottomBar = {
            when {
                st == null -> LessonActions { MainAction("Làm bài tập ($n câu)") { phase = 1 } }
                st.answered != null -> ExerciseFeedback(st) {
                    val ok = st.answered == true
                    results[idx] = ok
                    if (!ok) scope.launch {
                        app.progress.logError("grammar", st.given, st.accepted.first(), st.ex.explainVi.ifBlank { g.titleVi })
                    }
                    if (idx + 1 >= n) phase = 2 else idx++
                }
                else -> LessonActions {
                    if (idx > 0) SecondaryAction("Câu trước") { idx-- }
                    MainAction("Kiểm tra", enabled = st.canCheck) { st.check(app) }
                }
            }
        },
    ) {
        if (st == null) {
            Text(g.titleVi, style = MaterialTheme.typography.titleLarge)
            ExplanationView(g.explanationVi)
            SectionTitle("Ví dụ")
            g.examples.forEach { ex ->
                InfoCard(onClick = { app.tts.speak(ex.en) }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            TappableSentence(ex.en, style = MaterialTheme.typography.titleMedium)
                            Text(ex.vi, style = MaterialTheme.typography.bodySmall)
                        }
                        SpeakButton { app.tts.speak(ex.en) }
                    }
                }
            }
        } else ExerciseBody(st)
    }
}

/**
 * The answer state of one exercise, held outside the view so the lesson's bottom bar can show "Kiểm tra", the
 * feedback panel can show the result, and the exit guard can see that an answer was given.
 * Multiple choice: tapping an option selects it, "Kiểm tra" confirms (no lost answer from a stray tap).
 */
@Stable
class ExerciseState(val ex: Exercise) {
    var answered by mutableStateOf<Boolean?>(null)
    var given by mutableStateOf("")
    var selected by mutableStateOf<String?>(null)
    var typed by mutableStateOf("")
    val picked = mutableStateListOf<Int>()
    val shuffled = ex.words.indices.shuffled()
    val accepted = ex.accepted()

    /** The sentence built so far in a word-order exercise. */
    fun builtText(): String = picked.joinToString(" ") { ex.words[it] }

    val canCheck: Boolean
        get() = answered == null && when (ex.type) {
            "mcq" -> selected != null
            "fill" -> typed.isNotBlank()
            else -> picked.size == ex.words.size
        }

    fun check(app: com.hoangnm27.englishdaily.ui.platform.AppServices) {
        if (!canCheck) return
        given = when (ex.type) {
            "mcq" -> selected!!
            "fill" -> typed.trim()
            else -> builtText()
        }
        answered = if (ex.type == "mcq") accepted.any { it.equals(given, true) } else accepted.any { Scoring.sameText(it, given) }
        app.tts.speak(if (ex.type == "mcq") ex.prompt.replace("___", accepted.first()).replace("_", "") else accepted.first())
    }
}

/** Word-order bank: the words not placed yet, in their shuffled order, so a word taken back returns to its slot. */
fun orderBank(shuffled: List<Int>, picked: List<Int>): List<Int> = shuffled.filter { it !in picked }

@Composable
fun rememberExerciseState(ex: Exercise, key: String): ExerciseState = remember(key) { ExerciseState(ex) }

/** The question part of an exercise: prompt and options, field or word bank. Actions live in the bottom bar. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ExerciseBody(st: ExerciseState) {
    val app = LocalApp.current
    val ex = st.ex
    val open = st.answered == null
    when (ex.type) {
        "mcq" -> {
            Text("Chọn đáp án đúng", style = MaterialTheme.typography.labelLarge)
            Text(ex.prompt, style = MaterialTheme.typography.titleLarge)
            Column(Modifier.selectableGroup()) { ex.options.forEach { o ->
                val state = when {
                    !open && st.accepted.any { it.equals(o, true) } -> true
                    !open && o == st.given -> false
                    else -> null
                }
                OptionButton(o, enabled = open, state = state, selected = o == st.selected) { st.selected = o }
            } }
        }
        "fill" -> {
            Text("Điền vào chỗ trống", style = MaterialTheme.typography.labelLarge)
            Text(ex.prompt, style = MaterialTheme.typography.titleLarge)
            OutlinedTextField(
                st.typed, studyInput { st.typed = it }, singleLine = true, enabled = open,
                label = { Text("Đáp án") },
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.None, autoCorrectEnabled = false, imeAction = ImeAction.Done,
                ),
                keyboardActions = KeyboardActions(onDone = { st.check(app) }),
                // A hardware Enter (physical keyboard) checks on key up and is consumed here. Left to Compose, the
                // key up would reach whatever takes focus after the check, which was the close button: it opened
                // the "Thoát bài?" dialog (seen on the emulator).
                modifier = Modifier.fillMaxWidth().onPreviewKeyEvent { e ->
                    if (e.key != Key.Enter && e.key != Key.NumPadEnter) false
                    else { if (e.type == KeyEventType.KeyUp) st.check(app); true }
                },
            )
        }
        else -> {
            Text("Sắp xếp thành câu đúng", style = MaterialTheme.typography.labelLarge)
            if (ex.vi.isNotBlank()) Text(ex.vi, style = MaterialTheme.typography.titleMedium)
            // The sentence being built: tap a word to take it back. After "Kiểm tra" it stays at full contrast
            // (not disabled chips) so the learner can compare it with the answer.
            InfoCard {
                if (st.picked.isEmpty()) {
                    Text(
                        "Chạm từ bên dưới để ghép câu", style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.heightIn(min = 32.dp).wrapContentHeight(),
                    )
                } else FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    st.picked.toList().forEach { i ->
                        key(i) {
                            if (open) InputChip(
                                selected = true, onClick = { st.picked.remove(i) },
                                label = { Text(ex.words[i], fontSize = 18.sp) },
                            ) else Surface(shape = MaterialTheme.shapes.small, color = MaterialTheme.colorScheme.secondaryContainer) {
                                Text(
                                    ex.words[i], fontSize = 18.sp, color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                )
                            }
                        }
                    }
                }
            }
            val bank = orderBank(st.shuffled, st.picked)
            if (open && bank.isNotEmpty()) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    bank.forEach { i ->
                        key(i) {
                            InputChip(selected = false, onClick = { st.picked += i }, label = { Text(ex.words[i], fontSize = 18.sp) })
                        }
                    }
                }
                Text(
                    "Chạm từ để thêm vào câu, chạm từ trong câu để bỏ ra.", style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/** Right/wrong panel of an answered exercise, with the answer and the explanation. */
@Composable
fun ExerciseFeedback(st: ExerciseState, actionText: String = "Tiếp", onNext: () -> Unit) {
    val ok = st.answered == true
    FeedbackPanel(correct = ok, title = if (ok) "Chính xác!" else "Chưa đúng", actionText = actionText, onAction = onNext) {
        if (!ok) Text("Đáp án: ${st.accepted.joinToString(" / ")}", style = MaterialTheme.typography.titleMedium)
        if (st.ex.explainVi.isNotBlank()) Text(st.ex.explainVi, style = MaterialTheme.typography.bodyLarge)
    }
}

// ======================= VOCABULARY =======================

@Composable
fun VocabTopicsScreen(back: () -> Unit, go: (String) -> Unit) {
    val app = LocalApp.current
    var lvl by rememberLevelFilter()
    val cards by app.progress.allCards.collectAsState(initial = emptyList())
    val due by app.progress.dueCount.collectAsState(initial = 0)
    val byTopic = cards.groupBy { it.topicId }
    val tv = trackView(app.content.vocab) { it.tracks }
    Screen("Từ vựng theo chủ đề", back) { pad ->
        LazyColumn(
            Modifier.fillMaxSize().padding(pad),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                InfoCard(onClick = { go("vocab/session") }, color = MaterialTheme.colorScheme.primaryContainer) {
                    Text("Phiên học hôm nay", style = MaterialTheme.typography.titleMedium)
                    Text("Ôn $due từ đến hạn + 5 từ mới. Lịch ôn: 3 ngày, 1 tuần, 2 tuần, 3 tuần, 1 tháng.")
                }
            }
            tv.chips?.let { item { it() } }
            item { LevelChips(lvl, { lvl = it }, tv.items.groupingBy { it.level }.eachCount()) }
            items(tv.items.filter { lvl == null || it.level == lvl }, key = { it.id }) { t ->
                val learned = byTopic[t.id]?.size ?: 0
                InfoCard(onClick = { go("vocab/topic/${t.id}") }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(t.title, style = MaterialTheme.typography.titleMedium)
                            Text(t.titleVi, style = MaterialTheme.typography.bodySmall)
                        }
                        Text("$learned/${t.words.size}", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
fun VocabTopicScreen(id: String, back: () -> Unit) {
    val app = LocalApp.current
    val scope = rememberCoroutineScope()
    val t = app.content.vocab.first { it.id == id }
    val cards by app.progress.allCards.collectAsState(initial = emptyList())
    val stage = cards.filter { it.topicId == id }.associate { it.key to it.stage }
    Screen(t.title, back) { pad ->
        LazyColumn(
            Modifier.fillMaxSize().padding(pad),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(t.words, key = { it.word }) { w ->
                val st = stage[app.content.wordKey(t.id, w.word)]
                InfoCard(onClick = { app.tts.speak(w.word) }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("${w.word}  ${w.ipa}", style = MaterialTheme.typography.titleMedium)
                            Text("(${w.pos}) ${w.vi}", style = MaterialTheme.typography.bodyMedium)
                            Text(w.example, style = MaterialTheme.typography.bodySmall)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            SpeakButton { app.tts.speak("${w.word}. ${w.example}") }
                            if (st != null) Pill(Srs.stageLabel(st), Good)
                            else TextButton(onClick = { scope.launch { app.progress.learnWord(t.id, w.word) } }) { Text("Học") }
                        }
                    }
                }
            }
        }
    }
}

private data class SessionItem(val topic: VocabTopic, val word: Word, val card: CardState?)

@Composable
fun VocabSessionScreen(back: () -> Unit, goNext: (String) -> Unit) {
    val app = LocalApp.current
    val scope = rememberCoroutineScope()
    var items by remember { mutableStateOf<List<SessionItem>?>(null) }
    var idx by remember { mutableIntStateOf(0) }
    var revealIdx by remember { mutableIntStateOf(-1) } // the card the learner turned over by hand
    var busy by remember { mutableStateOf(false) }
    // Review grades by position, so going back to a graded word shows its grade instead of grading twice.
    val graded = remember { mutableStateMapOf<Int, Grade>() }
    val listener = rememberListener()
    var spoken by remember { mutableStateOf<Int?>(null) }
    var heard by remember { mutableStateOf("") }
    var micOpen by remember { mutableStateOf(false) }
    val learnedTotal by app.progress.cardCount.collectAsState(initial = 0)

    LaunchedEffect(Unit) {
        val due = app.progress.dueCards(30).mapNotNull { c -> app.content.findWord(c.key)?.let { (t, w) -> SessionItem(t, w, c) } }
        val fresh = app.progress.newWords(5)?.let { (t, ws) -> ws.map { SessionItem(t, it, null) } } ?: emptyList()
        items = due + fresh
    }
    val list = items
    // Each word is saved as the learner moves on, so writes happen one at a time.
    fun step(save: suspend () -> Unit) {
        if (busy) return
        busy = true
        scope.launch { try { save(); idx++ } finally { busy = false } }
    }

    if (list != null && list.isNotEmpty() && idx >= list.size) {
        val saver = rememberOnceSaver(Unit)
        LaunchedEffect(saver) { saver.run { app.progress.addXp(10, "vocab") } }
        val reviews = list.count { it.card != null }
        val fresh = list.filter { it.card == null }
        LessonComplete(
            title = "Xong phiên từ vựng", xp = 10,
            score = if (reviews > 0) "${graded.values.count { it != Grade.Forgot }}/$reviews nhớ" else "${fresh.size} từ mới",
            taskId = "vocab", saved = saver.done, goNext = goNext, onDone = back,
        ) {
            InfoCard {
                if (fresh.isNotEmpty()) {
                    Text("Học mới ${fresh.size} từ: ${fresh.joinToString(", ") { it.word.word }}.")
                    Text("Các từ này sẽ quay lại để ôn vào ngày ${dayMonthIn(3)}.")
                }
                Text("Tổng số từ đã học: $learnedTotal.", fontWeight = FontWeight.SemiBold)
                Text("Lịch ôn: sau 3 ngày, 1 tuần, 2 tuần, 3 tuần, 1 tháng. Từ nào quên sẽ quay lại sớm hơn.", style = MaterialTheme.typography.bodyMedium)
            }
        }
        return
    }

    val cur = list?.getOrNull(idx)
    val isNew = cur?.card == null
    val grade = graded[idx]
    // Derived at once from the card, so a new or graded card opens turned over without a flip.
    val reveal = isNew || grade != null || revealIdx == idx
    LessonScaffold(
        title = "Học từ vựng",
        progress = if (list.isNullOrEmpty()) null else idx.toFloat() / list.size,
        progressLabel = if (list.isNullOrEmpty()) null else stepLabel(idx, list.size),
        dirty = list != null && idx > 0 && idx < list.size,
        exitText = "Các từ đã chấm vẫn được lưu, nhưng chưa tính XP và bài hôm nay.",
        onExit = back,
        bottomBar = {
            when {
                list == null -> {}
                cur == null -> {
                    val plan by remember { app.progress.plan() }.collectAsState(initial = emptyList())
                    val next = nextTask(plan, "vocab")
                    LessonActions {
                        if (next != null) MainAction("Bài tiếp theo: ${next.title}") { goNext(next.route) }
                        else MainAction("Xong", onClick = back)
                    }
                }
                !reveal -> LessonActions {
                    if (idx > 0) SecondaryAction("Từ trước") { idx-- }
                    MainAction("Hiện nghĩa") { revealIdx = idx }
                }
                isNew -> LessonActions {
                    if (idx > 0) SecondaryAction("Từ trước") { idx-- }
                    MainAction("Đã học - ôn sau 3 ngày", enabled = !busy) { step { app.progress.learnWord(cur.topic.id, cur.word.word) } }
                }
                grade != null -> LessonActions {
                    SecondaryAction("Từ trước") { idx-- }
                    MainAction("Đã chấm: ${gradeLabel(grade)} - Tiếp") { idx++ }
                }
                else -> LessonActions {
                    SecondaryAction("Quên", enabled = !busy) { step { app.progress.reviewWord(cur.card!!.key, Grade.Forgot); graded[idx] = Grade.Forgot } }
                    SecondaryAction("Khó", enabled = !busy) { step { app.progress.reviewWord(cur.card!!.key, Grade.Hard); graded[idx] = Grade.Hard } }
                    MainAction("Dễ", enabled = !busy) { step { app.progress.reviewWord(cur.card!!.key, Grade.Easy); graded[idx] = Grade.Easy } }
                }
            }
        },
    ) {
        val hostState = when {
            list == null -> HostState.Loading
            cur == null -> HostState.Empty(Icons.Filled.CheckCircle, "Hôm nay chưa có từ cần học hay cần ôn. Quay lại ngày mai nhé.")
            else -> HostState.Ready
        }
        StateHost(hostState) {
            if (cur == null) return@StateHost
            LaunchedEffect(idx) { spoken = null; heard = ""; micOpen = false; app.tts.speak(cur.word.word) }
            Pill(if (isNew) "Từ mới - ${cur.topic.title}" else "Ôn lại - ${Srs.stageLabel(cur.card!!.stage)}", if (isNew) pillarColor(Pillar.VOCAB) else Good)
            // A card is turned over by a tap or by "Hiện nghĩa"; a review card also answers to a swipe: left forgot, right easy.
            val canSwipe = reveal && !isNew && grade == null && !busy
            key(idx) {
                FlashCard(
                    word = cur.word, reveal = reveal,
                    onFlip = { if (!isNew && grade == null) revealIdx = if (revealIdx == idx) -1 else idx },
                    onSpeak = { app.tts.speak(cur.word.word) }, onSpeakExample = { app.tts.speak(cur.word.example) },
                    onSwipe = if (canSwipe) ({ dir: Int ->
                        val g = if (dir < 0) Grade.Forgot else Grade.Easy
                        step { app.progress.reviewWord(cur.card!!.key, g); graded[idx] = g }
                    }) else null,
                )
            }
            // The microphone is out of the way until the learner asks for it.
            if (!micOpen) OutlinedButton(colors = appOutlinedColors(), onClick = { micOpen = true }) {
                Icon(Icons.Filled.Mic, null, Modifier.size(18.dp)); Text(" Nói thử")
            } else {
                Text("Nói thử từ này:", style = MaterialTheme.typography.bodyMedium)
                MicButton(listener, allowTyping = false, expected = cur.word.word, beforeStart = { app.tts.stop() }) { r ->
                    heard = r.text
                    spoken = Scoring.bestMatch(cur.word.word, r.alternatives).second.score
                }
            }
            spoken?.let { sc ->
                Text("${Scoring.verdict(sc)} ($sc)", color = scoreColor(sc), fontWeight = FontWeight.SemiBold)
                Text("App nghe được: \"$heard\"", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/** The label of a grade, as the buttons show it. */
fun gradeLabel(g: Grade): String = when (g) { Grade.Forgot -> "Quên"; Grade.Hard -> "Khó"; Grade.Easy -> "Dễ" }

/** A horizontal drag counts as a swipe past this share of the card's width. */
const val SWIPE_SHARE = 0.4f

/** The side of a drag of [dx] px on a card [width] px wide: -1 left, 1 right, 0 when it did not go far enough. */
fun swipeDirection(dx: Float, width: Float): Int = when {
    width <= 0f -> 0
    dx <= -width * SWIPE_SHARE -> -1
    dx >= width * SWIPE_SHARE -> 1
    else -> 0
}

/**
 * A word card that turns over (300 ms around its vertical axis, the face changing at 90 degrees; no animation when the
 * system asks for less motion). The front has the word, its IPA and a speaker; the back the word smaller, the meaning and
 * an example. [onSwipe], when not null, receives -1 or 1 after a drag past [SWIPE_SHARE] of the width: an extra way to grade.
 */
@Composable
private fun FlashCard(
    word: com.hoangnm27.englishdaily.data.Word,
    reveal: Boolean,
    onFlip: () -> Unit,
    onSpeak: () -> Unit,
    onSpeakExample: () -> Unit,
    onSwipe: ((Int) -> Unit)?,
) {
    val app = LocalApp.current
    val reduce by app.platform.reduceMotion.collectAsState()
    val rotation by animateFloatAsState(
        if (reveal) 180f else 0f,
        animationSpec = if (reduce) snap() else tween(300), label = "flip",
    )
    val density = androidx.compose.ui.platform.LocalDensity.current.density
    var drag by remember { mutableFloatStateOf(0f) }
    var width by remember { mutableFloatStateOf(0f) }
    val swipe by androidx.compose.runtime.rememberUpdatedState(onSwipe)
    Box(
        Modifier.fillMaxWidth().onSizeChanged { width = it.width.toFloat() }
            .offset { IntOffset(drag.roundToInt(), 0) }
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragEnd = {
                        val dir = swipeDirection(drag, width)
                        drag = 0f
                        if (dir != 0) swipe?.invoke(dir)
                    },
                    onDragCancel = { drag = 0f },
                ) { _, dx -> if (swipe != null) drag += dx }
            }
            .graphicsLayer { rotationY = rotation; cameraDistance = 12f * density }
            .clickable(role = Role.Button, onClickLabel = if (reveal) "Lật về mặt trước" else "Hiện nghĩa") { onFlip() },
    ) {
        InfoCard(
            if (rotation > 90f) Modifier.graphicsLayer { rotationY = 180f } else Modifier,
        ) {
            if (rotation <= 90f) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(word.word, fontSize = 34.sp, fontWeight = FontWeight.Bold)
                        Text(word.ipa, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    SpeakButton(onClick = onSpeak)
                }
                Text(
                    "Nghĩ ra nghĩa rồi bấm Hiện nghĩa, hoặc chạm vào thẻ.", style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 8.dp),
                )
            } else {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(word.word, fontSize = 22.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    SpeakButton(onClick = onSpeak)
                }
                Text("(${word.pos}) ${word.vi}", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        TappableSentence(word.example)
                        Text(word.exampleVi, style = MaterialTheme.typography.bodyMedium)
                    }
                    SpeakButton(onClick = onSpeakExample)
                }
            }
        }
    }
}

/** Today plus [days], as "dd/MM" in the phone's time zone. */
fun dayMonthIn(days: Int): String {
    val tz = kotlinx.datetime.TimeZone.currentSystemDefault()
    val today = kotlin.time.Instant.fromEpochMilliseconds(com.hoangnm27.englishdaily.data.nowMillis()).toLocalDateTime(tz).date
    val d = today.plus(days, kotlinx.datetime.DateTimeUnit.DAY)
    return com.hoangnm27.englishdaily.ui.twoDigits(d.day) + "/" + com.hoangnm27.englishdaily.ui.twoDigits(d.month.number)
}

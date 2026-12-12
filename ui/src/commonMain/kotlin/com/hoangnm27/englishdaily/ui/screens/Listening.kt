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
import com.hoangnm27.englishdaily.ui.components.TappableSentence
import com.hoangnm27.englishdaily.ui.components.LessonScaffold
import com.hoangnm27.englishdaily.ui.components.LessonActions
import com.hoangnm27.englishdaily.ui.components.MainAction
import com.hoangnm27.englishdaily.ui.components.SecondaryAction
import com.hoangnm27.englishdaily.ui.components.FeedbackPanel
import com.hoangnm27.englishdaily.ui.components.LessonComplete
import com.hoangnm27.englishdaily.ui.components.rememberOnceSaver
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import com.hoangnm27.englishdaily.ui.components.rememberLevelFilter
import com.hoangnm27.englishdaily.ui.components.LevelChips
import com.hoangnm27.englishdaily.ui.components.trackView
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SlowMotionVideo
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import com.hoangnm27.englishdaily.core.Scoring
import com.hoangnm27.englishdaily.ui.platform.Speaker
import com.hoangnm27.englishdaily.ui.components.InfoCard
import com.hoangnm27.englishdaily.ui.components.LocalApp
import com.hoangnm27.englishdaily.ui.components.OptionButton
import com.hoangnm27.englishdaily.ui.components.Pill
import com.hoangnm27.englishdaily.ui.components.Screen
import com.hoangnm27.englishdaily.ui.components.SpeakButton
import com.hoangnm27.englishdaily.ui.components.WordMarks
import com.hoangnm27.englishdaily.ui.components.scoreColor
import com.hoangnm27.englishdaily.ui.theme.Good
import kotlinx.coroutines.launch

/**
 * Reads sentences one after another. "A: " / "B: " speaker tags are not read aloud; each speaker gets
 * a voice of their own so a dialogue can be followed by ear.
 */
fun Speaker.playAll(lines: List<String>, slow: Boolean = false, i: Int = 0) {
    if (i >= lines.size) return
    speak(stripSpeaker(lines[i]), slow, speaker = speakerOf(lines[i])) { playAll(lines, slow, i + 1) }
}

private val speakerTag = Regex("^([A-Z]):\\s*")

fun stripSpeaker(s: String) = s.replace(speakerTag, "")

/** 0 for "A: ...", 1 for "B: ...", null when the line has no speaker tag. */
fun speakerOf(s: String): Int? = speakerTag.find(s)?.groupValues?.get(1)?.let { it[0] - 'A' }

/** Reads one script line in its speaker's voice. */
fun Speaker.speakLine(line: String, slow: Boolean = false) = speak(stripSpeaker(line), slow, speaker = speakerOf(line))

@Composable
fun ListeningListScreen(back: () -> Unit, go: (String) -> Unit) {
    val app = LocalApp.current
    var lvl by rememberLevelFilter()
    val howTo = rememberHowTo("listen")
    val done by app.progress.lessons.collectAsState(initial = null)
    val best = done?.associate { it.id to it.bestScore }
    val tv = trackView(app.content.listening) { it.tracks }
    val shown = tv.items.filter { lvl == null || it.level == lvl }
    Screen("Nghe chép chính tả", back) { pad ->
        LazyColumn(
            Modifier.fillMaxSize().padding(pad),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                HowToCard(howTo, "5 bước nghe chép chính tả") {
                    Text(
                        "B1: Đọc hiểu script (dùng từ điển được)\nB2: Nghe đi nghe lại tới khi hiểu toàn bài\n" +
                            "B3: Chép từng câu, không nhìn script - chỗ nào không chép được thì bỏ trống\n" +
                            "B4: Nghe lại với script, kiểm tra và sửa lỗi\nB5: Chép lại tới khi đúng hết",
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
            tv.chips?.let { item { it() } }
            item { LevelChips(lvl, { lvl = it }, tv.items.groupingBy { it.level }.eachCount()) }
            best?.let { b -> item { ListProgressHeader(doneCount(shown.map { it.id }, b), shown.size) } }
            items(shown, key = { it.id }) { u ->
                StateRow(
                    u.title, best?.let { rowState(ListKind.Listening, u.id, it) }, onClick = { go("listen/${u.id}") },
                    details = listOf(u.titleVi, u.level),
                ) {
                    Pill(u.level, levelColor(u.level))
                    Text(u.title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 4.dp))
                    Text(u.titleVi, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

@Composable
fun DictationScreen(id: String, back: () -> Unit, goNext: (String) -> Unit) {
    val app = LocalApp.current
    val u = app.content.listening.first { it.id == id }
    val lines = u.sentences.map { stripSpeaker(it) }
    var step by remember(id) { mutableIntStateOf(1) } // 1-5, 6 = finished
    var qIdx by remember(id) { mutableIntStateOf(0) }
    var qSel by remember(id) { mutableStateOf<String?>(null) }
    var qPick by remember(id) { mutableStateOf<String?>(null) }
    var sIdx by remember(id) { mutableIntStateOf(0) }
    val typed = remember(id) { mutableStateMapOf<Int, String>() }
    var input by remember(id) { mutableStateOf("") }
    val firstScores = remember(id) { mutableStateMapOf<Int, Int>() }
    val redo = remember(id) { mutableStateListOf<Int>() }
    var redoInput by remember(id) { mutableStateOf("") }
    var redoResult by remember(id) { mutableStateOf<Int?>(null) }
    val avg = if (firstScores.isEmpty()) 0 else firstScores.values.average().toInt()
    // The lesson is saved once, when step 4 ends: the first-pass score is final there and step 5 does not change it.
    val saver = rememberOnceSaver(id)

    if (step >= 6 || (step == 5 && redo.isEmpty())) {
        LessonComplete(
            title = "Xong bài nghe", xp = 10, score = "$avg%", taskId = "listen", saved = saver.done,
            goNext = goNext, onDone = back,
        ) {
            Text(
                if (redo.isEmpty()) "Đã chép đúng mọi câu. Bài sau sẽ khó hơn một chút." else "Điểm tính theo lần chép đầu. Câu dưới 60% đã vào sổ lỗi.",
                style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth(),
            )
        }
        return
    }

    val dictationKeyboard = KeyboardOptions(capitalization = KeyboardCapitalization.None, autoCorrectEnabled = false, imeAction = ImeAction.Done)
    LessonScaffold(
        title = u.title,
        progress = (step - 1) / 5f,
        progressLabel = "Bước $step/5",
        dirty = step >= 3 && (typed.isNotEmpty() || input.isNotBlank()) && step < 5,
        onExit = back,
        bottomBar = {
            when (step) {
                1 -> LessonActions { MainAction("Đã hiểu - sang bước 2") { step = 2 } }
                2 -> if (qIdx < u.questions.size) {
                    val q = u.questions[qIdx]
                    val pick = qPick
                    if (pick != null) FeedbackPanel(
                        correct = pick == q.answer, title = if (pick == q.answer) "Chính xác!" else "Chưa đúng",
                        actionText = "Tiếp", onAction = { qPick = null; qSel = null; qIdx++ },
                    ) { if (pick != q.answer) Text("Đáp án: ${q.answer}", style = MaterialTheme.typography.titleMedium) }
                    else LessonActions { MainAction("Kiểm tra", enabled = qSel != null) { qPick = qSel } }
                } else LessonActions { MainAction("Sang bước 3 - chép chính tả") { step = 3 } }
                3 -> LessonActions {
                    if (sIdx > 0) SecondaryAction("Câu trước") { typed[sIdx] = input; sIdx--; input = typed[sIdx].orEmpty() }
                    MainAction(if (sIdx + 1 >= lines.size) "Xong - sang bước 4" else "Câu tiếp") {
                        typed[sIdx] = input
                        firstScores[sIdx] = Scoring.match(lines[sIdx], input).score
                        if (sIdx + 1 >= lines.size) { input = ""; step = 4 } else { sIdx++; input = typed[sIdx].orEmpty(); app.tts.speakLine(u.sentences[sIdx]) }
                    }
                }
                4 -> LessonActions {
                    MainAction("Lưu và sang bước 5") {
                        val weak = lines.indices.filter { (firstScores[it] ?: 0) < 60 }.map { typed[it].orEmpty().ifBlank { "(bỏ trống)" } to lines[it] }
                        val score = avg
                        saver.run {
                            weak.forEach { (given, right) -> app.progress.logError("listening", given, right, "Câu nghe chưa ra") }
                            app.progress.completeLesson(u.id, "listening", score, 10, "listen")
                        }
                        redo.clear(); redo.addAll(lines.indices.filter { (firstScores[it] ?: 0) < 100 })
                        step = 5
                    }
                }
                else -> LessonActions {
                    val i = redo.first()
                    val r = redoResult
                    if (r != null && r < 100) SecondaryAction("Để sau") { redo.removeAt(0); redo.add(i); redoInput = ""; redoResult = null }
                    else SecondaryAction("Dừng ở đây") { step = 6 }
                    MainAction("Kiểm tra", enabled = redoInput.isNotBlank()) {
                        val sc = Scoring.match(lines[i], redoInput).score
                        redoResult = sc
                        if (sc == 100) { redo.removeAt(0); redoInput = ""; redoResult = null }
                    }
                }
            }
        },
    ) {
        when (step) {
            1 -> {
                Text("Bước 1 - Đọc hiểu script", style = MaterialTheme.typography.titleLarge)
                Text("Đọc kỹ. Bấm loa để nghe cả câu, bấm vào một chữ để nghe riêng chữ đó.", style = MaterialTheme.typography.bodyMedium)
                u.sentences.forEach { s ->
                    InfoCard {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            TappableSentence(s, Modifier.weight(1f))
                            SpeakButton { app.tts.speakLine(s) }
                        }
                    }
                }
            }
            2 -> {
                Text("Bước 2 - Nghe đi nghe lại", style = MaterialTheme.typography.titleLarge)
                Text("Không nhìn script. Nghe tới khi hiểu toàn bài rồi trả lời câu hỏi.", style = MaterialTheme.typography.bodyMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SpeakButton(Icons.Filled.PlayArrow, "Cả bài") { app.tts.playAll(u.sentences) }
                    SpeakButton(Icons.Filled.SlowMotionVideo, "Chậm") { app.tts.playAll(u.sentences, slow = true) }
                }
                if (qIdx < u.questions.size) {
                    val q = u.questions[qIdx]
                    Text("Câu hỏi ${qIdx + 1}/${u.questions.size}: ${q.q}", style = MaterialTheme.typography.titleMedium)
                    Column(Modifier.selectableGroup()) { q.options.forEach { o ->
                        OptionButton(
                            o, enabled = qPick == null, selected = o == (qPick ?: qSel),
                            state = when { qPick == null -> null; o == q.answer -> true; o == qPick -> false; else -> null },
                        ) { qSel = o }
                    } }
                } else Text("Xong câu hỏi. Sang bước chép chính tả.", style = MaterialTheme.typography.bodyLarge)
            }
            3 -> {
                Text("Bước 3 - Chép từng câu (${sIdx + 1}/${lines.size})", style = MaterialTheme.typography.titleLarge)
                Text("Không nhìn script. Chỗ nào không chép được thì bỏ trống hoặc chép đại.", style = MaterialTheme.typography.bodyMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SpeakButton(Icons.AutoMirrored.Filled.VolumeUp, "Nghe câu") { app.tts.speakLine(u.sentences[sIdx]) }
                    SpeakButton(Icons.Filled.SlowMotionVideo, "Chậm") { app.tts.speakLine(u.sentences[sIdx], slow = true) }
                }
                OutlinedTextField(
                    input, studyInput { input = it }, modifier = Modifier.fillMaxWidth(), label = { Text("Gõ những gì nghe được") }, minLines = 2,
                    keyboardOptions = dictationKeyboard,
                )
            }
            4 -> {
                Text("Bước 4 - So với script, sửa lỗi", style = MaterialTheme.typography.titleLarge)
                Text("Xanh: chép đúng. Đỏ: thiếu hoặc sai. Bấm câu để nghe lại, bấm một chữ để nghe chữ đó.", style = MaterialTheme.typography.bodyMedium)
                lines.forEachIndexed { i, l ->
                    val m = Scoring.match(l, typed[i].orEmpty())
                    InfoCard(onClick = { app.tts.speakLine(u.sentences[i]) }) {
                        Row { Text("${m.score}%", color = scoreColor(m.score), fontWeight = FontWeight.Bold) }
                        WordMarks(m.marks)
                        if (typed[i].orEmpty().isNotBlank()) Text("Bạn chép: ${typed[i]}", style = MaterialTheme.typography.bodyMedium)
                    }
                }
                Text("Điểm lần đầu: $avg%", style = MaterialTheme.typography.titleMedium, color = scoreColor(avg))
            }
            else -> {
                val i = redo.first()
                Text("Bước 5 - Chép lại câu chưa đúng (còn ${redo.size} câu)", style = MaterialTheme.typography.titleLarge)
                Text("Kết quả đã được lưu. Bước này để luyện thêm, dừng lúc nào cũng được.", style = MaterialTheme.typography.bodyMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SpeakButton(Icons.AutoMirrored.Filled.VolumeUp, "Nghe") { app.tts.speakLine(u.sentences[i]) }
                    SpeakButton(Icons.Filled.SlowMotionVideo, "Chậm") { app.tts.speakLine(u.sentences[i], slow = true) }
                }
                OutlinedTextField(
                    redoInput, studyInput { redoInput = it; redoResult = null }, modifier = Modifier.fillMaxWidth(), minLines = 2,
                    label = { Text("Chép lại") }, keyboardOptions = dictationKeyboard,
                )
                redoResult?.let { WordMarks(Scoring.match(lines[i], redoInput).marks) }
            }
        }
    }
}

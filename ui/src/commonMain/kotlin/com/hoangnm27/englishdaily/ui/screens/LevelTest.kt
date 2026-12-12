package com.hoangnm27.englishdaily.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hoangnm27.englishdaily.core.Scoring
import com.hoangnm27.englishdaily.data.LevelTest
import com.hoangnm27.englishdaily.data.PlacementQ
import com.hoangnm27.englishdaily.data.SpeakPrompt
import com.hoangnm27.englishdaily.ui.components.InfoCard
import com.hoangnm27.englishdaily.ui.components.LocalApp
import com.hoangnm27.englishdaily.ui.components.MicButton
import com.hoangnm27.englishdaily.ui.components.OptionButton
import com.hoangnm27.englishdaily.ui.components.Screen
import com.hoangnm27.englishdaily.ui.components.SpeakButton
import com.hoangnm27.englishdaily.ui.components.StepProgress
import com.hoangnm27.englishdaily.ui.components.latencyText
import com.hoangnm27.englishdaily.ui.components.rememberListener
import com.hoangnm27.englishdaily.ui.components.scoreColor
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val levelWeight = mapOf("A1" to 1, "A2" to 2, "B1" to 3, "B2" to 4, "C1" to 5)

/** Weighted score: harder questions count more. 0..100 */
private fun weighted(qs: List<PlacementQ>, ok: Set<String>): Int {
    val total = qs.sumOf { levelWeight[it.level] ?: 1 }
    if (total == 0) return 0
    return qs.filter { it.id in ok }.sumOf { levelWeight[it.level] ?: 1 } * 100 / total
}

fun cefrOf(score: Int): String = when {
    score < 20 -> "A1"
    score < 40 -> "A2"
    score < 60 -> "B1"
    score < 80 -> "B2"
    else -> "C1"
}

/** Speaking score from a spoken answer: length, variety and reaction time. */
fun speakingScore(text: String, latencyMs: Long, hesitationSec: Int): Int {
    val w = Scoring.words(text)
    // A short full sentence (7-8 words) is a good A2 answer: it should land around 75, not 50.
    val base = minOf(60, w.size * 8) + minOf(25, w.toSet().size * 3)
    val penalty = if (latencyMs > hesitationSec * 1000L) 15 else 0
    val bonus = if (latencyMs in 1..2500) 15 else 0
    return (base - penalty + bonus).coerceIn(0, 100)
}

@Composable
fun LevelTestScreen(kind: String, onDone: () -> Unit) {
    val app = LocalApp.current
    val scope = rememberCoroutineScope()
    val listener = rememberListener()
    val placement = app.content.placement
    val questions = remember {
        if (kind == "placement") placement.questions
        else placement.questions.groupBy { it.skill }.flatMap { (_, l) -> l.groupBy { it.level }.flatMap { (_, x) -> x.shuffled().take(2) } }.shuffled()
    }
    val speakPrompts: List<SpeakPrompt> = remember {
        if (kind == "placement") placement.speaking.groupBy { it.level }.map { it.value.first() }
        else placement.speaking.shuffled().take(2)
    }
    var idx by remember { mutableIntStateOf(0) }
    var chosen by remember { mutableStateOf<String?>(null) }
    val correct = remember { mutableStateListOf<String>() }
    val speakScores = remember { mutableStateListOf<Int>() }
    var lastSpoken by remember { mutableStateOf<String?>(null) }
    var result by remember { mutableStateOf<LevelTest?>(null) }
    val total = questions.size + speakPrompts.size

    Screen(if (kind == "placement") "Kiểm tra trình độ" else "Kiểm tra tuần") { pad ->
        Column(
            Modifier.fillMaxSize().padding(pad).padding(16.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            val r = result
            if (r != null) {
                ResultView(r, kind, onDone)
                return@Column
            }
            StepProgress(minOf(idx, total), total)
            if (idx < questions.size) {
                val q = questions[idx]
                LaunchedEffect(q.id) { if (q.audio.isNotBlank()) { delay(300); app.tts.speak(q.audio) } }
                Text(
                    when (q.skill) { "grammar" -> "Ngữ pháp"; "vocab" -> "Từ vựng"; else -> "Nghe" } + " - ${q.level}",
                    style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary,
                )
                if (q.audio.isNotBlank()) {
                    Row2 {
                        SpeakButton(Icons.AutoMirrored.Filled.VolumeUp, "Nghe lại") { app.tts.speak(q.audio) }
                        SpeakButton(Icons.AutoMirrored.Filled.VolumeUp, "Nghe chậm") { app.tts.speak(q.audio, slow = true) }
                    }
                }
                Text(q.prompt, style = MaterialTheme.typography.titleLarge)
                q.options.forEach { o ->
                    OptionButton(
                        o,
                        state = when { chosen == null -> null; o == q.answer -> true; o == chosen -> false; else -> null },
                        enabled = chosen == null,
                    ) {
                        chosen = o
                        if (o == q.answer) correct += q.id
                        scope.launch { delay(700); chosen = null; idx++ }
                    }
                }
                TextButton(onClick = { idx++ }) { Text("Không biết - bỏ qua") }
            } else if (idx < total) {
                val sp = speakPrompts[idx - questions.size]
                Text("Nói - ${sp.level}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                Text(sp.prompt, style = MaterialTheme.typography.titleLarge)
                Text("Trả lời bằng giọng nói, càng nhiều câu càng tốt. Không cần hoàn hảo.", style = MaterialTheme.typography.bodyMedium)
                LaunchedEffect(sp.prompt) { app.tts.speak(sp.prompt) }
                MicButton(listener, beforeStart = { app.tts.stop() }) { res ->
                    val s = speakingScore(res.text, res.latencyMs, 5)
                    speakScores += s
                    lastSpoken = "\"${res.text}\"  (phản xạ ${latencyText(res.latencyMs)})"
                    scope.launch {
                        app.progress.logSpeech("test", sp.prompt, res.text, s, res.latencyMs)
                        delay(1500)
                        lastSpoken = null
                        idx++
                    }
                }
                lastSpoken?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
                TextButton(onClick = {
                    speakScores += 0
                    idx++
                }) { Text("Bỏ qua") }
            } else {
                LaunchedEffect(Unit) { result = finish(app, kind, questions, correct.toSet(), speakScores) }
            }
        }
    }
}

private suspend fun finish(
    app: com.hoangnm27.englishdaily.ui.platform.AppServices,
    kind: String,
    questions: List<PlacementQ>,
    ok: Set<String>,
    speak: List<Int>,
): LevelTest {
    fun skill(s: String) = weighted(questions.filter { it.skill == s }, ok)
    val g = skill("grammar"); val v = skill("vocab"); val l = skill("listening")
    val s = if (speak.isEmpty()) 0 else speak.average().toInt()
    val overall = (g + v + l + s) / 4
    val t = LevelTest(kind = kind, cefr = cefrOf(overall), grammar = g, vocab = v, listening = l, speaking = s)
    app.progress.saveTest(t)
    app.prefs.update { it.copy(level = t.cefr) }
    app.progress.addXp(30, if (kind == "weekly") "weekly" else null)
    return t
}

@Composable
private fun ResultView(r: LevelTest, kind: String, onDone: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
        Text("Trình độ hiện tại", style = MaterialTheme.typography.titleMedium)
        Text(r.cefr, fontSize = 64.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
        Text(
            when (r.cefr) {
                "A1" -> "Mới bắt đầu - đi đúng lộ trình: phát âm trước, rồi ngữ pháp và từ vựng cơ bản."
                "A2" -> "Sơ cấp - hiểu câu đơn giản. Tập trung phản xạ nói và nghe chép chính tả."
                "B1" -> "Trung cấp - giao tiếp được. Tăng tốc độ phản xạ và độ tự nhiên."
                "B2" -> "Khá - nói trôi chảy chuyện công việc. Luyện thương lượng, phản biện, diễn đạt sắc thái."
                else -> "Thành thạo - luyện diễn đạt tinh tế, nói trước nhóm, xử lý tình huống khó với AI tutor."
            },
            textAlign = TextAlign.Center, style = MaterialTheme.typography.bodyLarge,
        )
    }
    Spacer(Modifier.height(8.dp))
    InfoCard {
        listOf("Ngữ pháp" to r.grammar, "Từ vựng" to r.vocab, "Nghe" to r.listening, "Nói" to r.speaking).forEach { (n, v) ->
            SkillBar(n, v)
        }
    }
    Button(onClick = onDone, modifier = Modifier.fillMaxWidth()) { Text(if (kind == "placement") "Vào học ngày 1" else "Xong") }
}

@Composable
fun SkillBar(name: String, value: Int) {
    Column(Modifier.padding(vertical = 4.dp)) {
        androidx.compose.foundation.layout.Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(name); Text("$value", color = scoreColor(value), fontWeight = FontWeight.SemiBold)
        }
        androidx.compose.material3.LinearProgressIndicator(
            progress = { value / 100f }, color = scoreColor(value),
            modifier = Modifier.fillMaxWidth().height(8.dp).padding(top = 2.dp),
        )
    }
}

@Composable
fun Row2(content: @Composable () -> Unit) {
    androidx.compose.foundation.layout.Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { content() }
}

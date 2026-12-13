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
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import com.hoangnm27.englishdaily.ui.components.CardStyle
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
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.material3.Surface
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import com.hoangnm27.englishdaily.data.PlanTask
import com.hoangnm27.englishdaily.data.nowMillis
import com.hoangnm27.englishdaily.ui.PlatformBackHandler
import com.hoangnm27.englishdaily.ui.components.rememberExitGuard
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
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

/** What the exit dialog of a test says: nothing is stored, so leaving means doing the test again. */
const val TEST_EXIT_TEXT = "Kết quả chưa lưu - làm lại từ đầu lần sau."

@Composable
fun LevelTestScreen(kind: String, onBack: () -> Unit, onDone: () -> Unit) {
    val app = LocalApp.current
    val scope = rememberCoroutineScope()
    val listener = rememberListener()
    val placement = app.content.placement
    // Saved with the instance state: Android may kill the process while the learner is in another app, and the weekly
    // test must come back with the same shuffled questions, prompts and answers (v3.20.0 plan, item 4).
    var tp by rememberSaveable(kind, stateSaver = TestProgress.Saver) { mutableStateOf(TestProgress.start(kind, placement, nowMillis())) }
    val byId = remember(placement) { placement.questions.associateBy { it.id } }
    val questions = remember(tp.questionIds) { tp.questionIds.mapNotNull { byId[it] } }
    val idx = tp.idx
    val total = tp.total
    var chosen by remember { mutableStateOf<String?>(null) }
    var lastSpoken by remember { mutableStateOf<String?>(null) }
    var pending by remember { mutableStateOf<Job?>(null) }
    fun cancelPending() { pending?.cancel(); pending = null; chosen = null; lastSpoken = null }

    val dirty = idx > 0 && !tp.finished
    val exit = rememberExitGuard(dirty, onBack, TEST_EXIT_TEXT, title = "Thoát bài kiểm tra?")
    // Before the first answer there is nothing to lose, so the system back goes straight out.
    PlatformBackHandler(enabled = !dirty) { onBack() }

    Screen(if (kind == "placement") "Kiểm tra trình độ" else "Kiểm tra tuần", onBack = exit) { pad ->
        Column(
            Modifier.fillMaxSize().padding(pad).padding(16.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (tp.finished) {
                val computed = remember(tp.results) { resultOf(kind, questions, tp.correctIds(), tp.speakScores()) }
                // Idempotent: after a restore only a test with no saved row since startedAt is written, and the 30 XP with it.
                // The write runs on the app's scope, so leaving the screen during "Đang lưu" cannot cancel it and lose the XP and the level.
                LaunchedEffect(Unit) {
                    if (tp.phase == TestPhase.Answering) tp = tp.withPhase(TestPhase.Saving)
                    val write = app.scope.async {
                        if (shouldPersist(app.progress.tests.first(), kind, tp.startedAt)) persist(app, kind, computed)
                    }
                    write.await()
                    tp = tp.withPhase(TestPhase.Saved)
                }
                if (tp.phase == TestPhase.Saved) ResultView(computed, kind, onDone)
                else Text("Đang lưu kết quả...", style = MaterialTheme.typography.bodyMedium)
                return@Column
            }
            StepProgress(minOf(idx, total), total, onPrev = { cancelPending(); tp = tp.back() })
            if (tp.inQuestions) {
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
                Column(Modifier.selectableGroup()) { q.options.forEach { o ->
                    OptionButton(
                        o,
                        state = when { chosen == null -> null; o == q.answer -> true; o == chosen -> false; else -> null },
                        enabled = chosen == null,
                        selected = o == chosen,
                    ) {
                        chosen = o
                        val right = o == q.answer
                        // A right pick moves on after 700 ms; a wrong one holds 1.5 s so the learner can read the answer.
                        pending = scope.launch { delay(if (right) 700 else 1500); tp = tp.answer(right); chosen = null; pending = null }
                    }
                } }
                if (chosen != null && chosen != q.answer) Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer, contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
                ) { Text("Đáp án: ${q.answer}", Modifier.padding(12.dp), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold) }
                TextButton(onClick = { cancelPending(); tp = tp.skip() }) { Text("Không biết - bỏ qua") }
            } else {
                val promptText = tp.promptTexts[idx - tp.questionIds.size]
                val sp = placement.speaking.firstOrNull { it.prompt == promptText }
                Text("Nói - ${sp?.level ?: ""}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                Text(promptText, style = MaterialTheme.typography.titleLarge)
                Text("Trả lời bằng giọng nói, càng nhiều câu càng tốt. Không cần hoàn hảo.", style = MaterialTheme.typography.bodyMedium)
                LaunchedEffect(promptText) { app.tts.speak(promptText) }
                MicButton(listener, enabled = pending == null, beforeStart = { app.tts.stop() }) { res ->
                    val s = speakingScore(res.text, res.latencyMs, 5)
                    lastSpoken = "\"${res.text}\"  (phản xạ ${latencyText(res.latencyMs)})"
                    pending = scope.launch {
                        app.progress.logSpeech("test", promptText, res.text, s, res.latencyMs)
                        delay(1500)
                        tp = tp.speak(s)
                        lastSpoken = null
                        pending = null
                    }
                }
                lastSpoken?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
                TextButton(onClick = { cancelPending(); tp = tp.skip() }) { Text("Bỏ qua") }
            }
        }
    }
}

/** The result of a test from its answers: weighted skill scores, the average and the CEFR letter. */
fun resultOf(kind: String, questions: List<PlacementQ>, ok: Set<String>, speak: List<Int>): LevelTest {
    fun skill(s: String) = weighted(questions.filter { it.skill == s }, ok)
    val g = skill("grammar"); val v = skill("vocab"); val l = skill("listening")
    val s = if (speak.isEmpty()) 0 else speak.average().toInt()
    val overall = (g + v + l + s) / 4
    return LevelTest(kind = kind, cefr = cefrOf(overall), grammar = g, vocab = v, listening = l, speaking = s)
}

private suspend fun persist(app: com.hoangnm27.englishdaily.ui.platform.AppServices, kind: String, t: LevelTest) {
    app.progress.saveTest(t)
    app.prefs.update { it.copy(level = t.cefr) }
    app.progress.addXp(30, if (kind == "weekly") "weekly" else null)
}

@Composable
private fun ResultView(r: LevelTest, kind: String, onDone: () -> Unit) {
    val app = LocalApp.current
    val reduce by app.platform.reduceMotion.collectAsState()
    // The letter and the bars come in over 600 ms; with reduce motion on they are simply there.
    val reveal = remember { Animatable(if (reduce) 1f else 0f) }
    LaunchedEffect(Unit) { if (!reduce) reveal.animateTo(1f, tween(600)) }
    val f = reveal.value
    val plan by produceState<List<PlanTask>?>(null) { value = app.progress.plan().first() }
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
        Text("Trình độ hiện tại", style = MaterialTheme.typography.titleMedium)
        Text(
            r.cefr, fontSize = 64.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.graphicsLayer { alpha = f; scaleX = 0.8f + 0.2f * f; scaleY = 0.8f + 0.2f * f },
        )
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
    InfoCard(style = CardStyle.Elevated) {
        listOf("Ngữ pháp" to r.grammar, "Từ vựng" to r.vocab, "Nghe" to r.listening, "Nói" to r.speaking).forEach { (n, v) ->
            SkillBar(n, v, fraction = f)
        }
    }
    plan?.let { p -> Text(todayLine(p), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center) }
    Button(onClick = onDone, modifier = Modifier.fillMaxWidth()) { Text(if (kind == "placement") "Vào học ngày 1" else "Xong") }
}

/** "Hôm nay: 5 bài, 30 phút" from today's plan. */
fun todayLine(plan: List<PlanTask>): String = "Hôm nay: ${plan.size} bài, ${plan.sumOf { it.minutes }} phút"

@Composable
fun SkillBar(name: String, value: Int, fraction: Float = 1f) {
    Column(Modifier.padding(vertical = 4.dp)) {
        androidx.compose.foundation.layout.Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(name); Text("${(value * fraction).toInt()}", color = scoreColor(value), fontWeight = FontWeight.SemiBold)
        }
        androidx.compose.material3.LinearProgressIndicator(
            progress = { value / 100f * fraction }, color = scoreColor(value),
            modifier = Modifier.fillMaxWidth().height(8.dp).padding(top = 2.dp),
        )
    }
}

@Composable
fun Row2(content: @Composable () -> Unit) {
    androidx.compose.foundation.layout.Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { content() }
}

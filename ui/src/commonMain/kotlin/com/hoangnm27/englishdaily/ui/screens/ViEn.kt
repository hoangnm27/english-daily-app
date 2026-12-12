package com.hoangnm27.englishdaily.ui.screens

import com.hoangnm27.englishdaily.ui.theme.levelColor
import com.hoangnm27.englishdaily.ui.components.LessonScaffold
import com.hoangnm27.englishdaily.ui.components.LessonActions
import com.hoangnm27.englishdaily.ui.components.LocalSnackbar
import com.hoangnm27.englishdaily.ui.components.MainAction
import com.hoangnm27.englishdaily.ui.components.SecondaryAction
import com.hoangnm27.englishdaily.ui.components.LessonComplete
import com.hoangnm27.englishdaily.ui.components.SpokenFeedback
import com.hoangnm27.englishdaily.ui.components.rememberOnceSaver
import com.hoangnm27.englishdaily.ui.components.stepLabel
import androidx.compose.runtime.key
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.text.style.TextAlign
import com.hoangnm27.englishdaily.ui.theme.Warn
import com.hoangnm27.englishdaily.ui.theme.Good
import com.hoangnm27.englishdaily.ui.components.rememberExitGuard
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import com.hoangnm27.englishdaily.core.MatchResult
import com.hoangnm27.englishdaily.core.Scoring
import com.hoangnm27.englishdaily.data.Cefr
import com.hoangnm27.englishdaily.data.HiddenItem
import com.hoangnm27.englishdaily.data.Phrase
import com.hoangnm27.englishdaily.data.Profile
import com.hoangnm27.englishdaily.ui.components.InfoCard
import com.hoangnm27.englishdaily.ui.components.LocalApp
import com.hoangnm27.englishdaily.ui.components.MicButton
import com.hoangnm27.englishdaily.ui.components.Pill
import com.hoangnm27.englishdaily.ui.components.Screen
import com.hoangnm27.englishdaily.ui.components.SpeakButton
import com.hoangnm27.englishdaily.ui.components.StepProgress
import com.hoangnm27.englishdaily.ui.components.WordMarks
import com.hoangnm27.englishdaily.ui.components.latencyText
import com.hoangnm27.englishdaily.ui.components.rememberListener
import com.hoangnm27.englishdaily.ui.components.scoreColor
import com.hoangnm27.englishdaily.ui.theme.RetroTeal
import kotlinx.coroutines.launch

/**
 * Vietnamese -> English reflex: see a Vietnamese sentence, say it in English at once, compare with a
 * real English sentence. Sentences are Tatoeba pairs (CC BY 2.0 FR); authors are shown under each one.
 */
@Composable
fun ViEnScreen(back: () -> Unit, goNext: (String) -> Unit) {
    val app = LocalApp.current
    val scope = rememberCoroutineScope()
    val profile by app.prefs.profile.collectAsState(initial = Profile())
    val listener = rememberListener()
    val hidden by app.db.dao().hiddenKeys("phrase").collectAsState(initial = emptyList())
    val snackbar = LocalSnackbar.current
    // A hide the learner can still undo: written only when its snackbar closes, "Tiếp" is pressed or the screen is left.
    var pending by remember { mutableStateOf(PendingHide<HiddenItem>()) }
    var hiddenAt by remember { mutableIntStateOf(-1) }       // the index of the phrase hidden last
    var hiddenLast by remember { mutableStateOf(false) }     // that phrase was the last of the round: stay on it, inline undo
    fun write(item: HiddenItem) { app.scope.launch { app.db.dao().hide(item) } }
    fun commit() { val (next, item) = pending.commit(); pending = next; item?.let(::write) }
    DisposableEffect(Unit) { onDispose { commit() } }
    val bank = app.content.phrasebank.phrases.filter { "phrase:${it.enId}" !in hidden && "phrase:${it.enId}" != pending.pending?.key }
    // Mostly sentences at the learner's level (the bank tops out at B1), a few easier ones for warm-up.
    fun round(level: String): List<Phrase> {
        val r = minOf(Cefr.rank(level), Cefr.rank("B1"))
        val top = bank.filter { Cefr.rank(it.level) == r }.shuffled()
        val lower = bank.filter { Cefr.rank(it.level) < r }.shuffled()
        val pick = if (lower.isEmpty()) top.take(10) else lower.take(3) + top.take(7)
        return pick.ifEmpty { bank.shuffled().take(10) }
    }
    var queue by remember { mutableStateOf(emptyList<Phrase>()) }
    var idx by remember { mutableIntStateOf(0) }
    var result by remember { mutableStateOf<Pair<String, MatchResult>?>(null) }
    var latency by remember { mutableStateOf(0L) }
    var audioNote by remember { mutableStateOf("") }
    var round by remember { mutableIntStateOf(0) } // "Thêm 10 câu" starts a new round, which pays again as before
    // Answer per sentence (heard, match, latency), so going back shows it and redoing replaces it.
    val answers = remember { mutableStateMapOf<Int, Triple<String, MatchResult, Long>>() }
    val scores = answers.values.map { it.second.score }
    LaunchedEffect(profile.level) { if (scores.isEmpty() && result == null) { queue = round(profile.level); idx = 0 } }
    // The real-voice clip must stop on every way out, also when Back is not guarded (nothing answered yet).
    DisposableEffect(Unit) { onDispose { app.audio.stop() } }
    val show = { i: Int -> result = answers[i]?.let { it.first to it.second }; latency = answers[i]?.third ?: 0L }

    // Created outside the completion branch: a branch that leaves and comes back must not get a fresh saver and pay again.
    val saver = rememberOnceSaver(round)
    if (queue.isNotEmpty() && idx >= queue.size) {
        val avg = if (scores.isEmpty()) 0 else scores.average().toInt()
        LaunchedEffect(saver) { app.audio.stop(); saver.run { app.progress.addXp(10) } }
        // On the completion screen the last hide is final: close its snackbar, which writes it.
        LaunchedEffect(Unit) { snackbar.dismiss(); commit() }
        LessonComplete(
            title = "Xong ${answers.size} câu", xp = 10, score = "$avg%", taskId = null, saved = saver.done,
            goNext = goNext, onDone = back,
            onRetry = { queue = round(profile.level); idx = 0; answers.clear(); result = null; round++ }, retryText = "Thêm 10 câu",
        ) {
            Text("Câu dưới 60% đã vào sổ lỗi để ôn lại.", style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        }
        return
    }

    val n = queue.size
    val p = queue.getOrNull(idx)
    LessonScaffold(
        title = "Phản xạ Việt sang Anh", progress = if (n == 0) null else idx.toFloat() / n,
        progressLabel = if (n == 0) null else stepLabel(idx, n),
        dirty = answers.isNotEmpty() || result != null || hiddenLast, onExit = back,
        bottomBar = {
            val r = result
            if (hiddenLast) LessonActions { MainAction("Tiếp") { commit(); hiddenLast = false; idx++ } }
            else if (p != null && r != null) key(idx) {
                SpokenFeedback(
                    title = "Ý chính ${r.second.score}%", score = r.second.score, heard = r.first,
                    actionText = "Tiếp", onAction = { audioNote = ""; app.audio.stop(); idx++; show(idx) },
                    onSecondary = { answers.remove(idx); result = null },
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Pill("Phản xạ ${latencyText(latency)}", if (latency > profile.hesitationSec * 1000L) Warn else Good)
                    }
                    WordMarks(r.second.marks)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Một cách nói: ", fontWeight = FontWeight.SemiBold)
                        Text(p.en, modifier = Modifier.weight(1f))
                        SpeakButton { app.tts.speak(p.en) }
                    }
                    if (p.audioBy.isNotEmpty()) TextButton(onClick = {
                        app.tts.stop()
                        scope.launch { audioNote = if (app.audio.playTatoeba(p.enId)) "" else "Cần mạng cho lần nghe đầu, sau đó nghe offline." }
                    }) { Text("Giọng người thật") }
                    if (audioNote.isNotEmpty()) Text(audioNote)
                    Text("Không cần giống từng chữ: nói đúng ý, người nghe hiểu là đạt.")
                }
            } else if (idx > 0) LessonActions {
                SecondaryAction("Câu trước") { idx--; audioNote = ""; app.audio.stop(); show(idx) }
            }
        },
    ) {
        if (p == null) return@LessonScaffold
        if (hiddenLast) {
            InfoCard {
                Text(p.vi, fontSize = 24.sp, modifier = Modifier.padding(bottom = 6.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("Đã ẩn câu", style = MaterialTheme.typography.titleMedium)
                TextButton(onClick = { pending = pending.undo(); hiddenLast = false; show(idx) }) { Text("Hoàn tác") }
            }
            return@LessonScaffold
        }
        Text("Nói câu này bằng tiếng Anh - ngay, không cần hoàn hảo", style = MaterialTheme.typography.labelLarge)
        InfoCard {
            Pill(p.level, levelColor(p.level))
            Text(p.vi, fontSize = 24.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 6.dp))
        }
        MicButton(listener, enabled = result == null, beforeStart = { app.tts.stop() }) { res ->
            val (heard, m) = Scoring.bestMatch(p.en, res.alternatives.ifEmpty { listOf(res.text) })
            result = heard to m
            latency = res.latencyMs
            answers[idx] = Triple(heard, m, res.latencyMs)
            scope.launch {
                app.progress.logSpeech("vien", p.en, heard, m.score, res.latencyMs)
                if (m.score < 60) app.progress.logError("vien", heard, p.en, p.vi)
            }
        }
        // Tatoeba translations are written by volunteers; let the learner drop a bad pair for good (and take it back).
        if (result != null) TextButton(onClick = {
            val item = HiddenItem("phrase:${p.enId}", "phrase", note = p.vi)
            val (next, earlier) = pending.hide(item)
            pending = next
            earlier?.let(::write) // hiding another phrase commits the earlier one: only the newest can be undone
            hiddenAt = idx
            answers.remove(idx); result = null; audioNote = ""; app.audio.stop()
            if (idx + 1 >= n) {
                hiddenLast = true // not on to the completion screen, which pays XP, before an undo is possible
                snackbar.dismiss() // the earlier phrase's message is stale now: its hide was written just above
            } else {
                snackbar(
                    "Đã ẩn câu", "Hoàn tác",
                    // Undo only while the learner is still on the phrase after the hidden one; from anywhere else the tap is ignored
                    // and the hide is written.
                    onAction = {
                        if (pending.pending == item) {
                            if (idx == hiddenAt + 1) { pending = pending.undo(); idx = hiddenAt; show(idx) } else commit()
                        }
                    },
                    onClosed = { if (pending.pending == item) commit() },
                )
                idx++; show(idx)
            }
        }) { Text("Câu tiếng Việt dịch sai? Ẩn câu này") }
        Text(
            "Câu từ Tatoeba (tatoeba.org), CC BY 2.0 FR - #${p.enId} ${p.enAuthor} / #${p.viId} ${p.viAuthor}" +
                if (p.audioBy.isNotEmpty()) ". Ghi âm: ${p.audioBy}, ${p.audioLicense}" else "",
            style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

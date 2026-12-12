package com.hoangnm27.englishdaily.ui.screens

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
fun ViEnScreen(back: () -> Unit) {
    val app = LocalApp.current
    val scope = rememberCoroutineScope()
    val profile by app.prefs.profile.collectAsState(initial = Profile())
    val listener = rememberListener()
    val hidden by app.db.dao().hiddenKeys("phrase").collectAsState(initial = emptyList())
    val bank = app.content.phrasebank.phrases.filter { "phrase:${it.enId}" !in hidden }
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
    // Answer per sentence (heard, match, latency), so going back shows it and redoing replaces it.
    val answers = remember { mutableStateMapOf<Int, Triple<String, MatchResult, Long>>() }
    val scores = answers.values.map { it.second.score }
    LaunchedEffect(profile.level) { if (scores.isEmpty() && result == null) { queue = round(profile.level); idx = 0 } }

    val exit = rememberExitGuard(dirty = answers.isNotEmpty() && idx < queue.size, onExit = back)
    Screen("Phản xạ Việt -> Anh", exit) { pad ->
        Column(
            Modifier.fillMaxSize().padding(pad).padding(16.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (queue.isEmpty()) return@Column
            if (idx >= queue.size) {
                val avg = if (scores.isEmpty()) 0 else scores.average().toInt()
                LaunchedEffect(Unit) { app.progress.addXp(10) }
                InfoCard {
                    Text("Xong 10 câu", style = MaterialTheme.typography.titleLarge)
                    Text("Độ khớp trung bình: $avg%", color = scoreColor(avg), fontWeight = FontWeight.Bold)
                    Text("Câu dưới 60% đã vào sổ lỗi để ôn lại.", style = MaterialTheme.typography.bodySmall)
                }
                Button(onClick = { queue = round(profile.level); idx = 0; answers.clear(); result = null }, modifier = Modifier.fillMaxWidth()) { Text("Thêm 10 câu") }
                OutlinedButton(onClick = back, modifier = Modifier.fillMaxWidth()) { Text("Xong") }
                return@Column
            }
            val p = queue[idx]
            StepProgress(idx, queue.size, onPrev = {
                idx--; audioNote = ""; app.audio.stop()
                result = answers[idx]?.let { it.first to it.second }; latency = answers[idx]?.third ?: 0L
            })
            Text("Nói câu này bằng tiếng Anh - ngay, không cần hoàn hảo", style = MaterialTheme.typography.labelLarge)
            InfoCard {
                Pill(p.level, RetroTeal)
                Text(p.vi, fontSize = 24.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 6.dp))
            }
            val r = result
            if (r == null) {
                MicButton(listener, beforeStart = { app.tts.stop() }) { res ->
                    val (heard, m) = Scoring.bestMatch(p.en, res.alternatives.ifEmpty { listOf(res.text) })
                    result = heard to m
                    latency = res.latencyMs
                    answers[idx] = Triple(heard, m, res.latencyMs)
                    scope.launch {
                        app.progress.logSpeech("vien", p.en, heard, m.score, res.latencyMs)
                        if (m.score < 60) app.progress.logError("vien", heard, p.en, p.vi)
                    }
                }
            } else {
                InfoCard {
                    Text("Bạn nói: ${r.first}", style = MaterialTheme.typography.bodyMedium)
                    Text("Phản xạ ${latencyText(latency)} - khớp ${r.second.score}%", color = scoreColor(r.second.score))
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 8.dp)) {
                        Text("Một cách nói: ", style = MaterialTheme.typography.labelLarge)
                        SpeakButton { app.tts.speak(p.en) }
                        if (p.audioBy.isNotEmpty()) TextButton(onClick = {
                            app.tts.stop()
                            scope.launch { audioNote = if (app.audio.playTatoeba(p.enId)) "" else "Cần mạng cho lần nghe đầu, sau đó nghe offline." }
                        }) { Text("Giọng người thật") }
                    }
                    if (audioNote.isNotEmpty()) Text(audioNote, style = MaterialTheme.typography.bodySmall)
                    WordMarks(r.second.marks)
                    Text(
                        "Không cần giống từng chữ: nói đúng ý, người nghe hiểu là đạt.",
                        style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 4.dp),
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { answers.remove(idx); result = null }, modifier = Modifier.weight(1f)) { Text("Nói lại") }
                    Button(onClick = { audioNote = ""; app.audio.stop(); idx++; result = answers[idx]?.let { it.first to it.second }; latency = answers[idx]?.third ?: 0L }, modifier = Modifier.weight(1f)) { Text("Tiếp") }
                }
                // Tatoeba translations are written by volunteers; let the learner drop a bad pair for good.
                TextButton(onClick = {
                    scope.launch { app.db.dao().hide(HiddenItem("phrase:${p.enId}", "phrase", note = p.vi)) }
                    answers.remove(idx); result = null; idx++
                }) { Text("Câu tiếng Việt dịch sai? Ẩn câu này") }
            }
            Text(
                "Câu từ Tatoeba (tatoeba.org), CC BY 2.0 FR - #${p.enId} ${p.enAuthor} / #${p.viId} ${p.viAuthor}" +
                    if (p.audioBy.isNotEmpty()) ". Ghi âm: ${p.audioBy}, ${p.audioLicense}" else "",
                style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

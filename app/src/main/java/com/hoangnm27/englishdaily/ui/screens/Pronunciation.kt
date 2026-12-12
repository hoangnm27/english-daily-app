package com.hoangnm27.englishdaily.ui.screens

import com.hoangnm27.englishdaily.ui.components.rememberExitGuard
import com.hoangnm27.englishdaily.ui.components.rememberOnceSaver
import com.hoangnm27.englishdaily.ui.components.TappableSentence
import com.hoangnm27.englishdaily.ui.components.rememberLevelFilter
import com.hoangnm27.englishdaily.ui.components.LevelChips
import com.hoangnm27.englishdaily.ui.components.trackView
import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hoangnm27.englishdaily.core.MatchResult
import com.hoangnm27.englishdaily.core.Scoring
import com.hoangnm27.englishdaily.core.VoiceRecorder
import com.hoangnm27.englishdaily.data.Profile
import com.hoangnm27.englishdaily.ui.components.InfoCard
import com.hoangnm27.englishdaily.ui.components.LocalApp
import com.hoangnm27.englishdaily.ui.components.MicButton
import com.hoangnm27.englishdaily.ui.components.OptionButton
import com.hoangnm27.englishdaily.ui.components.Pill
import com.hoangnm27.englishdaily.ui.components.Screen
import com.hoangnm27.englishdaily.ui.components.SectionTitle
import com.hoangnm27.englishdaily.ui.components.SpeakButton
import com.hoangnm27.englishdaily.ui.components.StepProgress
import com.hoangnm27.englishdaily.ui.components.VideoChip
import com.hoangnm27.englishdaily.ui.components.WordMarks
import com.hoangnm27.englishdaily.ui.components.hasMic
import com.hoangnm27.englishdaily.ui.components.rememberListener
import com.hoangnm27.englishdaily.ui.components.scoreColor
import com.hoangnm27.englishdaily.ui.components.youtube
import com.hoangnm27.englishdaily.ui.theme.Good
import kotlinx.coroutines.launch

private fun groupVi(g: String) = when (g) {
    "short_vowel" -> "Nguyên âm ngắn"
    "long_vowel" -> "Nguyên âm dài"
    "diphthong" -> "Nguyên âm đôi"
    else -> "Phụ âm"
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun IpaListScreen(back: () -> Unit, go: (String) -> Unit) {
    val app = LocalApp.current
    val done by app.progress.lessons.collectAsState(initial = emptyList())
    val ids = done.map { it.id }.toSet()
    Screen("IPA - 44 âm", back) { pad ->
        LazyColumn(Modifier.fillMaxSize().padding(pad), contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp)) {
            item {
                InfoCard {
                    Text("Giai đoạn 1 - phát âm đúng từng âm", style = MaterialTheme.typography.titleMedium)
                    Text("Phát âm có thể chưa hay nhưng phải rõ ràng. Học đúng chuẩn 44 âm, mỗi ngày 3 âm.", style = MaterialTheme.typography.bodySmall)
                    Spacer(Modifier.height(8.dp))
                    VideoChip("Rachel's English - IPA (giọng Mỹ)", "https://www.youtube.com/playlist?list=PL76E3034895AF6FF4")
                    Spacer(Modifier.height(6.dp))
                    VideoChip("English with Lucy - British pronunciation", "https://www.youtube.com/playlist?list=PLzMXToX8KzqgABZmT_LcYdED98Ixuc2Fx")
                }
            }
            listOf("short_vowel", "long_vowel", "diphthong", "consonant").forEach { g ->
                item {
                    SectionTitle(groupVi(g))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        app.content.ipa.filter { it.group == g }.forEach { s ->
                            val ok = "ipa:${s.id}" in ids
                            AssistChip(
                                onClick = { go("ipa/${s.id}") },
                                label = { Text("/${s.symbol}/", fontSize = 18.sp, fontWeight = FontWeight.SemiBold) },
                                leadingIcon = if (ok) ({ Icon(Icons.Filled.CheckCircle, null, tint = Good, modifier = Modifier.width(16.dp)) }) else null,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun IpaSoundScreen(id: String, back: () -> Unit, go: (String) -> Unit) {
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

    val exit = rememberExitGuard(dirty = results.isNotEmpty(), onExit = back)
    Screen("/${s.symbol}/", exit) { pad ->
        Column(
            Modifier.fillMaxSize().padding(pad).padding(16.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            InfoCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("/${s.symbol}/", fontSize = 48.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(16.dp))
                    Column {
                        Pill(groupVi(s.group), MaterialTheme.colorScheme.primary)
                        Text(s.tipVi, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 6.dp))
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
                        SpeakButton(Icons.Filled.SlowMotionVideo) { app.tts.speak(w, slow = true) }
                        r?.let { Text("${it.score}", color = scoreColor(it.score), fontWeight = FontWeight.Bold) }
                    }
                }
            }
            Text("Đang luyện: \"$target\"", style = MaterialTheme.typography.bodyMedium)
            MicButton(listener, allowTyping = false, expected = target, beforeStart = { app.tts.stop() }) { res ->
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
                        p.forEach { w -> OutlinedButton(onClick = { app.tts.speak(w) }) { Text(w) } }
                    }
                }
                FilledTonalButton(onClick = {
                    quizWord = s.pairs.random().random(); quizPick = null
                    app.tts.speak(quizWord!!)
                }) { Icon(Icons.AutoMirrored.Filled.VolumeUp, null); Spacer(Modifier.width(6.dp)); Text("Đố: app đọc 1 từ, bạn chọn") }
                quizWord?.let { qw ->
                    val pair = s.pairs.first { qw in it }
                    pair.forEach { w ->
                        OptionButton(w, state = when { quizPick == null -> null; w == qw -> true; w == quizPick -> false; else -> null }, enabled = quizPick == null) {
                            quizPick = w
                        }
                    }
                }
            }

            SectionTitle("3. Thu âm giọng mình, so với mẫu")
            RecordCompare(text = s.examples.joinToString(", "))

            Spacer(Modifier.height(8.dp))
            Button(
                onClick = {
                    val avg = if (results.isEmpty()) 60 else results.values.map { it.score }.average().toInt()
                    scope.launch {
                        app.progress.completeLesson("ipa:${s.id}", "ipa", avg, xp = 5, taskId = "pron")
                        val next = sounds.getOrNull(sounds.indexOf(s) + 1)
                        back()
                        if (next != null) go("ipa/${next.id}")
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Xong âm này - sang âm tiếp") }
        }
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
    val ctx = LocalContext.current
    val recorder = remember { VoiceRecorder(ctx.applicationContext) }
    DisposableEffect(Unit) { onDispose { recorder.release() } }
    val recording by recorder.recording.collectAsState()
    val playing by recorder.playing.collectAsState()
    // Keyed by the sentence: moving to the next sentence must not offer the previous recording.
    var has by remember(text) { mutableStateOf(false) }
    val perm = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    InfoCard {
        if (showText) {
            Text(text, style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { app.tts.speak(text) }) { Icon(Icons.AutoMirrored.Filled.VolumeUp, null); Text(" Mẫu") }
            Button(onClick = {
                if (!hasMic(ctx)) { perm.launch(Manifest.permission.RECORD_AUDIO); return@Button }
                if (recording) { recorder.stop(); has = recorder.hasRecording() } else { app.tts.stop(); recorder.start() }
            }) {
                Icon(if (recording) Icons.Filled.Stop else Icons.Filled.FiberManualRecord, null)
                Text(if (recording) " Dừng" else " Thu âm")
            }
            OutlinedButton(onClick = { if (playing) recorder.stopPlay() else recorder.play() }, enabled = has && !recording) {
                Icon(Icons.Filled.PlayArrow, null); Text(" Giọng mình")
            }
        }
        Text(
            "Nghe mẫu -> thu âm -> nghe lại giọng mình -> tìm chỗ khác mẫu -> sửa và thu lại.",
            style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 6.dp),
        )
    }
}

// ======================= SHADOWING =======================

@Composable
fun ShadowListScreen(back: () -> Unit, go: (String) -> Unit) {
    val app = LocalApp.current
    var lvl by rememberLevelFilter()
    val done by app.progress.lessons.collectAsState(initial = emptyList())
    val best = done.associate { it.id to it.bestScore }
    val tv = trackView(app.content.shadowing) { it.tracks }
    Screen("Shadowing - ngữ điệu", back) { pad ->
        LazyColumn(
            Modifier.fillMaxSize().padding(pad),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                InfoCard {
                    Text("Giai đoạn 2 - đọc cho hay", style = MaterialTheme.typography.titleMedium)
                    Text("Nghe 1 câu -> bấm dừng -> nhại lại y chang: lên xuống, nhanh chậm, cảm xúc. Thu âm giọng mình rồi so với băng.", style = MaterialTheme.typography.bodySmall)
                    Spacer(Modifier.height(8.dp))
                    VideoChip("English Singsing - Theme playlist", "https://www.youtube.com/playlist?list=PLii5rkhsE0LecNHNQfsrFcxoG0ki_KVo_")
                }
            }
            tv.chips?.let { item { it() } }
            item { LevelChips(lvl, { lvl = it }, tv.items.groupingBy { it.level }.eachCount()) }
            items(tv.items.filter { lvl == null || it.level == lvl }, key = { it.id }) { s ->
                InfoCard(onClick = { go("shadow/${s.id}") }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(s.theme, style = MaterialTheme.typography.titleMedium)
                            Text("${s.themeVi} - ${s.keyPhrase}", style = MaterialTheme.typography.bodySmall)
                        }
                        best[s.id]?.let { Text("$it", color = scoreColor(it), fontWeight = FontWeight.Bold) }
                    }
                }
            }
        }
    }
}

@Composable
fun ShadowScreen(id: String, back: () -> Unit) {
    val app = LocalApp.current
    val scope = rememberCoroutineScope()
    val set = app.content.shadowing.first { it.id == id }
    val listener = rememberListener()
    var idx by remember(id) { mutableIntStateOf(0) }
    // Score per sentence, so a sentence redone after going back replaces its earlier score.
    val scores = remember(id) { mutableStateMapOf<Int, Int>() }
    var last by remember(id) { mutableStateOf<MatchResult?>(null) }
    var showVi by remember(id) { mutableStateOf(false) }
    // Saved once, when the set is first finished; "Luyện lại" is practice and does not pay again.
    val saver = rememberOnceSaver(id)
    val exit = rememberExitGuard(dirty = scores.isNotEmpty() && idx < set.sentences.size, onExit = back)

    Screen(set.theme, exit) { pad ->
        Column(
            Modifier.fillMaxSize().padding(pad).padding(16.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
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
            if (idx >= set.sentences.size) {
                val avg = if (scores.isEmpty()) 0 else scores.values.average().toInt()
                InfoCard {
                    Text("Hoàn thành!", style = MaterialTheme.typography.titleLarge)
                    Text("Điểm rõ ràng trung bình: $avg", color = scoreColor(avg), fontWeight = FontWeight.Bold)
                    Text("Mẹo: luyện lại tới khi đọc y như băng, kể cả lên xuống giọng.", style = MaterialTheme.typography.bodySmall)
                }
                LaunchedEffect(Unit) { saver.run { app.progress.completeLesson(set.id, "shadowing", avg, 10, "pron") } }
                Button(onClick = back, enabled = saver.done, modifier = Modifier.fillMaxWidth()) {
                    Text(if (saver.done) "Đã lưu - Xong" else "Đang lưu...")
                }
                OutlinedButton(onClick = { idx = 0; scores.clear(); last = null }, modifier = Modifier.fillMaxWidth()) { Text("Luyện lại") }
                return@Column
            }
            StepProgress(idx, set.sentences.size, onPrev = { idx--; last = null; showVi = false })
            val sen = set.sentences[idx]
            InfoCard {
                TappableSentence(sen.en, style = MaterialTheme.typography.headlineMedium.copy(fontSize = 24.sp))
                TextButton(onClick = { showVi = !showVi }) { Text(if (showVi) sen.vi else "Xem nghĩa") }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SpeakButton(Icons.AutoMirrored.Filled.VolumeUp, "Nghe") { app.tts.speak(sen.en) }
                    SpeakButton(Icons.Filled.SlowMotionVideo, "Chậm") { app.tts.speak(sen.en, slow = true) }
                }
            }
            Text("Bước 1 - nhại lại y chang rồi bấm micro để chấm độ rõ:", style = MaterialTheme.typography.bodyMedium)
            MicButton(listener, allowTyping = false, expected = sen.en, beforeStart = { app.tts.stop() }) { res ->
                val (heard, m) = Scoring.bestMatch(sen.en, res.alternatives)
                last = m
                scope.launch { app.progress.logSpeech("shadow", sen.en, heard, m.score, res.latencyMs) }
            }
            last?.let { m ->
                InfoCard {
                    Text("${m.score} - ${Scoring.verdict(m.score)}", color = scoreColor(m.score), fontWeight = FontWeight.Bold)
                    WordMarks(m.marks)
                    if (m.marks.any { !it.ok }) Text("Từ đỏ: máy chưa nghe ra - nghe mẫu chậm rồi nói lại rõ hơn.", style = MaterialTheme.typography.bodySmall)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { last = null }) { Text("Thử lại") }
                    Button(onClick = { scores[idx] = m.score; last = null; showVi = false; idx++ }) { Text("Câu tiếp") }
                }
            }
            // Optional second step, collapsed by default so there is one obvious recording control.
            var compare by remember(id) { mutableStateOf(false) }
            TextButton(onClick = { compare = !compare }) {
                Text(if (compare) "Ẩn phần tự so giọng" else "Bước 2 (tuỳ chọn) - thu âm, nghe lại giọng mình so với mẫu")
            }
            if (compare) RecordCompare(sen.en, showText = false)
        }
    }
}

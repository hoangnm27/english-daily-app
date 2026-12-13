package com.hoangnm27.englishdaily.ui.screens

import com.hoangnm27.englishdaily.ui.components.appFilterChipColors
import com.hoangnm27.englishdaily.ui.studyInput
import com.hoangnm27.englishdaily.ui.components.MicBlockedNotice
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material.icons.filled.Check
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import com.hoangnm27.englishdaily.ui.components.LineSample
import com.hoangnm27.englishdaily.ui.components.TOUCH_TARGET
import com.hoangnm27.englishdaily.ui.components.VerdictLegend
import com.hoangnm27.englishdaily.ui.components.VerdictMark
import com.hoangnm27.englishdaily.ui.components.underlineMark
import com.hoangnm27.englishdaily.ui.components.verdictMark
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hoangnm27.englishdaily.pron.Arpabet
import com.hoangnm27.englishdaily.pron.PhoneVerdict
import com.hoangnm27.englishdaily.pron.PcmAudio
import com.hoangnm27.englishdaily.pron.Pitch
import com.hoangnm27.englishdaily.pron.PronStatus
import com.hoangnm27.englishdaily.pron.SentenceResult
import com.hoangnm27.englishdaily.pron.Wav
import com.hoangnm27.englishdaily.pron.WordResult
import com.hoangnm27.englishdaily.core.ioDispatcher
import com.hoangnm27.englishdaily.ui.platform.PronPort
import com.hoangnm27.englishdaily.ui.components.InfoCard
import com.hoangnm27.englishdaily.ui.components.LocalApp
import com.hoangnm27.englishdaily.ui.components.Pill
import com.hoangnm27.englishdaily.ui.components.Screen
import com.hoangnm27.englishdaily.ui.components.SectionTitle
import com.hoangnm27.englishdaily.ui.components.scoreColor
import com.hoangnm27.englishdaily.ui.theme.Bad
import com.hoangnm27.englishdaily.ui.theme.Good
import com.hoangnm27.englishdaily.ui.theme.RetroTeal
import com.hoangnm27.englishdaily.ui.theme.TitanBronze
import com.hoangnm27.englishdaily.ui.theme.Warn
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.hoangnm27.englishdaily.ui.components.appOutlinedColors

/** Practice sentences grouped by the sounds Vietnamese speakers find hardest. */
private val LAB_SETS = listOf(
    "TH" to listOf(
        "I think the test passed this time.",
        "Thank you for the three bug reports.",
        "Is this the thing that broke the build?",
        "They thought the release was on Thursday.",
    ),
    "Âm cuối" to listOf(
        "I checked the logs and fixed the bug.",
        "She works with five developers.",
        "We need a quick break at six.",
        "The page looked fine on my phone.",
    ),
    "Cụm phụ âm" to listOf(
        "The script crashed on the first screen.",
        "Please describe the steps to reproduce it.",
        "The fix will be in the next sprint.",
        "Six spoons of fresh snow peas.",
    ),
    "S / SH" to listOf(
        "She sells sea shells by the sea shore.",
        "I will share the screenshot with Sam.",
        "Should we ship it this Sunday?",
    ),
    "L / R" to listOf(
        "The light on the right is red.",
        "Let's review the release later.",
        "I will call you after lunch.",
    ),
    "V / F / W" to listOf(
        "We have a very good view from here.",
        "Five of the files were moved.",
        "The video will load very fast.",
    ),
    "Câu hỏi" to listOf(
        "Can you send me the link?",
        "Are you free this afternoon?",
        "Did the build pass on staging?",
        "What time is the meeting?",
    ),
)

/** Minimal pairs: say the first word; the model decides which of the two it heard. */
private val PAIRS = listOf(
    "think" to "sink", "three" to "tree", "thank" to "tank", "they" to "day", "ship" to "sheep", "live" to "leave",
    "bag" to "back", "light" to "right", "very" to "berry", "fan" to "van", "she" to "see", "rice" to "rise",
    "cold" to "code", "feel" to "fee", "bus" to "buzz", "wet" to "vet", "chip" to "ship", "bad" to "bed",
)

@Composable
fun PronLabScreen(back: () -> Unit) {
    val app = LocalApp.current
    val pron = app.pron ?: return
    val scope = rememberCoroutineScope()
    val status by pron.status.collectAsState()
    LaunchedEffect(Unit) { pron.refresh() }
    // iOS frees the session as the lab closes (reloading it costs about 280 ms); Android keeps it until the system trims memory.
    DisposableEffect(Unit) { onDispose { if (pron.releaseOnClose) app.scope.launch { pron.release() } } }
    var mode by remember { mutableIntStateOf(0) }
    // Hoisted so the sentence lab can scroll to its results when scoring finishes.
    val scroll = rememberScrollState()

    Screen("Phòng phát âm", back) { pad ->
        Column(
            Modifier.fillMaxSize().padding(pad).padding(16.dp).verticalScroll(scroll),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (status !is PronStatus.Ready) {
                // The download outlives this screen; a composable scope would cancel its progress loop on leaving.
                ModelCard(status, onDownload = { app.scope.launch { pron.download() } }, onRetry = { scope.launch { pron.refresh() } })
                return@Column
            }
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                listOf("Câu", "Cặp từ").forEachIndexed { i, label ->
                    SegmentedButton(selected = mode == i, onClick = { mode = i }, shape = SegmentedButtonDefaults.itemShape(i, 2)) { Text(label) }
                }
            }
            if (mode == 0) SentenceLab(scroll, pron) else PairLab(pron)
            Text(
                "Chấm bằng mô hình nhận diện âm vị chạy ngay trên máy, không gửi giọng nói đi đâu. Máy vẫn có thể chấm nhầm, " +
                    "nhất là khi ồn: hãy coi đây là gợi ý để luyện, không phải điểm thi.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun ModelCard(status: PronStatus, onDownload: () -> Unit, onRetry: () -> Unit) {
    InfoCard {
        Text("Chấm phát âm từng âm", style = MaterialTheme.typography.titleMedium)
        Text(
            "Nói một câu, app chỉ ra âm nào đúng, âm nào chưa (ví dụ /θ/ bị đọc thành /s/, mất âm cuối), " +
                "kèm cách sửa bằng tiếng Việt. Cần tải mô hình 357 MB một lần, nên dùng Wi-Fi. Sau đó chạy offline.",
            style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(vertical = 8.dp),
        )
        when (status) {
            is PronStatus.Downloading -> {
                LinearProgressIndicator(progress = { status.percent / 100f }, modifier = Modifier.fillMaxWidth())
                Text("Đang tải ${status.percent}%", style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 4.dp))
            }
            PronStatus.Verifying -> Text("Đang kiểm tra file...", style = MaterialTheme.typography.bodySmall)
            PronStatus.Loading -> Text("Đang nạp mô hình...", style = MaterialTheme.typography.bodySmall)
            is PronStatus.Failed -> {
                Text(status.message, color = Bad, style = MaterialTheme.typography.bodySmall)
                TextButton(onClick = onRetry) { Text("Thử lại") }
                Button(onClick = onDownload) { Icon(Icons.Filled.Download, null); Text(" Tải lại (357 MB)") }
            }
            else -> Button(onClick = onDownload, modifier = Modifier.fillMaxWidth()) { Icon(Icons.Filled.Download, null); Text(" Tải mô hình (357 MB)") }
        }
    }
}

/** Scoring takes a few seconds: an indeterminate bar above the (disabled) record button, and a line that says what is happening. */
@Composable
private fun BusyBar() {
    Column(Modifier.fillMaxWidth().semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        LinearProgressIndicator(Modifier.fillMaxWidth())
        Text("Đang chấm...", style = MaterialTheme.typography.bodyMedium)
    }
}

/** Records 16 kHz audio with a level meter; [onDone] gets the trimmed samples. */
@Composable
private fun RecordButton(label: String, enabled: Boolean = true, onDone: (ShortArray) -> Unit) {
    val app = LocalApp.current
    val scope = rememberCoroutineScope()
    val recorder = remember { app.platform.pcmCapture() }
    DisposableEffect(Unit) { onDispose { recorder.stop() } }
    val level by recorder.level.collectAsState()
    var recording by remember { mutableStateOf(false) }
    val isEnabled by rememberUpdatedState(enabled)
    val start = {
        app.tts.stop()
        recording = true
        scope.launch {
            val pcm = recorder.record()
            recording = false
            if (pcm != null) onDone(PcmAudio.trim(pcm))
        }
        Unit
    }
    // A grant from the prompt starts recording at once, unless the button went busy meanwhile.
    val mic = app.platform.rememberMicPermission(onGranted = { if (isEnabled && !recording) start() })
    Column {
        Button(
            enabled = enabled,
            onClick = {
                if (!app.platform.hasMic()) { mic.request(); return@Button }
                if (recording) { recorder.stop(); return@Button }
                start()
            },
            modifier = Modifier.fillMaxWidth(),
        ) {
            Icon(if (recording) Icons.Filled.Stop else Icons.Filled.FiberManualRecord, null)
            Text(if (recording) " Dừng và chấm" else " $label")
        }
        if (recording) LinearProgressIndicator(
            progress = { level }, color = RetroTeal,
            modifier = Modifier.fillMaxWidth().padding(top = 4.dp).semantics { contentDescription = "Mức âm thanh đang thu" },
        )
        if (mic.blocked) MicBlockedNotice()
    }
}

@Composable
@androidx.compose.runtime.ReadOnlyComposable
private fun verdictColor(v: PhoneVerdict, onSurface: Color) = when (v) {
    PhoneVerdict.BAD -> Bad
    PhoneVerdict.WEAK -> Warn
    PhoneVerdict.GOOD -> Good
    PhoneVerdict.SKIPPED -> onSurface.copy(alpha = 0.55f)
}

private fun WordResult.worst(): PhoneVerdict = when {
    verdicts.any { it == PhoneVerdict.BAD } -> PhoneVerdict.BAD
    verdicts.any { it == PhoneVerdict.WEAK } -> PhoneVerdict.WEAK
    verdicts.isNotEmpty() && verdicts.all { it == PhoneVerdict.SKIPPED } -> PhoneVerdict.SKIPPED
    else -> PhoneVerdict.GOOD
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SentenceLab(scroll: ScrollState, pron: PronPort) {
    val app = LocalApp.current
    val scope = rememberCoroutineScope()
    var set by remember { mutableIntStateOf(0) }
    var idx by remember { mutableIntStateOf(0) }
    var custom by remember { mutableStateOf("") }
    val text = custom.trim().ifEmpty { LAB_SETS[set].second[idx % LAB_SETS[set].second.size] }
    val profile by app.prefs.profile.collectAsState(initial = com.hoangnm27.englishdaily.data.Profile())
    val uk = profile.accent != "US"
    var result by remember(text) { mutableStateOf<SentenceResult?>(null) }
    var busy by remember { mutableStateOf(false) }
    var quiet by remember(text) { mutableStateOf(false) }
    var selected by remember(text) { mutableStateOf<Int?>(null) }
    var melody by remember(text) { mutableStateOf<Pair<FloatArray, FloatArray>?>(null) }
    val mine = remember { app.platform.cacheDir() + "/pronlab_mine.wav" }
    val ref = remember { app.platform.cacheDir() + "/pronlab_ref.wav" }
    var playedMine by remember { mutableStateOf(false) }
    DisposableEffect(Unit) { onDispose { if (playedMine) app.audio.stop() } }
    fun playMine() {
        playedMine = app.audio.playFile(mine)
    }

    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        LAB_SETS.forEachIndexed { i, (name, _) ->
            FilterChip(selected = set == i && custom.isBlank(), onClick = { set = i; idx = 0; custom = "" }, label = { Text(name) }, colors = appFilterChipColors())
        }
    }
    InfoCard {
        Text(text, style = MaterialTheme.typography.titleLarge)
        val lex = pron.lexicon
        val ipa = com.hoangnm27.englishdaily.pron.Lexicon.words(text).joinToString(" ") { w ->
            lex.lookupStressed(w).firstOrNull()?.let { Arpabet.display(it, uk) } ?: "?"
        }
        Text("/$ipa/", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
            OutlinedButton(colors = appOutlinedColors(), onClick = { app.tts.speak(text) }) { Icon(Icons.AutoMirrored.Filled.VolumeUp, null); Text(" Mẫu") }
            OutlinedButton(colors = appOutlinedColors(), onClick = { app.tts.speak(text, slow = true) }) { Text("Chậm") }
            if (custom.isBlank()) TextButton(onClick = { idx++ }) { Text("Câu khác") }
        }
    }
    OutlinedTextField(
        value = custom, onValueChange = studyInput { custom = it.take(400) }, singleLine = true,
        label = { Text("Hoặc gõ câu của bạn (tiếng Anh)") }, modifier = Modifier.fillMaxWidth(),
    )
    if (busy) BusyBar()
    RecordButton("Thu âm và chấm", enabled = !busy) { pcm ->
        quiet = PcmAudio.tooQuiet(pcm)
        if (quiet) { result = null; return@RecordButton }
        busy = true
        scope.launch {
            withContext(ioDispatcher) { app.platform.writeFile(mine, Wav.encode(pcm, PcmAudio.RATE)) }
            val r = pron.analyze(pcm, text)
            result = r
            selected = r?.words?.indexOfFirst { it.worst() == PhoneVerdict.BAD }?.takeIf { it >= 0 }
            if (r != null && !r.tooShort) app.progress.logSpeech("pronlab", text, "", r.score, 0)
            // Melody: the learner's pitch against the same sentence synthesized by the TTS voice.
            if (app.platform.features.pronMelody) {
                val myShape = withContext(Dispatchers.Default) {
                    Pitch.shape(Pitch.smooth(Pitch.contour(FloatArray(pcm.size) { pcm[it] / 32768f }, PcmAudio.RATE)))
                }
                app.tts.synthesizeToFile(text, ref) { ok ->
                    scope.launch {
                        val refShape = if (ok) withContext(Dispatchers.Default) {
                            app.platform.readFile(ref)?.let { Wav.parse(it) }?.let { a -> Pitch.shape(Pitch.smooth(Pitch.contour(a.samples, a.sampleRate))) }
                        } else null
                        melody = if (myShape != null && refShape != null) refShape to myShape else null
                    }
                }
            }
            busy = false
        }
    }
    if (quiet) InfoCard { Text("Âm thanh quá nhỏ nên chưa chấm. Cầm máy gần miệng hơn (khoảng 20 cm), nói to và rõ rồi thử lại.", color = Warn) }
    // Debug builds only: score a 16 kHz WAV pushed to files/debug/test.wav, to check the model on real voices.
    if (app.platform.isDebug) {
        val test = app.platform.debugFile("test.wav")
        if (test != null) TextButton(onClick = {
            scope.launch {
                busy = true
                val a = withContext(ioDispatcher) { app.platform.readFile(test)?.let { Wav.parse(it) } }
                if (a != null && a.sampleRate == PcmAudio.RATE) {
                    val pcm = ShortArray(a.samples.size) { (a.samples[it] * 32767).toInt().toShort() }
                    val t0 = app.platform.uptimeMillis()
                    result = pron.analyze(pcm, text)
                    println("PronLab debug file ${pcm.size / 16000f}s scored ${result?.score} in ${app.platform.uptimeMillis() - t0} ms; bad=" +
                        result?.words?.flatMap { w -> w.phones.zip(w.verdicts).filter { it.second == PhoneVerdict.BAD }.map { "${w.word}:${it.first.phone}" } })
                }
                busy = false
            }
        }) { Text("Debug: chấm files/debug/test.wav") }
    }

    // The results come in below the fold on a phone: scroll to their top once scoring has finished.
    var resultsTop by remember { mutableIntStateOf(0) }
    Spacer(Modifier.height(0.dp).onPlaced { resultsTop = it.positionInParent().y.toInt() })
    LaunchedEffect(result) {
        if (result != null) {
            androidx.compose.runtime.withFrameNanos { }
            scroll.animateScrollTo(resultsTop)
        }
    }
    result?.let { r ->
        if (r.tooShort || r.words.none { it.phones.isNotEmpty() }) {
            InfoCard { Text("Chưa nghe rõ. Nói to hơn, gần micro, ở chỗ yên tĩnh rồi thử lại.", color = Warn) }
            return@let
        }
        InfoCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("${r.score}", fontSize = 40.sp, fontWeight = FontWeight.Bold, color = scoreColor(r.score))
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("Độ chuẩn từng âm", style = MaterialTheme.typography.titleMedium)
                    Text("Bấm vào một từ để xem từng âm", style = MaterialTheme.typography.bodySmall)
                }
                OutlinedButton(colors = appOutlinedColors(), onClick = { playMine() }) { Icon(Icons.Filled.PlayArrow, null); Text(" Giọng mình") }
            }
            val onSurface = MaterialTheme.colorScheme.onSurface
            // Each word is a 48 dp tall touch target; its tint and mark are drawn on a box only as tall as the text.
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(0.dp), modifier = Modifier.padding(top = 10.dp)) {
                r.words.forEachIndexed { i, w ->
                    val c = if (w.known) verdictColor(w.worst(), onSurface) else onSurface.copy(alpha = 0.55f)
                    val mark = verdictMark(w.worst(), w.known)
                    Box(
                        Modifier.heightIn(min = TOUCH_TARGET).clickable(onClickLabel = "Nghe từ ${w.word}", role = Role.Button) { selected = i; app.tts.speak(w.word) }
                            .semantics { stateDescription = markDescription(mark) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Row(
                            Modifier.clip(RoundedCornerShape(8.dp)).background(if (selected == i) c.copy(alpha = 0.15f) else Color.Transparent)
                                .underlineMark(mark, c).padding(horizontal = 6.dp).padding(top = 2.dp, bottom = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (mark == VerdictMark.Check) { Icon(Icons.Filled.Check, null, Modifier.size(16.dp), tint = c); Spacer(Modifier.width(4.dp)) }
                            Text(w.word, color = c, fontSize = 20.sp, fontWeight = if (selected == i) FontWeight.Bold else FontWeight.Medium)
                        }
                    }
                }
            }
            VerdictLegend(Modifier.padding(top = 10.dp))
        }
        selected?.let { r.words.getOrNull(it) }?.let { w -> WordDetail(w) }
        val problems = r.problems.take(3)
        if (problems.isNotEmpty()) {
            SectionTitle("Sửa ${problems.size} âm này trước")
            problems.forEach { (p, v) ->
                val w = r.words[p.wordIndex]
                val last = w.phones.lastOrNull() == p
                val pos = w.phones.indexOf(p)
                val cluster = Arpabet.isConsonant(p.phone) &&
                    (w.phones.getOrNull(pos - 1)?.let { Arpabet.isConsonant(it.phone) } == true || w.phones.getOrNull(pos + 1)?.let { Arpabet.isConsonant(it.phone) } == true)
                InfoCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Pill("/${Arpabet.ipa(p.phone)}/ trong \"${w.word}\"", if (v == PhoneVerdict.BAD) Bad else Warn)
                        p.heardInstead?.takeIf { v == PhoneVerdict.BAD && it in Arpabet.IPA }?.let {
                            Text("  nghe giống /${Arpabet.ipa(it)}/", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    Text(Arpabet.tip(p.phone, last, cluster), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 6.dp))
                }
            }
        } else {
            InfoCard { Text("Không có âm nào bị đánh dấu. Thử câu khó hơn hoặc nói nhanh hơn một chút.", color = Good) }
        }
        melody?.let { (refShape, myShape) -> MelodyCard(text, refShape, myShape) }
    }
}

private fun markDescription(m: VerdictMark): String = when (m) {
    VerdictMark.Check -> "Tốt"
    VerdictMark.Dotted -> "Gần đúng"
    VerdictMark.Wavy -> "Cần sửa"
    VerdictMark.None -> "Không chấm"
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WordDetail(w: WordResult) {
    val onSurface = MaterialTheme.colorScheme.onSurface
    InfoCard {
        Text("\"${w.word}\"", style = MaterialTheme.typography.titleMedium)
        if (!w.known) {
            Text("Từ này không có trong từ điển phát âm nên không chấm được.", style = MaterialTheme.typography.bodySmall)
            return@InfoCard
        }
        if (w.verdicts.all { it == PhoneVerdict.SKIPPED }) {
            Text("Từ chức năng (a, the, to...) thường đọc lướt, nên không chấm.", style = MaterialTheme.typography.bodySmall)
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 8.dp)) {
            w.phones.zip(w.verdicts).forEach { (p, v) ->
                val c = verdictColor(v, onSurface)
                val mark = verdictMark(v)
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.clip(RoundedCornerShape(10.dp)).background(c.copy(alpha = 0.15f)).underlineMark(mark, c)
                        .semantics { stateDescription = markDescription(mark) }.padding(horizontal = 10.dp).padding(top = 6.dp, bottom = 10.dp),
                ) {
                    Text("/${Arpabet.ipa(p.phone)}/", color = c, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    if (v == PhoneVerdict.BAD && p.heardInstead in Arpabet.IPA) {
                        Text("~ /${Arpabet.ipa(p.heardInstead!!)}/", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
    }
}

/** Two melody lines: the model voice (bronze) and the learner (teal), in semitones over the voiced part. */
@Composable
private fun MelodyCard(text: String, refShape: FloatArray, myShape: FloatArray) {
    val sim = Pitch.similarity(refShape, myShape)
    val question = text.trim().endsWith("?")
    val refRise = Pitch.endsRising(refShape)
    val myRise = Pitch.endsRising(myShape)
    InfoCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Ngữ điệu", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            Text("$sim", fontWeight = FontWeight.Bold, fontSize = 22.sp, color = scoreColor(sim))
        }
        val grid = MaterialTheme.colorScheme.outlineVariant
        val advice = when {
            question && refRise && !myRise -> "Câu hỏi Yes/No: cuối câu nên lên giọng. Bạn đang xuống giọng, nghe như câu khẳng định."
            !refRise && myRise -> "Cuối câu nên xuống giọng. Bạn đang lên giọng, nghe như đang hỏi hoặc chưa nói xong."
            sim >= 70 -> "Giai điệu câu giống mẫu. Giữ nhịp này."
            else -> "Nhấn mạnh từ quan trọng (to và dài hơn), lướt nhẹ các từ nhỏ như a, the, to. Nghe mẫu rồi nhại lại cả câu."
        }
        // The chart is a picture; a screen reader gets the advice it stands for.
        Canvas(Modifier.fillMaxWidth().height(120.dp).padding(vertical = 8.dp).semantics { contentDescription = "Biểu đồ ngữ điệu. $advice" }) {
            val all = refShape + myShape
            val lo = all.min() - 1f; val hi = all.max() + 1f
            fun line(s: FloatArray) = Path().apply {
                s.forEachIndexed { i, v ->
                    val x = i * size.width / (s.size - 1)
                    val y = size.height * (1f - (v - lo) / (hi - lo))
                    if (i == 0) moveTo(x, y) else lineTo(x, y)
                }
            }
            drawLine(grid, Offset(0f, size.height / 2), Offset(size.width, size.height / 2))
            // Solid for the model voice, dashed for the learner: the two lines differ by more than their colour.
            drawPath(line(refShape), TitanBronze, style = Stroke(width = 5f))
            drawPath(line(myShape), RetroTeal, style = Stroke(width = 5f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(18f, 12f))))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            LineSample(TitanBronze, dashed = false)
            Text("Mẫu", color = TitanBronze, style = MaterialTheme.typography.labelMedium)
            LineSample(RetroTeal, dashed = true)
            Text("Bạn", color = RetroTeal, style = MaterialTheme.typography.labelMedium)
        }
        Text("Đường cao hơn = giọng lên.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(advice, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 6.dp))
    }
}

@Composable
private fun PairLab(pron: PronPort) {
    val app = LocalApp.current
    val scope = rememberCoroutineScope()
    var i by remember { mutableIntStateOf(0) }
    val (target, other) = PAIRS[i % PAIRS.size]
    var margin by remember(i) { mutableStateOf<Float?>(null) }
    var busy by remember { mutableStateOf(false) }
    var quiet by remember(i) { mutableStateOf(false) }
    val lex = pron.lexicon
    val profile by app.prefs.profile.collectAsState(initial = com.hoangnm27.englishdaily.data.Profile())
    fun ipa(w: String) = lex.lookupStressed(w).firstOrNull()?.let { Arpabet.display(it, profile.accent != "US") } ?: ""

    InfoCard {
        Text("Nói từ bên trái. App nghe xem bạn nói từ nào.", style = MaterialTheme.typography.bodyMedium)
        Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
            listOf(target, other).forEachIndexed { k, w ->
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.clip(RoundedCornerShape(12.dp)).clickable { app.tts.speak(w) }.padding(8.dp),
                ) {
                    Text(w, fontSize = 28.sp, fontWeight = if (k == 0) FontWeight.Bold else FontWeight.Normal,
                        color = if (k == 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("/${ipa(w)}/", style = MaterialTheme.typography.bodySmall)
                    Icon(Icons.AutoMirrored.Filled.VolumeUp, "Nghe $w", modifier = Modifier.size(18.dp))
                }
            }
        }
    }
    if (busy) BusyBar()
    RecordButton("Nói \"$target\"", enabled = !busy) { pcm ->
        quiet = PcmAudio.tooQuiet(pcm)
        if (quiet) { margin = null; return@RecordButton }
        busy = true
        scope.launch {
            margin = pron.comparePair(pcm, target, other)
            margin?.let { m -> app.progress.logSpeech("pronpair", target, if (m < 0) other else target, if (m >= 0.1f) 100 else if (m >= 0f) 60 else 0, 0) }
            busy = false
        }
    }
    if (quiet) InfoCard { Text("Âm thanh quá nhỏ nên chưa chấm. Nói to hơn, gần micro hơn.", color = Warn) }
    margin?.let { m ->
        val (msg, c) = when {
            m >= 0.1f -> "Đúng, nghe rõ là \"$target\"." to Good
            m >= 0f -> "Gần đúng, nhưng còn hơi giống \"$other\". Nói rõ hơn âm khác nhau." to Warn
            else -> "Nghe giống \"$other\" hơn. Nghe lại hai từ rồi thử lại." to Bad
        }
        InfoCard {
            Text(msg, color = c, style = MaterialTheme.typography.titleMedium)
            val diff = lex.lookup(target).firstOrNull().orEmpty().zip(lex.lookup(other).firstOrNull().orEmpty()).firstOrNull { it.first != it.second }
            diff?.let { (a, _) -> Text(Arpabet.tip(a, wordFinal = lex.lookup(target).first().last() == a, inCluster = false), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 6.dp)) }
        }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(colors = appOutlinedColors(), onClick = { i++ }) { Text("Cặp tiếp theo") }
        TextButton(onClick = { i = (i + PAIRS.size - 1) % PAIRS.size }) { Text("Cặp trước") }
    }
    Text("Cặp ${i % PAIRS.size + 1}/${PAIRS.size}", style = MaterialTheme.typography.labelSmall)
}

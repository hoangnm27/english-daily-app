package com.hoangnm27.englishdaily.ui.screens

import com.hoangnm27.englishdaily.ui.studyInput
import com.hoangnm27.englishdaily.ui.components.LessonScaffold
import com.hoangnm27.englishdaily.ui.components.LessonActions
import com.hoangnm27.englishdaily.ui.components.MainAction
import com.hoangnm27.englishdaily.ui.components.SecondaryAction
import com.hoangnm27.englishdaily.ui.components.LessonComplete
import com.hoangnm27.englishdaily.ui.components.SpokenFeedback
import com.hoangnm27.englishdaily.ui.components.rememberOnceSaver
import com.hoangnm27.englishdaily.ui.components.stepLabel
import androidx.compose.runtime.key
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.platform.LocalContext
import com.hoangnm27.englishdaily.EnglishDailyApp
import com.hoangnm27.englishdaily.ui.components.rememberExitGuard
import com.hoangnm27.englishdaily.data.Cefr
import com.hoangnm27.englishdaily.ui.components.TappableSentence
import com.hoangnm27.englishdaily.ui.components.rememberLevelFilter
import com.hoangnm27.englishdaily.ui.components.LevelChips
import com.hoangnm27.englishdaily.ui.components.trackView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.hoangnm27.englishdaily.ai.AiSource
import com.hoangnm27.englishdaily.ai.AiStatus
import com.hoangnm27.englishdaily.ai.unavailableLine
import com.hoangnm27.englishdaily.ai.ChatMsg
import com.hoangnm27.englishdaily.core.Scoring
import com.hoangnm27.englishdaily.data.Profile
import com.hoangnm27.englishdaily.data.QuickQ
import com.hoangnm27.englishdaily.ui.components.InfoCard
import com.hoangnm27.englishdaily.ui.components.LocalApp
import com.hoangnm27.englishdaily.ui.components.MicButton
import com.hoangnm27.englishdaily.ui.components.MicBlockedNotice
import com.hoangnm27.englishdaily.ui.components.MicIconButton
import com.hoangnm27.englishdaily.core.ListenState
import com.hoangnm27.englishdaily.ui.components.Pill
import com.hoangnm27.englishdaily.ui.components.Screen
import com.hoangnm27.englishdaily.ui.components.SpeakButton
import com.hoangnm27.englishdaily.ui.components.StepProgress
import com.hoangnm27.englishdaily.ui.components.putAt
import com.hoangnm27.englishdaily.ui.components.VideoChip
import com.hoangnm27.englishdaily.ui.components.latencyText
import com.hoangnm27.englishdaily.ui.components.rememberListener
import com.hoangnm27.englishdaily.ui.components.scoreColor
import com.hoangnm27.englishdaily.ui.theme.Good
import com.hoangnm27.englishdaily.ui.theme.Warn
import kotlinx.coroutines.launch
import com.hoangnm27.englishdaily.ui.components.appOutlinedColors
import com.hoangnm27.englishdaily.AppContainer

// The AI tutor chat and the AI status card are Android-only: the on-device model runs through MediaPipe and ML Kit.
@Composable
fun TutorScreen(back: () -> Unit, go: (String) -> Unit, personaId: String? = null) {
    val app = LocalApp.current as AppContainer
    val persona = remember(personaId) { app.content.personas.firstOrNull { it.id == personaId } }
    val scope = rememberCoroutineScope()
    val status by app.tutor.status.collectAsState()
    val profile by app.prefs.profile.collectAsState(initial = Profile())
    var topic by remember { mutableStateOf(persona?.let { "Work chat with ${it.nameEn}" } ?: tutorTopics[0]) }
    val msgs = remember { mutableStateListOf<ChatMsg>() }
    var input by remember { mutableStateOf("") }
    var micLatencyMs by remember { mutableStateOf(0L) } // of the last spoken words put into the field, logged when they are sent
    var thinking by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    var micBlocked by remember { mutableStateOf(false) }
    val listener = rememberListener()
    val listenState by listener.state.collectAsState()
    val partial by listener.partial.collectAsState()
    val listState = rememberLazyListState()
    LaunchedEffect(Unit) { app.tutor.refresh() }
    LaunchedEffect(msgs.size) { if (msgs.isNotEmpty()) listState.animateScrollToItem(msgs.size - 1) }

    // Asks the AI for the answer to the last learner message. A failure keeps the message and shows a friendly line with a
    // retry; the exception itself goes to the log only (v3.20.0, item 9).
    fun reply() {
        thinking = true
        failed = false
        scope.launch {
            val r = runCatching { app.tutor.chat(topic, profile.level, msgs.toList(), persona?.systemPrompt, com.hoangnm27.englishdaily.data.Tracks.jobsEnglish(profile.tracks)) }
            r.exceptionOrNull()?.let { android.util.Log.w("BIKID", "tutor chat failed", it) }
            val reply = r.getOrNull()
            if (reply == null) { failed = true; thinking = false; return@launch }
            // attach the correction to the learner's message
            val better = reply.better
            if (better != null && msgs.isNotEmpty()) {
                val i = msgs.lastIndex
                msgs[i] = msgs[i].copy(better = better)
                app.progress.logError("tutor", msgs[i].text, better, "AI tutor sửa")
            }
            msgs += reply.copy(better = null)
            thinking = false
            app.tts.speak(reply.text, voiceTag = persona?.voice)
            app.progress.addXp(2, if (msgs.count { it.fromUser } >= 5) "speak" else null)
        }
    }

    fun send(text: String, latencyMs: Long) {
        if (text.isBlank() || thinking) return
        msgs += ChatMsg(true, text.trim())
        input = ""
        micLatencyMs = 0
        if (latencyMs > 0) scope.launch { app.progress.logSpeech("tutor", topic, text, 100, latencyMs) }
        reply()
    }

    // Spoken words go into the field, after what is typed there, and are sent with the send button: typed text is never lost.
    fun addSpoken(text: String, latencyMs: Long) {
        if (text.isBlank()) return
        input = if (input.isBlank()) text.trim() else input.trimEnd() + " " + text.trim()
        micLatencyMs = latencyMs
    }

    Screen(persona?.let { "Chat với ${it.nameEn}" } ?: "AI tutor", back) { pad ->
        Column(Modifier.fillMaxSize().padding(pad).imePadding()) {
            when (val st = status) {
                is AiStatus.Ready -> {}
                else -> {
                    // The download outlives this screen; a composable scope would cancel its progress loop on leaving.
                    AiStatusCard(st, onDownload = { app.scope.launch { app.tutor.download() } }, onRetry = { app.scope.launch { app.tutor.reload() } })
                    if (st is AiStatus.NeedDownload || st is AiStatus.Failed) {
                        Text("Chưa có AI? Vẫn luyện nói được bằng role-play và mini story.", style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(horizontal = 16.dp))
                        TextButton(onClick = { go("roleplay") }, modifier = Modifier.padding(horizontal = 8.dp)) { Text("Mở role-play") }
                    }
                    return@Column
                }
            }
            val src = (status as AiStatus.Ready).source
            Text(
                if (src == AiSource.GEMINI_NANO) "Gemini Nano trên máy" else "Qwen2.5 1.5B chạy offline trên máy",
                style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 16.dp),
            )
            if (persona == null) LazyRow(Modifier.padding(vertical = 6.dp), contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(tutorTopics) { t -> FilterChip(topic == t, { topic = t; msgs.clear() }, label = { Text(t) }) }
            }
            LazyColumn(Modifier.weight(1f).fillMaxWidth(), state = listState, contentPadding = androidx.compose.foundation.layout.PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (msgs.isEmpty() && persona != null) item {
                    InfoCard {
                        Text("${persona.nameEn} - ${persona.roleEn}", style = MaterialTheme.typography.titleMedium)
                        Text("Chào và nói bạn đang làm gì, ví dụ: \"Hi ${persona.nameEn}, I am testing the login fix today.\"", style = MaterialTheme.typography.bodyMedium)
                        Text("AI nhỏ nên nhập vai còn đơn giản. Dòng xanh là câu của bạn đã sửa.", style = MaterialTheme.typography.bodySmall)
                    }
                } else if (msgs.isEmpty()) item {
                    InfoCard {
                        Text("Bắt đầu bằng một câu đơn giản, ví dụ:", style = MaterialTheme.typography.bodyMedium)
                        Text("\"Hi! Today I tested the login page.\"", style = MaterialTheme.typography.titleMedium)
                        Text("AI sẽ sửa câu của bạn (dòng xanh) và hỏi lại một câu.", style = MaterialTheme.typography.bodySmall)
                    }
                }
                items(msgs) { m -> Bubble(m, persona?.voice) }
                if (thinking) item { Row(verticalAlignment = Alignment.CenterVertically) { CircularProgressIndicator(Modifier.size(20.dp)); Text("  AI đang trả lời...") } }
                if (failed) item {
                    InfoCard {
                        Text(aiErrorText(AiErrorKind.Failed), style = MaterialTheme.typography.bodyMedium)
                        TextButton(onClick = { reply() }) { Text("Thử lại") }
                    }
                }
            }
            // The big mic is for the very first message; after that the composer is one row: field, mic, send.
            val firstMessage = msgs.isEmpty()
            Column(Modifier.padding(12.dp)) {
                if (firstMessage) MicButton(listener, allowTyping = false, enabled = !thinking, beforeStart = { app.tts.stop() }) { res -> addSpoken(res.text, res.latencyMs) }
                else if (listenState == ListenState.LISTENING || listenState == ListenState.HEARING) Text(
                    partial.ifBlank { "Đang nghe... nói đi" }, style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(bottom = 4.dp),
                )
                if (micBlocked && !firstMessage) MicBlockedNotice()
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(input, studyInput { input = it }, Modifier.weight(1f), placeholder = { Text("Hoặc gõ tiếng Anh...") }, singleLine = true)
                    if (!firstMessage) MicIconButton(listener, enabled = !thinking, beforeStart = { app.tts.stop() }, onBlocked = { micBlocked = it }) { res -> addSpoken(res.text, res.latencyMs) }
                    IconButton(onClick = { send(input, micLatencyMs) }, enabled = !thinking && input.isNotBlank(), modifier = Modifier.size(48.dp)) { Icon(Icons.AutoMirrored.Filled.Send, "Gửi") }
                }
            }
        }
    }
}

@Composable
private fun Bubble(m: ChatMsg, voiceTag: String? = null) {
    val app = LocalApp.current
    Box(Modifier.fillMaxWidth(), contentAlignment = if (m.fromUser) Alignment.CenterEnd else Alignment.CenterStart) {
        Column(
            Modifier.widthIn(max = 320.dp).clip(RoundedCornerShape(16.dp))
                .background(if (m.fromUser) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant)
                .padding(12.dp),
        ) {
            Text(m.text, style = MaterialTheme.typography.bodyLarge)
            m.better?.let { Text("Nên nói: $it", color = Good, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 4.dp)) }
            if (!m.fromUser) TextButton(onClick = { app.tts.speak(m.text, voiceTag = voiceTag) }) { Text("Nghe lại") }
        }
    }
}

@Composable
fun AiStatusCard(st: AiStatus, onDownload: () -> Unit, onRetry: () -> Unit) {
    InfoCard(Modifier.padding(16.dp)) {
        Text("AI tutor offline", style = MaterialTheme.typography.titleMedium)
        when (st) {
            AiStatus.Checking -> Text("Đang kiểm tra AI trên máy...")
            AiStatus.Loading -> { Text("Đang nạp model vào bộ nhớ (vài giây)..."); LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = 6.dp)) }
            AiStatus.Verifying -> { Text("Đang kiểm tra file model..."); LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = 6.dp)) }
            AiStatus.NeedDownload -> {
                Text(
                    "Máy này chưa mở Gemini Nano cho app ngoài, nên app dùng model mở Qwen2.5 1.5B chạy hoàn toàn trên máy. " +
                        "Cần tải 1 lần khoảng 1.6 GB (nên dùng Wi-Fi). Sau đó không cần mạng.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Button(onClick = onDownload, modifier = Modifier.padding(top = 8.dp)) { Icon(Icons.Filled.Download, null); Text(" Tải model (1.6 GB)") }
            }
            is AiStatus.Downloading -> {
                Text("Đang tải model: ${st.percent}%")
                LinearProgressIndicator(progress = { st.percent / 100f }, modifier = Modifier.fillMaxWidth().padding(top = 6.dp))
            }
            is AiStatus.Failed -> { Text(st.message, color = MaterialTheme.colorScheme.error); OutlinedButton(colors = appOutlinedColors(), onClick = onRetry) { Text("Thử lại") } }
            is AiStatus.Ready -> Text("Sẵn sàng")
            is AiStatus.Unavailable -> Text(unavailableLine(st.reason))
        }
    }
}

private val tutorTopics = listOf(
    "Free talk about my day", "Daily standup meeting", "Discussing a bug with a developer",
    "Small talk with a colleague", "Travel and hotel", "Product demo to a customer", "Job interview",
)

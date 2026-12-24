package com.hoangnm27.englishdaily.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.hoangnm27.englishdaily.ai.AiSource
import com.hoangnm27.englishdaily.ai.AiStatus
import com.hoangnm27.englishdaily.ai.isTransient
import com.hoangnm27.englishdaily.ai.unavailableLine
import com.hoangnm27.englishdaily.core.ListenState
import com.hoangnm27.englishdaily.data.Profile
import com.hoangnm27.englishdaily.data.Tracks
import com.hoangnm27.englishdaily.ui.components.InfoCard
import com.hoangnm27.englishdaily.ui.components.KeepAwake
import com.hoangnm27.englishdaily.ui.components.LocalApp
import com.hoangnm27.englishdaily.ui.components.MicBlockedNotice
import com.hoangnm27.englishdaily.ui.components.MicButton
import com.hoangnm27.englishdaily.ui.components.MicIconButton
import com.hoangnm27.englishdaily.ui.components.Screen
import com.hoangnm27.englishdaily.ui.components.appOutlinedColors
import com.hoangnm27.englishdaily.ui.components.rememberListener
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * The AI tutor chat, on Android (MediaPipe, ML Kit) and on iOS (Apple Foundation Models). The conversation itself is
 * [TutorChatState] and [TutorChatContent]; this screen wires the services of the app into them.
 */
@Composable
fun TutorScreen(back: () -> Unit, go: (String) -> Unit, personaId: String? = null) {
    val app = LocalApp.current
    val ai = app.ai ?: return
    val persona = remember(personaId) { app.content.personas.firstOrNull { it.id == personaId } }
    val scope = rememberCoroutineScope()
    val status by ai.status.collectAsState()
    val profile by app.prefs.profile.collectAsState(initial = Profile())
    var topic by remember { mutableStateOf(persona?.let { "Work chat with ${it.nameEn}" } ?: tutorTopics[0]) }
    val topicNow by rememberUpdatedState(topic)
    val levelNow by rememberUpdatedState(profile.level)
    val jobsNow by rememberUpdatedState(Tracks.jobsEnglish(profile.tracks))
    var micLatencyMs by remember { mutableStateOf(0L) } // of the last spoken words put into the field, logged when they are sent
    var micBlocked by remember { mutableStateOf(false) }
    val state = remember {
        TutorChatState(
            scope,
            chat = { history, onPartial -> ai.chat(topicNow, levelNow, history, persona?.systemPrompt, jobsNow, onPartial) },
            speak = { text -> app.tts.speak(text, voiceTag = persona?.voice) },
            onCorrection = { learner, better -> app.progress.logError("tutor", learner, better, "AI tutor sửa") },
            onReplied = { learnerTurns -> app.progress.addXp(2, if (learnerTurns >= 5) "speak" else null) },
            onFailure = { println("BIKID tutor chat failed: $it") },
        )
    }
    val listener = rememberListener()
    val listenState by listener.state.collectAsState()
    val partial by listener.partial.collectAsState()
    LaunchedEffect(Unit) { ai.refresh() }
    // The system model takes seconds on a cold call: load it when the screen opens, and again after it has been idle.
    LaunchedEffect(status is AiStatus.Ready, topic, profile.level) {
        if (status is AiStatus.Ready) while (true) {
            ai.prewarmChat(topic, profile.level, persona?.systemPrompt, Tracks.jobsEnglish(profile.tracks))
            delay(PREWARM_CHECK_MS)
        }
    }

    KeepAwake(
        activity = {
            val listening = listenState == ListenState.LISTENING || listenState == ListenState.HEARING
            if (status is AiStatus.Ready && !state.thinking && (listening || state.input.isNotBlank())) listening to state.input else null
        },
        wake = { ai.wakeChat(profile.level) },
    )

    fun send(text: String) {
        if (text.isBlank() || state.thinking) return
        if (micLatencyMs > 0) { val ms = micLatencyMs; scope.launch { app.progress.logSpeech("tutor", topic, text, 100, ms) } }
        micLatencyMs = 0
        state.send(text)
    }

    // Spoken words go into the field, after what is typed there, and are sent with the send button: typed text is never lost.
    fun addSpoken(text: String, latencyMs: Long) {
        if (text.isBlank()) return
        state.input = if (state.input.isBlank()) text.trim() else state.input.trimEnd() + " " + text.trim()
        micLatencyMs = latencyMs
    }

    Screen(persona?.let { "Chat với ${it.nameEn}" } ?: "AI tutor", back) { pad ->
        Column(Modifier.fillMaxSize().padding(pad).imePadding()) {
            when (val st = status) {
                is AiStatus.Ready -> {}
                else -> {
                    // The download outlives this screen; a composable scope would cancel its progress loop on leaving.
                    AiStatusCard(st, onDownload = { app.scope.launch { ai.download() } }, onRetry = { app.scope.launch { ai.reload() } })
                    if (st is AiStatus.NeedDownload || st is AiStatus.Failed) {
                        Text("Chưa có AI? Vẫn luyện nói được bằng role-play và mini story.", style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(horizontal = 16.dp))
                        TextButton(onClick = { go("roleplay") }, modifier = Modifier.padding(horizontal = 8.dp)) { Text("Mở role-play") }
                    }
                    return@Column
                }
            }
            val src = (status as AiStatus.Ready).source
            // Keyboard open on a wide window: the caption and the topic chips give their height to the conversation.
            val compact = rememberCompactChat()
            if (!compact) Text(
                when (src) {
                    AiSource.GEMINI_NANO -> "Gemini Nano trên máy"
                    AiSource.SYSTEM_MODEL -> "Thử nghiệm - Apple Intelligence chạy trên máy. AI có thể sửa sót hoặc trả lời lạc đề."
                    else -> "Qwen2.5 1.5B chạy offline trên máy"
                },
                style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 6.dp),
            )
            if (persona == null && !compact) LazyRow(Modifier.padding(vertical = 6.dp), contentPadding = PaddingValues(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(tutorTopics) { t -> FilterChip(topic == t, { topic = t; state.clear() }, label = { Text(t) }) }
            }
            val firstMessage = state.msgs.isEmpty()
            TutorChatContent(
                state, Modifier.weight(1f), voiceTag = persona?.voice,
                onSpeak = { app.tts.speak(it, voiceTag = persona?.voice) },
                onSend = { send(it) },
                intro = {
                    InfoCard {
                        if (persona != null) {
                            Text("${persona.nameEn} - ${persona.roleEn}", style = MaterialTheme.typography.titleMedium)
                            Text("Chào và nói bạn đang làm gì, ví dụ: \"Hi ${persona.nameEn}, I am testing the login fix today.\"", style = MaterialTheme.typography.bodyMedium)
                            Text("AI nhỏ nên nhập vai còn đơn giản. Dòng xanh là câu của bạn đã sửa.", style = MaterialTheme.typography.bodySmall)
                        } else {
                            Text("Bắt đầu bằng một câu đơn giản, ví dụ:", style = MaterialTheme.typography.bodyMedium)
                            Text("\"Hi! Today I tested the login page.\"", style = MaterialTheme.typography.titleMedium)
                            Text("AI sẽ sửa câu của bạn (dòng xanh) và hỏi lại một câu.", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                },
                // The big mic is for the very first message; after that the composer is one row: field, mic, send.
                aboveInput = {
                    if (firstMessage) MicButton(listener, allowTyping = false, enabled = !state.thinking, beforeStart = { app.tts.stop() }) { res -> addSpoken(res.text, res.latencyMs) }
                    else if (listenState == ListenState.LISTENING || listenState == ListenState.HEARING) Text(
                        partial.ifBlank { "Đang nghe... nói đi" }, style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(bottom = 4.dp),
                    )
                    if (micBlocked && !firstMessage) MicBlockedNotice()
                },
                inputExtras = {
                    if (!firstMessage) MicIconButton(listener, enabled = !state.thinking, beforeStart = { app.tts.stop() }, onBlocked = { micBlocked = it }) { res -> addSpoken(res.text, res.latencyMs) }
                },
            )
        }
    }
}

/** How often the open screen checks whether the model has gone idle long enough to prewarm again. */
private const val PREWARM_CHECK_MS = 60_000L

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
            is AiStatus.Unavailable -> {
                Text(unavailableLine(st.reason))
                // A reason that can pass (the model is still downloading, Apple Intelligence is off) gets a retry that reads it again.
                if (isTransient(st.reason)) OutlinedButton(colors = appOutlinedColors(), onClick = onRetry) { Text("Thử lại") }
            }
        }
    }
}

private val tutorTopics = listOf(
    "Free talk about my day", "Daily standup meeting", "Discussing a bug with a developer",
    "Small talk with a colleague", "Travel and hotel", "Product demo to a customer", "Job interview",
)

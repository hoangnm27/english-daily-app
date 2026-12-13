package com.hoangnm27.englishdaily.ui.screens

import com.hoangnm27.englishdaily.ui.components.rememberHowTo
import com.hoangnm27.englishdaily.ui.studyInput
import com.hoangnm27.englishdaily.ui.components.HowToCard
import com.hoangnm27.englishdaily.ui.components.ListKind
import com.hoangnm27.englishdaily.ui.components.ListProgressHeader
import com.hoangnm27.englishdaily.ui.components.StateRow
import com.hoangnm27.englishdaily.ui.components.doneCount
import com.hoangnm27.englishdaily.ui.components.rowState
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import com.hoangnm27.englishdaily.ui.components.noAi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.hoangnm27.englishdaily.ai.AiStatus
import com.hoangnm27.englishdaily.data.EmailTemplate
import com.hoangnm27.englishdaily.data.Profile
import com.hoangnm27.englishdaily.ui.components.InfoCard
import com.hoangnm27.englishdaily.ui.components.LevelChips
import com.hoangnm27.englishdaily.ui.components.LocalApp
import com.hoangnm27.englishdaily.ui.components.Pill
import com.hoangnm27.englishdaily.ui.components.Screen
import com.hoangnm27.englishdaily.ui.components.SectionTitle
import com.hoangnm27.englishdaily.ui.components.SpeakButton
import com.hoangnm27.englishdaily.ui.components.rememberLevelFilter
import com.hoangnm27.englishdaily.ui.components.trackView
import kotlinx.coroutines.launch
import com.hoangnm27.englishdaily.ui.components.appOutlinedColors

@Composable
fun EmailListScreen(back: () -> Unit, go: (String) -> Unit) {
    val app = LocalApp.current
    var lvl by rememberLevelFilter()
    val howTo = rememberHowTo("email")
    val done by app.progress.lessons.collectAsState(initial = null)
    val best = done?.associate { it.id to it.bestScore }
    val tv = trackView(app.content.emails) { it.tracks }
    val shown = tv.items.filter { lvl == null || it.level == lvl }
    Screen("Viết email công việc", back) { pad ->
        LazyColumn(
            Modifier.fillMaxSize().padding(pad),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                HowToCard(howTo, "Email ngắn, rõ, lịch sự") {
                    Text(
                        "Đọc mẫu, nghe đọc to, học các câu hay dùng, rồi tự viết lại theo tình huống của bạn. " +
                            "Câu đầu nói mục đích, có số liệu cụ thể (mã hàng, số lượng, ngày), cuối thư cảm ơn và ký tên.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
            tv.chips?.let { item { it() } }
            item { LevelChips(lvl, { lvl = it }, tv.items.groupingBy { it.level }.eachCount()) }
            best?.let { b -> item { ListProgressHeader(doneCount(shown.map { it.id }, b), shown.size) } }
            items(shown, key = { it.id }) { e ->
                // Email always saves 100, so the row shows done or not started and no score.
                StateRow(
                    e.title, best?.let { rowState(ListKind.Email, e.id, it) }, onClick = { go("email/${e.id}") },
                    details = listOf(e.titleVi, e.level),
                ) {
                    Pill(e.level, MaterialTheme.colorScheme.primary)
                    Text(e.title, style = MaterialTheme.typography.titleMedium)
                    Text(e.titleVi, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

/**
 * Quick checks that need no AI: greeting, purpose early, a concrete detail, thanks and sign-off.
 * Works on one-line drafts too (typed or dictated without line breaks).
 */
fun emailChecklist(text: String): List<Pair<Boolean, String>> {
    val t = text.trim()
    val lower = t.lowercase()
    // Text after the greeting ("Dear David," / "Hi Anna,") up to about two sentences.
    val afterGreeting = lower.replaceFirst(Regex("^(dear|hi|hello|good (morning|afternoon))[^,\\n]*[,\\n]?"), "").trim()
    val opening = afterGreeting.split(Regex("(?<=[.?!])\\s+|\\n+")).filter { it.isNotBlank() }.take(2).joinToString(" ")
    return listOf(
        Regex("^(dear|hi|hello|good (morning|afternoon))\\b").containsMatchIn(lower) to
            "Có lời chào ở đầu thư (Dear ..., Hi ...)",
        Regex("\\b(i am writing|i'm writing|i would like|i'd like|could you|can you|please|we need|i need|i want|i am following up|i have a question)\\b")
            .containsMatchIn(opening) to "Nói mục đích ngay sau lời chào (I am writing to..., Could you...)",
        Regex("\\d").containsMatchIn(t) to "Có số liệu cụ thể: số lượng, mã hàng, ngày, giá",
        Regex("\\b(thank|thanks|appreciate)\\b").containsMatchIn(lower) to "Có lời cảm ơn",
        Regex("\\b(regards|sincerely|cheers|best wishes|best,|thanks,|thank you,|many thanks)").containsMatchIn(lower) to
            "Có câu kết và ký tên (Best regards, ...)",
    )
}

@Composable
fun EmailScreen(id: String, back: () -> Unit) {
    val app = LocalApp.current
    @Suppress("DEPRECATION") val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    val e: EmailTemplate = app.content.emails.firstOrNull { it.id == id } ?: return back()
    val profile by app.prefs.profile.collectAsState(initial = Profile())
    val ai by (app.ai?.status ?: noAi).collectAsState()
    var draft by rememberSaveable { mutableStateOf("") }
    var feedback by rememberSaveable { mutableStateOf<String?>(null) }
    var thinking by rememberSaveable { mutableStateOf(false) }
    var checked by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) { app.ai?.refresh() }
    val full = "Subject: ${e.subject}\n\n" + e.body.joinToString("\n\n")

    Screen(e.title, back) { pad ->
        Column(
            Modifier.fillMaxSize().padding(pad).imePadding().padding(16.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            InfoCard {
                Text("Tình huống", style = MaterialTheme.typography.titleMedium)
                Text(e.situationVi, style = MaterialTheme.typography.bodyMedium)
            }
            SectionTitle("Email mẫu")
            InfoCard {
                Text("Subject: ${e.subject}", fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(8.dp))
                e.body.forEach { p ->
                    Text(p, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(bottom = 8.dp))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SpeakButton(Icons.Filled.PlayArrow, "Nghe") { app.tts.speak(e.body.joinToString(" ")) }
                    SpeakButton(Icons.Filled.ContentCopy, "Chép") {
                        clipboard.setText(AnnotatedString(full))
                        app.platform.toast("Đã chép email mẫu")
                    }
                }
            }
            SectionTitle("Câu hay dùng")
            e.phrases.forEach { p ->
                InfoCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(p.en, style = MaterialTheme.typography.bodyLarge)
                            Text(p.vi, style = MaterialTheme.typography.bodySmall)
                        }
                        SpeakButton { app.tts.speak(p.en) }
                    }
                }
            }
            SectionTitle("Tự viết")
            Text("Viết lại email theo tình huống thật của bạn (đổi tên, mã hàng, số lượng, ngày).", style = MaterialTheme.typography.bodySmall)
            OutlinedTextField(
                draft, studyInput { draft = it; checked = false; feedback = null },
                label = { Text("Email của bạn") }, minLines = 6, modifier = Modifier.fillMaxWidth(),
            )
            Button(
                enabled = draft.trim().length >= 20 && !thinking,
                onClick = {
                    checked = true
                    scope.launch {
                        app.progress.completeLesson(e.id, "email", 100, 8)
                        if (ai is AiStatus.Ready) {
                            thinking = true
                            feedback = runCatching { app.ai!!.emailFeedback(e.situationVi, draft.trim(), profile.level) }
                                .getOrElse { "AI chưa trả lời được: ${it.message}" }.ifBlank { "AI chưa trả lời được." }
                            thinking = false
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Kiểm tra email") }
            if (checked) {
                InfoCard {
                    Text("Tự kiểm", style = MaterialTheme.typography.titleMedium)
                    emailChecklist(draft).forEach { (ok, label) ->
                        Text((if (ok) "Có - " else "Chưa - ") + label, color = if (ok) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error)
                    }
                }
                when {
                    thinking -> Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(Modifier.padding(end = 8.dp))
                        Text("AI đang đọc email...")
                    }
                    feedback != null -> InfoCard {
                        Text("AI nhận xét", style = MaterialTheme.typography.titleMedium)
                        Text(feedback!!, style = MaterialTheme.typography.bodyMedium)
                    }
                    app.ai != null && ai !is AiStatus.Ready -> Text(
                        "Cài AI tutor (Cài đặt -> AI tutor offline) để được sửa câu và góp ý giọng văn.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                OutlinedButton(colors = appOutlinedColors(), onClick = back, modifier = Modifier.fillMaxWidth()) { Text("Xong") }
            }
        }
    }
}

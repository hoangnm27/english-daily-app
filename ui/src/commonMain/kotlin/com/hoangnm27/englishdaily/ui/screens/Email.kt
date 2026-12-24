package com.hoangnm27.englishdaily.ui.screens

import com.hoangnm27.englishdaily.ui.theme.levelColor
import com.hoangnm27.englishdaily.ui.components.KeepAwake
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.TextButton
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import com.hoangnm27.englishdaily.ui.components.LocalSnackbar
import com.hoangnm27.englishdaily.ui.components.rememberOnceSaver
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
import com.hoangnm27.englishdaily.ai.unavailableLine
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
                    Pill(e.level, levelColor(e.level))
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EmailScreen(id: String, back: () -> Unit) {
    val app = LocalApp.current
    @Suppress("DEPRECATION") val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    val snackbar = LocalSnackbar.current
    val e: EmailTemplate = app.content.emails.firstOrNull { it.id == id } ?: return back()
    val profile by app.prefs.profile.collectAsState(initial = Profile())
    val ai by (app.ai?.status ?: noAi).collectAsState()
    var tab by rememberSaveable { mutableIntStateOf(0) } // 0 Mẫu, 1 Câu hay dùng, 2 Tự viết
    var draft by rememberSaveable { mutableStateOf("") }
    var feedback by rememberSaveable { mutableStateOf<String?>(null) }
    var feedbackFailed by rememberSaveable { mutableStateOf(false) }
    // Not saved: a request is not running after a restore, so a saved true would leave the button stuck.
    var thinking by remember { mutableStateOf(false) }
    var checked by rememberSaveable { mutableStateOf(false) }
    var confirmed by rememberSaveable { mutableStateOf(false) }
    // Saved, so a restore after process death does not pay the lesson a second time; it is set before the write starts.
    var paid by rememberSaveable { mutableStateOf(false) }
    val saver = rememberOnceSaver(e.id)
    LaunchedEffect(Unit) { app.ai?.refresh() }
    LaunchedEffect(ai is AiStatus.Ready, profile.level) { if (ai is AiStatus.Ready) app.ai?.prewarmEmail(profile.level) }
    KeepAwake({ draft.takeIf { it.isNotBlank() && ai is AiStatus.Ready && !thinking } }) { app.ai?.wakeEmail(profile.level) }
    val full = "Subject: ${e.subject}\n\n" + e.body.joinToString("\n\n")
    val checks = emailChecklist(draft)
    val outcome = if (checked) emailOutcome(checks.count { it.first }, confirmed) else null
    // Finishing is no longer the first tap on "Kiểm tra email": a score is saved when 4 of 5 checks pass, or when the learner
    // says the email is written (v3.20.0, item 14).
    LaunchedEffect(outcome) {
        if (outcome != null && !paid) {
            paid = true
            saver.run { app.progress.completeLesson(e.id, "email", outcome, 8) }
        }
    }

    fun askAi() {
        scope.launch {
            thinking = true; feedbackFailed = false; feedback = null
            val r = runCatching { app.ai!!.emailFeedback(e.situationVi, draft.trim(), profile.level) }
            r.exceptionOrNull()?.let { println("BIKID email feedback failed: $it") }
            val text = r.getOrNull()
            if (text.isNullOrBlank()) feedbackFailed = true else feedback = text
            thinking = false
        }
    }

    Screen(e.title, back) { pad ->
        Column(
            Modifier.fillMaxSize().padding(pad).imePadding().padding(16.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            InfoCard {
                Text("Tình huống", style = MaterialTheme.typography.titleMedium)
                Text(e.situationVi, style = MaterialTheme.typography.bodyMedium)
            }
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                listOf("Mẫu", "Câu hay dùng", "Tự viết").forEachIndexed { i, label ->
                    SegmentedButton(selected = tab == i, onClick = { tab = i }, shape = SegmentedButtonDefaults.itemShape(i, 3)) { Text(label, maxLines = 1) }
                }
            }
            when (tab) {
                0 -> {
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
                                snackbar("Đã chép email mẫu")
                            }
                        }
                    }
                }
                1 -> e.phrases.forEach { p ->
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
                else -> {
                    Text("Viết lại email theo tình huống thật của bạn (đổi tên, mã hàng, số lượng, ngày).", style = MaterialTheme.typography.bodySmall)
                    OutlinedTextField(
                        draft, studyInput { draft = it; checked = false; feedback = null; feedbackFailed = false },
                        label = { Text("Email của bạn") }, minLines = 6, modifier = Modifier.fillMaxWidth(),
                    )
                    Button(
                        enabled = draft.trim().length >= 20 && !thinking,
                        onClick = {
                            checked = true
                            if (ai is AiStatus.Ready) askAi()
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("Kiểm tra email") }
                    if (checked) {
                        InfoCard {
                            Text("Tự kiểm", style = MaterialTheme.typography.titleMedium)
                            checks.forEach { (ok, label) ->
                                Text((if (ok) "Có - " else "Chưa - ") + label, color = if (ok) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error)
                            }
                            if (outcome == null) {
                                emailMissing(checks)?.let { Text(it, modifier = Modifier.padding(top = 6.dp), style = MaterialTheme.typography.bodyMedium) }
                            } else Text("Đã ghi nhận bài này (+8 XP).", modifier = Modifier.padding(top = 6.dp), style = MaterialTheme.typography.bodyMedium)
                        }
                        if (outcome == null) OutlinedButton(
                            colors = appOutlinedColors(), onClick = { confirmed = true }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                        ) { Text("Đánh dấu là đã viết xong") }
                        when {
                            thinking -> Row(verticalAlignment = Alignment.CenterVertically) {
                                CircularProgressIndicator(Modifier.padding(end = 8.dp))
                                Text("AI đang đọc email...")
                            }
                            feedback != null -> InfoCard {
                                Text("AI nhận xét", style = MaterialTheme.typography.titleMedium)
                                Text(feedback!!, style = MaterialTheme.typography.bodyMedium)
                            }
                            feedbackFailed -> InfoCard {
                                Text(aiErrorText(AiErrorKind.Failed), style = MaterialTheme.typography.bodyMedium)
                                TextButton(onClick = { askAi() }) { Text("Thử lại") }
                            }
                            app.ai != null && ai is AiStatus.Unavailable -> Text(
                                unavailableLine((ai as AiStatus.Unavailable).reason),
                                style = MaterialTheme.typography.bodySmall,
                            )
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
    }
}

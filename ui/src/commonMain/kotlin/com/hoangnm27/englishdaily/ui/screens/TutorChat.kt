package com.hoangnm27.englishdaily.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.dp
import com.hoangnm27.englishdaily.ai.ChatMsg
import com.hoangnm27.englishdaily.ui.components.InfoCard
import com.hoangnm27.englishdaily.ui.studyInput
import com.hoangnm27.englishdaily.ui.theme.Good
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * The state of one tutor conversation, without any platform service: the [chat] call (the history ends with the learner's
 * message; the second argument gets the reply so far while it is written) and the [speak] call come in as lambdas, so a UI
 * test can drive it with no `AppServices`. [thinking] is set in the same call as [send], so the typing state shows in the
 * same frame; [partial] is the streamed reply (the typing spinner gives way to a bubble that grows with it).
 *
 * A reply that fails (or fails its checks in the engine) keeps the learner's message and sets [failed], with a retry. The
 * correction of the learner's message ([ChatMsg.better], [ChatMsg.why]) and the spoken reply come only from the final
 * answer, never from a partial. An engine that fixes the sentence and writes the reply at the same time may call the third
 * argument of [chat] earlier: the correction then shows under the learner's message while the reply is still being written
 * (the final answer sets the same text again, and [onCorrection] runs once, with the final answer). [scope] ends with the
 * screen, which cancels the wait.
 */
@Stable
class TutorChatState(
    private val scope: CoroutineScope,
    private val chat: suspend (history: List<ChatMsg>, onPartial: (String) -> Unit, onCorrection: (better: String, why: String?) -> Unit) -> ChatMsg,
    private val speak: (String) -> Unit = {},
    private val onCorrection: suspend (learner: String, better: String) -> Unit = { _, _ -> },
    private val onReplied: suspend (learnerTurns: Int) -> Unit = {},
    private val onFailure: (Throwable) -> Unit = {},
) {
    val msgs = mutableStateListOf<ChatMsg>()
    var input by mutableStateOf("")
    var thinking by mutableStateOf(false)
        private set
    var partial by mutableStateOf<String?>(null)
        private set
    var failed by mutableStateOf(false)
        private set
    private var job: Job? = null

    /** Adds the learner's message and asks for the answer; ignored for blank text or while an answer is awaited. */
    fun send(text: String) {
        if (text.isBlank() || thinking) return
        msgs += ChatMsg(true, text.trim())
        input = ""
        reply()
    }

    /** Asks again for the last learner message after a failure. */
    fun retry() {
        if (!thinking && msgs.lastOrNull()?.fromUser == true) reply()
    }

    /** Starts a new conversation (another topic): stops waiting for an answer and empties the list. */
    fun clear() {
        job?.cancel()
        thinking = false; failed = false; partial = null
        msgs.clear()
    }

    private fun reply() {
        thinking = true
        failed = false
        partial = null
        val asked = msgs.lastIndex
        val askedText = msgs.getOrNull(asked)?.text
        job = scope.launch {
            val answer = try {
                chat(msgs.toList(), { p -> partial = p }) { b, w ->
                    val m = msgs.getOrNull(asked)
                    if (m != null && m.fromUser && m.text == askedText) msgs[asked] = m.copy(better = b, why = w)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                onFailure(e)
                failed = true; thinking = false; partial = null
                return@launch
            }
            // The correction goes on the learner's message, with the computed "why" line under it.
            val i = msgs.lastIndex
            val better = answer.better
            if (better != null && i >= 0) {
                msgs[i] = msgs[i].copy(better = better, why = answer.why)
                onCorrection(msgs[i].text, better)
            }
            msgs += answer.copy(better = null, why = null)
            partial = null
            thinking = false
            speak(answer.text)
            onReplied(msgs.count { it.fromUser })
        }
    }
}

/**
 * The list index the conversation scrolls to after a message or a reply: the latest learner message, so that it (with its
 * correction) and the reply under it are what the learner sees, even when the list is only one bubble high (a tablet held
 * sideways with the keyboard open). When the learner message and the reply fit, the list simply ends at the reply, as before.
 */
fun chatScrollTarget(msgs: List<ChatMsg>): Int = msgs.indexOfLast { it.fromUser }.coerceAtLeast(0)

/** True when the chat should give its height to the conversation: the keyboard is open on a window that is wider than tall. */
fun compactChat(imeVisible: Boolean, windowWidthPx: Int, windowHeightPx: Int): Boolean = imeVisible && windowWidthPx > windowHeightPx

/** Whether the keyboard is open now (the IME inset is above zero) and whether the chat should use its compact layout. */
@Composable
fun rememberCompactChat(): Boolean {
    val imeVisible = WindowInsets.ime.getBottom(LocalDensity.current) > 0
    val size = LocalWindowInfo.current.containerSize
    return compactChat(imeVisible, size.width, size.height)
}

/** The text shown while the learner waits for the first words of an answer. */
const val TUTOR_TYPING_TEXT = "AI đang trả lời..."

/**
 * The conversation and its composer, driven only by [state]. [intro] is the card of an empty conversation, [aboveInput]
 * and [inputExtras] are the platform's microphone controls (above the field, and between the field and the send button).
 */
@Composable
fun TutorChatContent(
    state: TutorChatState,
    modifier: Modifier = Modifier,
    voiceTag: String? = null,
    onSpeak: (String) -> Unit = {},
    onSend: (String) -> Unit = { state.send(it) },
    intro: @Composable () -> Unit = {},
    aboveInput: @Composable () -> Unit = {},
    inputExtras: @Composable RowScope.() -> Unit = {},
) {
    val listState = rememberLazyListState()
    val compact = rememberCompactChat()
    LaunchedEffect(state.msgs.size, state.thinking, state.failed, compact) {
        val n = listState.layoutInfo.totalItemsCount
        if (n > 0) listState.animateScrollToItem(chatScrollTarget(state.msgs.toList()).coerceAtMost(n - 1))
    }
    Column(modifier) {
        LazyColumn(
            Modifier.weight(1f).fillMaxWidth(), state = listState,
            contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (state.msgs.isEmpty()) item { intro() }
            items(state.msgs) { m -> Bubble(m, onSpeak) }
            val streamed = state.partial
            if (state.thinking && streamed != null) item(key = "streaming") { Bubble(ChatMsg(false, streamed), onSpeak = null) }
            else if (state.thinking) item(key = "typing") {
                // A polite live region: a screen reader says that the AI is answering, once, when the node appears.
                Row(
                    Modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    CircularProgressIndicator(Modifier.size(20.dp)); Text(TUTOR_TYPING_TEXT)
                }
            }
            if (state.failed) item(key = "failed") {
                InfoCard {
                    Text(aiErrorText(AiErrorKind.Failed), style = MaterialTheme.typography.bodyMedium)
                    TextButton(onClick = { state.retry() }) { Text("Thử lại") }
                }
            }
        }
        Column(Modifier.padding(12.dp)) {
            aboveInput()
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    state.input, studyInput { state.input = it }, Modifier.weight(1f),
                    placeholder = { Text("Hoặc gõ tiếng Anh...") }, singleLine = true,
                )
                inputExtras()
                IconButton(
                    onClick = { onSend(state.input) }, enabled = !state.thinking && state.input.isNotBlank(), modifier = Modifier.size(48.dp),
                ) { Icon(Icons.AutoMirrored.Filled.Send, "Gửi") }
            }
        }
    }
}

@Composable
private fun Bubble(m: ChatMsg, onSpeak: ((String) -> Unit)?) {
    Box(Modifier.fillMaxWidth(), contentAlignment = if (m.fromUser) Alignment.CenterEnd else Alignment.CenterStart) {
        Column(
            Modifier.widthIn(max = 320.dp).clip(RoundedCornerShape(16.dp))
                .background(if (m.fromUser) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant)
                .padding(12.dp),
        ) {
            Text(m.text, style = MaterialTheme.typography.bodyLarge)
            m.better?.let { Text("Nên nói: $it", color = Good, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 4.dp)) }
            // The computed line ("Sửa: ...") and up to two fixed hints, one Text each; never model text.
            m.why?.lines()?.forEachIndexed { i, line ->
                Text(line, style = if (i == 0) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 2.dp))
            }
            if (!m.fromUser && onSpeak != null) TextButton(onClick = { onSpeak(m.text) }) { Text("Nghe lại") }
        }
    }
}

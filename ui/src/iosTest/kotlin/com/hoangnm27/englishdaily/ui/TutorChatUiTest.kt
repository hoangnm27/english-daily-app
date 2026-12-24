package com.hoangnm27.englishdaily.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.hoangnm27.englishdaily.ai.ChatMsg
import com.hoangnm27.englishdaily.ai.WordDiff
import com.hoangnm27.englishdaily.ui.screens.TUTOR_TYPING_TEXT
import com.hoangnm27.englishdaily.ui.screens.TutorChatContent
import com.hoangnm27.englishdaily.ui.screens.TutorChatState
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.channels.Channel
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * The tutor conversation on iOS (plan v3.23.0, bar C1): a [TutorChatState] whose chat call waits on the test, rendered by
 * [TutorChatContent] with no `AppServices`. The typing state shows in the same frame as the send, the streamed bubble
 * grows in order, the spinner goes away, and the correction and the computed lines come only with the final answer.
 */
@OptIn(ExperimentalTestApi::class)
class TutorChatUiTest {
    private val better = "Last weekend we visited my grandmother."
    private val line = "Sửa: visit -> visited"
    private val finalReply = ChatMsg(false, "Nice! Did you see her house?", better = better, why = line + "\n" + WordDiff.HINT_ED)

    @Test fun typingStateShowsAtOnceThenAStreamedBubbleThenTheCorrection() = runComposeUiTest {
        val partials = Channel<String>(Channel.UNLIMITED)
        val final = CompletableDeferred<ChatMsg>()
        val spoken = mutableListOf<String>()
        lateinit var state: TutorChatState
        setContent {
            val scope = rememberCoroutineScope()
            state = androidx.compose.runtime.remember {
                TutorChatState(
                    scope,
                    chat = { _, onPartial -> for (p in partials) onPartial(p); final.await() },
                    speak = { spoken += it },
                )
            }
            MaterialTheme { TutorChatContent(state) }
        }
        onNodeWithText(TUTOR_TYPING_TEXT).assertDoesNotExist()

        // The send and the typing state are one step: the node exists as soon as the send returns.
        runOnIdle { state.send("Last weekend we visit my grandmother.") }
        assertTrue(state.thinking)
        onNodeWithText(TUTOR_TYPING_TEXT).assertExists()
        onNodeWithText("Last weekend we visit my grandmother.").assertExists()
        onNodeWithContentDescription("Gửi").assertIsNotEnabled()

        // Two partials: the spinner gives way to a bubble that grows in order.
        partials.trySend("Nice!")
        waitForIdle()
        onNodeWithText("Nice!").assertExists()
        onNodeWithText(TUTOR_TYPING_TEXT).assertDoesNotExist()
        partials.trySend("Nice! Did you")
        waitForIdle()
        onNodeWithText("Nice! Did you").assertExists()
        onNodeWithText("Nice!").assertDoesNotExist()
        // Nothing of the correction or the computed line yet, and nothing spoken.
        onNodeWithText("Nên nói: $better").assertDoesNotExist()
        onNodeWithText(line).assertDoesNotExist()
        assertTrue(spoken.isEmpty())

        partials.close()
        final.complete(finalReply)
        waitForIdle()
        onNodeWithText("Nice! Did you see her house?").assertExists()
        onNodeWithText("Nice! Did you").assertDoesNotExist()
        onNodeWithText(TUTOR_TYPING_TEXT).assertDoesNotExist()
        onNodeWithText("Nên nói: $better").assertExists()
        onNodeWithText(line).assertExists()
        onNodeWithText(WordDiff.HINT_ED).assertExists()
        assertEquals(listOf("Nice! Did you see her house?"), spoken)
        assertFalse(state.thinking)
        assertEquals(2, state.msgs.size)
    }

    @Test fun inAListOneBubbleHighTheReplyIsShownAfterALongCorrection() = runComposeUiTest {
        lateinit var state: TutorChatState
        val hint = "Trật tự từ: thường là chủ ngữ + động từ + tân ngữ, rồi mới đến trạng từ."
        setContent {
            val scope = rememberCoroutineScope()
            state = androidx.compose.runtime.remember {
                TutorChatState(scope, chat = { _, _ -> ChatMsg(false, "What do you look for?", better = "I always check the logs before lunch.", why = "Sửa: đổi thứ tự từ\n" + hint) })
            }
            MaterialTheme { Box(Modifier.size(600.dp, 260.dp)) { TutorChatContent(state) } }
        }
        repeat(3) {
            runOnIdle { state.send("Always I check the logs before lunch.") }
            waitForIdle()
        }
        onAllNodesWithText("What do you look for?").onLast().assertIsDisplayed()
        onAllNodesWithText("Nghe lại").onLast().assertIsDisplayed()
    }

    @Test fun aFailedAnswerShowsTheErrorAndARetryThatAsksAgain() = runComposeUiTest {
        var calls = 0
        lateinit var state: TutorChatState
        setContent {
            val scope = rememberCoroutineScope()
            state = androidx.compose.runtime.remember {
                TutorChatState(scope, chat = { _, _ -> calls++; if (calls == 1) error("no answer") else ChatMsg(false, "Okay! What else?") })
            }
            MaterialTheme { TutorChatContent(state) }
        }
        runOnIdle { state.send("Hello") }
        waitForIdle()
        onNodeWithText("AI chưa trả lời được", substring = true).assertExists()
        onNodeWithText(TUTOR_TYPING_TEXT).assertDoesNotExist()
        onNodeWithText("Hello").assertExists() // the learner's message stays
        onNodeWithText("Thử lại").performClick()
        waitForIdle()
        onNodeWithText("Okay! What else?").assertExists()
        onNodeWithText("AI chưa trả lời được", substring = true).assertDoesNotExist()
        assertEquals(2, calls)
    }
}

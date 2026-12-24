package com.hoangnm27.englishdaily.ui

import com.hoangnm27.englishdaily.ai.ChatMsg
import com.hoangnm27.englishdaily.ui.screens.chatScrollTarget
import com.hoangnm27.englishdaily.ui.screens.compactChat
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The conversation view on a wide window with the keyboard open (iPad Air 5 sideways, build 65: one bubble high, the correction scrolled out). */
class ChatLayoutTest {
    private val learner = ChatMsg(true, "I like to drink tea in the morning.", better = "I like to drink tea in the morning.", why = null)
    private val tutor = ChatMsg(false, "Cool! Do you test the app often?")

    @Test fun afterAReplyTheListScrollsToTheLatestLearnerMessageSoItsCorrectionStaysInView() {
        val msgs = listOf(ChatMsg(true, "Hello!"), ChatMsg(false, "Hi!"), learner, tutor)
        assertEquals(2, chatScrollTarget(msgs))
    }

    @Test fun whileTheReplyIsAwaitedTheLatestLearnerMessageIsTheLastItem() {
        assertEquals(2, chatScrollTarget(listOf(ChatMsg(true, "Hello!"), ChatMsg(false, "Hi!"), learner)))
    }

    @Test fun anEmptyOrLearnerlessListScrollsToTheTop() {
        assertEquals(0, chatScrollTarget(emptyList()))
        assertEquals(0, chatScrollTarget(listOf(tutor)))
    }

    @Test fun theChatIsCompactOnlyWithTheKeyboardOpenOnAWideWindow() {
        assertTrue(compactChat(imeVisible = true, windowWidthPx = 2360, windowHeightPx = 1640)) // iPad Air 5 sideways
        assertFalse(compactChat(imeVisible = false, windowWidthPx = 2360, windowHeightPx = 1640))
        assertFalse(compactChat(imeVisible = true, windowWidthPx = 1640, windowHeightPx = 2360)) // portrait keeps its header
    }
}

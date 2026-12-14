package com.hoangnm27.englishdaily.ai

import com.hoangnm27.englishdaily.ui.screens.TutorChatState
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The correction line shows under the learner's message as soon as the engine has it; the reply bubble comes when it is ready. */
class TutorChatEarlyCorrectionTest {
    private fun state(scope: TestScope, gate: CompletableDeferred<Unit>, logged: MutableList<String>, early: Boolean = true) = TutorChatState(
        scope,
        chat = { _, _, onCorrection ->
            if (early) onCorrection("My team is very friendly.", "Sửa: are -> is")
            gate.await()
            ChatMsg(false, "Nice! Is the team big?", better = "My team is very friendly.", why = "Sửa: are -> is")
        },
        onCorrection = { _, better -> logged += better },
    )

    @Test fun theCorrectionShowsBeforeTheReplyAndIsLoggedOnceWithTheFinalAnswer() = runTest {
        val gate = CompletableDeferred<Unit>()
        val logged = mutableListOf<String>()
        val s = state(this, gate, logged)
        s.send("My team are very friendly.")
        runCurrent()
        assertTrue(s.thinking)
        assertEquals(1, s.msgs.size)
        assertEquals("My team is very friendly.", s.msgs[0].better)
        assertEquals("Sửa: are -> is", s.msgs[0].why)
        assertTrue(logged.isEmpty())
        gate.complete(Unit)
        runCurrent()
        assertEquals(2, s.msgs.size)
        assertEquals("My team is very friendly.", s.msgs[0].better)
        assertNull(s.msgs[1].better)
        assertEquals("Nice! Is the team big?", s.msgs[1].text)
        assertEquals(listOf("My team is very friendly."), logged)
    }

    @Test fun anEngineThatNeverCallsTheEarlyCallbackStillGetsTheCorrectionFromTheFinalAnswer() = runTest {
        val gate = CompletableDeferred<Unit>()
        val logged = mutableListOf<String>()
        val s = state(this, gate, logged, early = false)
        s.send("My team are very friendly.")
        runCurrent()
        assertNull(s.msgs[0].better)
        gate.complete(Unit)
        runCurrent()
        assertEquals("My team is very friendly.", s.msgs[0].better)
        assertEquals(2, s.msgs.size)
    }

    @Test fun aCorrectionThatArrivesAfterTheConversationWasClearedIsDropped() = runTest {
        val gate = CompletableDeferred<Unit>()
        val s = state(this, gate, mutableListOf(), early = false)
        s.send("My team are very friendly.")
        runCurrent()
        s.clear()
        gate.complete(Unit)
        runCurrent()
        assertTrue(s.msgs.isEmpty())
    }
}

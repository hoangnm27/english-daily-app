package com.hoangnm27.englishdaily.ai

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class TutorCoreTest {
    private val history = listOf(
        ChatMsg(true, "u1"), ChatMsg(false, "a1", raw = "Better: OK\nReply: a1"), ChatMsg(true, "u2 " + "x".repeat(500)),
        ChatMsg(false, "a2"), ChatMsg(true, "u3"), ChatMsg(false, "a3"), ChatMsg(true, "u4"), ChatMsg(false, "a4"), ChatMsg(true, "u5"),
    )

    /** The 3.22.0 rule of the Android local model, written the way Tutor.complete used to write it. */
    @Test fun localModelWindowIsTheLastSixTurnsCutAt400OfRawOrText() {
        val old = history.takeLast(6).map { (it.raw ?: it.text).take(400) }
        val now = TutorCore.turns(history, maxTurns = 6, maxChars = 400, preferRaw = true).map { it.text }
        assertEquals(old, now)
        assertEquals(history.takeLast(6).map { it.fromUser }, TutorCore.turns(history, 6, 400, true).map { it.fromUser })
        val withRaw = listOf(ChatMsg(false, "shown", raw = "raw text"), ChatMsg(true, "q"))
        assertEquals(listOf("raw text", "q"), TutorCore.turns(withRaw, 6, 400, true).map { it.text })
    }

    /** Gemini Nano: the last eight turns, shown text, not cut. */
    @Test fun nanoWindowIsTheLastEightTurnsUncut() {
        val long = history + ChatMsg(false, "y".repeat(900))
        assertEquals(long.takeLast(8).map { it.text }, TutorCore.turns(long, maxTurns = 8).map { it.text })
    }

    @Test fun iosWindowIsFourTurnsCutAt300AndEndsWithTheLearner() {
        val t = TutorCore.turns(history + ChatMsg(false, "trailing"), maxTurns = 4, maxChars = 300, endWithLearner = true)
        assertEquals(4, t.size)
        assertTrue(t.last().fromUser)
        assertEquals("u5", t.last().text)
        assertTrue(t.all { it.text.length <= 300 })
        val cut = TutorCore.turns(history, maxTurns = 9, maxChars = 300, endWithLearner = true)
        assertEquals(303 - 3, cut[2].text.length) // "u2 " + 500 x, cut to 300
    }

    @Test fun shortAndEmptyHistoryAreFine() {
        assertEquals(emptyList(), TutorCore.turns(emptyList(), 4, 300, endWithLearner = true))
        assertEquals(listOf(TutorCore.Turn(true, "hi")), TutorCore.turns(listOf(ChatMsg(true, "hi")), 4, 300))
        assertEquals(emptyList(), TutorCore.turns(listOf(ChatMsg(false, "only the tutor")), 4, endWithLearner = true))
    }

    @Test fun refusalOpenersInEnglishAndVietnamese() {
        for (t in listOf("Sorry, I can't do that.", "I can't assist with that.", "I cannot help with this", "I'm unable to answer", "Xin lỗi, tôi không biết", "Tôi không thể trả lời")) {
            assertTrue(TutorCore.isRefusal(t), t)
        }
        for (t in listOf("I can't wait for the weekend!", "That sounds nice! What did you buy?", "Sorry for the late reply, how are you?")) {
            assertFalse(TutorCore.isRefusal(t), t)
        }
    }
}

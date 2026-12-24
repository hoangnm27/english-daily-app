package com.hoangnm27.englishdaily.ai

import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/**
 * The topic-chat correction on a conversation of several turns. The iPad run of build 65 showed, from turn 2 on, the
 * previous learner sentence under each learner message ("I like to drink tea in the morning." got "We have a new tester in
 * our team."), because the single chat call let the model fill `better` from an earlier line of the history. Topic chat now
 * works like persona chat: every turn is one fix call that holds the current message alone, then a reply call. The fake below
 * answers like the model of the device run: the Chat call's `better` (if the call is asked for one) is the learner line before
 * the last one, and the fix call answers for the one sentence it sees.
 */
class TutorChatCorrectionTest {
    private val fake = FakeTutorTransport()
    /** The rule layer is off: these tests pin the model calls (the rules have `TutorRulesFirstTest`). */
    private fun engine() = TutorEngine(fake, true, {}, { 0L }, rulesFirst = false)

    private val fixes = mapOf(
        "We has a new tester in our team." to "We have a new tester in our team.",
        "I like to drink tea in the morning." to "I like to drink tea in the morning.",
        "My team are very friendly." to "My team is very friendly.",
        "Yesterday I go to work by bus." to "Yesterday I went to work by bus.",
    )

    private fun learnerLines(prompt: String) = prompt.lines().filter { it.startsWith("Learner: ") }.map { it.removePrefix("Learner: ") }

    private fun laggingModel() {
        fake.responder = { kind, _, prompt ->
            val lines = learnerLines(prompt)
            when (kind) {
                TutorKind.Chat -> fieldsJson(
                    "better" to lines[(lines.size - 2).coerceAtLeast(0)], // the device behaviour; the engine must not use it
                    "reply" to "Good! Do you like it?",
                )
                TutorKind.PersonaFix -> fieldsJson("better" to (fixes[lines.last()] ?: lines.last()))
                else -> null
            }
        }
    }

    private fun history(vararg turns: String): List<ChatMsg> = turns.mapIndexed { i, t -> ChatMsg(i % 2 == 0, t) }

    @Test fun turnTwoShowsTheCorrectionOfTheCurrentMessageNotTheLastOne() = runTest {
        laggingModel()
        val m = engine().chat("Small talk", "A2", history("We has a new tester in our team.", "Nice! Is he good?", "My team are very friendly."))
        assertEquals("My team is very friendly.", m.better)
        assertEquals("Sửa: are -> is", m.why!!.lines().first())
    }

    @Test fun aCorrectCurrentMessageShowsNoCorrection() = runTest {
        laggingModel()
        val m = engine().chat("Small talk", "A2", history("We has a new tester in our team.", "Nice! Is he good?", "I like to drink tea in the morning."))
        assertNull(m.better)
        assertNull(m.why)
    }

    @Test fun everyTurnIsOneFixCallOnTheCurrentMessageAloneThenOneReplyCall() = runTest {
        laggingModel()
        val turns = listOf(
            history("Yesterday I go to work by bus."),
            history("Yesterday I go to work by bus.", "Good! Do you like it?", "My team are very friendly."),
            history("Yesterday I go to work by bus.", "Good! Do you like it?", "My team are very friendly.", "Nice!", "We has a new tester in our team."),
        )
        turns.forEach { h ->
            fake.calls.clear()
            val m = engine().chat("Small talk", "A2", h)
            assertEquals(listOf(TutorKind.PersonaFix, TutorKind.Chat), fake.calls.map { it.kind })
            assertEquals("Learner: " + h.last().text, fake.calls[0].prompt)
            assertEquals("Learner: " + h.last().text, fake.calls[1].prompt.lines().last())
            assertEquals(fixes[h.last().text], m.better)
        }
    }

    @Test fun theChatCallBetterIsIgnoredEvenWhenItLooksValid() = runTest {
        fake.answer(TutorKind.PersonaFix, fieldsJson("better" to "My team is very friendly."))
        fake.answer(TutorKind.Chat, fieldsJson("better" to "Something else entirely.", "reply" to "Good! Do you like it?"))
        val m = engine().chat("Small talk", "A2", history("My team are very friendly."))
        assertEquals("My team is very friendly.", m.better)
    }

    @Test fun aFixThatIsAnotherSentenceShowsNoCorrectionAndKeepsTheReply() = runTest {
        fake.answer(TutorKind.PersonaFix, fieldsJson("better" to "We have a new tester in our team."))
        fake.answer(TutorKind.Chat, fieldsJson("reply" to "Good! Do you like it?"))
        val m = engine().chat("Small talk", "A2", history("I like to drink tea in the morning."))
        assertNull(m.better)
        assertNull(m.why)
        assertEquals("Good! Do you like it?", m.text)
    }

    @Test fun aFailedFixCallKeepsTheReplyAndShowsNoCorrection() = runTest {
        fake.fail(TutorKind.PersonaFix, "guardrail")
        fake.answer(TutorKind.Chat, fieldsJson("reply" to "Good! Do you like it?"))
        val m = engine().chat("Small talk", "A2", history("My team are very friendly."))
        assertNull(m.better)
        assertEquals("Good! Do you like it?", m.text)
    }
}

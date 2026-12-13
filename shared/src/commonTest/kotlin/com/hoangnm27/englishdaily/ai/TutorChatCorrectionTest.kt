package com.hoangnm27.englishdaily.ai

import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/**
 * The topic-chat correction on a conversation of several turns. The iPad run of build 65 showed, from turn 2 on, the
 * previous learner sentence under each learner message ("I like to drink tea in the morning." got "We have a new tester in
 * our team."), while persona chat (a separate one-sentence fix call) was right. The fake below answers like that model:
 * with two or more learner lines in the prompt, `better` of the Chat call is the learner line before the last one.
 */
class TutorChatCorrectionTest {
    private val fake = FakeTutorTransport()
    private fun engine() = TutorEngine(fake, true, {}, { 0L })

    /** What a one-sentence fix call returns for each learner sentence of these tests. */
    private val fixes = mapOf(
        "We has a new tester in our team." to "We have a new tester in our team.",
        "I like to drink tea in the morning." to "I like to drink tea in the morning.",
        "My team are very friendly." to "My team is very friendly.",
        "Yesterday I go to work by bus." to "Yesterday I went to work by bus.",
        "My team is very friendly." to "My team is very friendly.",
    )

    private fun lastLearner(prompt: String, skip: Int = 0): String =
        prompt.lines().filter { it.startsWith("Learner: ") }.map { it.removePrefix("Learner: ") }.let { it[it.size - 1 - skip.coerceAtMost(it.size - 1)] }

    private fun laggingModel() {
        fake.responder = { kind, _, prompt ->
            when (kind) {
                TutorKind.Chat -> {
                    val learners = prompt.lines().count { it.startsWith("Learner: ") }
                    // the device behaviour: from turn 2 on, `better` is the previous learner sentence
                    val better = if (learners >= 2) lastLearner(prompt, 1) else fixes[lastLearner(prompt)] ?: lastLearner(prompt)
                    fieldsJson("better" to better, "reply" to "Good! Do you like it?")
                }
                TutorKind.PersonaFix -> fieldsJson("better" to (fixes[lastLearner(prompt)] ?: lastLearner(prompt)))
                else -> null
            }
        }
    }

    private fun history(vararg turns: String): List<ChatMsg> =
        turns.mapIndexed { i, t -> ChatMsg(i % 2 == 0, t) }

    @Test fun turnTwoShowsTheCorrectionOfTheCurrentMessageNotTheLastOne() = runTest {
        laggingModel()
        val m = engine().chat(
            "Small talk", "A2",
            history("We has a new tester in our team.", "Nice! Is he good?", "My team are very friendly."),
        )
        assertEquals("My team is very friendly.", m.better)
        assertEquals("Sửa: are -> is", m.why!!.lines().first())
    }

    @Test fun aCorrectCurrentMessageShowsNoCorrectionEvenWhenTheModelReturnsTheEarlierSentence() = runTest {
        laggingModel()
        val m = engine().chat(
            "Small talk", "A2",
            history("We has a new tester in our team.", "Nice! Is he good?", "I like to drink tea in the morning."),
        )
        assertNull(m.better)
        assertNull(m.why)
    }

    @Test fun theRepairCallSeesOnlyTheCurrentLearnerSentence() = runTest {
        laggingModel()
        engine().chat("Small talk", "A2", history("Yesterday I go to work by bus.", "Good! Do you like it?", "My team is very friendly."))
        val fix = fake.calls.single { it.kind == TutorKind.PersonaFix }
        assertEquals("Learner: My team is very friendly.", fix.prompt)
    }

    @Test fun theFirstTurnNeedsNoRepairCall() = runTest {
        laggingModel()
        val m = engine().chat("Small talk", "A2", history("Yesterday I go to work by bus."))
        assertEquals("Yesterday I went to work by bus.", m.better)
        assertEquals(1, fake.calls.size)
    }
}

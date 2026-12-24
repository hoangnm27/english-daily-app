package com.hoangnm27.englishdaily.ai

import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The rule layer in front of the fix call (on by default): the model reads the rule's sentence, and the rule's correction survives a bad answer. */
class TutorRulesFirstTest {
    private val fake = FakeTutorTransport()
    private fun engine(rulesFirst: Boolean? = null) =
        if (rulesFirst == null) TutorEngine(fake, true, {}, { 0L }) else TutorEngine(fake, true, {}, { 0L }, rulesFirst)

    private fun history(text: String) = listOf(ChatMsg(true, text))
    private fun fixAnswers(better: String) = fake.answer(TutorKind.PersonaFix, fieldsJson("better" to better))
    private fun replyAnswers() = fake.answer(TutorKind.Chat, fieldsJson("reply" to "Nice! Who comes?"))

    @Test fun byDefaultTheModelReadsTheSentenceAfterTheRule() = runTest {
        assertEquals(true, TutorEngine.RULES_FIRST)
        fixAnswers("We meet on Friday."); replyAnswers()
        val m = engine().chat("Small talk", "A2", history("We meet in Friday."))
        assertEquals(listOf(TutorKind.PersonaFix, TutorKind.Chat), fake.calls.map { it.kind })
        assertEquals("Learner: We meet on Friday.", fake.calls[0].prompt)
        assertEquals("Learner: We meet in Friday.", fake.calls[1].prompt.lines().last()) // the reply call keeps the learner's own words
        assertEquals("We meet on Friday.", m.better)
        assertEquals("Sửa: in -> on", m.why!!.lines().first())
        assertEquals("Nice! Who comes?", m.text)
    }

    @Test fun offShowsTheModelTheLearnersSentence() = runTest {
        fixAnswers("We meet in Friday."); replyAnswers()
        val m = engine(false).chat("Small talk", "A2", history("We meet in Friday."))
        assertEquals("Learner: We meet in Friday.", fake.calls[0].prompt)
        assertNull(m.better)
        assertNull(m.why)
    }

    @Test fun theModelCanFixASecondMistake() = runTest {
        fixAnswers("She always drinks tea at work."); replyAnswers()
        val m = engine().chat("Small talk", "A2", history("She drink always tea at work."))
        assertEquals("Learner: She always drink tea at work.", fake.calls[0].prompt)
        assertEquals("She always drinks tea at work.", m.better)
    }

    @Test fun theRuleStandsWhenTheModelFailsUndoesItOrWritesSomethingElse() = runTest {
        listOf("We meet in Friday.", "Do you like coffee in the morning?", "My cat sleeps all day long.", "Ch\u00fang t\u00f4i g\u1eb7p nhau.", "").forEach {
            fixAnswers(it); replyAnswers()
            assertEquals("We meet on Friday.", engine().chat("Small talk", "A2", history("We meet in Friday.")).better, "model said: $it")
        }
        fake.fail(TutorKind.PersonaFix, "other"); replyAnswers()
        assertEquals("We meet on Friday.", engine().chat("Small talk", "A2", history("We meet in Friday.")).better, "failed call")
    }

    @Test fun withoutARuleTheModelAnswerIsCheckedAsBefore() = runTest {
        fixAnswers("My sister went to school."); replyAnswers()
        assertEquals("My sister went to school.", engine().chat("Small talk", "A2", history("My sister go to school.")).better)
        fixAnswers("Do you like coffee in the morning?"); replyAnswers()
        assertNull(engine().chat("Small talk", "A2", history("My sister go to school.")).better)
        fixAnswers("We meet on Friday."); replyAnswers()
        assertNull(engine().chat("Small talk", "A2", history("We meet on Friday.")).better)
    }

    @Test fun personaChatUsesTheRulesToo() = runTest {
        fixAnswers("I always go to the office by bus.")
        fake.answer(TutorKind.PersonaTalk, "Okay. What did you test?")
        val m = engine().chat("Work", "A2", history("I go always to the office by bus."), persona = "You are Ms Green.")
        assertEquals("Learner: I always go to the office by bus.", fake.calls[0].prompt)
        assertEquals("I always go to the office by bus.", m.better)
        assertTrue(m.why!!.startsWith("Sửa:"))
    }

    @Test fun roleplayFeedbackUsesTheRulesToo() = runTest {
        fake.answer(TutorKind.Feedback, fieldsJson("better" to "I have lunch at my desk."))
        val text = engine().feedback("Where do you eat?", "I have the lunch at my desk.", "A2")
        assertEquals(TutorPrompts.feedbackPrompt("Where do you eat?", "I have lunch at my desk."), fake.calls.single().prompt)
        assertTrue("Câu đúng hơn: I have lunch at my desk." in text, text)
        // A made-up sentence does not lose the rule's correction and needs no second call.
        fake.answer(TutorKind.Feedback, fieldsJson("better" to "What do you do at the weekend?"))
        assertTrue("Câu đúng hơn: I have lunch at my desk." in engine().feedback("Where do you eat?", "I have the lunch at my desk.", "A2"))
        assertEquals(2, fake.calls.size)
    }

    @Test fun roleplayFeedbackWithoutARuleStillRetriesAMadeUpSentence() = runTest {
        fake.answer(TutorKind.Feedback, fieldsJson("better" to "What do you do at the weekend?"))
        fixAnswers("I have two cats.")
        val text = engine().feedback("Do you have a pet?", "I have two cat.", "A2")
        assertEquals(listOf(TutorKind.Feedback, TutorKind.PersonaFix), fake.calls.map { it.kind })
        assertTrue("Câu đúng hơn: I have two cats." in text, text)
    }
}

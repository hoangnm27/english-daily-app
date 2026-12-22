package com.hoangnm27.englishdaily.ai

import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The RULES_FIRST option of the fix call: off by default, and with it on a rule answers before the model is asked. */
class TutorRulesFirstTest {
    private val fake = FakeTutorTransport()
    private fun engine(rulesFirst: Boolean? = null) =
        if (rulesFirst == null) TutorEngine(fake, true, {}, { 0L }) else TutorEngine(fake, true, {}, { 0L }, rulesFirst)

    private fun history(text: String) = listOf(ChatMsg(true, text))

    @Test fun theOptionIsOffByDefault() = runTest {
        assertEquals(false, TutorEngine.RULES_FIRST)
        fake.answer(TutorKind.PersonaFix, fieldsJson("better" to "We meet on Friday."))
        fake.answer(TutorKind.Chat, fieldsJson("reply" to "Nice! Who comes?"))
        val m = engine().chat("Small talk", "A2", history("We meet in Friday."))
        assertEquals(listOf(TutorKind.PersonaFix, TutorKind.Chat), fake.calls.map { it.kind })
        assertEquals("We meet on Friday.", m.better)
    }

    @Test fun offUsesTheModelFixEvenWhenARuleWouldFire() = runTest {
        // The model leaves the mistake in; with the option off nothing corrects it.
        fake.answer(TutorKind.PersonaFix, fieldsJson("better" to "We meet in Friday."))
        fake.answer(TutorKind.Chat, fieldsJson("reply" to "Nice! Who comes?"))
        val m = engine(false).chat("Small talk", "A2", history("We meet in Friday."))
        assertEquals(listOf(TutorKind.PersonaFix, TutorKind.Chat), fake.calls.map { it.kind })
        assertNull(m.better)
        assertNull(m.why)
    }

    @Test fun onAnswersFromTheRuleAndSkipsTheFixCall() = runTest {
        fake.answer(TutorKind.Chat, fieldsJson("reply" to "Nice! Who comes?"))
        val m = engine(true).chat("Small talk", "A2", history("We meet in Friday."))
        assertEquals(listOf(TutorKind.Chat), fake.calls.map { it.kind })
        assertEquals("We meet on Friday.", m.better)
        assertEquals("Sửa: in -> on", m.why!!.lines().first())
        assertEquals("Nice! Who comes?", m.text)
    }

    @Test fun onAsksTheModelWhenNoRuleFires() = runTest {
        fake.answer(TutorKind.PersonaFix, fieldsJson("better" to "My sister went to school."))
        fake.answer(TutorKind.Chat, fieldsJson("reply" to "Cool! Is it far?"))
        val m = engine(true).chat("Small talk", "A2", history("My sister go to school."))
        assertEquals(listOf(TutorKind.PersonaFix, TutorKind.Chat), fake.calls.map { it.kind })
        assertEquals("My sister went to school.", m.better)
    }

    @Test fun onStillAppliesThePlausibilityCheckToTheModelFix() = runTest {
        fake.answer(TutorKind.PersonaFix, fieldsJson("better" to "Do you like coffee in the morning?"))
        fake.answer(TutorKind.Chat, fieldsJson("reply" to "Cool! Is it far?"))
        val m = engine(true).chat("Small talk", "A2", history("My sister go to school."))
        assertNull(m.better)
        assertNull(m.why)
    }

    @Test fun onLeavesACorrectSentenceWithoutACorrection() = runTest {
        fake.answer(TutorKind.PersonaFix, fieldsJson("better" to "We meet on Friday."))
        fake.answer(TutorKind.Chat, fieldsJson("reply" to "Nice! Who comes?"))
        val m = engine(true).chat("Small talk", "A2", history("We meet on Friday."))
        assertNull(m.better)
    }

    @Test fun personaChatUsesTheSameOption() = runTest {
        fake.answer(TutorKind.PersonaTalk, "Okay. What did you test?")
        val m = engine(true).chat("Work", "A2", history("I go always to the office by bus."), persona = "You are Ms Green.")
        assertEquals(listOf(TutorKind.PersonaTalk), fake.calls.map { it.kind })
        assertEquals("I always go to the office by bus.", m.better)
        assertTrue(m.why!!.startsWith("Sửa:"))
    }

    @Test fun theRoleplayRetryUsesTheRuleToo() = runTest {
        // The first feedback answer is a made-up sentence; the retry with the answer alone is the fix call.
        fake.answer(TutorKind.Feedback, fieldsJson("better" to "What do you do at the weekend?"))
        val text = engine(true).feedback("Where do you eat?", "I have the lunch at my desk.", "A2")
        assertEquals(listOf(TutorKind.Feedback), fake.calls.map { it.kind })
        assertTrue("Câu đúng hơn: I have lunch at my desk." in text, text)
    }
}

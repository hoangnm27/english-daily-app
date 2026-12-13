package com.hoangnm27.englishdaily.ai

import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * [WordDiff.plausibleCorrection] and its use in the engine. The wrong pairs are lines of the iPad run of build 65
 * (learner message, `better` shown under it); the role-play pairs use the two echoed `better` texts of that run with the
 * learner answer of the standup scenario (the log kept the `better`, not the answer, so the answers here are illustrative).
 */
class CorrectionGuardTest {
    private val wrong = listOf(
        // topic chat: the previous learner sentence, device log
        "I like to drink tea in the morning." to "We have a new tester in our team.",
        "Thank you for your help." to "I like to drink tea in the morning.",
        "My manager is happy with the report." to "I am very tired today.",
        "I go to the gym on Monday." to "My manager is happy with the report.",
        "I eat lunch at the office." to "Last weekend I visited my parents.",
        "Can you help me, please?" to "I want to learn English every day.",
        "I tested the app on my phone." to "Can you help me, please?",
        "We finished the login test today." to "I agree with you.",
        "The bug is on the payment page." to "We finished the login test yesterday.",
        "I have a meeting at 10 o'clock." to "Yesterday I went to work by bus.",
        "My team is very friendly." to "I have a meeting at 10 o'clock.",
        // role-play: the question echoed (answers illustrative)
        "Yesterday I fix the login bug." to "Yes. Did you find any bugs?",
        "I need help from QA yesterday." to "Do you need any help from the team yesterday?",
    )

    private val right = listOf(
        "Last weekend we visit my grandmother." to "Last weekend we visited my grandmother.",
        "My brother play football every Sunday." to "My brother plays football every Sunday.",
        "I need a umbrella because it is raining." to "I need an umbrella because it is raining.",
        "She is good in math." to "She is good at math.",
        "I like very much music." to "I like music very much.",
        "Yesterday I go to work by bus." to "Yesterday I went to work by bus.",
        "Yesterday I fix the login bug." to "Yesterday I fixed the login bug.",
        "She go market buy apple two for we." to "She went to the new market and bought two apples for us.", // the biggest rewrite we keep: 5 of 8 words
        "We has a new tester." to "We have a new tester.",
        "Yes." to "Yes, I do.",
        "I no like coffee." to "I do not like coffee.",
    )

    @Test fun everyLoggedWrongCorrectionIsRejected() {
        wrong.forEach { (answer, better) -> assertFalse(WordDiff.plausibleCorrection(answer, better), "$answer -> $better") }
    }

    @Test fun everyRealCorrectionIsAccepted() {
        right.forEach { (answer, better) -> assertTrue(WordDiff.plausibleCorrection(answer, better), "$answer -> $better") }
    }

    @Test fun theThresholdSitsBetweenTheTwoGroups() {
        fun kept(a: String, b: String): Double {
            val x = WordDiff.tokens(a).map { it.lowercase() }
            val y = WordDiff.tokens(b).map { it.lowercase() }
            return x.count { w -> y.any { v -> w == v || (w.length >= 4 && v.length >= 4 && w.take(4) == v.take(4)) } }.toDouble() / x.size
        }
        val worstWrong = wrong.filter { !it.second.endsWith("?") }.maxOf { kept(it.first, it.second) }
        val worstRight = right.minOf { kept(it.first, it.second) }
        assertTrue(worstWrong < WordDiff.MIN_KEPT && WordDiff.MIN_KEPT < worstRight, "wrong max $worstWrong, right min $worstRight")
    }

    @Test fun aQuestionIsNotACorrectionOfAStatementButIsOfAQuestion() {
        assertFalse(WordDiff.plausibleCorrection("You find any bugs", "Did you find any bugs?"))
        assertTrue(WordDiff.plausibleCorrection("Do you find any bug?", "Did you find any bugs?"))
    }

    private val fake = FakeTutorTransport()
    private fun engine() = TutorEngine(fake, true, {}, { 0L })

    @Test fun aRoleplayAnswerWithAnEchoedQuestionIsRepairedOnceWithTheAnswerAlone() = runTest {
        fake.answer(TutorKind.Feedback, fieldsJson("better" to "Yes. Did you find any bugs?"))
        fake.answer(TutorKind.PersonaFix, fieldsJson("better" to "Yesterday I fixed the login bug."))
        val shown = engine().feedback("What did you do yesterday?", "Yesterday I fix the login bug.", "A2")
        assertEquals("Câu đúng hơn: Yesterday I fixed the login bug.\nSửa: fix -> fixed\n" + WordDiff.HINT_ED, shown)
        assertEquals("Learner: Yesterday I fix the login bug.", fake.calls.last().prompt)
    }

    @Test fun aRoleplayAnswerStillWrongAfterTheRepairShowsNoCorrectionLine() = runTest {
        fake.answer(TutorKind.Feedback, fieldsJson("better" to "Do you need any help from the team yesterday?"))
        fake.answer(TutorKind.PersonaFix, fieldsJson("better" to "Do you need any help from the team yesterday?"))
        val shown = engine().feedback("Do you need help?", "I need help from QA yesterday.", "A2")
        assertEquals(TutorEngine.NO_FIX, shown)
        assertFalse(shown.contains("Câu đúng hơn"))
        assertEquals(2, fake.calls.size)
    }

    @Test fun aChatBetterThatIsStillWrongAfterTheRepairShowsNoCorrection() = runTest {
        fake.answer(TutorKind.Chat, fieldsJson("better" to "We have a new tester in our team.", "reply" to "Good! Do you like it?"))
        fake.answer(TutorKind.PersonaFix, fieldsJson("better" to "I am very tired today."))
        val m = engine().chat(
            "Small talk", "A2",
            listOf(ChatMsg(true, "We have a new tester in our team."), ChatMsg(false, "Nice!"), ChatMsg(true, "I like to drink tea in the morning.")),
        )
        assertNull(m.better)
        assertNull(m.why)
        assertEquals("Good! Do you like it?", m.text)
    }

    @Test fun aFailedRepairCallKeepsTheReplyAndShowsNoCorrection() = runTest {
        fake.answer(TutorKind.Chat, fieldsJson("better" to "I am very tired today.", "reply" to "Good! Do you like it?"))
        fake.fail(TutorKind.PersonaFix, "guardrail")
        val m = engine().chat("Small talk", "A2", listOf(ChatMsg(true, "My team are friendly.")))
        assertNull(m.better)
        assertEquals("Good! Do you like it?", m.text)
    }

    @Test fun aGoodCorrectionCostsNoExtraCall() = runTest {
        fake.answer(TutorKind.Feedback, fieldsJson("better" to "Yesterday I fixed the login bug."))
        engine().feedback("Q", "Yesterday I fix the login bug.", "A2")
        assertEquals(1, fake.calls.size)
    }

    // ---- one question per reply ----

    @Test fun aReplyWithTwoQuestionsIsCutAfterTheFirst() = runTest {
        fake.answer(TutorKind.Chat, fieldsJson("better" to "I like tea.", "reply" to "Good! Do you work with code? Do you test the app?"))
        val m = engine().chat("Small talk", "A2", listOf(ChatMsg(true, "I like tea.")))
        assertEquals("Good! Do you work with code?", m.text)
    }

    @Test fun theStreamedPartialIsCutTheSameWayAsTheFinalReply() = runTest {
        val full = fieldsJson("better" to "I like tea.", "reply" to "Good! Do you work with code? Do you test the app?")
        fake.answer(TutorKind.Chat, full, partials = listOf(fieldsJson("reply" to "Good! Do you work with code? Do you"), full))
        val seen = mutableListOf<String>()
        val m = engine().chat("Small talk", "A2", listOf(ChatMsg(true, "I like tea.")), onPartial = { seen += it })
        assertEquals(listOf("Good! Do you work with code?"), seen)
        assertEquals(seen.last(), m.text)
    }
}

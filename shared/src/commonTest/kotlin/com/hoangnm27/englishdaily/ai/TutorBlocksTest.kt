package com.hoangnm27.englishdaily.ai

import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The feedback and email blocks, fed the lines the iPad logged in EV3 (plan v3.23.0, run 47; scratchpad ai-check3-ipad.log). */
class TutorBlocksTest {
    private val fake = FakeTutorTransport()
    private fun engine() = TutorEngine(fake)

    private val dash = "\u2013"

    /** learner answer, the model's `better`, `why` and `tip` exactly as logged (the en dash of the log is written as an escape). */
    private class Logged(val learner: String, val better: String, val why: String, val tip: String)

    private val ev3 = listOf(
        Logged(
            "Last weekend we visit my grandmother.", "Last weekend we visited my grandmother.",
            "The wrong word is 'visit' $dash it must be 'visit'.",
            "You can say 'Last weekend, we went to visit my grandmother.' $dash 'went to' sounds natural.",
        ),
        Logged(
            "My brother play football every Sunday.", "My brother plays football every Sunday.",
            "The wrong word is 'play' - it must be 'plays'.",
            "Bạn có thể nói: 'My brother plays football on Sunday.' - Đây là cách nói tự nhiên hơn. (You can say: 'My brother plays football on Sunday.' - This is a more natural way to say it.)",
        ),
        Logged(
            "I need a umbrella because it is raining.", "I need an umbrella because it is raining.",
            "the word 'because' is wrong; it should be 'because it is'.",
            "You can say: I need an umbrella because the weather is bad. (Thời tiết xấu.)",
        ),
        Logged(
            "She is good in math.", "She is good at math.",
            "The wrong word is 'in'; it must be 'at'.",
            "She is good at solving math problems. (Đây là cách nói tự nhiên hơn để nói về khả năng của cô ấy.)",
        ),
        Logged(
            "I like very much music.", "I like music very much.",
            "The wrong word is 'much'; it must be 'much'.",
            "Bạn có thể nói 'Tôi thích âm nhạc rất nhiều' để nghe tự nhiên hơn.",
        ),
        Logged(
            "I usually take the bus to work.", "I usually take the bus to work.",
            "The wrong word is 'go' $dash it must be 'goes'.",
            "You can say: 'I usually take the bus to work.' (This is a common way to say it.)",
        ),
        Logged(
            "My sister works in a hospital.", "My sister works in a hospital.",
            "The wrong word is 'works' - it should be 'work'.",
            "Bạn có thể nói 'My sister works in a hospital.' hoặc 'My sister works in a hospital.' là cách nói tự nhiên.",
        ),
    )

    private val expectedBlocks = listOf(
        "Câu đúng hơn: Last weekend we visited my grandmother.\nSửa: visit -> visited\n" + WordDiff.HINT_ED,
        "Câu đúng hơn: My brother plays football every Sunday.\nSửa: play -> plays\n" + WordDiff.HINT_S,
        "Câu đúng hơn: I need an umbrella because it is raining.\nSửa: a -> an\n" + WordDiff.HINT_A_AN,
        "Câu đúng hơn: She is good at math.\nSửa: in -> at\n" + WordDiff.HINT_PREPOSITION,
        "Câu đúng hơn: I like music very much.\nSửa: đổi thứ tự từ -> I like music very much\n" + WordDiff.HINT_ORDER,
        "Câu đúng hơn: I usually take the bus to work.\nKhông có từ nào cần sửa.",
        "Câu đúng hơn: My sister works in a hospital.\nKhông có từ nào cần sửa.",
    )

    @Test fun theFeedbackBlockOfEachLoggedItemHasBetterAndTheComputedLinesAndNeverTheModelWhyOrTip() = runTest {
        ev3.forEachIndexed { i, item ->
            // the model answered with better, why and tip in EV3; a fake that still sends them proves they are never shown
            fake.answer(TutorKind.Feedback, fieldsJson("better" to item.better, "why" to item.why, "tip" to item.tip))
            val shown = engine().feedback("Do you agree?", item.learner, "A2")
            assertEquals(expectedBlocks[i], shown, "item $i")
            assertTrue(shown.contains(item.better))
            assertFalse(shown.contains(item.why), "why shown for item $i")
            assertFalse(shown.contains(item.tip), "tip shown for item $i")
        }
        assertEquals(ev3.size, fake.calls.size)
    }

    @Test fun theInventedWhyOfTheCorrectSentencesIsAbsent() = runTest {
        listOf(ev3[5], ev3[6]).forEach { item ->
            fake.answer(TutorKind.Feedback, fieldsJson("better" to item.better, "why" to item.why, "tip" to item.tip))
            val shown = engine().feedback("Q", item.learner, "A2")
            assertFalse(shown.contains("go -> goes") || shown.contains("goes") || shown.contains("works -> work") || shown.contains("wrong word"))
            assertFalse(shown.contains("Bạn có thể nói") || shown.contains("common way"))
        }
    }

    @Test fun theFeedbackPromptHasTheQuestionAndTheAnswerButNotAModelAnswerOrAWhyRequest() = runTest {
        fake.answer(TutorKind.Feedback, fieldsJson("better" to "I agree."))
        engine().feedback("Do you agree with the plan?", "I agree.", "A2")
        val c = fake.calls.single()
        assertEquals("Question: Do you agree with the plan?\nLearner answered: I agree.", c.prompt)
        assertFalse(c.instructions.contains("why", ignoreCase = true) || c.instructions.contains("tip", ignoreCase = true))
        assertEquals(TutorKind.Feedback, c.kind)
        assertFalse(c.streamed)
    }

    @Test fun anEmptyVietnameseOrRefusalBetterGivesTheFailedText() = runTest {
        fake.answer(TutorKind.Feedback, fieldsJson("better" to ""))
        fake.answer(TutorKind.Feedback, fieldsJson("better" to "Tôi đồng ý với kế hoạch."))
        fake.answer(TutorKind.Feedback, fieldsJson("better" to "Sorry, I can't help with that."))
        fake.answer(TutorKind.Feedback, "{}")
        fake.fail(TutorKind.Feedback, "guardrail")
        repeat(5) { assertEquals("AI chưa trả lời được.", engine().feedback("Q", "I agree", "A2")) }
    }

    @Test fun aFeedbackThatChangesManyWordsShowsBetterWithoutALine() = runTest {
        fake.answer(TutorKind.Feedback, fieldsJson("better" to "She went to the new market and bought two apples for us."))
        assertEquals(
            "Câu đúng hơn: She went to the new market and bought two apples for us.",
            engine().feedback("Q", "She go market buy apple two for we.", "A2"),
        )
    }

    // ---- email ----

    private val email = "Hi Anna, I finish the test report for the login feature. Two test failed and I attach the screenshot. " +
        "Can you check it before tomorrow morning? I fix the bug if you agree. Thanks, Linh"
    private val rewrite = "Hi Anna,\n\nI finished the test report for the login feature. Two tests failed, and I attached the screenshot. " +
        "Could you please check it before tomorrow morning? I will fix the bug if you agree.\n\nThanks,\nLinh"
    private val meta = fieldsJson(
        "tone" to "Rất lịch sự và rõ ràng", "missing" to "Không thiếu",
        "tip" to "Please review the report and let me know if there are any issues - Hãy xem lại báo cáo và cho tôi biết nếu có vấn đề nào",
    )

    @Test fun theEmailBlockShowsRewriteAndToneAndNeverATipADiffOrAMissingLine() = runTest {
        fake.answer(TutorKind.EmailRewrite, rewrite)
        fake.answer(TutorKind.EmailMeta, meta)
        val shown = engine().emailFeedback("Report a bug", email, "A2")
        assertEquals("Bản viết lại:\n$rewrite\n\nGiọng văn: Rất lịch sự và rõ ràng", shown)
        assertFalse(shown.contains("Please review the report") || shown.contains("Sửa:"))
        assertEquals(listOf(TutorKind.EmailRewrite, TutorKind.EmailMeta), fake.calls.map { it.kind })
        assertTrue(fake.calls.all { it.prompt == "Situation: Report a bug\nLearner's email:\n$email" })
    }

    @Test fun aRewriteUnderSixtyPercentOfTheInputWordsOrWithVietnameseLettersIsNotShown() = runTest {
        fake.answer(TutorKind.EmailRewrite, "Hi Anna, thanks. Linh")
        fake.answer(TutorKind.EmailMeta, meta)
        assertEquals("Giọng văn: Rất lịch sự và rõ ràng", engine().emailFeedback("S", email, "A2"))
        fake.answer(TutorKind.EmailRewrite, "$rewrite Cảm ơn bạn nhiều.")
        fake.answer(TutorKind.EmailMeta, meta)
        assertFalse(engine().emailFeedback("S", email, "A2").contains("Bản viết lại"))
    }

    @Test fun anEmailWithNoUsablePartFailsAndAFailedMetaKeepsTheRewrite() = runTest {
        fake.fail(TutorKind.EmailRewrite, "context")
        fake.fail(TutorKind.EmailMeta, "guardrail")
        assertEquals("context", assertFailsWith<TutorFailed> { engine().emailFeedback("S", email, "A2") }.code)
        fake.answer(TutorKind.EmailRewrite, rewrite)
        fake.fail(TutorKind.EmailMeta, "guardrail")
        assertEquals("Bản viết lại:\n$rewrite", engine().emailFeedback("S", email, "A2"))
    }

    @Test fun theMissingLineIsHiddenByDefaultAndTheToneStays() = runTest {
        // iPad run of build 65: the model did not name the missing deadline, so the "Thiếu:" line is off
        assertFalse(TutorEngine.SHOW_MISSING)
        fake.answer(TutorKind.EmailRewrite, rewrite)
        fake.answer(TutorKind.EmailMeta, fieldsJson("tone" to "Rất lịch sự và rõ ràng", "missing" to "Thiếu hạn chót"))
        val shown = engine().emailFeedback("Report a bug", email, "A2")
        assertFalse(shown.contains("Thiếu"))
        assertTrue(shown.contains("Giọng văn: Rất lịch sự và rõ ràng"))
    }

    @Test fun streamingIsOffByDefaultOnIos() {
        assertFalse(TutorEngine.STREAM_DEFAULT)
    }

    // ---- availability rules ----

    @Test fun everyBridgeAvailabilityStringMapsToAnEnumOrAvailable() {
        assertNull(parseAvailability("available"))
        assertEquals(TutorAvailability.DeviceNotEligible, parseAvailability("deviceNotEligible"))
        assertEquals(TutorAvailability.AppleIntelligenceNotEnabled, parseAvailability("appleIntelligenceNotEnabled"))
        assertEquals(TutorAvailability.ModelNotReady, parseAvailability("modelNotReady"))
        assertEquals(TutorAvailability.UnsupportedLanguage, parseAvailability("unsupportedLanguage"))
        assertEquals(TutorAvailability.Other, parseAvailability("other:something"))
        assertEquals(TutorAvailability.Other, parseAvailability(""))
    }

    @Test fun theStaticFeatureRuleHidesOnlyWhatCanNeverWork() {
        assertTrue(tutorFeatureOn(null))
        assertFalse(tutorFeatureOn(TutorAvailability.DeviceNotEligible))
        assertFalse(tutorFeatureOn(TutorAvailability.UnsupportedLanguage))
        assertTrue(tutorFeatureOn(TutorAvailability.AppleIntelligenceNotEnabled))
        assertTrue(tutorFeatureOn(TutorAvailability.ModelNotReady))
        assertTrue(tutorFeatureOn(TutorAvailability.Other))
    }

    @Test fun theSmokeLineNamesTheAvailabilityAndTheOrtBridge() {
        assertEquals("BIKID ai fm=available ort=present", aiSmokeLine("available", true))
        assertEquals("BIKID ai fm=unavailable:deviceNotEligible ort=absent", aiSmokeLine("deviceNotEligible", false))
        assertEquals("BIKID ai fm=unavailable:other:x ort=present", aiSmokeLine("other:x", true))
        assertEquals("BIKID ai fm=unavailable:nobridge ort=absent", aiSmokeLine(null, false))
    }
}

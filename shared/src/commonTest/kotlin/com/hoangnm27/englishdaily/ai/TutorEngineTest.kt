package com.hoangnm27.englishdaily.ai

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class TutorEngineTest {
    private val fake = FakeTutorTransport()
    private val logs = mutableListOf<String>()
    private var clock = 0L
    /** The rule layer is off: these tests pin the model path (the rules have `TutorRulesFirstTest`). */
    private fun engine(stream: Boolean = true) = TutorEngine(fake, stream, { logs += it }, { clock }, rulesFirst = false)

    private fun chatJson(better: String, reply: String) = fieldsJson("better" to better, "reply" to reply)

    /** A fix call that has nothing queued answers with the learner's sentence unchanged: no correction. */
    init {
        fake.responder = { kind, _, prompt ->
            if (kind == TutorKind.PersonaFix && prompt.startsWith("Learner: ")) fieldsJson("better" to prompt.removePrefix("Learner: ")) else null
        }
    }
    private fun chatCalls() = fake.calls.filter { it.kind == TutorKind.Chat }
    private fun learner(text: String) = listOf(ChatMsg(true, text))

    // ---- chat mapping ----

    @Test fun aStructuredReplyMapsToReplyAndCorrectionWithTheComputedWhy() = runTest {
        fake.answer(TutorKind.PersonaFix, fieldsJson("better" to "Last weekend we visited my grandmother."))
        fake.answer(TutorKind.Chat, fieldsJson("reply" to "Nice! Did you see her house?"))
        val m = engine().chat("Daily life", "A2", learner("Last weekend we visit my grandmother."))
        assertEquals("Nice! Did you see her house?", m.text)
        assertEquals("Last weekend we visited my grandmother.", m.better)
        assertEquals("Sửa: visit -> visited\n" + WordDiff.HINT_ED, m.why)
        assertFalse(m.fromUser)
    }

    @Test fun anEqualOrEmptyBetterMeansNoCorrectionAndIsNeverFoldedIntoTheReply() = runTest {
        fake.answer(TutorKind.Chat, chatJson("I usually take the bus to work!", "Good! Do you live near the bus stop?"))
        fake.answer(TutorKind.Chat, chatJson("", "Good! Do you live near the bus stop?"))
        fake.answer(TutorKind.Chat, """{"reply":"Good! Do you live near the bus stop?"}""")
        repeat(3) {
            val m = engine().chat("Daily life", "A2", learner("I usually take the bus to work."))
            assertNull(m.better)
            assertNull(m.why)
            assertEquals("Good! Do you live near the bus stop?", m.text)
        }
    }

    @Test fun aBetterWithVietnameseLettersIsDropped() = runTest {
        fake.answer(TutorKind.Chat, chatJson("Tôi đã đi chợ.", "Nice! What did you buy?"))
        val m = engine().chat("Daily life", "A2", learner("Yesterday I go to the market."))
        assertNull(m.better)
        assertEquals("Nice! What did you buy?", m.text)
    }

    @Test fun aReplyThatIsEmptyVietnameseOrARefusalFails() = runTest {
        fake.answer(TutorKind.Chat, chatJson("Yes.", ""))
        fake.answer(TutorKind.Chat, chatJson("Yes.", "Chào bạn, bạn khỏe không?"))
        fake.answer(TutorKind.Chat, chatJson("Yes.", "Sorry, I can't help with that."))
        repeat(3) { assertFailsWith<TutorFailed> { engine().chat("Daily life", "A2", learner("Hello there")) } }
    }

    @Test fun aTransportErrorSurfacesAsTutorFailedWithItsCode() = runTest {
        fake.fail(TutorKind.Chat, "guardrail")
        val e = assertFailsWith<TutorFailed> { engine().chat("Daily life", "A2", learner("Hello")) }
        assertEquals("guardrail", e.code)
    }

    @Test fun aRewriteOfManyChangesShowsBetterWithoutALine() = runTest {
        fake.answer(TutorKind.PersonaFix, fieldsJson("better" to "She went to the new market and bought two apples for us."))
        fake.answer(TutorKind.Chat, fieldsJson("reply" to "Nice! What else?"))
        val m = engine().chat("Daily life", "A2", learner("She go market buy apple two for we."))
        assertNotNull(m.better)
        assertNull(m.why)
    }

    @Test fun contextOverflowRetriesOnceWithFewerTurnsThenSaysTooLong() = runTest {
        val history = listOf(
            ChatMsg(true, "one"), ChatMsg(false, "two"), ChatMsg(true, "three"), ChatMsg(false, "four"), ChatMsg(true, "five " + "x".repeat(400)),
        )
        fake.fail(TutorKind.Chat, "context")
        fake.answer(TutorKind.Chat, chatJson("five " + "x".repeat(400) + " ok", "Okay! Tell me more?"))
        val m = engine().chat("Daily life", "A2", history)
        assertEquals("Okay! Tell me more?", m.text)
        assertEquals(2, chatCalls().size)
        assertEquals(4, chatCalls()[0].prompt.lines().size)
        val retry = chatCalls()[1].prompt.lines()
        assertEquals(listOf("Tutor: four", "Learner: five " + "x".repeat(145)), retry)
        fake.calls.clear()
        fake.fail(TutorKind.Chat, "context")
        fake.fail(TutorKind.Chat, "context")
        val again = engine().chat("Daily life", "A2", history)
        assertEquals(TutorEngine.TOO_LONG, again.text)
        assertEquals(2, chatCalls().size)
    }

    @Test fun theHistoryKeepsFourTurnsCutAt300CharactersEndsWithTheLearnerAndHasNoChatMl() = runTest {
        val history = listOf(
            ChatMsg(true, "u1"), ChatMsg(false, "a1"), ChatMsg(true, "u2"), ChatMsg(false, "a2"),
            ChatMsg(true, "u3 " + "y".repeat(500)), ChatMsg(false, "a3"), ChatMsg(true, "u4"),
            ChatMsg(false, "orphan assistant turn at the end"),
        )
        fake.answer(TutorKind.Chat, chatJson("u4", "Okay!"))
        engine().chat("Daily life", "A2", history)
        val c = chatCalls().single()
        val lines = c.prompt.lines()
        assertEquals(listOf("Tutor: a2", "Learner: u3 " + "y".repeat(297), "Tutor: a3", "Learner: u4"), lines)
        listOf(c.prompt, c.instructions).forEach { assertFalse(it.contains("<|im_start|>") || it.contains("<|im_end|>")) }
        assertEquals(TutorKind.Chat, c.kind)
    }

    @Test fun theChatInstructionsCarryLevelTopicAndJobsAndNoHistory() {
        val i = TutorPrompts.chat("Travel and hotel", "B1", "retail")
        assertTrue(i.contains("CEFR level B1") && i.contains("Topic: Travel and hotel.") && i.contains("The learner works in: retail."))
        assertFalse(TutorPrompts.chat("Travel", "B1", null).contains("The learner works in"))
    }

    @Test fun theChatPromptsNameTheLastMessageAndAskForOneQuestion() {
        val chat = TutorPrompts.chat("Small talk", "A2", null)
        assertTrue(chat.contains("last line that starts with \"Learner:\""))
        assertTrue(chat.contains("Ask only one question, never two"))
        assertFalse(chat.contains("better")) // the chat call writes the reply only; the correction is its own call
        assertTrue(TutorPrompts.personaTalk("You are Mr Brown.", "A2").contains("exactly one question (never two)"))
        // iPad build 69: replies drifted to the learner's job on every topic and repeated earlier lines.
        val withJobs = TutorPrompts.chat("Daily life", "A2", "QA tester")
        assertTrue(withJobs.contains("only when the learner brings it up"))
        assertTrue(!withJobs.contains("Use examples from that work"))
        assertTrue(withJobs.contains("Never repeat a sentence or a question"))
        assertTrue(TutorPrompts.personaTalk("You are Mr Brown.", "A2").contains("Never repeat a question you already asked"))
        assertTrue(TutorPrompts.feedback("A2").contains("Never write the question"))
        assertTrue(TutorPrompts.personaFix("A2").contains("Never write a different sentence"))
    }

    // ---- persona ----

    private val persona = "You are Mr Brown, a project manager at a software company. Speak plainly."

    @Test fun thePersonaPairFixesThenAnswersAndLosesTheSpeakerLabel() = runTest {
        fake.answer(TutorKind.PersonaFix, fieldsJson("better" to "The developer fixed the login bug yesterday."))
        fake.answer(TutorKind.PersonaTalk, "Mr Brown: Good! Next, we test the new feature. Did you test the login again?")
        val m = engine().chat("x", "A2", learner("The developer fix the login bug yesterday."), persona = persona)
        assertEquals(listOf(TutorKind.PersonaFix, TutorKind.PersonaTalk), fake.calls.map { it.kind })
        assertEquals("Good! Next, we test the new feature. Did you test the login again?", m.text)
        assertEquals("The developer fixed the login bug yesterday.", m.better)
        assertEquals("Sửa: fix -> fixed\n" + WordDiff.HINT_ED, m.why)
        assertTrue(fake.calls[1].instructions.startsWith(persona))
    }

    @Test fun aLabelIsOnlyStrippedWhenThePersonaNamesTheSpeaker() = runTest {
        fake.answer(TutorKind.PersonaFix, fieldsJson("better" to "Hello"))
        fake.answer(TutorKind.PersonaTalk, "Remember: always test first. Did you?")
        val m = engine().chat("x", "A2", learner("Hello"), persona = persona)
        assertEquals("Remember: always test first. Did you?", m.text)
    }

    @Test fun aBlankOrFailedFixDoesNotLoseTheInCharacterReply() = runTest {
        fake.fail(TutorKind.PersonaFix, "other:Whatever")
        fake.answer(TutorKind.PersonaTalk, "Mr Brown: Okay. What is the plan?")
        val m = engine().chat("x", "A2", learner("We has a demo."), persona = persona)
        assertEquals("Okay. What is the plan?", m.text)
        assertNull(m.better)
        fake.answer(TutorKind.PersonaFix, fieldsJson("better" to ""))
        fake.answer(TutorKind.PersonaTalk, "Okay.")
        assertNull(engine().chat("x", "A2", learner("We has a demo."), persona = persona).better)
    }

    @Test fun aPersonaReplyThatIsBlankAfterCleaningBecomesTheDefaultLine() = runTest {
        fake.answer(TutorKind.PersonaFix, fieldsJson("better" to "Hi"))
        fake.answer(TutorKind.PersonaTalk, "   \n")
        assertEquals("Okay. What else?", engine().chat("x", "A2", learner("Hi"), persona = persona).text)
    }

    // ---- streaming ----

    @Test fun partialsArriveInOrderAndTheLastEqualsTheFinalReply() = runTest {
        fake.answer(TutorKind.PersonaFix, fieldsJson("better" to "Last weekend we visited my grandmother."))
        fake.answer(
            TutorKind.Chat, chatJson("Last weekend we visited my grandmother.", "Nice! Did you see her house?"),
            partials = listOf("{}", fieldsJson("better" to "Last weekend we"), fieldsJson("better" to "Last weekend we visited my grandmother.", "reply" to "Nice!"),
                fieldsJson("better" to "Last weekend we visited my grandmother.", "reply" to "Nice! Did you"),
                chatJson("Last weekend we visited my grandmother.", "Nice! Did you see her house?")),
        )
        val seen = mutableListOf<String>()
        val m = engine().chat("Daily life", "A2", learner("Last weekend we visit my grandmother."), onPartial = { seen += it })
        assertEquals(listOf("Nice!", "Nice! Did you", "Nice! Did you see her house?"), seen)
        assertEquals(m.text, seen.last())
        assertTrue(chatCalls().single().streamed)
        // better, the line and the hints come only from the final JSON: no partial carried them
        assertTrue(seen.none { it.contains("Sửa") || it.contains("visited") })
        assertEquals("Sửa: visit -> visited\n" + WordDiff.HINT_ED, m.why)
    }

    @Test fun aPartialReplyWithVietnameseLettersOrARefusalStartIsHeldBack() = runTest {
        fake.answer(
            TutorKind.Chat, chatJson("Yes.", "Great! Tell me more."),
            partials = listOf(
                fieldsJson("reply" to "Chào"), fieldsJson("reply" to "Sorry, I can"), fieldsJson("reply" to "Great!"),
                chatJson("Yes.", "Great! Tell me more."),
            ),
        )
        val seen = mutableListOf<String>()
        engine().chat("Daily life", "A2", learner("Yes"), onPartial = { seen += it })
        assertEquals(listOf("Great!", "Great! Tell me more."), seen)
    }

    @Test fun anErrorAfterSomePartialsSurfacesAsTheErrorAndKeepsNoHalfText() = runTest {
        fake.fail(TutorKind.Chat, "guardrail", partials = listOf(fieldsJson("reply" to "Nice")))
        val seen = mutableListOf<String>()
        val e = assertFailsWith<TutorFailed> { engine().chat("Daily life", "A2", learner("Hi"), onPartial = { seen += it }) }
        assertEquals("guardrail", e.code)
        assertEquals(listOf("Nice"), seen) // what the screen already showed; the screen replaces it with the failure text
    }

    @Test fun anEmptyObjectKeepsTheTypingStateBecauseNothingIsShown() = runTest {
        fake.answer(TutorKind.Chat, chatJson("Hi", "Hello there!"), partials = listOf("{}", "{}"))
        val seen = mutableListOf<String>()
        engine().chat("Daily life", "A2", learner("Hi"), onPartial = { seen += it })
        assertTrue(seen.isEmpty())
    }

    @Test fun tutorStreamOffUsesRespondAndNeverCallsOnPartial() = runTest {
        fake.answer(TutorKind.Chat, chatJson("Hi", "Hello there!"), partials = listOf(fieldsJson("reply" to "Hello")))
        val seen = mutableListOf<String>()
        val m = engine(stream = false).chat("Daily life", "A2", learner("Hi"), onPartial = { seen += it })
        assertFalse(chatCalls().single().streamed)
        assertTrue(seen.isEmpty())
        assertEquals("Hello there!", m.text)
    }

    @Test fun aCancelledCallStopsWaitingAndIsLoggedAsCancelled() = runTest {
        val gate = CompletableDeferred<Unit>()
        fake.answer(TutorKind.Chat, chatJson("Hi", "Hello there!"), partials = listOf(fieldsJson("reply" to "Hello")), gate = gate)
        val seen = mutableListOf<String>()
        val job = launch(start = CoroutineStart.UNDISPATCHED) { engine().chat("Daily life", "A2", learner("Hi"), onPartial = { seen += it }) }
        assertEquals(listOf("Hello"), seen)
        job.cancelAndJoin()
        assertTrue(job.isCancelled)
        assertTrue(logs.any { it.startsWith("tutor kind=chat") && it.contains("err=cancelled") }, logs.toString())
    }

    @Test fun theLogLineHasKindMillisecondsErrorAndTheFirstPartial() = runTest {
        fake.answer(TutorKind.Chat, chatJson("Hi", "Hello there!"), partials = listOf(fieldsJson("reply" to "Hello")))
        engine().chat("Daily life", "A2", learner("Hi"), onPartial = {})
        assertEquals(listOf("tutor kind=persona_fix ms=0 err=none", "tutor kind=chat ms=0 err=none first=0"), logs)
    }

    // ---- prewarm ----

    @Test fun openingPrewarmsOnceTheFirstSendDoesNotPrewarmAgainAndAReopenWithinFiveMinutesDoesNot() = runTest {
        val e = engine()
        assertTrue(e.prewarmChat("Daily life", "A2", null, null))
        assertEquals(1, fake.prewarms.size)
        assertEquals(TutorKind.PersonaFix, fake.prewarms[0].first) // the first call of every chat turn is the fix call
        assertEquals(TutorPrompts.personaFix("A2"), fake.prewarms[0].second)
        fake.answer(TutorKind.Chat, chatJson("Hi", "Hello there!"))
        clock = 10_000
        e.chat("Daily life", "A2", learner("Hi"))
        assertEquals(1, fake.prewarms.size)
        assertEquals(TutorPrompts.personaFix("A2"), fake.calls.first().instructions) // the send uses the instructions that were prewarmed
        clock = 200_000
        assertFalse(e.prewarmChat("Daily life", "A2", null, null))
        assertEquals(1, fake.prewarms.size)
    }

    @Test fun aReopenAfterMoreThanFiveMinutesIdlePrewarmsAgain() = runTest {
        val e = engine()
        e.prewarmChat("Daily life", "A2", null, null)
        clock = TutorEngine.IDLE_MS
        assertFalse(e.prewarmChat("Daily life", "A2", null, null))
        clock = TutorEngine.IDLE_MS + 1
        assertTrue(e.prewarmChat("Daily life", "A2", null, null))
        assertEquals(2, fake.prewarms.size)
    }

    @Test fun aSendWithOtherInstructionsThanTheWarmSessionStillWorks() = runTest {
        val e = engine()
        e.prewarmChat("Daily life", "A2", null, null)
        fake.answer(TutorKind.Chat, chatJson("Hi", "Hello there!"))
        val m = e.chat("Job interview", "B1", learner("Hi"))
        assertEquals("Hello there!", m.text)
        assertEquals(TutorPrompts.chat("Job interview", "B1", null), chatCalls().single().instructions)
    }

    @Test fun writingWakesAModelThatWasIdleForAFewSecondsButNotABusyOne() = runTest {
        val e = engine()
        e.prewarmChat("Daily life", "A2", null, null)
        clock = TutorEngine.WAKE_MS
        assertFalse(e.wakeChat("A2"))
        clock = TutorEngine.WAKE_MS + 1
        assertTrue(e.wakeChat("A2"))
        assertEquals(TutorKind.PersonaFix to TutorPrompts.personaFix("A2"), fake.prewarms.last()) // the session the fix call then uses
        clock += TutorEngine.WAKE_MS + 1
        assertTrue(e.wakeFeedback("A2"))
        assertEquals(TutorKind.Feedback to TutorPrompts.feedback("A2"), fake.prewarms.last())
        clock += TutorEngine.WAKE_MS + 1
        assertTrue(e.wakeEmail("A2"))
        assertEquals(TutorKind.EmailRewrite to TutorPrompts.emailRewrite("A2"), fake.prewarms.last())
    }

    @Test fun eachScreenPrewarmsTheKindOfItsFirstCall() {
        val e = engine()
        e.prewarmChat("x", "A2", persona, null)
        assertEquals(TutorKind.PersonaFix, fake.prewarms.last().first)
        clock = TutorEngine.IDLE_MS + 1
        e.prewarmFeedback("A2")
        assertEquals(TutorKind.Feedback, fake.prewarms.last().first)
        clock += TutorEngine.IDLE_MS + 1
        e.prewarmEmail("A2")
        assertEquals(TutorKind.EmailRewrite, fake.prewarms.last().first)
    }

    // ---- availability ----

    @Test fun theEngineReadsTheTransportAvailability() {
        assertNull(engine().availability())
        fake.availabilityText = "modelNotReady"
        assertEquals(TutorAvailability.ModelNotReady, engine().availability())
    }
}

package com.hoangnm27.englishdaily.ai

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * The change set after the G1 run on the iPad (build 71): the fix prompts with a checklist and examples, the reply prompts
 * (last message only, no echo, a different opener), the fix call and the reply call at the same time, and an email rewrite
 * that equals the email.
 */
class TutorTuneTest {
    private val fake = FakeTutorTransport()
    private val logs = mutableListOf<String>()
    private var clock = 0L
    private fun engine() = TutorEngine(fake, true, { logs += it }, { clock })

    private fun learner(vararg turns: String): List<ChatMsg> = turns.mapIndexed { i, t -> ChatMsg(i % 2 == 0, t) }
    private val fixJson = fieldsJson("better" to "My team is very friendly.")
    private val replyJson = fieldsJson("reply" to "Nice! Is the team big?")

    // ---- prompts ----

    @Test fun theFixPromptsCarryTheChecklistAndEveryExample() {
        listOf(TutorPrompts.personaFix("A2"), TutorPrompts.feedback("A2")).forEach { p ->
            assertTrue(p.contains("remove an extra the"), p)
            assertTrue(p.contains("on + a day") && p.contains("at + a clock time"), p)
            assertTrue(p.contains("go before the main verb and after be"), p)
            TutorPrompts.FIX_EXAMPLES.forEach { (wrong, right) -> assertTrue(p.contains("\"$wrong\" -> \"$right\""), wrong) }
            assertTrue(p.contains("repeat it exactly"))
        }
        // The three classes of the G1 run that were missed, and one sentence that is already right.
        val classes = TutorPrompts.FIX_EXAMPLES
        assertTrue(classes.any { (w, r) -> w.contains("the lunch") && !r.contains("the") })
        assertTrue(classes.any { (w, r) -> w.contains(" in Tuesday") && r.contains(" on Tuesday") })
        assertTrue(classes.any { (w, r) -> w.contains("never is") && r.contains("is never") })
        assertTrue(classes.any { (w, r) -> w == r })
        assertTrue(TutorPrompts.personaFix("A2").length < 1400, "the fix prompt must stay short for latency")
    }

    @Test fun theEmailRewritePromptDemandsEveryGrammarFixAndShowsAnExample() {
        val p = TutorPrompts.emailRewrite("A2")
        assertTrue(p.contains("You must fix every grammar mistake"))
        assertTrue(p.contains("\"I write to ask for a day off.\" -> \"I am writing to ask for a day off.\""))
        assertTrue(p.contains("Output only the full email text"))
    }

    @Test fun theReplyPromptsReactToTheLastMessageNeverEchoAndNameTheOpenerToAvoid() {
        val chat = TutorPrompts.chat("Small talk", "A2", null, "Good")
        assertTrue(chat.contains("do not go back to an earlier topic"))
        assertTrue(chat.contains("Never repeat or echo the learner's sentence"))
        assertTrue(chat.contains("do not start with \"Good\""))
        assertFalse(TutorPrompts.chat("Small talk", "A2", null).contains("do not start with"))
        val talk = TutorPrompts.personaTalk("You are Mr Brown.", "A2", "That is good")
        assertTrue(talk.contains("React only to the learner's last message"))
        assertTrue(talk.contains("never repeat or echo their sentence"))
        assertTrue(talk.contains("do not start with \"That is good\""))
        assertFalse(TutorPrompts.personaTalk("You are Mr Brown.", "A2").contains("do not start with"))
    }

    @Test fun theOpenerIsTheFirstWordsUpToTheFirstSentenceOrClauseEnd() {
        assertEquals("Good", TutorPrompts.opener("Good! Do you like it?"))
        assertEquals("That is good", TutorPrompts.opener("That is good! Do you work there?"))
        assertEquals("Cool", TutorPrompts.opener("Cool, does she like her job?"))
        assertEquals("What time did", TutorPrompts.opener("What time did you start?"))
        assertEquals("Nice", TutorPrompts.opener("...Nice! Really?"))
        assertNull(TutorPrompts.opener(null))
        assertNull(TutorPrompts.opener("  !? "))
    }

    // ---- opener variation ----

    @Test fun theNextReplyIsToldNotToStartLikeThePreviousOne() = runTest {
        fake.responder = { kind, _, prompt -> when (kind) {
            TutorKind.PersonaFix -> fieldsJson("better" to prompt.removePrefix("Learner: "))
            TutorKind.Chat -> replyJson
            else -> null
        } }
        val first = engine().chat("Small talk", "A2", learner("I like tea."))
        assertFalse(fake.calls.first { it.kind == TutorKind.Chat }.instructions.contains("do not start with"))
        fake.calls.clear()
        val h = learner("I like tea.", "That is good! Do you like coffee?", "No, I do not.")
        engine().chat("Small talk", "A2", h)
        assertTrue(fake.calls.first { it.kind == TutorKind.Chat }.instructions.contains("do not start with \"That is good\""))
        assertEquals("Nice! Is the team big?", first.text)
    }

    @Test fun thePersonaReplyIsToldTheSameAndTheOpenerComesFromTheLastTutorMessageOnly() = runTest {
        fake.responder = { kind, _, prompt -> when (kind) {
            TutorKind.PersonaFix -> fieldsJson("better" to prompt.removePrefix("Learner: "))
            TutorKind.PersonaTalk -> "Okay. What is next?"
            else -> null
        } }
        engine().chat("x", "A2", learner("Hi.", "Hello there! How are you?", "Fine.", "Okay. What is next?", "Testing."), persona = "You are Mr Brown.")
        val instr = fake.calls.first { it.kind == TutorKind.PersonaTalk }.instructions
        assertTrue(instr.startsWith("You are Mr Brown."))
        assertTrue(instr.contains("do not start with \"Okay\""))
        assertFalse(instr.contains("Hello there"))
    }

    // ---- concurrency ----

    @Test fun theFixCallAndTheReplyCallStartTogetherAndTheCorrectionShowsBeforeTheReplyIsDone() = runTest {
        val gate = CompletableDeferred<Unit>()
        fake.answer(TutorKind.PersonaFix, fixJson)
        fake.answer(TutorKind.Chat, replyJson, gate = gate)
        val early = mutableListOf<Pair<String, String?>>()
        val turn = async { engine().chat("Small talk", "A2", learner("My team are very friendly."), onCorrection = { b, w -> early += b to w }) }
        runCurrent()
        assertEquals(listOf(TutorKind.PersonaFix, TutorKind.Chat), fake.calls.map { it.kind }) // both started, fix first
        assertEquals(listOf<Pair<String, String?>>("My team is very friendly." to "Sửa: are -> is"), early)
        assertFalse(turn.isCompleted)
        gate.complete(Unit)
        val m = turn.await()
        assertEquals("Nice! Is the team big?", m.text)
        assertEquals("My team is very friendly.", m.better)
        assertEquals("Sửa: are -> is", m.why!!.lines().first())
    }

    @Test fun aSlowFixCallDoesNotHoldBackTheReplyButTheTurnWaitsForIt() = runTest {
        val gate = CompletableDeferred<Unit>()
        fake.answer(TutorKind.PersonaFix, fixJson, gate = gate)
        fake.answer(TutorKind.Chat, replyJson)
        val early = mutableListOf<String>()
        val turn = async { engine().chat("Small talk", "A2", learner("My team are very friendly."), onCorrection = { b, _ -> early += b }) }
        runCurrent()
        assertTrue(fake.calls.map { it.kind }.containsAll(listOf(TutorKind.PersonaFix, TutorKind.Chat)))
        assertTrue(early.isEmpty())
        assertFalse(turn.isCompleted) // the returned message carries the correction, so it waits for the fix call
        gate.complete(Unit)
        assertEquals("My team is very friendly.", turn.await().better)
        assertEquals(listOf("My team is very friendly."), early)
    }

    @Test fun personaChatRunsTheSameWay() = runTest {
        val gate = CompletableDeferred<Unit>()
        fake.answer(TutorKind.PersonaFix, fixJson)
        fake.answer(TutorKind.PersonaTalk, "Mr Brown: Good. What is next?", gate = gate)
        val early = mutableListOf<String>()
        val turn = async { engine().chat("x", "A2", learner("My team are very friendly."), persona = "You are Mr Brown.", onCorrection = { b, _ -> early += b }) }
        runCurrent()
        assertEquals(listOf(TutorKind.PersonaFix, TutorKind.PersonaTalk), fake.calls.map { it.kind })
        assertEquals(listOf("My team is very friendly."), early)
        gate.complete(Unit)
        assertEquals("Good. What is next?", turn.await().text)
    }

    @Test fun aFailedReplyThrowsAtOnceEvenWhileTheFixCallIsStillWaiting() = runTest {
        fake.answer(TutorKind.PersonaFix, fixJson, gate = CompletableDeferred<Unit>()) // never released
        fake.fail(TutorKind.Chat, "guardrail")
        val e = assertFailsWith<TutorFailed> { engine().chat("Small talk", "A2", learner("My team are very friendly.")) }
        assertEquals("guardrail", e.code)
        assertTrue(logs.any { it.startsWith("tutor turn ") && it.endsWith("err=guardrail") }, logs.toString())
    }

    @Test fun aFailedFixCallKeepsTheReplyWhenBothRunAtOnce() = runTest {
        fake.fail(TutorKind.PersonaFix, "guardrail")
        fake.answer(TutorKind.Chat, replyJson)
        val early = mutableListOf<String>()
        val m = engine().chat("Small talk", "A2", learner("My team are very friendly."), onCorrection = { b, _ -> early += b })
        assertEquals("Nice! Is the team big?", m.text)
        assertNull(m.better)
        assertTrue(early.isEmpty())
    }

    @Test fun theTurnLogLineHasTheWallTimeAndBothCallTimes() = runTest {
        fake.answer(TutorKind.PersonaFix, fixJson)
        fake.answer(TutorKind.Chat, replyJson)
        engine().chat("Small talk", "A2", learner("My team are very friendly."))
        val line = logs.single { it.startsWith("tutor turn ms=") }
        assertTrue(Regex("^tutor turn ms=\\d+ fix=\\d+ reply=\\d+ err=none$").matches(line), line)
        assertEquals(2, logs.count { it.startsWith("tutor kind=") }) // the per-call lines stay
    }

    // ---- identical email rewrite ----

    private val email = "Hi Anna, I write to ask about the report. Thanks, Linh"
    private val meta = fieldsJson("tone" to "Lịch sự và rõ ràng", "missing" to "Không thiếu")

    @Test fun aRewriteEqualToTheEmailSaysNoChangesWereSuggestedAndKeepsTheTone() = runTest {
        fake.answer(TutorKind.EmailRewrite, email)
        fake.answer(TutorKind.EmailMeta, meta)
        val shown = engine().emailFeedback("S", email, "A2")
        assertEquals("Bản viết lại:\n${TutorEngine.NO_REWRITE_CHANGE}\n\nGiọng văn: Lịch sự và rõ ràng", shown)
        assertFalse(shown.contains("Anna"))
    }

    @Test fun aRewriteThatOnlyChangesCaseSpacingOrPunctuationCountsAsIdentical() = runTest {
        fake.answer(TutorKind.EmailRewrite, "hi anna,\nI write to ask about the report.\nThanks, Linh")
        fake.answer(TutorKind.EmailMeta, meta)
        assertTrue(engine().emailFeedback("S", email, "A2").contains(TutorEngine.NO_REWRITE_CHANGE))
    }

    @Test fun aRewriteWithARealChangeIsShownAsBefore() = runTest {
        val better = "Hi Anna, I am writing to ask about the report. Thanks, Linh"
        fake.answer(TutorKind.EmailRewrite, better)
        fake.answer(TutorKind.EmailMeta, meta)
        val shown = engine().emailFeedback("S", email, "A2")
        assertTrue(shown.startsWith("Bản viết lại:\n$better"))
        assertFalse(shown.contains(TutorEngine.NO_REWRITE_CHANGE))
    }
}

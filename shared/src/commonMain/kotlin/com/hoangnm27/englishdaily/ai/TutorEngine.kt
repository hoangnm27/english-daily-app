package com.hoangnm27.englishdaily.ai

import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlin.time.TimeSource

/** A tutor call that gave nothing usable: [code] is the transport error code, or `reply` / `empty` for an answer that failed the checks. */
class TutorFailed(val code: String) : Exception("tutor call failed: $code")

private val clockOrigin = TimeSource.Monotonic.markNow()
private fun monotonicMs(): Long = clockOrigin.elapsedNow().inWholeMilliseconds

/**
 * The iOS tutor on top of a [TutorTransport] (plan v3.23.0, Design C): builds the prompts, maps the structured fields to
 * chat messages and to the feedback and email texts, computes the "why" line from [WordDiff] and never shows model-written
 * explanations. It does not call `TutorText.parseTurn`: a missing field is "no correction", never folded into the reply.
 *
 * [stream] turns streaming of the topic-chat reply on or off. [log] gets `tutor kind=<kind> ms=<n> err=<code>` lines
 * (and `first=<ms>` when partials came). [now] is a millisecond clock, replaced in tests. With [rulesFirst] the fix call
 * shows the model the sentence after the [GrammarRules] rules (see [RULES_FIRST]).
 */
class TutorEngine(
    private val transport: TutorTransport,
    private val stream: Boolean = true,
    private val log: (String) -> Unit = {},
    private val now: () -> Long = ::monotonicMs,
    private val rulesFirst: Boolean = RULES_FIRST,
) {
    private var lastWarm: Long? = null

    /** The availability of the system model now; null means available. */
    fun availability(): TutorAvailability? = parseAvailability(transport.availability())

    // ---- prewarm ----

    /**
     * Loads the model ahead of the first call, unless it was prewarmed or used within the last [idleMs]. Returns true when
     * it did call the transport. Call it when a tutor screen opens and now and then while the screen stays open.
     */
    fun prewarm(kind: TutorKind, instructions: String, idleMs: Long = IDLE_MS): Boolean {
        val last = lastWarm
        if (last != null && now() - last <= idleMs) return false
        lastWarm = now()
        log("tutor prewarm kind=${kind.wire}")
        transport.prewarm(kind, instructions)
        return true
    }

    fun prewarmChat(topic: String, level: String, persona: String?, jobs: String?): Boolean =
        prewarm(TutorKind.PersonaFix, TutorPrompts.personaFix(level)) // the first call of every chat turn is the fix call

    fun prewarmFeedback(level: String): Boolean = prewarm(TutorKind.Feedback, TutorPrompts.feedback(level))

    fun prewarmEmail(level: String): Boolean = prewarm(TutorKind.EmailRewrite, TutorPrompts.emailRewrite(level))

    /**
     * Wakes a loaded model while the learner is writing or speaking. After about 20 s without a call the next one takes 2.2 s
     * instead of 1.05 s with a prewarm 0.5 to 10 s before it (tutor lab, iPad Air 5, build 76, 4 rounds).
     */
    fun wakeChat(level: String): Boolean = prewarm(TutorKind.PersonaFix, TutorPrompts.personaFix(level), WAKE_MS)

    fun wakeFeedback(level: String): Boolean = prewarm(TutorKind.Feedback, TutorPrompts.feedback(level), WAKE_MS)

    fun wakeEmail(level: String): Boolean = prewarm(TutorKind.EmailRewrite, TutorPrompts.emailRewrite(level), WAKE_MS)

    // ---- chat ----

    /**
     * One conversation turn; [history] ends with the learner's message. Every turn is two calls, the same for topic chat and
     * persona chat: first a fix call whose prompt holds the learner's last message alone (`persona_fix`), then the reply call
     * with the history. The correction (on the learner's message) is the fix call's `better` plus the computed `why`, only when
     * `better` is valid, differs and is a plausible correction of that message; a failed fix call or a `better` that fails the
     * check gives no correction and never loses the reply. A model that sees the whole history in one call filled `better` with
     * the previous learner sentence on every later turn (device run, build 65), so the chat call's own `better` is ignored.
     * [onPartial] gets the reply so far (topic chat only, and only partials that pass the same checks as the final text).
     * Throws [TutorFailed].
     */
    suspend fun chat(
        topic: String, level: String, history: List<ChatMsg>, persona: String? = null, jobs: String? = null,
        onPartial: (String) -> Unit = {},
    ): ChatMsg {
        if (persona != null) return personaTurn(level, history, persona)
        var turns = TutorCore.turns(history, MAX_TURNS, MAX_CHARS, endWithLearner = true)
        val learner = turns.lastOrNull()?.text ?: return ChatMsg(false, "Hi!")
        val (better, why) = fixedCorrection(level, learner)
        val instructions = TutorPrompts.chat(topic, level, jobs)
        var r = callChat(instructions, turns, onPartial)
        if (r.error == "context") {
            turns = TutorCore.turns(history, RETRY_TURNS, RETRY_CHARS, endWithLearner = true)
            r = callChat(instructions, turns, onPartial)
        }
        if (r.error == "context") return ChatMsg(false, TOO_LONG, better = better, why = why)
        val fields = parseFields(r.text ?: throw TutorFailed(r.error ?: "empty"))
        val reply = oneQuestion(fields["reply"].orEmpty().trim())
        if (!usableReply(reply)) throw TutorFailed("reply")
        return ChatMsg(false, reply, better = better, why = why)
    }

    private suspend fun callChat(instructions: String, turns: List<TutorCore.Turn>, onPartial: (String) -> Unit): TutorResult {
        val prompt = TutorPrompts.conversation(turns, "Tutor")
        if (!stream) return call(TutorKind.Chat, instructions, prompt)
        var shown = ""
        return call(TutorKind.Chat, instructions, prompt) { raw ->
            // A partial `better` is half a sentence, so only the reply is shown; one that would fail the final check is held back.
            val reply = oneQuestion(parseFields(raw)["reply"].orEmpty().trim())
            if (reply.isNotEmpty() && usableReply(reply) && reply != shown) { shown = reply; onPartial(reply) }
        }
    }

    private suspend fun personaTurn(level: String, history: List<ChatMsg>, persona: String): ChatMsg {
        val last = history.lastOrNull { it.fromUser } ?: return ChatMsg(false, "Hi!")
        // The fix is one call and the in-character reply another, so a blank or wrong fix does not lose the reply.
        val (better, why) = fixedCorrection(level, last.text)
        val instructions = TutorPrompts.personaTalk(persona, level)
        var turns = TutorCore.turns(history, MAX_TURNS, MAX_CHARS, endWithLearner = true)
        var talk = call(TutorKind.PersonaTalk, instructions, TutorPrompts.conversation(turns, "You"))
        if (talk.error == "context") {
            turns = TutorCore.turns(history, RETRY_TURNS, RETRY_CHARS, endWithLearner = true)
            talk = call(TutorKind.PersonaTalk, instructions, TutorPrompts.conversation(turns, "You"))
        }
        if (talk.error == "context") return ChatMsg(false, TOO_LONG, better = better, why = why)
        val text = talk.text ?: throw TutorFailed(talk.error ?: "empty")
        val reply = text.lines().map { stripLabel(TutorText.englishOnly(it), persona) }.firstOrNull { it.isNotBlank() }
            ?.removePrefix("Reply:")?.trim().orEmpty().let { oneQuestion(it) }.ifBlank { "Okay. What else?" }
        if (TutorCore.isRefusal(reply)) throw TutorFailed("reply")
        return ChatMsg(false, reply, better = better, why = why)
    }

    // ---- feedback and email ----

    /**
     * The feedback block of role-play and story: "Câu đúng hơn: <better>", then the computed line and hints (or "Không có từ
     * nào cần sửa."). The model `why` and `tip` are neither asked for nor shown. Any failure, or an unusable `better`, gives
     * [FAILED]. A cancelled call still throws [CancellationException].
     */
    suspend fun feedback(question: String, answer: String, level: String): String {
        val r = try {
            call(TutorKind.Feedback, TutorPrompts.feedback(level), TutorPrompts.feedbackPrompt(question, if (rulesFirst) RuleThenModel.input(answer) else answer))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            return FAILED
        }
        val field = parseFields(r.text ?: return FAILED)["better"]
        val raw = (if (rulesFirst) RuleThenModel.merge(answer, field) else field) ?: return FAILED
        if (raw.isBlank() || TutorText.hasVietnameseLetters(raw)) return FAILED
        var better = TutorText.englishOnly(raw)
        if (better.isBlank() || TutorCore.isRefusal(better)) return FAILED
        if (!WordDiff.plausibleCorrection(answer, better)) {
            // The model answered the question or made up a sentence: ask once more with the answer alone, else show no correction.
            better = fixSentence(level, answer)?.let { TutorText.englishOnly(it) }?.takeIf { WordDiff.plausibleCorrection(answer, it) } ?: return NO_FIX
        }
        return buildString {
            append("Câu đúng hơn: ").append(better)
            when (val d = WordDiff.analyze(answer, better)) {
                WordDiffResult.Same -> append("\n").append(NO_CHANGE)
                WordDiffResult.Rewrite -> {}
                is WordDiffResult.Changes -> { append("\n").append(d.line); d.hints.forEach { append("\n").append(it) } }
            }
        }
    }

    /**
     * The email block: the rewrite (only when it keeps at least 60% of the input words and has no Vietnamese letters), the
     * tone and the missing line (Vietnamese, model-written). No tip, no diff. Throws [TutorFailed] when no part is usable.
     */
    suspend fun emailFeedback(situation: String, email: String, level: String): String {
        val prompt = TutorPrompts.emailPrompt(situation, email)
        val rewrite = call(TutorKind.EmailRewrite, TutorPrompts.emailRewrite(level), prompt)
        // One call at a time: two sessions at once are not measured on the device.
        val meta = call(TutorKind.EmailMeta, TutorPrompts.emailMeta(level), prompt)
        val body = rewrite.text?.trim().orEmpty()
        val needed = WordDiff.tokens(email).size * 6 / 10
        val rewriteOk = body.isNotEmpty() && !TutorText.hasVietnameseLetters(body) && WordDiff.tokens(body).size >= needed
        val fields = meta.text?.let { parseFields(it) }.orEmpty()
        val tone = fields["tone"].orEmpty().trim()
        val missing = fields["missing"].orEmpty().trim()
        val out = buildList {
            if (rewriteOk) add("Bản viết lại:\n$body")
            val notes = buildList {
                if (tone.isNotEmpty()) add("Giọng văn: $tone")
                if (SHOW_MISSING && missing.isNotEmpty()) add("Thiếu: $missing")
            }
            if (notes.isNotEmpty()) add(notes.joinToString("\n"))
        }
        if (out.isEmpty()) throw TutorFailed(rewrite.error ?: meta.error ?: "empty")
        return out.joinToString("\n\n")
    }

    // ---- shared pieces ----

    /** The fix call for [learner] and the correction made from its answer; no correction when the call failed. */
    private suspend fun fixedCorrection(level: String, learner: String): Pair<String?, String?> =
        correction(learner, fixSentence(level, learner))

    /**
     * The correction of the learner's message: `better` only when valid, different and a plausible correction of that message
     * ([WordDiff.plausibleCorrection]), and the computed why line with its hints. A `better` that fails the check is dropped:
     * no correction line is better than one for another sentence.
     */
    private fun correction(learner: String, betterRaw: String?): Pair<String?, String?> {
        val raw = betterRaw?.takeIf { it.isNotBlank() && !TutorText.hasVietnameseLetters(it) } ?: return null to null
        val better = TutorText.englishOnly(raw)
        if (better.isBlank() || TutorText.sameSentence(better, learner)) return null to null
        if (!WordDiff.plausibleCorrection(learner, better)) return null to null
        return when (val d = WordDiff.analyze(learner, better)) {
            WordDiffResult.Same -> null to null
            WordDiffResult.Rewrite -> better to null
            is WordDiffResult.Changes -> better to (listOf(d.line) + d.hints).joinToString("\n")
        }
    }

    /**
     * One call whose prompt holds the learner's sentence and nothing else (the persona-fix call); null when it failed. Topic chat,
     * persona chat and the role-play retry all use it. With [rulesFirst] the model reads the sentence after the [GrammarRules]
     * rules ([RuleThenModel]); the plausibility check of [correction] applies to the result.
     */
    private suspend fun fixSentence(level: String, text: String): String? {
        val input = if (rulesFirst) RuleThenModel.input(text) else text
        val better = try {
            call(TutorKind.PersonaFix, TutorPrompts.personaFix(level), "Learner: $input").text?.let { parseFields(it)["better"] }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            null
        }
        return if (rulesFirst) RuleThenModel.merge(text, better) else better
    }

    /** A reply asks at most one question: the text is cut after the first question mark (the model sometimes asks two). */
    private fun oneQuestion(reply: String): String {
        val i = reply.indexOf('?')
        return if (i < 0) reply else reply.substring(0, i + 1)
    }

    private fun usableReply(reply: String): Boolean =
        reply.isNotBlank() && !TutorText.hasVietnameseLetters(reply) && !TutorCore.isRefusal(reply)

    /** Drops a leading "Mr Brown:" style label when the persona text names that speaker (both persona replies of EV3 had one). */
    private fun stripLabel(line: String, persona: String): String {
        val m = LABEL.matchEntire(line) ?: return line
        val name = m.groupValues[1]
        return if (name in GENERIC_LABELS || persona.contains(name)) m.groupValues[2] else line
    }

    private suspend fun call(kind: TutorKind, instructions: String, prompt: String, onPartial: ((String) -> Unit)? = null): TutorResult {
        val t0 = now()
        var first: Long? = null
        var result: TutorResult? = null
        try {
            result = if (onPartial != null && stream) {
                transport.respondStream(kind, instructions, prompt) { p -> if (first == null) first = now() - t0; onPartial(p) }
            } else transport.respond(kind, instructions, prompt)
            return result
        } finally {
            lastWarm = now()
            log("tutor kind=${kind.wire} ms=${now() - t0} err=${result?.let { it.error ?: "none" } ?: "cancelled"}" + (first?.let { " first=$it" } ?: ""))
        }
    }

    private fun parseFields(json: String): Map<String, String> = try {
        (Json.parseToJsonElement(json) as? JsonObject)?.entries
            ?.mapNotNull { (k, v) -> (v as? JsonPrimitive)?.takeIf { it.isString }?.let { k to it.content } }?.toMap().orEmpty()
    } catch (e: Exception) {
        emptyMap()
    }

    companion object {
        const val MAX_TURNS = 4
        const val MAX_CHARS = 300
        const val RETRY_TURNS = 2
        const val RETRY_CHARS = 150

        /** The model's loaded state is kept for about this long; after it a screen prewarms again. */
        const val IDLE_MS = 5 * 60 * 1000L

        /** A model used or prewarmed within this time still answers at full speed. */
        const val WAKE_MS = 8_000L

        /**
         * The fix call runs [GrammarRules] on the sentence before the model reads it ([RuleThenModel]). Rules that replaced the
         * model scored 19 of 24 dev errors on the iPad Air 5 (build 75) against 17 and 16 without rules, but left the second
         * mistake of a sentence in. The rules change no correct sentence of the shipped content (`GrammarRulesCorpusTest`).
         */
        const val RULES_FIRST = true

        const val FAILED = "AI chưa trả lời được."
        const val NO_CHANGE = "Không có từ nào cần sửa."

        /** Shown instead of "Câu đúng hơn" when the model's corrected sentence does not belong to the learner's answer. */
        const val NO_FIX = "AI chưa đưa ra được câu sửa cho câu này. Bạn thử nói lại nhé."
        const val TOO_LONG = "Sorry, that is too long for me. Can you say it in a shorter way?"

        /** Hides the "Thiếu:" line: on the iPad the model did not name the missing deadline in the logged emails (bar failed); the tone line stays. */
        const val SHOW_MISSING = false

        /** Streaming of the topic-chat reply on iOS: off, because the median gap between the first partial and the final text was 72 ms on the iPad (bar C6 needs 500 ms). */
        const val STREAM_DEFAULT = false

        private val LABEL = Regex("^([A-Z][A-Za-z.']*(?: [A-Z][A-Za-z.']*){0,2}):\\s+(.*)$")
        private val GENERIC_LABELS = setOf("You", "Tutor", "Assistant")
    }
}

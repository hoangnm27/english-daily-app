package com.hoangnm27.englishdaily.ai

import kotlinx.coroutines.CompletableDeferred
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/** A flat JSON object of string fields, as the Swift bridge returns it. */
fun fieldsJson(vararg fields: Pair<String, String>): String = buildJsonObject { fields.forEach { (k, v) -> put(k, v) } }.toString()

/** A scripted [TutorTransport]: replies are queued per kind; a streamed call first plays its scripted partials. */
class FakeTutorTransport(var availabilityText: String = "available") : TutorTransport {
    class Call(val kind: TutorKind, val instructions: String, val prompt: String, val streamed: Boolean)

    class Scripted(val partials: List<String>, val result: TutorResult, val gate: CompletableDeferred<Unit>? = null)

    /** Used for a call whose kind has nothing queued: when it returns text, that is the answer (a model that answers from the prompt). */
    var responder: ((kind: TutorKind, instructions: String, prompt: String) -> String?)? = null

    val calls = mutableListOf<Call>()
    val prewarms = mutableListOf<Pair<TutorKind, String>>()
    private val queues = mutableMapOf<TutorKind, ArrayDeque<Scripted>>()

    /** Queues a successful answer for [kind]. */
    fun answer(kind: TutorKind, text: String, partials: List<String> = emptyList(), gate: CompletableDeferred<Unit>? = null) {
        queues.getOrPut(kind) { ArrayDeque() }.addLast(Scripted(partials, TutorResult.ok(text), gate))
    }

    /** Queues an error for [kind]. */
    fun fail(kind: TutorKind, code: String, partials: List<String> = emptyList()) {
        queues.getOrPut(kind) { ArrayDeque() }.addLast(Scripted(partials, TutorResult.fail(code)))
    }

    override fun availability(): String = availabilityText

    private suspend fun next(kind: TutorKind, instructions: String, prompt: String, streamed: Boolean, onPartial: ((String) -> Unit)?): TutorResult {
        calls += Call(kind, instructions, prompt, streamed)
        val s = queues[kind]?.removeFirstOrNull()
            ?: responder?.invoke(kind, instructions, prompt)?.let { return TutorResult.ok(it) }
            ?: error("no scripted answer left for ${kind.wire}")
        if (onPartial != null) s.partials.forEach(onPartial)
        s.gate?.await()
        return s.result
    }

    override suspend fun respond(kind: TutorKind, instructions: String, prompt: String): TutorResult =
        next(kind, instructions, prompt, false, null)

    override suspend fun respondStream(kind: TutorKind, instructions: String, prompt: String, onPartial: (String) -> Unit): TutorResult =
        next(kind, instructions, prompt, true, onPartial)

    override fun prewarm(kind: TutorKind, instructions: String) { prewarms += kind to instructions }
}

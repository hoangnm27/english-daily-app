package com.hoangnm27.englishdaily.ai

/**
 * One kind of call to the system model. [wire] is the name the Swift bridge knows; a [structured] kind answers with a
 * flat JSON object of string fields (Swift owns the `@Generable` structs), a plain kind answers with text.
 */
enum class TutorKind(val wire: String, val structured: Boolean) {
    Chat("chat", true),
    Feedback("feedback", true),
    PersonaFix("persona_fix", true),
    EmailMeta("email_meta", true),
    PersonaTalk("persona_talk", false),
    EmailRewrite("email_rewrite", false),
}

/** What a call returned: [text] on success, else an error code in [error] (`context`, `guardrail`, `unsupported`, `refusal`, `other:<type>`). */
class TutorResult(val text: String?, val error: String?) {
    companion object {
        fun ok(text: String) = TutorResult(text, null)
        fun fail(code: String) = TutorResult(null, code)
    }
}

/**
 * The system model as [TutorEngine] sees it, with Kotlin types only. The iOS implementation adapts the Swift
 * Foundation Models bridge; tests use a fake. A cancelled call stops waiting; a late result is dropped.
 */
interface TutorTransport {
    /** The raw availability string of the bridge (see [parseAvailability]). */
    fun availability(): String

    suspend fun respond(kind: TutorKind, instructions: String, prompt: String): TutorResult

    /**
     * Like [respond], with [onPartial] getting the flat JSON of the fields filled so far (a structured kind) or the text so
     * far (a plain kind). It runs in the caller's coroutine, in order, and never after the result.
     */
    suspend fun respondStream(kind: TutorKind, instructions: String, prompt: String, onPartial: (String) -> Unit): TutorResult

    /** Loads the model ahead of the first call of [kind] with [instructions]. */
    fun prewarm(kind: TutorKind, instructions: String)
}

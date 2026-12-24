package com.hoangnm27.englishdaily.ios.bridge

/**
 * The Apple Foundation Models bridge, implemented in Swift (`FoundationModelsBridge.swift`) and passed in through
 * [IosBridges]. Exported to Swift as an ObjC protocol, so the signatures use Kotlin primitives and closures only: no
 * `suspend`, and a closure may be called on any thread. Calls finish through [done]: first argument the result, second an
 * error code (`context`, `guardrail`, `unsupported`, `refusal`, `other:<type name>`).
 */
interface IosTutorBridge {
    /** One of `available`, `deviceNotEligible`, `appleIntelligenceNotEnabled`, `modelNotReady`, `unsupportedLanguage`, `other:<text>`. */
    fun availability(): String

    /** [kind]: `chat`, `feedback`, `persona_fix`, `email_meta` (a flat JSON object of string fields) or `persona_talk`, `email_rewrite` (text). */
    fun respond(kind: String, instructions: String, prompt: String, done: (String?, String?) -> Unit)

    /** As [respond]; [onPartial] gets the JSON of the fields filled so far (a plain kind: the text so far) and never runs after [done]. */
    fun respondStream(kind: String, instructions: String, prompt: String, onPartial: (String) -> Unit, done: (String?, String?) -> Unit)

    /** Creates the warm session for [kind] and loads the model; the next call of that kind with equal instructions uses it. */
    fun prewarm(kind: String, instructions: String)
}

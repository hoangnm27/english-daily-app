package com.hoangnm27.englishdaily.ios.bridge

import com.hoangnm27.englishdaily.ai.TutorKind
import com.hoangnm27.englishdaily.ai.TutorResult
import com.hoangnm27.englishdaily.ai.TutorTransport
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.channels.Channel

/**
 * [TutorTransport] over the Swift bridge. The bridge calls back on any thread; results and partials are handed to the
 * caller's coroutine through a deferred and a channel, so they arrive in order and in the caller's context. A cancelled
 * caller stops waiting and the Swift side finishes on its own; its late callbacks go nowhere.
 */
class BridgeTransport(private val bridge: IosTutorBridge) : TutorTransport {
    override fun availability(): String = bridge.availability()

    override suspend fun respond(kind: TutorKind, instructions: String, prompt: String): TutorResult {
        val result = CompletableDeferred<TutorResult>()
        bridge.respond(kind.wire, instructions, prompt) { text, error -> result.complete(toResult(text, error)) }
        return result.await()
    }

    override suspend fun respondStream(kind: TutorKind, instructions: String, prompt: String, onPartial: (String) -> Unit): TutorResult {
        val result = CompletableDeferred<TutorResult>()
        val partials = Channel<String>(Channel.UNLIMITED)
        try {
            bridge.respondStream(
                kind.wire, instructions, prompt,
                { partials.trySend(it) },
                { text, error -> result.complete(toResult(text, error)); partials.close() },
            )
            for (p in partials) onPartial(p)
            return result.await()
        } finally {
            partials.cancel()
        }
    }

    override fun prewarm(kind: TutorKind, instructions: String) = bridge.prewarm(kind.wire, instructions)

    private fun toResult(text: String?, error: String?): TutorResult = when {
        error != null -> TutorResult.fail(error)
        text != null -> TutorResult.ok(text)
        else -> TutorResult.fail("other:empty")
    }
}

package com.hoangnm27.englishdaily.ui

import com.hoangnm27.englishdaily.ai.TutorKind
import com.hoangnm27.englishdaily.ios.bridge.BridgeTransport
import com.hoangnm27.englishdaily.ios.bridge.IosTutorBridge
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The adapter from the Swift bridge to the shared transport, with a pure-Kotlin bridge: results, partials, errors and cancellation. */
class BridgeTransportTest {
    private class FakeBridge : IosTutorBridge {
        var done: ((String?, String?) -> Unit)? = null
        var partial: ((String) -> Unit)? = null
        var lastKind: String? = null
        var warmed: Pair<String, String>? = null
        override fun availability(): String = "modelNotReady"
        override fun respond(kind: String, instructions: String, prompt: String, done: (String?, String?) -> Unit) { lastKind = kind; this.done = done }
        override fun respondStream(kind: String, instructions: String, prompt: String, onPartial: (String) -> Unit, done: (String?, String?) -> Unit) {
            lastKind = kind; partial = onPartial; this.done = done
        }
        override fun prewarm(kind: String, instructions: String) { warmed = kind to instructions }
    }

    @Test fun aResultTextAndAnErrorCodeMapToTutorResult() = runTest {
        val b = FakeBridge()
        val t = BridgeTransport(b)
        val ok = launch(start = CoroutineStart.UNDISPATCHED) { assertEquals("""{"better":"x"}""", t.respond(TutorKind.Feedback, "i", "p").text) }
        assertEquals("feedback", b.lastKind)
        b.done!!("""{"better":"x"}""", null)
        ok.join()
        val err = launch(start = CoroutineStart.UNDISPATCHED) { assertEquals("guardrail", t.respond(TutorKind.Chat, "i", "p").error) }
        b.done!!(null, "guardrail")
        err.join()
        val empty = launch(start = CoroutineStart.UNDISPATCHED) { assertEquals("other:empty", t.respond(TutorKind.Chat, "i", "p").error) }
        b.done!!(null, null)
        empty.join()
    }

    @Test fun partialsReachTheCallerInOrderBeforeTheResult() = runTest {
        val b = FakeBridge()
        val seen = mutableListOf<String>()
        var result: String? = null
        val job = launch(start = CoroutineStart.UNDISPATCHED) {
            result = BridgeTransport(b).respondStream(TutorKind.Chat, "i", "p") { seen += it }.text
        }
        b.partial!!("{}"); b.partial!!("""{"reply":"Hi"}""")
        b.done!!("""{"reply":"Hi there"}""", null)
        job.join()
        assertEquals(listOf("{}", """{"reply":"Hi"}"""), seen)
        assertEquals("""{"reply":"Hi there"}""", result)
    }

    @Test fun aCancelledCallStopsWaitingAndLateCallbacksAreDropped() = runTest {
        val b = FakeBridge()
        val seen = mutableListOf<String>()
        val job = launch(start = CoroutineStart.UNDISPATCHED) { BridgeTransport(b).respondStream(TutorKind.Chat, "i", "p") { seen += it } }
        b.partial!!("one")
        job.cancelAndJoin()
        assertTrue(job.isCancelled)
        // Swift finishes on its own: neither a late partial nor the done callback may throw or reach the caller.
        b.partial!!("two")
        b.done!!("late", null)
        assertTrue(seen.all { it == "one" }, seen.toString())
    }

    @Test fun availabilityAndPrewarmPassThroughWithTheWireNames() {
        val b = FakeBridge()
        val t = BridgeTransport(b)
        assertEquals("modelNotReady", t.availability())
        t.prewarm(TutorKind.PersonaFix, "inst")
        assertEquals("persona_fix" to "inst", b.warmed)
        assertNull(b.done)
    }
}

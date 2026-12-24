package com.hoangnm27.englishdaily.ai

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Every availability string the Swift bridge can send (FoundationModelsBridge.swift), read through the engine into the
 * status the screens show (plan v3.23.0, G2). A fake transport stands for the bridge.
 */
class TutorAvailabilityFlowTest {
    private class Fake(var text: String) : TutorTransport {
        override fun availability(): String = text
        override suspend fun respond(kind: TutorKind, instructions: String, prompt: String) = TutorResult.fail("other:unused")
        override suspend fun respondStream(kind: TutorKind, instructions: String, prompt: String, onPartial: (String) -> Unit) = TutorResult.fail("other:unused")
        override fun prewarm(kind: TutorKind, instructions: String) {}
    }

    private fun status(text: String) = systemModelStatus(TutorEngine(Fake(text)).availability())

    @Test fun everyBridgeCodeBecomesTheRightStatus() {
        assertEquals(AiStatus.Ready(AiSource.SYSTEM_MODEL), status("available"))
        assertEquals(AiStatus.Unavailable(TutorAvailability.DeviceNotEligible), status("deviceNotEligible"))
        assertEquals(AiStatus.Unavailable(TutorAvailability.AppleIntelligenceNotEnabled), status("appleIntelligenceNotEnabled"))
        assertEquals(AiStatus.Unavailable(TutorAvailability.ModelNotReady), status("modelNotReady"))
        assertEquals(AiStatus.Unavailable(TutorAvailability.UnsupportedLanguage), status("unsupportedLanguage"))
        assertEquals(AiStatus.Unavailable(TutorAvailability.Other), status("other:somethingNew"))
        assertEquals(AiStatus.Unavailable(TutorAvailability.Other), status("other:unknown"))
        // A string the app does not know is a transient "other", never a crash and never "available".
        assertEquals(AiStatus.Unavailable(TutorAvailability.Other), status("brandNewReason"))
    }

    @Test fun theEntryShowsOnlyWhereTheModelCanEverRun() {
        val on = listOf("available", "appleIntelligenceNotEnabled", "modelNotReady", "other:x")
        val off = listOf("deviceNotEligible", "unsupportedLanguage")
        on.forEach { assertTrue(tutorFeatureOn(TutorEngine(Fake(it)).availability()), it) }
        off.forEach { assertFalse(tutorFeatureOn(TutorEngine(Fake(it)).availability()), it) }
    }

    @Test fun everyUnavailableCodeHasItsOwnReasonLineAndRetryOnlyWhereItCanPass() {
        val lines = TutorAvailability.entries.map { unavailableLine(it) }
        assertEquals(TutorAvailability.entries.size, lines.toSet().size)
        lines.forEach { assertTrue(it.isNotBlank()) }
        assertEquals(
            setOf(TutorAvailability.ModelNotReady, TutorAvailability.AppleIntelligenceNotEnabled, TutorAvailability.Other),
            TutorAvailability.entries.filter { isTransient(it) }.toSet(),
        )
    }

    @Test fun aModelThatWasNotReadyBecomesUsableOnTheNextRead() {
        // The retry button and the return to the foreground both read the bridge again (IosTutor.refresh).
        val bridge = Fake("modelNotReady")
        val engine = TutorEngine(bridge)
        assertEquals(AiStatus.Unavailable(TutorAvailability.ModelNotReady), systemModelStatus(engine.availability()))
        assertTrue(isTransient(TutorAvailability.ModelNotReady))
        bridge.text = "available"
        assertEquals(AiStatus.Ready(AiSource.SYSTEM_MODEL), systemModelStatus(engine.availability()))
        // The other way round: Apple Intelligence switched off while the app runs.
        bridge.text = "appleIntelligenceNotEnabled"
        assertEquals(AiStatus.Unavailable(TutorAvailability.AppleIntelligenceNotEnabled), systemModelStatus(engine.availability()))
    }
}

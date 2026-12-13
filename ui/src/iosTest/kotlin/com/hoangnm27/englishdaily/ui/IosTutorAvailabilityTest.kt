package com.hoangnm27.englishdaily.ui

import com.hoangnm27.englishdaily.ai.AiSource
import com.hoangnm27.englishdaily.ai.AiStatus
import com.hoangnm27.englishdaily.ai.TutorAvailability
import com.hoangnm27.englishdaily.ios.IosTutor
import com.hoangnm27.englishdaily.ios.bridge.IosTutorBridge
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

/** IosTutor over a fake Swift bridge: the status follows every availability code, and a retry reads it again (plan G2). */
class IosTutorAvailabilityTest {
    private class Bridge(var text: String) : IosTutorBridge {
        override fun availability(): String = text
        override fun respond(kind: String, instructions: String, prompt: String, done: (String?, String?) -> Unit) {}
        override fun respondStream(kind: String, instructions: String, prompt: String, onPartial: (String) -> Unit, done: (String?, String?) -> Unit) {}
        override fun prewarm(kind: String, instructions: String) {}
    }

    @Test fun everyCodeGivesItsStatusAndReloadReadsAgain() = runTest {
        val expected = mapOf(
            "available" to AiStatus.Ready(AiSource.SYSTEM_MODEL),
            "deviceNotEligible" to AiStatus.Unavailable(TutorAvailability.DeviceNotEligible),
            "appleIntelligenceNotEnabled" to AiStatus.Unavailable(TutorAvailability.AppleIntelligenceNotEnabled),
            "modelNotReady" to AiStatus.Unavailable(TutorAvailability.ModelNotReady),
            "unsupportedLanguage" to AiStatus.Unavailable(TutorAvailability.UnsupportedLanguage),
            "other:x" to AiStatus.Unavailable(TutorAvailability.Other),
        )
        val bridge = Bridge("modelNotReady")
        val tutor = IosTutor(bridge, CoroutineScope(coroutineContext), null)
        assertEquals(AiStatus.Unavailable(TutorAvailability.ModelNotReady), tutor.status.value)
        expected.forEach { (code, status) ->
            bridge.text = code
            tutor.reload()
            assertEquals(status, tutor.status.value, code)
        }
    }
}

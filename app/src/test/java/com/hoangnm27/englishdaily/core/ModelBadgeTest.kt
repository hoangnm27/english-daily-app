package com.hoangnm27.englishdaily.core

import com.hoangnm27.englishdaily.ai.AiSource
import com.hoangnm27.englishdaily.ai.AiStatus
import com.hoangnm27.englishdaily.ai.Tutor
import com.hoangnm27.englishdaily.pron.PhonemeEngine
import com.hoangnm27.englishdaily.pron.PronStatus
import com.hoangnm27.englishdaily.ui.UiSources
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The Practice badge under the AI tutor and Phòng phát âm tiles (3.16.0). */
class ModelBadgeTest {
    private val tutorMin = Tutor.MIN_MODEL_BYTES
    private val pronBytes = PhonemeEngine.MODEL_BYTES

    private fun tutor(phase: ModelPhase, file: Long = 0, part: Long = 0, nano: Boolean = false) =
        badgeFor(phase, file, part, tutorMin, nano, size = "1.6 GB")

    private fun pron(phase: ModelPhase, file: Long = 0, part: Long = 0) =
        badgeFor(phase, file, part, pronBytes, false, exact = true, size = "357 MB")

    @Test fun liveDownloadAndVerifyingShowAsDownloading() {
        assertEquals("Đang tải", tutor(ModelPhase.Downloading, part = 400_000_000))
        assertEquals("Đang tải", pron(ModelPhase.Downloading, part = 10))
        // the SHA-256 check runs while the part file still exists
        assertEquals("Đang tải", pron(ModelPhase.Verifying, part = pronBytes))
        // a live download wins over a complete file left by an older one
        assertEquals("Đang tải", pron(ModelPhase.Downloading, file = pronBytes))
    }

    @Test fun loadingAndCheckingFallThroughToTheFileRule() {
        assertEquals("Sẵn sàng", tutor(ModelPhase.Loading, file = tutorMin + 1))
        assertEquals("Sẵn sàng", tutor(ModelPhase.Checking, file = tutorMin + 1))
        assertEquals("Cần tải 1.6 GB", tutor(ModelPhase.Checking))
        assertEquals("Cần tải 357 MB", pron(ModelPhase.Loading))
    }

    @Test fun aStalePartFileIsAnInterruptedDownload() {
        // a full-size part file with no live download: the download restarts from zero, so it is not "ready"
        assertEquals("Tải dở - mở để tải lại", pron(ModelPhase.Idle, part = pronBytes))
        assertEquals("Tải dở - mở để tải lại", tutor(ModelPhase.Idle, part = tutorMin + 5))
        assertEquals("Tải dở - mở để tải lại", pron(ModelPhase.Idle, part = 1234))
    }

    @Test fun readyByStatusFileOrNano() {
        assertEquals("Sẵn sàng", pron(ModelPhase.Ready))
        assertEquals("Sẵn sàng", pron(ModelPhase.Idle, file = pronBytes))
        assertEquals("Sẵn sàng", tutor(ModelPhase.Idle, file = tutorMin + 1))
        assertEquals("Sẵn sàng", tutor(ModelPhase.Idle, nano = true))
        // the tutor's rule is "larger than", the lab's is "exactly"
        assertEquals("Cần tải 1.6 GB", tutor(ModelPhase.Idle, file = tutorMin))
        assertEquals("Cần tải 357 MB", pron(ModelPhase.Idle, file = pronBytes - 1))
        assertEquals("Cần tải 357 MB", pron(ModelPhase.Idle, file = pronBytes + 1))
    }

    @Test fun nothingOnThePhone() {
        assertEquals("Cần tải 1.6 GB", tutor(ModelPhase.Idle))
        assertEquals("Cần tải 357 MB", pron(ModelPhase.Idle))
        // a partly finished file next to a complete model: the model wins
        assertEquals("Sẵn sàng", pron(ModelPhase.Idle, file = pronBytes, part = 100))
    }

    @Test fun statusesMapToPhases() {
        assertEquals(ModelPhase.Downloading, phaseOf(AiStatus.Downloading(3)))
        assertEquals(ModelPhase.Verifying, phaseOf(AiStatus.Verifying))
        assertEquals(ModelPhase.Loading, phaseOf(AiStatus.Loading))
        assertEquals(ModelPhase.Checking, phaseOf(AiStatus.Checking))
        assertEquals(ModelPhase.Ready, phaseOf(AiStatus.Ready(AiSource.GEMINI_NANO)))
        assertEquals(ModelPhase.Idle, phaseOf(AiStatus.NeedDownload))
        assertEquals(ModelPhase.Idle, phaseOf(AiStatus.Failed("x")))
        assertEquals(ModelPhase.Downloading, phaseOf(PronStatus.Downloading(3)))
        assertEquals(ModelPhase.Verifying, phaseOf(PronStatus.Verifying))
        assertEquals(ModelPhase.Loading, phaseOf(PronStatus.Loading))
        assertEquals(ModelPhase.Ready, phaseOf(PronStatus.Ready))
        assertEquals(ModelPhase.Idle, phaseOf(PronStatus.NeedDownload))
        assertEquals(ModelPhase.Idle, phaseOf(PronStatus.Failed("x")))
    }

    @Test fun aFalseNanoAnswerIsReusedForAMinute() {
        val c = NanoCache(ttlMs = 60_000)
        assertEquals(null, c.cached(0))            // never asked
        c.store(false, 1_000)
        assertEquals(false, c.cached(1_000))
        assertEquals(false, c.cached(60_999))      // still inside the minute
        assertEquals(null, c.cached(61_000))       // a minute later: ask again
        c.store(false, 61_000)
        assertEquals(false, c.cached(100_000))
    }

    @Test fun aTrueNanoAnswerHoldsForTheProcess() {
        val c = NanoCache(ttlMs = 60_000)
        c.store(false, 0)
        c.store(true, 70_000)
        assertEquals(true, c.cached(70_000))
        assertEquals(true, c.cached(Long.MAX_VALUE / 2))
    }

    /** The badge only reads the live status and two file sizes: it never starts a check or loads a model. */
    @Test fun badgeCodeDoesNotRefreshOrLoadAModel() {
        val badge = UiSources.read("core/ModelBadge.kt")
        val platform = UiSources.read("AndroidPlatform.kt")
        val call = Regex("""\b(refresh|load|reload|download)\(""")
        assertFalse("ModelBadge.kt: ${call.find(badge)?.value}", call.containsMatchIn(badge))
        assertTrue("AndroidPlatform must hand the badge to modelBadge", "practiceBadge(route: String): String? = modelBadge(app, route)" in platform)
        assertFalse("AndroidPlatform: ${call.find(platform)?.value}", call.containsMatchIn(platform))
    }
}

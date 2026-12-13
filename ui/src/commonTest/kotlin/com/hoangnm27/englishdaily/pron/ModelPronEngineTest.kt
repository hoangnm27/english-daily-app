package com.hoangnm27.englishdaily.pron

import com.hoangnm27.englishdaily.core.ModelDownload
import com.hoangnm27.englishdaily.core.ModelFile
import com.hoangnm27.englishdaily.core.ModelVerifier
import com.hoangnm27.englishdaily.core.OkioModelFiles
import kotlinx.coroutines.test.runTest
import okio.Path.Companion.toPath
import okio.fakefilesystem.FakeFileSystem
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The iOS pron engine's memory rules and status rules, run against a fake runtime and a fake memory reading. */
class ModelPronEngineTest {
    private val fs = FakeFileSystem()
    private val files = OkioModelFiles(fs)
    private val model = "/models/pron.onnx"
    private val good = "abcdefgh"
    private val mb = 1024L * 1024L

    private class FakeSession(val runtime: FakeRuntime) : PhonemeSession {
        override fun logits(samples: FloatArray): PhonemeLogits {
            runtime.runs++
            // 20 frames x 3 classes ([PAD], AH, T): the model "hears" AH in the middle.
            val v = FloatArray(60) { i -> if (i % 3 == 0) 0f else -5f }
            for (t in 5..14) { v[t * 3] = -5f; v[t * 3 + 1] = 5f }
            return PhonemeLogits(20, 3, v)
        }

        override fun close() { runtime.closed++ }
    }

    private class FakeRuntime : PhonemeRuntime {
        var opened = 0
        var closed = 0
        var runs = 0
        var failWith: String? = null
        override fun open(modelPath: String): PhonemeSession {
            failWith?.let { error(it) }
            opened++
            return FakeSession(this)
        }
    }

    private class FakeJob : ModelDownload {
        override suspend fun run(onProgress: (Int) -> Unit, onVerifying: () -> Unit) = ModelDownload.Result.Verified
        override suspend fun cancel() {}
        override suspend fun forget() {}
    }

    private class Rig(val engine: ModelPronEngine, val runtime: FakeRuntime, val log: MutableList<String>, var available: Long)

    private fun rig(available: Long?, modelPresent: Boolean = true): Rig {
        fs.createDirectories("/models".toPath())
        if (modelPresent) {
            fs.write(model.toPath()) { writeUtf8(good) }
            ModelFile(files).writeMarker(model)
        }
        val runtime = FakeRuntime()
        val log = mutableListOf<String>()
        lateinit var r: Rig
        val verifier = ModelVerifier(files, model, good.length.toLong(), "GOOD") { "GOOD" }
        val engine = ModelPronEngine(
            verifier = verifier, modelPath = model, job = FakeJob(), runtime = runtime,
            memory = available?.let { MemoryProbe { r.available } },
            vocabJson = { """{"[PAD]":0,"AH0":1,"T":2}""" },
            cmudict = { sequenceOf(";;; comment", "a AH0", "at AH0 T") },
            log = { log += it },
        )
        r = Rig(engine, runtime, log, available ?: 0L)
        return r
    }

    private fun pcm(seconds: Float = 0.5f) = ShortArray((16000 * seconds).toInt()) { (it % 200 * 50).toShort() }

    @Test fun enoughMemoryLoadsTheModel() = runTest {
        val r = rig(available = 2000 * mb)
        r.engine.refresh()
        assertEquals(PronStatus.Ready, r.engine.status.value)
        assertEquals(1, r.runtime.opened)
    }

    @Test fun lessThan1200MbAvailableRefusesTheLoadWithTheCloseOtherAppsText() = runTest {
        val r = rig(available = 1199 * mb)
        r.engine.refresh()
        val s = r.engine.status.value
        assertTrue(s is PronStatus.Failed, "$s")
        assertEquals(ModelPronEngine.LOW_MEMORY_TEXT, (s as PronStatus.Failed).message)
        assertTrue("đóng bớt" in s.message)
        assertEquals(0, r.runtime.opened, "the model is never opened under the limit")
        assertTrue(r.log.any { "refused" in it })
    }

    @Test fun theLimitIsExactly1200MbInclusive() = runTest {
        val under = rig(available = 1200 * mb - 1)
        under.engine.refresh()
        assertTrue(under.engine.status.value is PronStatus.Failed)
        val at = ModelPronEngineTest().rig(available = 1200 * mb)
        at.engine.refresh()
        assertEquals(PronStatus.Ready, at.engine.status.value)
    }

    @Test fun anUnknownMemoryReadingDoesNotRefuse() = runTest {
        val r = rig(available = null)
        r.engine.refresh()
        assertEquals(PronStatus.Ready, r.engine.status.value)
    }

    @Test fun aZeroReadingMeansUnknownNotNoMemoryLeft() = runTest {
        // The simulator's os_proc_available_memory() answers 0; refusing there would switch the lab off in CI.
        val r = rig(available = 0L)
        r.engine.refresh()
        assertEquals(PronStatus.Ready, r.engine.status.value)
        val neg = ModelPronEngineTest().rig(available = -1L)
        neg.engine.refresh()
        assertEquals(PronStatus.Ready, neg.engine.status.value)
    }

    @Test fun closingTheLabReleasesTheSessionAndTheNextScoreLoadsItAgain() = runTest {
        val r = rig(available = 2000 * mb)
        assertTrue(r.engine.releaseOnClose)
        r.engine.refresh()
        assertNotNull(r.engine.analyze(pcm(), "at"))
        r.engine.release()
        assertEquals(1, r.runtime.closed)
        assertNotNull(r.engine.analyze(pcm(), "at"))
        assertEquals(2, r.runtime.opened)
        assertEquals(PronStatus.Ready, r.engine.status.value)
    }

    @Test fun aMemoryWarningReleasesTheSession() = runTest {
        val r = rig(available = 2000 * mb)
        r.engine.refresh()
        r.engine.onMemoryWarning()
        assertEquals(1, r.runtime.closed)
        assertTrue(r.log.any { "memory warning" in it })
        // Released twice is still one close: there is nothing left to close.
        r.engine.onMemoryWarning()
        assertEquals(1, r.runtime.closed)
    }

    @Test fun ifMemoryIsStillLowAfterAReleaseTheScoreIsNullAndRetryWorksOnceItRecovers() = runTest {
        val r = rig(available = 2000 * mb)
        r.engine.refresh()
        r.engine.release()
        r.available = 500 * mb
        assertNull(r.engine.analyze(pcm(), "at"))
        assertTrue(r.engine.status.value is PronStatus.Failed)
        r.available = 2000 * mb
        r.engine.refresh()
        assertEquals(PronStatus.Ready, r.engine.status.value)
    }

    @Test fun aSessionThatCannotOpenIsAFailedStatusWithTheReason() = runTest {
        val r = rig(available = 2000 * mb)
        r.runtime.failWith = "bad model"
        r.engine.refresh()
        val s = r.engine.status.value
        assertTrue(s is PronStatus.Failed && "bad model" in s.message, "$s")
    }

    @Test fun scoringUsesTheSessionAndReturnsAWordResult() = runTest {
        val r = rig(available = 2000 * mb)
        r.engine.refresh()
        val res = assertNotNull(r.engine.analyze(pcm(), "at"))
        assertEquals(1, r.runtime.runs)
        assertEquals(listOf("at"), res.words.map { it.word })
        assertTrue(r.log.any { "pron scored 0.5 s" in it && "available=2000 MB" in it }, r.log.toString())
    }

    @Test fun aClipUnderAFifthOfASecondNeedsNoRunAndComesBackTooShort() = runTest {
        val r = rig(available = 2000 * mb)
        r.engine.refresh()
        val res = assertNotNull(r.engine.analyze(pcm(0.1f), "at"))
        assertEquals(0, r.runtime.runs)
        assertTrue(res.tooShort)
    }

    @Test fun deletingTheModelClosesTheSessionAndAsksForADownload() = runTest {
        val r = rig(available = 2000 * mb)
        r.engine.refresh()
        r.engine.deleteModel()
        assertEquals(1, r.runtime.closed)
        assertEquals(PronStatus.NeedDownload, r.engine.status.value)
        assertFalse(r.engine.labReady())
    }

    @Test fun noModelFileMeansNeedDownloadAndTheLabIsNotReady() = runTest {
        val r = rig(available = 2000 * mb, modelPresent = false)
        r.engine.refresh()
        assertEquals(PronStatus.NeedDownload, r.engine.status.value)
        assertFalse(r.engine.labReady())
        assertEquals(0, r.runtime.opened)
    }

    @Test fun theDictionaryParseTimeIsLoggedOnTheFirstLoad() = runTest {
        val r = rig(available = 2000 * mb)
        r.engine.refresh()
        assertTrue(r.log.any { "cmudict parsed in" in it && "2 entries" in it }, r.log.toString())
    }
}

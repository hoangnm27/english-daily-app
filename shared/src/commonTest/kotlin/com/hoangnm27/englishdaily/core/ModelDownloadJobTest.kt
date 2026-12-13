package com.hoangnm27.englishdaily.core

import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The platform-free download job of the iOS pron model, against a fake transport and an in-memory file system. */
class ModelDownloadJobTest {
    private val files = MemModelFiles()
    private val model = "/models/m.onnx"
    private val part = "$model.part"
    private val resumeFile = "$model.resume"
    private val good = "abcdefgh"
    private val url = "https://example.test/m.onnx"

    /** Writes [content] to the destination (or does what [script] says), recording what the job asked for. */
    private class FakeTransport(private val files: MemModelFiles) : DownloadTransport {
        var requests = mutableListOf<DownloadTransport.DownloadRequest>()
        var script: (DownloadTransport.DownloadRequest) -> DownloadTransport.Result = { DownloadTransport.Result.Finished }
        var content = "abcdefgh"
        var progress = listOf<Pair<Long, Long>>()
        val cancels = mutableListOf<Boolean>()

        override suspend fun download(request: DownloadTransport.DownloadRequest): DownloadTransport.Result {
            requests += request
            progress.forEach { (w, t) -> request.onProgress(w, t) }
            val r = script(request)
            if (r == DownloadTransport.Result.Finished) files.write(request.dest, content)
            return r
        }

        override fun cancel(keepResume: Boolean) { cancels += keepResume }
    }

    private fun job(t: FakeTransport, free: Long = 1_000_000L, hash: (String) -> String = { p -> if (files.readText(p) == good) "GOOD" else "BAD" }): ModelDownloadJob {
        val verifier = ModelVerifier(files, model, good.length.toLong(), "GOOD") { hash(it) }
        return ModelDownloadJob(files, verifier, t, url, good.length.toLong(), part, resumeFile, { free })
    }

    @Test fun aGoodDownloadIsVerifiedMarkedAndLeavesNoPartOrResumeFile() = realRun {
        val t = FakeTransport(files)
        files.write(resumeFile, "stale")
        val seen = mutableListOf<Int>()
        var verifying = 0
        val r = job(t).run({ seen += it }, { verifying++ })
        assertEquals(ModelDownload.Result.Verified, r)
        assertEquals(1, verifying)
        assertTrue(ModelFile(files).isReady(model))
        assertFalse(files.exists(part))
        assertFalse(files.exists(resumeFile))
        assertEquals(url, t.requests.single().url)
        assertEquals(part, t.requests.single().dest)
    }

    @Test fun progressIsAPercentOfThePinnedSizeAndNeverAbove99() = realRun {
        val t = FakeTransport(files)
        t.progress = listOf(0L to 0L, 2L to 8L, 4L to 0L, 8L to 8L, 20L to 8L)
        val seen = mutableListOf<Int>()
        job(t).run({ seen += it }, {})
        assertEquals(listOf(0, 25, 50, 99, 99), seen)
    }

    @Test fun aWrongHashFailsWithTheMessageAndDeletesThePart() = realRun {
        val t = FakeTransport(files)
        t.content = "ABCDEFGH" // right size, wrong content
        val r = job(t).run({}, {})
        assertTrue(r is ModelDownload.Result.Failed, "$r")
        assertFalse(files.exists(part))
        assertFalse(files.exists(model))
        assertFalse(ModelFile(files).isReady(model))
    }

    @Test fun aWrongSizeFailsWithoutHashing() = realRun {
        val t = FakeTransport(files)
        t.content = "abc"
        var hashed = 0
        val r = job(t, hash = { hashed++; "GOOD" }).run({}, {})
        assertTrue(r is ModelDownload.Result.Failed)
        assertEquals(0, hashed)
        assertFalse(files.exists(part))
    }

    @Test fun aRenameThatCannotHappenIsReportedAndLeavesNoModel() = realRun {
        val t = FakeTransport(files)
        files.makeDirWithChild(model)
        val r = job(t).run({}, {})
        assertTrue(r is ModelDownload.Result.Failed)
        assertFalse(files.exists(part))
    }

    @Test fun resumeDataFromAnInterruptedRunIsUsedOnTheNextRunAndRemovedAfterwards() = realRun {
        val data = byteArrayOf(1, 2, 3, 127, -1, 0, 42)
        val t = FakeTransport(files)
        t.script = { req -> req.saveResume(data); DownloadTransport.Result.Failed("net") }
        val j = job(t)
        val first = j.run({}, {})
        assertEquals(ModelDownload.Result.Failed("net"), first)
        assertNull(t.requests.first().resume, "a fresh start has no resume data")
        assertTrue(files.exists(resumeFile))

        t.script = { DownloadTransport.Result.Finished }
        val second = j.run({}, {})
        assertEquals(ModelDownload.Result.Verified, second)
        val used = assertNotNull(t.requests[1].resume)
        assertContentEquals(data, used)
        assertFalse(files.exists(resumeFile))
    }

    @Test fun aCancelledTaskKeepsItsResumeDataAndReportsCancelled() = realRun {
        val t = FakeTransport(files)
        t.script = { req -> req.saveResume(byteArrayOf(9)); DownloadTransport.Result.Cancelled }
        assertEquals(ModelDownload.Result.Cancelled, job(t).run({}, {}))
        assertTrue(files.exists(resumeFile))
    }

    @Test fun garbageInTheResumeFileMeansAFreshStart() = realRun {
        files.write(resumeFile, "%%% not base64 %%%")
        val t = FakeTransport(files)
        assertEquals(ModelDownload.Result.Verified, job(t).run({}, {}))
        assertNull(t.requests.single().resume)
    }

    @Test fun tooLittleFreeSpaceRefusesBeforeTouchingTheNetwork() = realRun {
        val t = FakeTransport(files)
        val r = job(t, free = 7L).run({}, {})
        assertTrue(r is ModelDownload.Result.Failed)
        assertTrue("dung lượng" in (r as ModelDownload.Result.Failed).message)
        assertTrue(t.requests.isEmpty())
    }

    @Test fun oneByteUnderTheNeededSpaceRefuses() = realRun {
        val t = FakeTransport(files)
        // The bar is the pinned size x 1.1: 110 bytes for 100.
        val big = ModelVerifier(files, model, 100L, "GOOD") { "GOOD" }
        val j = ModelDownloadJob(files, big, t, url, 100L, part, resumeFile, { 109L })
        assertTrue(j.run({}, {}) is ModelDownload.Result.Failed)
        assertTrue(t.requests.isEmpty())
    }

    @Test fun cancelStopsTheTransportAndDeletesPartAndResume() = realRun {
        val t = FakeTransport(files)
        files.write(part, "x"); files.write(resumeFile, "y")
        job(t).cancel()
        assertEquals(listOf(false), t.cancels)
        assertFalse(files.exists(part))
        assertFalse(files.exists(resumeFile))
    }

    @Test fun forgetDeletesOnlyTheResumeFile() = realRun {
        files.write(part, "x"); files.write(resumeFile, "y")
        job(FakeTransport(files)).forget()
        assertTrue(files.exists(part))
        assertFalse(files.exists(resumeFile))
    }

    // ---- fault hook ----

    @Test fun netDropFiresOnceThenTheRetryWorks() = realRun {
        val inner = FakeTransport(files)
        inner.progress = listOf(1L to 8L, 4L to 8L, 6L to 8L)
        inner.script = { req -> req.saveResume(byteArrayOf(5)); DownloadTransport.Result.Cancelled }
        val j = ModelDownloadJob(files, ModelVerifier(files, model, 8L, "GOOD") { "GOOD" }, FaultTransport(inner, "net-drop"), url, 8L, part, resumeFile, { 1_000L })
        val first = j.run({}, {})
        assertTrue(first is ModelDownload.Result.Failed, "$first")
        assertTrue("Thử lại" in (first as ModelDownload.Result.Failed).message)
        assertEquals(listOf(true), inner.cancels)
        assertTrue(files.exists(resumeFile))

        inner.progress = emptyList()
        inner.script = { DownloadTransport.Result.Finished }
        assertEquals(ModelDownload.Result.Verified, j.run({}, {}))
    }

    @Test fun otherModesAndNullLeaveTheTransportAlone() = realRun {
        for (mode in listOf(null, "truncate", "disk-full")) {
            val inner = FakeTransport(files)
            val j = ModelDownloadJob(files, ModelVerifier(files, model, 8L, "GOOD") { "GOOD" }, FaultTransport(inner, mode), url, 8L, part, resumeFile, { 1_000L })
            assertEquals(ModelDownload.Result.Verified, j.run({}, {}), "mode=$mode")
            assertTrue(inner.cancels.isEmpty())
            files.delete(model); files.delete("$model.ok")
        }
    }
}

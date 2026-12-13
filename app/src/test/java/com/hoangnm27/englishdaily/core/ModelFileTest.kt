package com.hoangnm27.englishdaily.core

import android.app.DownloadManager
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.nio.file.Files
import java.util.concurrent.atomic.AtomicInteger

class ModelFileTest {
    private lateinit var dir: File
    private lateinit var model: File

    @Before fun setUp() {
        dir = Files.createTempDirectory("models").toFile()
        model = File(dir, "m.task")
    }

    @After fun tearDown() { dir.deleteRecursively() }

    private fun write(f: File, text: String) = f.writeText(text)

    @Test fun missingFileIsNotReady() {
        assertFalse(ModelFile.isReady(model))
    }

    @Test fun missingMarkerIsNotReady() {
        write(model, "abcdef")
        assertFalse(ModelFile.isReady(model))
    }

    @Test fun matchingMarkerIsReadyAndNothingIsHashed() {
        write(model, "abcdef")
        assertTrue(ModelFile.writeMarker(model))
        assertEquals("6:" + model.lastModified(), ModelFile.marker(model).readText())
        assertTrue(ModelFile.isReady(model))
    }

    @Test fun staleMarkerAfterTheFileChangedIsNotReady() {
        write(model, "abcdef")
        ModelFile.writeMarker(model)
        model.setLastModified(model.lastModified() + 5000)
        assertFalse(ModelFile.isReady(model))
    }

    @Test fun markerOfAnotherSizeIsNotReady() {
        write(model, "abcdef")
        ModelFile.writeMarker(model)
        write(model, "abcdefgh")
        model.setLastModified(ModelFile.marker(model).readText().substringAfter(':').toLong())
        assertFalse(ModelFile.isReady(model)) // size mismatch with the same time stamp
    }

    @Test fun garbageMarkerIsNotReady() {
        write(model, "abcdef")
        write(ModelFile.marker(model), "nonsense")
        assertFalse(ModelFile.isReady(model))
    }

    @Test fun clearRemovesBothFiles() {
        write(model, "abcdef")
        ModelFile.writeMarker(model)
        ModelFile.clear(model)
        assertFalse(model.exists())
        assertFalse(ModelFile.marker(model).exists())
    }

    // ---- ModelVerifier ----

    private val good = "abcdef"
    private fun verifier(hashes: AtomicInteger = AtomicInteger(), delayMs: Long = 0) =
        ModelVerifier(model, good.length.toLong(), "GOODHASH") { f ->
            hashes.incrementAndGet()
            if (delayMs > 0) Thread.sleep(delayMs)
            if (f.readText() == good) "GOODHASH" else "OTHER"
        }

    @Test fun downloadedFileThatMatchesIsRenamedAndMarked() = runBlocking {
        val part = File(dir, "m.task.part").also { write(it, good) }
        assertEquals(ModelVerifier.Outcome.Verified, verifier().verifyDownloaded(part))
        assertFalse(part.exists())
        assertEquals(good, model.readText())
        assertTrue(ModelFile.isReady(model))
    }

    @Test fun downloadedFileWithTheWrongHashIsDeleted() = runBlocking {
        val part = File(dir, "m.task.part").also { write(it, "zzzzzz") }
        assertEquals(ModelVerifier.Outcome.Mismatch, verifier().verifyDownloaded(part))
        assertFalse(part.exists())
        assertFalse(model.exists())
    }

    @Test fun downloadedFileOfTheWrongSizeIsRejectedWithoutHashing() = runBlocking {
        val hashes = AtomicInteger()
        val part = File(dir, "m.task.part").also { write(it, "abc") }
        assertEquals(ModelVerifier.Outcome.Mismatch, verifier(hashes).verifyDownloaded(part))
        assertEquals(0, hashes.get())
    }

    @Test fun aFailedRenameIsReportedAndLeavesNoMarker() = runBlocking {
        val part = File(dir, "m.task.part").also { write(it, good) }
        model.mkdirs() // a directory in the way: renameTo cannot replace it
        File(model, "x").writeText("x")
        assertEquals(ModelVerifier.Outcome.RenameFailed, verifier().verifyDownloaded(part))
        assertFalse(ModelFile.marker(model).exists())
    }

    @Test fun legacyFileWithoutMarkerIsHashedOnceAndMarked() = runBlocking {
        write(model, good)
        val hashes = AtomicInteger()
        val v = verifier(hashes)
        assertTrue(v.hasUnverifiedCandidate())
        assertTrue(v.ensureVerified())
        assertTrue(ModelFile.isReady(model))
        assertFalse(v.hasUnverifiedCandidate())
        assertTrue(v.ensureVerified())
        assertEquals(1, hashes.get())
    }

    @Test fun legacyFileWithAWrongHashIsDeleted() = runBlocking {
        write(model, "zzzzzz")
        val v = verifier()
        assertFalse(v.ensureVerified())
        assertFalse(model.exists())
        assertFalse(ModelFile.marker(model).exists())
    }

    @Test fun aStaleMarkerIsHashedAgain() = runBlocking {
        write(model, good)
        ModelFile.writeMarker(model)
        model.setLastModified(model.lastModified() + 9000)
        val hashes = AtomicInteger()
        assertTrue(verifier(hashes).ensureVerified())
        assertEquals(1, hashes.get())
        assertTrue(ModelFile.isReady(model))
    }

    @Test fun aFileOfTheWrongSizeIsLeftAlone() = runBlocking {
        write(model, "abc")
        val v = verifier()
        assertFalse(v.hasUnverifiedCandidate())
        assertFalse(v.ensureVerified())
        assertTrue(model.exists())
    }

    @Test fun concurrentCallsHashTheFileOnlyOnce() = runBlocking {
        write(model, good)
        val hashes = AtomicInteger()
        val v = verifier(hashes, delayMs = 150)
        val results = (1..6).map { async(kotlinx.coroutines.Dispatchers.Default) { v.ensureVerified() } }.awaitAll()
        assertTrue(results.all { it })
        assertEquals(1, hashes.get())
    }

    @Test fun deleteWaitsForARunningHash() = runBlocking {
        write(model, good)
        val v = verifier(delayMs = 300)
        val check = async(kotlinx.coroutines.Dispatchers.Default) { v.ensureVerified() }
        Thread.sleep(80) // the hash is running
        v.delete()
        assertTrue(check.await()) // it finished first ...
        assertFalse(model.exists()) // ... and the delete ran after it
        assertFalse(ModelFile.marker(model).exists())
    }

    // ---- restart: follow or restart a stored DownloadManager job ----

    @Test fun attachPlanFollowsALiveJobAndRestartsTheRest() {
        assertEquals(AttachPlan.Attach, attachPlan(DownloadManager.STATUS_RUNNING, false))
        assertEquals(AttachPlan.Attach, attachPlan(DownloadManager.STATUS_PENDING, false))
        assertEquals(AttachPlan.Attach, attachPlan(DownloadManager.STATUS_PAUSED, false))
        assertEquals(AttachPlan.Attach, attachPlan(DownloadManager.STATUS_SUCCESSFUL, true))
        assertEquals(AttachPlan.Fresh, attachPlan(DownloadManager.STATUS_SUCCESSFUL, false))
        assertEquals(AttachPlan.Fresh, attachPlan(DownloadManager.STATUS_FAILED, true))
        assertEquals(AttachPlan.Fresh, attachPlan(null, true))
    }
}

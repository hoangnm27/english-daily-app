package com.hoangnm27.englishdaily.core

import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.TestResult
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The 3.22.0 marker and verifier rules, moved from app/src/test, now on the common code (JVM host and iOS simulator). */
class ModelFileTest {
    private val files = MemModelFiles()
    private val model = "/models/m.task"
    private val marker = "/models/m.task.ok"
    private val mf = ModelFile(files)

    // ---- marker ----

    @Test fun missingFileIsNotReady() {
        assertFalse(mf.isReady(model))
    }

    @Test fun missingMarkerIsNotReady() {
        files.write(model, "abcdef")
        assertFalse(mf.isReady(model))
    }

    @Test fun matchingMarkerIsReadyAndNothingIsHashed() {
        files.write(model, "abcdef")
        assertTrue(mf.writeMarker(model))
        assertEquals("6:" + files.mtime(model), files.readText(marker))
        assertTrue(mf.isReady(model))
    }

    @Test fun markerFormatIsLengthColonModifiedTimeNextToTheFileWithDotOk() {
        files.write(model, "abcdef")
        files.setMtime(model, 1_700_000_123_456L)
        assertEquals(marker, mf.marker(model))
        mf.writeMarker(model)
        assertEquals("6:1700000123456", files.readText(marker))
    }

    @Test fun aMarkerWrittenBy3_22WithSurroundingWhitespaceIsStillAccepted() {
        files.write(model, "abcdef")
        files.setMtime(model, 42L)
        files.write(marker, "6:42\n")
        assertTrue(mf.isReady(model))
    }

    @Test fun staleMarkerAfterTheFileChangedIsNotReady() {
        files.write(model, "abcdef")
        mf.writeMarker(model)
        files.setMtime(model, files.mtime(model) + 5000)
        assertFalse(mf.isReady(model))
    }

    @Test fun markerOfAnotherSizeIsNotReady() {
        files.write(model, "abcdef")
        mf.writeMarker(model)
        val t = files.readText(marker)!!.substringAfter(':').toLong()
        files.write(model, "abcdefgh")
        files.setMtime(model, t)
        assertFalse(mf.isReady(model)) // size mismatch with the same time stamp
    }

    @Test fun garbageMarkerIsNotReady() {
        files.write(model, "abcdef")
        files.write(marker, "nonsense")
        assertFalse(mf.isReady(model))
    }

    @Test fun clearRemovesBothFiles() {
        files.write(model, "abcdef")
        mf.writeMarker(model)
        mf.clear(model)
        assertFalse(files.exists(model))
        assertFalse(files.exists(marker))
    }

    // ---- ModelVerifier ----

    private val good = "abcdef"

    /** A hash that reads the file through [files] and can wait, so concurrency can be arranged without sleeping threads. */
    private fun verifier(hashes: Counter = Counter(), delayMs: Long = 0) =
        ModelVerifier(files, model, good.length.toLong(), "GOODHASH") { p ->
            hashes.incrementAndGet()
            if (delayMs > 0) delay(delayMs)
            if (files.readText(p) == good) "GOODHASH" else "OTHER"
        }

    @Test fun downloadedFileThatMatchesIsRenamedAndMarked() = realRun {
        val part = "/models/m.task.part".also { files.write(it, good) }
        assertEquals(ModelVerifier.Outcome.Verified, verifier().verifyDownloaded(part))
        assertFalse(files.exists(part))
        assertEquals(good, files.readText(model))
        assertTrue(mf.isReady(model))
    }

    @Test fun downloadedFileWithTheWrongHashIsDeleted() = realRun {
        val part = "/models/m.task.part".also { files.write(it, "zzzzzz") }
        assertEquals(ModelVerifier.Outcome.Mismatch, verifier().verifyDownloaded(part))
        assertFalse(files.exists(part))
        assertFalse(files.exists(model))
    }

    @Test fun downloadedFileOfTheWrongSizeIsRejectedWithoutHashing() = realRun {
        val hashes = Counter()
        val part = "/models/m.task.part".also { files.write(it, "abc") }
        assertEquals(ModelVerifier.Outcome.Mismatch, verifier(hashes).verifyDownloaded(part))
        assertEquals(0, hashes.get())
    }

    @Test fun aFailedRenameIsReportedAndLeavesNoMarker() = realRun {
        val part = "/models/m.task.part".also { files.write(it, good) }
        files.makeDirWithChild(model) // a directory in the way: the rename cannot replace it
        assertEquals(ModelVerifier.Outcome.RenameFailed, verifier().verifyDownloaded(part))
        assertFalse(files.exists(marker))
    }

    @Test fun theDefaultHashIsARealSha256() = realRun {
        val part = "/models/m.task.part".also { files.write(it, "abc") }
        val v = ModelVerifier(files, model, 3L, "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad")
        assertEquals(ModelVerifier.Outcome.Verified, v.verifyDownloaded(part))
        assertTrue(mf.isReady(model))
    }

    @Test fun legacyFileWithoutMarkerIsHashedOnceAndMarked() = realRun {
        files.write(model, good)
        val hashes = Counter()
        val v = verifier(hashes)
        assertTrue(v.hasUnverifiedCandidate())
        assertTrue(v.ensureVerified())
        assertTrue(mf.isReady(model))
        assertFalse(v.hasUnverifiedCandidate())
        assertTrue(v.ensureVerified())
        assertEquals(1, hashes.get())
    }

    @Test fun legacyFileWithAWrongHashIsDeleted() = realRun {
        files.write(model, "zzzzzz")
        val v = verifier()
        assertFalse(v.ensureVerified())
        assertFalse(files.exists(model))
        assertFalse(files.exists(marker))
    }

    @Test fun aStaleMarkerIsHashedAgain() = realRun {
        files.write(model, good)
        mf.writeMarker(model)
        files.setMtime(model, files.mtime(model) + 9000)
        val hashes = Counter()
        assertTrue(verifier(hashes).ensureVerified())
        assertEquals(1, hashes.get())
        assertTrue(mf.isReady(model))
    }

    @Test fun aReadyMarkerIsAnsweredWithoutHashing() = realRun {
        files.write(model, good)
        mf.writeMarker(model)
        val hashes = Counter()
        val v = verifier(hashes)
        assertFalse(v.hasUnverifiedCandidate())
        assertTrue(v.isReady())
        assertTrue(v.ensureVerified())
        assertEquals(0, hashes.get())
    }

    @Test fun aFileOfTheWrongSizeIsLeftAlone() = realRun {
        files.write(model, "abc")
        val v = verifier()
        assertFalse(v.hasUnverifiedCandidate())
        assertFalse(v.ensureVerified())
        assertTrue(files.exists(model))
    }

    @Test fun concurrentCallsHashTheFileOnlyOnce() = realRun {
        files.write(model, good)
        val hashes = Counter()
        val v = verifier(hashes, delayMs = 150)
        val results = (1..6).map { async { v.ensureVerified() } }.awaitAll()
        assertTrue(results.all { it })
        assertEquals(1, hashes.get())
    }

    @Test fun deleteWaitsForARunningHash() = realRun {
        files.write(model, good)
        val started = Counter()
        val v = ModelVerifier(files, model, good.length.toLong(), "GOODHASH") { _ ->
            started.incrementAndGet()
            delay(300)
            "GOODHASH"
        }
        val check = async { v.ensureVerified() }
        while (started.get() == 0) delay(5) // the hash is running
        v.delete()
        assertTrue(check.await()) // it finished first ...
        assertFalse(files.exists(model)) // ... and the delete ran after it
        assertFalse(files.exists(marker))
    }
}

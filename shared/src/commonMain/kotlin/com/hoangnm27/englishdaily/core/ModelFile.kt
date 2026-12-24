package com.hoangnm27.englishdaily.core

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * The "this file was checked" marker of a downloaded model (3.22.0). After a SHA-256 check passes, `<file>.ok` holds
 * "<length>:<lastModified>" of the model file. A file is ready when it exists and the marker still describes it; a
 * replaced, truncated or never-checked file does not match. Reading the marker never hashes anything.
 */
class ModelFile(private val files: ModelFiles) {
    fun marker(model: String) = "$model.ok"

    /** What the marker of [model] must say right now. */
    fun stamp(model: String) = files.stamp(model)

    /** Ready = the file exists and its marker matches. No hashing, so it is cheap enough for a resume or a badge. */
    fun isReady(model: String): Boolean {
        if (!files.isFile(model)) return false
        val m = marker(model)
        if (!files.isFile(m)) return false
        return files.readText(m)?.trim() == stamp(model)
    }

    fun writeMarker(model: String): Boolean = files.writeText(marker(model), stamp(model))

    /** Removes the model and its marker. */
    fun clear(model: String) {
        files.delete(marker(model))
        files.delete(model)
    }

    fun sha256(path: String): String = sha256Of(files, path)
}

/**
 * Everything that hashes or removes one model file goes through one instance of this class, per model: a download's
 * check, the start-up check of an install from before the marker existed, and the re-check of a stale marker. They share
 * one [Mutex], so a file is never hashed twice at once, and [delete] waits for a running hash and then deletes.
 * [hash] is a parameter so tests can count calls without hashing real files.
 */
class ModelVerifier(
    private val files: ModelFiles,
    val file: String,
    private val expectedBytes: Long,
    private val sha256: String,
    private val hash: suspend (String) -> String = { sha256Of(files, it) },
) {
    enum class Outcome { Verified, Mismatch, RenameFailed }

    private val model = ModelFile(files)
    private val mutex = Mutex()

    /** "Verified in this process": the stamp the file had when this process last confirmed it. */
    private var verifiedStamp: String? = null

    /** True when the marker of the model file matches it (no hashing). */
    fun isReady(): Boolean = model.isReady(file)

    /** A file of the right size that no marker vouches for yet: it must be hashed once before use. */
    fun hasUnverifiedCandidate(): Boolean = files.isFile(file) && files.length(file) == expectedBytes && !model.isReady(file)

    private fun markVerified() {
        model.writeMarker(file) // a failed write only costs a re-hash after a restart
        verifiedStamp = model.stamp(file)
    }

    /** Checks the finished download [part]: size, then SHA-256; a match is renamed to the model file and marked. */
    suspend fun verifyDownloaded(part: String): Outcome = mutex.withLock {
        withContext(ioDispatcher) {
            if (!files.isFile(part) || files.length(part) != expectedBytes || hash(part) != sha256) {
                files.delete(part)
                return@withContext Outcome.Mismatch
            }
            files.delete(model.marker(file))
            verifiedStamp = null
            if (!files.rename(part, file)) {
                files.delete(part)
                return@withContext Outcome.RenameFailed
            }
            markVerified()
            Outcome.Verified
        }
    }

    /**
     * True when the file in place is the right one. A marker that matches, or a confirmation earlier in this process,
     * answers at once (so a caller that waited behind another one does not hash again). Otherwise a file of the right
     * size is hashed once: a match gets its marker, a mismatch is deleted. A file of another size is not touched here.
     */
    suspend fun ensureVerified(): Boolean = mutex.withLock {
        withContext(ioDispatcher) {
            if (files.isFile(file) && (model.isReady(file) || verifiedStamp == model.stamp(file))) return@withContext true
            if (!files.isFile(file) || files.length(file) != expectedBytes) return@withContext false
            if (hash(file) == sha256) {
                markVerified()
                true
            } else {
                model.clear(file)
                verifiedStamp = null
                false
            }
        }
    }

    /** Deletes the model file and its marker, after any running hash has finished. */
    suspend fun delete() = mutex.withLock {
        withContext(ioDispatcher) {
            model.clear(file)
            verifiedStamp = null
        }
    }
}

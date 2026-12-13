package com.hoangnm27.englishdaily.core

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.security.MessageDigest

/**
 * The "this file was checked" marker of a downloaded model (3.22.0). After a SHA-256 check passes, `<file>.ok` holds
 * "<length>:<lastModified>" of the model file. A file is ready when it exists and the marker still describes it; a
 * replaced, truncated or never-checked file does not match. Reading the marker never hashes anything.
 */
object ModelFile {
    fun marker(model: File) = File(model.parentFile, model.name + ".ok")

    /** What the marker of [model] must say right now. */
    fun stamp(model: File) = "${model.length()}:${model.lastModified()}"

    /** Ready = the file exists and its marker matches. No hashing, so it is cheap enough for a resume or a badge. */
    fun isReady(model: File): Boolean {
        if (!model.isFile) return false
        val m = marker(model)
        if (!m.isFile) return false
        return runCatching { m.readText().trim() == stamp(model) }.getOrDefault(false)
    }

    fun writeMarker(model: File): Boolean = runCatching { marker(model).writeText(stamp(model)); true }.getOrDefault(false)

    /** Removes the model and its marker. */
    fun clear(model: File) {
        marker(model).delete()
        model.delete()
    }

    fun sha256(f: File): String {
        val md = MessageDigest.getInstance("SHA-256")
        f.inputStream().use { inp ->
            val buf = ByteArray(1 shl 20)
            while (true) { val n = inp.read(buf); if (n < 0) break; md.update(buf, 0, n) }
        }
        return md.digest().joinToString("") { "%02x".format(it) }
    }
}

/**
 * Everything that hashes or removes one model file goes through one instance of this class, per model: a download's
 * check, the start-up check of an install from before the marker existed, and the re-check of a stale marker. They share
 * one [Mutex], so a file is never hashed twice at once, and [delete] waits for a running hash and then deletes.
 * [hash] is a parameter so tests can count calls without hashing real files.
 */
class ModelVerifier(
    val file: File,
    private val expectedBytes: Long,
    private val sha256: String,
    private val hash: (File) -> String = ModelFile::sha256,
) {
    enum class Outcome { Verified, Mismatch, RenameFailed }

    private val mutex = Mutex()

    /** "Verified in this process": the stamp the file had when this process last confirmed it. */
    private var verifiedStamp: String? = null

    /** A file of the right size that no marker vouches for yet: it must be hashed once before use. */
    fun hasUnverifiedCandidate(): Boolean = file.isFile && file.length() == expectedBytes && !ModelFile.isReady(file)

    private fun markVerified() {
        ModelFile.writeMarker(file) // a failed write only costs a re-hash after a restart
        verifiedStamp = ModelFile.stamp(file)
    }

    /** Checks the finished download [part]: size, then SHA-256; a match is renamed to the model file and marked. */
    suspend fun verifyDownloaded(part: File): Outcome = mutex.withLock {
        withContext(Dispatchers.IO) {
            if (!part.isFile || part.length() != expectedBytes || hash(part) != sha256) {
                part.delete()
                return@withContext Outcome.Mismatch
            }
            ModelFile.marker(file).delete()
            verifiedStamp = null
            if (!part.renameTo(file)) {
                part.delete()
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
        withContext(Dispatchers.IO) {
            if (file.isFile && (ModelFile.isReady(file) || verifiedStamp == ModelFile.stamp(file))) return@withContext true
            if (!file.isFile || file.length() != expectedBytes) return@withContext false
            if (hash(file) == sha256) {
                markVerified()
                true
            } else {
                ModelFile.clear(file)
                verifiedStamp = null
                false
            }
        }
    }

    /** Deletes the model file and its marker, after any running hash has finished. */
    suspend fun delete() = mutex.withLock {
        withContext(Dispatchers.IO) {
            ModelFile.clear(file)
            verifiedStamp = null
        }
    }
}

package com.hoangnm27.englishdaily.core

import kotlinx.coroutines.CancellationException
import java.util.concurrent.atomic.AtomicBoolean

/** What a status means to [ModelController], whatever the engine's own status type is. */
enum class Kind { Checking, NeedDownload, Downloading, Verifying, Loading, Ready, Failed }

/** The engine's own status type (AiStatus, PronStatus) seen through the few operations the controller needs. */
interface StatusOps<S> {
    fun current(): S
    fun set(s: S)
    fun cas(expect: S, update: S): Boolean
    fun kind(s: S): Kind
    val checking: S
    val needDownload: S
    val verifying: S
    fun downloading(percent: Int): S
    fun failed(message: String): S
}

/** One model download job; [ModelDownloader] is the real one. */
interface ModelDownload {
    sealed interface Result {
        data object Verified : Result
        data object Cancelled : Result
        data class Failed(val message: String) : Result
    }

    suspend fun run(onProgress: (Int) -> Unit, onVerifying: () -> Unit): Result

    /** Stops a running job (the poll loop returns Cancelled), removes it from the system, deletes the part file. */
    suspend fun cancel()

    /** Forgets the stored job id. */
    suspend fun forget()
}

/**
 * The status rules of one downloaded model, shared by the Tutor and the phoneme engine so they can be tested without
 * the native libraries: refresh, the one-time check of a file from before the marker, download, delete.
 * The model lock is [slot]'s; inside it only loadLocked and releaseLocked are used.
 */
class ModelController<S>(
    private val ops: StatusOps<S>,
    private val verifier: ModelVerifier,
    private val slot: LockedModel<*>,
    private val job: ModelDownload,
) {
    /** A refresh that arrived while a check was running was dropped; the check owes it once it ends. */
    private val refreshOwed = AtomicBoolean(false)

    private fun busy(k: Kind) = k == Kind.Ready || k == Kind.Downloading || k == Kind.Loading || k == Kind.Verifying

    /** [handled] runs after the status reads Checking and may settle the status itself (Gemini Nano); true = done. */
    suspend fun refresh(handled: suspend () -> Boolean = { false }) {
        val k = ops.kind(ops.current())
        if (k == Kind.Verifying) refreshOwed.set(true)
        if (busy(k)) return
        slot.withLock { refreshLocked(handled) }
    }

    /** Caller holds the lock. */
    suspend fun refreshLocked(handled: suspend () -> Boolean = { false }) {
        ops.set(ops.checking)
        if (handled()) return
        when {
            ModelFile.isReady(verifier.file) -> slot.loadLocked()
            verifier.hasUnverifiedCandidate() -> if (verifyExisting()) slot.loadLocked()
            else -> ops.set(ops.needDownload)
        }
    }

    suspend fun reload(handled: suspend () -> Boolean = { false }) = slot.withLock {
        ops.set(ops.checking)
        if (ModelFile.isReady(verifier.file)) slot.loadLocked() else refreshLocked(handled)
    }

    /** Hashes a model file that has no marker yet (once). False means it was wrong and is deleted. */
    private suspend fun verifyExisting(): Boolean {
        val prior = ops.current()
        ops.set(ops.verifying)
        // A screen that started this and left must not leave the status on Verifying, which blocks every later refresh.
        val ok = try { verifier.ensureVerified() } catch (e: CancellationException) { ops.set(prior); throw e }
        if (!ok) ops.set(ops.needDownload)
        return ok
    }

    /**
     * Start-up job for an install from before the marker existed: a correctly sized file without a marker is hashed and
     * marked, or deleted when it does not match (the status then reads NeedDownload). A refresh that came in while this
     * was hashing is run when it ends, so a valid model ends Ready, never on a stale snapshot of the status.
     */
    suspend fun migrateLegacy() {
        val s = ops.current()
        if (busy(ops.kind(s))) return
        if (!verifier.hasUnverifiedCandidate()) return
        refreshOwed.set(false)
        val ok = verifyExisting()
        if (ok) ops.cas(ops.verifying, s)
        if (refreshOwed.getAndSet(false) && ok) refresh()
    }

    /**
     * One job per model: called while a download or a check is running it returns at once. Whatever goes wrong inside the
     * job, the status ends Failed (or back where it was when this coroutine is cancelled), never on Downloading.
     */
    suspend fun download() {
        val cur = ops.current()
        val k = ops.kind(cur)
        if (k == Kind.Downloading || k == Kind.Verifying) return
        if (!ops.cas(cur, ops.downloading(0))) return
        // Progress and the check only count while the status is still ours: a delete in between has reset it.
        fun ours() = ops.kind(ops.current()).let { it == Kind.Downloading || it == Kind.Verifying }
        try {
            val result = job.run(
                onProgress = { if (ops.kind(ops.current()) == Kind.Downloading) ops.set(ops.downloading(it)) },
                onVerifying = { if (ops.kind(ops.current()) == Kind.Downloading) ops.set(ops.verifying) },
            )
            when (result) {
                ModelDownload.Result.Verified -> slot.load()
                ModelDownload.Result.Cancelled -> {}
                is ModelDownload.Result.Failed -> if (ours()) ops.set(ops.failed(result.message))
            }
        } catch (e: CancellationException) {
            if (ours()) ops.set(cur)
            throw e
        } catch (t: Throwable) {
            if (ours()) ops.set(ops.failed("Tải model thất bại: ${t.message ?: t::class.simpleName}"))
        }
    }

    /** Deletes the model and any download in progress, after a running hash or completion has finished. */
    suspend fun deleteModel() = slot.withLock {
        slot.releaseLocked()
        slot.forgetLocked()
        runCatching { job.cancel() }
        verifier.delete()
        runCatching { job.forget() }
        ops.set(ops.needDownload)
    }
}

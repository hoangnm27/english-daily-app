package com.hoangnm27.englishdaily.core

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * One loaded model (the tutor's LLM, the phoneme session) behind one lock (3.22.0). The lock is a non-reentrant
 * [Mutex], so the rule is: [loadLocked] and [releaseLocked] never lock and are called only by code that already holds
 * the lock; every public entry point ([load], [release], [use], [withLock]) takes it exactly once and never calls
 * another public one from inside.
 *
 * [release] frees the memory (Android asks for it through onTrimMemory). The next [use] loads the model again under the
 * same lock, telling the engine through [onLoading] first and [onReady] or [onFailed] after, so the learner sees the
 * Loading status meanwhile and the Failed status when it does not work. A model that was never loaded is not loaded by
 * [use]: that is the job of the engine's own refresh, after the file is checked.
 */
class LockedModel<T : Any>(
    private val create: suspend () -> T,
    private val close: (T) -> Unit,
    private val onLoading: () -> Unit,
    private val onReady: (T) -> Unit,
    private val onFailed: (Throwable) -> Unit,
) {
    private val lock = Mutex()
    private var model: T? = null
    private var released = false

    /** The loaded model, or null. Only a hint for callers that do not hold the lock. */
    val loaded: T? get() = model

    /** Holds the lock around [block]. The block may call [loadLocked] and [releaseLocked], never a public method. */
    suspend fun <R> withLock(block: suspend () -> R): R = lock.withLock { block() }

    /** Caller holds the lock. Closes any model, creates a new one. Null when it failed (after [onFailed]). */
    suspend fun loadLocked(): T? {
        // onLoading runs inside the try: a cancel that arrives before the block starts never reaches it, so Loading is
        // never set without a final status (Ready or Failed) to follow.
        return withContext(Dispatchers.Default) {
            try {
                onLoading()
                model?.let(close)
                model = null
                val m = create()
                model = m
                released = false
                onReady(m)
                m
            } catch (t: Throwable) {
                onFailed(t)
                if (t is CancellationException) throw t
                null
            }
        }
    }

    /** Caller holds the lock. Closes the model; the next [use] loads it again. */
    fun releaseLocked() {
        val m = model ?: return
        model = null
        released = true
        close(m)
    }

    /** Forgets that a model was ever released (after a delete): there is nothing to load again. */
    fun forgetLocked() { released = false }

    suspend fun load(): T? = lock.withLock { loadLocked() }

    suspend fun release() = lock.withLock { releaseLocked() }

    /** Runs [block] with the model under the lock; a released model is loaded again first. [block] gets null if there is none. */
    suspend fun <R> use(block: suspend (T?) -> R): R = lock.withLock {
        val m = model ?: if (released) loadLocked() else null
        block(m)
    }
}

/** True when the system asks apps to give memory back and the app is no longer in front: the models are released. */
fun shouldReleaseModels(trimLevel: Int): Boolean = trimLevel >= android.content.ComponentCallbacks2.TRIM_MEMORY_BACKGROUND

package com.hoangnm27.englishdaily.core

import android.content.ComponentCallbacks2
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The lock pattern of the Tutor and the phoneme engine, with a fake model: release, then use, must reload without a deadlock. */
class LockedModelTest {
    private class Fake(val id: Int) { var closed = false }

    private class Harness(var failNext: Boolean = false, var createDelayMs: Long = 0) {
        val events = mutableListOf<String>()
        val created = mutableListOf<Fake>()
        val model = LockedModel<Fake>(
            create = {
                if (createDelayMs > 0) delay(createDelayMs)
                if (failNext) { failNext = false; error("boom") }
                Fake(created.size + 1).also { created += it }
            },
            close = { it.closed = true },
            onLoading = { synchronized(events) { events += "loading" } },
            onReady = { synchronized(events) { events += "ready" } },
            onFailed = { synchronized(events) { events += "failed" } },
        )
    }

    private fun <T> run(block: suspend kotlinx.coroutines.CoroutineScope.() -> T): T = runBlocking { withTimeout(5_000) { block() } }

    @Test fun releaseThenUseReloadsWithoutADeadlock() = run {
        val h = Harness()
        h.model.load()
        assertEquals(1, h.created.size)
        h.model.release()
        assertTrue(h.created[0].closed)
        assertNull(h.model.loaded)
        val m = h.model.use { it }
        assertNotNull(m)
        assertEquals(2, h.created.size)
        assertEquals(listOf("loading", "ready", "loading", "ready"), h.events)
    }

    @Test fun aModelThatWasNeverLoadedIsNotLoadedByUse() = run {
        val h = Harness()
        assertNull(h.model.use { it })
        assertEquals(0, h.created.size)
        h.model.release() // nothing to release, and no reload is owed afterwards
        assertNull(h.model.use { it })
        assertEquals(0, h.created.size)
    }

    @Test fun aFailedReloadReportsFailedAndGivesTheCallerNull() = run {
        val h = Harness()
        h.model.load()
        h.model.release()
        h.failNext = true
        assertNull(h.model.use { it })
        assertEquals(listOf("loading", "ready", "loading", "failed"), h.events)
        // The next use tries again and works.
        assertNotNull(h.model.use { it })
        assertEquals("ready", h.events.last())
    }

    @Test fun useHoldsTheLockSoReleaseWaitsForTheRunningWork() = run {
        val h = Harness()
        h.model.load()
        val inside = CompletableDeferred<Unit>()
        val finish = CompletableDeferred<Unit>()
        val work = async(Dispatchers.Default) { h.model.use { m -> inside.complete(Unit); finish.await(); m!!.closed } }
        inside.await()
        val rel = async(Dispatchers.Default) { h.model.release() }
        delay(150)
        assertFalse("release must wait", rel.isCompleted)
        finish.complete(Unit)
        assertFalse("the work saw an open model", work.await())
        rel.await()
        assertTrue(h.created[0].closed)
    }

    @Test fun loadLockedCanBeCalledFromInsideWithLock() = run {
        val h = Harness()
        h.model.withLock { h.model.loadLocked(); h.model.releaseLocked(); h.model.loadLocked() }
        assertEquals(2, h.created.size)
        assertTrue(h.created[0].closed)
        assertFalse(h.created[1].closed)
    }

    @Test fun manyConcurrentUsesAndReleasesNeverDeadlockAndNeverUseAClosedModel() = run {
        val h = Harness()
        h.model.load()
        val jobs = (1..40).map { i ->
            async(Dispatchers.Default) {
                if (i % 3 == 0) h.model.release()
                else h.model.use { m -> assertFalse(m!!.closed); delay(1); m.closed }
            }
        }
        jobs.awaitAll()
        Unit
    }

    @Test fun aCancelledLoadReportsFailedSoTheStatusIsNotStuckOnLoading() = runBlocking {
        val h = Harness(createDelayMs = 10_000)
        val job = launch(Dispatchers.Default) { h.model.load() }
        delay(200)
        job.cancel(CancellationException("left the screen"))
        job.join()
        assertEquals(listOf("loading", "failed"), h.events)
    }

    @Test fun deleteLeavesNothingToReload() = run {
        val h = Harness()
        h.model.load()
        h.model.withLock { h.model.releaseLocked(); h.model.forgetLocked() }
        assertNull(h.model.use { it })
        assertEquals(1, h.created.size)
    }

    @Test fun onlyTheBackgroundTrimLevelsReleaseTheModels() {
        assertFalse(shouldReleaseModels(ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN))
        assertFalse(shouldReleaseModels(ComponentCallbacks2.TRIM_MEMORY_RUNNING_CRITICAL))
        assertTrue(shouldReleaseModels(ComponentCallbacks2.TRIM_MEMORY_BACKGROUND))
        assertTrue(shouldReleaseModels(ComponentCallbacks2.TRIM_MEMORY_MODERATE))
        assertTrue(shouldReleaseModels(ComponentCallbacks2.TRIM_MEMORY_COMPLETE))
    }

    @Test fun aCancelBeforeTheLoadBlockStartsLeavesNoLoadingStatus() = runBlocking {
        val h = Harness()
        val job = launch(Dispatchers.Default) {
            // Cancelled before loadLocked is entered: withContext throws before its block, so Loading is never set.
            kotlin.coroutines.coroutineContext[kotlinx.coroutines.Job]!!.cancel()
            try { h.model.load() } catch (e: CancellationException) { /* expected */ }
        }
        job.join()
        assertFalse("Loading without a final status: ${h.events}", h.events.lastOrNull() == "loading")
        assertEquals(0, h.created.size)
    }
}

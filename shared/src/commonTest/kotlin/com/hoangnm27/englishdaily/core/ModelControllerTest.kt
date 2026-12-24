package com.hoangnm27.englishdaily.core

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The status rules shared by the Tutor and the phoneme engine, run against fakes (no native libraries). */
class ModelControllerTest {
    private data class St(val kind: Kind, val n: Int = 0, val msg: String = "")

    private class Ops(start: St) : StatusOps<St> {
        private val cur = MutableStateFlow(start)
        private val logState = MutableStateFlow(listOf<St>())
        val log: List<St> get() = logState.value
        override fun current() = cur.value
        override fun set(s: St) { cur.value = s; logState.update { it + s } }
        override fun cas(expect: St, update: St): Boolean {
            if (!cur.compareAndSet(expect, update)) return false
            logState.update { it + update }
            return true
        }
        override fun kind(s: St) = s.kind
        override val checking = St(Kind.Checking)
        override val needDownload = St(Kind.NeedDownload)
        override val verifying = St(Kind.Verifying)
        override fun downloading(percent: Int) = St(Kind.Downloading, percent)
        override fun failed(message: String) = St(Kind.Failed, msg = message)
    }

    private class FakeJob : ModelDownload {
        var runBlock: suspend (onProgress: (Int) -> Unit, onVerifying: () -> Unit) -> ModelDownload.Result = { _, _ -> ModelDownload.Result.Verified }
        val cancelled = Counter()
        val forgotten = Counter()
        override suspend fun run(onProgress: (Int) -> Unit, onVerifying: () -> Unit) = runBlock(onProgress, onVerifying)
        override suspend fun cancel() { cancelled.incrementAndGet() }
        override suspend fun forget() { forgotten.incrementAndGet() }
    }

    private val files = MemModelFiles()
    private val mf = ModelFile(files)
    private val model = "/models/m.task"
    private val good = "abcdef"

    private class Rig(val ops: Ops, val ctl: ModelController<St>, val job: FakeJob, val slot: LockedModel<Any>)

    /** [gate] holds every hash until it completes, so a check can be kept running while the test acts. */
    private fun rig(start: St = St(Kind.NeedDownload), gate: CompletableDeferred<Unit>? = null, failLoad: Boolean = false): Rig {
        val ops = Ops(start)
        val verifier = ModelVerifier(files, model, good.length.toLong(), "GOOD") { p -> gate?.await(); if (files.readText(p) == good) "GOOD" else "BAD" }
        val slot = LockedModel<Any>(
            create = { if (failLoad) error("no") else Any() },
            close = {},
            onLoading = { ops.set(St(Kind.Loading)) },
            onReady = { ops.set(St(Kind.Ready)) },
            onFailed = { ops.set(St(Kind.Failed, msg = "load")) },
        )
        val job = FakeJob()
        return Rig(ops, ModelController(ops, verifier, slot, job), job, slot)
    }

    // ---- 1. migration and a refresh that arrives while it hashes ----

    @Test fun aRefreshDuringTheLegacyCheckIsRunWhenItEndsSoAValidModelEndsReady() = realRun {
        files.write(model, good)
        val gate = CompletableDeferred<Unit>()
        val r = rig(gate = gate)
        val mig = async { r.ctl.migrateLegacy() }
        while (r.ops.current().kind != Kind.Verifying) delay(10)
        r.ctl.refresh() // dropped while Verifying, but owed
        assertEquals(Kind.Verifying, r.ops.current().kind)
        gate.complete(Unit)
        mig.await()
        assertEquals(Kind.Ready, r.ops.current().kind)
        assertTrue(mf.isReady(model))
    }

    @Test fun withoutARefreshTheLegacyCheckRestoresTheStatusItFound() = realRun {
        files.write(model, good)
        val r = rig(start = St(Kind.Checking))
        r.ctl.migrateLegacy()
        assertEquals(Kind.Checking, r.ops.current().kind)
        assertTrue(mf.isReady(model))
    }

    @Test fun aLegacyFileThatDoesNotMatchIsDeletedAndShowsTheDownloadPrompt() = realRun {
        files.write(model, "zzzzzz")
        val r = rig()
        r.ctl.migrateLegacy()
        assertEquals(Kind.NeedDownload, r.ops.current().kind)
        assertFalse(files.exists(model))
    }

    // ---- 2. a download that throws never leaves Downloading or Verifying ----

    @Test fun aThrowingJobEndsFailed() = realRun {
        val r = rig()
        r.job.runBlock = { _, _ -> error("enqueue failed") }
        r.ctl.download()
        assertEquals(Kind.Failed, r.ops.current().kind)
        assertTrue(r.ops.current().msg.contains("enqueue failed"))
    }

    @Test fun aJobThatThrowsWhileVerifyingEndsFailed() = realRun {
        val r = rig()
        r.job.runBlock = { _, onVerifying -> onVerifying(); throw Exception("disk") }
        r.ctl.download()
        assertEquals(Kind.Failed, r.ops.current().kind)
    }

    @Test fun aCancelledDownloadRestoresTheStatusAndRethrows() = realRun {
        val r = rig(start = St(Kind.Failed, msg = "old"))
        val started = CompletableDeferred<Unit>()
        r.job.runBlock = { _, _ -> started.complete(Unit); delay(60_000); ModelDownload.Result.Verified }
        val j = launch { r.ctl.download() }
        started.await()
        assertEquals(Kind.Downloading, r.ops.current().kind)
        j.cancel(CancellationException("x"))
        j.join()
        assertEquals(St(Kind.Failed, msg = "old"), r.ops.current())
    }

    @Test fun aGoodDownloadLoadsTheModel() = realRun {
        val r = rig()
        r.job.runBlock = { p, v -> p(40); v(); ModelDownload.Result.Verified }
        r.ctl.download()
        assertEquals(Kind.Ready, r.ops.current().kind)
        assertTrue(r.ops.log.contains(St(Kind.Downloading, 40)))
    }

    @Test fun aSecondDownloadWhileOneRunsReturnsAtOnce() = realRun {
        val r = rig()
        val release = CompletableDeferred<Unit>()
        val runs = Counter()
        r.job.runBlock = { _, _ -> runs.incrementAndGet(); release.await(); ModelDownload.Result.Verified }
        val a = async { r.ctl.download() }
        while (runs.get() == 0) delay(10)
        r.ctl.download()
        release.complete(Unit); a.await()
        assertEquals(1, runs.get())
    }

    // ---- 5. delete during a download ----

    @Test fun deletingDuringADownloadCancelsTheJobAndTheLateResultChangesNothing() = realRun {
        val r = rig()
        val started = CompletableDeferred<Unit>()
        val finish = CompletableDeferred<Unit>()
        r.job.runBlock = { p, _ -> started.complete(Unit); finish.await(); p(77); ModelDownload.Result.Cancelled }
        val d = async { r.ctl.download() }
        started.await()
        r.ctl.deleteModel()
        assertEquals(1, r.job.cancelled.get())
        assertEquals(Kind.NeedDownload, r.ops.current().kind)
        finish.complete(Unit); d.await()
        assertEquals(Kind.NeedDownload, r.ops.current().kind, "a late progress tick must not revive Downloading")
    }

    @Test fun deleteRemovesTheModelAndTheMarker() = realRun {
        files.write(model, good); mf.writeMarker(model)
        val r = rig(start = St(Kind.Ready))
        r.ctl.deleteModel()
        assertFalse(files.exists(model)); assertFalse(files.exists(mf.marker(model)))
        assertEquals(Kind.NeedDownload, r.ops.current().kind)
        assertTrue(r.job.forgotten.get() >= 1)
    }

    @Test fun refreshOfAReadyFileLoadsIt() = realRun {
        files.write(model, good); mf.writeMarker(model)
        val r = rig()
        r.ctl.refresh()
        assertEquals(Kind.Ready, r.ops.current().kind)
    }
}

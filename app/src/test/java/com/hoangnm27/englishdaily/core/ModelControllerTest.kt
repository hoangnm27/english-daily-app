package com.hoangnm27.englishdaily.core

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.nio.file.Files
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

/** The status rules shared by the Tutor and the phoneme engine, run against fakes (no native libraries). */
class ModelControllerTest {
    private data class St(val kind: Kind, val n: Int = 0, val msg: String = "")

    private class Ops(start: St) : StatusOps<St> {
        @Volatile var cur = start
        val log = mutableListOf<St>()
        @Synchronized override fun current() = cur
        @Synchronized override fun set(s: St) { cur = s; log += s }
        @Synchronized override fun cas(expect: St, update: St): Boolean { if (cur != expect) return false; cur = update; log += update; return true }
        override fun kind(s: St) = s.kind
        override val checking = St(Kind.Checking)
        override val needDownload = St(Kind.NeedDownload)
        override val verifying = St(Kind.Verifying)
        override fun downloading(percent: Int) = St(Kind.Downloading, percent)
        override fun failed(message: String) = St(Kind.Failed, msg = message)
    }

    private class FakeJob : ModelDownload {
        var runBlock: suspend (onProgress: (Int) -> Unit, onVerifying: () -> Unit) -> ModelDownload.Result = { _, _ -> ModelDownload.Result.Verified }
        val cancelled = AtomicInteger()
        val forgotten = AtomicInteger()
        override suspend fun run(onProgress: (Int) -> Unit, onVerifying: () -> Unit) = runBlock(onProgress, onVerifying)
        override suspend fun cancel() { cancelled.incrementAndGet() }
        override suspend fun forget() { forgotten.incrementAndGet() }
    }

    private lateinit var dir: File
    private lateinit var model: File
    private val good = "abcdef"

    @Before fun setUp() { dir = Files.createTempDirectory("ctl").toFile(); model = File(dir, "m.task") }
    @After fun tearDown() { dir.deleteRecursively() }

    private class Rig(val ops: Ops, val ctl: ModelController<St>, val job: FakeJob, val slot: LockedModel<Any>, val hashGate: CountDownLatch?)

    private fun rig(start: St = St(Kind.NeedDownload), gate: CountDownLatch? = null, failLoad: Boolean = false): Rig {
        val ops = Ops(start)
        val verifier = ModelVerifier(model, good.length.toLong(), "GOOD") { f -> gate?.await(5, TimeUnit.SECONDS); if (f.readText() == good) "GOOD" else "BAD" }
        val slot = LockedModel<Any>(
            create = { if (failLoad) error("no") else Any() },
            close = {},
            onLoading = { ops.set(St(Kind.Loading)) },
            onReady = { ops.set(St(Kind.Ready)) },
            onFailed = { ops.set(St(Kind.Failed, msg = "load")) },
        )
        val job = FakeJob()
        return Rig(ops, ModelController(ops, verifier, slot, job), job, slot, gate)
    }

    private fun <T> run(block: suspend kotlinx.coroutines.CoroutineScope.() -> T): T = runBlocking { withTimeout(10_000) { block() } }

    // ---- 1. migration and a refresh that arrives while it hashes ----

    @Test fun aRefreshDuringTheLegacyCheckIsRunWhenItEndsSoAValidModelEndsReady() = run {
        model.writeText(good)
        val gate = CountDownLatch(1)
        val r = rig(gate = gate)
        val mig = async(Dispatchers.Default) { r.ctl.migrateLegacy() }
        while (r.ops.current().kind != Kind.Verifying) delay(10)
        r.ctl.refresh() // dropped while Verifying, but owed
        assertEquals(Kind.Verifying, r.ops.current().kind)
        gate.countDown()
        mig.await()
        assertEquals(Kind.Ready, r.ops.current().kind)
        assertTrue(ModelFile.isReady(model))
    }

    @Test fun withoutARefreshTheLegacyCheckRestoresTheStatusItFound() = run {
        model.writeText(good)
        val r = rig(start = St(Kind.Checking))
        r.ctl.migrateLegacy()
        assertEquals(Kind.Checking, r.ops.current().kind)
        assertTrue(ModelFile.isReady(model))
    }

    @Test fun aLegacyFileThatDoesNotMatchIsDeletedAndShowsTheDownloadPrompt() = run {
        model.writeText("zzzzzz")
        val r = rig()
        r.ctl.migrateLegacy()
        assertEquals(Kind.NeedDownload, r.ops.current().kind)
        assertFalse(model.exists())
    }

    // ---- 2. a download that throws never leaves Downloading or Verifying ----

    @Test fun aThrowingJobEndsFailed() = run {
        val r = rig()
        r.job.runBlock = { _, _ -> error("enqueue failed") }
        r.ctl.download()
        assertEquals(Kind.Failed, r.ops.current().kind)
        assertTrue(r.ops.current().msg.contains("enqueue failed"))
    }

    @Test fun aJobThatThrowsWhileVerifyingEndsFailed() = run {
        val r = rig()
        r.job.runBlock = { _, onVerifying -> onVerifying(); throw java.io.IOException("disk") }
        r.ctl.download()
        assertEquals(Kind.Failed, r.ops.current().kind)
    }

    @Test fun aCancelledDownloadRestoresTheStatusAndRethrows() = run {
        val r = rig(start = St(Kind.Failed, msg = "old"))
        val started = CompletableDeferred<Unit>()
        r.job.runBlock = { _, _ -> started.complete(Unit); delay(60_000); ModelDownload.Result.Verified }
        val j = launch(Dispatchers.Default) { r.ctl.download() }
        started.await()
        assertEquals(Kind.Downloading, r.ops.current().kind)
        j.cancel(CancellationException("x"))
        j.join()
        assertEquals(St(Kind.Failed, msg = "old"), r.ops.current())
    }

    @Test fun aGoodDownloadLoadsTheModel() = run {
        val r = rig()
        r.job.runBlock = { p, v -> p(40); v(); ModelDownload.Result.Verified }
        r.ctl.download()
        assertEquals(Kind.Ready, r.ops.current().kind)
        assertTrue(r.ops.log.contains(St(Kind.Downloading, 40)))
    }

    @Test fun aSecondDownloadWhileOneRunsReturnsAtOnce() = run {
        val r = rig()
        val release = CompletableDeferred<Unit>()
        val runs = AtomicInteger()
        r.job.runBlock = { _, _ -> runs.incrementAndGet(); release.await(); ModelDownload.Result.Verified }
        val a = async(Dispatchers.Default) { r.ctl.download() }
        while (runs.get() == 0) delay(10)
        r.ctl.download()
        release.complete(Unit); a.await()
        assertEquals(1, runs.get())
    }

    // ---- 5. delete during a download ----

    @Test fun deletingDuringADownloadCancelsTheJobAndTheLateResultChangesNothing() = run {
        val r = rig()
        val started = CompletableDeferred<Unit>()
        val finish = CompletableDeferred<Unit>()
        r.job.runBlock = { p, _ -> started.complete(Unit); finish.await(); p(77); ModelDownload.Result.Cancelled }
        val d = async(Dispatchers.Default) { r.ctl.download() }
        started.await()
        r.ctl.deleteModel()
        assertEquals(1, r.job.cancelled.get())
        assertEquals(Kind.NeedDownload, r.ops.current().kind)
        finish.complete(Unit); d.await()
        assertEquals("a late progress tick must not revive Downloading", Kind.NeedDownload, r.ops.current().kind)
    }

    @Test fun deleteRemovesTheModelAndTheMarker() = run {
        model.writeText(good); ModelFile.writeMarker(model)
        val r = rig(start = St(Kind.Ready))
        r.ctl.deleteModel()
        assertFalse(model.exists()); assertFalse(ModelFile.marker(model).exists())
        assertEquals(Kind.NeedDownload, r.ops.current().kind)
        assertTrue(r.job.forgotten.get() >= 1)
    }

    @Test fun refreshOfAReadyFileLoadsIt() = run {
        model.writeText(good); ModelFile.writeMarker(model)
        val r = rig()
        r.ctl.refresh()
        assertEquals(Kind.Ready, r.ops.current().kind)
    }
}

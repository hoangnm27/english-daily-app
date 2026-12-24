package com.hoangnm27.englishdaily.pron

import com.hoangnm27.englishdaily.core.Kind
import com.hoangnm27.englishdaily.core.LockedModel
import com.hoangnm27.englishdaily.core.ModelController
import com.hoangnm27.englishdaily.core.ModelDownload
import com.hoangnm27.englishdaily.core.ModelVerifier
import com.hoangnm27.englishdaily.core.StatusOps
import com.hoangnm27.englishdaily.ui.platform.PronPort
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.time.TimeSource

/** One loaded ORT session as the engine sees it. [close] frees the model's memory. */
interface PhonemeSession {
    /** Logits of 16 kHz normalized [samples], or null when the run failed. */
    fun logits(samples: FloatArray): PhonemeLogits?
    fun close()
}

/** [frames] x [classes] logits, row-major in [values]. */
class PhonemeLogits(val frames: Int, val classes: Int, val values: FloatArray)

/** Opens the model file as a [PhonemeSession]; throws with a readable message when it cannot. iOS: the Swift ORT bridge. */
fun interface PhonemeRuntime {
    fun open(modelPath: String): PhonemeSession
}

/** Bytes the system would still let the app allocate (iOS: os_proc_available_memory). */
fun interface MemoryProbe {
    fun availableBytes(): Long
}

/**
 * The pronunciation engine on a platform whose ONNX Runtime is a [PhonemeRuntime] (iOS). It is the Android engine's
 * rules without the platform code: the model file is checked and downloaded through [ModelController], the session
 * lives in one [LockedModel], and scoring is [PhonemeScorer]. Memory rules from the Phase 0 measurements (iPad Air 5):
 * a load is refused while less than [minAvailableBytes] is available, the session is released when the lab closes
 * ([releaseOnClose]) and on a memory warning ([onMemoryWarning]); there is no timer, because the footprint after a
 * release stays 180 MB above idle either way.
 */
class ModelPronEngine(
    private val verifier: ModelVerifier,
    private val modelPath: String,
    job: ModelDownload,
    private val runtime: PhonemeRuntime,
    private val memory: MemoryProbe?,
    private val vocabJson: () -> String,
    private val cmudict: () -> Sequence<String>,
    private val minAvailableBytes: Long = MIN_AVAILABLE_BYTES,
    private val log: (String) -> Unit = {},
) : PronPort {
    private val _status = MutableStateFlow<PronStatus>(PronStatus.NeedDownload)
    override val status: StateFlow<PronStatus> = _status.asStateFlow()

    override val releaseOnClose: Boolean get() = true

    /** A load that the memory rule turned away. */
    private class LowMemory(val available: Long) : Exception("available=$available")

    private val slot = LockedModel<PhonemeSession>(
        create = {
            val avail = memory?.availableBytes()
            // os_proc_available_memory answers 0 where the app has no memory limit to measure against (the simulator):
            // zero and below read as "unknown", never as "no memory left".
            if (avail != null && avail > 0 && avail < minAvailableBytes) {
                log("pron load refused: available=${avail / MB} MB, needs ${minAvailableBytes / MB} MB")
                throw LowMemory(avail)
            }
            val t0 = TimeSource.Monotonic.markNow()
            val s = runtime.open(modelPath)
            lexicon.size // parse the dictionary now, not on the first scored sentence
            classes
            log("pron loaded in ${t0.elapsedNow().inWholeMilliseconds} ms, available=${(memory?.availableBytes() ?: -1L) / MB} MB")
            s
        },
        close = { s -> runCatching { s.close() }; log("pron session released") },
        onLoading = { _status.value = PronStatus.Loading },
        onReady = { _status.value = PronStatus.Ready },
        onFailed = { t ->
            _status.value = PronStatus.Failed(
                if (t is LowMemory) LOW_MEMORY_TEXT else "Không nạp được model chấm âm: ${t.message}",
            )
        },
    )

    private val ctl = ModelController(
        object : StatusOps<PronStatus> {
            override fun current(): PronStatus = _status.value
            override fun set(s: PronStatus) { _status.value = s }
            override fun cas(expect: PronStatus, update: PronStatus) = _status.compareAndSet(expect, update)
            override fun kind(s: PronStatus) = when (s) {
                PronStatus.NeedDownload -> Kind.NeedDownload
                is PronStatus.Downloading -> Kind.Downloading
                PronStatus.Verifying -> Kind.Verifying
                PronStatus.Loading -> Kind.Loading
                PronStatus.Ready -> Kind.Ready
                is PronStatus.Failed -> Kind.Failed
            }
            override val checking get() = PronStatus.NeedDownload // this engine has no Checking state
            override val needDownload get() = PronStatus.NeedDownload
            override val verifying get() = PronStatus.Verifying
            override fun downloading(percent: Int) = PronStatus.Downloading(percent)
            override fun failed(message: String) = PronStatus.Failed(message)
        },
        verifier, slot, job,
    )

    val classes: Gop.Classes by lazy { Gop.Classes(Json.parseToJsonElement(vocabJson()).jsonObject.mapValues { it.value.jsonPrimitive.int }) }

    override val lexicon: Lexicon by lazy {
        val t0 = TimeSource.Monotonic.markNow()
        Lexicon.parse(cmudict()).also { log("pron cmudict parsed in ${t0.elapsedNow().inWholeMilliseconds} ms, ${it.size} entries") }
    }

    private val scorer by lazy { PhonemeScorer(classes, lexicon) }

    override fun labReady(): Boolean = verifier.isReady()

    override suspend fun refresh() = ctl.refresh()

    override suspend fun download() = ctl.download()

    override suspend fun deleteModel() = ctl.deleteModel()

    override suspend fun release() = slot.release()

    /** The system asked for memory back: close the session; the next scoring call loads it again. */
    suspend fun onMemoryWarning() {
        log("pron memory warning")
        slot.release()
    }

    /** Frame log-probabilities per phone class for a recording, or null when the model is not loaded. */
    private suspend fun logProbs(pcm: ShortArray): Array<FloatArray>? = slot.use { session ->
        withContext(Dispatchers.Default) {
            val s = session ?: return@withContext null // never loaded, or a refused reload: the status says which
            val x = PcmAudio.normalize(pcm)
            if (x.size < PcmAudio.RATE / 5) return@withContext Array(0) { FloatArray(0) }
            val out = s.logits(x) ?: return@withContext null
            val rows = Array(out.frames) { t -> out.values.copyOfRange(t * out.classes, (t + 1) * out.classes) }
            Gop.classLogProbs(rows, classes)
        }
    }

    override suspend fun analyze(pcm: ShortArray, text: String): SentenceResult? {
        val t0 = TimeSource.Monotonic.markNow()
        val lp = logProbs(pcm) ?: return null
        val r = withContext(Dispatchers.Default) { scorer.score(lp, text, pcm.size / PcmAudio.RATE.toFloat()) }
        // The device check (M1) reads these lines: audio length, time, and the memory still available afterwards.
        log("pron scored ${pcm.size / PcmAudio.RATE.toFloat()} s in ${t0.elapsedNow().inWholeMilliseconds} ms, available=${(memory?.availableBytes() ?: -1L) / MB} MB peak=${PcmAudio.peak(pcm)} rms200=${PcmAudio.loudestWindowRms(pcm)}")
        return r
    }

    override suspend fun comparePair(pcm: ShortArray, target: String, other: String): Float? {
        val lp = logProbs(pcm) ?: return null
        return scorer.pairMargin(lp, target, other)
    }

    companion object {
        /** Load refused below this (plan v3.23.0, Phase 0: arena off, footprint after release 352-357 MB). */
        const val MIN_AVAILABLE_BYTES = 1200L * 1024L * 1024L
        const val LOW_MEMORY_TEXT = "Máy đang còn ít bộ nhớ trống. Hãy đóng bớt các app khác rồi bấm Thử lại."
        private const val MB = 1024L * 1024L
    }
}

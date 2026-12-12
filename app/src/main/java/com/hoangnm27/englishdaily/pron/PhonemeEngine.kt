package com.hoangnm27.englishdaily.pron

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import android.content.Context
import android.util.Log
import com.hoangnm27.englishdaily.core.LockedModel
import com.hoangnm27.englishdaily.core.ModelDownloader
import com.hoangnm27.englishdaily.core.ModelFile
import com.hoangnm27.englishdaily.core.ModelVerifier
import com.hoangnm27.englishdaily.data.DevicePrefs
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import java.nio.FloatBuffer

sealed interface PronStatus {
    data object NeedDownload : PronStatus
    data class Downloading(val percent: Int) : PronStatus
    data object Verifying : PronStatus
    data object Loading : PronStatus
    data object Ready : PronStatus
    data class Failed(val message: String) : PronStatus
}

/** One word of a scored sentence. phones is empty when the word is not in the dictionary. */
data class WordResult(val word: String, val phones: List<Gop.PhoneScore>, val verdicts: List<PhoneVerdict>, val known: Boolean)

data class SentenceResult(val words: List<WordResult>, val score: Int, val seconds: Float) {
    val tooShort get() = seconds < 0.4f
    /** Bad phones first, then weak ones, each phone kind once. */
    val problems: List<Pair<Gop.PhoneScore, PhoneVerdict>>
        get() = words.flatMap { w -> w.phones.zip(w.verdicts) }
            .filter { it.second == PhoneVerdict.BAD || it.second == PhoneVerdict.WEAK }
            .sortedWith(compareBy({ it.second != PhoneVerdict.BAD }, { it.first.gop }))
            .distinctBy { it.first.phone }
}

/**
 * Phoneme-level pronunciation scoring, fully on the phone.
 *
 * The acoustic model is a wav2vec2 CTC phoneme recognizer fine-tuned on speechocean762 (L2 English
 * read by learners), exported to ONNX int8 (Apache-2.0, 357 MB). It is downloaded once into the app's
 * own storage and checked by SHA-256 before use.
 */
class PhonemeEngine(private val context: Context, device: DevicePrefs) {
    private val _status = MutableStateFlow<PronStatus>(PronStatus.NeedDownload)
    val status: StateFlow<PronStatus> = _status.asStateFlow()

    /** The ONNX session with the environment it was made in. The environment is process-wide; only the session is closed. */
    private class Loaded(val env: OrtEnvironment, val session: OrtSession)

    /**
     * The loaded session behind the one lock that also serialises scoring. Never call a public locking method of this
     * class (refresh, load, release, deleteModel, logProbs and what calls it) from inside that lock: it is not
     * reentrant, so inside it only [LockedModel.loadLocked] and [LockedModel.releaseLocked] are used.
     */
    private val slot = LockedModel<Loaded>(
        create = {
            val e = OrtEnvironment.getEnvironment()
            // Belt and braces next to the manifest removal of TelemetryInitializer: no usage events.
            runCatching { e.setTelemetry(false) }
            val opts = OrtSession.SessionOptions().apply { setIntraOpNumThreads(4) }
            val session = e.createSession(modelFile.absolutePath, opts)
            lexicon.size // parse the dictionary now, not on the first scored sentence
            Loaded(e, session)
        },
        close = { runCatching { it.session.close() } },
        onLoading = { _status.value = PronStatus.Loading },
        onReady = { _status.value = PronStatus.Ready },
        onFailed = { t ->
            Log.e("PhonemeEngine", "load failed", t)
            _status.value = PronStatus.Failed("Không nạp được model chấm âm: ${t.message}")
        },
    )

    val modelFile: File get() = File(context.getExternalFilesDir("models"), MODEL_FILE)

    /** Where a download writes before the check and the rename to [modelFile]. */
    val partFile: File get() = File(modelFile.parentFile, "$MODEL_FILE.part")

    private val verifier = ModelVerifier(modelFile, MODEL_BYTES, MODEL_SHA256)
    private val downloader = ModelDownloader(
        context, device, "pron", verifier, partFile, MODEL_URL,
        "BiKid's English - pronunciation model", "Phoneme scoring model (357 MB)", MODEL_BYTES,
    )

    /** True once the start-up check of an install from before the marker existed has finished (see [migrateLegacy]). */
    @Volatile var legacyChecked = false

    /**
     * Whether the kids tile for Phòng phát âm may show. The marker decides; until the start-up check has finished, a
     * correctly sized file without a marker also counts (today's rule), so the tile never vanishes after the update.
     */
    fun labReady(): Boolean = ModelFile.isReady(modelFile) || (!legacyChecked && modelFile.length() == MODEL_BYTES)

    val classes: Gop.Classes by lazy {
        val text = context.assets.open("pron/phoneme-vocab.json").bufferedReader().use { it.readText() }
        Gop.Classes(Json.parseToJsonElement(text).jsonObject.mapValues { it.value.jsonPrimitive.int })
    }

    val lexicon: Lexicon by lazy { context.assets.open("pron/cmudict.txt").bufferedReader().use { Lexicon.parse(it.lineSequence()) } }

    fun isReady() = _status.value is PronStatus.Ready

    suspend fun refresh() {
        val s = _status.value
        if (s is PronStatus.Ready || s is PronStatus.Downloading || s is PronStatus.Loading || s is PronStatus.Verifying) return
        slot.withLock {
            when {
                ModelFile.isReady(modelFile) -> slot.loadLocked()
                verifier.hasUnverifiedCandidate() -> if (verifyExisting()) slot.loadLocked()
                else -> _status.value = PronStatus.NeedDownload
            }
        }
    }

    /** Hashes a model file that has no marker yet (once; see [ModelVerifier]). False means it was wrong and is deleted. */
    private suspend fun verifyExisting(): Boolean {
        val prior = _status.value
        _status.value = PronStatus.Verifying
        // A screen that started this and left must not leave the status on Verifying, which blocks every later refresh.
        val ok = try { verifier.ensureVerified() } catch (e: CancellationException) { _status.value = prior; throw e }
        if (!ok) _status.value = PronStatus.NeedDownload
        return ok
    }

    /**
     * Start-up job for an install from before the marker existed: a correctly sized file without a marker is hashed and
     * marked, or deleted when it does not match (the status then reads NeedDownload). Nothing is loaded here.
     */
    suspend fun migrateLegacy() {
        try {
            val s = _status.value
            if (s is PronStatus.Ready || s is PronStatus.Downloading || s is PronStatus.Loading || s is PronStatus.Verifying) return
            if (!verifier.hasUnverifiedCandidate()) return
            if (verifyExisting()) _status.compareAndSet(PronStatus.Verifying, s)
        } finally {
            legacyChecked = true
        }
    }

    /** Loads the model from its file (takes the lock). */
    suspend fun load() { slot.load() }

    /**
     * Frees the session's memory; the next scoring call loads it again under the same lock and shows Loading meanwhile.
     * Called from the application's onTrimMemory, in the app scope.
     */
    suspend fun release() = slot.release()

    /**
     * One-time download through the system DownloadManager, then a SHA-256 check, then load. One job per model: called
     * while a download or a check is running it returns at once; after a restart it follows the job that is still
     * running (see [ModelDownloader]).
     */
    suspend fun download() {
        val cur = _status.value
        if (cur is PronStatus.Downloading || cur is PronStatus.Verifying) return
        if (!_status.compareAndSet(cur, PronStatus.Downloading(0))) return
        val result = downloader.run(
            onProgress = { _status.value = PronStatus.Downloading(it) },
            onVerifying = { _status.value = PronStatus.Verifying },
        )
        when (result) {
            ModelDownloader.Result.Verified -> slot.load()
            is ModelDownloader.Result.Failed -> _status.value = PronStatus.Failed(result.message)
        }
    }

    suspend fun deleteModel() = slot.withLock {
        slot.releaseLocked()
        slot.forgetLocked()
        verifier.delete()
        downloader.forget()
        _status.value = PronStatus.NeedDownload
    }

    /** Frame log-probabilities per phone class for a recording, or null when the model is not loaded. */
    suspend fun logProbs(pcm: ShortArray): Array<FloatArray>? = slot.use { loaded ->
        withContext(Dispatchers.Default) {
            val s = loaded?.session ?: return@withContext null // never loaded, or a failed reload: the status says which
            val e = loaded.env
            val x = PcmRecorder.normalize(pcm)
            if (x.size < PcmRecorder.RATE / 5) return@withContext Array(0) { FloatArray(0) }
            OnnxTensor.createTensor(e, FloatBuffer.wrap(x), longArrayOf(1, x.size.toLong())).use { input ->
                s.run(mapOf("input_values" to input)).use { res ->
                    @Suppress("UNCHECKED_CAST")
                    val logits = (res[0].value as Array<Array<FloatArray>>)[0]
                    Gop.classLogProbs(logits, classes)
                }
            }
        }
    }

    /** Scores how [pcm] (16 kHz, already trimmed) pronounces [text], phone by phone. */
    suspend fun analyze(pcm: ShortArray, text: String): SentenceResult? {
        val lp = logProbs(pcm) ?: return null
        return withContext(Dispatchers.Default) { score(lp, text, pcm.size / PcmRecorder.RATE.toFloat()) }
    }

    fun score(lp: Array<FloatArray>, text: String, seconds: Float): SentenceResult {
        val words = Lexicon.words(text)
        val known = words.map { w -> w to lexicon.lookup(w) }
        if (lp.isEmpty() || known.none { it.second.isNotEmpty() }) {
            return SentenceResult(words.map { WordResult(it, emptyList(), emptyList(), lexicon.contains(it)) }, 0, seconds)
        }
        // Pick, word by word, the dictionary pronunciation that best fits the audio ("the" as DH AH or DH IY).
        val chosen = known.map { it.second.firstOrNull().orEmpty() }.toMutableList()
        known.forEachIndexed { i, (_, variants) ->
            if (variants.size > 1) {
                chosen[i] = variants.maxBy { v ->
                    val seq = chosen.toMutableList().also { it[i] = v }.flatten().mapNotNull { classes.index[it] }.toIntArray()
                    Gop.pathScore(lp, seq, classes.blank)
                }
            }
        }
        val scored = Gop.score(lp, classes, words.zip(chosen))
        val verdicts = Judge.verdicts(scored)
        val byWord = words.indices.map { wi ->
            val idx = scored.indices.filter { scored[it].wordIndex == wi }
            WordResult(words[wi], idx.map { scored[it] }, idx.map { verdicts[it] }, chosen[wi].isNotEmpty())
        }
        return SentenceResult(byWord, Judge.wordScore(byWord.filter { it.known }.map { it.verdicts }), seconds)
    }

    /**
     * Minimal pair: did the learner say [target] or [other] ("think" or "sink")? Compares the best
     * alignment score of both phone sequences on the same audio. Returns the margin per frame: positive
     * means closer to [target].
     */
    suspend fun comparePair(pcm: ShortArray, target: String, other: String): Float? {
        val lp = logProbs(pcm) ?: return null
        if (lp.isEmpty()) return null
        fun ids(w: String) = lexicon.lookup(w).firstOrNull().orEmpty().mapNotNull { classes.index[it] }.toIntArray()
        val a = Gop.pathScore(lp, ids(target), classes.blank)
        val b = Gop.pathScore(lp, ids(other), classes.blank)
        return (a - b) / lp.size
    }

    companion object {
        const val MODEL_FILE = "phoneme-en-v1.int8.onnx"
        /** Pinned to one commit of the Hugging Face repo, so the file cannot change under the hash below. */
        const val MODEL_URL = "https://huggingface.co/asingingbird/buddy-pronunciation-onnx/resolve/bbc37113ff91fdda6b2b1a79f44fbb78bdc4c588/en/v1/model.int8.onnx"
        const val MODEL_BYTES = 357_382_272L
        const val MODEL_SHA256 = "616794bd723a99e00ed9d1ce5360e7fad9bf66a539ff2d843d4a58c0e5125e70"

        fun sha256(f: File): String = ModelFile.sha256(f)
    }
}

package com.hoangnm27.englishdaily.pron

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import android.app.DownloadManager
import android.content.Context
import android.net.Uri
import androidx.core.net.toUri
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import java.nio.FloatBuffer
import java.security.MessageDigest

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
class PhonemeEngine(private val context: Context) {
    private val _status = MutableStateFlow<PronStatus>(PronStatus.NeedDownload)
    val status: StateFlow<PronStatus> = _status.asStateFlow()
    private var env: OrtEnvironment? = null
    private var session: OrtSession? = null
    private val lock = Mutex()

    val modelFile: File get() = File(context.getExternalFilesDir("models"), MODEL_FILE)

    /** Where a download writes before the check and the rename to [modelFile]. */
    val partFile: File get() = File(modelFile.parentFile, "$MODEL_FILE.part")

    val classes: Gop.Classes by lazy {
        val text = context.assets.open("pron/phoneme-vocab.json").bufferedReader().use { it.readText() }
        Gop.Classes(Json.parseToJsonElement(text).jsonObject.mapValues { it.value.jsonPrimitive.int })
    }

    val lexicon: Lexicon by lazy { context.assets.open("pron/cmudict.txt").bufferedReader().use { Lexicon.parse(it.lineSequence()) } }

    fun isReady() = _status.value is PronStatus.Ready

    suspend fun refresh() {
        val s = _status.value
        if (s is PronStatus.Ready || s is PronStatus.Downloading || s is PronStatus.Loading || s is PronStatus.Verifying) return
        if (modelFile.exists() && modelFile.length() == MODEL_BYTES) load() else _status.value = PronStatus.NeedDownload
    }

    private suspend fun load() = withContext(Dispatchers.Default) {
        _status.value = PronStatus.Loading
        try {
            val e = OrtEnvironment.getEnvironment()
            // Belt and braces next to the manifest removal of TelemetryInitializer: no usage events.
            runCatching { e.setTelemetry(false) }
            val opts = OrtSession.SessionOptions().apply { setIntraOpNumThreads(4) }
            session?.close()
            session = e.createSession(modelFile.absolutePath, opts)
            env = e
            lexicon.size // parse the dictionary now, not on the first scored sentence
            _status.value = PronStatus.Ready
        } catch (t: Throwable) {
            Log.e("PhonemeEngine", "load failed", t)
            _status.value = PronStatus.Failed("Không nạp được model chấm âm: ${t.message}")
        }
    }

    /** One-time download through the system DownloadManager, then a SHA-256 check, then load. */
    suspend fun download() {
        val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
        modelFile.parentFile?.mkdirs()
        val tmp = partFile
        tmp.delete()
        val req = DownloadManager.Request(MODEL_URL.toUri())
            .setTitle("BiKid's English - pronunciation model")
            .setDescription("Phoneme scoring model (357 MB)")
            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE)
            .setDestinationUri(Uri.fromFile(tmp))
            .setAllowedOverMetered(true)
        val id = dm.enqueue(req)
        _status.value = PronStatus.Downloading(0)
        while (true) {
            delay(1000)
            val c = dm.query(DownloadManager.Query().setFilterById(id)) ?: break
            c.use {
                if (!it.moveToFirst()) { _status.value = PronStatus.Failed("Tải model bị huỷ"); return }
                val st = it.getInt(it.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS))
                val done = it.getLong(it.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR))
                when (st) {
                    DownloadManager.STATUS_SUCCESSFUL -> {
                        _status.value = PronStatus.Verifying
                        if (withContext(Dispatchers.IO) { sha256(tmp) } != MODEL_SHA256) {
                            tmp.delete()
                            _status.value = PronStatus.Failed("File tải về bị hỏng, hãy tải lại")
                            return
                        }
                        tmp.renameTo(modelFile)
                        load()
                        return
                    }
                    DownloadManager.STATUS_FAILED -> { _status.value = PronStatus.Failed("Tải model thất bại, kiểm tra mạng rồi thử lại"); return }
                    else -> _status.value = PronStatus.Downloading(((done * 100) / MODEL_BYTES).toInt().coerceIn(0, 99))
                }
            }
        }
    }

    suspend fun deleteModel() = lock.withLock {
        session?.close(); session = null
        modelFile.delete()
        _status.value = PronStatus.NeedDownload
    }

    /** Frame log-probabilities per phone class for a recording, or null when the model is not loaded. */
    suspend fun logProbs(pcm: ShortArray): Array<FloatArray>? = lock.withLock {
        withContext(Dispatchers.Default) {
            val s = session ?: return@withContext null
            val e = env ?: return@withContext null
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
        const val MODEL_URL = "https://huggingface.co/asingingbird/buddy-pronunciation-onnx/resolve/main/en/v1/model.int8.onnx"
        const val MODEL_BYTES = 357_382_272L
        const val MODEL_SHA256 = "616794bd723a99e00ed9d1ce5360e7fad9bf66a539ff2d843d4a58c0e5125e70"

        fun sha256(f: File): String {
            val md = MessageDigest.getInstance("SHA-256")
            f.inputStream().use { inp ->
                val buf = ByteArray(1 shl 20)
                while (true) { val n = inp.read(buf); if (n < 0) break; md.update(buf, 0, n) }
            }
            return md.digest().joinToString("") { "%02x".format(it) }
        }
    }
}

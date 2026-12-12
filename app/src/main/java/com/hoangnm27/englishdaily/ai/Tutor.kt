package com.hoangnm27.englishdaily.ai

import android.app.DownloadManager
import android.content.Context
import android.net.Uri
import android.util.Log
import com.google.mediapipe.tasks.genai.llminference.LlmInference
import com.google.mlkit.genai.common.FeatureStatus
import com.google.mlkit.genai.prompt.Generation
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File

/** Where the on-device AI comes from. */
enum class AiSource { NONE, GEMINI_NANO, LOCAL_MODEL }

sealed interface AiStatus {
    data object Checking : AiStatus
    data object NeedDownload : AiStatus
    data class Downloading(val percent: Int) : AiStatus
    data object Loading : AiStatus
    data class Ready(val source: AiSource) : AiStatus
    data class Failed(val message: String) : AiStatus
}

/**
 * On-device AI tutor. Order of preference:
 * 1. Gemini Nano through ML Kit GenAI, if the phone exposes it to apps (checked at runtime);
 * 2. an open model (Qwen2.5 1.5B Instruct, Apache-2.0) run offline by MediaPipe LLM Inference.
 *    It is downloaded once (about 1.6 GB) into the app's own storage.
 * Nothing leaves the phone once the model is on it.
 */
class Tutor(private val context: Context) {
    private val _status = MutableStateFlow<AiStatus>(AiStatus.Checking)
    val status: StateFlow<AiStatus> = _status.asStateFlow()
    private var llm: LlmInference? = null
    private var source = AiSource.NONE
    private val lock = Mutex()
    var backend: String = "CPU"

    val modelFile: File get() = File(context.getExternalFilesDir("models"), MODEL_FILE)

    suspend fun refresh() {
        if (_status.value is AiStatus.Ready || _status.value is AiStatus.Downloading || _status.value is AiStatus.Loading) return
        _status.value = AiStatus.Checking
        if (nanoAvailable()) {
            source = AiSource.GEMINI_NANO
            _status.value = AiStatus.Ready(AiSource.GEMINI_NANO)
            return
        }
        if (modelFile.exists() && modelFile.length() > MIN_MODEL_BYTES) load() else _status.value = AiStatus.NeedDownload
    }

    private suspend fun nanoAvailable(): Boolean = runCatching {
        Generation.getClient().checkStatus() == FeatureStatus.AVAILABLE
    }.getOrElse { false }

    private suspend fun load() = withContext(Dispatchers.Default) {
        _status.value = AiStatus.Loading
        try {
            llm?.close()
            val be = if (backend == "GPU") LlmInference.Backend.GPU else LlmInference.Backend.CPU
            llm = LlmInference.createFromOptions(
                context,
                LlmInference.LlmInferenceOptions.builder()
                    .setModelPath(modelFile.absolutePath)
                    .setMaxTokens(1280)
                    .setPreferredBackend(be)
                    .build(),
            )
            source = AiSource.LOCAL_MODEL
            _status.value = AiStatus.Ready(AiSource.LOCAL_MODEL)
        } catch (e: Throwable) {
            Log.e("Tutor", "load failed", e)
            _status.value = AiStatus.Failed("Không nạp được model: ${e.message}")
        }
    }

    suspend fun reload() {
        _status.value = AiStatus.Checking
        if (modelFile.exists()) load() else refresh()
    }

    /** Starts the one-time model download with the system DownloadManager and follows its progress. */
    suspend fun download() {
        val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
        modelFile.parentFile?.mkdirs()
        val tmp = File(modelFile.parentFile, "$MODEL_FILE.part")
        tmp.delete()
        val req = DownloadManager.Request(Uri.parse(MODEL_URL))
            .setTitle("BiKid's English - AI tutor model")
            .setDescription("Qwen2.5 1.5B Instruct (1.6 GB)")
            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE)
            .setDestinationUri(Uri.fromFile(tmp))
            .setAllowedOverMetered(true)
        val id = dm.enqueue(req)
        _status.value = AiStatus.Downloading(0)
        while (true) {
            delay(1000)
            val c = dm.query(DownloadManager.Query().setFilterById(id)) ?: break
            c.use {
                if (!it.moveToFirst()) { _status.value = AiStatus.Failed("Tải model bị huỷ"); return }
                val st = it.getInt(it.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS))
                val done = it.getLong(it.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR))
                val total = it.getLong(it.getColumnIndexOrThrow(DownloadManager.COLUMN_TOTAL_SIZE_BYTES)).takeIf { t -> t > 0 } ?: MODEL_BYTES
                when (st) {
                    DownloadManager.STATUS_SUCCESSFUL -> {
                        tmp.renameTo(modelFile)
                        load()
                        return
                    }
                    DownloadManager.STATUS_FAILED -> { _status.value = AiStatus.Failed("Tải model thất bại, kiểm tra mạng rồi thử lại"); return }
                    else -> _status.value = AiStatus.Downloading(((done * 100) / total).toInt())
                }
            }
        }
    }

    suspend fun deleteModel() {
        llm?.close(); llm = null
        modelFile.delete()
        _status.value = AiStatus.NeedDownload
    }

    fun isReady() = _status.value is AiStatus.Ready

    /** One completion. history is the recent conversation; the last item is the learner's message. */
    suspend fun complete(system: String, history: List<ChatMsg>): String = lock.withLock {
        withContext(Dispatchers.Default) {
            when (source) {
                AiSource.GEMINI_NANO -> {
                    val prompt = buildString {
                        append(system).append("\n\n")
                        history.takeLast(8).forEach { append(if (it.fromUser) "Learner: " else "Tutor: ").append(it.text).append("\n") }
                        append("Tutor:")
                    }
                    Generation.getClient().generateContent(prompt).candidates.firstOrNull()?.text?.trim().orEmpty()
                }
                AiSource.LOCAL_MODEL -> {
                    val engine = llm ?: return@withContext ""
                    val prompt = buildString {
                        append("<|im_start|>system\n").append(system).append("<|im_end|>\n")
                        history.takeLast(6).forEach {
                            append(if (it.fromUser) "<|im_start|>user\n" else "<|im_start|>assistant\n")
                            append((it.raw ?: it.text).take(400)).append("<|im_end|>\n")
                        }
                        append("<|im_start|>assistant\n")
                    }
                    engine.generateResponse(prompt).replace("<|im_end|>", "").trim()
                }
                AiSource.NONE -> ""
            }
        }
    }

    /**
     * Conversation turn: the model answers in two lines, "Better: ..." (a corrected version of the
     * learner's sentence, or OK) and "Reply: ..." (a short answer that ends with a question).
     */
    suspend fun chat(topic: String, level: String, history: List<ChatMsg>, persona: String? = null, jobs: String? = null): ChatMsg {
        if (persona != null) return personaTurn(level, history, persona)
        val who = "You are a friendly English speaking partner for a Vietnamese learner at CEFR level $level.\nTopic: $topic." +
            (jobs?.let { "\nThe learner works in: $it. Use examples from that work when they fit the topic." } ?: "")
        val system = who + "\n" + """
            First check the learner's last message for mistakes: verb tense (yesterday -> past tense), he/she + -s,
            plurals, articles (a/an/the), word order, missing words. If there is any mistake, rewrite it correctly.
            Always answer in exactly two lines:
            Better: <the corrected sentence, or OK only if there is no mistake at all>
            Reply: <1-2 short simple sentences (under 25 words) that react to what they said and end with one easy question>

            Example 1
            Learner: Yesterday I go to the market with my mother.
            Better: Yesterday I went to the market with my mother.
            Reply: That sounds nice! What did you buy there?

            Example 2
            Learner: She work in a bank.
            Better: She works in a bank.
            Reply: Cool! Does she like her job?

            Example 3
            Learner: I like coffee very much.
            Better: OK
            Reply: Me too! How many cups do you drink a day?
        """.trimIndent()
        val raw = complete(system, history)
        return parseTurn(raw).copy(raw = raw)
    }

    /**
     * Persona chat in two short calls. Measured on the 1.5B model (2026-12-08): one prompt that both corrects
     * and plays a persona either wrote its own reply into "Better:" or dropped the persona. Split, each call
     * has one job: first correct the learner's last sentence, then answer in character.
     */
    private suspend fun personaTurn(level: String, history: List<ChatMsg>, persona: String): ChatMsg {
        val last = history.lastOrNull { it.fromUser } ?: return ChatMsg(false, "Hi!")
        val fix = """
            You correct one sentence written by a Vietnamese learner of English (CEFR $level).
            Check: verb tense, subject-verb agreement (we have, he has, she doesn't), -s endings, plurals,
            articles, word order and missing words. Keep the meaning.
            Answer with one line only: Better: <the corrected sentence, or OK if it is already correct>

            Learner: I am test the payment page today.
            Better: I am testing the payment page today.

            Learner: We has a demo on Friday.
            Better: We have a demo on Friday.

            Learner: He don't agree with the new design.
            Better: He doesn't agree with the new design.

            Learner: Yesterday I find three bug.
            Better: Yesterday I found three bugs.

            Learner: Can you send me the logs?
            Better: OK
        """.trimIndent()
        val better = parseTurn(complete(fix, listOf(last))).better?.let(::englishOnly)
            ?.takeIf { it.isNotBlank() && !sameSentence(it, last.text) }
        val talk = persona + "\nThe person you are chatting with is a Vietnamese QA tester (English level $level). " +
            "Answer only as yourself, in 1-2 short simple sentences, and end with one question. Do not correct their English."
        val reply = complete(talk, history).lines().map { englishOnly(it) }.firstOrNull { it.isNotBlank() }
            ?.removePrefix("Reply:")?.trim().orEmpty().ifBlank { "Okay. What else?" }
        return ChatMsg(false, reply, better)
    }

    /** Short feedback on one spoken answer, used by role-play and stories. */
    suspend fun feedback(question: String, answer: String, sample: String, level: String): String {
        val system = """
            You are an English teacher for a Vietnamese learner (CEFR $level). Be brief and kind.
            Reply in at most 3 short lines:
            1) Better: a corrected, natural version of the learner's answer.
            2) Why: one short reason, in Vietnamese.
            3) Tip: one more natural way to say it.
        """.trimIndent()
        val user = "Question: $question\nLearner answered: $answer\nA model answer: $sample"
        return complete(system, listOf(ChatMsg(true, user)))
    }

    /** Comments on a work email the learner wrote for [situation]. Short lines, explanations in Vietnamese. */
    suspend fun emailFeedback(situation: String, email: String, level: String): String {
        val system = """
            You are an English teacher for a Vietnamese office worker (CEFR $level). Be brief and kind.
            The learner wrote a work email. Reply in at most 5 short lines:
            1) Better: rewrite up to 2 sentences that have mistakes, or OK.
            2) Tone: is it polite and clear? One short line in Vietnamese.
            3) Missing: important information the reader needs that is missing, in Vietnamese, or none.
            4) Tip: one useful phrase for this email.
        """.trimIndent()
        val user = "Situation: $situation\nLearner's email:\n$email"
        return complete(system, listOf(ChatMsg(true, user)))
    }

    companion object {
        const val MODEL_FILE = "qwen2.5-1.5b-instruct-q8.task"
        const val MODEL_URL = "https://huggingface.co/litert-community/Qwen2.5-1.5B-Instruct/resolve/main/Qwen2.5-1.5B-Instruct_multi-prefill-seq_q8_ekv1280.task"
        const val MODEL_BYTES = 1_597_913_616L
        const val MIN_MODEL_BYTES = 1_500_000_000L

        fun englishOnly(text: String): String = TutorText.englishOnly(text)
        fun sameSentence(a: String, b: String): Boolean = TutorText.sameSentence(a, b)
        fun parseTurn(raw: String): ChatMsg = TutorText.parseTurn(raw)
    }
}

package com.hoangnm27.englishdaily.ai

import android.content.Context
import android.util.Log
import com.google.mediapipe.tasks.genai.llminference.LlmInference
import com.google.mlkit.genai.common.FeatureStatus
import com.google.mlkit.genai.prompt.Generation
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
import java.io.File


/**
 * On-device AI tutor. Order of preference:
 * 1. Gemini Nano through ML Kit GenAI, if the phone exposes it to apps (checked at runtime);
 * 2. an open model (Qwen2.5 1.5B Instruct, Apache-2.0) run offline by MediaPipe LLM Inference.
 *    It is downloaded once (about 1.6 GB) into the app's own storage.
 * Nothing leaves the phone once the model is on it.
 */
class Tutor(private val context: Context, device: DevicePrefs) : com.hoangnm27.englishdaily.ui.platform.AiPort {
    private val _status = MutableStateFlow<AiStatus>(AiStatus.Checking)
    override val status: StateFlow<AiStatus> = _status.asStateFlow()
    private var source = AiSource.NONE
    var backend: String = "CPU"

    /**
     * The loaded LLM behind the one lock that also serialises completions. Never call a public locking method of the
     * Tutor (refresh, reload, load, release, deleteModel, complete) from inside that lock: the lock is not reentrant,
     * so inside it only [LockedModel.loadLocked] and [LockedModel.releaseLocked] are used (see [refreshLocked]).
     */
    private val slot = LockedModel<LlmInference>(
        create = {
            val be = if (backend == "GPU") LlmInference.Backend.GPU else LlmInference.Backend.CPU
            LlmInference.createFromOptions(
                context,
                LlmInference.LlmInferenceOptions.builder()
                    .setModelPath(modelFile.absolutePath)
                    .setMaxTokens(1280)
                    .setPreferredBackend(be)
                    .build(),
            )
        },
        close = { runCatching { it.close() } },
        onLoading = { _status.value = AiStatus.Loading },
        onReady = { source = AiSource.LOCAL_MODEL; _status.value = AiStatus.Ready(AiSource.LOCAL_MODEL) },
        onFailed = { e ->
            Log.e("Tutor", "load failed", e)
            _status.value = AiStatus.Failed("Không nạp được model: ${e.message}")
        },
    )

    val modelFile: File get() = File(context.getExternalFilesDir("models"), MODEL_FILE)

    /** Where a download writes before it is renamed to [modelFile]. */
    val partFile: File get() = File(modelFile.parentFile, "$MODEL_FILE.part")

    private val verifier = ModelVerifier(modelFile, MODEL_BYTES, MODEL_SHA256)
    private val downloader = ModelDownloader(
        context, device, "tutor", verifier, partFile, MODEL_URL,
        "BiKid's English - AI tutor model", "Qwen2.5 1.5B Instruct (1.6 GB)", MODEL_BYTES,
    )

    override suspend fun refresh() {
        val s = _status.value
        if (s is AiStatus.Ready || s is AiStatus.Downloading || s is AiStatus.Loading || s is AiStatus.Verifying) return
        slot.withLock { refreshLocked() }
    }

    /** The body of [refresh] and [reload]; the caller holds the lock. */
    private suspend fun refreshLocked() {
        _status.value = AiStatus.Checking
        if (nanoAvailable()) {
            source = AiSource.GEMINI_NANO
            _status.value = AiStatus.Ready(AiSource.GEMINI_NANO)
            return
        }
        when {
            ModelFile.isReady(modelFile) -> slot.loadLocked()
            verifier.hasUnverifiedCandidate() -> if (verifyExisting()) slot.loadLocked()
            else -> _status.value = AiStatus.NeedDownload
        }
    }

    /** Hashes a model file that has no marker yet (once; see [ModelVerifier]). False means it was wrong and is deleted. */
    private suspend fun verifyExisting(): Boolean {
        val prior = _status.value
        _status.value = AiStatus.Verifying
        // A screen that started this and left must not leave the status on Verifying, which blocks every later refresh.
        val ok = try { verifier.ensureVerified() } catch (e: CancellationException) { _status.value = prior; throw e }
        if (!ok) _status.value = AiStatus.NeedDownload
        return ok
    }

    /**
     * Start-up job for an install from before the marker existed: a correctly sized file without a marker is hashed
     * and marked, or deleted when it does not match (the status then reads NeedDownload and the learner sees "Tải").
     * Nothing is loaded here.
     */
    suspend fun migrateLegacy() {
        val s = _status.value
        if (s is AiStatus.Ready || s is AiStatus.Downloading || s is AiStatus.Loading || s is AiStatus.Verifying) return
        if (!verifier.hasUnverifiedCandidate()) return
        if (verifyExisting()) _status.compareAndSet(AiStatus.Verifying, s)
    }

    internal suspend fun nanoAvailable(): Boolean = try {
        Generation.getClient().checkStatus() == FeatureStatus.AVAILABLE
    } catch (e: CancellationException) {
        throw e // a cancelled check is not "not available"
    } catch (e: Throwable) {
        false
    }

    /** Loads the model from its file (takes the lock). */
    suspend fun load() { slot.load() }

    suspend fun reload() = slot.withLock {
        _status.value = AiStatus.Checking
        if (ModelFile.isReady(modelFile)) slot.loadLocked() else refreshLocked()
    }

    /**
     * Frees the model's memory; the next completion loads it again under the same lock and shows Loading meanwhile.
     * Called from the application's onTrimMemory, in the app scope: a running completion holds the lock for seconds.
     */
    suspend fun release() = slot.release()

    /**
     * Starts the one-time model download with the system DownloadManager and follows its progress. One job per model:
     * called while a download or a check is running it returns at once; after a restart it follows the job that is
     * still running (see [ModelDownloader]).
     */
    suspend fun download() {
        val cur = _status.value
        if (cur is AiStatus.Downloading || cur is AiStatus.Verifying) return
        if (!_status.compareAndSet(cur, AiStatus.Downloading(0))) return
        val result = downloader.run(
            onProgress = { _status.value = AiStatus.Downloading(it) },
            onVerifying = { _status.value = AiStatus.Verifying },
        )
        when (result) {
            ModelDownloader.Result.Verified -> slot.load()
            is ModelDownloader.Result.Failed -> _status.value = AiStatus.Failed(result.message)
        }
    }

    suspend fun deleteModel() = slot.withLock {
        slot.releaseLocked()
        slot.forgetLocked()
        verifier.delete()
        downloader.forget()
        _status.value = AiStatus.NeedDownload
    }

    fun isReady() = _status.value is AiStatus.Ready

    /** One completion. history is the recent conversation; the last item is the learner's message. */
    suspend fun complete(system: String, history: List<ChatMsg>): String = slot.use { llm ->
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
                    val engine = llm ?: return@withContext "" // a failed reload: the status now says Failed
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
    override suspend fun feedback(question: String, answer: String, sample: String, level: String): String {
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
    override suspend fun emailFeedback(situation: String, email: String, level: String): String {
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
        /** Pinned to one commit of the Hugging Face repo, so the file cannot change under the hash below. */
        const val MODEL_URL = "https://huggingface.co/litert-community/Qwen2.5-1.5B-Instruct/resolve/60257f9f1d00ca1f24cc5ce3b829b4139be1ca2b/Qwen2.5-1.5B-Instruct_multi-prefill-seq_q8_ekv1280.task"
        const val MODEL_BYTES = 1_597_913_616L
        const val MODEL_SHA256 = "8d867a7c93a6acf2892f08e0174e2f6f351ad256b7e3cfb6d6cd9c89794b42e0"
        const val MIN_MODEL_BYTES = 1_500_000_000L

        fun englishOnly(text: String): String = TutorText.englishOnly(text)
        fun sameSentence(a: String, b: String): Boolean = TutorText.sameSentence(a, b)
        fun parseTurn(raw: String): ChatMsg = TutorText.parseTurn(raw)
    }
}

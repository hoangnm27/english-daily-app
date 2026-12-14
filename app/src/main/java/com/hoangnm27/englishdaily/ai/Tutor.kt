package com.hoangnm27.englishdaily.ai

import android.content.Context
import android.util.Log
import com.google.mediapipe.tasks.genai.llminference.LlmInference
import com.google.mlkit.genai.common.FeatureStatus
import com.google.mlkit.genai.prompt.Generation
import com.hoangnm27.englishdaily.core.JavaFileModelFiles
import com.hoangnm27.englishdaily.core.Kind
import com.hoangnm27.englishdaily.core.LockedModel
import com.hoangnm27.englishdaily.core.ModelController
import com.hoangnm27.englishdaily.core.ModelPins
import com.hoangnm27.englishdaily.core.ModelDownloader
import com.hoangnm27.englishdaily.core.StatusOps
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

    private val verifier = ModelVerifier(JavaFileModelFiles, modelFile.absolutePath, MODEL_BYTES, MODEL_SHA256)
    private val downloader = ModelDownloader(
        context, device, "tutor", verifier, partFile, MODEL_URL,
        "BiKid's English - AI tutor model", "Qwen2.5 1.5B Instruct (1.6 GB)", MODEL_BYTES,
    )

    private val ctl = ModelController(
        object : StatusOps<AiStatus> {
            override fun current(): AiStatus = _status.value
            override fun set(s: AiStatus) { _status.value = s }
            override fun cas(expect: AiStatus, update: AiStatus) = _status.compareAndSet(expect, update)
            override fun kind(s: AiStatus) = when (s) {
                AiStatus.Checking -> Kind.Checking
                AiStatus.NeedDownload -> Kind.NeedDownload
                is AiStatus.Downloading -> Kind.Downloading
                AiStatus.Verifying -> Kind.Verifying
                AiStatus.Loading -> Kind.Loading
                is AiStatus.Ready -> Kind.Ready
                is AiStatus.Failed -> Kind.Failed
                is AiStatus.Unavailable -> Kind.Failed // never set on Android
            }
            override val checking get() = AiStatus.Checking
            override val needDownload get() = AiStatus.NeedDownload
            override val verifying get() = AiStatus.Verifying
            override fun downloading(percent: Int) = AiStatus.Downloading(percent)
            override fun failed(message: String) = AiStatus.Failed(message)
        },
        verifier, slot, downloader,
    )

    /** Gemini Nano settles the status by itself when the system has it; true = done. */
    private suspend fun nanoHandled(): Boolean {
        if (!nanoAvailable()) return false
        source = AiSource.GEMINI_NANO
        _status.value = AiStatus.Ready(AiSource.GEMINI_NANO)
        return true
    }

    override suspend fun refresh() = ctl.refresh(::nanoHandled)

    /**
     * Start-up job for an install from before the marker existed (see [ModelController.migrateLegacy]). Nothing is
     * loaded here unless a screen asked for a refresh while the file was being checked.
     */
    suspend fun migrateLegacy() = ctl.migrateLegacy()

    internal suspend fun nanoAvailable(): Boolean = try {
        Generation.getClient().checkStatus() == FeatureStatus.AVAILABLE
    } catch (e: CancellationException) {
        throw e // a cancelled check is not "not available"
    } catch (e: Throwable) {
        false
    }

    /** Loads the model from its file (takes the lock). */
    suspend fun load() { slot.load() }

    override suspend fun reload() { ctl.reload(::nanoHandled) }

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
    override suspend fun download() = ctl.download()

    /** Deletes the model, and a download in progress; waits for a running completion or check first. */
    override suspend fun deleteModel() = ctl.deleteModel()

    fun isReady() = _status.value is AiStatus.Ready

    override fun modelPresent(): Boolean = modelFile.exists()

    /** One completion. history is the recent conversation; the last item is the learner's message. */
    suspend fun complete(system: String, history: List<ChatMsg>): String = slot.use { llm ->
        withContext(Dispatchers.Default) {
            when (source) {
                AiSource.GEMINI_NANO -> {
                    val prompt = buildString {
                        append(system).append("\n\n")
                        TutorCore.turns(history, maxTurns = 8).forEach { append(if (it.fromUser) "Learner: " else "Tutor: ").append(it.text).append("\n") }
                        append("Tutor:")
                    }
                    Generation.getClient().generateContent(prompt).candidates.firstOrNull()?.text?.trim().orEmpty()
                }
                AiSource.LOCAL_MODEL -> {
                    val engine = llm ?: return@withContext "" // a failed reload: the status now says Failed
                    val prompt = buildString {
                        append("<|im_start|>system\n").append(system).append("<|im_end|>\n")
                        TutorCore.turns(history, maxTurns = 6, maxChars = 400, preferRaw = true).forEach {
                            append(if (it.fromUser) "<|im_start|>user\n" else "<|im_start|>assistant\n")
                            append(it.text).append("<|im_end|>\n")
                        }
                        append("<|im_start|>assistant\n")
                    }
                    engine.generateResponse(prompt).replace("<|im_end|>", "").trim()
                }
                AiSource.NONE, AiSource.SYSTEM_MODEL -> "" // SYSTEM_MODEL is iOS only
            }
        }
    }

    /**
     * Conversation turn: the model answers in two lines, "Better: ..." (a corrected version of the
     * learner's sentence, or OK) and "Reply: ..." (a short answer that ends with a question).
     */
    override suspend fun chat(topic: String, level: String, history: List<ChatMsg>, persona: String?, jobs: String?, onPartial: (String) -> Unit, onCorrection: (String, String?) -> Unit): ChatMsg {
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
        const val MODEL_FILE = ModelPins.TutorTask.FILE
        /** Pinned to one commit of the Hugging Face repo, so the file cannot change under the hash below. */
        const val MODEL_URL = ModelPins.TutorTask.URL
        const val MODEL_BYTES = ModelPins.TutorTask.BYTES
        const val MODEL_SHA256 = ModelPins.TutorTask.SHA256
        const val MIN_MODEL_BYTES = 1_500_000_000L

        fun englishOnly(text: String): String = TutorText.englishOnly(text)
        fun sameSentence(a: String, b: String): Boolean = TutorText.sameSentence(a, b)
        fun parseTurn(raw: String): ChatMsg = TutorText.parseTurn(raw)
    }
}

package com.hoangnm27.englishdaily.core

import com.hoangnm27.englishdaily.EnglishDailyApp
import com.hoangnm27.englishdaily.ai.Tutor
import com.hoangnm27.englishdaily.ai.AiStatus
import com.hoangnm27.englishdaily.pron.PhonemeEngine
import com.hoangnm27.englishdaily.pron.PronStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** What a model's live status says, reduced to what the Practice badge needs. */
enum class ModelPhase { Idle, Downloading, Verifying, Loading, Checking, Ready }

/**
 * The badge under a Practice tile that needs a downloaded model.
 * - "Đang tải" only while the live status is Downloading or Verifying (the SHA-256 check runs with the part file
 *   still there); Loading and Checking fall through to the file rule.
 * - "Sẵn sàng" when the status is Ready, the model file passes its size rule (at least [minBytes] bytes, or exactly
 *   [minBytes] when [exact]), or the system's own model is there ([nano]).
 * - "Tải dở - mở để tải lại" when a part file exists without a live download: a new download starts from zero.
 * - Otherwise "Cần tải [size]".
 */
fun badgeFor(
    phase: ModelPhase,
    fileLen: Long,
    partLen: Long,
    minBytes: Long,
    nano: Boolean,
    exact: Boolean = false,
    size: String = "",
): String = when {
    phase == ModelPhase.Downloading || phase == ModelPhase.Verifying -> "Đang tải"
    phase == ModelPhase.Ready || nano || (if (exact) fileLen == minBytes else fileLen > minBytes) -> "Sẵn sàng"
    partLen > 0 -> "Tải dở - mở để tải lại"
    else -> "Cần tải $size"
}

/** The tutor's status as a phase. A failure or a missing model is Idle: the files decide. */
fun phaseOf(s: AiStatus): ModelPhase = when (s) {
    is AiStatus.Downloading -> ModelPhase.Downloading
    is AiStatus.Verifying -> ModelPhase.Verifying
    is AiStatus.Loading -> ModelPhase.Loading
    is AiStatus.Checking -> ModelPhase.Checking
    is AiStatus.Ready -> ModelPhase.Ready
    else -> ModelPhase.Idle
}

fun phaseOf(s: PronStatus): ModelPhase = when (s) {
    is PronStatus.Downloading -> ModelPhase.Downloading
    is PronStatus.Verifying -> ModelPhase.Verifying
    is PronStatus.Loading -> ModelPhase.Loading
    is PronStatus.Ready -> ModelPhase.Ready
    else -> ModelPhase.Idle
}

/**
 * What was last learned about Gemini Nano. A true answer holds for the process; a false one is reused for [ttlMs]
 * (the system can finish its own download while the app runs, but asking on every poll floods the ML Kit log).
 * Pure: the caller passes the clock reading.
 */
class NanoCache(private val ttlMs: Long = 60_000L) {
    private var seen = false
    private var falseAt: Long? = null

    /** The remembered answer at [now], or null when the system must be asked again. */
    fun cached(now: Long): Boolean? = when {
        seen -> true
        falseAt?.let { now - it < ttlMs } == true -> false
        else -> null
    }

    fun store(available: Boolean, now: Long) {
        if (available) seen = true else falseAt = now
    }
}

private val nano = NanoCache()

/**
 * The badge for the Practice tile at [route], or null for a tile without a model. Reads the live status and two
 * file sizes only, off the main thread; it never starts a check of the model files or loads a model.
 */
suspend fun modelBadge(app: EnglishDailyApp, route: String): String? = withContext(Dispatchers.IO) {
    when (route) {
        "tutor" -> {
            val t = app.shared.tutor
            val phase = phaseOf(t.status.value)
            val now = android.os.SystemClock.elapsedRealtime()
            // A live download decides the badge by itself; otherwise a false answer is reused for a minute.
            val available = nano.cached(now) ?: if (phase == ModelPhase.Downloading) false else t.nanoAvailable().also { nano.store(it, now) }
            badgeFor(phase, t.modelFile.length(), t.partFile.length(), Tutor.MIN_MODEL_BYTES, available, size = "1.6 GB")
        }
        "pronlab" -> {
            val p = app.shared.pron
            badgeFor(phaseOf(p.status.value), p.modelFile.length(), p.partFile.length(), PhonemeEngine.MODEL_BYTES, false, exact = true, size = "357 MB")
        }
        else -> null
    }
}

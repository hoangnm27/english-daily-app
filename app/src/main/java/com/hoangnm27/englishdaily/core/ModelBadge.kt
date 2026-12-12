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

/** Whether Gemini Nano was seen available in this process. A false answer is asked again: the system can finish its own download meanwhile. */
@Volatile private var nanoSeen = false

/**
 * The badge for the Practice tile at [route], or null for a tile without a model. Reads the live status and two
 * file sizes only, off the main thread; it never starts a check of the model files or loads a model.
 */
suspend fun modelBadge(app: EnglishDailyApp, route: String): String? = withContext(Dispatchers.IO) {
    when (route) {
        "tutor" -> {
            val t = app.shared.tutor
            val phase = phaseOf(t.status.value)
            // A live download decides the badge by itself, so the polling during one never asks the system.
            if (!nanoSeen && phase != ModelPhase.Downloading) nanoSeen = t.nanoAvailable()
            badgeFor(phase, t.modelFile.length(), t.partFile.length(), Tutor.MIN_MODEL_BYTES, nanoSeen, size = "1.6 GB")
        }
        "pronlab" -> {
            val p = app.shared.pron
            badgeFor(phaseOf(p.status.value), p.modelFile.length(), p.partFile.length(), PhonemeEngine.MODEL_BYTES, false, exact = true, size = "357 MB")
        }
        else -> null
    }
}

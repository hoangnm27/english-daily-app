package com.hoangnm27.englishdaily.core

import android.content.Context
import android.content.Intent
import android.os.Build
import android.speech.ModelDownloadListener
import android.speech.RecognitionSupport
import android.speech.RecognitionSupportCallback
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

// The offline English speech pack and the recognizer extras (docs/plans/v3.15.0-adaptive-layout.md, "Android
// speech: single words"). The pure functions here are what the unit tests check.

/**
 * Every extra the listener puts on its recognizer intent, except the calling package (added by the caller).
 * Values are Boolean, Int, String or ArrayList<String>. The silence length must be an Int: the recognition
 * service reads it with getInt and ignored the Long the app used to pass.
 */
@android.annotation.SuppressLint("InlinedApi") // EXTRA_BIASING_STRINGS is only added on API 33+ (sdk check), and is a compile-time constant.
internal fun recognizerExtras(onDevice: Boolean, expected: String?, sdk: Int): Map<String, Any> = buildMap {
    put(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
    put(RecognizerIntent.EXTRA_LANGUAGE, "en-US")
    put(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
    put(RecognizerIntent.EXTRA_MAX_RESULTS, 5)
    if (onDevice) put(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
    put(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, SILENCE_MS)
    if (sdk >= 33 && !expected.isNullOrBlank()) put(RecognizerIntent.EXTRA_BIASING_STRINGS, arrayListOf(expected))
}

internal const val SILENCE_MS = 1500

/** Copies [extras] onto this intent with the putExtra overload each value needs. */
internal fun Intent.putAll(extras: Map<String, Any>): Intent = apply {
    extras.forEach { (k, v) ->
        @Suppress("UNCHECKED_CAST")
        when (v) {
            is Boolean -> putExtra(k, v)
            is Int -> putExtra(k, v)
            is String -> putExtra(k, v)
            is ArrayList<*> -> putStringArrayListExtra(k, v as ArrayList<String>)
            else -> error("Unsupported extra type for $k: ${v::class}")
        }
    }
}

/** How a recognition attempt ended, as far as the short-word hint cares. */
enum class MissEnd { NoMatch, EmptyResults, SpeechTimeout, Other }

/**
 * True when a single word was heard but not understood by an online recognizer: the case the offline pack fixes.
 * Not when nothing was heard ([MissEnd.SpeechTimeout] or no speech start), not on the on-device recognizer, not for
 * a sentence or a free answer.
 */
fun shortWordMiss(expected: String?, onDevice: Boolean, endedWith: MissEnd, speechStarted: Boolean): Boolean {
    val word = expected?.trim().orEmpty()
    return word.isNotEmpty() && !word.contains(' ') && !onDevice && speechStarted &&
        (endedWith == MissEnd.NoMatch || endedWith == MissEnd.EmptyResults)
}

/** The offline English pack as Settings shows it. */
sealed interface PackState {
    data object Checking : PackState
    data object Installed : PackState
    data object Downloading : PackState
    data class Progress(val percent: Int) : PackState
    data object Scheduled : PackState
    data object Available : PackState
    data object Unsupported : PackState
    data object Unknown : PackState
    data object Failed : PackState
}

/** Maps the recognizer's language lists to a state. Matches "en-US" and "en_US" alike, case ignored. */
fun packState(installed: List<String>, pending: List<String>, supported: List<String>, locale: String = "en-US"): PackState {
    val want = norm(locale)
    fun List<String>.has() = any { norm(it) == want }
    return when {
        installed.has() -> PackState.Installed
        pending.has() -> PackState.Downloading
        supported.has() -> PackState.Available
        else -> PackState.Unsupported
    }
}

private fun norm(tag: String) = tag.trim().replace('_', '-').lowercase()

/** The Settings row text for a state. */
fun packText(s: PackState): String = when (s) {
    PackState.Checking -> "Đang kiểm tra..."
    PackState.Installed -> "Đã cài - nhận giọng offline"
    PackState.Downloading -> "Đang tải..."
    is PackState.Progress -> "Đang tải ${s.percent}%"
    PackState.Scheduled -> "Đã lên lịch tải (máy sẽ tải khi có Wi-Fi)"
    PackState.Available -> "Chưa có - bấm để tải (nên dùng Wi-Fi)"
    PackState.Unsupported -> "Máy không hỗ trợ"
    PackState.Unknown -> "Không kiểm tra được - bấm để thử lại"
    PackState.Failed -> "Tải lỗi - bấm để thử lại"
}

/** True where tapping the row does something. */
fun packTappable(s: PackState): Boolean = s == PackState.Available || s == PackState.Unknown || s == PackState.Failed

/** True on Android 13+ with an on-device recognizer: the app can check and download the pack. */
fun canDownloadSpeechPack(context: Context): Boolean =
    Build.VERSION.SDK_INT >= 33 && runCatching { SpeechRecognizer.isOnDeviceRecognitionAvailable(context) }.getOrDefault(false)

/**
 * Checks and downloads the offline English pack. One instance is owned by the Settings screen: it keeps one
 * on-device recognizer for the check and the download, so a download in progress keeps reporting while the
 * learner scrolls, and [destroy] releases it when Settings closes. Must be used on the main thread.
 */
class SpeechPack(private val context: Context) {
    private val _state = MutableStateFlow<PackState>(PackState.Checking)
    val state: StateFlow<PackState> = _state.asStateFlow()
    private var recognizer: SpeechRecognizer? = null
    private val main = android.os.Handler(android.os.Looper.getMainLooper())
    private var timeout: Runnable? = null
    private var downloading = false

    private fun intent() = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).putExtra(RecognizerIntent.EXTRA_LANGUAGE, "en-US")

    private fun recognizer(): SpeechRecognizer? {
        if (Build.VERSION.SDK_INT < 33 || !canDownloadSpeechPack(context)) return null
        return recognizer ?: runCatching { SpeechRecognizer.createOnDeviceSpeechRecognizer(context) }.getOrNull()?.also { recognizer = it }
    }

    /** Reads the pack's state again. A download this instance started keeps its own progress state. */
    fun check() {
        if (downloading) return
        if (Build.VERSION.SDK_INT < 33) { _state.value = PackState.Unsupported; return }
        val r = recognizer() ?: run { _state.value = PackState.Unsupported; return }
        timeout?.let { main.removeCallbacks(it) }
        val t = Runnable { if (_state.value == PackState.Checking) _state.value = PackState.Unknown }
        timeout = t
        if (_state.value !is PackState.Installed) _state.value = PackState.Checking
        main.postDelayed(t, 5_000)
        val ok = runCatching {
            r.checkRecognitionSupport(intent(), ContextCompat.getMainExecutor(context), object : RecognitionSupportCallback {
                override fun onSupportResult(s: RecognitionSupport) {
                    main.removeCallbacks(t)
                    if (downloading) return
                    _state.value = packState(s.installedOnDeviceLanguages, s.pendingOnDeviceLanguages, s.supportedOnDeviceLanguages)
                }
                override fun onError(error: Int) {
                    main.removeCallbacks(t)
                    if (!downloading) _state.value = PackState.Unknown
                }
            })
        }.isSuccess
        if (!ok) { main.removeCallbacks(t); _state.value = PackState.Unknown }
    }

    /** Asks the system to download the pack. Android 14+ reports progress; Android 13 shows "Đang tải..." until checked again. */
    fun download() {
        val r = recognizer() ?: run { _state.value = PackState.Unsupported; return }
        if (Build.VERSION.SDK_INT < 33) return
        val ok = runCatching {
            if (Build.VERSION.SDK_INT >= 34) {
                downloading = true
                _state.value = PackState.Downloading
                r.triggerModelDownload(intent(), ContextCompat.getMainExecutor(context), object : ModelDownloadListener {
                    override fun onProgress(completedPercent: Int) { _state.value = PackState.Progress(completedPercent.coerceIn(0, 100)) }
                    override fun onSuccess() { downloading = false; check() }
                    override fun onScheduled() { downloading = false; _state.value = PackState.Scheduled }
                    override fun onError(error: Int) { downloading = false; _state.value = PackState.Failed }
                })
            } else {
                r.triggerModelDownload(intent())
                _state.value = PackState.Downloading
            }
        }.isSuccess
        if (!ok) { downloading = false; _state.value = PackState.Failed }
    }

    fun destroy() {
        timeout?.let { main.removeCallbacks(it) }
        recognizer?.let { runCatching { it.destroy() } }
        recognizer = null
        downloading = false
    }
}

package com.hoangnm27.englishdaily.ios

import com.hoangnm27.englishdaily.core.ListenState
import com.hoangnm27.englishdaily.core.SpeechResult
import com.hoangnm27.englishdaily.ui.platform.Recorder
import com.hoangnm27.englishdaily.ui.platform.SpeechListener
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.get
import kotlinx.coroutines.Job
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import platform.AVFAudio.AVAudioApplication
import platform.AVFAudio.AVAudioApplicationRecordPermission
import platform.AVFAudio.AVAudioApplicationRecordPermissionDenied
import platform.AVFAudio.AVAudioApplicationRecordPermissionGranted
import platform.AVFAudio.AVAudioEngine
import platform.AVFAudio.AVAudioPCMBuffer
import platform.AVFAudio.AVAudioPlayer
import platform.AVFAudio.AVAudioPlayerDelegateProtocol
import platform.AVFAudio.AVAudioRecorder
import platform.AVFAudio.AVEncoderAudioQualityKey
import platform.AVFAudio.AVAudioQualityHigh
import platform.AVFAudio.AVFormatIDKey
import platform.AVFAudio.AVNumberOfChannelsKey
import platform.AVFAudio.AVSampleRateKey
import platform.CoreAudioTypes.kAudioFormatMPEG4AAC
import platform.Foundation.NSCachesDirectory
import platform.Foundation.NSError
import platform.Foundation.NSFileManager
import platform.Foundation.NSLocale
import platform.Foundation.NSProcessInfo
import platform.Foundation.NSSearchPathForDirectoriesInDomains
import platform.Foundation.NSURL
import platform.Foundation.NSUserDomainMask
import platform.Speech.SFSpeechAudioBufferRecognitionRequest
import platform.Speech.SFSpeechRecognitionResult
import platform.Speech.SFSpeechRecognitionTask
import platform.Speech.SFSpeechRecognizer
import platform.Speech.SFSpeechRecognizerAuthorizationStatus
import platform.Speech.SFTranscription
import platform.darwin.NSObject
import platform.darwin.dispatch_async
import platform.darwin.dispatch_get_main_queue
import kotlin.math.log10
import kotlin.math.sqrt

/** Microphone and speech-recognition permission. The mic counts as usable only when both are granted. */
object IosMic {
    fun micStatus(): AVAudioApplicationRecordPermission = AVAudioApplication.sharedInstance.recordPermission
    fun speechStatus(): SFSpeechRecognizerAuthorizationStatus = SFSpeechRecognizer.authorizationStatus()

    fun granted() = micStatus() == AVAudioApplicationRecordPermissionGranted &&
        speechStatus() == SFSpeechRecognizerAuthorizationStatus.SFSpeechRecognizerAuthorizationStatusAuthorized

    /** True when iOS will not ask again: only the app's page in Settings can change it. */
    fun blocked() = micStatus() == AVAudioApplicationRecordPermissionDenied ||
        speechStatus() == SFSpeechRecognizerAuthorizationStatus.SFSpeechRecognizerAuthorizationStatusDenied ||
        speechStatus() == SFSpeechRecognizerAuthorizationStatus.SFSpeechRecognizerAuthorizationStatusRestricted

    /** Asks for the microphone, then speech recognition; [done] runs on the main queue with the combined answer. */
    fun request(done: (Boolean) -> Unit) {
        AVAudioApplication.requestRecordPermissionWithCompletionHandler { micOk ->
            if (!micOk) { onMain { done(false) }; return@requestRecordPermissionWithCompletionHandler }
            SFSpeechRecognizer.requestAuthorization { status ->
                onMain { done(status == SFSpeechRecognizerAuthorizationStatus.SFSpeechRecognizerAuthorizationStatusAuthorized) }
            }
        }
    }
}

internal fun onMain(block: () -> Unit) = dispatch_async(dispatch_get_main_queue(), block)

private fun nowMs(): Long = (NSProcessInfo.processInfo.systemUptime * 1000).toLong()

/**
 * Speech recognition with SFSpeechRecognizer, behaving like the Android listener: en-US whatever the accent, partial
 * results, the expected sentence as a hint, latency from the start to the learner's first sound, and a stop after
 * 2 s of silence or 15 s in all. On-device recognition is used when the phone has it; otherwise Apple's server.
 */
@OptIn(ExperimentalForeignApi::class)
class IosListener : SpeechListener {
    private val _state = MutableStateFlow(ListenState.IDLE)
    override val state: StateFlow<ListenState> = _state.asStateFlow()
    private val _partial = MutableStateFlow("")
    override val partial: StateFlow<String> = _partial.asStateFlow()
    private val _level = MutableStateFlow(0f)
    override val level: StateFlow<Float> = _level.asStateFlow()
    private val _onlineOnly = MutableStateFlow(false)
    override val onlineOnly: StateFlow<Boolean> = _onlineOnly.asStateFlow()
    override var lastError: String = ""

    private val recognizer: SFSpeechRecognizer? = SFSpeechRecognizer(locale = NSLocale(localeIdentifier = "en-US"))
    private var engine: AVAudioEngine? = null
    private var request: SFSpeechAudioBufferRecognitionRequest? = null
    private var task: SFSpeechRecognitionTask? = null
    private var watchdog: Job? = null
    private var session = 0
    private var startedAt = 0L
    @kotlin.concurrent.Volatile private var speechAt = 0L
    @kotlin.concurrent.Volatile private var lastLoudAt = 0L
    private var lastPartial = ""
    private var alternatives: List<String> = emptyList()
    private var onResult: ((SpeechResult) -> Unit)? = null
    private var onFail: ((String) -> Unit)? = null

    override fun available(): Boolean = recognizer?.isAvailable() == true

    override fun start(onResult: (SpeechResult) -> Unit, onFail: (String) -> Unit, expected: String?) {
        cancelQuietly()
        lastError = ""
        val rec = recognizer
        if (rec == null || !rec.isAvailable()) { fail(onFail, "Nhận giọng nói tạm thời không dùng được, thử lại sau"); return }
        if (!IosMic.granted()) { fail(onFail, "Cần quyền micro và nhận giọng nói"); return }
        this.onResult = onResult
        this.onFail = onFail
        val id = ++session
        speechAt = 0L; lastLoudAt = 0L; lastPartial = ""; alternatives = emptyList()
        _partial.value = ""
        _onlineOnly.value = !rec.supportsOnDeviceRecognition

        val req = SFSpeechAudioBufferRecognitionRequest().apply {
            shouldReportPartialResults = true
            if (rec.supportsOnDeviceRecognition) requiresOnDeviceRecognition = true
            if (!expected.isNullOrBlank()) contextualStrings = listOf(expected)
        }
        request = req
        IosAudioSession.record()
        val eng = AVAudioEngine()
        val input = eng.inputNode
        val format = input.outputFormatForBus(0u)
        input.installTapOnBus(0u, 1024u, format) { buffer, _ ->
            if (buffer != null) {
                req.appendAudioPCMBuffer(buffer)
                meter(buffer)
            }
        }
        eng.prepare()
        if (!eng.startAndReturnError(null)) {
            input.removeTapOnBus(0u)
            IosAudioSession.playback()
            fail(onFail, "Không mở được micro, thử lại nhé")
            return
        }
        engine = eng
        startedAt = nowMs()
        _state.value = ListenState.LISTENING
        task = rec.recognitionTaskWithRequest(req) { result, error -> onMain { handle(id, result, error) } }
        watchdog = MainScope().launch {
            while (true) {
                delay(150)
                if (id != session) return@launch
                val now = nowMs()
                if (speechAt > 0 && _state.value != ListenState.HEARING) _state.value = ListenState.HEARING
                val silentFor = now - (if (lastLoudAt > 0) lastLoudAt else startedAt)
                when {
                    speechAt > 0 && silentFor > SILENCE_MS -> { stop(); return@launch }
                    speechAt == 0L && now - startedAt > NO_SPEECH_MS -> { finish(id, timedOut = true); return@launch }
                    now - startedAt > MAX_MS -> { stop(); return@launch }
                }
            }
        }
    }

    /** Runs on the audio thread: the level for the mic animation, and the first loud buffer as the start of speech. */
    private fun meter(buffer: AVAudioPCMBuffer) {
        val ch = buffer.floatChannelData?.get(0) ?: return
        val n = buffer.frameLength.toInt()
        if (n == 0) return
        var sum = 0.0
        for (i in 0 until n) { val v = ch[i].toDouble(); sum += v * v }
        val rms = sqrt(sum / n)
        val db = if (rms > 0) 20 * log10(rms) else -100.0
        val lvl = ((db + 50) / 40).toFloat().coerceIn(0f, 1f)
        _level.value = lvl
        if (rms > LOUD_RMS) {
            val now = nowMs()
            if (speechAt == 0L) speechAt = now
            lastLoudAt = now
        }
    }

    private fun handle(id: Int, result: SFSpeechRecognitionResult?, error: NSError?) {
        if (id != session) return
        if (result != null) {
            val best = result.bestTranscription.formattedString
            if (best.isNotBlank()) { lastPartial = best; _partial.value = best }
            alternatives = result.transcriptions.mapNotNull { (it as? SFTranscription)?.formattedString?.takeIf { s -> s.isNotBlank() } }
            if (result.isFinal()) { finish(id, timedOut = false); return }
        }
        if (error != null) {
            println("BIKID speech error ${error.domain} ${error.code}: ${error.localizedDescription}")
            if (lastPartial.isNotBlank()) { finish(id, timedOut = false); return }
            val text = errorText(error)
            if (error.code == 1101L && !_onlineOnly.value) _onlineOnly.value = true
            teardown()
            lastError = text
            _state.value = if (error.code == 1110L) ListenState.IDLE else ListenState.ERROR
            onFail?.invoke(text)
            clearCallbacks()
        }
    }

    private fun finish(id: Int, timedOut: Boolean) {
        if (id != session) return
        session++ // later callbacks from this task are ignored
        val text = lastPartial
        val list = (listOf(text) + alternatives).filter { it.isNotBlank() }.distinct()
        val latency = if (speechAt > 0) speechAt - startedAt else nowMs() - startedAt
        val ok = onResult
        val bad = onFail
        teardown()
        clearCallbacks()
        if (list.isEmpty()) {
            lastError = if (timedOut && speechAt == 0L) "Chưa nghe thấy giọng nói" else "Không nghe ra câu nào, nói lại rõ hơn nhé"
            bad?.invoke(lastError)
        } else ok?.invoke(SpeechResult(list.first(), list, latency))
    }

    private fun errorText(e: NSError): String {
        val msg = e.localizedDescription
        return when {
            e.code == 1110L -> "Không nghe ra câu nào, nói lại rõ hơn nhé"
            msg.contains("Siri", ignoreCase = true) || msg.contains("Dictation", ignoreCase = true) ->
                "iPhone đang tắt Đọc chính tả: mở Cài đặt của iPhone, vào Cài đặt chung, Bàn phím, bật Đọc chính tả"
            e.code == 1700L || e.code == 203L || msg.contains("network", ignoreCase = true) ->
                "Không kết nối được dịch vụ nhận giọng nói. Bật mạng hoặc bật Đọc chính tả để nhận offline"
            else -> "Lỗi nhận diện giọng nói (${e.code})"
        }
    }

    /** Ends the audio and lets the recognizer send its final result, which [handle] turns into onResult. */
    override fun stop() {
        val id = session
        if (engine == null) return
        stopAudio()
        request?.endAudio()
        // If the recognizer sends no final result, use what it heard so far.
        MainScope().launch { delay(1500); finish(id, timedOut = false) }
    }

    override fun cancel() {
        cancelQuietly()
        _state.value = ListenState.IDLE
    }

    private fun cancelQuietly() {
        session++
        teardown()
        clearCallbacks()
    }

    override fun destroy() { cancel(); IosSpeech.listeners -= this }

    private fun stopAudio() {
        engine?.let { e -> runCatching { e.inputNode.removeTapOnBus(0u) }; e.stop() }
        engine = null
        _level.value = 0f
    }

    private fun teardown() {
        watchdog?.cancel(); watchdog = null
        stopAudio()
        task?.cancel(); task = null
        request = null
        if (_state.value != ListenState.ERROR) _state.value = ListenState.IDLE
        IosAudioSession.playback()
    }

    private fun clearCallbacks() { onResult = null; onFail = null }

    private fun fail(cb: (String) -> Unit, text: String) {
        lastError = text
        _state.value = ListenState.ERROR
        cb(text)
    }

    init { IosSpeech.listeners += this }

    private companion object {
        const val LOUD_RMS = 0.02
        const val SILENCE_MS = 2000L
        const val NO_SPEECH_MS = 8000L
        const val MAX_MS = 15000L
    }
}

/** Live listeners, so an audio interruption (a call, Siri) can cancel them. */
object IosSpeech {
    val listeners = mutableListOf<IosListener>()
    fun cancelAll() { listeners.toList().forEach { it.cancel() } }
}

/** Records the learner's voice to Caches/my_voice.m4a and plays it back, as the Android recorder does. */
@OptIn(ExperimentalForeignApi::class)
class IosRecorder : Recorder {
    private val _recording = MutableStateFlow(false)
    override val recording: StateFlow<Boolean> = _recording.asStateFlow()
    private val _playing = MutableStateFlow(false)
    override val playing: StateFlow<Boolean> = _playing.asStateFlow()
    private var recorder: AVAudioRecorder? = null
    private var player: AVAudioPlayer? = null

    private val path: String by lazy {
        val caches = NSSearchPathForDirectoriesInDomains(NSCachesDirectory, NSUserDomainMask, true).first() as String
        "$caches/my_voice.m4a"
    }

    // AVAudioPlayer's delegate is weak: this property keeps it alive.
    private val delegate = object : NSObject(), AVAudioPlayerDelegateProtocol {
        override fun audioPlayerDidFinishPlaying(player: AVAudioPlayer, successfully: Boolean) { _playing.value = false }
    }

    override fun hasRecording(): Boolean {
        val attrs = NSFileManager.defaultManager.attributesOfItemAtPath(path, null) ?: return false
        return ((attrs["NSFileSize"] as? Number)?.toLong() ?: 0L) > 0
    }

    override fun start() {
        stopPlay()
        IosStorage.delete(path)
        if (!IosMic.granted()) return
        IosAudioSession.record()
        val settings = mapOf<Any?, Any?>(
            AVFormatIDKey to kAudioFormatMPEG4AAC.toInt(),
            AVSampleRateKey to 44100.0,
            AVNumberOfChannelsKey to 1,
            AVEncoderAudioQualityKey to AVAudioQualityHigh.toInt(),
        )
        val r = AVAudioRecorder(uRL = NSURL.fileURLWithPath(path), settings = settings, error = null) ?: return
        if (r.record()) { recorder = r; _recording.value = true }
    }

    override fun stop() {
        recorder?.stop()
        recorder = null
        _recording.value = false
        IosAudioSession.playback()
    }

    override fun play() {
        if (!hasRecording()) return
        stopPlay()
        IosAudioSession.playback()
        val p = AVAudioPlayer(contentsOfURL = NSURL.fileURLWithPath(path), error = null) ?: return
        p.delegate = delegate
        player = p
        _playing.value = p.play()
    }

    override fun stopPlay() {
        player?.stop()
        player = null
        _playing.value = false
    }

    override fun release() { stop(); stopPlay() }
}

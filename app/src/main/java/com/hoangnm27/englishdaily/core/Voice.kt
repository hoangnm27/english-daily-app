package com.hoangnm27.englishdaily.core

import android.content.Context
import android.content.Intent
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.Voice
import android.speech.tts.UtteranceProgressListener
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.util.Locale
import com.hoangnm27.englishdaily.BuildConfig
import java.util.UUID
import com.hoangnm27.englishdaily.ui.platform.Recorder
import com.hoangnm27.englishdaily.ui.platform.Speaker
import com.hoangnm27.englishdaily.ui.platform.SpeechListener

/** Text to speech with US / UK voices. */
class Tts(context: Context) : Speaker {
    private var ready = false
    private val pending = mutableListOf<() -> Unit>()
    private val callbacks = mutableMapOf<String, () -> Unit>()
    private val _speaking = MutableStateFlow(false)
    override val speaking: StateFlow<Boolean> = _speaking.asStateFlow()
    override var accent: String = "UK"
    override var rate: Float = 0.9f
    /** Voice picked in Settings (a TextToSpeech voice name); used when it belongs to the current accent. */
    override var voiceName: String = ""
    /** 1 = normal. Kids' profiles read a little higher. */
    override var pitch: Float = 1f

    private val tts: TextToSpeech = TextToSpeech(context.applicationContext) { status ->
        ready = status == TextToSpeech.SUCCESS
        if (ready) {
            pending.forEach { it() }
            pending.clear()
        }
    }

    init {
        tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(id: String?) { _speaking.value = true }
            override fun onDone(id: String?) {
                _speaking.value = false
                id?.let { callbacks.remove(it)?.invoke() }
            }
            @Deprecated("Deprecated in Java")
            override fun onError(id: String?) {
                _speaking.value = false
                id?.let { callbacks.remove(it)?.invoke() }
            }
        })
    }

    /**
     * Speaks [text]. [voiceTag] (e.g. "en-IN") picks a voice of that country for one speaker, such as a
     * persona; without it the learner's accent setting decides.
     */
    override fun speak(text: String, slow: Boolean, voiceTag: String?, speaker: Int?, onDone: (() -> Unit)?) {
        val action = {
            var pitchFactor = 1f
            if (voiceTag != null) useVoice(voiceTag)
            else if (speaker != null) {
                val (v, f) = dialogueVoice(speaker)
                if (v != null) tts.voice = v else if (accent == "MIX") useRandomEnglishVoice() else useAccentVoice()
                pitchFactor = f
            }
            else if (accent == "MIX") useRandomEnglishVoice()
            else useAccentVoice()
            tts.setSpeechRate(if (slow) rate * 0.7f else rate)
            tts.setPitch(pitch * pitchFactor)
            val id = UUID.randomUUID().toString()
            if (onDone != null) callbacks[id] = onDone
            tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, id)
            Unit
        }
        if (ready) action() else pending += action
    }

    /**
     * Writes [text] spoken in the UK or US voice (never the random one) to a WAV file, then calls [onDone]
     * with true on success. Used as the reference melody for intonation practice.
     */
    fun synthesizeToFile(text: String, file: File, onDone: (Boolean) -> Unit) {
        val action = {
            tts.language = if (accent == "US") Locale.US else Locale.UK
            tts.setSpeechRate(rate)
            val id = "file-" + UUID.randomUUID()
            callbacks[id] = { onDone(file.exists() && file.length() > 44) }
            if (tts.synthesizeToFile(text, null, file, id) != TextToSpeech.SUCCESS) {
                callbacks.remove(id)
                onDone(false)
            }
            Unit
        }
        if (ready) action() else pending += action
    }

    /**
     * "Many countries" mode: each sentence is read by a different offline English voice (US, UK, India,
     * Australia... whatever the phone has). Hearing many speakers helps the ear adapt to new accents.
     */
    private fun useRandomEnglishVoice() {
        val voices = runCatching { tts.voices }.getOrNull().orEmpty().filter { v ->
            v.locale.language == "en" && !v.isNetworkConnectionRequired &&
                !v.features.contains(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED)
        }
        if (voices.isEmpty()) { tts.language = Locale.US; return }
        // Pick a country first so that rare accents come up as often as the common ones.
        val byCountry = voices.groupBy { it.locale.country }
        val v = byCountry.values.random().random()
        lastVoiceCountry = v.locale.displayCountry
        tts.voice = v
    }

    /** Uses an installed offline voice for [tag]'s country, else the plain language default for that tag. */
    private fun useVoice(tag: String) {
        val want = Locale.forLanguageTag(tag)
        val v = runCatching { tts.voices }.getOrNull().orEmpty().filter { v ->
            v.locale.language == want.language && v.locale.country == want.country && !v.isNetworkConnectionRequired &&
                !v.features.contains(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED)
        }.minByOrNull { it.quality * -1 }
        if (v != null) tts.voice = v else tts.language = want
    }

    private var castKey = ""
    private var cast: List<Voice> = emptyList()

    /**
     * Voices for the speakers of a dialogue ([index] 0 = "A", 1 = "B"...), so that each person in a
     * conversation sounds different. A gets the voice picked in Settings (else a male voice), B a voice
     * of the other sex, C another voice again, and so on. In "many countries" mode each speaker also gets
     * a different country, kept for the whole app session. When the phone has fewer voices than there are
     * speakers, a voice is reused at a different pitch. Returns the voice (null = accent default) and a
     * pitch factor.
     */
    private fun dialogueVoice(index: Int): Pair<Voice?, Float> {
        val key = "$accent|$voiceName"
        if (key != castKey) { cast = castFor(); castKey = key }
        if (cast.isEmpty()) return null to listOf(1f, 1.2f, 0.85f, 1.1f)[index % 4]
        val round = index / cast.size
        val v = cast[index % cast.size]
        if (BuildConfig.DEBUG) android.util.Log.d("Tts", "speaker $index -> ${v.name} pitch x${listOf(1f, 1.15f, 0.88f)[round % 3]}")
        return v to listOf(1f, 1.15f, 0.88f)[round % 3]
    }

    private fun castFor(): List<Voice> {
        val all = installedVoices().filter { !it.name.endsWith("-language") }
        val mix = accent == "MIX"
        val country = if (accent == "US") "US" else "GB"
        val pool = (if (mix) all.shuffled() else all.filter { it.locale.country == country }.sortedBy { it.name }).toMutableList()
        if (pool.isEmpty()) return emptyList()
        val first = pool.firstOrNull { it.name == voiceName } ?: pool.firstOrNull { VoiceGender.of(it.name) == VoiceGender.MALE } ?: pool.first()
        val out = mutableListOf(first)
        pool.remove(first)
        while (pool.isNotEmpty()) {
            val last = out.last()
            val want = when (VoiceGender.of(last.name)) { VoiceGender.MALE -> VoiceGender.FEMALE; VoiceGender.FEMALE -> VoiceGender.MALE; null -> null }
            val usedCountries = out.map { it.locale.country }.toSet()
            val next = pool.firstOrNull { VoiceGender.of(it.name) == want && (!mix || it.locale.country !in usedCountries) }
                ?: pool.firstOrNull { VoiceGender.of(it.name) == want }
                ?: pool.firstOrNull { !mix || it.locale.country !in usedCountries }
                ?: pool.first()
            out += next
            pool.remove(next)
        }
        return out
    }

    /** The chosen voice when it is installed and matches the accent, else the engine's default for the accent. */
    private fun useAccentVoice() {
        val loc = if (accent == "UK") Locale.UK else Locale.US
        val chosen = voiceName.takeIf { it.isNotBlank() }?.let { n -> installedVoices().firstOrNull { it.name == n } }
        if (chosen != null && chosen.locale.country == loc.country) tts.voice = chosen else tts.language = loc
    }

    /** English voices that work offline and are installed. Network voices are left out: the app stays offline. */
    private fun installedVoices() = runCatching { tts.voices }.getOrNull().orEmpty().filter { v ->
        v.locale.language == "en" && !v.isNetworkConnectionRequired &&
            !v.features.contains(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED)
    }

    /** One offline voice of a country, with a label for the voice picker. */

    /**
     * Offline voices for [country] ("GB" or "US"), labelled male or female where the engine's voice name
     * tells (Google and Samsung voices do), otherwise numbered. Sorted so labelled voices come first.
     */
    override fun voicesFor(country: String): List<VoiceOption> {
        // "en-GB-language" style names are aliases of the default voice, already offered as "Mặc định".
        val vs = installedVoices().filter { it.locale.country == country && !it.name.endsWith("-language") }
            .map { it to VoiceGender.of(it.name) }
            .sortedWith(compareBy({ it.second?.ordinal ?: 2 }, { it.first.name }))
        val count = mutableMapOf<VoiceGender?, Int>()
        return vs.map { (v, g) ->
            val n = count.merge(g, 1, Int::plus)!!
            VoiceOption(v.name, when (g) { VoiceGender.MALE -> "Nam $n"; VoiceGender.FEMALE -> "Nữ $n"; else -> "Giọng $n" })
        }
    }

    /** Speaks a sample with voice [name], for the picker. */
    override fun preview(name: String, text: String) {
        val action = {
            installedVoices().firstOrNull { it.name == name }?.let { tts.voice = it }
            tts.setSpeechRate(rate)
            tts.setPitch(pitch)
            tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, UUID.randomUUID().toString())
            Unit
        }
        if (ready) action() else pending += action
    }

    /** Country of the voice used for the last sentence in "many countries" mode, for display. */
    override var lastVoiceCountry: String = ""
        private set

    override fun englishVoiceCountries(): List<String> = runCatching { tts.voices }.getOrNull().orEmpty()
        .filter { it.locale.language == "en" && !it.isNetworkConnectionRequired }
        .map { it.locale.displayCountry }.distinct().sorted()

    override fun stop() {
        tts.stop()
        _speaking.value = false
    }

    fun shutdown() = tts.shutdown()
}

/**
 * Male or female from a TTS voice name. Google voices carry a three-letter code (en-gb-x-gbb-local);
 * Samsung voices carry "f" or "m" before a number (en-GB-SMTf00). Unknown names give null.
 */
enum class VoiceGender {
    MALE, FEMALE;

    companion object {
        private val googleMale = setOf("gbb", "gbd", "rjs", "iol", "iom", "tpd", "aub", "aud", "end", "ene")
        private val googleFemale = setOf("gba", "gbc", "gbg", "iob", "iog", "sfg", "tpc", "tpf", "aua", "auc", "ena", "enc", "ahp")

        fun of(name: String): VoiceGender? {
            val n = name.lowercase()
            Regex("-x-([a-z]{3})").find(n)?.groupValues?.get(1)?.let { code ->
                if (code in googleMale) return MALE
                if (code in googleFemale) return FEMALE
            }
            Regex("smt([fm])\\d").find(n)?.groupValues?.get(1)?.let { return if (it == "m") MALE else FEMALE }
            return null
        }
    }
}


/**
 * Speech recognizer. Uses the on-device recognizer when the phone has one (no network needed),
 * else the default one. latencyMs = time from start() to the first sound of the learner's voice,
 * which is the "phan xa" (reaction) time shown in the app.
 */
class Listener(private val context: Context) : SpeechListener {
    private var recognizer: SpeechRecognizer? = null
    private var usingOnDevice = false
    private var startedAt = 0L
    private var speechAt = 0L
    private val _state = MutableStateFlow(ListenState.IDLE)
    override val state: StateFlow<ListenState> = _state.asStateFlow()
    private val _partial = MutableStateFlow("")
    override val partial: StateFlow<String> = _partial.asStateFlow()
    private val _level = MutableStateFlow(0f)
    override val level: StateFlow<Float> = _level.asStateFlow()
    override var lastError: String = ""
        private set
    private var lastPartial = ""
    /** True when the phone's offline recognizer has no English pack (error 13), so speech goes to an online recognizer. */
    private val _onlineOnly = MutableStateFlow(false)
    override val onlineOnly: StateFlow<Boolean> = _onlineOnly.asStateFlow()

    override fun available(): Boolean = SpeechRecognizer.isRecognitionAvailable(context)

    /** Recognizers tried in order until one works; the one that works is remembered. */
    private enum class Mode { ON_DEVICE, GOOGLE_APP, DEFAULT }
    private var preferred: Mode? = null
    private val main = android.os.Handler(android.os.Looper.getMainLooper())

    private fun modes(): List<Mode> {
        val all = buildList {
            // Skipped for the rest of the session once it said its English pack is missing (error 13).
            if (Build.VERSION.SDK_INT >= 31 && !_onlineOnly.value && SpeechRecognizer.isOnDeviceRecognitionAvailable(context)) add(Mode.ON_DEVICE)
            add(Mode.DEFAULT)
            if (googleAppInstalled()) add(Mode.GOOGLE_APP)
        }
        val p = preferred
        return if (p != null && p in all) listOf(p) + (all - p) else all
    }

    private fun googleAppInstalled() = runCatching {
        context.packageManager.getPackageInfo(GOOGLE_APP, 0); true
    }.getOrDefault(false)

    private val cache = mutableMapOf<Mode, SpeechRecognizer>()

    /** One recognizer per kind, created once and reused: destroying and re-creating at once makes the service drop the connection (error 11). */
    private fun create(mode: Mode): SpeechRecognizer {
        recognizer?.cancel()
        usingOnDevice = mode == Mode.ON_DEVICE
        val r = cache.getOrPut(mode) {
            when (mode) {
                // Only offered on API 31+ (see modes), checked again here so the call is safe by itself.
                Mode.ON_DEVICE -> if (Build.VERSION.SDK_INT >= 31) SpeechRecognizer.createOnDeviceSpeechRecognizer(context)
                else SpeechRecognizer.createSpeechRecognizer(context)
                Mode.GOOGLE_APP -> SpeechRecognizer.createSpeechRecognizer(
                    context, android.content.ComponentName(GOOGLE_APP, "com.google.android.voicesearch.serviceapi.GoogleRecognitionService"),
                )
                Mode.DEFAULT -> SpeechRecognizer.createSpeechRecognizer(context)
            }
        }
        recognizer = r
        return r
    }

    /** Asks the system to download the offline English speech model (Android 13+). */
    fun downloadOfflineModel(): Boolean {
        if (Build.VERSION.SDK_INT < 33 || !SpeechRecognizer.isOnDeviceRecognitionAvailable(context)) return false
        val r = cache.getOrPut(Mode.ON_DEVICE) { SpeechRecognizer.createOnDeviceSpeechRecognizer(context) }
        r.triggerModelDownload(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).putExtra(RecognizerIntent.EXTRA_LANGUAGE, "en-US"))
        return true
    }

    /**
     * Must be called on the main thread. [expected] is the word or sentence the learner is asked to repeat,
     * if any: on Android 13+ it is passed to the recognizer as a hint so rare phrases ("scope creep") are
     * not turned into common words. Leave it null when the answer is free or must not be suggested.
     */
    override fun start(onResult: (SpeechResult) -> Unit, onFail: (String) -> Unit, expected: String?) {
        lastError = ""
        startedAt = SystemClock.elapsedRealtime()
        attempt(modes(), 0, onResult, onFail, expected, retried = false)
    }

    private fun attempt(list: List<Mode>, i: Int, onResult: (SpeechResult) -> Unit, onFail: (String) -> Unit, expected: String?, retried: Boolean) {
        val mode = list[i]
        val r = create(mode)
        speechAt = 0L
        lastPartial = ""
        _partial.value = ""
        _state.value = ListenState.LISTENING
        r.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {}
            override fun onBeginningOfSpeech() {
                if (speechAt == 0L) speechAt = SystemClock.elapsedRealtime()
                _state.value = ListenState.HEARING
            }
            override fun onRmsChanged(rmsdB: Float) { _level.value = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f) }
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {}
            override fun onError(error: Int) {
                android.util.Log.w("Listener", "recognizer $mode error $error")
                // The recognizer heard words while the learner spoke but was not sure enough at the end (common
                // with short, rare phrases): keep what it heard instead of saying nothing was heard.
                if ((error == SpeechRecognizer.ERROR_NO_MATCH || error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT) && lastPartial.isNotBlank()) {
                    finishWith(listOf(lastPartial), mode, onResult, onFail)
                    return
                }
                if (mode == Mode.ON_DEVICE && error == ERROR_LANGUAGE_UNAVAILABLE) _onlineOnly.value = true
                // Busy, client or disconnected: the service was still closing the last session (a quick second
                // tap). Make a fresh recognizer of the same kind and try once more before giving up on it.
                if (!retried && error in listOf(SpeechRecognizer.ERROR_CLIENT, SpeechRecognizer.ERROR_RECOGNIZER_BUSY, ERROR_SERVER_DISCONNECTED)) {
                    cache.remove(mode)?.let { runCatching { it.destroy() } }
                    if (recognizer == r) recognizer = null
                    main.postDelayed({ attempt(list, i, onResult, onFail, expected, retried = true) }, 350)
                    return
                }
                val userError = error == SpeechRecognizer.ERROR_NO_MATCH || error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT ||
                    error == SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS
                // a recognizer that is missing, has no English model or needs a network: try the next one
                if (!userError && i + 1 < list.size) {
                    if (preferred == mode) preferred = null
                    main.post { attempt(list, i + 1, onResult, onFail, expected, retried = false) }
                    return
                }
                if (userError) preferred = mode
                lastError = errorText(error)
                _state.value = if (userError && error != SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS) ListenState.IDLE else ListenState.ERROR
                _level.value = 0f
                onFail(lastError)
            }
            override fun onResults(results: Bundle?) {
                val list2 = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty().filter { it.isNotBlank() }
                finishWith(list2.ifEmpty { listOfNotNull(lastPartial.takeIf { it.isNotBlank() }) }, mode, onResult, onFail)
            }
            override fun onPartialResults(partialResults: Bundle?) {
                partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()?.takeIf { it.isNotBlank() }?.let {
                    _partial.value = it
                    lastPartial = it
                }
            }
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "en-US")
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5)
            putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, context.packageName)
            if (mode == Mode.ON_DEVICE) putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 1500L)
            if (Build.VERSION.SDK_INT >= 33 && !expected.isNullOrBlank()) {
                putStringArrayListExtra(RecognizerIntent.EXTRA_BIASING_STRINGS, arrayListOf(expected))
            }
        }
        r.startListening(intent)
    }

    private fun finishWith(list: List<String>, mode: Mode, onResult: (SpeechResult) -> Unit, onFail: (String) -> Unit) {
        preferred = mode
        _state.value = ListenState.IDLE
        _level.value = 0f
        val latency = if (speechAt > 0) speechAt - startedAt else SystemClock.elapsedRealtime() - startedAt
        if (list.isEmpty()) {
            lastError = "Không nghe rõ, thử lại nhé"
            onFail(lastError)
        } else onResult(SpeechResult(list.first(), list, latency))
    }

    override fun stop() { recognizer?.stopListening() }

    override fun cancel() {
        recognizer?.cancel()
        _state.value = ListenState.IDLE
        _level.value = 0f
    }

    override fun destroy() {
        cache.values.forEach { runCatching { it.destroy() } }
        cache.clear()
        recognizer = null
    }

    private fun errorText(e: Int) = when (e) {
        SpeechRecognizer.ERROR_NO_MATCH -> "Không nghe ra câu nào, nói lại rõ hơn nhé"
        SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "Chưa nghe thấy giọng nói"
        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Cần quyền micro"
        SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "Lỗi mạng khi nhận diện giọng nói"
        SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "Micro đang bận, thử lại"
        SpeechRecognizer.ERROR_SERVER, ERROR_SERVER_DISCONNECTED -> "Dịch vụ nhận giọng nói bị ngắt ($e), bấm micro thử lại"
        ERROR_LANGUAGE_UNAVAILABLE, ERROR_LANGUAGE_NOT_SUPPORTED -> "Máy chưa có gói nhận giọng tiếng Anh ($e): Cài đặt -> Tải gói nhận diện giọng nói offline"
        else -> "Lỗi nhận diện giọng nói ($e)"
    }

    private companion object {
        const val GOOGLE_APP = "com.google.android.googlequicksearchbox"
        // SpeechRecognizer error codes added in API 31; written out so they compile against any level.
        const val ERROR_SERVER_DISCONNECTED = 11
        const val ERROR_LANGUAGE_NOT_SUPPORTED = 12
        const val ERROR_LANGUAGE_UNAVAILABLE = 13
    }
}

/** Records the learner's own voice so it can be played back and compared with the model ("thu am so voi bang"). */
class VoiceRecorder(private val context: Context) : Recorder {
    private var recorder: MediaRecorder? = null
    private var player: MediaPlayer? = null
    private val _recording = MutableStateFlow(false)
    override val recording: StateFlow<Boolean> = _recording.asStateFlow()
    private val _playing = MutableStateFlow(false)
    override val playing: StateFlow<Boolean> = _playing.asStateFlow()
    val file: File get() = File(context.cacheDir, "my_voice.m4a")
    override fun hasRecording() = file.exists() && file.length() > 0

    override fun start() {
        stopPlay()
        runCatching { file.delete() }
        val r = if (Build.VERSION.SDK_INT >= 31) MediaRecorder(context) else @Suppress("DEPRECATION") MediaRecorder()
        r.setAudioSource(MediaRecorder.AudioSource.MIC)
        r.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
        r.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
        r.setAudioSamplingRate(44100)
        r.setAudioEncodingBitRate(96000)
        r.setOutputFile(file.absolutePath)
        r.prepare()
        r.start()
        recorder = r
        _recording.value = true
    }

    override fun stop() {
        runCatching { recorder?.stop() }
        recorder?.release()
        recorder = null
        _recording.value = false
    }

    override fun play() {
        if (!hasRecording()) return
        stopPlay()
        player = MediaPlayer().apply {
            setDataSource(file.absolutePath)
            setOnCompletionListener { _playing.value = false }
            prepare()
            start()
        }
        _playing.value = true
    }

    override fun stopPlay() {
        runCatching { player?.stop() }
        player?.release()
        player = null
        _playing.value = false
    }

    override fun release() { stop(); stopPlay() }
}

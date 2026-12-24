package com.hoangnm27.englishdaily.ui.platform

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.hoangnm27.englishdaily.ai.AiStatus
import com.hoangnm27.englishdaily.ai.ChatMsg
import com.hoangnm27.englishdaily.core.ListenState
import com.hoangnm27.englishdaily.core.SpeechResult
import com.hoangnm27.englishdaily.core.VoiceOption
import com.hoangnm27.englishdaily.data.AppDb
import com.hoangnm27.englishdaily.data.BackupRepository
import com.hoangnm27.englishdaily.data.ContentRepository
import com.hoangnm27.englishdaily.data.LearnerProfile
import com.hoangnm27.englishdaily.data.Prefs
import com.hoangnm27.englishdaily.data.ProfileStore
import com.hoangnm27.englishdaily.data.ProgressRepository
import com.hoangnm27.englishdaily.pron.Lexicon
import com.hoangnm27.englishdaily.pron.PronStatus
import com.hoangnm27.englishdaily.pron.SentenceResult
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow

/**
 * Everything the shared screens reach for the active profile. Android implements it with AppContainer, iOS with
 * IosContainer. Switching profile builds a new one.
 */
interface AppServices {
    val profile: LearnerProfile
    val db: AppDb
    val content: ContentRepository
    val prefs: Prefs
    /** State of this phone rather than of the learner (its file is left out of Android backup). */
    val device: com.hoangnm27.englishdaily.data.DevicePrefs
    val progress: ProgressRepository
    val backup: BackupRepository
    val profiles: ProfileStore
    val tts: Speaker
    val audio: AudioClips
    /** The on-device AI tutor, or null where the platform has none. */
    val ai: AiPort?
    /** The pronunciation lab's engine, or null where the platform has none. */
    val pron: PronPort?
    val platform: Platform
    /** Outlives a screen: saving a finished lesson or a setting while the screen closes. */
    val scope: CoroutineScope
}

/** Text to speech, as the shared screens use it. */
interface Speaker {
    val speaking: StateFlow<Boolean>
    var accent: String
    var rate: Float
    var voiceName: String
    var pitch: Float
    /** The country of the voice used for the last line, for the "Giọng ..." label of the accents drill. */
    val lastVoiceCountry: String
    /** [voiceTag] picks a voice by language tag; [speaker] picks the voice of one person in a dialogue (0, 1, ...). */
    fun speak(text: String, slow: Boolean = false, voiceTag: String? = null, speaker: Int? = null, onDone: (() -> Unit)? = null)
    fun stop()
    fun voicesFor(country: String): List<VoiceOption>
    fun preview(name: String, text: String)
    fun englishVoiceCountries(): List<String>
    /**
     * Renders [text] in the UK or US voice (never the random one) to a 16-bit WAV at [path], then calls [onDone] with true
     * when the file holds audio. Phòng phát âm compares the learner's melody with it. A platform that cannot answers false.
     */
    fun synthesizeToFile(text: String, path: String, onDone: (Boolean) -> Unit) { onDone(false) }
}

/** Recorded audio: the human-voice clips shipped with the app and Tatoeba sentence audio. */
interface AudioClips {
    /** True while a clip is playing, so the study clock knows the learner is listening without touching the screen. */
    val playing: StateFlow<Boolean>
    fun playAsset(path: String, onDone: () -> Unit = {})
    suspend fun playTatoeba(enId: Long, onDone: () -> Unit = {}): Boolean
    /** Plays an audio file by its path (the learner's own recording); false when it cannot be played. */
    fun playFile(path: String, onDone: () -> Unit = {}): Boolean = false
    fun stop()
}

/** What the shared screens ask the on-device AI. Downloading and managing the model stay with the platform. */
interface AiPort {
    val status: StateFlow<AiStatus>
    suspend fun refresh()
    suspend fun feedback(question: String, answer: String, sample: String, level: String): String
    suspend fun emailFeedback(situation: String, email: String, level: String): String

    /**
     * One conversation turn: [history] ends with the learner's message. [onPartial] may get the reply so far while it is
     * written (an engine that cannot stream, like Android's, never calls it).
     */
    suspend fun chat(
        topic: String,
        level: String,
        history: List<ChatMsg>,
        persona: String? = null,
        jobs: String? = null,
        onPartial: (String) -> Unit = {},
    ): ChatMsg

    /** Loads the model ahead of the first [chat] of a screen (the system model takes seconds on a cold call). The default does nothing. */
    fun prewarmChat(topic: String, level: String, persona: String? = null, jobs: String? = null) {}

    /** As [prewarmChat], for the screens that ask [feedback]. */
    fun prewarmFeedback(level: String) {}

    /** As [prewarmChat], for the screen that asks [emailFeedback]. */
    fun prewarmEmail(level: String) {}

    /** Wakes a model that is loaded but idle, called while the learner writes or speaks the next [chat] message. The default does nothing. */
    fun wakeChat(level: String) {}

    /** As [wakeChat], before a [feedback] call. */
    fun wakeFeedback(level: String) {}

    /** As [wakeChat], before an [emailFeedback] call. */
    fun wakeEmail(level: String) {}

    /** Checks the model again (after a failure, or when the system's model may have become ready). */
    suspend fun reload()

    /** Starts the one-time model download; an engine with no file does nothing. */
    suspend fun download() {}

    /** Deletes the downloaded model; an engine with no file does nothing. */
    suspend fun deleteModel()

    /** True when a downloaded model file is on the device. */
    fun modelPresent(): Boolean
}

/** What the shared pronunciation screens ask the phoneme engine. Downloading and the model file stay with the platform. */
interface PronPort {
    val status: StateFlow<PronStatus>
    val lexicon: Lexicon
    suspend fun refresh()
    suspend fun download()
    suspend fun deleteModel()
    /** Frees the loaded model's memory; the next [analyze] loads it again. */
    suspend fun release()
    /** True when the lab should free the session as its screen closes (iOS); Android keeps it until the system trims memory. */
    val releaseOnClose: Boolean get() = false
    /** True when the model file has passed its check, so the kids tile may show. */
    fun labReady(): Boolean
    /** Scores 16 kHz mono [pcm] (already trimmed) against [text], or null when the model is not loaded. */
    suspend fun analyze(pcm: ShortArray, text: String): SentenceResult?
    /** Minimal pair: positive means the audio is closer to [target] than to [other]; null without a model or audio. */
    suspend fun comparePair(pcm: ShortArray, target: String, other: String): Float?
}

/** The default of [SpeechListener.missHint]: one shared flow, never true. */
val NoMissHint: StateFlow<Boolean> = kotlinx.coroutines.flow.MutableStateFlow(false)

/** The default of [Platform.reduceMotion]: one shared flow, never true. */
val NoReduceMotion: StateFlow<Boolean> = kotlinx.coroutines.flow.MutableStateFlow(false)

/** Speech recognition for one screen. */
interface SpeechListener {
    val state: StateFlow<ListenState>
    val partial: StateFlow<String>
    /** Input level 0..1 while listening, for the mic animation. */
    val level: StateFlow<Float>
    /** True when the phone has no offline English recognizer, so answers go to an online service. */
    val onlineOnly: StateFlow<Boolean>
    /**
     * True after a single word was heard but not understood by an online recognizer: the case an offline pack
     * fixes. Cleared on the next start. Platforms that cannot download a pack keep the default.
     */
    val missHint: StateFlow<Boolean> get() = NoMissHint
    /** Clears [missHint] when the drill moves to another word. */
    fun clearMissHint() {}
    val lastError: String
    fun available(): Boolean
    fun start(onResult: (SpeechResult) -> Unit, onFail: (String) -> Unit = {}, expected: String? = null)
    fun stop()
    fun cancel()
    fun destroy()
}

/**
 * 16 kHz mono microphone capture for the phoneme model, with a level meter. The caller has the microphone permission.
 * One instance per recording button; [record] runs until [stop] or [maxSeconds].
 */
interface PcmCapture {
    /** Input loudness 0..1 while recording, for the on-screen meter. */
    val level: StateFlow<Float>
    /** Records until [stop] or [maxSeconds]; returns the samples, or null if the microphone could not open. */
    suspend fun record(maxSeconds: Int = 12): ShortArray?
    fun stop()
}

/** Records the learner's own voice so it can be played back next to the model. */
interface Recorder {
    val recording: StateFlow<Boolean>
    val playing: StateFlow<Boolean>
    fun hasRecording(): Boolean
    fun start()
    fun stop()
    fun play()
    fun stopPlay()
    fun release()
}

/**
 * Microphone permission for one button. [request] asks the system; [blocked] means only the settings page helps;
 * [denied] is true after a refused prompt (also when it can be asked again), so the screen can say why nothing happened.
 */
@Stable
class MicPermission {
    var launch: () -> Unit = {}
    var blocked by mutableStateOf(false)
    var denied by mutableStateOf(false)
    fun request() = launch()
}

/** What differs between platforms beyond the services: features, permissions, links, messages. */
interface Platform {
    val features: Features
    val versionName: String
    val isDebug: Boolean
    /**
     * True while the system asks for less motion; screen changes then only cross-fade. Android keeps the default: Compose
     * already scales animations by the system animator duration scale. iOS follows Reduce Motion.
     */
    val reduceMotion: StateFlow<Boolean> get() = NoReduceMotion
    fun listener(): SpeechListener
    fun recorder(): Recorder
    /** A new 16 kHz mono capture for Phòng phát âm. */
    fun pcmCapture(): PcmCapture
    /** A folder for scratch files (recordings and rendered voices) that the system may clear: its path, no trailing slash. */
    fun cacheDir(): String
    fun readFile(path: String): ByteArray?
    fun writeFile(path: String, bytes: ByteArray): Boolean
    /** A debug-only test file the developer pushed to the device (Android: files/debug/<name>), or null. */
    fun debugFile(name: String): String? = null
    fun hasMic(): Boolean
    /** The bytes of a file shipped with the app, by its path under the assets folder ("kids/stories/x/01.webp"), or null. */
    fun assetBytes(path: String): ByteArray?
    /** Milliseconds from a monotonic clock that keeps counting while the app is in the background. */
    fun uptimeMillis(): Long
    /** A grant from the prompt runs [onGranted] at once; a permanent denial sets [MicPermission.blocked]. */
    @Composable fun rememberMicPermission(onGranted: () -> Unit): MicPermission
    /**
     * The notification permission, asked from the one-time reminder card (never from onboarding). Returns the function that asks;
     * [onResult] gets true when notifications are allowed, also at once where the platform needs no prompt.
     */
    @Composable fun rememberNotificationPermission(onResult: (granted: Boolean) -> Unit): () -> Unit
    /** True where turning the reminder on needs a permission prompt (Android 13+, iOS): onboarding then saves the reminder off. */
    val notificationsNeedPrompt: Boolean get() = false
    /** The notification permission now. Android cannot tell "never asked" from "refused", so it answers NotDetermined for both. */
    suspend fun notificationStatus(): com.hoangnm27.englishdaily.ui.NotifStatus = com.hoangnm27.englishdaily.ui.NotifStatus.Authorized
    /** Shown under the mic when the permission can only be turned on in the system settings. */
    val micBlockedText: String
        get() = "Micro đang bị tắt cho app. Bật lại trong cài đặt Android: Quyền -> Micro -> Cho phép."
    /** Shown under the mic when answers go to an online recognizer because the phone has no offline one. */
    val onlineOnlyText: String
        get() = "Máy chưa có gói nhận giọng tiếng Anh offline nên đang nhận giọng qua mạng (chậm và hay lỗi khi sóng yếu). Khi có Wi-Fi: Cài đặt -> Gói nhận giọng offline."
    /** True where the app can download an offline English speech pack (Android 13+ with an on-device recognizer). */
    val canDownloadSpeechPack: Boolean get() = false
    fun openAppSettings()
    /** Opens the system's text-to-speech voice settings, where the learner can add voices. */
    fun openSpeechSetup()
    fun openUrl(url: String)
    fun shareText(text: String)
    fun toast(text: String, long: Boolean = false)
    fun crashLog(): String
    fun clearCrashLog()
    /** The settings store of a profile, by [com.hoangnm27.englishdaily.data.LearnerProfile.prefsName]. */
    fun prefsFor(prefsName: String): com.hoangnm27.englishdaily.data.Prefs
    /** Deletes a profile that is not active, with its database and settings. */
    suspend fun deleteProfile(id: Int)
    /**
     * A short status for the Practice tile at [route] ("Sẵn sàng", "Cần tải 357 MB", ...), or null for a tile with
     * none. Only Android has tiles that need a downloaded model.
     */
    suspend fun practiceBadge(route: String): String? = null
}

/** Features a platform has. On Android every one is on. */
data class Features(
    val tutor: Boolean,
    val pronLab: Boolean,
    val kids: Boolean,
    val widget: Boolean,
    val reminders: Boolean,
    val backupFiles: Boolean,
    val speech: Boolean,
    val offlineModelDownload: Boolean,
    /** The system has a text-to-speech settings page the app can open (Android). */
    val voiceSettings: Boolean,
    /** Phòng phát âm compares the learner's melody with a synthesized voice; off where the platform cannot render one. */
    val pronMelody: Boolean = true,
) {
    companion object {
        val All = Features(true, true, true, true, true, true, true, true, true)
    }
}

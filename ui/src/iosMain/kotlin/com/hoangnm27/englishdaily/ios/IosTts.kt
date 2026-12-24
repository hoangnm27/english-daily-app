package com.hoangnm27.englishdaily.ios

import com.hoangnm27.englishdaily.core.AtomicFlag
import com.hoangnm27.englishdaily.core.VoiceOption
import com.hoangnm27.englishdaily.pron.Wav
import com.hoangnm27.englishdaily.ui.platform.Speaker
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.ObjCSignatureOverride
import kotlinx.cinterop.get
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.StateFlow
import platform.AVFAudio.AVAudioPCMBuffer
import platform.AVFAudio.AVSpeechBoundary
import platform.AVFAudio.AVSpeechSynthesisVoice
import platform.AVFAudio.AVSpeechSynthesisVoiceGender
import platform.AVFAudio.AVSpeechSynthesizer
import platform.AVFAudio.AVSpeechSynthesizerDelegateProtocol
import platform.AVFAudio.AVSpeechUtterance
import platform.AVFAudio.AVSpeechUtteranceDefaultSpeechRate
import platform.AVFAudio.AVSpeechUtteranceMaximumSpeechRate
import platform.AVFAudio.AVSpeechUtteranceMinimumSpeechRate
import platform.Foundation.NSLocale
import platform.Foundation.currentLocale
import platform.Foundation.localizedStringForCountryCode
import platform.Foundation.writeToFile
import platform.darwin.NSObject
import platform.darwin.dispatch_async
import platform.darwin.dispatch_get_main_queue

/**
 * Text to speech with AVSpeechSynthesizer, following the Android Tts rules: UK or US voice by the accent setting,
 * a random English country in "Nhiều nước", a different voice for each speaker of a dialogue, the rate factor
 * (0.5-1.3) applied to the system's default rate.
 */
@OptIn(ExperimentalForeignApi::class)
class IosTts : Speaker {
    private val synth = AVSpeechSynthesizer()
    private val callbacks = HashMap<AVSpeechUtterance, () -> Unit>()
    private val _speaking = MutableStateFlow(false)
    override val speaking: StateFlow<Boolean> = _speaking

    // The synthesizer's delegate is weak: this property keeps it alive.
    private val delegate = object : NSObject(), AVSpeechSynthesizerDelegateProtocol {
        @ObjCSignatureOverride
        override fun speechSynthesizer(synthesizer: AVSpeechSynthesizer, didStartSpeechUtterance: AVSpeechUtterance) {
            _speaking.value = true
        }

        @ObjCSignatureOverride
        override fun speechSynthesizer(synthesizer: AVSpeechSynthesizer, didFinishSpeechUtterance: AVSpeechUtterance) {
            finished(didFinishSpeechUtterance, true)
        }

        @ObjCSignatureOverride
        override fun speechSynthesizer(synthesizer: AVSpeechSynthesizer, didCancelSpeechUtterance: AVSpeechUtterance) {
            finished(didCancelSpeechUtterance, false)
        }
    }

    init { synth.delegate = delegate }

    private fun finished(u: AVSpeechUtterance, done: Boolean) {
        val cb = callbacks.remove(u)
        if (!synth.isSpeaking()) _speaking.value = false
        if (done && cb != null) dispatch_async(dispatch_get_main_queue()) { cb() }
    }

    override var accent: String = "UK"
    override var rate: Float = 1f
    override var voiceName: String = ""
    override var pitch: Float = 1f
    override var lastVoiceCountry: String = ""
        private set

    private fun english(): List<AVSpeechSynthesisVoice> =
        AVSpeechSynthesisVoice.speechVoices().filterIsInstance<AVSpeechSynthesisVoice>()
            .filter { it.language.startsWith("en-") && !isNovelty(it.identifier) }

    private fun country(v: AVSpeechSynthesisVoice) = v.language.substringAfter('-')

    private fun countryName(code: String): String =
        NSLocale.currentLocale.localizedStringForCountryCode(code) ?: code

    private fun accentVoice(): AVSpeechSynthesisVoice? {
        val c = if (accent == "US") "US" else "GB"
        val chosen = english().firstOrNull { it.identifier == voiceName && country(it) == c }
        return chosen ?: AVSpeechSynthesisVoice.voiceWithLanguage(if (c == "US") "en-US" else "en-GB")
    }

    private fun randomVoice(): AVSpeechSynthesisVoice? {
        val byCountry = english().groupBy { country(it) }
        if (byCountry.isEmpty()) return AVSpeechSynthesisVoice.voiceWithLanguage("en-US")
        val v = byCountry.values.random().random()
        lastVoiceCountry = countryName(country(v))
        return v
    }

    private fun voiceFor(tag: String): AVSpeechSynthesisVoice? {
        val want = tag.replace('_', '-')
        return english().filter { it.language.equals(want, ignoreCase = true) }.maxByOrNull { it.quality }
            ?: AVSpeechSynthesisVoice.voiceWithLanguage(want)
    }

    private var castKey = ""
    private var cast: List<AVSpeechSynthesisVoice> = emptyList()

    /** One voice per dialogue speaker, alternating male and female, as on Android; a pitch factor when voices run out. */
    private fun dialogueVoice(index: Int): Pair<AVSpeechSynthesisVoice?, Float> {
        val key = "$accent|$voiceName"
        if (key != castKey) { cast = castFor(); castKey = key }
        if (cast.isEmpty()) return null to listOf(1f, 1.2f, 0.85f, 1.1f)[index % 4]
        return cast[index % cast.size] to listOf(1f, 1.15f, 0.88f)[(index / cast.size) % 3]
    }

    private fun castFor(): List<AVSpeechSynthesisVoice> {
        val mix = accent == "MIX"
        val c = if (accent == "US") "US" else "GB"
        val pool = (if (mix) english().shuffled() else english().filter { country(it) == c }.sortedBy { it.name }).toMutableList()
        if (pool.isEmpty()) return emptyList()
        val first = pool.firstOrNull { it.identifier == voiceName } ?: pool.firstOrNull { it.gender == AVSpeechSynthesisVoiceGender.AVSpeechSynthesisVoiceGenderMale } ?: pool.first()
        val out = mutableListOf(first)
        pool.remove(first)
        while (pool.isNotEmpty()) {
            val want = when (out.last().gender) {
                AVSpeechSynthesisVoiceGender.AVSpeechSynthesisVoiceGenderMale -> AVSpeechSynthesisVoiceGender.AVSpeechSynthesisVoiceGenderFemale
                AVSpeechSynthesisVoiceGender.AVSpeechSynthesisVoiceGenderFemale -> AVSpeechSynthesisVoiceGender.AVSpeechSynthesisVoiceGenderMale
                else -> null
            }
            val used = out.map { country(it) }.toSet()
            val next = pool.firstOrNull { it.gender == want && (!mix || country(it) !in used) }
                ?: pool.firstOrNull { it.gender == want }
                ?: pool.firstOrNull { !mix || country(it) !in used }
                ?: pool.first()
            out += next
            pool.remove(next)
        }
        return out
    }

    private fun systemRate(factor: Float): Float =
        (AVSpeechUtteranceDefaultSpeechRate * factor).coerceIn(AVSpeechUtteranceMinimumSpeechRate, AVSpeechUtteranceMaximumSpeechRate)

    override fun speak(text: String, slow: Boolean, voiceTag: String?, speaker: Int?, onDone: (() -> Unit)?) {
        IosAudioSession.playback()
        var pitchFactor = 1f
        val voice = when {
            voiceTag != null -> voiceFor(voiceTag)
            speaker != null -> dialogueVoice(speaker).let { (v, f) -> pitchFactor = f; v ?: if (accent == "MIX") randomVoice() else accentVoice() }
            accent == "MIX" -> randomVoice()
            else -> accentVoice()
        }
        stop()
        val u = AVSpeechUtterance(string = text)
        u.voice = voice
        u.rate = systemRate(if (slow) rate * 0.7f else rate)
        u.pitchMultiplier = (pitch * pitchFactor).coerceIn(0.5f, 2f)
        if (onDone != null) callbacks[u] = onDone
        synth.speakUtterance(u)
    }

    override fun stop() {
        if (synth.isSpeaking()) synth.stopSpeakingAtBoundary(AVSpeechBoundary.AVSpeechBoundaryImmediate)
        _speaking.value = false
    }

    /** A second synthesizer for writing, so rendering a reference does not interrupt speech (and the reverse). */
    private val writer = AVSpeechSynthesizer()

    /**
     * Renders [text] in the UK or US voice (never the random one) to a 16-bit mono WAV at [path] with
     * AVSpeechSynthesizer.write, then calls [onDone] on the main queue: true when the file holds audio. A render that
     * never ends is given up after 15 s, so the caller is always answered.
     */
    override fun synthesizeToFile(text: String, path: String, onDone: (Boolean) -> Unit) {
        val u = AVSpeechUtterance(string = text)
        u.voice = accentVoice()
        u.rate = systemRate(rate)
        val chunks = mutableListOf<ShortArray>()
        var sampleRate = 0
        val finished = AtomicFlag()
        fun finish(ok: Boolean) {
            if (finished.getAndSet(true)) return
            dispatch_async(dispatch_get_main_queue()) { onDone(ok) }
        }
        writer.writeUtterance(u) { b ->
            val pcm = b as? AVAudioPCMBuffer
            val n = pcm?.frameLength?.toInt() ?: 0
            if (pcm == null || n == 0) {
                // The empty buffer is the end of the render.
                val total = chunks.sumOf { it.size }
                if (total == 0 || sampleRate <= 0) { finish(false); return@writeUtterance }
                val all = ShortArray(total)
                var at = 0
                chunks.forEach { c -> c.copyInto(all, at); at += c.size }
                finish(Wav.encode(all, sampleRate).toNSData().writeToFile(path, true))
                return@writeUtterance
            }
            sampleRate = pcm.format.sampleRate.toInt()
            val out = ShortArray(n)
            val i16 = pcm.int16ChannelData
            val f32 = pcm.floatChannelData
            if (i16 != null) {
                val p = i16[0]!!
                for (i in 0 until n) out[i] = p[i]
            } else if (f32 != null) {
                val p = f32[0]!!
                for (i in 0 until n) out[i] = (p[i] * 32767f).toInt().coerceIn(-32768, 32767).toShort()
            }
            chunks += out
        }
        MainScope().launch { delay(15_000); finish(false) }
    }

    override fun voicesFor(country: String): List<VoiceOption> {
        val vs = english().filter { country(it) == country }
            .sortedWith(compareBy({ genderRank(it) }, { it.name }))
        val count = HashMap<AVSpeechSynthesisVoiceGender, Int>()
        return vs.map { v ->
            val g = v.gender
            val n = (count[g] ?: 0) + 1
            count[g] = n
            VoiceOption(v.identifier, when (g) {
                AVSpeechSynthesisVoiceGender.AVSpeechSynthesisVoiceGenderMale -> "Nam $n"
                AVSpeechSynthesisVoiceGender.AVSpeechSynthesisVoiceGenderFemale -> "Nữ $n"
                else -> "Giọng $n"
            })
        }
    }

    /**
     * Eloquence (Eddy, Flo, Grandma...) and the old novelty voices (Bells, Bubbles...) sound synthetic and have no
     * gender, so they only cluttered the list on the iPhone 11 as "Giọng 1-8". The natural voices remain.
     */
    private fun isNovelty(id: String) = id.contains(".eloquence.") || id.startsWith("com.apple.speech.synthesis.voice.")

    private fun genderRank(v: AVSpeechSynthesisVoice) = when (v.gender) {
        AVSpeechSynthesisVoiceGender.AVSpeechSynthesisVoiceGenderMale -> 0
        AVSpeechSynthesisVoiceGender.AVSpeechSynthesisVoiceGenderFemale -> 1
        else -> 2
    }

    override fun preview(name: String, text: String) {
        IosAudioSession.playback()
        stop()
        val u = AVSpeechUtterance(string = text)
        u.voice = AVSpeechSynthesisVoice.voiceWithIdentifier(name) ?: accentVoice()
        u.rate = systemRate(rate)
        u.pitchMultiplier = pitch
        synth.speakUtterance(u)
    }

    override fun englishVoiceCountries(): List<String> = english().map { countryName(country(it)) }.distinct().sorted()
}

package com.hoangnm27.englishdaily.pron

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.math.PI
import kotlin.math.sin

class LexiconPitchTest {
    private val lexicon by lazy { File("src/main/assets/pron/cmudict.txt").bufferedReader().use { Lexicon.parse(it.lineSequence()) } }

    @Test fun wordsSplitsLikeASpeaker() {
        assertEquals(listOf("i'm", "fine", "thanks", "and", "you"), Lexicon.words("I'm fine, thanks. And you?"))
    }

    @Test fun lookupDropsStressAndKeepsVariants() {
        assertEquals(listOf("TH", "IH", "NG", "K"), lexicon.lookup("Think").first())
        assertTrue(lexicon.lookup("the").size >= 2)
        assertTrue(lexicon.lookup("zzqx").isEmpty())
        assertTrue(lexicon.size > 120_000)
    }

    @Test fun everyDictionaryPhoneHasAModelClassAndATip() {
        val vocab = File("src/main/assets/pron/phoneme-vocab.json").readText()
        for (p in Arpabet.IPA.keys) {
            assertTrue("model has $p", vocab.contains("\"$p"))
            assertTrue(Arpabet.tip(p, wordFinal = false, inCluster = false).isNotBlank())
        }
    }

    @Test fun displayUsesWeakVowelsAndBritishR() {
        assertEquals("ðə", Arpabet.display(lexicon.lookupStressed("the").first(), uk = true))
        assertEquals("stɔː", Arpabet.display(lexicon.lookupStressed("store").first(), uk = true))
        assertEquals("stɔːr", Arpabet.display(lexicon.lookupStressed("store").first(), uk = false))
        assertEquals("red", Arpabet.display(lexicon.lookupStressed("red").first(), uk = true))
        assertEquals("brʌðə", Arpabet.display(lexicon.lookupStressed("brother").first(), uk = true))
    }

    @Test fun wordScoreCountsWordsNotPhones() {
        val g = PhoneVerdict.GOOD; val b = PhoneVerdict.BAD; val w = PhoneVerdict.WEAK; val s = PhoneVerdict.SKIPPED
        // Four content words, one with a wrong sound, one with a near miss; "the" is not graded.
        assertEquals(62, Judge.wordScore(listOf(listOf(g, g), listOf(g, b, g), listOf(s, s), listOf(w, g), listOf(g))))
        assertEquals(0, Judge.wordScore(listOf(listOf(s))))
    }

    private fun tone(hz: (Int) -> Double, seconds: Double, rate: Int = 16000): FloatArray {
        var phase = 0.0
        return FloatArray((seconds * rate).toInt()) { i -> phase += 2 * PI * hz(i) / rate; (0.5 * sin(phase)).toFloat() }
    }

    @Test fun yinFindsAPureTone() {
        val f0 = Pitch.contour(tone({ 200.0 }, 0.5), 16000).filter { it > 0f }
        assertTrue(f0.isNotEmpty())
        assertEquals(200f, f0.sorted()[f0.size / 2], 3f)
    }

    @Test fun risingAndFallingMelodies() {
        val n = 16000
        val rising = Pitch.shape(Pitch.smooth(Pitch.contour(tone({ 150.0 + 150.0 * it / n }, 1.0), 16000)))!!
        val falling = Pitch.shape(Pitch.smooth(Pitch.contour(tone({ 300.0 - 150.0 * it / n }, 1.0), 16000)))!!
        assertTrue(Pitch.endsRising(rising))
        assertFalse(Pitch.endsRising(falling))
        assertTrue(Pitch.similarity(rising, rising) >= 99)
        assertEquals(0, Pitch.similarity(rising, falling))
    }

    @Test fun melodyIgnoresVoiceHeight() {
        // A child's and a man's voice saying the same rising question have the same shape.
        val n = 16000
        val high = Pitch.shape(Pitch.contour(tone({ 250.0 + 100.0 * it / n }, 1.0), 16000))!!
        val low = Pitch.shape(Pitch.contour(tone({ 100.0 + 40.0 * it / n }, 1.0), 16000))!!
        assertTrue(Pitch.similarity(high, low) >= 95)
    }

    @Test fun wavRoundTrip() {
        val f = File.createTempFile("pcm", ".wav")
        val pcm = ShortArray(1600) { (it * 20).toShort() }
        Wav.write(f, pcm, 16000)
        val a = Wav.read(f)!!
        assertEquals(16000, a.sampleRate)
        assertEquals(1600, a.samples.size)
        assertEquals(pcm[100] / 32768f, a.samples[100], 1e-6f)
        f.delete()
    }

    @Test fun quietInputIsNotScored() {
        assertTrue(PcmRecorder.tooQuiet(ShortArray(16000) { (1263 * sin(it * 0.1)).toInt().toShort() }))
        assertFalse(PcmRecorder.tooQuiet(ShortArray(16000) { (9000 * sin(it * 0.1)).toInt().toShort() }))
    }

    @Test fun trimCutsSilence() {
        val pcm = ShortArray(16000 * 2)
        for (i in 8000 until 16000) pcm[i] = (8000 * sin(i * 0.2)).toInt().toShort()
        val t = PcmRecorder.trim(pcm)
        assertTrue("trimmed to ${t.size}", t.size in 8000..12000)
    }
}

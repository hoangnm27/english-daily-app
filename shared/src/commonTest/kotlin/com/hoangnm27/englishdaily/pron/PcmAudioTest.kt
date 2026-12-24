package com.hoangnm27.englishdaily.pron

import kotlin.math.abs
import kotlin.math.sqrt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PcmAudioTest {
    private fun silence(n: Int) = ShortArray(n)
    private fun tone(n: Int, amp: Int) = ShortArray(n) { if (it % 2 == 0) amp.toShort() else (-amp).toShort() }

    @Test fun rateIs16k() { assertEquals(16000, PcmAudio.RATE) }

    @Test fun trimCutsSilenceAroundSpeechAndKeepsAMargin() {
        val pcm = silence(16000) + tone(8000, 5000) + silence(16000)
        val t = PcmAudio.trim(pcm)
        assertTrue(t.size < pcm.size)
        assertTrue(t.size >= 8000 + 2 * 1600 - 2 * 320, "margin kept: ${t.size}")
        assertTrue(t.size <= 8000 + 2 * 1600 + 2 * 320, "silence cut: ${t.size}")
    }

    @Test fun pureSilenceTrimsToNothingAndEmptyStaysEmpty() {
        assertEquals(0, PcmAudio.trim(silence(8000)).size)
        assertEquals(0, PcmAudio.trim(ShortArray(0)).size)
    }

    @Test fun tooQuietBelowAbout24Db() {
        assertTrue(PcmAudio.tooQuiet(tone(1000, 1999)))
        assertFalse(PcmAudio.tooQuiet(tone(1000, 2000)))
        assertTrue(PcmAudio.tooQuiet(ShortArray(0)))
    }

    // ---- room noise (iOS capture) ----

    /** Pseudo-random noise with the given RMS (uniform samples, RMS = amp / sqrt(3)). */
    private fun noise(n: Int, rms: Int, seed: Int = 7): ShortArray {
        var s = seed
        val amp = rms * sqrt(3.0)
        return ShortArray(n) { s = s * 1103515245 + 12345; (((s ushr 8) % 20001 - 10000) / 10000.0 * amp).toInt().toShort() }
    }

    /** A voiced-speech stand-in: a 150 Hz tone with a slow envelope; crest factor about 3 like speech, peak [peak]. */
    private fun speechLike(n: Int, peak: Int) = ShortArray(n) {
        val env = 0.5 + 0.5 * kotlin.math.sin(it * 2 * kotlin.math.PI / 8000)
        (peak * env * kotlin.math.sin(it * 2 * kotlin.math.PI * 150 / 16000)).toInt().toShort()
    }

    @Test fun aRoomNoiseTakeThatPassesThePeakRuleIsStillRoomNoise() {
        // the 11.8 s and 1.95 s iPad takes: noise at -42 dBFS RMS (RMS 260) with a loud click (peak 3000) in it
        listOf(16000 * 12, 16000 * 2).forEach { n ->
            val take = noise(n, 260)
            for (k in 0 until 40) take[n / 2 + k] = if (k % 2 == 0) 3000 else -3000
            assertFalse(PcmAudio.tooQuiet(take), "the old peak rule alone scores it (peak ${PcmAudio.peak(take)})")
            assertTrue(PcmAudio.roomNoiseOnly(take), "rms200 ${PcmAudio.loudestWindowRms(take)}")
        }
    }

    @Test fun roomNoiseAloneIsRoomNoiseAtEveryPlausibleLevel() {
        listOf(30, 100, 260, 450, 550).forEach { rms ->
            assertTrue(PcmAudio.roomNoiseOnly(noise(16000 * 3, rms)), "rms $rms -> ${PcmAudio.loudestWindowRms(noise(16000 * 3, rms))}")
        }
    }

    @Test fun speechAtAndAboveThePeakRuleIsNeverRoomNoise() {
        // peak 2000 is the Android threshold (-24 dBFS); the stand-in has crest factor 2.8 here, so its loudest window is far above 600
        listOf(2000, 3000, 6000, 12000, 20000).forEach { peak ->
            val take = silence(16000) + speechLike(16000 * 2, peak) + silence(8000)
            assertFalse(PcmAudio.roomNoiseOnly(take), "peak $peak rms200 ${PcmAudio.loudestWindowRms(take)}")
        }
    }

    @Test fun theWindowRmsOfATakeShorterThanTheWindowIsItsOwnRms() {
        assertEquals(1000, PcmAudio.loudestWindowRms(tone(1000, 1000)))
        assertEquals(0, PcmAudio.loudestWindowRms(ShortArray(0)))
        assertTrue(PcmAudio.roomNoiseOnly(ShortArray(0)))
    }

    @Test fun normalizeGivesZeroMeanAndUnitVariance() {
        val x = PcmAudio.normalize(ShortArray(4000) { ((it % 100) * 200 - 7000).toShort() })
        val mean = x.average()
        val sd = sqrt(x.map { (it - mean) * (it - mean) }.average())
        assertTrue(abs(mean) < 1e-3, "mean $mean")
        assertTrue(abs(sd - 1.0) < 1e-3, "sd $sd")
        assertEquals(0, PcmAudio.normalize(ShortArray(0)).size)
    }
}

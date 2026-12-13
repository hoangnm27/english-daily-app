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

    @Test fun normalizeGivesZeroMeanAndUnitVariance() {
        val x = PcmAudio.normalize(ShortArray(4000) { ((it % 100) * 200 - 7000).toShort() })
        val mean = x.average()
        val sd = sqrt(x.map { (it - mean) * (it - mean) }.average())
        assertTrue(abs(mean) < 1e-3, "mean $mean")
        assertTrue(abs(sd - 1.0) < 1e-3, "sd $sd")
        assertEquals(0, PcmAudio.normalize(ShortArray(0)).size)
    }
}

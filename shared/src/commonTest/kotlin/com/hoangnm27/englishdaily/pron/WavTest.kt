package com.hoangnm27.englishdaily.pron

import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class WavTest {
    @Test fun encodeWritesA44ByteMonoHeader() {
        val b = Wav.encode(shortArrayOf(1, -2, 300), 16000)
        assertEquals(44 + 6, b.size)
        assertEquals("RIFF", b.decodeToString(0, 4))
        assertEquals("WAVE", b.decodeToString(8, 12))
        assertEquals("fmt ", b.decodeToString(12, 16))
        assertEquals("data", b.decodeToString(36, 40))
        // sizes and rate, little endian: file size - 8 = 42, rate 16000 = 0x3E80, byte rate 32000 = 0x7D00, data 6
        assertContentEquals(byteArrayOf(42, 0, 0, 0), b.copyOfRange(4, 8))
        assertContentEquals(byteArrayOf(0x80.toByte(), 0x3E, 0, 0), b.copyOfRange(24, 28))
        assertContentEquals(byteArrayOf(0, 0x7D, 0, 0), b.copyOfRange(28, 32))
        assertContentEquals(byteArrayOf(6, 0, 0, 0), b.copyOfRange(40, 44))
    }

    @Test fun roundTripKeepsSamplesAndRate() {
        val pcm = shortArrayOf(0, 1, -1, 32767, -32768, 1234)
        val a = assertNotNull(Wav.parse(Wav.encode(pcm, 22050)))
        assertEquals(22050, a.sampleRate)
        assertEquals(pcm.size, a.samples.size)
        pcm.forEachIndexed { i, s -> assertEquals(s / 32768f, a.samples[i]) }
    }

    @Test fun notARiffFileIsNull() {
        assertNull(Wav.parse(ByteArray(64)))
        assertNull(Wav.parse(ByteArray(3)))
    }

    @Test fun aStereoFileGivesTheFirstChannel() {
        val mono = Wav.encode(shortArrayOf(10, 20, 30, 40), 16000)
        // patch the header to 2 channels: samples then read as L R L R, first channel = 10, 30
        mono[22] = 2
        val a = assertNotNull(Wav.parse(mono))
        assertEquals(2, a.samples.size)
        assertEquals(10 / 32768f, a.samples[0])
        assertEquals(30 / 32768f, a.samples[1])
    }

    @Test fun aNon16BitFileIsNull() {
        val b = Wav.encode(shortArrayOf(1, 2), 16000)
        b[34] = 8 // bits per sample
        assertNull(Wav.parse(b))
    }

    @Test fun aTruncatedDataChunkIsReadAsFarAsItGoes() {
        val b = Wav.encode(shortArrayOf(1, 2, 3, 4), 16000)
        val a = assertNotNull(Wav.parse(b.copyOf(44 + 4)))
        assertEquals(2, a.samples.size)
    }
}

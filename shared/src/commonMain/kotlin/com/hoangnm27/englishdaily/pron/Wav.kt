package com.hoangnm27.englishdaily.pron

/** 16-bit PCM WAV reading and writing on bytes (the TTS engine writes WAV; the recorder writes it for playback). */
object Wav {
    class Audio(val samples: FloatArray, val sampleRate: Int)

    private fun ByteArray.u8(i: Int) = this[i].toInt() and 0xff
    private fun ByteArray.i16(i: Int) = (u8(i) or (u8(i + 1) shl 8)).toShort().toInt()
    private fun ByteArray.i32(i: Int) = u8(i) or (u8(i + 1) shl 8) or (u8(i + 2) shl 16) or (u8(i + 3) shl 24)

    /** The first channel of a 16-bit PCM WAV as floats in -1..1, or null when [b] is not one. */
    fun parse(b: ByteArray): Audio? = runCatching {
        if (b.i32(0) != 0x46464952) return null // "RIFF"
        var pos = 12
        var rate = 16000; var channels = 1; var bits = 16
        while (pos + 8 <= b.size) {
            val id = b.i32(pos); val len = b.i32(pos + 4)
            if (id == 0x20746d66) { // "fmt "
                channels = b.i16(pos + 10); rate = b.i32(pos + 12); bits = b.i16(pos + 22)
            } else if (id == 0x61746164) { // "data"
                if (bits != 16) return null
                val end = minOf(b.size, pos + 8 + len)
                val n = (end - pos - 8) / (2 * channels)
                val out = FloatArray(n) { i -> b.i16(pos + 8 + i * 2 * channels) / 32768f }
                return Audio(out, rate)
            }
            pos += 8 + len + (len and 1)
        }
        null
    }.getOrNull()

    /** A mono 16-bit PCM WAV with a 44-byte header. */
    fun encode(pcm: ShortArray, sampleRate: Int): ByteArray {
        val data = pcm.size * 2
        val b = ByteArray(44 + data)
        var p = 0
        fun i32(v: Int) { for (k in 0..3) b[p++] = (v shr (8 * k)).toByte() }
        fun i16(v: Int) { for (k in 0..1) b[p++] = (v shr (8 * k)).toByte() }
        i32(0x46464952); i32(36 + data); i32(0x45564157) // RIFF, size, WAVE
        i32(0x20746d66); i32(16); i16(1); i16(1); i32(sampleRate); i32(sampleRate * 2); i16(2); i16(16)
        i32(0x61746164); i32(data)
        for (s in pcm) i16(s.toInt())
        return b
    }
}

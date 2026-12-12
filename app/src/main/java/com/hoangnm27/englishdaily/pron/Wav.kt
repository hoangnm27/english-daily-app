package com.hoangnm27.englishdaily.pron

import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** 16-bit PCM WAV reading and writing (the TTS engine writes WAV; the recorder writes it for playback). */
object Wav {
    class Audio(val samples: FloatArray, val sampleRate: Int)

    fun read(file: File): Audio? = runCatching {
        val b = ByteBuffer.wrap(file.readBytes()).order(ByteOrder.LITTLE_ENDIAN)
        if (b.getInt(0) != 0x46464952) return null // "RIFF"
        var pos = 12
        var rate = 16000; var channels = 1; var bits = 16
        while (pos + 8 <= b.limit()) {
            val id = b.getInt(pos); val len = b.getInt(pos + 4)
            if (id == 0x20746d66) { // "fmt "
                channels = b.getShort(pos + 10).toInt(); rate = b.getInt(pos + 12); bits = b.getShort(pos + 22).toInt()
            } else if (id == 0x61746164) { // "data"
                if (bits != 16) return null
                val end = minOf(b.limit(), pos + 8 + len)
                val n = (end - pos - 8) / (2 * channels)
                val out = FloatArray(n) { i -> b.getShort(pos + 8 + i * 2 * channels) / 32768f }
                return Audio(out, rate)
            }
            pos += 8 + len + (len and 1)
        }
        null
    }.getOrNull()

    fun write(file: File, pcm: ShortArray, sampleRate: Int) {
        val data = pcm.size * 2
        val b = ByteBuffer.allocate(44 + data).order(ByteOrder.LITTLE_ENDIAN)
        b.putInt(0x46464952).putInt(36 + data).putInt(0x45564157) // RIFF, size, WAVE
        b.putInt(0x20746d66).putInt(16).putShort(1).putShort(1).putInt(sampleRate).putInt(sampleRate * 2).putShort(2).putShort(16)
        b.putInt(0x61746164).putInt(data)
        for (s in pcm) b.putShort(s)
        file.writeBytes(b.array())
    }
}

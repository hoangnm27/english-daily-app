package com.hoangnm27.englishdaily.pron

import kotlin.math.abs
import kotlin.math.sqrt

/** The pure side of recording for the phoneme model (16 kHz mono PCM): trimming, a loudness check and the normalization. */
object PcmAudio {
    const val RATE = 16000

    /** Cuts leading and trailing silence, keeping a short margin, so alignment starts at the speech. */
    fun trim(pcm: ShortArray, margin: Int = RATE / 10): ShortArray {
        if (pcm.isEmpty()) return pcm
        val win = RATE / 50
        var peak = 0
        for (s in pcm) if (abs(s.toInt()) > peak) peak = abs(s.toInt())
        val gate = maxOf(300, peak / 12)
        fun loud(i: Int): Boolean {
            var m = 0
            for (j in i until minOf(pcm.size, i + win)) m = maxOf(m, abs(pcm[j].toInt()))
            return m > gate
        }
        var a = 0
        while (a < pcm.size && !loud(a)) a += win
        var b = pcm.size - win
        while (b > a && !loud(b)) b -= win
        if (a >= pcm.size) return ShortArray(0)
        return pcm.copyOfRange(maxOf(0, a - margin), minOf(pcm.size, b + win + margin))
    }

    /**
     * True when the loudest part is under about -24 dBFS. Speech close to a phone microphone peaks far
     * above that; quieter input is room noise or a distant voice, and scoring it gives meaningless results.
     */
    fun tooQuiet(pcm: ShortArray): Boolean {
        var peak = 0
        for (s in pcm) { val v = abs(s.toInt()); if (v > peak) peak = v }
        return peak < 2000
    }

    /** Zero-mean, unit-variance float samples, the normalization the wav2vec2 model was trained with. */
    fun normalize(pcm: ShortArray): FloatArray {
        val x = FloatArray(pcm.size) { pcm[it] / 32768f }
        if (x.isEmpty()) return x
        val mean = x.average().toFloat()
        var v = 0.0
        for (s in x) v += (s - mean) * (s - mean).toDouble()
        val std = (sqrt(v / x.size) + 1e-7).toFloat()
        for (i in x.indices) x[i] = (x[i] - mean) / std
        return x
    }
}

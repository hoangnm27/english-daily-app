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

    /** The largest absolute sample. */
    fun peak(pcm: ShortArray): Int {
        var p = 0
        for (s in pcm) { val v = abs(s.toInt()); if (v > p) p = v }
        return p
    }

    /** The RMS of the loudest [windowMs] stretch of [pcm] (the whole take when it is shorter), in 16-bit sample units. */
    fun loudestWindowRms(pcm: ShortArray, windowMs: Int = 200): Int {
        if (pcm.isEmpty()) return 0
        val win = minOf(pcm.size, RATE * windowMs / 1000)
        var best = 0.0
        var i = 0
        while (i < pcm.size) {
            val end = minOf(pcm.size, i + win)
            var e = 0.0
            for (j in i until end) e += pcm[j].toDouble() * pcm[j]
            val rms = sqrt(e / (end - i))
            if (end - i == win && rms > best) best = rms
            i += win
        }
        return best.toInt()
    }

    /**
     * Room noise level of the iOS capture: a take whose loudest 200 ms stretch has an RMS under 600 (about -35 dBFS). The
     * peak rule of [tooQuiet] (2000, -24 dBFS) assumes speech has a crest factor of about 3 to 4, so it is a loudest-window RMS
     * of about 500 to 700; a take of room noise with one loud click, or a room that the iPad's automatic gain lifted, has a peak
     * over 2000 and an RMS far below that. Used by the iOS capture only, so Android keeps the peak rule alone.
     */
    const val ROOM_NOISE_RMS = 600

    fun roomNoiseOnly(pcm: ShortArray): Boolean = loudestWindowRms(pcm) < ROOM_NOISE_RMS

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

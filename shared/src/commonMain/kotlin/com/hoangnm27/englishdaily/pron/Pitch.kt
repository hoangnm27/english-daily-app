package com.hoangnm27.englishdaily.pron

import kotlin.math.ln
import kotlin.math.sqrt

/**
 * Intonation: the pitch (F0) contour of a recording, and how closely the learner's melody follows the
 * reference. Pitch is found with the YIN algorithm (de Cheveigne and Kawahara, 2002), written here so
 * no GPL library is needed.
 */
object Pitch {
    const val MIN_HZ = 70f
    const val MAX_HZ = 400f

    /** F0 in Hz every [hopMs] milliseconds; 0 for unvoiced frames. */
    fun contour(x: FloatArray, sampleRate: Int, hopMs: Int = 10, threshold: Float = 0.15f): FloatArray {
        val tauMin = (sampleRate / MAX_HZ).toInt()
        val tauMax = (sampleRate / MIN_HZ).toInt()
        val w = tauMax + 1
        val hop = sampleRate * hopMs / 1000
        if (x.size < w + tauMax) return FloatArray(0)
        val frames = (x.size - w - tauMax) / hop + 1
        val d = FloatArray(tauMax + 1)
        // Silence gate: frames much quieter than the loudest part are unvoiced.
        var peak = 0f
        for (v in x) if (kotlin.math.abs(v) > peak) peak = kotlin.math.abs(v)
        val gate = peak * 0.05f
        return FloatArray(frames) { f ->
            val start = f * hop
            var energy = 0f
            for (j in 0 until w) energy += x[start + j] * x[start + j]
            if (sqrt(energy / w) < gate) return@FloatArray 0f
            for (tau in 1..tauMax) {
                var s = 0f
                for (j in 0 until w) { val dv = x[start + j] - x[start + j + tau]; s += dv * dv }
                d[tau] = s
            }
            // Cumulative mean normalized difference, then the first dip under the threshold.
            var running = 0f
            d[0] = 1f
            for (tau in 1..tauMax) { running += d[tau]; d[tau] = if (running > 0f) d[tau] * tau / running else 1f }
            var tau = tauMin
            while (tau <= tauMax) {
                if (d[tau] < threshold) {
                    while (tau + 1 <= tauMax && d[tau + 1] < d[tau]) tau++
                    break
                }
                tau++
            }
            if (tau > tauMax) 0f else {
                // Parabolic interpolation around the dip for sub-sample accuracy.
                val better = if (tau in 1 until tauMax) {
                    val a = d[tau - 1]; val b = d[tau]; val c = d[tau + 1]
                    val den = a + c - 2 * b
                    if (den != 0f) tau + (a - c) / (2 * den) else tau.toFloat()
                } else tau.toFloat()
                sampleRate / better
            }
        }
    }

    /** Removes single-frame jumps (octave errors) with a 5-frame median over voiced frames. */
    fun smooth(f0: FloatArray): FloatArray = FloatArray(f0.size) { i ->
        if (f0[i] == 0f) 0f else {
            val win = (maxOf(0, i - 2)..minOf(f0.size - 1, i + 2)).map { f0[it] }.filter { it > 0f }.sorted()
            win[win.size / 2]
        }
    }

    /**
     * The voiced part of a contour in semitones around the speaker's own median, resampled to [points]
     * values. This removes voice height (a child, a man) and speaking speed, and keeps only the melody.
     */
    fun shape(f0: FloatArray, points: Int = 40): FloatArray? {
        val voiced = f0.filter { it > 0f }
        if (voiced.size < 8) return null
        val med = voiced.sorted()[voiced.size / 2]
        val st = voiced.map { (12 * ln(it / med) / ln(2f)) }
        return FloatArray(points) { i ->
            val pos = i * (st.size - 1).toFloat() / (points - 1)
            val lo = pos.toInt(); val hi = minOf(lo + 1, st.size - 1)
            st[lo] + (st[hi] - st[lo]) * (pos - lo)
        }
    }

    /** 0-100 similarity of two melodies: Pearson correlation of their shapes, mapped from [0, 1]. */
    fun similarity(a: FloatArray, b: FloatArray): Int {
        val n = minOf(a.size, b.size)
        if (n < 3) return 0
        val ma = a.take(n).average(); val mb = b.take(n).average()
        var num = 0.0; var da = 0.0; var db = 0.0
        for (i in 0 until n) { val x = a[i] - ma; val y = b[i] - mb; num += x * y; da += x * x; db += y * y }
        if (da == 0.0 || db == 0.0) return 0
        val r = num / sqrt(da * db)
        return (r.coerceIn(0.0, 1.0) * 100).toInt()
    }

    /** End of the sentence: rising (a yes/no question) or falling (a statement), from the last voiced quarter. */
    fun endsRising(shape: FloatArray): Boolean {
        val q = shape.size / 4
        val tail = shape.copyOfRange(shape.size - q, shape.size)
        val before = shape.copyOfRange(shape.size - 2 * q, shape.size - q)
        return tail.average() - before.average() > 1.0
    }
}

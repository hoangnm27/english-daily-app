package com.hoangnm27.englishdaily.pron

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import kotlin.coroutines.coroutineContext
import kotlin.math.sqrt

/**
 * Raw 16 kHz mono microphone capture, the input the phoneme model expects. The caller checks the
 * RECORD_AUDIO permission first.
 */
class PcmRecorder {
    private val _level = MutableStateFlow(0f)
    /** Input loudness 0..1 for the on-screen meter. */
    val level: StateFlow<Float> = _level.asStateFlow()
    @Volatile private var stopRequested = false

    fun stop() { stopRequested = true }

    /** Records until [stop] or [maxSeconds]; returns the samples, or null if the microphone could not open. */
    @SuppressLint("MissingPermission")
    suspend fun record(maxSeconds: Int = 12): ShortArray? = withContext(Dispatchers.IO) {
        stopRequested = false
        val min = AudioRecord.getMinBufferSize(RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
        if (min <= 0) return@withContext null
        val rec = runCatching {
            AudioRecord(MediaRecorder.AudioSource.VOICE_RECOGNITION, RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, min * 4)
        }.getOrNull() ?: return@withContext null
        if (rec.state != AudioRecord.STATE_INITIALIZED) { rec.release(); return@withContext null }
        val out = ShortArray(RATE * maxSeconds)
        var n = 0
        val buf = ShortArray(RATE / 20)
        try {
            rec.startRecording()
            while (!stopRequested && n < out.size && coroutineContext.isActive) {
                val r = rec.read(buf, 0, minOf(buf.size, out.size - n))
                if (r <= 0) break
                System.arraycopy(buf, 0, out, n, r)
                n += r
                var e = 0.0
                for (i in 0 until r) e += buf[i] * buf[i].toDouble()
                _level.value = (sqrt(e / r) / 6000.0).toFloat().coerceIn(0f, 1f)
            }
        } finally {
            runCatching { rec.stop() }
            rec.release()
            _level.value = 0f
        }
        out.copyOf(n)
    }

    companion object {
        const val RATE = 16000

        /** Cuts leading and trailing silence, keeping a short margin, so alignment starts at the speech. */
        fun trim(pcm: ShortArray, margin: Int = RATE / 10): ShortArray {
            if (pcm.isEmpty()) return pcm
            val win = RATE / 50
            var peak = 0
            for (s in pcm) if (kotlin.math.abs(s.toInt()) > peak) peak = kotlin.math.abs(s.toInt())
            val gate = maxOf(300, peak / 12)
            fun loud(i: Int): Boolean {
                var m = 0
                for (j in i until minOf(pcm.size, i + win)) m = maxOf(m, kotlin.math.abs(pcm[j].toInt()))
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
            for (s in pcm) { val v = kotlin.math.abs(s.toInt()); if (v > peak) peak = v }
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
}

package com.hoangnm27.englishdaily.pron

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import com.hoangnm27.englishdaily.ui.platform.PcmCapture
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
class PcmRecorder : PcmCapture {
    private val _level = MutableStateFlow(0f)
    /** Input loudness 0..1 for the on-screen meter. */
    override val level: StateFlow<Float> = _level.asStateFlow()
    @Volatile private var stopRequested = false

    override fun stop() { stopRequested = true }

    /** Records until [stop] or [maxSeconds]; returns the samples, or null if the microphone could not open. */
    @SuppressLint("MissingPermission")
    override suspend fun record(maxSeconds: Int): ShortArray? = withContext(Dispatchers.IO) {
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
        const val RATE = PcmAudio.RATE

        /** Cuts leading and trailing silence, keeping a short margin, so alignment starts at the speech. */
        fun trim(pcm: ShortArray, margin: Int = RATE / 10): ShortArray = PcmAudio.trim(pcm, margin)

        /** True when the loudest part is under about -24 dBFS (room noise or a distant voice). */
        fun tooQuiet(pcm: ShortArray): Boolean = PcmAudio.tooQuiet(pcm)

        /** Zero-mean, unit-variance float samples, the normalization the wav2vec2 model was trained with. */
        fun normalize(pcm: ShortArray): FloatArray = PcmAudio.normalize(pcm)
    }
}

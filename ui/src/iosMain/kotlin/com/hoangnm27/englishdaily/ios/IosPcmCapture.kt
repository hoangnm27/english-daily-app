package com.hoangnm27.englishdaily.ios

import com.hoangnm27.englishdaily.pron.PcmAudio
import com.hoangnm27.englishdaily.pron.Wav
import com.hoangnm27.englishdaily.ui.platform.PcmCapture
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import platform.AVFAudio.AVAudioQualityHigh
import platform.AVFAudio.AVAudioRecorder
import platform.AVFAudio.AVEncoderAudioQualityKey
import platform.AVFAudio.AVFormatIDKey
import platform.AVFAudio.AVLinearPCMBitDepthKey
import platform.AVFAudio.AVLinearPCMIsBigEndianKey
import platform.AVFAudio.AVLinearPCMIsFloatKey
import platform.AVFAudio.AVNumberOfChannelsKey
import platform.AVFAudio.AVSampleRateKey
import platform.CoreAudioTypes.kAudioFormatLinearPCM
import platform.Foundation.NSCachesDirectory
import platform.Foundation.NSData
import platform.Foundation.NSSearchPathForDirectoriesInDomains
import platform.Foundation.NSURL
import platform.Foundation.NSUserDomainMask
import platform.Foundation.dataWithContentsOfFile
import kotlin.coroutines.coroutineContext
import kotlin.math.pow

/**
 * 16 kHz mono 16-bit capture for the phoneme model, with a level meter: an AVAudioRecorder writing a LinearPCM WAV
 * (so the samples need no resampling) with metering on. The caller has the microphone permission.
 */
@OptIn(ExperimentalForeignApi::class)
class IosPcmCapture(private val log: ((String) -> Unit)? = null) : PcmCapture {
    private val _level = MutableStateFlow(0f)
    override val level: StateFlow<Float> = _level.asStateFlow()
    private var stopRequested = false

    private val path: String by lazy {
        val caches = NSSearchPathForDirectoriesInDomains(NSCachesDirectory, NSUserDomainMask, true).first() as String
        "$caches/pronlab_capture.wav"
    }

    override fun stop() { stopRequested = true }

    override suspend fun record(maxSeconds: Int): ShortArray? = withContext(Dispatchers.Default) {
        stopRequested = false
        IosStorage.delete(path)
        IosAudioSession.record()
        val settings = mapOf<Any?, Any?>(
            AVFormatIDKey to kAudioFormatLinearPCM.toInt(),
            AVSampleRateKey to PcmAudio.RATE.toDouble(),
            AVNumberOfChannelsKey to 1,
            AVLinearPCMBitDepthKey to 16,
            AVLinearPCMIsFloatKey to false,
            AVLinearPCMIsBigEndianKey to false,
            AVEncoderAudioQualityKey to AVAudioQualityHigh.toInt(),
        )
        val rec = AVAudioRecorder(uRL = NSURL.fileURLWithPath(path), settings = settings, error = null) ?: return@withContext null
        rec.meteringEnabled = true
        if (!rec.record()) { IosAudioSession.playback(); return@withContext null }
        try {
            var waited = 0
            while (!stopRequested && waited < maxSeconds * 1000 && coroutineContext.isActive) {
                delay(METER_MS)
                waited += METER_MS.toInt()
                rec.updateMeters()
                // Average power is dBFS; the Android meter is rms / 6000 of 16-bit samples, so 1.0 is about -14.7 dBFS.
                val rms = 10.0.pow(rec.averagePowerForChannel(0u).toDouble() / 20.0) * 32768.0
                _level.value = (rms / 6000.0).toFloat().coerceIn(0f, 1f)
            }
        } finally {
            rec.stop()
            _level.value = 0f
            IosAudioSession.playback()
        }
        val bytes = NSData.dataWithContentsOfFile(path)?.toByteArray()
        IosStorage.delete(path)
        val audio = bytes?.let { Wav.parse(it) } ?: return@withContext null
        if (audio.sampleRate != PcmAudio.RATE) return@withContext null
        val pcm = ShortArray(audio.samples.size) { (audio.samples[it] * 32767f).toInt().coerceIn(-32768, 32767).toShort() }
        // The Wav reader gives samples / 32768 and this gives them back times 32767, so the scale is the Android one (16-bit units).
        // Room noise is not speech: an empty take shows the screen's "too quiet" message instead of a score (see PcmAudio.ROOM_NOISE_RMS).
        val noise = PcmAudio.roomNoiseOnly(pcm)
        log?.invoke("pron capture ${pcm.size / PcmAudio.RATE.toFloat()} s peak=${PcmAudio.peak(pcm)} rms200=${PcmAudio.loudestWindowRms(pcm)} roomNoise=$noise")
        if (noise) ShortArray(0) else pcm
    }

    private companion object { const val METER_MS = 50L }
}

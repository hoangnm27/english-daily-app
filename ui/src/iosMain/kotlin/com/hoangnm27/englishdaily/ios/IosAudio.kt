package com.hoangnm27.englishdaily.ios

import com.hoangnm27.englishdaily.ui.platform.AudioClips
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import platform.AVFAudio.AVAudioPlayer
import platform.AVFAudio.AVAudioPlayerDelegateProtocol
import platform.AVFAudio.AVAudioSession
import platform.AVFAudio.AVAudioSessionCategoryOptionAllowBluetoothA2DP
import platform.AVFAudio.AVAudioSessionCategoryOptionDefaultToSpeaker
import platform.AVFAudio.AVAudioSessionCategoryPlayAndRecord
import platform.AVFAudio.AVAudioSessionCategoryPlayback
import platform.AVFAudio.AVAudioSessionModeDefault
import platform.AVFAudio.setActive
import platform.Foundation.NSCachesDirectory
import platform.Foundation.NSData
import platform.Foundation.NSFileManager
import platform.Foundation.NSSearchPathForDirectoriesInDomains
import platform.Foundation.NSURL
import platform.Foundation.NSUserDomainMask
import platform.Foundation.dataWithContentsOfURL
import platform.Foundation.writeToFile
import platform.darwin.NSObject

/**
 * The app's one audio session. Playback by default, so voice and clips play with the ring/silent switch on, as other
 * learning apps do; play-and-record while the mic listens or records, routed to the speaker, not the earpiece.
 */
@OptIn(ExperimentalForeignApi::class)
object IosAudioSession {
    private var mode = 0 // 0 unset, 1 playback, 2 record
    fun playback() {
        if (mode == 1) return
        val s = AVAudioSession.sharedInstance()
        s.setCategory(AVAudioSessionCategoryPlayback, null)
        s.setActive(true, null)
        mode = 1
    }
    fun record() {
        if (mode == 2) return
        val s = AVAudioSession.sharedInstance()
        s.setCategory(
            AVAudioSessionCategoryPlayAndRecord, AVAudioSessionModeDefault,
            AVAudioSessionCategoryOptionDefaultToSpeaker or AVAudioSessionCategoryOptionAllowBluetoothA2DP, null,
        )
        s.setActive(true, null)
        mode = 2
    }
}

/** The human-voice clips in the bundle and Tatoeba sentence audio (downloaded once into Caches), as on Android. */
@OptIn(ExperimentalForeignApi::class)
class IosAudio : AudioClips {
    private var player: AVAudioPlayer? = null
    private var onFinish: (() -> Unit)? = null
    private val _playing = MutableStateFlow(false)
    override val playing: StateFlow<Boolean> = _playing.asStateFlow()

    // AVAudioPlayer's delegate is weak: this property keeps it alive.
    private val delegate = object : NSObject(), AVAudioPlayerDelegateProtocol {
        override fun audioPlayerDidFinishPlaying(player: AVAudioPlayer, successfully: Boolean) {
            val cb = onFinish
            onFinish = null
            _playing.value = false
            cb?.invoke()
        }
    }

    private fun play(path: String, onDone: () -> Unit): Boolean {
        stop()
        IosAudioSession.playback()
        val p = AVAudioPlayer(contentsOfURL = NSURL.fileURLWithPath(path), error = null) ?: return false
        p.delegate = delegate
        onFinish = onDone
        player = p
        return p.play().also { _playing.value = it }
    }

    override fun playAsset(path: String, onDone: () -> Unit) {
        if (!play(IosStorage.bundlePath(path), onDone)) onDone()
    }

    override suspend fun playTatoeba(enId: Long, onDone: () -> Unit): Boolean {
        val dir = (NSSearchPathForDirectoriesInDomains(NSCachesDirectory, NSUserDomainMask, true).first() as String) + "/tatoeba"
        val file = "$dir/$enId.mp3"
        val fm = NSFileManager.defaultManager
        if (!fm.fileExistsAtPath(file)) {
            val ok = withContext(Dispatchers.IO) {
                fm.createDirectoryAtPath(dir, true, null, null)
                val data = NSURL.URLWithString("https://audio.tatoeba.org/sentences/eng/$enId.mp3")?.let { NSData.dataWithContentsOfURL(it) }
                data != null && data.length > 1000u && data.writeToFile(file, true)
            }
            if (!ok) return false
        }
        return play(file, onDone).also { if (!it) IosStorage.delete(file) }
    }

    override fun playFile(path: String, onDone: () -> Unit): Boolean = play(path, onDone)

    override fun stop() {
        player?.stop()
        player = null
        onFinish = null
        _playing.value = false
    }
}

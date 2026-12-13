package com.hoangnm27.englishdaily.core

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/**
 * Plays human recordings: bundled assets (accent pack) and Tatoeba sentence audio, which is downloaded once
 * into private storage and played offline afterwards. One clip at a time.
 */
class AudioPlayer(private val context: Context) : com.hoangnm27.englishdaily.ui.platform.AudioClips {
    private var player: MediaPlayer? = null
    private val _playing = kotlinx.coroutines.flow.MutableStateFlow(false)
    override val playing: kotlinx.coroutines.flow.StateFlow<Boolean> = _playing
    private val cacheDir = File(context.filesDir, "audio/tatoeba").apply { mkdirs() }

    override fun stop() {
        player?.runCatching { stop(); release() }
        player = null
        _playing.value = false
    }

    override fun playAsset(path: String, onDone: () -> Unit) {
        stop()
        runCatching {
            context.assets.openFd(path).use { fd ->
                player = newPlayer(onDone).apply {
                    setDataSource(fd.fileDescriptor, fd.startOffset, fd.length)
                    prepare(); start()
                }
                _playing.value = true
            }
        }.onFailure { onDone() }
    }

    /** Plays the learner's own recording (Phòng phát âm) from [path]. */
    override fun playFile(path: String, onDone: () -> Unit): Boolean {
        stop()
        return runCatching {
            player = newPlayer(onDone).apply { setDataSource(path); prepare(); start() }
            _playing.value = true
            true
        }.getOrElse { false }
    }

    fun cached(enId: Long): File = File(cacheDir, "$enId.mp3")

    /** Plays a Tatoeba recording; downloads it first if needed. Returns false when it cannot be played (offline). */
    override suspend fun playTatoeba(enId: Long, onDone: () -> Unit): Boolean {
        val f = cached(enId)
        if (!f.exists() && !download(enId, f)) return false
        stop()
        return runCatching {
            player = newPlayer(onDone).apply { setDataSource(f.absolutePath); prepare(); start() }
            _playing.value = true
            true
        }.getOrElse { f.delete(); false }
    }

    private suspend fun download(enId: Long, dest: File): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val c = URL("https://audio.tatoeba.org/sentences/eng/$enId.mp3").openConnection() as HttpURLConnection
            c.connectTimeout = 8000; c.readTimeout = 15000
            c.setRequestProperty("User-Agent", "BiKidsEnglish/1.6 (Android)")
            try {
                if (c.responseCode != 200) return@runCatching false
                val tmp = File(dest.parentFile, dest.name + ".part")
                c.inputStream.use { input -> tmp.outputStream().use { input.copyTo(it) } }
                tmp.renameTo(dest)
            } finally {
                c.disconnect()
            }
        }.getOrDefault(false)
    }

    private fun newPlayer(onDone: () -> Unit) = MediaPlayer().apply {
        setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
        setOnCompletionListener { _playing.value = false; onDone() }
    }
}

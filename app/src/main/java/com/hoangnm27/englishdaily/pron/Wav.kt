package com.hoangnm27.englishdaily.pron

import java.io.File

/** File wrappers around the common [Wav] bytes functions (3.22.0 callers keep `Wav.read(file)` and `Wav.write(file, ...)`). */
fun Wav.read(file: File): Wav.Audio? = runCatching { parse(file.readBytes()) }.getOrNull()

fun Wav.write(file: File, pcm: ShortArray, sampleRate: Int) { file.writeBytes(encode(pcm, sampleRate)) }

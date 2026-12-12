package com.hoangnm27.englishdaily.core

import java.io.ByteArrayOutputStream
import java.io.InputStream

/**
 * Reads [input] to the end, but never holds more than [max] bytes: it stops one byte past the cap and returns null,
 * so a file of any size costs at most [max] + 1 bytes of memory. Returns the bytes when the stream is within the cap.
 */
fun readCapped(input: InputStream, max: Long): ByteArray? {
    val out = ByteArrayOutputStream()
    val buf = ByteArray(64 * 1024)
    var total = 0L
    while (true) {
        val n = input.read(buf)
        if (n < 0) break
        total += n
        if (total > max) return null
        out.write(buf, 0, n)
    }
    return out.toByteArray()
}

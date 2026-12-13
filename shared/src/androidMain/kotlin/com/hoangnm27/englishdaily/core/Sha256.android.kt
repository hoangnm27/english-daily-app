package com.hoangnm27.englishdaily.core

import java.security.MessageDigest

actual class Sha256 actual constructor() {
    private val md = MessageDigest.getInstance("SHA-256")

    actual fun update(bytes: ByteArray, offset: Int, length: Int) = md.update(bytes, offset, length)

    actual fun hex(): String = md.digest().joinToString("") { "%02x".format(it) }
}

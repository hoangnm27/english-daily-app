package com.hoangnm27.englishdaily.core

/**
 * Incremental SHA-256: [update] any number of times, then [hex] once (lower-case hex digest). One instance hashes one
 * message; [hex] ends it. The JVM actual is MessageDigest, the iOS actual is CoreCrypto.
 */
expect class Sha256() {
    fun update(bytes: ByteArray, offset: Int, length: Int)
    fun hex(): String
}

fun Sha256.update(bytes: ByteArray) = update(bytes, 0, bytes.size)

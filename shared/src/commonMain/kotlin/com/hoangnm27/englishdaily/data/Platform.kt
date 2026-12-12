package com.hoangnm27.englishdaily.data

import okio.FileSystem

/** The platform file system (okio). */
expect val systemFileSystem: FileSystem

/** [n] bytes from the platform's cryptographic random source. */
expect fun secureRandomBytes(n: Int): ByteArray

/** PBKDF2 with HMAC-SHA256, as used for the parent PIN. */
expect fun pbkdf2HmacSha256(password: ByteArray, salt: ByteArray, rounds: Int, keyBytes: Int): ByteArray

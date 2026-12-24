package com.hoangnm27.englishdaily.core

import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.UByteVar
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.alloc
import kotlinx.cinterop.allocArray
import kotlinx.cinterop.convert
import kotlinx.cinterop.free
import kotlinx.cinterop.get
import kotlinx.cinterop.nativeHeap
import kotlinx.cinterop.ptr
import kotlinx.cinterop.usePinned
import platform.CoreCrypto.CC_SHA256_CTX
import platform.CoreCrypto.CC_SHA256_DIGEST_LENGTH
import platform.CoreCrypto.CC_SHA256_Final
import platform.CoreCrypto.CC_SHA256_Init
import platform.CoreCrypto.CC_SHA256_Update

@OptIn(ExperimentalForeignApi::class)
actual class Sha256 actual constructor() {
    // Native memory: freed by hex(). A Sha256 that is dropped without hex() leaks these 104 bytes, nothing more.
    private val ctx = nativeHeap.alloc<CC_SHA256_CTX>().also { CC_SHA256_Init(it.ptr) }

    actual fun update(bytes: ByteArray, offset: Int, length: Int) {
        if (length == 0) return
        bytes.usePinned { CC_SHA256_Update(ctx.ptr, it.addressOf(offset), length.convert()) }
    }

    actual fun hex(): String {
        val out = nativeHeap.allocArray<UByteVar>(CC_SHA256_DIGEST_LENGTH)
        try {
            CC_SHA256_Final(out, ctx.ptr)
            return (0 until CC_SHA256_DIGEST_LENGTH).joinToString("") { out[it].toString(16).padStart(2, '0') }
        } finally {
            nativeHeap.free(out)
            nativeHeap.free(ctx)
        }
    }
}

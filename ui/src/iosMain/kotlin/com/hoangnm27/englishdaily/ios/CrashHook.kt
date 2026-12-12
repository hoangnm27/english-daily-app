package com.hoangnm27.englishdaily.ios

import kotlinx.cinterop.ExperimentalForeignApi
import platform.Foundation.NSDate
import platform.Foundation.NSString
import platform.Foundation.NSUTF8StringEncoding
import platform.Foundation.create
import platform.Foundation.writeToFile

/**
 * Writes an uncaught Kotlin exception to Application Support/BiKid/crash.txt before the app ends, for the
 * "Gửi nhật ký lỗi" row in Settings. Native crashes bypass it: the phone's own crash report covers those.
 */
@OptIn(ExperimentalForeignApi::class, kotlin.experimental.ExperimentalNativeApi::class, kotlinx.cinterop.BetaInteropApi::class)
object CrashHook {
    val file: String get() = IosStorage.dir + "/crash.txt"

    fun install(version: String) {
        val previous = setUnhandledExceptionHook { t ->
            val text = "BiKid's English $version (iOS)\n${NSDate()}\n${t.stackTraceToString()}"
            NSString.create(string = text).writeToFile(file, true, NSUTF8StringEncoding, null)
        }
        @Suppress("UNUSED_VARIABLE") val unused = previous
    }
}

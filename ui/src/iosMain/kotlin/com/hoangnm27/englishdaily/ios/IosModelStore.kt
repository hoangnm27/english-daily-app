package com.hoangnm27.englishdaily.ios

import com.hoangnm27.englishdaily.core.ModelFiles
import com.hoangnm27.englishdaily.core.ModelPin
import com.hoangnm27.englishdaily.core.OkioModelFiles
import kotlinx.cinterop.ExperimentalForeignApi
import okio.FileSystem
import platform.Foundation.NSFileManager
import platform.Foundation.NSFileProtectionCompleteUntilFirstUserAuthentication
import platform.Foundation.NSFileProtectionKey
import platform.Foundation.NSNumber
import platform.Foundation.NSURL
import platform.Foundation.NSURLIsExcludedFromBackupKey
import platform.Foundation.NSURLVolumeAvailableCapacityForImportantUsageKey

/**
 * Okio files plus the two things the iOS model store promises: the finished model is left out of iCloud backup and
 * has file protection "complete until first user authentication". Both are set again on every file that arrives by a
 * rename (a flag on the folder alone does not cover a file moved in).
 */
@OptIn(ExperimentalForeignApi::class)
class IosModelFiles(private val inner: ModelFiles = OkioModelFiles(FileSystem.SYSTEM)) : ModelFiles by inner {
    override fun rename(from: String, to: String): Boolean {
        val ok = inner.rename(from, to)
        if (ok) IosModelStore.protect(to)
        return ok
    }
}

/** Where the iOS app keeps its downloaded model: Application Support/BiKid/models. */
@OptIn(ExperimentalForeignApi::class)
object IosModelStore {
    val dir: String by lazy {
        val d = IosStorage.dir + "/models"
        NSFileManager.defaultManager.createDirectoryAtPath(
            d, true, mapOf<Any?, Any?>(NSFileProtectionKey to NSFileProtectionCompleteUntilFirstUserAuthentication), null,
        )
        protect(d)
        d
    }

    val files: ModelFiles by lazy { IosModelFiles() }

    fun modelPath(pin: ModelPin) = "$dir/${pin.fileName}"
    fun partPath(pin: ModelPin) = "$dir/${pin.fileName}.part"
    fun resumePath(pin: ModelPin) = "$dir/${pin.fileName}.resume"

    /** Backup exclusion and file protection for one file or folder. */
    fun protect(path: String) {
        NSURL.fileURLWithPath(path).setResourceValue(NSNumber(bool = true), NSURLIsExcludedFromBackupKey, null)
        NSFileManager.defaultManager.setAttributes(
            mapOf<Any?, Any?>(NSFileProtectionKey to NSFileProtectionCompleteUntilFirstUserAuthentication), path, null,
        )
    }

    /** Free bytes the system would let the app use ("important usage"), or Long.MAX_VALUE when it cannot tell. */
    fun freeBytes(): Long {
        val v = NSURL.fileURLWithPath(IosStorage.dir).resourceValuesForKeys(listOf(NSURLVolumeAvailableCapacityForImportantUsageKey), null)
        return (v?.get(NSURLVolumeAvailableCapacityForImportantUsageKey) as? NSNumber)?.longLongValue ?: Long.MAX_VALUE
    }

    /** Bytes the models folder holds now (the model, a part file, resume data). */
    fun usedBytes(): Long {
        val names = NSFileManager.defaultManager.contentsOfDirectoryAtPath(dir, null) ?: return 0L
        return names.sumOf { n ->
            val attrs = NSFileManager.defaultManager.attributesOfItemAtPath("$dir/$n", null)
            (attrs?.get("NSFileSize") as? NSNumber)?.longLongValue ?: 0L
        }
    }

    /** Debug fault `truncate` (plan M2): cuts the last byte off the model, so the next check finds a wrong size. */
    fun truncateForFault(path: String) {
        val size = (NSFileManager.defaultManager.attributesOfItemAtPath(path, null)?.get("NSFileSize") as? NSNumber)?.unsignedLongLongValue ?: return
        if (size < 2u) return
        platform.posix.truncate(path, (size - 1u).toLong())
    }
}

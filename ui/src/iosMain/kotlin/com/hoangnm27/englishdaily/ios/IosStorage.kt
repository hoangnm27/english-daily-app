package com.hoangnm27.englishdaily.ios

import kotlinx.cinterop.ExperimentalForeignApi
import platform.Foundation.NSApplicationSupportDirectory
import platform.Foundation.NSData
import platform.Foundation.dataWithContentsOfFile
import platform.Foundation.NSBundle
import platform.Foundation.NSFileManager
import platform.Foundation.NSNumber
import platform.Foundation.NSSearchPathForDirectoriesInDomains
import platform.Foundation.NSString
import platform.Foundation.NSURL
import platform.Foundation.NSURLIsExcludedFromBackupKey
import platform.Foundation.NSUTF8StringEncoding
import platform.Foundation.NSUserDomainMask
import platform.Foundation.stringWithContentsOfFile

/** Where the iPhone app keeps its files: Application Support/BiKid, left out of iCloud backup. */
@OptIn(ExperimentalForeignApi::class)
object IosStorage {
    val dir: String by lazy {
        val base = NSSearchPathForDirectoriesInDomains(NSApplicationSupportDirectory, NSUserDomainMask, true).first() as String
        val d = "$base/BiKid"
        NSFileManager.defaultManager.createDirectoryAtPath(d, true, null, null)
        NSURL.fileURLWithPath(d).setResourceValue(NSNumber(bool = true), NSURLIsExcludedFromBackupKey, null)
        d
    }

    fun delete(path: String) { NSFileManager.defaultManager.removeItemAtPath(path, null) }

    /** A text file shipped in the app bundle, by its path under the Android assets folder ("content/vocab.json"). */
    fun bundleText(path: String): String {
        val full = NSBundle.mainBundle.resourcePath + "/" + path
        return NSString.stringWithContentsOfFile(full, NSUTF8StringEncoding, null) ?: error("missing in bundle: $path")
    }

    /** The bytes of a file shipped in the app bundle, by its path under the Android assets folder, or null. */
    fun bundleBytes(path: String): ByteArray? {
        val full = bundlePath(path)
        if (!NSFileManager.defaultManager.fileExistsAtPath(full)) return null
        return NSData.dataWithContentsOfFile(full)?.toByteArray()
    }

    fun bundlePath(path: String): String = NSBundle.mainBundle.resourcePath + "/" + path
}

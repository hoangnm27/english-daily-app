package com.hoangnm27.englishdaily.ios

import com.hoangnm27.englishdaily.data.BackupFile
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.useContents
import kotlinx.coroutines.suspendCancellableCoroutine
import platform.CoreGraphics.CGRectMake
import platform.Foundation.NSData
import platform.Foundation.NSFileManager
import platform.Foundation.NSFileSize
import platform.Foundation.NSNumber
import platform.Foundation.NSURL
import platform.Foundation.dataWithContentsOfURL
import platform.Foundation.writeToURL
import platform.UIKit.UIAdaptivePresentationControllerDelegateProtocol
import platform.UIKit.UIApplication
import platform.UIKit.UIDocumentPickerDelegateProtocol
import platform.UIKit.UIDocumentPickerViewController
import platform.UIKit.UIPresentationController
import platform.UIKit.UIScene
import platform.UIKit.UISceneActivationStateForegroundActive
import platform.UIKit.UIViewController
import platform.UIKit.UIWindow
import platform.UIKit.UIWindowScene
import platform.UIKit.popoverPresentationController
import platform.UIKit.presentationController
import platform.UniformTypeIdentifiers.UTTypeData
import platform.UniformTypeIdentifiers.UTTypeJSON
import platform.UniformTypeIdentifiers.UTTypePlainText
import platform.darwin.NSObject
import kotlin.coroutines.resume

/**
 * The system document picker for the backup file, as a suspend call that resumes exactly once: with the chosen file, or
 * with null when the learner cancels or swipes the sheet away. The delegate is held until then.
 */
@OptIn(ExperimentalForeignApi::class)
object IosFilePicker {
    // The picker's delegate is weak: this keeps it alive until the sheet is gone.
    private var held: PickerDelegate? = null

    private class PickerDelegate(private val finish: (NSURL?) -> Unit) :
        NSObject(), UIDocumentPickerDelegateProtocol, UIAdaptivePresentationControllerDelegateProtocol {
        private var done = false
        private fun once(url: NSURL?) {
            if (done) return
            done = true
            held = null
            finish(url)
        }
        override fun documentPicker(controller: UIDocumentPickerViewController, didPickDocumentsAtURLs: List<*>) {
            once(didPickDocumentsAtURLs.firstOrNull() as? NSURL)
        }
        override fun documentPickerWasCancelled(controller: UIDocumentPickerViewController) = once(null)
        // A swipe down on the sheet does not call documentPickerWasCancelled.
        override fun presentationControllerDidDismiss(presentationController: UIPresentationController) = once(null)
    }

    /** The top-most view controller shown in the foreground window scene, which the picker is presented from. */
    private fun top(): UIViewController? {
        val scenes = UIApplication.sharedApplication.connectedScenes.mapNotNull { it as? UIWindowScene }
        val scene = scenes.firstOrNull { (it as UIScene).activationState == UISceneActivationStateForegroundActive } ?: scenes.firstOrNull()
        val windows = scene?.windows?.mapNotNull { it as? UIWindow }.orEmpty()
        var vc = (windows.firstOrNull { it.isKeyWindow() } ?: windows.firstOrNull())?.rootViewController
        while (vc?.presentedViewController != null) vc = vc.presentedViewController
        return vc
    }

    private suspend fun present(make: () -> UIDocumentPickerViewController): NSURL? = suspendCancellableCoroutine { c ->
        val host = top()
        if (host == null) { c.resume(null); return@suspendCancellableCoroutine }
        val d = PickerDelegate { c.resume(it) }
        held = d
        val picker = make()
        picker.delegate = d
        picker.presentationController?.delegate = d
        // On an iPad a picker shown as a popover needs an anchor; the middle of the screen will do.
        picker.popoverPresentationController?.let { pop ->
            pop.sourceView = host.view
            host.view.bounds.useContents { pop.sourceRect = CGRectMake(size.width / 2, size.height / 2, 0.0, 0.0) }
        }
        host.presentViewController(picker, animated = true, completion = null)
    }

    /** Offers [file] (a copy of it) to be saved; true when the learner saved it, false on cancel. */
    suspend fun export(file: NSURL): Boolean =
        present { UIDocumentPickerViewController(forExportingURLs = listOf(file), asCopy = true) } != null

    /** Lets the learner pick a backup file and returns its text, or null when nothing was picked. */
    suspend fun pickText(): Result<String>? {
        val url = present {
            UIDocumentPickerViewController(forOpeningContentTypes = listOfNotNull(UTTypeJSON, UTTypePlainText, UTTypeData))
        } ?: return null
        val scoped = url.startAccessingSecurityScopedResource()
        try {
            // The size is checked from the file attributes before anything is read into memory.
            val size = (NSFileManager.defaultManager.attributesOfItemAtPath(url.path ?: "", null)?.get(NSFileSize) as? NSNumber)?.longLongValue
            if (size != null && !BackupFile.sizeAllowed(size)) return Result.failure(IllegalStateException(BackupFile.UNREADABLE))
            val data = NSData.dataWithContentsOfURL(url) ?: return Result.failure(IllegalStateException(BackupFile.UNREADABLE))
            if (!BackupFile.sizeAllowed(data.length.toLong())) return Result.failure(IllegalStateException(BackupFile.UNREADABLE))
            return Result.success(data.toByteArray().decodeToString())
        } finally {
            if (scoped) url.stopAccessingSecurityScopedResource()
        }
    }

    /** Writes [text] to [file]. */
    fun write(text: String, file: NSURL): Boolean = text.encodeToByteArray().toNSData().writeToURL(file, true)
}

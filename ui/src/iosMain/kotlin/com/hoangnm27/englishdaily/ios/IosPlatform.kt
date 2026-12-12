package com.hoangnm27.englishdaily.ios

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import com.hoangnm27.englishdaily.data.Prefs
import com.hoangnm27.englishdaily.data.PrefsStores
import com.hoangnm27.englishdaily.ui.platform.Features
import com.hoangnm27.englishdaily.ui.platform.MicPermission
import com.hoangnm27.englishdaily.ui.platform.Platform
import com.hoangnm27.englishdaily.ui.platform.Recorder
import com.hoangnm27.englishdaily.ui.platform.SpeechListener
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import platform.Foundation.NSBundle
import platform.Foundation.NSNotificationCenter
import platform.Foundation.NSOperationQueue
import platform.Foundation.NSProcessInfo
import platform.Foundation.NSString
import platform.Foundation.NSURL
import platform.Foundation.NSUTF8StringEncoding
import platform.Foundation.stringWithContentsOfFile
import platform.UIKit.UIAccessibilityIsReduceMotionEnabled
import platform.UIKit.UIAccessibilityReduceMotionStatusDidChangeNotification
import platform.UIKit.UIActivityViewController
import platform.UIKit.UIApplication
import platform.UIKit.UIApplicationDidBecomeActiveNotification
import platform.UIKit.UIApplicationOpenSettingsURLString

/** The iPhone and iPad platform. The AI tutor, Phòng phát âm and widget come later (4b). */
@OptIn(ExperimentalForeignApi::class)
class IosPlatform(private val root: IosRootState) : Platform {
    override val features = Features(
        tutor = false, pronLab = false, kids = true, widget = false, reminders = true, backupFiles = false,
        speech = true, offlineModelDownload = false, voiceSettings = false,
    )
    // Reduce Motion: read once, then kept current by the system's notification. The platform lives as long as the app.
    private val reduce = MutableStateFlow(UIAccessibilityIsReduceMotionEnabled())
    override val reduceMotion: StateFlow<Boolean> get() = reduce
    init {
        NSNotificationCenter.defaultCenter.addObserverForName(
            UIAccessibilityReduceMotionStatusDidChangeNotification, null, NSOperationQueue.mainQueue,
        ) { _ -> reduce.value = UIAccessibilityIsReduceMotionEnabled() }
    }
    override val versionName: String =
        NSBundle.mainBundle.objectForInfoDictionaryKey("CFBundleShortVersionString") as? String ?: "?"
    @OptIn(kotlin.experimental.ExperimentalNativeApi::class)
    override val isDebug: Boolean = kotlin.native.Platform.isDebugBinary

    override fun listener(): SpeechListener = IosListener()
    override fun recorder(): Recorder = IosRecorder()
    override fun hasMic(): Boolean = IosMic.granted()
    override fun assetBytes(path: String): ByteArray? = IosStorage.bundleBytes(path)
    override fun uptimeMillis(): Long = (NSProcessInfo.processInfo.systemUptime * 1000).toLong()

    @Composable
    override fun rememberMicPermission(onGranted: () -> Unit): MicPermission {
        val granted by rememberUpdatedState(onGranted)
        val perm = remember { MicPermission() }
        perm.launch = {
            if (IosMic.blocked()) perm.blocked = true
            else IosMic.request { ok -> if (ok) { perm.blocked = false; granted() } else perm.blocked = IosMic.blocked() }
        }
        // Coming back from the app's page in Settings with the permission turned on clears the blocked note.
        DisposableEffect(Unit) {
            perm.blocked = IosMic.blocked()
            val token = NSNotificationCenter.defaultCenter.addObserverForName(
                UIApplicationDidBecomeActiveNotification, null, NSOperationQueue.mainQueue,
            ) { _ -> perm.blocked = IosMic.blocked() }
            onDispose { NSNotificationCenter.defaultCenter.removeObserver(token) }
        }
        return perm
    }

    @Composable
    override fun rememberStartupPermissions(onDone: () -> Unit): () -> Unit {
        val done by rememberUpdatedState(onDone)
        // The microphone first (and speech recognition with it), then notifications for the reminder; iOS shows each
        // prompt only once, so on a later run this goes straight on.
        return remember {
            {
                val notifications = { IosReminders.requestAuthorization { done() } }
                if (IosMic.granted() || IosMic.blocked()) notifications() else IosMic.request { notifications() }
            }
        }
    }

    private fun open(url: String) {
        val u = NSURL.URLWithString(url) ?: return
        UIApplication.sharedApplication.openURL(u, emptyMap<Any?, Any?>(), null)
    }

    override val micBlockedText =
        "Micro hoặc nhận giọng nói đang bị tắt cho app. Bấm Mở cài đặt, bật Micrô và Nhận dạng lời nói."
    override val onlineOnlyText =
        "iPhone chưa nhận giọng tiếng Anh offline nên đang gửi giọng qua mạng (chậm khi sóng yếu). Muốn nhận offline: Cài đặt chung, Bàn phím, bật Đọc chính tả và thêm bàn phím English."
    override fun openAppSettings() = open(UIApplicationOpenSettingsURLString)
    override fun openSpeechSetup() = openAppSettings()
    override fun openUrl(url: String) = open(url)

    override fun shareText(text: String) {
        val vc = UIActivityViewController(activityItems = listOf(text), applicationActivities = null)
        UIApplication.sharedApplication.keyWindow?.rootViewController?.presentViewController(vc, animated = true, completion = null)
    }

    override fun toast(text: String, long: Boolean) = root.toast(text, long)

    override fun crashLog(): String =
        NSString.stringWithContentsOfFile(CrashHook.file, NSUTF8StringEncoding, null) ?: ""

    override fun clearCrashLog() = IosStorage.delete(CrashHook.file)

    override fun prefsFor(prefsName: String): Prefs = Prefs(PrefsStores.get(IosStorage.dir, prefsName))

    override suspend fun deleteProfile(id: Int) = root.deleteProfile(id)
}

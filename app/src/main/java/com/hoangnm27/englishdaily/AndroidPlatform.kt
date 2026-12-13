package com.hoangnm27.englishdaily

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import androidx.core.net.toUri
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import com.hoangnm27.englishdaily.core.CrashLog
import com.hoangnm27.englishdaily.core.Listener
import com.hoangnm27.englishdaily.core.VoiceRecorder
import com.hoangnm27.englishdaily.core.modelBadge
import com.hoangnm27.englishdaily.pron.PcmRecorder
import com.hoangnm27.englishdaily.ui.NotifStatus
import com.hoangnm27.englishdaily.ui.platform.Features
import com.hoangnm27.englishdaily.ui.platform.MicPermission
import com.hoangnm27.englishdaily.ui.platform.PcmCapture
import com.hoangnm27.englishdaily.ui.platform.Platform
import com.hoangnm27.englishdaily.ui.platform.Recorder
import com.hoangnm27.englishdaily.ui.platform.SpeechListener

/** The activity behind a Compose context (contexts can be wrapped). */
tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is android.content.ContextWrapper -> baseContext.findActivity()
    else -> null
}

/**
 * Android side of [Platform]. Intents start from the resumed activity when there is one, as the screens did before
 * the shared UI; otherwise from the application with FLAG_ACTIVITY_NEW_TASK.
 */
class AndroidPlatform(private val app: EnglishDailyApp) : Platform {
    override val features = Features.All
    override val versionName: String = BuildConfig.VERSION_NAME
    override val isDebug: Boolean = BuildConfig.DEBUG
    override val canDownloadSpeechPack: Boolean get() = com.hoangnm27.englishdaily.core.canDownloadSpeechPack(app)

    private val ctx: Context get() = app.currentActivity ?: app

    override fun listener(): SpeechListener = Listener(app)
    override fun recorder(): Recorder = VoiceRecorder(app)
    override fun pcmCapture(): PcmCapture = PcmRecorder()
    override fun cacheDir(): String = app.cacheDir.absolutePath
    override fun readFile(path: String): ByteArray? = runCatching { java.io.File(path).readBytes() }.getOrNull()
    override fun writeFile(path: String, bytes: ByteArray): Boolean = runCatching { java.io.File(path).writeBytes(bytes); true }.getOrDefault(false)
    // Debug builds only: a 16 kHz WAV pushed to files/debug/<name>, to score the model on real voices.
    override fun debugFile(name: String): String? =
        if (BuildConfig.DEBUG) java.io.File(app.getExternalFilesDir("debug"), name).takeIf { it.exists() }?.absolutePath else null
    override fun hasMic(): Boolean = hasMic(app)
    override fun assetBytes(path: String): ByteArray? = runCatching { app.assets.open(path).use { it.readBytes() } }.getOrNull()
    override fun uptimeMillis(): Long = android.os.SystemClock.elapsedRealtime()

    @Composable
    override fun rememberMicPermission(onGranted: () -> Unit): MicPermission {
        val context = LocalContext.current
        val granted by rememberUpdatedState(onGranted)
        val perm = remember { MicPermission() }
        val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
            if (ok) { perm.blocked = false; perm.denied = false; granted() }
            else {
                perm.denied = true
                perm.blocked = context.findActivity()?.let {
                    !androidx.core.app.ActivityCompat.shouldShowRequestPermissionRationale(it, Manifest.permission.RECORD_AUDIO)
                } ?: false
            }
        }
        perm.launch = { launcher.launch(Manifest.permission.RECORD_AUDIO) }
        androidx.lifecycle.compose.LifecycleResumeEffect(Unit) {
            if (hasMic(context)) { perm.blocked = false; perm.denied = false }
            onPauseOrDispose { }
        }
        return perm
    }

    @Composable
    override fun rememberNotificationPermission(onResult: (Boolean) -> Unit): () -> Unit {
        val result by rememberUpdatedState(onResult)
        val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok -> result(ok) }
        return {
            if (notificationsNeedPrompt && !notificationsGranted(app)) launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
            else result(true)
        }
    }

    override val notificationsNeedPrompt: Boolean get() = Build.VERSION.SDK_INT >= 33

    override suspend fun notificationStatus(): NotifStatus =
        if (notificationsGranted(app)) NotifStatus.Authorized else NotifStatus.NotDetermined

    /** Opens this app's page in Android settings (the package name includes the dev or staging suffix). */
    override fun openAppSettings() {
        ctx.startActivity(
            Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", app.packageName, null))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }

    override fun openSpeechSetup() {
        runCatching { ctx.startActivity(Intent("com.android.settings.TTS_SETTINGS").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    }

    override fun openUrl(url: String) {
        runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, url.toUri()).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            .onFailure { toast("Không mở được link") }
    }

    override fun shareText(text: String) {
        val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
        val chooser = Intent.createChooser(send, "Gửi nhật ký lỗi")
        if (app.currentActivity == null) chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        ctx.startActivity(chooser)
    }

    override fun toast(text: String, long: Boolean) {
        Toast.makeText(ctx, text, if (long) Toast.LENGTH_LONG else Toast.LENGTH_SHORT).show()
    }

    override fun crashLog(): String = CrashLog.read(app)
    override fun clearCrashLog() = CrashLog.clear(app)
    override fun prefsFor(prefsName: String) = com.hoangnm27.englishdaily.data.Prefs(com.hoangnm27.englishdaily.data.PrefsStores.get(app, prefsName))
    override suspend fun deleteProfile(id: Int) = app.deleteProfile(id)
    override suspend fun practiceBadge(route: String): String? = modelBadge(app, route)

    companion object {
        /** Notifications can be shown: always before Android 13, the POST_NOTIFICATIONS grant from then on. */
        fun notificationsGranted(ctx: Context) = Build.VERSION.SDK_INT < 33 ||
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

        fun hasMic(ctx: Context) =
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
    }
}

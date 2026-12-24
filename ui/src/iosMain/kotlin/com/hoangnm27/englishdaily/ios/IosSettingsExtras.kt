package com.hoangnm27.englishdaily.ios

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import com.hoangnm27.englishdaily.data.AppDb
import com.hoangnm27.englishdaily.data.BackupFile
import com.hoangnm27.englishdaily.data.Profile
import com.hoangnm27.englishdaily.data.nowMillis
import com.hoangnm27.englishdaily.ui.NotifStatus
import com.hoangnm27.englishdaily.ui.components.LocalApp
import com.hoangnm27.englishdaily.ui.screens.ModelsDialog
import com.hoangnm27.englishdaily.ui.screens.ModelsOverlay
import com.hoangnm27.englishdaily.ui.screens.ModelsSheet
import com.hoangnm27.englishdaily.ui.screens.RowDivider
import com.hoangnm27.englishdaily.ui.screens.SETTINGS_DIALOG_TIME
import com.hoangnm27.englishdaily.ui.screens.SettingsExtras
import com.hoangnm27.englishdaily.ui.screens.SettingsGroup
import com.hoangnm27.englishdaily.ui.screens.SettingsRow
import com.hoangnm27.englishdaily.ui.screens.SwitchRow
import com.hoangnm27.englishdaily.ui.screens.modelsGroup
import com.hoangnm27.englishdaily.ui.screens.reminderTime
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.datetime.TimeZone
import kotlinx.datetime.number
import kotlinx.datetime.toLocalDateTime
import platform.Foundation.NSNotificationCenter
import platform.Foundation.NSOperationQueue
import platform.Foundation.NSTemporaryDirectory
import platform.Foundation.NSURL
import platform.UIKit.UIApplicationDidBecomeActiveNotification
import kotlin.time.Instant

/** Launchers set by the overlay at screen level, so a result is not lost when a row scrolls away. */
private class IosSettingsLaunchers {
    var export: () -> Unit = {}
    var import: () -> Unit = {}
}

/** The notification permission now, refreshed when the app comes back from the system settings. Null until read. */
@Composable
private fun rememberNotifStatus(): NotifStatus? {
    val scope = rememberCoroutineScope()
    var status by remember { mutableStateOf<NotifStatus?>(null) }
    LaunchedEffect(Unit) { status = IosReminders.status() }
    DisposableEffect(Unit) {
        val token = NSNotificationCenter.defaultCenter.addObserverForName(
            UIApplicationDidBecomeActiveNotification, null, NSOperationQueue.mainQueue,
        ) { _ -> scope.launch { status = IosReminders.status() } }
        onDispose { NSNotificationCenter.defaultCenter.removeObserver(token) }
    }
    return status
}

/** "yyyyMMdd-HHmm" of now in the phone's time zone, for the name of an exported file. */
private fun backupStamp(): String {
    val t = Instant.fromEpochMilliseconds(nowMillis()).toLocalDateTime(TimeZone.currentSystemDefault())
    fun two(n: Int) = n.toString().padStart(2, '0')
    return "${t.year.toString().padStart(4, '0')}${two(t.month.number)}${two(t.day)}-${two(t.hour)}${two(t.minute)}"
}

/**
 * The iOS part of Settings: the daily reminder (with a row that opens the app's settings when notifications are off) and
 * backup to a file through the system document picker. Same texts as Android's rows.
 */
fun iosSettingsExtras(): SettingsExtras {
    val launchers = IosSettingsLaunchers()
    return SettingsExtras(
        afterVoice = { host ->
            item(key = "aitutor") { IosAiTutorGroup() }
            item(key = "reminder") {
                val app = LocalApp.current
                val p by app.prefs.profile.collectAsState(initial = Profile())
                val status = rememberNotifStatus()
                SettingsGroup("Nhắc học") {
                    SwitchRow(Icons.Filled.Notifications, "Nhắc mỗi ngày", "Một thông báo mỗi ngày vào giờ đã chọn", p.reminderOn) { on ->
                        host.update { it.copy(reminderOn = on) }
                    }
                    RowDivider()
                    SettingsRow(Icons.Filled.Schedule, "Giờ nhắc", reminderTime(p), enabled = p.reminderOn) { host.openDialog(SETTINGS_DIALOG_TIME) }
                    if (p.reminderOn && status == NotifStatus.Denied) {
                        RowDivider()
                        SettingsRow(
                            Icons.Filled.NotificationsOff, "Thông báo đang tắt - mở Cài đặt",
                            "iOS đang không cho app gửi thông báo, nên chưa nhắc được. Bật lại trong phần Thông báo của app.",
                            chevron = false,
                        ) { app.platform.openAppSettings() }
                    }
                }
            }
        },
        afterLook = { host ->
            // The AI row is IosAiTutorGroup (the system model has no file); the pron model gets the shared row and sheet.
            modelsGroup(host, showAi = false)
            item(key = "backup") {
                SettingsGroup("Sao lưu tiến độ") {
                    SettingsRow(
                        Icons.Filled.Upload, "Xuất ra file",
                        "Lưu toàn bộ tiến độ ra một file để chuyển máy hoặc cài lại app. File chỉ nằm ở nơi bạn chọn.",
                        chevron = false,
                    ) { launchers.export() }
                    RowDivider()
                    SettingsRow(Icons.Filled.Restore, "Nhập từ file", "Thay tiến độ trên máy bằng một file đã xuất", chevron = false) {
                        launchers.import()
                    }
                }
            }
        },
        sheet = { key, host -> ModelsSheet(key, host) },
        dialog = { key, host -> ModelsDialog(key, host) },
        overlay = { host ->
            val app = LocalApp.current
            ModelsOverlay()
            val scope = rememberCoroutineScope()
            var pendingImport by remember { mutableStateOf<BackupFile?>(null) }
            launchers.export = {
                scope.launch {
                    val tmp = NSTemporaryDirectory() + "bikid-backup-" + backupStamp() + ".json"
                    val message = try {
                        runCatching {
                            val text = app.backup.export(app.platform.versionName)
                            val summary = BackupFile.parse(text, Int.MAX_VALUE).getOrThrow().summaryVi()
                            val url = NSURL.fileURLWithPath(tmp)
                            check(IosFilePicker.write(text, url)) { "không ghi được file tạm" }
                            // Saved: say so. Cancelled or swiped away: say nothing.
                            if (IosFilePicker.export(url)) "Đã xuất: $summary" else ""
                        }.getOrElse { if (it is CancellationException) throw it else "Không xuất được: ${it.message}" }
                    } finally {
                        // Also when the screen is left while the picker is open and this coroutine is cancelled.
                        withContext(NonCancellable) { IosStorage.delete(tmp) }
                    }
                    if (message.isNotEmpty()) host.say(message)
                }
            }
            launchers.import = {
                scope.launch {
                    val picked = IosFilePicker.pickText() ?: return@launch
                    withContext(Dispatchers.Default) { picked.mapCatching { BackupFile.parse(it, AppDb.VERSION, forImport = true).getOrThrow() } }
                        .onSuccess { pendingImport = it }
                        .onFailure { host.say(it.message ?: "Không đọc được file.") }
                }
            }
            pendingImport?.let { b ->
                AlertDialog(
                    onDismissRequest = { pendingImport = null },
                    title = { Text("Thay tiến độ hiện tại?") },
                    text = { Text("File có ${b.summaryVi()}. Tiến độ đang có trên máy sẽ được thay bằng nội dung file này.") },
                    confirmButton = {
                        TextButton(onClick = {
                            pendingImport = null
                            scope.launch {
                                host.say(runCatching { app.backup.restore(b); "Đã nhập: ${b.summaryVi()}" }.getOrElse { "Không nhập được: ${it.message}" })
                            }
                        }) { Text("Thay") }
                    },
                    dismissButton = { TextButton(onClick = { pendingImport = null }) { Text("Huỷ") } },
                )
            }
        },
    )
}

package com.hoangnm27.englishdaily.ios

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import com.hoangnm27.englishdaily.data.Profile
import com.hoangnm27.englishdaily.ui.NotifStatus
import com.hoangnm27.englishdaily.ui.components.LocalApp
import com.hoangnm27.englishdaily.ui.screens.RowDivider
import com.hoangnm27.englishdaily.ui.screens.SETTINGS_DIALOG_TIME
import com.hoangnm27.englishdaily.ui.screens.SettingsExtras
import com.hoangnm27.englishdaily.ui.screens.SettingsGroup
import com.hoangnm27.englishdaily.ui.screens.SettingsRow
import com.hoangnm27.englishdaily.ui.screens.SwitchRow
import com.hoangnm27.englishdaily.ui.screens.reminderTime
import kotlinx.coroutines.launch
import platform.Foundation.NSNotificationCenter
import platform.Foundation.NSOperationQueue
import platform.UIKit.UIApplicationDidBecomeActiveNotification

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

/** The iOS part of Settings: the daily reminder, with a row that opens the app's settings when notifications are off. */
fun iosSettingsExtras(): SettingsExtras {
    return SettingsExtras(
        afterVoice = { host ->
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
    )
}

package com.hoangnm27.englishdaily.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.hoangnm27.englishdaily.data.Profile
import com.hoangnm27.englishdaily.ui.NotifStatus
import com.hoangnm27.englishdaily.ui.screens.notifyCardVisible
import com.hoangnm27.englishdaily.ui.screens.reminderTime
import kotlinx.coroutines.launch

/**
 * The one-time offer to remind the learner, shown on a lesson's completion screen instead of an onboarding permission
 * prompt (v3.20.0 plan, item 3). "Bật nhắc" asks the system where it needs to and turns the reminder on; "Để sau" only
 * remembers the answer. Either way it never shows again.
 */
@Composable
fun ReminderCard(modifier: Modifier = Modifier) {
    val app = LocalApp.current
    val scope = rememberCoroutineScope()
    val asked by app.device.notifyAsked.collectAsState(initial = true)
    val profile by app.prefs.profile.collectAsState(initial = null)
    var status by remember { mutableStateOf<NotifStatus?>(null) }
    LaunchedEffect(Unit) { status = app.platform.notificationStatus() }
    val snackbar = LocalSnackbar.current
    val ask = app.platform.rememberNotificationPermission { granted ->
        scope.launch {
            if (granted) app.prefs.update { it.copy(reminderOn = true) }
            app.device.markNotifyAsked()
            if (!granted) snackbar("Chưa bật được thông báo. Bạn có thể bật nhắc học trong Cài đặt.")
        }
    }
    val p: Profile = profile ?: return
    if (!notifyCardVisible(asked, app.platform.features, app.profile.age.isKid, p.reminderOn, status)) return
    InfoCard(modifier) {
        Text("Nhắc học lúc ${reminderTime(p)}? App chỉ nhắc một lần mỗi ngày.", style = MaterialTheme.typography.bodyLarge)
        Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedButton(
                onClick = { scope.launch { app.device.markNotifyAsked() } }, colors = appOutlinedColors(),
                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
            ) { Text("Để sau") }
            Button(onClick = ask, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) { Text("Bật nhắc") }
        }
    }
}

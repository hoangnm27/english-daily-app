package com.hoangnm27.englishdaily.ios

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.hoangnm27.englishdaily.ai.AiStatus
import com.hoangnm27.englishdaily.ai.unavailableLine
import com.hoangnm27.englishdaily.ui.components.LocalApp
import com.hoangnm27.englishdaily.ui.screens.SettingsGroup
import com.hoangnm27.englishdaily.ui.screens.SettingsRow
import com.hoangnm27.englishdaily.ui.screens.aiSummary

/** The AI tutor line of Settings on iOS: the state of the system model, and why when it cannot answer. Shown only where the tutor exists. */
@Composable
fun IosAiTutorGroup() {
    val ai = LocalApp.current.ai ?: return
    LaunchedEffect(Unit) { ai.refresh() }
    val st by ai.status.collectAsState()
    SettingsGroup("AI tutor (thử nghiệm)") {
        val detail = when (val s = st) {
            is AiStatus.Unavailable -> unavailableLine(s.reason)
            is AiStatus.Ready -> "Chạy bằng Apple Intelligence trên máy, không cần tải model. AI có thể sửa sót hoặc trả lời lạc đề."
            else -> null
        }
        SettingsRow(Icons.Filled.SmartToy, "Trạng thái: ${aiSummary(st)}", detail, chevron = false, onClick = null)
    }
}

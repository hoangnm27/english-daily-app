package com.hoangnm27.englishdaily.ui.screens

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.hoangnm27.englishdaily.ai.AiStatus
import com.hoangnm27.englishdaily.pron.PronStatus
import com.hoangnm27.englishdaily.ui.components.LocalApp
import kotlinx.coroutines.launch

// The AI tutor and pronunciation model part of Settings, shared by Android and iOS (docs/plans/v3.23.0-ios-ai.md, E3).
// It talks to AiPort and PronPort only. What only Android has (the CPU/GPU backend, the speech pack, the widget, the
// reminder permission, backup launchers) stays in the platform's own SettingsExtras.

const val SETTINGS_SHEET_AI = "AI"
const val SETTINGS_SHEET_PRON = "PRON"
const val SETTINGS_DIALOG_DELETE_AI = "DELETE_AI"
const val SETTINGS_DIALOG_DELETE_PRON = "DELETE_PRON"

fun pronSummary(st: PronStatus): String = when (st) {
    PronStatus.Ready -> "sẵn sàng"
    is PronStatus.Downloading -> "đang tải ${st.percent}%"
    is PronStatus.Failed -> "lỗi"
    PronStatus.Verifying -> "đang kiểm tra"
    else -> "chưa tải"
}

/**
 * The "AI và dữ liệu tải về" group. [showAi] is false where the platform draws its own AI row (iOS has no model
 * file, so its row only reports the state of the system model); a platform with no pron engine gets no pron row.
 */
fun LazyListScope.modelsGroup(host: SettingsHost, showAi: Boolean = true) {
    item(key = "models") {
        val app = LocalApp.current
        val ai = app.ai.takeIf { showAi }
        val pron = app.pron
        if (ai == null && pron == null) return@item
        SettingsGroup("AI và dữ liệu tải về") {
            if (ai != null) {
                val st by ai.status.collectAsState()
                SettingsRow(Icons.Filled.SmartToy, "AI tutor offline", aiSummary(st).replaceFirstChar { it.uppercase() }) { host.openSheet(SETTINGS_SHEET_AI) }
            }
            if (ai != null && pron != null) RowDivider()
            if (pron != null) {
                val ps by pron.status.collectAsState()
                SettingsRow(Icons.Filled.GraphicEq, "Chấm phát âm từng âm", pronSummary(ps).replaceFirstChar { it.uppercase() }) { host.openSheet(SETTINGS_SHEET_PRON) }
            }
        }
    }
}

/** Reads both models' state when the screen opens, so the rows are right before the first tap. */
@Composable
fun ModelsOverlay() {
    val app = LocalApp.current
    LaunchedEffect(Unit) { app.ai?.refresh(); app.pron?.refresh() }
}

/**
 * The sheets of the two rows. [aiExtra] is drawn between the status card and the delete button of the AI sheet
 * (Android puts its CPU/GPU choice there).
 */
@Composable
fun ModelsSheet(key: String, host: SettingsHost, aiExtra: @Composable ColumnScope.(SettingsHost) -> Unit = {}) {
    val app = LocalApp.current
    when (key) {
        SETTINGS_SHEET_AI -> {
            val ai = app.ai ?: return
            SettingsSheetFrame(null, host::closeSheet) {
                val st by ai.status.collectAsState()
                // AiStatusCard carries its own "AI tutor offline" title. Downloads and reloads run in the app
                // scope: a sheet closing must not cancel their progress loop.
                AiStatusCard(st, onDownload = { app.scope.launch { ai.download() } }, onRetry = { app.scope.launch { ai.reload() } })
                Spacer(Modifier.height(16.dp))
                aiExtra(host)
                if (st is AiStatus.Ready || ai.modelPresent()) {
                    TextButton(onClick = { host.openDialog(SETTINGS_DIALOG_DELETE_AI) }) { Text("Xoá model AI (giải phóng 1.6 GB)") }
                }
            }
        }
        SETTINGS_SHEET_PRON -> {
            val pron = app.pron ?: return
            SettingsSheetFrame("Chấm phát âm từng âm", host::closeSheet) {
                val st by pron.status.collectAsState()
                Text(
                    when (st) {
                        PronStatus.Ready -> "Mô hình đã sẵn sàng (357 MB, chạy offline)."
                        is PronStatus.Downloading -> "Đang tải..."
                        PronStatus.Verifying -> "Đang kiểm tra file..."
                        else -> "Chưa tải. Vào Luyện tập, chọn Phòng phát âm để tải (357 MB)."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                )
                if (st is PronStatus.Ready) TextButton(onClick = { host.openDialog(SETTINGS_DIALOG_DELETE_PRON) }) { Text("Xoá mô hình chấm âm (giải phóng 357 MB)") }
            }
        }
    }
}

@Composable
fun ModelsDialog(key: String, host: SettingsHost) {
    val app = LocalApp.current
    val scope = rememberCoroutineScope()
    when (key) {
        SETTINGS_DIALOG_DELETE_AI -> ConfirmDialog("Xoá model AI?", "AI tutor sẽ không dùng được cho tới khi tải lại 1.6 GB.", "Xoá", host::closeDialog) {
            scope.launch { app.ai?.deleteModel() }
        }
        SETTINGS_DIALOG_DELETE_PRON -> ConfirmDialog("Xoá mô hình chấm âm?", "Phòng phát âm sẽ cần tải lại 357 MB.", "Xoá", host::closeDialog) {
            scope.launch { app.pron?.deleteModel() }
        }
    }
}

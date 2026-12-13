package com.hoangnm27.englishdaily.ui.screens

import kotlinx.coroutines.launch
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.NewReleases
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material.icons.filled.Work
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.hoangnm27.englishdaily.ai.AiStatus
import com.hoangnm27.englishdaily.data.Profile
import com.hoangnm27.englishdaily.data.Tracks
import com.hoangnm27.englishdaily.ui.components.LocalApp
import com.hoangnm27.englishdaily.ui.components.Screen
import com.hoangnm27.englishdaily.ui.components.TrackPicker
import com.hoangnm27.englishdaily.ui.fmtDecimal
import com.hoangnm27.englishdaily.ui.platform.Features
import com.hoangnm27.englishdaily.ui.twoDigits
import android.Manifest
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import com.hoangnm27.englishdaily.AppContainer
import com.hoangnm27.englishdaily.pron.PronStatus
import com.hoangnm27.englishdaily.widget.BikidWidgetReceiver

// The Android part of Settings (docs/plans/phase-4a-ios-app.md): the offline speech pack, the daily reminder, the
// home screen widget, the AI tutor and pronunciation models, and backup to a file. The shared SettingsScreen places
// these rows and opens these sheets and dialogs by key.

internal fun pronSummary(st: PronStatus): String = when (st) {
    PronStatus.Ready -> "sẵn sàng"
    is PronStatus.Downloading -> "đang tải ${st.percent}%"
    is PronStatus.Failed -> "lỗi"
    PronStatus.Verifying -> "đang kiểm tra"
    else -> "chưa tải"
}

private const val SHEET_AI = "AI"
private const val SHEET_PRON = "PRON"
private const val DIALOG_DELETE_AI = "DELETE_AI"
private const val DIALOG_DELETE_PRON = "DELETE_PRON"

/** Launchers registered by the overlay at screen level, so a result is not lost when a row scrolls away. */
private class AndroidSettingsLaunchers {
    var export: (String) -> Unit = {}
    var import: () -> Unit = {}
    var notifications: () -> Unit = {}
    /** The offline speech pack, owned by the screen so a download keeps reporting when its row scrolls away. */
    var pack by mutableStateOf<com.hoangnm27.englishdaily.core.SpeechPack?>(null)
}

fun androidSettingsExtras(): SettingsExtras {
    val launchers = AndroidSettingsLaunchers()
    return SettingsExtras(
        voiceRows = { _ ->
            val ctx = LocalContext.current
            val app = LocalApp.current
            RowDivider()
            val pack = launchers.pack
            // Null only for the first frame, before the screen-level overlay has made the SpeechPack.
            val st = pack?.state?.collectAsState()?.value ?: com.hoangnm27.englishdaily.core.PackState.Checking
            SettingsRow(
                Icons.Filled.Download, "Gói nhận giọng offline (en-US)",
                com.hoangnm27.englishdaily.core.packText(st),
                chevron = false,
            ) {
                when {
                    pack != null && st == com.hoangnm27.englishdaily.core.PackState.Available -> pack.download()
                    pack != null && st == com.hoangnm27.englishdaily.core.PackState.Failed -> pack.download()
                    pack != null && st == com.hoangnm27.englishdaily.core.PackState.Unknown -> pack.check()
                    pack != null && st == com.hoangnm27.englishdaily.core.PackState.Unsupported -> app.platform.toast(
                        "Máy này không có bộ nhận giọng offline của Android (cần Android 13 trở lên). App vẫn nhận giọng qua mạng.",
                        long = true,
                    )
                    else -> {}
                }
            }
        },
        afterVoice = { host ->
            item(key = "reminder") {
                val app = LocalApp.current
                val ctx = LocalContext.current
                val scope = rememberCoroutineScope()
                val p by app.prefs.profile.collectAsState(initial = Profile())
                fun setReminder(on: Boolean) {
                    scope.launch { app.prefs.update { it.copy(reminderOn = on) } }
                    if (on && Build.VERSION.SDK_INT >= 33 &&
                        ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                    ) launchers.notifications()
                }
                SettingsGroup("Nhắc học") {
                    SwitchRow(Icons.Filled.Notifications, "Nhắc mỗi ngày", "Một thông báo mỗi ngày vào giờ đã chọn", p.reminderOn) { setReminder(it) }
                    RowDivider()
                    SettingsRow(Icons.Filled.Schedule, "Giờ nhắc", reminderTime(p), enabled = p.reminderOn) { host.openDialog(SETTINGS_DIALOG_TIME) }
                }
            }
        },
        lookRows = { _ ->
            val ctx = LocalContext.current
            val widgetManager = remember { AppWidgetManager.getInstance(ctx) }
            if (widgetManager.isRequestPinAppWidgetSupported) {
                RowDivider()
                SettingsRow(Icons.Filled.Widgets, "Thêm widget ra màn hình chính", null, chevron = false) {
                    widgetManager.requestPinAppWidget(ComponentName(ctx, BikidWidgetReceiver::class.java), null, null)
                }
            }
        },
        afterLook = { host ->
            item(key = "models") {
                val app = LocalApp.current as AppContainer
                val ai by app.tutor.status.collectAsState()
                val pron by app.pron.status.collectAsState()
                SettingsGroup("AI và dữ liệu tải về") {
                    SettingsRow(Icons.Filled.SmartToy, "AI tutor offline", aiSummary(ai).replaceFirstChar { it.uppercase() }) { host.openSheet(SHEET_AI) }
                    RowDivider()
                    SettingsRow(Icons.Filled.GraphicEq, "Chấm phát âm từng âm", pronSummary(pron).replaceFirstChar { it.uppercase() }) { host.openSheet(SHEET_PRON) }
                }
            }
            item(key = "backup") {
                val stamp = remember { java.text.SimpleDateFormat("yyyyMMdd-HHmm", java.util.Locale.US).format(java.util.Date()) }
                SettingsGroup("Sao lưu tiến độ") {
                    SettingsRow(
                        Icons.Filled.Upload, "Xuất ra file",
                        "Lưu toàn bộ tiến độ ra một file để chuyển máy hoặc cài lại app. File chỉ nằm ở nơi bạn chọn.",
                        chevron = false,
                    ) { launchers.export("bikid-progress-$stamp.json") }
                    RowDivider()
                    SettingsRow(Icons.Filled.Restore, "Nhập từ file", "Thay tiến độ trên máy bằng một file đã xuất", chevron = false) {
                        launchers.import()
                    }
                }
            }
        },
        sheet = { key, host ->
            val app = LocalApp.current as AppContainer
            val p by app.prefs.profile.collectAsState(initial = Profile())
            when (key) {
                SHEET_AI -> SettingsSheetFrame(null, host::closeSheet) {
                    val ai by app.tutor.status.collectAsState()
                    // AiStatusCard carries its own "AI tutor offline" title. Downloads and reloads run in the app
                    // scope: a sheet closing must not cancel their progress loop.
                    AiStatusCard(ai, onDownload = { app.scope.launch { app.tutor.download() } }, onRetry = { app.scope.launch { app.tutor.reload() } })
                    Spacer(Modifier.height(16.dp))
                    Text("Chạy AI bằng", style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(8.dp))
                    val backends = listOf("CPU", "GPU")
                    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                        backends.forEachIndexed { i, b ->
                            SegmentedButton(
                                selected = p.aiBackend == b,
                                onClick = { host.update { it.copy(aiBackend = b) }; app.tutor.backend = b; app.scope.launch { app.tutor.reload() } },
                                shape = SegmentedButtonDefaults.itemShape(i, backends.size),
                            ) { Text(b) }
                        }
                    }
                    SheetHelp("CPU nạp nhanh, GPU trả lời nhanh.")
                    if (ai is AiStatus.Ready || app.tutor.modelFile.exists()) {
                        TextButton(onClick = { host.openDialog(DIALOG_DELETE_AI) }) { Text("Xoá model AI (giải phóng 1.6 GB)") }
                    }
                }
                SHEET_PRON -> SettingsSheetFrame("Chấm phát âm từng âm", host::closeSheet) {
                    val pron by app.pron.status.collectAsState()
                    Text(
                        when (pron) {
                            PronStatus.Ready -> "Mô hình đã sẵn sàng (357 MB, chạy offline)."
                            is PronStatus.Downloading -> "Đang tải..."
                            PronStatus.Verifying -> "Đang kiểm tra file..."
                            else -> "Chưa tải. Vào Luyện tập, chọn Phòng phát âm để tải (357 MB)."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    if (pron is PronStatus.Ready) TextButton(onClick = { host.openDialog(DIALOG_DELETE_PRON) }) { Text("Xoá mô hình chấm âm (giải phóng 357 MB)") }
                }
            }
        },
        dialog = { key, host ->
            val app = LocalApp.current as AppContainer
            val scope = rememberCoroutineScope()
            when (key) {
                DIALOG_DELETE_AI -> ConfirmDialog("Xoá model AI?", "AI tutor sẽ không dùng được cho tới khi tải lại 1.6 GB.", "Xoá", host::closeDialog) {
                    scope.launch { app.tutor.deleteModel() }
                }
                DIALOG_DELETE_PRON -> ConfirmDialog("Xoá mô hình chấm âm?", "Phòng phát âm sẽ cần tải lại 357 MB.", "Xoá", host::closeDialog) {
                    scope.launch { app.pron.deleteModel() }
                }
            }
        },
        overlay = { host ->
            val app = LocalApp.current as AppContainer
            val ctx = LocalContext.current
            val scope = rememberCoroutineScope()
            LaunchedEffect(Unit) { app.tutor.refresh(); app.pron.refresh() }
            val pack = remember { com.hoangnm27.englishdaily.core.SpeechPack(ctx.applicationContext) }
            DisposableEffect(pack) {
                launchers.pack = pack
                onDispose { launchers.pack = null; pack.destroy() }
            }
            androidx.lifecycle.compose.LifecycleResumeEffect(pack) {
                pack.check()
                onPauseOrDispose { }
            }
            var pendingImport by remember { mutableStateOf<com.hoangnm27.englishdaily.data.BackupFile?>(null) }
            val exporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
                if (uri == null) return@rememberLauncherForActivityResult
                scope.launch {
                    host.say(runCatching {
                        val text = app.backup.export(app.platform.versionName)
                        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                            ctx.contentResolver.openOutputStream(uri, "wt")!!.use { it.write(text.toByteArray(Charsets.UTF_8)) }
                        }
                        "Đã xuất: " + com.hoangnm27.englishdaily.data.BackupFile.parse(text, Int.MAX_VALUE).getOrThrow().summaryVi()
                    }.getOrElse { "Không xuất được: ${it.message}" })
                }
            }
            val importer = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
                if (uri == null) return@rememberLauncherForActivityResult
                scope.launch {
                    val schema = com.hoangnm27.englishdaily.data.AppDb.VERSION
                    // Read and parse off the main thread. The size is checked before reading (the provider's own figure
                    // when it gives one) and again while reading, which stops one byte past the cap.
                    val parsed = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                        runCatching {
                            val declared = ctx.contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.SIZE), null, null, null)?.use { c ->
                                // A negative size means the provider does not know it: unknown, checked while reading.
                                if (c.moveToFirst() && !c.isNull(0)) c.getLong(0).takeIf { it >= 0 } else null
                            }
                            require(declared == null || com.hoangnm27.englishdaily.data.BackupFile.sizeAllowed(declared)) { com.hoangnm27.englishdaily.data.BackupFile.UNREADABLE }
                            val bytes = ctx.contentResolver.openInputStream(uri)!!.use {
                                com.hoangnm27.englishdaily.core.readCapped(it, com.hoangnm27.englishdaily.data.BackupFile.MAX_IMPORT_BYTES)
                            } ?: throw IllegalArgumentException(com.hoangnm27.englishdaily.data.BackupFile.UNREADABLE)
                            com.hoangnm27.englishdaily.data.BackupFile.parse(bytes.toString(Charsets.UTF_8), schema, forImport = true).getOrThrow()
                        }
                    }
                    parsed
                        .onSuccess { pendingImport = it }
                        .onFailure { host.say(it.message ?: "Không đọc được file.") }
                }
            }
            // Turning the reminder on asks for the notification permission when Android needs it.
            val notifPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
                if (!granted) host.say("Chưa cho phép thông báo: app sẽ không nhắc được. Bật lại trong cài đặt Android.")
            }
            launchers.export = { exporter.launch(it) }
            launchers.import = { importer.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) }
            launchers.notifications = { notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS) }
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

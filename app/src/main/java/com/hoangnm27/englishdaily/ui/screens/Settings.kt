package com.hoangnm27.englishdaily.ui.screens

import android.Manifest
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.hoangnm27.englishdaily.EnglishDailyApp
import com.hoangnm27.englishdaily.ai.AiStatus
import com.hoangnm27.englishdaily.core.CrashLog
import com.hoangnm27.englishdaily.data.Profile
import com.hoangnm27.englishdaily.data.Tracks
import com.hoangnm27.englishdaily.pron.PronStatus
import com.hoangnm27.englishdaily.ui.components.LocalApp
import com.hoangnm27.englishdaily.ui.components.Screen
import com.hoangnm27.englishdaily.ui.components.TrackPicker
import com.hoangnm27.englishdaily.widget.BikidWidgetReceiver
import kotlinx.coroutines.launch

// ======================= SETTINGS =======================
// One screen of grouped rows. Each row shows its current value; a tap opens a bottom sheet or a dialog sized to
// its content, switches sit on the row. docs/plans/v3.7.0-settings-sheets.md maps every control (S1-S31).

internal fun aiSummary(st: AiStatus): String = when (st) {
    is AiStatus.Ready -> "sẵn sàng"
    is AiStatus.Downloading -> "đang tải ${st.percent}%"
    AiStatus.Loading, AiStatus.Checking -> "đang kiểm tra"
    is AiStatus.Failed -> "lỗi"
    AiStatus.NeedDownload -> "chưa tải"
}

internal fun pronSummary(st: PronStatus): String = when (st) {
    PronStatus.Ready -> "sẵn sàng"
    is PronStatus.Downloading -> "đang tải ${st.percent}%"
    is PronStatus.Failed -> "lỗi"
    else -> "chưa tải"
}

internal fun goalSummary(p: Profile): String = "${p.goalMinutes} phút"

internal fun tracksSummary(p: Profile): String = when {
    p.tracks == null -> "Mọi lĩnh vực"
    p.tracks!!.isEmpty() -> "Chỉ giao tiếp đời sống"
    else -> p.tracks!!.filter { it != Tracks.WORK }.map(Tracks::label).sorted().joinToString(", ")
}

internal fun reminderTime(p: Profile): String = "%02d:%02d".format(p.reminderHour, p.reminderMinute)

internal fun lookSummary(p: Profile): String = when (p.darkMode) { "light" -> "Sáng"; "dark" -> "Tối"; else -> "Theo máy" }

internal fun rateSummary(rate: Float): String = "%.2fx".format(rate)

/** Bottom sheets of the Settings screen; the open one is kept by name across a rotation. */
private enum class SettingsSheet { GOAL, LEVEL, TRACKS, VOICE, RATE, HESITATION, THEME, AI, PRON, LIMITS }

/** Dialogs of the Settings screen. */
private enum class SettingsDialog { NAME, TIME, DELETE_AI, DELETE_PRON, CLEAR_CRASH }

private const val LIMITS_TEXT =
    "Ngoài Phòng phát âm, app chấm nói qua nhận diện giọng nói (máy có nghe ra đúng từ không). Phòng phát âm chấm " +
        "từng âm và ngữ điệu, chưa chấm trọng âm từ. Thời gian phản xạ tính từ lúc bấm micro tới khi bạn bắt đầu nói."

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(back: () -> Unit, go: (String) -> Unit) {
    val app = LocalApp.current
    val ctx = LocalContext.current
    // Downloads and model reloads outlive this screen: a sheet closing must not cancel their progress loop.
    val appScope = (ctx.applicationContext as EnglishDailyApp).appScope
    val scope = rememberCoroutineScope()
    val p by app.prefs.profile.collectAsState(initial = Profile())
    val ai by app.tutor.status.collectAsState()
    val pron by app.pron.status.collectAsState()
    val profiles by app.profiles.state.collectAsState()
    var crash by remember { mutableStateOf(CrashLog.read(ctx)) }
    var sheetName by rememberSaveable { mutableStateOf<String?>(null) }
    var dialogName by rememberSaveable { mutableStateOf<String?>(null) }
    val sheet = sheetName?.let { SettingsSheet.valueOf(it) }
    val dialog = dialogName?.let { SettingsDialog.valueOf(it) }
    fun open(s: SettingsSheet) { sheetName = s.name }
    fun ask(d: SettingsDialog) { dialogName = d.name }
    fun closeSheet() { sheetName = null }
    fun closeDialog() { dialogName = null }
    fun upd(f: (Profile) -> Profile) { scope.launch { app.prefs.update(f) } }
    val snackbar = remember { SnackbarHostState() }
    fun say(text: String) { scope.launch { snackbar.showSnackbar(text) } }
    LaunchedEffect(Unit) { app.tutor.refresh(); app.pron.refresh() }

    // ---- backup: launchers and the confirm dialog live at screen level ----
    var pendingImport by remember { mutableStateOf<com.hoangnm27.englishdaily.data.BackupFile?>(null) }
    val stamp = remember { java.text.SimpleDateFormat("yyyyMMdd-HHmm", java.util.Locale.US).format(java.util.Date()) }
    val exporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            say(runCatching {
                val text = app.backup.export(com.hoangnm27.englishdaily.BuildConfig.VERSION_NAME)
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
            val text = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                runCatching { ctx.contentResolver.openInputStream(uri)!!.use { it.readBytes().toString(Charsets.UTF_8) } }
            }
            val schema = com.hoangnm27.englishdaily.data.AppDb.VERSION
            text.mapCatching { com.hoangnm27.englishdaily.data.BackupFile.parse(it, schema).getOrThrow() }
                .onSuccess { pendingImport = it }
                .onFailure { say(it.message ?: "Không đọc được file.") }
        }
    }

    // ---- reminder: turning it on asks for the notification permission when Android needs it ----
    val notifPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (!granted) say("Chưa cho phép thông báo: app sẽ không nhắc được. Bật lại trong cài đặt Android.")
    }
    fun setReminder(on: Boolean) {
        upd { it.copy(reminderOn = on) }
        if (on && Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
    }

    fun voiceSummary(pr: Profile): String {
        if (pr.accent == "MIX") return "Nhiều nước"
        val country = if (pr.accent == "US") "US" else "GB"
        val voice = app.tts.voicesFor(country).firstOrNull { it.name == pr.voice }?.label ?: "giọng mặc định"
        return (if (pr.accent == "US") "Mỹ" else "Anh") + " - $voice"
    }
    val widgetManager = remember { AppWidgetManager.getInstance(ctx) }

    Screen("Cài đặt", back) { pad ->
        Box(Modifier.fillMaxSize().padding(pad)) {
            LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                item(key = "learning") {
                    SettingsGroup("Học tập") {
                        SettingsRow(Icons.Filled.Person, "Tên", p.name.ifBlank { "Chưa đặt" }) { ask(SettingsDialog.NAME) }
                        RowDivider()
                        SettingsRow(Icons.Filled.Timer, "Mục tiêu mỗi ngày", goalSummary(p)) { open(SettingsSheet.GOAL) }
                        RowDivider()
                        SettingsRow(Icons.Filled.School, "Cấp độ đang học", p.level) { open(SettingsSheet.LEVEL) }
                        RowDivider()
                        SettingsRow(Icons.Filled.Work, "Lĩnh vực học", tracksSummary(p)) { open(SettingsSheet.TRACKS) }
                    }
                }
                item(key = "voice") {
                    SettingsGroup("Giọng đọc và nói") {
                        SettingsRow(Icons.Filled.RecordVoiceOver, "Giọng đọc", voiceSummary(p)) { open(SettingsSheet.VOICE) }
                        RowDivider()
                        SettingsRow(Icons.Filled.Speed, "Tốc độ đọc", rateSummary(p.speechRate)) { open(SettingsSheet.RATE) }
                        RowDivider()
                        SettingsRow(Icons.Filled.Mic, "Ngưỡng ngập ngừng", "${p.hesitationSec} giây") { open(SettingsSheet.HESITATION) }
                        RowDivider()
                        SettingsRow(
                            Icons.Filled.Download, "Tải gói nhận diện giọng nói offline (en-US)",
                            "Nhận giọng ngay trên máy: nhanh hơn, không cần mạng, giọng nói không gửi đi đâu. Nên tải bằng Wi-Fi.",
                            chevron = false,
                        ) {
                            val ok = com.hoangnm27.englishdaily.core.Listener(ctx.applicationContext).downloadOfflineModel()
                            android.widget.Toast.makeText(
                                ctx,
                                if (ok) "Đã gửi yêu cầu tải gói nhận diện tiếng Anh offline" else "Máy không hỗ trợ tải gói offline",
                                android.widget.Toast.LENGTH_LONG,
                            ).show()
                        }
                    }
                }
                item(key = "reminder") {
                    SettingsGroup("Nhắc học") {
                        SwitchRow(Icons.Filled.Notifications, "Nhắc mỗi ngày", "Một thông báo mỗi ngày vào giờ đã chọn", p.reminderOn) { setReminder(it) }
                        RowDivider()
                        SettingsRow(Icons.Filled.Schedule, "Giờ nhắc", reminderTime(p), enabled = p.reminderOn) { ask(SettingsDialog.TIME) }
                    }
                }
                item(key = "look") {
                    SettingsGroup("Giao diện") {
                        SettingsRow(Icons.Filled.Palette, "Chủ đề", lookSummary(p)) { open(SettingsSheet.THEME) }
                        if (widgetManager.isRequestPinAppWidgetSupported) {
                            RowDivider()
                            SettingsRow(Icons.Filled.Widgets, "Thêm widget ra màn hình chính", null, chevron = false) {
                                widgetManager.requestPinAppWidget(ComponentName(ctx, BikidWidgetReceiver::class.java), null, null)
                            }
                        }
                    }
                }
                item(key = "models") {
                    SettingsGroup("AI và dữ liệu tải về") {
                        SettingsRow(Icons.Filled.SmartToy, "AI tutor offline", aiSummary(ai).replaceFirstChar { it.uppercase() }) { open(SettingsSheet.AI) }
                        RowDivider()
                        SettingsRow(Icons.Filled.GraphicEq, "Chấm phát âm từng âm", pronSummary(pron).replaceFirstChar { it.uppercase() }) { open(SettingsSheet.PRON) }
                    }
                }
                item(key = "backup") {
                    SettingsGroup("Sao lưu tiến độ") {
                        SettingsRow(
                            Icons.Filled.Upload, "Xuất ra file",
                            "Lưu toàn bộ tiến độ ra một file để chuyển máy hoặc cài lại app. File chỉ nằm ở nơi bạn chọn.",
                            chevron = false,
                        ) { exporter.launch("bikid-progress-$stamp.json") }
                        RowDivider()
                        SettingsRow(Icons.Filled.Restore, "Nhập từ file", "Thay tiến độ trên máy bằng một file đã xuất", chevron = false) {
                            importer.launch(arrayOf("application/json", "text/plain", "application/octet-stream"))
                        }
                    }
                }
                item(key = "profiles") {
                    SettingsGroup("Hồ sơ") {
                        val s = profiles
                        SettingsRow(
                            Icons.Filled.People, "Hồ sơ người học và mã PIN",
                            "${s.profiles.size} hồ sơ - " + if (s.hasPin) "có mã PIN" else "chưa đặt mã PIN",
                        ) { go("profiles") }
                    }
                }
                item(key = "about") {
                    SettingsGroup("Thông tin") {
                        SettingsRow(Icons.Filled.Book, "Nguồn học và giấy phép", null) { go("sources") }
                        if (crash.isNotEmpty()) {
                            RowDivider()
                            SettingsRow(Icons.Filled.BugReport, "Gửi nhật ký lỗi của app", "App đã từng dừng đột ngột. Gửi để tìm lỗi.", chevron = false) {
                                val send = android.content.Intent(android.content.Intent.ACTION_SEND)
                                    .setType("text/plain").putExtra(android.content.Intent.EXTRA_TEXT, crash)
                                ctx.startActivity(android.content.Intent.createChooser(send, "Gửi nhật ký lỗi"))
                            }
                            RowDivider()
                            SettingsRow(Icons.Filled.DeleteOutline, "Xoá nhật ký lỗi", null, chevron = false) { ask(SettingsDialog.CLEAR_CRASH) }
                        }
                        RowDivider()
                        SettingsRow(Icons.Filled.Info, "Giới hạn cần biết", "App chấm được gì, chưa chấm được gì") { open(SettingsSheet.LIMITS) }
                        RowDivider()
                        SettingsRow(Icons.Filled.NewReleases, "Phiên bản", com.hoangnm27.englishdaily.BuildConfig.VERSION_NAME, chevron = false, onClick = null)
                    }
                }
            }
            SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(16.dp))
        }
    }

    // ---------------- sheets ----------------
    when (sheet) {
        SettingsSheet.GOAL -> SettingsSheetFrame("Mục tiêu mỗi ngày", ::closeSheet) {
            ChoiceList(listOf(15, 30, 45, 60).map { it to "$it phút" }, p.goalMinutes) { m -> upd { it.copy(goalMinutes = m) }; closeSheet() }
        }
        SettingsSheet.LEVEL -> SettingsSheetFrame("Cấp độ đang học", ::closeSheet) {
            SheetHelp("Bài kiểm tra trình độ tự đặt cấp độ. Chỉnh tay ở đây nếu muốn.")
            ChoiceList(com.hoangnm27.englishdaily.data.Cefr.levels.map { it to it }, p.level) { l -> upd { it.copy(level = l) }; closeSheet() }
        }
        SettingsSheet.TRACKS -> SettingsSheetFrame("Lĩnh vực học", ::closeSheet) {
            if (p.tracks == null) SheetHelp("Chưa chọn: app đang cho học mọi lĩnh vực. Chọn nghề để bài học hằng ngày tập trung vào ngành của bạn.")
            TrackPicker(p.tracks) { t -> upd { it.copy(tracks = t) } }
            Spacer(Modifier.height(16.dp))
            Button(onClick = ::closeSheet, modifier = Modifier.fillMaxWidth()) { Text("Xong") }
        }
        SettingsSheet.VOICE -> SettingsSheetFrame("Giọng đọc", ::closeSheet) {
            val accents = listOf("UK" to "Anh", "US" to "Mỹ", "MIX" to "Nhiều nước")
            // Full width: next to a button the "Nhiều nước" segment was cut to "Nhiều" on a 1080 px phone.
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                accents.forEachIndexed { i, (k, label) ->
                    SegmentedButton(
                        selected = p.accent == k, onClick = { upd { it.copy(accent = k) } },
                        shape = SegmentedButtonDefaults.itemShape(i, accents.size),
                    ) { Text(label, maxLines = 1) }
                }
            }
            TextButton(onClick = { app.tts.speak("Hello! Let's practise English together today.") }) { Text("Nghe thử") }
            Spacer(Modifier.height(4.dp))
            if (p.accent != "MIX") VoicePicker(p.accent, p.voice) { v -> upd { it.copy(voice = v) } }
            else SheetHelp(
                "Mỗi câu một giọng khác nhau trong số giọng tiếng Anh máy có: " + app.tts.englishVoiceCountries().joinToString(", ") +
                    ". Nghe nhiều người nói giúp tai quen giọng lạ - nên bật từ B1.",
            )
        }
        SettingsSheet.RATE -> SettingsSheetFrame("Tốc độ đọc", ::closeSheet) {
            var v by remember { mutableFloatStateOf(p.speechRate) }
            Text("Tốc độ đọc: ${rateSummary(v)}", style = MaterialTheme.typography.titleMedium)
            Slider(v, { v = (it * 20).toInt() / 20f }, valueRange = 0.5f..1.3f, onValueChangeFinished = { upd { it.copy(speechRate = v) } })
            TextButton(onClick = { app.tts.speak("Hello! Let's practise English together today.") }) { Text("Nghe thử") }
        }
        SettingsSheet.HESITATION -> SettingsSheetFrame("Ngưỡng ngập ngừng", ::closeSheet) {
            var v by remember { mutableFloatStateOf(p.hesitationSec.toFloat()) }
            SheetHelp("Khi đang nói mà im lâu hơn số giây này, app tính là ngập ngừng.")
            Text("Ngưỡng ngập ngừng khi nói: ${v.toInt()}s", style = MaterialTheme.typography.titleMedium)
            Slider(v, { v = it }, valueRange = 2f..10f, steps = 7, onValueChangeFinished = { upd { it.copy(hesitationSec = v.toInt()) } })
        }
        SettingsSheet.THEME -> SettingsSheetFrame("Chủ đề", ::closeSheet) {
            ChoiceList(listOf("system" to "Theo máy", "light" to "Sáng", "dark" to "Tối"), p.darkMode) { k -> upd { it.copy(darkMode = k) }; closeSheet() }
        }
        SettingsSheet.AI -> SettingsSheetFrame(null, ::closeSheet) {
            // AiStatusCard carries its own "AI tutor offline" title.
            AiStatusCard(ai, onDownload = { appScope.launch { app.tutor.download() } }, onRetry = { appScope.launch { app.tutor.reload() } })
            Spacer(Modifier.height(16.dp))
            Text("Chạy AI bằng", style = MaterialTheme.typography.titleSmall)
            Spacer(Modifier.height(8.dp))
            val backends = listOf("CPU", "GPU")
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                backends.forEachIndexed { i, b ->
                    SegmentedButton(
                        selected = p.aiBackend == b,
                        onClick = { upd { it.copy(aiBackend = b) }; app.tutor.backend = b; appScope.launch { app.tutor.reload() } },
                        shape = SegmentedButtonDefaults.itemShape(i, backends.size),
                    ) { Text(b) }
                }
            }
            SheetHelp("CPU nạp nhanh, GPU trả lời nhanh.")
            if (ai is AiStatus.Ready || app.tutor.modelFile.exists()) {
                TextButton(onClick = { ask(SettingsDialog.DELETE_AI) }) { Text("Xoá model AI (giải phóng 1.6 GB)") }
            }
        }
        SettingsSheet.PRON -> SettingsSheetFrame("Chấm phát âm từng âm", ::closeSheet) {
            Text(
                when (pron) {
                    PronStatus.Ready -> "Mô hình đã sẵn sàng (357 MB, chạy offline)."
                    is PronStatus.Downloading -> "Đang tải..."
                    else -> "Chưa tải. Mở Luyện tập -> Phòng phát âm để tải (357 MB)."
                },
                style = MaterialTheme.typography.bodyMedium,
            )
            if (pron is PronStatus.Ready) TextButton(onClick = { ask(SettingsDialog.DELETE_PRON) }) { Text("Xoá mô hình chấm âm (giải phóng 357 MB)") }
        }
        SettingsSheet.LIMITS -> SettingsSheetFrame("Giới hạn cần biết", ::closeSheet) {
            Text(LIMITS_TEXT, style = MaterialTheme.typography.bodyMedium)
        }
        null -> Unit
    }

    // ---------------- dialogs ----------------
    when (dialog) {
        SettingsDialog.NAME -> {
            var name by rememberSaveable { mutableStateOf(p.name) }
            AlertDialog(
                onDismissRequest = ::closeDialog,
                title = { Text("Tên hiển thị") },
                text = { OutlinedTextField(name, { name = it }, label = { Text("Tên") }, singleLine = true, modifier = Modifier.fillMaxWidth()) },
                confirmButton = { TextButton(onClick = { upd { it.copy(name = name.trim()) }; closeDialog() }) { Text("Lưu") } },
                dismissButton = { TextButton(onClick = ::closeDialog) { Text("Huỷ") } },
            )
        }
        SettingsDialog.TIME -> {
            // Clock dial only: on the emulator, typing into TimeInput's hour field (Material 3 1.3.1) did not take
            // the new hour, while the dial set 18:45 correctly.
            val state = rememberTimePickerState(initialHour = p.reminderHour, initialMinute = p.reminderMinute, is24Hour = true)
            AlertDialog(
                onDismissRequest = ::closeDialog,
                title = { Text("Giờ nhắc học") },
                text = {
                    Column(Modifier.verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally) {
                        TimePicker(state)
                    }
                },
                confirmButton = {
                    TextButton(onClick = { upd { it.copy(reminderHour = state.hour, reminderMinute = state.minute) }; closeDialog() }) { Text("Lưu") }
                },
                dismissButton = { TextButton(onClick = ::closeDialog) { Text("Huỷ") } },
            )
        }
        SettingsDialog.DELETE_AI -> ConfirmDialog("Xoá model AI?", "AI tutor sẽ không dùng được cho tới khi tải lại 1.6 GB.", "Xoá", ::closeDialog) {
            scope.launch { app.tutor.deleteModel() }
        }
        SettingsDialog.DELETE_PRON -> ConfirmDialog("Xoá mô hình chấm âm?", "Phòng phát âm sẽ cần tải lại 357 MB.", "Xoá", ::closeDialog) {
            scope.launch { app.pron.deleteModel() }
        }
        SettingsDialog.CLEAR_CRASH -> ConfirmDialog("Xoá nhật ký lỗi?", "Nếu chưa gửi, thông tin về lần dừng đột ngột sẽ mất.", "Xoá", ::closeDialog) {
            CrashLog.clear(ctx); crash = ""
        }
        null -> Unit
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
                        say(runCatching { app.backup.restore(b); "Đã nhập: ${b.summaryVi()}" }.getOrElse { "Không nhập được: ${it.message}" })
                    }
                }) { Text("Thay") }
            },
            dismissButton = { TextButton(onClick = { pendingImport = null }) { Text("Huỷ") } },
        )
    }
}

// ---------------- building blocks ----------------

@Composable
private fun SettingsGroup(title: String, content: @Composable ColumnScope.() -> Unit) = Column {
    Text(
        title,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 4.dp, top = 16.dp, bottom = 8.dp).semantics { heading() },
    )
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) { Column(content = content) }
}

@Composable
private fun RowDivider() {
    HorizontalDivider(Modifier.padding(start = 56.dp), color = MaterialTheme.colorScheme.outlineVariant)
}

/** A row: icon, title, the current value under it, then a chevron when it opens something. */
@Composable
private fun SettingsRow(
    icon: ImageVector,
    title: String,
    value: String?,
    enabled: Boolean = true,
    chevron: Boolean = true,
    onClick: (() -> Unit)?,
) {
    val alpha = if (enabled) 1f else 0.38f
    Row(
        Modifier.fillMaxWidth()
            .heightIn(min = 56.dp)
            .then(if (onClick != null) Modifier.clickable(enabled = enabled, onClick = onClick) else Modifier)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.primary.copy(alpha = alpha), modifier = Modifier.size(24.dp))
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface.copy(alpha = alpha))
            if (value != null) Text(
                value, style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = alpha),
                maxLines = 2, overflow = TextOverflow.Ellipsis,
            )
        }
        if (chevron && onClick != null) Icon(Icons.Filled.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = alpha))
    }
}

/** A row that is one switch: a tap anywhere on it toggles. */
@Composable
private fun SwitchRow(icon: ImageVector, title: String, value: String?, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth()
            .heightIn(min = 56.dp)
            .toggleable(value = checked, role = Role.Switch, onValueChange = onChange)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(24.dp))
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            if (value != null) Text(value, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.width(12.dp))
        Switch(checked, onCheckedChange = null)
    }
}

/** A bottom sheet sized to its content, fully expanded, scrolling when taller than the screen. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SettingsSheetFrame(title: String?, onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    val state = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = state) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(start = 24.dp, end = 24.dp, bottom = 24.dp),
        ) {
            if (title != null) {
                Text(title, style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(bottom = 12.dp).semantics { heading() })
            }
            content()
        }
    }
}

@Composable
private fun SheetHelp(text: String) {
    Text(
        text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(bottom = 8.dp),
    )
}

/** A radio list; the whole row is the touch target. */
@Composable
private fun <T> ChoiceList(options: List<Pair<T, String>>, selected: T, onPick: (T) -> Unit) {
    Column(Modifier.selectableGroup()) {
        options.forEach { (k, label) ->
            Row(
                Modifier.fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .selectable(selected = selected == k, role = Role.RadioButton) { onPick(k) },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RadioButton(selected == k, onClick = null)
                Spacer(Modifier.width(16.dp))
                Text(label, style = MaterialTheme.typography.bodyLarge)
            }
        }
    }
}

@Composable
private fun ConfirmDialog(title: String, text: String, confirm: String, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(text) },
        confirmButton = { TextButton(onClick = { onConfirm(); onDismiss() }) { Text(confirm) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Huỷ") } },
    )
}

/**
 * Lists the phone's offline voices for the accent (UK or US) as chips: tapping one plays a sample and
 * picks it. Voices are labelled male or female when the engine's voice name tells. Also used by the
 * parent area of kids mode.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VoicePicker(accent: String, selected: String, onPick: (String) -> Unit) {
    val app = LocalApp.current
    val ctx = LocalContext.current
    val country = if (accent == "US") "US" else "GB"
    val sample = "Hello! Let's practise English together today."
    var voices by remember(country) { mutableStateOf(app.tts.voicesFor(country)) }
    // The TTS engine may still be starting on the first frame; read the list again shortly after.
    LaunchedEffect(country) { kotlinx.coroutines.delay(800); voices = app.tts.voicesFor(country) }
    Text("Chọn giọng ${if (country == "US") "Mỹ" else "Anh"} (bấm để nghe thử):", style = MaterialTheme.typography.bodyMedium)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(selected.isBlank() || voices.none { it.name == selected }, { onPick(""); app.tts.speak(sample) }, label = { Text("Mặc định") })
        voices.forEach { v -> FilterChip(selected == v.name, { onPick(v.name); app.tts.preview(v.name, sample) }, label = { Text(v.label) }) }
    }
    if (voices.none { it.label.startsWith("Nam") }) Text(
        "Chưa thấy giọng nam offline trên máy. Có thể cài thêm giọng trong cài đặt Android (Chuyển văn bản thành giọng nói), rồi quay lại đây.",
        style = MaterialTheme.typography.bodySmall,
    )
    TextButton(onClick = {
        runCatching { ctx.startActivity(android.content.Intent("com.android.settings.TTS_SETTINGS").addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)) }
    }) { Text("Mở cài đặt giọng đọc của Android") }
}

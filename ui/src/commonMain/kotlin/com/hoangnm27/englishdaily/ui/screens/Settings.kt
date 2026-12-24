package com.hoangnm27.englishdaily.ui.screens

import com.hoangnm27.englishdaily.ui.components.appFilterChipColors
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.hoangnm27.englishdaily.ai.AiStatus
import com.hoangnm27.englishdaily.data.Profile
import com.hoangnm27.englishdaily.data.SPEECH_RATE_MAX
import com.hoangnm27.englishdaily.data.SPEECH_RATE_MIN
import com.hoangnm27.englishdaily.data.Tracks
import com.hoangnm27.englishdaily.ui.components.LocalApp
import com.hoangnm27.englishdaily.ui.components.Screen
import com.hoangnm27.englishdaily.ui.components.TrackPicker
import com.hoangnm27.englishdaily.ui.fmtDecimal
import com.hoangnm27.englishdaily.ui.platform.Features
import com.hoangnm27.englishdaily.ui.twoDigits
import androidx.compose.foundation.lazy.LazyListScope
import kotlinx.coroutines.launch

// ======================= SETTINGS =======================
// One screen of grouped rows. Each row shows its current value; a tap opens a bottom sheet or a dialog sized to
// its content, switches sit on the row. docs/plans/v3.7.0-settings-sheets.md maps every control (S1-S31).

fun aiSummary(st: AiStatus): String = when (st) {
    is AiStatus.Ready -> "sẵn sàng"
    is AiStatus.Downloading -> "đang tải ${st.percent}%"
    AiStatus.Loading, AiStatus.Checking, AiStatus.Verifying -> "đang kiểm tra"
    is AiStatus.Failed -> "lỗi"
    AiStatus.NeedDownload -> "chưa tải"
    is AiStatus.Unavailable -> "không dùng được"
}

fun goalSummary(p: Profile): String = "${p.goalMinutes} phút"

fun tracksSummary(p: Profile): String = when {
    p.tracks == null -> "Mọi lĩnh vực"
    p.tracks!!.isEmpty() -> "Chỉ giao tiếp đời sống"
    else -> p.tracks!!.filter { it != Tracks.WORK }.map(Tracks::label).sorted().joinToString(", ")
}

fun reminderTime(p: Profile): String = "${twoDigits(p.reminderHour)}:${twoDigits(p.reminderMinute)}"

fun lookSummary(p: Profile): String = when (p.darkMode) { "light" -> "Sáng"; "dark" -> "Tối"; else -> "Theo máy" }

fun rateSummary(rate: Float): String = fmtDecimal(rate, 2) + "x"

/** Bottom sheets of the Settings screen; the open one is kept by name across a rotation. */
private enum class SettingsSheet { GOAL, LEVEL, TRACKS, VOICE, RATE, HESITATION, THEME, LIMITS }

/** Dialogs of the Settings screen. */
private enum class SettingsDialog { NAME, TIME, CLEAR_CRASH }

fun limitsText(f: Features): String =
    if (f.pronLab) "Ngoài Phòng phát âm, app chấm nói qua nhận diện giọng nói (máy có nghe ra đúng từ không). Phòng phát âm chấm " +
        "từng âm và ngữ điệu, chưa chấm trọng âm từ. Thời gian phản xạ tính từ lúc bấm micro tới khi bạn bắt đầu nói."
    else "App chấm nói qua nhận diện giọng nói (máy có nghe ra đúng từ không), chưa chấm từng âm, ngữ điệu và trọng âm. " +
        "Thời gian phản xạ tính từ lúc bấm micro tới khi bạn bắt đầu nói."

/** What the platform part of Settings can do on the screen: open sheets and dialogs by key, show a message. */
interface SettingsHost {
    fun openSheet(key: String)
    fun closeSheet()
    fun openDialog(key: String)
    fun closeDialog()
    fun say(text: String)
    fun update(f: (Profile) -> Profile)
}

/**
 * The platform part of Settings: rows inside the shared groups, groups of its own, and the sheets and dialogs it
 * owns (keys it opens through [SettingsHost]). Android puts the AI, pronunciation model, widget, reminder, backup and
 * offline speech pack here; iOS has none.
 */
class SettingsExtras(
    val voiceRows: @Composable ColumnScope.(SettingsHost) -> Unit = {},
    val afterVoice: LazyListScope.(SettingsHost) -> Unit = {},
    val lookRows: @Composable ColumnScope.(SettingsHost) -> Unit = {},
    val afterLook: LazyListScope.(SettingsHost) -> Unit = {},
    val sheet: @Composable (key: String, host: SettingsHost) -> Unit = { _, _ -> },
    val dialog: @Composable (key: String, host: SettingsHost) -> Unit = { _, _ -> },
    /** Screen-level parts: permission and file launchers, and dialogs that are not opened by key. */
    val overlay: @Composable (SettingsHost) -> Unit = {},
) {
    companion object { val None = SettingsExtras() }
}
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(back: () -> Unit, go: (String) -> Unit, extras: SettingsExtras = SettingsExtras.None) {
    val app = LocalApp.current
    val scope = rememberCoroutineScope()
    val p by app.prefs.profile.collectAsState(initial = Profile())
    val profiles by app.profiles.state.collectAsState()
    var crash by remember { mutableStateOf(app.platform.crashLog()) }
    var sheetName by rememberSaveable { mutableStateOf<String?>(null) }
    var dialogName by rememberSaveable { mutableStateOf<String?>(null) }
    // A key the shared screen does not own belongs to the platform part (extras).
    val sheet = SettingsSheet.entries.firstOrNull { it.name == sheetName }
    val dialog = SettingsDialog.entries.firstOrNull { it.name == dialogName }
    fun open(s: SettingsSheet) { sheetName = s.name }
    fun ask(d: SettingsDialog) { dialogName = d.name }
    fun closeSheet() { sheetName = null }
    fun closeDialog() { dialogName = null }
    fun upd(f: (Profile) -> Profile) { scope.launch { app.prefs.update(f) } }
    val snackbar = remember { SnackbarHostState() }
    fun say(text: String) { scope.launch { snackbar.showSnackbar(text) } }
    val host = remember {
        object : SettingsHost {
            override fun openSheet(key: String) { sheetName = key }
            override fun closeSheet() { sheetName = null }
            override fun openDialog(key: String) { dialogName = key }
            override fun closeDialog() { dialogName = null }
            override fun say(text: String) = say(text)
            override fun update(f: (Profile) -> Profile) = upd(f)
        }
    }
    extras.overlay(host)

    fun voiceSummary(pr: Profile): String {
        if (pr.accent == "MIX") return "Nhiều nước"
        val country = if (pr.accent == "US") "US" else "GB"
        val voice = app.tts.voicesFor(country).firstOrNull { it.name == pr.voice }?.label ?: "giọng mặc định"
        return (if (pr.accent == "US") "Mỹ" else "Anh") + " - $voice"
    }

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
                        SettingsRow(Icons.Filled.Mic, "Thời gian chờ gợi ý", "${p.hesitationSec} giây") { open(SettingsSheet.HESITATION) }
                        extras.voiceRows(this, host)
                    }
                }
                extras.afterVoice(this, host)
                item(key = "look") {
                    SettingsGroup("Giao diện") {
                        SettingsRow(Icons.Filled.Palette, "Chủ đề", lookSummary(p)) { open(SettingsSheet.THEME) }
                        extras.lookRows(this, host)
                    }
                }
                extras.afterLook(this, host)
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
                                app.platform.shareText(crash)
                            }
                            RowDivider()
                            SettingsRow(Icons.Filled.DeleteOutline, "Xoá nhật ký lỗi", null, chevron = false) { ask(SettingsDialog.CLEAR_CRASH) }
                        }
                        RowDivider()
                        SettingsRow(Icons.Filled.Info, "Giới hạn cần biết", "App chấm được gì, chưa chấm được gì") { open(SettingsSheet.LIMITS) }
                        RowDivider()
                        SettingsRow(Icons.Filled.Info, "Phiên bản", app.platform.versionName, chevron = false, onClick = null)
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
            Slider(v, { v = (it * 20).toInt() / 20f }, valueRange = SPEECH_RATE_MIN..SPEECH_RATE_MAX, onValueChangeFinished = { upd { it.copy(speechRate = v) } })
            TextButton(onClick = { app.tts.speak("Hello! Let's practise English together today.") }) { Text("Nghe thử") }
        }
        SettingsSheet.HESITATION -> SettingsSheetFrame("Thời gian chờ gợi ý", ::closeSheet) {
            var v by remember { mutableFloatStateOf(p.hesitationSec.toFloat()) }
            SheetHelp("Khi đang nói mà im lâu hơn số giây này, app tính là ngập ngừng.")
            Text("Thời gian chờ gợi ý khi nói: ${v.toInt()}s", style = MaterialTheme.typography.titleMedium)
            Slider(v, { v = it }, valueRange = 2f..10f, steps = 7, onValueChangeFinished = { upd { it.copy(hesitationSec = v.toInt()) } })
        }
        SettingsSheet.THEME -> SettingsSheetFrame("Chủ đề", ::closeSheet) {
            ChoiceList(listOf("system" to "Theo máy", "light" to "Sáng", "dark" to "Tối"), p.darkMode) { k -> upd { it.copy(darkMode = k) }; closeSheet() }
        }
        SettingsSheet.LIMITS -> SettingsSheetFrame("Giới hạn cần biết", ::closeSheet) {
            Text(limitsText(app.platform.features), style = MaterialTheme.typography.bodyMedium)
        }
        null -> sheetName?.let { extras.sheet(it, host) }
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
        SettingsDialog.CLEAR_CRASH -> ConfirmDialog("Xoá nhật ký lỗi?", "Nếu chưa gửi, thông tin về lần dừng đột ngột sẽ mất.", "Xoá", ::closeDialog) {
            app.platform.clearCrashLog(); crash = ""
        }
        null -> dialogName?.let { extras.dialog(it, host) }
    }
}

/** Opens a shared dialog from the platform part (the reminder time dialog is shared, its row is Android's). */
const val SETTINGS_DIALOG_TIME = "TIME"

// ---------------- building blocks ----------------

@Composable
fun SettingsGroup(title: String, content: @Composable ColumnScope.() -> Unit) = Column {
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
fun RowDivider() {
    HorizontalDivider(Modifier.padding(start = 56.dp), color = MaterialTheme.colorScheme.outlineVariant)
}

/** A row: icon, title, the current value under it, then a chevron when it opens something. */
@Composable
fun SettingsRow(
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
fun SwitchRow(icon: ImageVector, title: String, value: String?, checked: Boolean, onChange: (Boolean) -> Unit) {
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
fun SettingsSheetFrame(title: String?, onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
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
fun SheetHelp(text: String) {
    Text(
        text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(bottom = 8.dp),
    )
}

/** A radio list; the whole row is the touch target. */
@Composable
fun <T> ChoiceList(options: List<Pair<T, String>>, selected: T, onPick: (T) -> Unit) {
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
fun ConfirmDialog(title: String, text: String, confirm: String, onDismiss: () -> Unit, onConfirm: () -> Unit) {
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
    val country = if (accent == "US") "US" else "GB"
    val sample = "Hello! Let's practise English together today."
    var voices by remember(country) { mutableStateOf(app.tts.voicesFor(country)) }
    // The TTS engine may still be starting on the first frame; read the list again shortly after.
    LaunchedEffect(country) { kotlinx.coroutines.delay(800); voices = app.tts.voicesFor(country) }
    Text("Chọn giọng ${if (country == "US") "Mỹ" else "Anh"} (bấm để nghe thử):", style = MaterialTheme.typography.bodyMedium)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(selected.isBlank() || voices.none { it.name == selected }, { onPick(""); app.tts.speak(sample) }, label = { Text("Mặc định") }, colors = appFilterChipColors())
        voices.forEach { v -> FilterChip(selected == v.name, { onPick(v.name); app.tts.preview(v.name, sample) }, label = { Text(v.label) }, colors = appFilterChipColors()) }
    }
    val androidVoices = app.platform.features.voiceSettings
    if (voices.none { it.label.startsWith("Nam") }) Text(
        if (androidVoices) "Chưa thấy giọng nam offline trên máy. Có thể cài thêm giọng trong cài đặt Android (Chuyển văn bản thành giọng nói), rồi quay lại đây."
        else "Chưa thấy giọng nam trên máy. Có thể tải thêm giọng trong ứng dụng Cài đặt của iPhone (mục Trợ năng, Nội dung được đọc, Giọng nói), rồi quay lại đây.",
        style = MaterialTheme.typography.bodySmall,
    )
    if (androidVoices) TextButton(onClick = { app.platform.openSpeechSetup() }) { Text("Mở cài đặt giọng đọc của Android") }
}

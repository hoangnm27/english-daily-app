package com.hoangnm27.englishdaily.ui.screens

import com.hoangnm27.englishdaily.ui.components.appFilterChipColors
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.VisualTransformation
import com.hoangnm27.englishdaily.ui.components.LocalSnackbar
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hoangnm27.englishdaily.data.AgeGroup
import com.hoangnm27.englishdaily.data.Emoji
import com.hoangnm27.englishdaily.data.GateState
import com.hoangnm27.englishdaily.data.LearnerProfile
import com.hoangnm27.englishdaily.data.Pin
import com.hoangnm27.englishdaily.data.Prefs
import com.hoangnm27.englishdaily.data.nowMillis
import com.hoangnm27.englishdaily.data.ProfileStore
import com.hoangnm27.englishdaily.ui.components.InfoCard
import com.hoangnm27.englishdaily.ui.components.LocalApp
import com.hoangnm27.englishdaily.ui.components.LocalProfileSwitcher
import com.hoangnm27.englishdaily.ui.components.Pill
import com.hoangnm27.englishdaily.ui.components.Screen
import com.hoangnm27.englishdaily.ui.components.SectionTitle
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.hoangnm27.englishdaily.ui.components.appOutlinedColors

/** Name to show: profile 1 started without a name in the profile list, so fall back to a neutral word. */
fun LearnerProfile.displayName() = name.ifBlank { if (id == 1) "Bạn" else "Hồ sơ $id" }

/**
 * A round emoji avatar. In a picker pass [onClick] and [description]: the tile is then a radio button that says whether it
 * is [selected] and what it shows (the emoji is read out with its own name by the screen reader).
 */
@Composable
fun Avatar(cp: String, size: Int = 44, selected: Boolean = false, description: String? = null, onClick: (() -> Unit)? = null) {
    Box(
        Modifier.size(size.dp).clip(CircleShape)
            .background(MaterialTheme.colorScheme.secondaryContainer)
            .then(if (selected) Modifier.border(3.dp, MaterialTheme.colorScheme.primary, CircleShape) else Modifier)
            .then(
                if (onClick != null) Modifier.selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
                    .semantics { if (description != null) contentDescription = description }
                else Modifier,
            ),
        contentAlignment = Alignment.Center,
    ) { Text(Emoji.of(cp), fontSize = (size * 0.55f).sp) }
}

/** The daily-limit chips of a kid's profile (10, 15, 20, 30, 45 minutes or none). A change reaches the profile store at once. */
@Composable
fun LimitChips(profile: LearnerProfile, modifier: Modifier = Modifier) {
    val app = LocalApp.current
    val scope = rememberCoroutineScope()
    Row(modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        listOf(10, 15, 20, 30, 45, 0).forEach { m ->
            FilterChip(
                selected = profile.dailyLimitMin == m,
                onClick = { scope.launch { app.profiles.update { s -> s.copy(profiles = s.profiles.map { if (it.id == profile.id) it.copy(dailyLimitMin = m) else it }) } } },
                label = { Text(if (m == 0) "Không giới hạn" else "$m phút") },
                colors = appFilterChipColors(),
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProfilesScreen(back: () -> Unit) {
    val app = LocalApp.current
    val scope = rememberCoroutineScope()
    val switch = LocalProfileSwitcher.current
    val state by app.profiles.state.collectAsState()
    val me by app.prefs.profile.collectAsState(initial = null)
    var adding by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<LearnerProfile?>(null) }
    var pinMode by remember { mutableStateOf<String?>(null) } // set | change | clear
    var recovery by remember { mutableStateOf<String?>(null) }
    var confirmKid by remember { mutableStateOf<LearnerProfile?>(null) }
    val snackbar = LocalSnackbar.current

    Screen("Hồ sơ người học", back) { pad ->
        Column(
            Modifier.fillMaxSize().padding(pad).padding(16.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                "Mỗi người một hồ sơ: tiến độ, cấp độ và sổ lỗi riêng. Hồ sơ cho bé có giao diện, bài học và giới hạn thời gian riêng.",
                style = MaterialTheme.typography.bodyMedium,
            )
            state.profiles.forEach { p ->
                val active = p.id == state.activeId
                // The card is not a button any more: a touch on a chip or the delete link used to risk switching profile.
                InfoCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Avatar(p.avatar)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(if (p.id == 1 && p.name.isBlank()) (me?.name?.ifBlank { null } ?: p.displayName()) else p.displayName(), style = MaterialTheme.typography.titleMedium)
                            Text(p.age.labelVi + if (p.age.isKid && p.dailyLimitMin > 0) " - ${p.dailyLimitMin} phút/ngày" else "", style = MaterialTheme.typography.bodySmall)
                        }
                        if (active) Pill("Đang dùng", MaterialTheme.colorScheme.tertiary)
                        else FilledTonalButton(
                            onClick = { if (p.age.isKid) confirmKid = p else switch(p.id) },
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) { Text("Chuyển") }
                    }
                    if (!active && p.id != 1) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = { deleting = p }) { Text("Xoá") }
                    }
                    if (p.age.isKid) LimitChips(p, Modifier.padding(top = 8.dp))
                }
            }
            confirmKid?.let { k -> KidSwitchConfirm(k, state.hasPin, onDismiss = { confirmKid = null }) { confirmKid = null; switch(k.id) } }
            Button(onClick = { adding = true }, modifier = Modifier.fillMaxWidth()) { Text("Thêm hồ sơ") }
            Text("Bấm Chuyển trên một hồ sơ để dùng hồ sơ đó.", style = MaterialTheme.typography.bodySmall)

            SectionTitle("Mã PIN phụ huynh")
            Text(
                "Khi đang ở hồ sơ của bé, app hỏi PIN trước khi mở hồ sơ người lớn, khu phụ huynh hoặc cho thêm giờ. " +
                    "Khi đặt PIN, app đưa một mã khôi phục để dùng nếu quên PIN.",
                style = MaterialTheme.typography.bodySmall,
            )
            if (!state.hasPin) {
                OutlinedButton(colors = appOutlinedColors(), onClick = { pinMode = "set" }) { Text("Đặt PIN") }
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(colors = appOutlinedColors(), onClick = { pinMode = "change" }) { Text("Đổi PIN") }
                    TextButton(onClick = { pinMode = "clear" }) { Text("Tắt PIN") }
                }
            }
        }
    }

    if (adding) AddProfileDialog(app.profiles, onDismiss = { adding = false }) { p ->
        adding = false
        scope.launch {
            // A child's profile skips the placement test and the adult reminder; an adult's starts at onboarding.
            app.platform.prefsFor(p.prefsName).update {
                it.copy(
                    onboarded = p.age.isKid, name = p.name, level = "A1", accent = "UK",
                    reminderOn = !p.age.isKid, goalMinutes = if (p.age.isKid) p.dailyLimitMin else 30,
                )
            }
            snackbar("Đã tạo hồ sơ ${p.displayName()}")
        }
    }
    deleting?.let { p ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text("Xoá hồ sơ ${p.displayName()}?") },
            text = { Text("Toàn bộ tiến độ, sổ lỗi và cài đặt của hồ sơ này sẽ bị xoá và không lấy lại được.") },
            confirmButton = {
                TextButton(onClick = {
                    deleting = null
                    scope.launch { app.platform.deleteProfile(p.id) }
                }) { Text("Xoá hẳn") }
            },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text("Huỷ") } },
        )
    }
    when (pinMode) {
        "set" -> NewPinDialog(onDismiss = { pinMode = null }) { pin ->
            pinMode = null
            scope.launch { recovery = app.profiles.setPin(pin) }
        }
        "change" -> PinDialog(app.profiles, "Nhập PIN hiện tại", onDismiss = { pinMode = null }) { pinMode = "set" }
        "clear" -> PinDialog(app.profiles, "Nhập PIN để tắt", onDismiss = { pinMode = null }) {
            pinMode = null
            scope.launch { app.profiles.clearPin() }
        }
    }
    recovery?.let { code -> RecoveryCodeDialog(code) { recovery = null } }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddProfileDialog(store: ProfileStore, onDismiss: () -> Unit, onCreated: (LearnerProfile) -> Unit) {
    val app = LocalApp.current
    val scope = rememberCoroutineScope()
    val avatars = app.content.kids.pack.avatars
    var name by remember { mutableStateOf("") }
    val kids = app.platform.features.kids
    var age by remember { mutableStateOf(if (kids) AgeGroup.KID_6_8 else AgeGroup.ADULT) }
    var avatar by remember { mutableStateOf(avatars.first()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Hồ sơ mới") },
        text = {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(name, { name = it.take(20) }, label = { Text("Tên") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Text("Dành cho")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    AgeGroup.entries.filter { kids || !it.isKid }.forEach { g -> FilterChip(age == g, { age = g }, label = { Text(g.labelVi) }, colors = appFilterChipColors()) }
                }
                Text("Hình đại diện")
                FlowRow(Modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    avatars.forEach { a -> Avatar(a, 48, selected = a == avatar, description = "Hình đại diện: ${Emoji.of(a)}") { avatar = a } }
                }
            }
        },
        confirmButton = {
            TextButton(enabled = name.isNotBlank(), onClick = { scope.launch { onCreated(store.add(name, age, avatar)) } }) { Text("Tạo") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Huỷ") } },
    )
}

/** Asks for a new PIN twice. */
@Composable
fun NewPinDialog(onDismiss: () -> Unit, onSet: (String) -> Unit) {
    var a by remember { mutableStateOf("") }
    var b by remember { mutableStateOf("") }
    val ok = Pin.isValid(a) && a == b
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Đặt PIN mới") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                PinField(a, "PIN (4-8 số)") { a = it }
                PinField(b, "Nhập lại PIN") { b = it }
                if (b.isNotEmpty() && a != b) Text("Hai lần nhập chưa giống nhau.", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = { TextButton(enabled = ok, onClick = { onSet(a) }) { Text("Lưu") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Huỷ") } },
    )
}

@Composable
private fun PinField(value: String, label: String, onChange: (String) -> Unit) {
    // Off by default; the eye shows what was typed, for a learner who cannot tell whether a digit went in.
    var shown by remember { mutableStateOf(false) }
    OutlinedTextField(
        value, { v -> onChange(v.filter { it.isDigit() }.take(8)) }, label = { Text(label) }, singleLine = true,
        visualTransformation = if (shown) VisualTransformation.None else PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
        trailingIcon = {
            IconButton(onClick = { shown = !shown }, modifier = Modifier.semantics { stateDescription = if (shown) "đang hiện" else "đang ẩn" }) {
                Icon(if (shown) Icons.Filled.VisibilityOff else Icons.Filled.Visibility, if (shown) "Ẩn PIN" else "Hiện PIN")
            }
        },
        modifier = Modifier.fillMaxWidth(),
    )
}

/**
 * Checks the parent PIN before [onOk]. Without a PIN set, a simple sum stands in as a parent gate, so a
 * young child does not wander into the adult side by tapping. Every kind of wrong answer counts toward one throttle
 * that lives in the device prefs ([com.hoangnm27.englishdaily.data.GateState]): after five misses each further miss
 * shuts the dialog for 30 s, doubling up to 15 minutes, and that holds after the app is closed and opened again.
 */
@Composable
fun PinDialog(store: ProfileStore, title: String = "Nhập PIN phụ huynh", onDismiss: () -> Unit, onOk: () -> Unit) {
    val app = LocalApp.current
    val device = app.device
    val scope = rememberCoroutineScope()
    val state by store.state.collectAsState()
    val hasPin = state.hasPin
    var pin by remember { mutableStateOf("") }
    var wrong by remember { mutableStateOf(false) }
    var forgot by remember { mutableStateOf(false) }
    var code by remember { mutableStateOf("") }
    val (x, y) = remember { (6..9).random() to (3..9).random() }
    // null until the stored state is read: the confirm button stays off, so a reopened dialog cannot skip a lock.
    var gate by remember { mutableStateOf<GateState?>(null) }
    var busy by remember { mutableStateOf(false) }
    var lockLeft by remember { mutableStateOf(0L) }
    // A store that cannot be read must not leave the button off for good: fall back to an open gate.
    LaunchedEffect(Unit) { gate = runCatching { device.gateState(nowMillis()) }.getOrDefault(GateState()) }
    LaunchedEffect(gate) {
        val g = gate ?: return@LaunchedEffect
        while (true) {
            lockLeft = g.lockLeftSec(nowMillis())
            if (lockLeft <= 0) break
            delay(1000)
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (forgot) "Quên PIN" else if (hasPin) title else "Dành cho người lớn") },
        text = {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                when {
                    forgot -> {
                        Text("Nhập mã khôi phục bạn đã ghi lại khi đặt PIN. PIN sẽ được tắt để đặt PIN mới.")
                        OutlinedTextField(code, { code = it.take(12) }, label = { Text("Mã khôi phục") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    }
                    hasPin -> PinField(pin, "PIN") { pin = it; wrong = false }
                    else -> {
                        Text("$x + $y = ?", fontSize = 24.sp, fontWeight = FontWeight.Bold)
                        OutlinedTextField(pin, { v -> pin = v.filter { it.isDigit() }.take(3); wrong = false }, label = { Text("Đáp án") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                    }
                }
                if (wrong) Text("Chưa đúng, thử lại.", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                if (lockLeft > 0) Text("Sai nhiều lần. Thử lại sau $lockLeft giây.", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                if (hasPin && !forgot) TextButton(onClick = { forgot = true; wrong = false }) { Text("Quên PIN?") }
            }
        },
        confirmButton = {
            TextButton(enabled = gate != null && lockLeft == 0L && !busy, onClick = {
                scope.launch {
                    busy = true
                    try {
                        // The stored state is read again at the tap, so two dialogs or a late clock change cannot skip a lock.
                        val st = runCatching { device.gateState(nowMillis()) }.getOrDefault(GateState())
                        gate = st
                        if (st.lockLeftSec(nowMillis()) > 0) return@launch
                        val pass = when {
                            forgot -> store.checkRecovery(code)
                            hasPin -> store.checkPin(pin)
                            else -> pin.toIntOrNull() == x + y
                        }
                        if (pass) {
                            // The dialog may leave the screen at once: finish the write first, it must not be cancelled.
                            withContext(NonCancellable) { runCatching { device.gateOk() } }
                            if (forgot) {
                                app.scope.launch { store.clearPin() }
                                app.platform.toast("Đã tắt PIN. Vào Hồ sơ người học để đặt PIN mới.", long = true)
                            }
                            onOk()
                        } else {
                            wrong = true
                            gate = withContext(NonCancellable) { runCatching { device.gateMiss(nowMillis()) }.getOrDefault(GateState()) }
                        }
                    } finally {
                        busy = false
                    }
                }
            }) { Text("Xác nhận") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Huỷ") } },
    )
}

@Composable
private fun RecoveryCodeDialog(code: String, onDone: () -> Unit) {
    AlertDialog(
        onDismissRequest = {},
        title = { Text("Ghi lại mã khôi phục") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Nếu quên PIN, mã này giúp tắt PIN. App chỉ hiện mã một lần.")
                Text(code, fontSize = 26.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
            }
        },
        confirmButton = { TextButton(onClick = onDone) { Text("Tôi đã ghi lại") } },
    )
}

/**
 * Asked before switching to a kid profile, from Home or from this screen: going back to an adult profile needs
 * the parent PIN, or a sum when no PIN is set, so a slip onto a kid profile is not free to undo.
 */
@Composable
fun KidSwitchConfirm(target: LearnerProfile, hasPin: Boolean, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Chuyển sang hồ sơ của ${target.displayName()}?") },
        text = { Text(if (hasPin) "Quay lại hồ sơ người lớn cần mã PIN." else "Quay lại hồ sơ người lớn cần giải một phép tính.") },
        confirmButton = { TextButton(onClick = onConfirm) { Text("Chuyển") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Huỷ") } },
    )
}

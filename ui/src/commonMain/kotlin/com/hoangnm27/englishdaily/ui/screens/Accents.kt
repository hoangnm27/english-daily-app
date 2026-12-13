package com.hoangnm27.englishdaily.ui.screens

import com.hoangnm27.englishdaily.ui.components.appFilterChipColors
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.verticalScroll
import com.hoangnm27.englishdaily.data.AccentSpeaker
import com.hoangnm27.englishdaily.ui.components.InfoCard
import com.hoangnm27.englishdaily.ui.components.LocalApp
import com.hoangnm27.englishdaily.ui.components.Pill
import com.hoangnm27.englishdaily.ui.components.Screen
import com.hoangnm27.englishdaily.ui.theme.Bad
import com.hoangnm27.englishdaily.ui.theme.Good
import com.hoangnm27.englishdaily.ui.theme.RetroTeal
import kotlinx.coroutines.launch
import com.hoangnm27.englishdaily.ui.components.appOutlinedColors

private val countryVi = mapOf(
    "UK" to "Anh", "USA" to "Mỹ", "Australia" to "Úc", "Ireland" to "Ireland", "India" to "Ấn Độ",
    "Pakistan" to "Pakistan", "Nigeria" to "Nigeria", "Philippines" to "Philippines", "Singapore" to "Singapore",
    "Vietnam" to "Việt Nam",
)

fun countryNameVi(c: String) = countryVi[c] ?: c

private fun AccentSpeaker.describeVi(): String {
    val who = if (gender == "female") "Nữ" else "Nam"
    val place = if (city.isNotBlank()) ", $city" else ""
    return "$who, $age tuổi$place - tiếng mẹ đẻ: $nativeLanguage"
}

/**
 * Many accents, one paragraph: the Speech Accent Archive has speakers from every country read the same text,
 * so the learner hears only the accent change. "Nghe" lists speakers by country; "Đoán giọng" is a quiz.
 */
@Composable
fun AccentsScreen(back: () -> Unit) {
    val app = LocalApp.current
    var tab by remember { mutableIntStateOf(0) }
    DisposableEffect(Unit) { onDispose { app.audio.stop() } }
    Screen("Nghe nhiều giọng", back) { pad ->
        Column(Modifier.fillMaxSize().padding(pad)) {
            // The control PronLab uses for its two modes: a segmented row, not a tab bar.
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
                listOf("Nghe", "Đoán giọng").forEachIndexed { i, label ->
                    SegmentedButton(
                        selected = tab == i, onClick = { tab = i; app.audio.stop() },
                        shape = SegmentedButtonDefaults.itemShape(i, 2),
                    ) { Text(label) }
                }
            }
            if (tab == 0) ListenTab() else GuessTab()
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ListenTab() {
    val app = LocalApp.current
    val data = app.content.accents
    val countries = remember { data.speakers.map { it.country }.distinct() }
    var country by remember { mutableStateOf<String?>("Pakistan") }
    var playing by remember { mutableStateOf<String?>(null) }
    var showText by remember { mutableStateOf(false) }
    LazyColumn(
        contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            InfoCard {
                Text("Cùng một đoạn văn, nhiều người đọc", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Mọi người đọc cùng một đoạn, nên bạn chỉ nghe thấy giọng khác nhau. Nghe giọng Anh và Pakistan trước (khách hàng và PO của bạn), " +
                        "rồi so: âm r cuối từ, âm th, chỗ nhấn, tốc độ. Lần đầu nhìn chữ, lần sau nghe không nhìn.",
                    style = MaterialTheme.typography.bodySmall,
                )
                TextButton(onClick = { showText = !showText }) { Text(if (showText) "Ẩn đoạn văn" else "Xem đoạn văn") }
                if (showText) Text(data.paragraph, style = MaterialTheme.typography.bodyMedium)
            }
        }
        item {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(country == null, { country = null }, label = { Text("Tất cả") }, colors = appFilterChipColors())
                countries.forEach { c -> FilterChip(country == c, { country = c }, label = { Text(countryNameVi(c)) }, colors = appFilterChipColors()) }
            }
        }
        items(data.speakers.filter { country == null || it.country == country }, key = { it.id }) { s ->
            InfoCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Pill(countryNameVi(s.country), RetroTeal)
                        Text(s.describeVi(), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 4.dp))
                        Text("${s.durationSec} giây", style = MaterialTheme.typography.labelSmall)
                    }
                    IconButton(onClick = {
                        if (playing == s.id) { app.audio.stop(); playing = null }
                        else { playing = s.id; app.audio.playAsset(s.file) { playing = null } }
                    }) {
                        Icon(if (playing == s.id) Icons.Filled.Stop else Icons.Filled.PlayArrow, if (playing == s.id) "Dừng" else "Nghe")
                    }
                }
            }
        }
        item {
            Text(
                "Ghi âm: ${data.source}, giấy phép ${data.license}.",
                style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GuessTab() {
    val app = LocalApp.current
    val scope = rememberCoroutineScope()
    val speakers = app.content.accents.speakers
    val countries = remember { speakers.map { it.country }.distinct() }
    fun newRound(): Pair<AccentSpeaker, List<String>> {
        val s = speakers.random()
        val options = (countries.filter { it != s.country }.shuffled().take(3) + s.country).shuffled()
        return s to options
    }
    var round by remember { mutableStateOf(newRound()) }
    var picked by remember { mutableStateOf<String?>(null) }
    var done by remember { mutableIntStateOf(0) }
    var right by remember { mutableIntStateOf(0) }
    var playing by remember { mutableStateOf(false) }
    val (s, options) = round

    // Scrolls: at a large font the options, the answer card and "Câu tiếp" no longer fit one screen.
    Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Câu ${if (picked == null) done + 1 else done} - đúng $right/$done", style = MaterialTheme.typography.labelLarge)
        InfoCard {
            Text("Nghe rồi đoán người này đến từ đâu", style = MaterialTheme.typography.titleMedium)
            Text("Không cần đúng hết. Mục tiêu là tai quen với nhiều giọng, để khi gặp thật không bị bất ngờ.", style = MaterialTheme.typography.bodySmall)
            Button(onClick = {
                if (playing) { app.audio.stop(); playing = false }
                else { playing = true; app.audio.playAsset(s.file) { playing = false } }
            }, modifier = Modifier.padding(top = 8.dp)) { Text(if (playing) "Dừng" else "Nghe") }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            options.forEach { c ->
                val color = when {
                    picked == null -> null
                    c == s.country -> Good
                    c == picked -> Bad
                    else -> null
                }
                OutlinedButton(colors = appOutlinedColors(), onClick = {
                    if (picked == null) { picked = c; done++; if (c == s.country) right++ }
                }) { Text(countryNameVi(c), color = color ?: MaterialTheme.colorScheme.primary, fontWeight = if (color != null) FontWeight.Bold else null) }
            }
        }
        if (picked != null) {
            InfoCard {
                Text(if (picked == s.country) "Đúng" else "Người này đến từ ${countryNameVi(s.country)}", fontWeight = FontWeight.Bold, color = if (picked == s.country) Good else Bad)
                Text(s.describeVi(), style = MaterialTheme.typography.bodySmall)
            }
            Button(onClick = {
                app.audio.stop(); playing = false
                if (done % 10 == 0) scope.launch { app.progress.addXp(5) }
                round = newRound(); picked = null
            }, modifier = Modifier.fillMaxWidth()) { Text("Câu tiếp") }
        }
    }
}


package com.hoangnm27.englishdaily.ui.kids

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.hoangnm27.englishdaily.core.weekdayShortVi
import com.hoangnm27.englishdaily.data.Emoji
import com.hoangnm27.englishdaily.data.LearnerProfile
import com.hoangnm27.englishdaily.ui.centeredColumn
import com.hoangnm27.englishdaily.ui.components.LocalApp
import com.hoangnm27.englishdaily.ui.components.LocalProfileSwitcher
import com.hoangnm27.englishdaily.ui.components.appOutlinedColors
import com.hoangnm27.englishdaily.ui.components.rememberToday
import com.hoangnm27.englishdaily.ui.screens.LimitChips
import com.hoangnm27.englishdaily.ui.screens.VoicePicker
import com.hoangnm27.englishdaily.ui.screens.displayName
import kotlinx.coroutines.launch

/**
 * The parent area, behind the PIN. [kid] is read live from the profile store, so a chip here changes the limit for the home
 * bar and the lock-out at once. Deleting or adding a profile stays in the adult profile: the active profile cannot be deleted.
 */
@Composable
internal fun ParentArea(kid: LearnerProfile, usedMin: Int, bonusMin: Int, back: () -> Unit) {
    val app = LocalApp.current
    val switch = LocalProfileSwitcher.current
    val state by app.profiles.state.collectAsState()
    val lessons by app.progress.lessons.collectAsState(initial = emptyList())
    val days by app.progress.recentDays.collectAsState(initial = emptyList())
    val p by app.prefs.profile.collectAsState(initial = null)
    val today = rememberToday()
    val done = lessons.filter { it.id.startsWith("kid:") }
    val scope = rememberCoroutineScope()
    Column(Modifier.fillMaxSize()) {
        KidBar("Khu phụ huynh", back)
        // The scroll spans the whole width; the content keeps the reading width, centred, as on the adult screens.
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
        Column(Modifier.centeredColumn().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("${kid.displayName()} - ${kid.age.labelVi}", style = MaterialTheme.typography.titleLarge)
            Text(
                if (kid.dailyLimitMin > 0) "Hôm nay: $usedMin / ${kid.dailyLimitMin + bonusMin} phút" else "Hôm nay: $usedMin phút (không giới hạn)",
                style = MaterialTheme.typography.bodyLarge,
            )
            Text("Giới hạn mỗi ngày", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 4.dp))
            LimitChips(kid)
            WeekChart(lastSevenDays(days, today, todayMinutes = usedMin))
            Text("Hoạt động đã xong: ${done.size}. Nhãn dán: ${p?.stickers?.split(',')?.count { it.isNotBlank() } ?: 0}.", style = MaterialTheme.typography.bodyLarge)
            p?.let { pr ->
                Text("Giọng đọc cho bé", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 8.dp))
                VoicePicker(pr.accent, pr.voice) { v -> scope.launch { app.prefs.update { it.copy(voice = v) } } }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Đọc giọng cao hơn (trẻ em thường thích hơn)", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                    Switch(pr.highPitch, { on -> scope.launch { app.prefs.update { it.copy(highPitch = on) } } })
                }
                Text("Máy không có giọng trẻ em thật; giọng cao hơn là giọng người lớn được nâng tông.", style = MaterialTheme.typography.bodySmall)
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 8.dp)) {
                    Text("Giao diện tối vào buổi tối (từ 19:00 đến 06:00)", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                    Switch(pr.kidNight, { on -> scope.launch { app.prefs.update { it.copy(kidNight = on) } } })
                }
            }
            Text("Chuyển sang hồ sơ", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 8.dp))
            state.profiles.filter { it.id != kid.id }.forEach { other ->
                OutlinedButton(colors = appOutlinedColors(), onClick = { switch(other.id) }, modifier = Modifier.fillMaxWidth()) {
                    Text(Emoji.of(other.avatar) + "  " + other.displayName() + " (" + other.age.labelVi + ")")
                }
            }
            // The active profile cannot be deleted, so adding and removing profiles stays with the adults.
            Text("Thêm hoặc xoá hồ sơ: trong hồ sơ người lớn", style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 4.dp))
        }
        }
    }
}

/** Minutes studied on each of the last seven days, today last and highlighted. A screen reader gets one sentence, not seven bars. */
@Composable
private fun WeekChart(bars: List<DayBar>) {
    val top = maxOf(bars.maxOf { it.minutes }, 1)
    val summary = weekChartSummary(bars, weekdayShortVi)
    Row(
        Modifier.fillMaxWidth().height(132.dp).clearAndSetSemantics { contentDescription = summary },
        horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Bottom,
    ) {
        bars.forEach { b ->
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Bottom) {
                Text("${b.minutes}", style = MaterialTheme.typography.bodySmall)
                Box(
                    Modifier.padding(vertical = 3.dp).width(24.dp).height((72 * b.minutes / top).coerceAtLeast(3).dp)
                        .clip(RoundedCornerShape(6.dp)).background(if (b.isToday) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.tertiary),
                )
                Text(
                    weekdayShortVi[b.weekday], style = MaterialTheme.typography.bodyMedium,
                    fontWeight = if (b.isToday) FontWeight.Bold else null,
                    color = if (b.isToday) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

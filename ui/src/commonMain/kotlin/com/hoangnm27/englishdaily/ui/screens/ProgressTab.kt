package com.hoangnm27.englishdaily.ui.screens

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.BoxWithConstraints
import com.hoangnm27.englishdaily.ui.tabInsets
import com.hoangnm27.englishdaily.ui.tabPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.hoangnm27.englishdaily.data.Profile
import com.hoangnm27.englishdaily.data.Srs
import com.hoangnm27.englishdaily.data.today
import com.hoangnm27.englishdaily.ui.components.InfoCard
import com.hoangnm27.englishdaily.ui.components.LocalApp
import com.hoangnm27.englishdaily.ui.components.latencyText
import com.hoangnm27.englishdaily.ui.theme.Gold
import com.hoangnm27.englishdaily.ui.theme.Good
import com.hoangnm27.englishdaily.ui.theme.Warn
import com.hoangnm27.englishdaily.ui.components.appOutlinedColors

// ======================= PROGRESS =======================

@Composable
fun ProgressScreen(go: (String) -> Unit) {
    val app = LocalApp.current
    val days by app.progress.recentDays.collectAsState(initial = emptyList())
    val stats by app.progress.stats.collectAsState(initial = null)
    val tests by app.progress.tests.collectAsState(initial = emptyList())
    val attempts by app.progress.attempts.collectAsState(initial = emptyList())
    val cards by app.progress.allCards.collectAsState(initial = emptyList())
    val errors by app.progress.errors.collectAsState(initial = emptyList())
    val profile by app.prefs.profile.collectAsState(initial = Profile())

    BoxWithConstraints(Modifier.fillMaxSize().tabInsets()) {
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = tabPadding(maxWidth, com.hoangnm27.englishdaily.ui.ReadingMax),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item { Text("Tiến bộ", style = MaterialTheme.typography.headlineMedium) }
            item {
                Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatTile(Icons.Filled.LocalFireDepartment, Warn, "${stats?.streak ?: 0}", "chuỗi ngày", Modifier.weight(1f).fillMaxHeight())
                    StatTile(Icons.Filled.Bolt, Gold, "${stats?.totalXp ?: 0}", "tổng XP", Modifier.weight(1f).fillMaxHeight())
                    StatTile(Icons.Filled.CheckCircle, Good, "${stats?.daysLearned ?: 0}", "ngày đã học", Modifier.weight(1f).fillMaxHeight())
                }
            }
            item {
                InfoCard {
                    Text("Trình độ: ${profile.level}", style = MaterialTheme.typography.titleMedium)
                    tests.firstOrNull()?.let { t ->
                        SkillBar("Ngữ pháp", t.grammar); SkillBar("Từ vựng", t.vocab); SkillBar("Nghe", t.listening); SkillBar("Nói (ước lượng)", t.speaking)
                        if (tests.size > 1) {
                            val prev = tests[1]
                            val d = (t.grammar + t.vocab + t.listening + t.speaking) - (prev.grammar + prev.vocab + prev.listening + prev.speaking)
                            Text(
                                "So với lần trước (${prev.cefr}): ${if (d >= 0) "+" else ""}${d / 4} điểm trung bình",
                                color = if (d >= 0) Good else Warn, modifier = Modifier.padding(top = 6.dp),
                            )
                        }
                        Text(
                            "Điểm nói hiện chỉ ước lượng theo nội dung và độ dài câu trả lời, chưa chấm phát âm.",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                    } ?: Text("Chưa có bài kiểm tra - trình độ đang lấy theo lựa chọn lúc đầu")
                    if (tests.isEmpty()) OutlinedButton(colors = appOutlinedColors(), onClick = { go("test/placement") }, modifier = Modifier.padding(top = 8.dp)) { Text("Làm bài kiểm tra đầu vào") }
                    else OutlinedButton(colors = appOutlinedColors(), onClick = { go("test/weekly") }, modifier = Modifier.padding(top = 8.dp)) { Text("Kiểm tra lại ngay") }
                }
            }
            item {
                val checks = days.filter { it.checkScore != null }.sortedBy { it.day }.takeLast(30)
                InfoCard {
                    Text("Điểm kiểm tra hằng ngày", style = MaterialTheme.typography.titleMedium)
                    if (checks.size < 2) Text("Làm bài kiểm tra hôm nay vài ngày để thấy biểu đồ.", style = MaterialTheme.typography.bodySmall)
                    else LineChart(checks.map { it.checkScore!!.toFloat() }, MaterialTheme.colorScheme.primary)
                }
            }
            item {
                val speech = attempts.filter { it.latencyMs > 0 && it.kind in setOf("quick", "roleplay", "story", "check", "tutor") }
                val byDay = speech.groupBy { it.at / 86_400_000L }.entries.sortedBy { it.key }.map { it.value }.map { l -> l.map { it.latencyMs }.average().toFloat() / 1000f }.takeLast(30)
                InfoCard {
                    Text("Tốc độ phản xạ (giây, càng thấp càng tốt)", style = MaterialTheme.typography.titleMedium)
                    if (byDay.size < 2) Text("Luyện nói vài ngày để thấy xu hướng.", style = MaterialTheme.typography.bodySmall)
                    else LineChart(byDay, MaterialTheme.colorScheme.tertiary)
                    if (speech.isNotEmpty()) Text(
                        "Trung bình 20 câu gần nhất: ${latencyText(speech.take(20).map { it.latencyMs }.average().toLong())} - ngưỡng ngập ngừng ${profile.hesitationSec}s",
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
            item {
                InfoCard {
                    Text("Từ vựng", style = MaterialTheme.typography.titleMedium)
                    val byStage = cards.groupBy { if (it.stage >= Srs.MASTERED) 6 else it.stage }
                    Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                        (1..6).forEach { s ->
                            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("${byStage[s]?.size ?: 0}", fontWeight = FontWeight.Bold)
                                Text(Srs.stageLabel(s), style = MaterialTheme.typography.labelSmall, textAlign = TextAlign.Center, minLines = 2)
                            }
                        }
                    }
                    Text("Đến hạn ôn hôm nay: ${cards.count { it.dueDay <= today() && it.stage < Srs.MASTERED }}", modifier = Modifier.padding(top = 6.dp))
                }
            }
            item {
                InfoCard(onClick = { go("errors") }) {
                    Text("Sổ lỗi (${errors.size})", style = MaterialTheme.typography.titleMedium)
                    errors.take(5).forEach { e ->
                        HorizontalDivider(Modifier.padding(vertical = 6.dp))
                        Text("Bạn nói: ${e.wrong}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                        Text("Nên nói: ${e.correct}", style = MaterialTheme.typography.bodySmall, color = Good)
                    }
                    if (errors.isNotEmpty()) Text("Bấm để ôn lại", style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(top = 6.dp))
                }
            }
            item {
                InfoCard {
                    Text("30 ngày gần nhất", style = MaterialTheme.typography.titleMedium)
                    val active = days.associateBy { it.day }
                    Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                        (29 downTo 0).forEach { back ->
                            val xp = active[today() - back]?.xp ?: 0
                            Box(
                                Modifier.weight(1f).height(26.dp).clip(RoundedCornerShape(3.dp)).background(
                                    when { xp >= 60 -> Good; xp >= 20 -> Good.copy(alpha = 0.55f); xp > 0 -> Good.copy(alpha = 0.25f); else -> MaterialTheme.colorScheme.surfaceVariant }
                                )
                            )
                        }
                    }
                    val mins = days.firstOrNull { it.day == today() }?.seconds?.div(60) ?: 0
                    Text("Hôm nay đã học $mins phút / mục tiêu ${profile.goalMinutes} phút", style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 6.dp))
                }
            }
        }
    }
}

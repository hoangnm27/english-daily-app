package com.hoangnm27.englishdaily.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.hoangnm27.englishdaily.ui.components.InfoCard
import com.hoangnm27.englishdaily.ui.components.LevelChips
import com.hoangnm27.englishdaily.ui.components.LocalApp
import com.hoangnm27.englishdaily.ui.components.Pill
import com.hoangnm27.englishdaily.ui.components.Screen
import com.hoangnm27.englishdaily.ui.components.SectionTitle
import com.hoangnm27.englishdaily.ui.components.SpeakButton
import com.hoangnm27.englishdaily.ui.components.VideoChip
import com.hoangnm27.englishdaily.ui.theme.RetroTeal

/** Lessons on communication strategies for talking with people from many countries. */
@Composable
fun GlobalListScreen(back: () -> Unit, go: (String) -> Unit) {
    val app = LocalApp.current
    // These strategies help at every level, so the list starts on all levels.
    var lvl by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf<String?>(null) }
    val done by app.progress.lessons.collectAsState(initial = emptyList())
    val ids = done.map { it.id }.toSet()
    val links = app.content.sources.filter { it.pillar == "GLOBAL" }
    Screen("Giao tiếp quốc tế", back) { pad ->
        LazyColumn(
            Modifier.fillMaxSize().padding(pad),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                InfoCard {
                    Text("Nói để người nước nào cũng hiểu", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Phần lớn người nói tiếng Anh trên thế giới không phải người bản xứ. Mục tiêu là dễ hiểu, " +
                            "không phải giọng giống người Mỹ hay Anh: hỏi lại khi chưa rõ, kiểm tra lại số liệu, nói đơn giản, " +
                            "quen tai với nhiều giọng khác nhau.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
            item { LevelChips(lvl, { lvl = it }, app.content.global.groupingBy { it.level }.eachCount()) }
            items(app.content.global.filter { lvl == null || it.level == lvl }, key = { it.id }) { g ->
                InfoCard(onClick = { go("global/${g.id}") }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Pill(g.level, RetroTeal)
                            Text(g.title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 4.dp))
                            Text(g.titleVi, style = MaterialTheme.typography.bodySmall)
                        }
                        if (g.practiceId in ids) Text("Đã luyện", color = RetroTeal, fontWeight = FontWeight.Bold)
                    }
                }
            }
            if (links.isNotEmpty()) {
                item { SectionTitle("Nghe nhiều giọng trên thế giới (miễn phí)") }
                items(links, key = { it.id }) { s ->
                    InfoCard {
                        Text(s.title, style = MaterialTheme.typography.titleMedium)
                        Text(s.noteVi, style = MaterialTheme.typography.bodySmall)
                        Spacer(Modifier.height(6.dp))
                        VideoChip(s.author, s.url)
                    }
                }
            }
        }
    }
}

@Composable
fun GlobalLessonScreen(id: String, back: () -> Unit, go: (String) -> Unit) {
    val app = LocalApp.current
    val g = app.content.global.firstOrNull { it.id == id } ?: return
    Screen(g.title, back) { pad ->
        Column(
            Modifier.fillMaxSize().padding(pad).padding(16.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            InfoCard {
                Text(g.titleVi, style = MaterialTheme.typography.titleMedium)
                Text(g.whyVi, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 4.dp))
                g.tipsVi.forEach { Text("- $it", style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 4.dp)) }
            }
            SectionTitle("Câu dùng ngay - bấm loa để nghe, đọc to theo")
            g.phrases.forEach { ph ->
                InfoCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(ph.en, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                            Text(ph.vi, style = MaterialTheme.typography.bodySmall)
                        }
                        SpeakButton { app.tts.speak(ph.en) }
                    }
                }
            }
            if (g.practiceId.isNotBlank() && app.content.speaking.roleplays.any { it.id == g.practiceId }) {
                Button(onClick = { go("roleplay/${g.practiceId}") }, modifier = Modifier.fillMaxWidth()) { Text("Luyện nói tình huống này") }
            }
        }
    }
}

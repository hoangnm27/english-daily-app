package com.hoangnm27.englishdaily.ui.screens

import com.hoangnm27.englishdaily.ui.theme.levelColor
import com.hoangnm27.englishdaily.ui.components.rememberHowTo
import com.hoangnm27.englishdaily.ui.components.HowToCard
import com.hoangnm27.englishdaily.ui.components.ListKind
import com.hoangnm27.englishdaily.ui.components.ListProgressHeader
import com.hoangnm27.englishdaily.ui.components.StateRow
import com.hoangnm27.englishdaily.ui.components.doneCount
import com.hoangnm27.englishdaily.ui.components.rowState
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
import com.hoangnm27.englishdaily.ui.components.LevelFilter
import com.hoangnm27.englishdaily.ui.components.rememberLevelFilterState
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
    // The list starts on the learner's level when that level has lessons, otherwise on all levels (Global has no A1 lesson, so
    // a plain level default would open empty at A1). A level chosen by the learner is always one with lessons.
    val counts = app.content.global.groupingBy { it.level }.eachCount()
    val filter = rememberLevelFilterState()
    val ready = filter.value.initialised
    val lvl = filter.value.value?.let { defaultLevel(it, counts) }
    val howTo = rememberHowTo("global")
    val done by app.progress.lessons.collectAsState(initial = null)
    val best = done?.associate { it.id to it.bestScore }
    val shown = if (!ready) emptyList() else app.content.global.filter { lvl == null || it.level == lvl }
    val links = app.content.sources.filter { it.pillar == "GLOBAL" }
    Screen("Giao tiếp quốc tế", back) { pad ->
        LazyColumn(
            Modifier.fillMaxSize().padding(pad),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                HowToCard(howTo, "Nói để người nước nào cũng hiểu") {
                    Text(
                        "Phần lớn người nói tiếng Anh trên thế giới không phải người bản xứ. Mục tiêu là dễ hiểu, " +
                            "không phải giọng giống người Mỹ hay Anh: hỏi lại khi chưa rõ, kiểm tra lại số liệu, nói đơn giản, " +
                            "quen tai với nhiều giọng khác nhau.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
            item { LevelChips(lvl, { filter.value = LevelFilter(true, it) }, counts) }
            // Global's own rule: a lesson is done when its role-play (practiceId) has a LessonDone row.
            best?.let { b -> item { ListProgressHeader(doneCount(shown.map { it.practiceId }, b), shown.size) } }
            items(shown, key = { it.id }) { g ->
                StateRow(
                    g.title, best?.let { rowState(ListKind.Global, g.practiceId, it) }, onClick = { go("global/${g.id}") }, doneWord = "đã luyện",
                    details = listOf(g.titleVi, g.level),
                    trailing = { Text("Đã luyện", color = RetroTeal, fontWeight = FontWeight.Bold) },
                ) {
                    Pill(g.level, levelColor(g.level))
                    Text(g.title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 4.dp))
                    Text(g.titleVi, style = MaterialTheme.typography.bodySmall)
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

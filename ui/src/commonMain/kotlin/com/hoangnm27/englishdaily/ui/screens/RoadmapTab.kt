package com.hoangnm27.englishdaily.ui.screens

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import com.hoangnm27.englishdaily.ui.components.rememberLevelFilter
import com.hoangnm27.englishdaily.ui.components.LevelChips
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.BoxWithConstraints
import com.hoangnm27.englishdaily.ui.tabInsets
import com.hoangnm27.englishdaily.ui.tabPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.automirrored.filled.LibraryBooks
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hoangnm27.englishdaily.data.Pillar
import com.hoangnm27.englishdaily.ui.components.InfoCard
import com.hoangnm27.englishdaily.ui.components.LocalApp
import com.hoangnm27.englishdaily.ui.theme.pillarColor
import com.hoangnm27.englishdaily.ui.components.appOutlinedColors

// ======================= LEARN (roadmap) =======================

@Composable
fun LearnScreen(go: (String) -> Unit) {
    val app = LocalApp.current
    val tab = com.hoangnm27.englishdaily.ui.LocalTabNavigator.current
    val done by app.progress.lessons.collectAsState(initial = emptyList())
    val cards by app.progress.allCards.collectAsState(initial = emptyList())
    var lvl by rememberLevelFilter()
    val ids = done.map { it.id }.toSet()
    val c = app.content
    fun ok(level: String) = lvl == null || level == lvl
    val ipaDone = c.ipa.count { "ipa:${it.id}" in ids }
    val sh = c.shadowing.filter { ok(it.level) }
    val gr = c.grammar.filter { ok(it.level) }
    val li = c.listening.filter { ok(it.level) }
    val sp = c.speaking.roleplays.filter { ok(it.level) }.map { it.id } + c.speaking.stories.filter { ok(it.level) }.map { it.id }
    val topics = c.vocab.filter { ok(it.level) }
    val topicIds = topics.map { it.id }.toSet()
    val wordsLearned = cards.count { it.topicId in topicIds }
    // Book used at each level: the video's books for A1-A2, the next books of the same series above.
    val grammarBook = when (lvl) {
        "A1", "A2" -> "Essential Grammar in Use (sách trong video)"
        "B1", "B2" -> "English Grammar in Use (Intermediate)"
        "C1" -> "Advanced Grammar in Use"
        else -> "Essential -> Intermediate -> Advanced Grammar in Use"
    }
    val vocabBook = when (lvl) {
        "A1", "A2" -> "English Vocabulary in Use Elementary (sách trong video)"
        "B1" -> "Vocabulary in Use Pre-intermediate & Intermediate"
        "B2" -> "Vocabulary in Use Upper-intermediate"
        "C1" -> "Vocabulary in Use Advanced"
        else -> "Vocabulary in Use Elementary -> Advanced"
    } + " + lặp lại ngắt quãng"
    val listenBook = when (lvl) {
        "A1", "A2" -> "Tactics for Listening Basic (sách trong video)"
        "B1" -> "Tactics for Listening Developing"
        "B2" -> "Tactics for Listening Expanding"
        "C1" -> "Họp, bài nói, podcast - BBC Learning English"
        else -> "Tactics for Listening Basic -> Developing -> Expanding"
    } + " - chép chính tả 5 bước"
    val shadowSrc = if (lvl == "A1" || lvl == "A2") "English Singsing - nghe 1 câu, dừng, nhại lại y chang"
        else "Singsing (A1-A2), Rachel's English (B1-C1) - nghe, dừng, nhại lại"

    BoxWithConstraints(Modifier.fillMaxSize().tabInsets()) {
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = tabPadding(maxWidth, com.hoangnm27.englishdaily.ui.ReadingMax),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Text("Lộ trình A1 - C1", style = MaterialTheme.typography.headlineMedium)
                Text("Phát âm -> Ngữ pháp -> Từ vựng -> Nghe -> Nói", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            item { LevelChips(lvl, { lvl = it }) }
            item {
                RoadmapCard(1, Pillar.PRONUNCIATION, "Giai đoạn 1: IPA 44 âm", "Rachel's English (Mỹ) / English with Lucy (Anh) - mọi cấp", ipaDone, c.ipa.size) { go("ipa") }
            }
            item {
                RoadmapCard(2, Pillar.PRONUNCIATION, "Giai đoạn 2: Ngữ điệu - shadowing", shadowSrc, sh.count { it.id in ids }, sh.size) { go("shadow") }
            }
            item { RoadmapCard(3, Pillar.GRAMMAR, "Ngữ pháp", grammarBook, gr.count { it.id in ids }, gr.size) { go("grammar") } }
            item { RoadmapCard(4, Pillar.VOCAB, "Từ vựng theo chủ đề", vocabBook, wordsLearned, topics.sumOf { it.words.size }) { go("vocab") } }
            item { RoadmapCard(5, Pillar.LISTENING, "Nghe chép chính tả", listenBook, li.count { it.id in ids }, li.size) { go("listen") } }
            item {
                RoadmapCard(6, Pillar.SPEAKING, "Phản xạ nói", "Mini story kiểu A.J. Hoge (sách trong video) + role-play công việc", sp.count { it in ids }, sp.size) { tab("practice") }
            }
            item {
                val gl = c.global.filter { ok(it.level) }
                RoadmapCard(7, Pillar.SPEAKING, "Giao tiếp quốc tế", "Hỏi lại, xác nhận, nói đơn giản, nghe nhiều giọng - để người nước nào cũng hiểu",
                    gl.count { it.practiceId in ids }, gl.size) { go("global") }
            }
            item {
                OutlinedButton(colors = appOutlinedColors(), onClick = { go("sources") }, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.AutoMirrored.Filled.LibraryBooks, null); Spacer(Modifier.width(8.dp)); Text("Nguồn học gốc trong video")
                }
            }
        }
    }
}

@Composable
private fun RoadmapCard(step: Int, p: Pillar, title: String, sub: String, done: Int, total: Int, onClick: () -> Unit) {
    InfoCard(onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(36.dp).clip(CircleShape).background(pillarColor(p)), contentAlignment = Alignment.Center) {
                Text("$step", color = com.hoangnm27.englishdaily.ui.theme.OnPillar, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Icon(Icons.Filled.ChevronRight, null)
        }
        Spacer(Modifier.height(10.dp))
        LinearProgressIndicator(
            progress = { if (total == 0) 0f else done.toFloat() / total }, color = pillarColor(p),
            modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(6.dp)),
        )
        Text("$done / $total", style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(top = 4.dp))
    }
}

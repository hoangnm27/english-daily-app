package com.hoangnm27.englishdaily.ui.screens

import com.hoangnm27.englishdaily.ui.components.LocalApp
import com.hoangnm27.englishdaily.ui.platform.Features
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.BoxWithConstraints
import com.hoangnm27.englishdaily.ui.PracticeMax
import com.hoangnm27.englishdaily.ui.practiceContentWidth
import com.hoangnm27.englishdaily.ui.tabInsets
import com.hoangnm27.englishdaily.ui.tabPadding
import com.hoangnm27.englishdaily.ui.tilesPerRow
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Hearing
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.TheaterComedy
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Spellcheck
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.ui.unit.dp
import com.hoangnm27.englishdaily.ui.components.InfoCard
import com.hoangnm27.englishdaily.ui.components.SectionTitle

// ======================= PRACTICE (speaking hub) =======================

@Composable
fun PracticeScreen(go: (String) -> Unit) {
    val sections = practiceSections(LocalApp.current.platform.features)
    BoxWithConstraints(Modifier.fillMaxSize().tabInsets()) {
        // Tiles per row from the width the tiles actually get (the rail is already outside this box).
        val per = tilesPerRow(practiceContentWidth(maxWidth))
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = tabPadding(maxWidth, PracticeMax),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                Text("Luyện tập", style = MaterialTheme.typography.headlineMedium)
                Text("Chọn một kỹ năng - trả lời ngay, không chuẩn bị.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            sections.forEach { (title, tiles) ->
                item(key = title) { SectionTitle(title) }
                items(tiles.chunked(per), key = { row -> "$per-${row.first().route}" }) { row ->
                    Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        row.forEach { t -> PracticeTile(t, go, Modifier.weight(1f).fillMaxHeight()) }
                        // A short last row keeps the same tile width as the full rows.
                        repeat(per - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }
    }
}

/** A Practice tile: [route] is a destination of the nav graph (checked by NavRoutesTest). */
data class PracticeItem(val icon: ImageVector, val title: String, val sub: String, val route: String)

/** The Practice tab's sections. The AI tutor and Phòng phát âm tiles show only where the platform has them. */
fun practiceSections(f: Features): List<Pair<String, List<PracticeItem>>> = allPracticeSections.map { (title, tiles) ->
    title to tiles.filter { (it.route != "tutor" || f.tutor) && (it.route != "pronlab" || f.pronLab) }
        .map { if (it.route == "email" && !f.tutor) it.copy(sub = "Mẫu email, tự kiểm") else it }
}

val allPracticeSections: List<Pair<String, List<PracticeItem>>> = listOf(
    "Nói phản xạ" to listOf(
        PracticeItem(Icons.Filled.Bolt, "Hỏi nhanh", "Câu hỏi ngắn, trả lời ngay", "quick"),
        PracticeItem(Icons.Filled.Translate, "Việt -> Anh", "Thấy tiếng Việt, nói tiếng Anh", "vien"),
        PracticeItem(Icons.Filled.TheaterComedy, "Role-play", "Tình huống công việc, đời sống", "roleplay"),
        PracticeItem(Icons.Filled.AutoStories, "Mini story", "Nghe chuyện, trả lời liên tục", "story"),
        PracticeItem(Icons.Filled.SmartToy, "AI tutor", "Nói tự do, AI sửa câu", "tutor"),
    ),
    "Phát âm" to listOf(
        PracticeItem(Icons.Filled.GraphicEq, "Phòng phát âm", "Chấm từng âm và ngữ điệu", "pronlab"),
        PracticeItem(Icons.Filled.Spellcheck, "IPA 44 âm", "Nghe mẫu, nói, so sánh", "ipa"),
        PracticeItem(Icons.Filled.RecordVoiceOver, "Shadowing", "Nghe 1 câu, nhại lại", "shadow"),
    ),
    "Nghe" to listOf(
        PracticeItem(Icons.Filled.Hearing, "Chép chính tả", "5 bước nghe và chép", "listen"),
        PracticeItem(Icons.Filled.Headphones, "Nghe nhiều giọng", "Anh, Ấn, Pakistan, Úc...", "accents"),
    ),
    "Công việc và quốc tế" to listOf(
        PracticeItem(Icons.Filled.Email, "Viết email", "Mẫu email, AI góp ý", "email"),
        PracticeItem(Icons.Filled.Public, "Giao tiếp quốc tế", "Hỏi lại, xác nhận, nói rõ", "global"),
        PracticeItem(Icons.Filled.Groups, "Đồng nghiệp các nước", "Cách nói của từng nước", "personas"),
    ),
)

@Composable
private fun PracticeTile(t: PracticeItem, go: (String) -> Unit, modifier: Modifier = Modifier) {
    InfoCard(modifier = modifier, onClick = { go(t.route) }) {
        Icon(t.icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(28.dp))
        Text(t.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 8.dp))
        Text(t.sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

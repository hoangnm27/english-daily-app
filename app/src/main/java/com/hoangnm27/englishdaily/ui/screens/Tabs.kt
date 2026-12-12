package com.hoangnm27.englishdaily.ui.screens

import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.runtime.setValue
import com.hoangnm27.englishdaily.ui.components.rememberLevelFilter
import com.hoangnm27.englishdaily.ui.components.LevelChips
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Hearing
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.TheaterComedy
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Spellcheck
import androidx.compose.material.icons.filled.LibraryBooks
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hoangnm27.englishdaily.data.Pillar
import com.hoangnm27.englishdaily.data.Profile
import com.hoangnm27.englishdaily.data.Srs
import com.hoangnm27.englishdaily.data.today
import com.hoangnm27.englishdaily.ui.components.InfoCard
import com.hoangnm27.englishdaily.ui.components.LocalApp
import com.hoangnm27.englishdaily.ui.components.Pill
import com.hoangnm27.englishdaily.ui.components.SectionTitle
import com.hoangnm27.englishdaily.ui.components.latencyText
import com.hoangnm27.englishdaily.ui.theme.Gold
import com.hoangnm27.englishdaily.ui.theme.Good
import com.hoangnm27.englishdaily.ui.theme.Warn
import com.hoangnm27.englishdaily.ui.theme.pillarColor
import java.time.LocalDate
import java.time.LocalTime

// ======================= HOME =======================

@Composable
fun HomeScreen(go: (String) -> Unit) {
    val app = LocalApp.current
    val profile by app.prefs.profile.collectAsState(initial = Profile())
    val stats by app.progress.stats.collectAsState(initial = null)
    val plan by remember { app.progress.plan() }.collectAsState(initial = emptyList())
    val tests by app.progress.tests.collectAsState(initial = emptyList())
    val levelProg by remember { app.progress.levelProgress() }.collectAsState(initial = null)
    val daysSinceTest = tests.firstOrNull()?.let { (System.currentTimeMillis() - it.at) / 86_400_000L } ?: 99
    val doneCount = plan.count { it.done }
    val errorCount = app.progress.errors.collectAsState(initial = emptyList()).value.size
    val hello = when (LocalTime.now().hour) { in 4..10 -> "Chào buổi sáng"; in 11..17 -> "Chào buổi chiều"; else -> "Chào buổi tối" }

    LazyColumn(
        Modifier.fillMaxSize().statusBarsPadding(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("$hello${if (profile.name.isNotBlank()) ", ${profile.name}" else ""}", style = MaterialTheme.typography.headlineMedium)
                    Text("Trình độ ${profile.level} - mục tiêu ${profile.goalMinutes} phút/ngày", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                IconButton(onClick = { go("settings") }) { Icon(Icons.Filled.Settings, "Cài đặt") }
            }
        }
        item { com.hoangnm27.englishdaily.ui.components.RetroStripes(Modifier.padding(bottom = 4.dp)) }
        item {
            // One tap to keep going: opens the first unfinished task of today's plan.
            val next = plan.firstOrNull { !it.done }
            androidx.compose.material3.Button(
                onClick = { go(next?.route ?: "errors") },
                modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp),
                shape = MaterialTheme.shapes.large,
                colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                    containerColor = com.hoangnm27.englishdaily.ui.theme.TitanRed,
                    contentColor = androidx.compose.ui.graphics.Color(0xFFFFF4E6),
                ),
            ) {
                Column(Modifier.fillMaxWidth()) {
                    Text(
                        if (next != null) (if (doneCount == 0) "Bắt đầu học hôm nay" else "Học tiếp") else "Xong bài hôm nay - ôn lỗi cũ",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    if (next != null) Text("${next.title} - ${next.minutes} phút", style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
        item {
            // Tiles share one height when a label wraps to two lines.
            Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatTile(Icons.Filled.LocalFireDepartment, Warn, "${stats?.streak ?: 0}", "chuỗi ngày", Modifier.weight(1f).fillMaxHeight())
                StatTile(Icons.Filled.Bolt, Gold, "${stats?.todayXp ?: 0}", "XP hôm nay", Modifier.weight(1f).fillMaxHeight())
                StatTile(Icons.Filled.CheckCircle, Good, "$doneCount/${plan.size}", "bài hôm nay", Modifier.weight(1f).fillMaxHeight())
            }
        }
        if (tests.isEmpty()) item {
            InfoCard(color = MaterialTheme.colorScheme.primaryContainer, onClick = { go("test/placement") }) {
                Text("Kiểm tra trình độ đầu vào", style = MaterialTheme.typography.titleMedium)
                Text("10 phút - để app chọn bài phù hợp và đo tiến bộ của bạn.")
            }
        } else if (levelProg != null && levelProg!!.second >= 80 && levelProg!!.third != null) item {
            val (lv, pct, next) = levelProg!!
            InfoCard(color = MaterialTheme.colorScheme.primaryContainer, onClick = { go("test/weekly") }) {
                Text("Sẵn sàng lên $next?", style = MaterialTheme.typography.titleMedium)
                Text("Bạn đã xong $pct% bài cấp $lv. Làm bài kiểm tra 10 phút - đạt thì app chuyển sang bài $next.")
            }
        } else if (daysSinceTest >= 7) item {
            InfoCard(color = MaterialTheme.colorScheme.primaryContainer, onClick = { go("test/weekly") }) {
                Text("Kiểm tra tuần", style = MaterialTheme.typography.titleMedium)
                Text("Đã 7 ngày - làm bài 10 phút để xem trình độ thay đổi thế nào.")
            }
        }
        item { SectionTitle("Bài học hôm nay - khoảng ${plan.sumOf { it.minutes }} phút") }
        items(plan, key = { it.id }) { t ->
            InfoCard(onClick = { go(t.route) }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        if (t.done) Icons.Filled.CheckCircle else Icons.Filled.RadioButtonUnchecked, null,
                        tint = if (t.done) Good else pillarColor(t.pillar), modifier = Modifier.size(28.dp),
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Pill(t.pillar?.vi ?: "Kiểm tra", pillarColor(t.pillar))
                            Spacer(Modifier.width(8.dp))
                            Text("${t.minutes} phút", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text(t.title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 4.dp))
                        Text(t.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Icon(Icons.Filled.ChevronRight, null)
                }
            }
        }
        item {
            // Same shape as the plan rows above: pill, minutes, title, chevron.
            InfoCard(onClick = { go("errors") }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Replay, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(28.dp))
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Pill("Ôn tập", MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(8.dp))
                            Text("5 phút", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text(if (errorCount > 0) "Ôn lỗi cũ - $errorCount câu trong sổ" else "Ôn lỗi cũ", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 4.dp))
                        Text("Nói lại đúng các câu từng sai", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Icon(Icons.Filled.ChevronRight, null)
                }
            }
        }
    }
}

@Composable
private fun StatTile(icon: ImageVector, color: Color, value: String, label: String, modifier: Modifier) {
    InfoCard(modifier) {
        Icon(icon, null, tint = color)
        Text(value, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
    }
}

// ======================= LEARN (roadmap) =======================

@Composable
fun LearnScreen(go: (String) -> Unit) {
    val app = LocalApp.current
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

    LazyColumn(
        Modifier.fillMaxSize().statusBarsPadding(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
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
            RoadmapCard(6, Pillar.SPEAKING, "Phản xạ nói", "Mini story kiểu A.J. Hoge (sách trong video) + role-play công việc", sp.count { it in ids }, sp.size) { go("practice") }
        }
        item {
            val gl = c.global.filter { ok(it.level) }
            RoadmapCard(7, Pillar.SPEAKING, "Giao tiếp quốc tế", "Hỏi lại, xác nhận, nói đơn giản, nghe nhiều giọng - để người nước nào cũng hiểu",
                gl.count { it.practiceId in ids }, gl.size) { go("global") }
        }
        item {
            OutlinedButton(onClick = { go("sources") }, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Filled.LibraryBooks, null); Spacer(Modifier.width(8.dp)); Text("Nguồn học gốc trong video")
            }
        }
    }
}

@Composable
private fun RoadmapCard(step: Int, p: Pillar, title: String, sub: String, done: Int, total: Int, onClick: () -> Unit) {
    InfoCard(onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(36.dp).clip(CircleShape).background(pillarColor(p)), contentAlignment = Alignment.Center) {
                Text("$step", color = Color.White, fontWeight = FontWeight.Bold)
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

// ======================= PRACTICE (speaking hub) =======================

@Composable
fun PracticeScreen(go: (String) -> Unit) {
    LazyColumn(
        Modifier.fillMaxSize().statusBarsPadding(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Text("Luyện tập", style = MaterialTheme.typography.headlineMedium)
            Text("Chọn một kỹ năng - trả lời ngay, không chuẩn bị.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        practiceSections.forEach { (title, tiles) ->
            item(key = title) { SectionTitle(title) }
            items(tiles.chunked(2), key = { row -> row.first().route }) { row ->
                Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    row.forEach { t -> PracticeTile(t, go, Modifier.weight(1f).fillMaxHeight()) }
                    if (row.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

/** A Practice tile: [route] is a destination of the nav graph (checked by NavRoutesTest). */
internal data class PracticeItem(val icon: ImageVector, val title: String, val sub: String, val route: String)

internal val practiceSections: List<Pair<String, List<PracticeItem>>> = listOf(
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

    LazyColumn(
        Modifier.fillMaxSize().statusBarsPadding(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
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
                if (tests.isEmpty()) OutlinedButton(onClick = { go("test/placement") }, modifier = Modifier.padding(top = 8.dp)) { Text("Làm bài kiểm tra đầu vào") }
                else OutlinedButton(onClick = { go("test/weekly") }, modifier = Modifier.padding(top = 8.dp)) { Text("Kiểm tra lại ngay") }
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
            val byDay = speech.groupBy { LocalDate.ofEpochDay(it.at / 86_400_000L) }.toSortedMap().values.map { l -> l.map { it.latencyMs }.average().toFloat() / 1000f }.takeLast(30)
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

@Composable
fun LineChart(values: List<Float>, color: Color) {
    val max = (values.maxOrNull() ?: 1f).coerceAtLeast(1f)
    val min = 0f
    Canvas(Modifier.fillMaxWidth().height(140.dp).padding(top = 10.dp)) {
        if (values.size < 2) return@Canvas
        val stepX = size.width / (values.size - 1)
        fun y(v: Float) = size.height - (v - min) / (max - min) * size.height
        val path = Path()
        values.forEachIndexed { i, v -> if (i == 0) path.moveTo(0f, y(v)) else path.lineTo(i * stepX, y(v)) }
        drawPath(path, color, style = Stroke(width = 5f))
        values.forEachIndexed { i, v -> drawCircle(color, 7f, Offset(i * stepX, y(v))) }
        drawLine(color.copy(alpha = 0.2f), Offset(0f, size.height), Offset(size.width, size.height), 2f)
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text("%.0f".format(values.first()), style = MaterialTheme.typography.labelSmall)
        Text("max %.1f".format(max), style = MaterialTheme.typography.labelSmall)
        Text("%.1f".format(values.last()), style = MaterialTheme.typography.labelSmall)
    }
}


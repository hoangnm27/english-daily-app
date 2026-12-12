package com.hoangnm27.englishdaily.ui.screens

import androidx.compose.ui.platform.LocalDensity
import com.hoangnm27.englishdaily.ui.components.LocalApp
import com.hoangnm27.englishdaily.ui.platform.Features
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material3.AssistChip
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.hoangnm27.englishdaily.data.Pillar
import com.hoangnm27.englishdaily.data.dayStartMillis
import com.hoangnm27.englishdaily.ui.components.rememberToday
import androidx.compose.foundation.layout.heightIn
import kotlinx.coroutines.delay
import com.hoangnm27.englishdaily.ui.theme.Good
import com.hoangnm27.englishdaily.ui.theme.Warn
import com.hoangnm27.englishdaily.ui.theme.pillarColor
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
import com.hoangnm27.englishdaily.ui.practiceColumns
import com.hoangnm27.englishdaily.ui.tabInsets
import com.hoangnm27.englishdaily.ui.tabPadding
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
    val app = LocalApp.current
    val features = app.platform.features
    val sections = practiceSections(features)
    val today = rememberToday()
    // The window moves at midnight: the query is rebuilt when the day changes.
    val since = remember(today) { dayStartMillis(today - (RECENT_DAYS - 1)) }
    // Null until loaded: the card and the chips appear once, with their final content.
    val attempts by remember(since) { app.progress.attemptsSince(since) }.collectAsState(initial = null)
    val errors by app.progress.errors.collectAsState(initial = null)
    val reviewedDay by app.prefs.errorsReviewedDay.collectAsState(initial = null)
    val profile by app.prefs.profile.collectAsState(initial = null)
    val att = attempts
    val err = errors
    val rev = reviewedDay
    val prof = profile
    val c = app.content
    val suggestion = remember(att, err, rev, prof?.level, prof?.hesitationSec, prof?.tracks, today, features) {
        if (att == null || err == null || rev == null || prof == null) null
        else practiceSuggestion(
            att, err, rev, prof.hesitationSec * 1000L, prof.level,
            levelContentKinds(prof.level, prof.tracks, c.shadowing, c.speaking.roleplays, c.speaking.stories), features, today,
        )
    }
    // Both sources in: until then a placeholder of the final height holds the place, so the tiles below never jump.
    val loaded = att != null && err != null && rev != null && prof != null
    val recent = remember(att, features) { if (att == null) emptyList() else recentKinds(att, features) }

    // Model badges (Android): read again each time the tab is resumed, so a download that finished meanwhile shows.
    val badges = remember { mutableStateMapOf<String, String>() }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(lifecycle, features) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            val routes = sections.flatMap { it.second }.map { it.route }.filter { it == "tutor" || it == "pronlab" }
            while (true) {
                routes.forEach { r ->
                    val b = app.platform.practiceBadge(r)
                    if (b != null) badges[r] = b else badges.remove(r)
                }
                // A download changes the badge when it ends: look again every 2 s while one is running (until paused).
                if (badges.values.none { it == "Đang tải" }) break
                delay(2_000)
            }
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize().tabInsets()) {
        // Tiles per row from the width the tiles actually get (the rail is already outside this box).
        val per = practiceColumns(maxWidth, LocalDensity.current.fontScale)
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = tabPadding(maxWidth, PracticeMax),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                Text("Luyện tập", style = MaterialTheme.typography.headlineMedium)
                Text("Chọn một kỹ năng - trả lời ngay, không chuẩn bị.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (!loaded) {
                item(key = "suggestion") { Spacer(Modifier.height(SuggestionHeight)) }
                item(key = "recent") { Spacer(Modifier.height(RecentHeight)) }
            } else {
                suggestion?.let { s -> item(key = "suggestion") { SuggestionCard(s, go) } }
                if (recent.isNotEmpty()) item(key = "recent") { RecentChips(recent, go) }
            }
            sections.forEach { (title, tiles) ->
                item(key = title) { SectionTitle(title) }
                val pillar = sectionPillar(title)
                items(tiles.chunked(per), key = { row -> "$per-${row.first().route}" }) { row ->
                    Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        row.forEach { t -> PracticeTile(t, pillar, badges[t.route], go, Modifier.weight(1f).fillMaxHeight()) }
                        // A short last row keeps the same tile width as the full rows.
                        repeat(per - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }
    }
}

/** The suggestion card and the "Gần đây" row keep at least these heights, which the placeholders have while loading. */
private val SuggestionHeight = 96.dp
private val RecentHeight = 56.dp

/** The pillar a section belongs to, for the tint of its icons. */
private fun sectionPillar(title: String): Pillar = when (title) {
    "Phát âm" -> Pillar.PRONUNCIATION
    "Nghe" -> Pillar.LISTENING
    else -> Pillar.SPEAKING // Nói phản xạ, Công việc và quốc tế
}

/** The pillar and icon of a tile by route, for the suggestion card and the chips. */
private fun tileOf(route: String): Pair<Pillar?, ImageVector> {
    allPracticeSections.forEach { (title, tiles) -> tiles.firstOrNull { it.route == route }?.let { return sectionPillar(title) to it.icon } }
    return null to Icons.Filled.Replay
}

/** An icon in a 40 dp circle of the pillar colour at 16% alpha (the tint passes 3:1, see ThemeContrastTest). */
@Composable
private fun TintedIcon(icon: ImageVector, pillar: Pillar?) {
    val color = pillarColor(pillar)
    Box(Modifier.size(40.dp).clip(CircleShape).background(color.copy(alpha = 0.16f)), contentAlignment = Alignment.Center) {
        Icon(icon, null, tint = color, modifier = Modifier.size(24.dp))
    }
}

/** Today's one suggestion: a card with one action. */
@Composable
private fun SuggestionCard(s: PracticeSuggestion, go: (String) -> Unit) {
    val (pillar, icon) = tileOf(s.route)
    InfoCard(modifier = Modifier.heightIn(min = SuggestionHeight), color = MaterialTheme.colorScheme.surfaceContainerHigh, onClick = { go(s.route) }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TintedIcon(icon, pillar)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("Gợi ý hôm nay", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(s.title, style = MaterialTheme.typography.titleMedium)
                Text(s.reason, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(Icons.Filled.ChevronRight, null)
        }
    }
}

/** The kinds practised lately, newest first, one tap away. */
@Composable
private fun RecentChips(routes: List<String>, go: (String) -> Unit) {
    Column(Modifier.heightIn(min = RecentHeight)) {
        Text("Gần đây", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(bottom = 4.dp))
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            routes.forEach { r ->
                AssistChip(onClick = { go(r) }, label = { Text(practiceTitle(r)) }, leadingIcon = { Icon(tileOf(r).second, null, modifier = Modifier.size(18.dp)) })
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
private fun PracticeTile(t: PracticeItem, pillar: Pillar, badge: String?, go: (String) -> Unit, modifier: Modifier = Modifier) {
    InfoCard(modifier = modifier, onClick = { go(t.route) }) {
        TintedIcon(t.icon, pillar)
        Text(t.title, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 8.dp))
        // The badge takes the subtitle's second line.
        Text(t.sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = if (badge != null) 1 else 2, overflow = TextOverflow.Ellipsis)
        if (badge != null) Text(badge, style = MaterialTheme.typography.labelMedium, color = badgeColor(badge), maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun badgeColor(badge: String) = when {
    badge.startsWith("Sẵn sàng") -> Good
    badge.startsWith("Cần tải") || badge.startsWith("Tải dở") -> Warn
    else -> MaterialTheme.colorScheme.onSurfaceVariant
}

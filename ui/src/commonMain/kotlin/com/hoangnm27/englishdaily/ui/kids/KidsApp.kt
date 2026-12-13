package com.hoangnm27.englishdaily.ui.kids

import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import com.hoangnm27.englishdaily.ui.screens.VoicePicker
import androidx.compose.material3.Switch
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.hoangnm27.englishdaily.data.AgeGroup
import com.hoangnm27.englishdaily.data.Emoji
import com.hoangnm27.englishdaily.data.LearnerProfile
import com.hoangnm27.englishdaily.data.today
import com.hoangnm27.englishdaily.ui.components.LaunchedWhileStarted
import com.hoangnm27.englishdaily.ui.components.LocalApp
import com.hoangnm27.englishdaily.ui.components.LocalProfileSwitcher
import com.hoangnm27.englishdaily.ui.screens.Avatar
import com.hoangnm27.englishdaily.ui.screens.PinDialog
import com.hoangnm27.englishdaily.ui.ExtraRoutes
import com.hoangnm27.englishdaily.ui.LocalStudyClock
import com.hoangnm27.englishdaily.ui.platform.AppServices
import androidx.savedstate.read
import com.hoangnm27.englishdaily.ui.screens.displayName
import com.hoangnm27.englishdaily.ui.theme.KidCoral
import com.hoangnm27.englishdaily.ui.theme.KidGrape
import com.hoangnm27.englishdaily.ui.theme.KidLeaf
import com.hoangnm27.englishdaily.ui.theme.KidSky
import com.hoangnm27.englishdaily.ui.theme.KidSun
import com.hoangnm27.englishdaily.ui.theme.KidTeal
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import com.hoangnm27.englishdaily.ui.components.appOutlinedColors

/** Seconds of the current stretch in front, from the study clock's [resumedAt] (0 while the app is not in front). */
internal fun kidLiveSeconds(resumedAt: Long, now: Long): Int = if (resumedAt > 0) ((now - resumedAt) / 1000).toInt().coerceAtLeast(0) else 0

/** Minutes of today shown against the daily limit: what the clock has saved plus the stretch not yet saved. */
internal fun kidUsedMinutes(savedSeconds: Int, liveSeconds: Int): Int = (savedSeconds + liveSeconds) / 60

/** Shows a sticker reward over any kids screen. */
val LocalReward = staticCompositionLocalOf<(String) -> Unit> { {} }

/** Gives the next sticker the child does not have yet; returns its code point, or null when all are collected. */
suspend fun AppServices.awardSticker(activityId: String): String? {
    progress.completeLesson("kid:$activityId", "kid", 100, xp = 5)
    val all = content.kids.pack.stickers
    val owned = prefs.current().stickers.split(',').filter { it.isNotBlank() }
    val next = all.firstOrNull { it !in owned } ?: return null
    prefs.update { it.copy(stickers = (owned + next).joinToString(",")) }
    return next
}

private data class Tile(val title: String, val sub: String, val icon: String, val color: Color, val route: String)

private fun tiles(age: AgeGroup): List<Tile> {
    val words = Tile("Từ và tranh", "Nghe, nhìn, nói", "1F436", KidCoral, "k/words")
    val stories = Tile("Truyện tranh", if (age == AgeGroup.KID_3_5) "Nghe kể chuyện" else "Đọc cùng bé", "1F4DA", KidSky, "k/stories")
    val rhymes = Tile("Đồng dao", "Hát và nói theo", "1F3B5", KidGrape, "k/rhymes")
    val game = Tile("Trò chơi", if (age == AgeGroup.KID_3_5) "Nghe, lật thẻ, bong bóng" else "Lật thẻ, bong bóng, ghép chữ", "1F3AF", KidTeal, "k/games")
    val phonics = Tile("Chữ và âm", "Phonics từng âm", "1F524", KidSun, "k/phonics")
    val sight = Tile("Từ hay gặp", "Đọc nhanh từ quen", "1F440", KidLeaf, "k/sight")
    val phrases = Tile("Nói câu", "Câu giao tiếp hằng ngày", "1F4AC", KidTeal, "k/phrases")
    val lab = Tile("Phòng phát âm", "Chấm từng âm", "1F3A4", KidGrape, "k/pronlab")
    val album = Tile("Nhãn dán", "Bộ sưu tập của bé", "2B50", KidSun, "k/stickers")
    return when (age) {
        AgeGroup.KID_3_5 -> listOf(words, game, stories, rhymes, phrases, album)
        AgeGroup.KID_6_8 -> listOf(words, phonics, stories, game, sight, rhymes, phrases, album)
        else -> listOf(stories, words, phrases, phonics, sight, game, lab, album)
    }
}

/**
 * The kids app. [extraRoutes] adds screens only one platform has (Android: Phòng phát âm); [pronLabReady] says whether
 * the "k/pronlab" tile shows (Android: the model is downloaded), so iOS shows none.
 */
@Composable
fun KidsApp(extraRoutes: ExtraRoutes = { _, _ -> }, pronLabReady: () -> Boolean = { false }) {
    val app = LocalApp.current
    val scope = rememberCoroutineScope()
    val nav = rememberNavController()
    // Read live from the profile store: a limit changed in the parent area applies at once, with no restart.
    val kid = rememberKid()
    val prefsState by app.prefs.profile.collectAsState(initial = null)
    // todayLog fixes its day when collected: the day is read again with the clock below, so a phone that slept past
    // midnight (a timer does not count sleep) shows the new day's time within 15 seconds of waking.
    var day by remember { mutableLongStateOf(today()) }
    val log by remember(day) { app.progress.todayLog }.collectAsState(initial = null)
    var reward by remember { mutableStateOf<String?>(null) }
    var parentUnlocked by remember { mutableStateOf(false) }
    var now by remember { mutableLongStateOf(app.platform.uptimeMillis()) }
    // The 15 second loop runs only while the app is started, and reads the clock and the day first when it starts again.
    LaunchedWhileStarted {
        now = app.platform.uptimeMillis(); day = today()
        while (true) { delay(15_000); now = app.platform.uptimeMillis(); day = today() }
    }
    val clock = LocalStudyClock.current
    val usedMin = kidUsedMinutes(log?.seconds ?: 0, kidLiveSeconds(clock?.resumedAt ?: 0L, now))
    val p = prefsState
    val bonus = if (p != null && p.bonusDay == day) p.bonusMinutes else 0
    // Latched: the lock only clears when a grant, a new limit or a new day changes the key (see kidLocked).
    var latched by remember(day, kid.dailyLimitMin, bonus) { mutableStateOf(false) }
    val timeUp = kidLocked(latched, usedMin, kid.dailyLimitMin, bonus)
    LaunchedEffect(timeUp) { if (timeUp) latched = true }
    // While the lock screen shows, the study clock is held, so the minutes spent locked do not eat a grant.
    LaunchedEffect(timeUp, clock) { clock?.hold(app.platform.uptimeMillis(), timeUp) }
    DisposableEffect(clock) { onDispose { clock?.hold(app.platform.uptimeMillis(), false) } }
    val usedNowSeconds by rememberUpdatedState((log?.seconds ?: 0) + kidLiveSeconds(clock?.resumedAt ?: 0L, now))

    androidx.compose.runtime.CompositionLocalProvider(LocalReward provides { s -> reward = s }) {
        // The reward is a sibling of the padded content, so its scrim covers the system bars too. While it shows, a screen
        // reader stays inside it: the content under it is cleared from the semantics tree.
        Box(Modifier.fillMaxSize()) {
            Box(
                Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).statusBarsPadding().navigationBarsPadding()
                    .then(if (reward != null) Modifier.clearAndSetSemantics { } else Modifier),
            ) {
                if (timeUp) {
                    TimeUpScreen(onUnlock = {
                        val used = usedNowSeconds
                        scope.launch {
                            val cur = app.prefs.current()
                            val day0 = today()
                            val given = if (cur.bonusDay == day0) cur.bonusMinutes else 0
                            app.prefs.update { it.copy(bonusDay = day0, bonusMinutes = kidGrantedBonus(given, used, kid.dailyLimitMin)) }
                            app.platform.toast("Thêm $KID_GRANT_MIN phút")
                        }
                    })
                } else NavHost(nav, startDestination = "k/home") {
                    val back: () -> Unit = { nav.popBackStack() }
                    val go: (String) -> Unit = { nav.navigate(it) }
                    composable("k/home") { KidsHome(kid, usedMin, bonus, pronLabReady, { parentUnlocked = true }, go) }
                    composable("k/words") { KidTopicsScreen(back, go) }
                    composable("k/words/{id}") { e -> KidWordsScreen(e.arguments?.read { getStringOrNull("id") }!!, back) }
                    composable("k/listen") { KidListenGame(back) }
                    composable("k/games") { KidGamesScreen(back, go) }
                    composable("k/memory") { KidMemoryGame(back) }
                    composable("k/bubbles") { KidBubbleGame(back) }
                    composable("k/spell") { KidSpellGame(back) }
                    composable("k/stories") { KidStoriesScreen(back, go) }
                    composable("k/story/{id}") { e -> KidStoryReader(e.arguments?.read { getStringOrNull("id") }!!, back) }
                    composable("k/rhymes") { KidRhymesScreen(back, go) }
                    composable("k/rhyme/{id}") { e -> KidRhymeScreen(e.arguments?.read { getStringOrNull("id") }!!, back) }
                    composable("k/phonics") { KidPhonicsScreen(back) }
                    composable("k/sight") { KidSightScreen(back) }
                    composable("k/phrases") { KidPhrasesScreen(back) }
                    composable("k/stickers") { KidStickersScreen(back) }
                    extraRoutes(go, back)
                    // The route has no PIN check of its own: it opens only after the gate on the home screen set the flag. The flag is
                    // plain remember (not saved), so after process death a restored back stack pops straight back to the home screen.
                    composable("k/parent") {
                        if (parentUnlocked) {
                            DisposableEffect(Unit) { onDispose { parentUnlocked = false } }
                            ParentArea(kid, usedMin, bonus, back)
                        } else LaunchedEffect(Unit) { nav.popBackStack() }
                    }
                }
            }
            reward?.let { s -> RewardOverlay(s) { reward = null } }
        }
    }
}

/** Top bar for kids screens: a big back button and a title. */
@Composable
fun KidBar(title: String, back: (() -> Unit)?) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        if (back != null) IconButton(onClick = back, modifier = Modifier.size(56.dp)) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, "Quay lại", modifier = Modifier.size(32.dp))
        }
        Text(title, style = MaterialTheme.typography.headlineMedium, modifier = Modifier.padding(start = 4.dp))
    }
}

@Composable
private fun KidsHome(kid: LearnerProfile, usedMin: Int, bonusMin: Int, pronLabReady: () -> Boolean, onParentUnlocked: () -> Unit, go: (String) -> Unit) {
    val app = LocalApp.current
    val p by app.prefs.profile.collectAsState(initial = null)
    val stickers = p?.stickers?.split(',')?.count { it.isNotBlank() } ?: 0
    var gate by remember { mutableStateOf(false) }
    // The pronunciation lab only shows when an adult has already downloaded its model.
    val labReady = pronLabReady()
    val list = tiles(kid.age).filter { it.route != "k/pronlab" || labReady }
    val time = kidTimeLeft(kid.dailyLimitMin, bonusMin, usedMin)
    BoxWithConstraints(Modifier.fillMaxSize()) {
        // Columns with 16 dp padding and a 14 dp gap (two on a phone): the old tile was this square. The tile now grows with the window.
        val columns = kidColumns(maxWidth)
        val square = (maxWidth - 32.dp - 14.dp * (columns - 1)) / columns
        val tileHeight = kidTileHeight(maxHeight, (list.size + columns - 1) / columns, KID_HOME_HEADER + if (time != null) KID_HOME_TIME_ROW else 0.dp, square, tablet = maxWidth >= 600.dp)
        LazyVerticalGrid(
            columns = GridCells.Fixed(columns),
            contentPadding = PaddingValues(16.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            item(span = { GridItemSpan(columns) }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Avatar(kid.avatar, 64)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Chào ${kid.displayName()}!", style = MaterialTheme.typography.headlineMedium)
                        Text("${Emoji.of("2B50")} $stickers nhãn dán", style = MaterialTheme.typography.bodyLarge)
                    }
                    // Parent area behind the PIN (or a sum when no PIN is set).
                    IconButton(onClick = { gate = true }) { Icon(Icons.Filled.Lock, "Khu phụ huynh", tint = MaterialTheme.colorScheme.onSurfaceVariant) }
                }
            }
            if (time != null) item(span = { GridItemSpan(columns) }) { KidTimeBar(time, rememberKidNight(p?.kidNight == true)) }
            items(list, key = { it.route }) { t ->
                Column(
                    Modifier.heightIn(min = tileHeight).clip(RoundedCornerShape(28.dp)).background(t.color.copy(alpha = 0.16f))
                        .kidClick("Mở ${t.title}") { go(t.route) }
                        .semantics { contentDescription = "${t.title}. ${t.sub}" }.padding(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = if (maxWidth >= 600.dp) Arrangement.Center else Arrangement.Top,
                ) {
                    Text(Emoji.of(t.icon), fontSize = 56.sp)
                    Spacer(Modifier.height(6.dp))
                    Text(t.title, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center, fontWeight = FontWeight.Bold)
                    Text(t.sub, style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center, minLines = 2, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
    if (gate) PinDialog(app.profiles, onDismiss = { gate = false }) { gate = false; onParentUnlocked(); go("k/parent") }
}

/** Today's time left: a sun (a moon at night), a 16 dp bar of the remaining share and "Còn N phút". A screen reader gets one progress value. */
@Composable
private fun KidTimeBar(t: KidTimeLeft, night: Boolean) {
    val text = "Còn ${t.minutes} phút"
    Row(
        Modifier.fillMaxWidth().heightIn(min = 32.dp).clearAndSetSemantics {
            contentDescription = text
            progressBarRangeInfo = ProgressBarRangeInfo(t.fraction, 0f..1f)
        },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // The row speaks for the emoji: one sentence with the minutes left, whether it is a sun or a moon.
        Text(Emoji.of(kidTimeIcon(night)), fontSize = 24.sp)
        Spacer(Modifier.width(8.dp))
        Box(Modifier.weight(1f).height(16.dp).clip(RoundedCornerShape(8.dp)).background(MaterialTheme.colorScheme.surfaceVariant)) {
            Box(Modifier.fillMaxHeight().fillMaxWidth(t.fraction).clip(RoundedCornerShape(8.dp)).background(MaterialTheme.colorScheme.tertiary))
        }
        Spacer(Modifier.width(8.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun TimeUpScreen(onUnlock: () -> Unit) {
    val app = LocalApp.current
    val switch = LocalProfileSwitcher.current
    var gate by remember { mutableStateOf(false) }
    var toAdult by remember { mutableStateOf(false) }
    // A parent may want the phone back while the child's time is up, without first adding time.
    val profilesState by app.profiles.state.collectAsState()
    val adult = profilesState.profiles.firstOrNull { !it.age.isKid }
    Column(
        Modifier.fillMaxSize().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(Emoji.of("1F319"), fontSize = 96.sp)
        Text("Hết giờ học hôm nay rồi!", style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
        Text("Bé học giỏi lắm. Mai mình học tiếp nhé.", style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 8.dp))
        Spacer(Modifier.height(32.dp))
        TextButton(onClick = { gate = true }) { Text("Bố mẹ: cho thêm 15 phút") }
        if (adult != null) TextButton(onClick = { toAdult = true }) { Text("Bố mẹ: chuyển sang ${adult.displayName()}") }
    }
    if (gate) PinDialog(app.profiles, onDismiss = { gate = false }) { gate = false; onUnlock() }
    if (toAdult && adult != null) PinDialog(app.profiles, onDismiss = { toAdult = false }) { toAdult = false; switch(adult.id) }
}

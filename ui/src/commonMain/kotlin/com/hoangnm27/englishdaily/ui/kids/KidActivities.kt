package com.hoangnm27.englishdaily.ui.kids

import com.hoangnm27.englishdaily.ui.components.appFilterChipColors
import com.hoangnm27.englishdaily.ui.StudyActivityWhile
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.produceState
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hoangnm27.englishdaily.core.Scoring
import com.hoangnm27.englishdaily.data.AgeGroup
import com.hoangnm27.englishdaily.data.Emoji
import com.hoangnm27.englishdaily.data.KidWord
import org.jetbrains.compose.resources.decodeToImageBitmap
import com.hoangnm27.englishdaily.ui.components.LocalApp
import com.hoangnm27.englishdaily.ui.components.MicBlockedNotice
import com.hoangnm27.englishdaily.ui.components.micDeniedText
import com.hoangnm27.englishdaily.ui.components.MicButton
import com.hoangnm27.englishdaily.ui.components.rememberListener
import com.hoangnm27.englishdaily.ui.theme.Good
import com.hoangnm27.englishdaily.ui.theme.KidCoral
import com.hoangnm27.englishdaily.ui.theme.KidSky
import com.hoangnm27.englishdaily.ui.theme.KidSun
import com.hoangnm27.englishdaily.ui.theme.KidTeal
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import com.hoangnm27.englishdaily.ui.components.appOutlinedColors

private val band @Composable get() = LocalApp.current.profile.age.band
private val young @Composable get() = LocalApp.current.profile.age == AgeGroup.KID_3_5

/** Shown in the sticker book while no sticker is earned yet. */
internal const val STICKER_HINT = "Xong một hoạt động để nhận nhãn dán"

/**
 * Big round "listen" button. [isAnswer] is true where the spoken word is what the child has to find (a listening quiz or
 * game): the spoken label then leaves the word out, or a screen reader would read the answer aloud.
 */
@Composable
internal fun HearButton(text: String, slow: Boolean = false, size: Int = 64, turtle: Boolean = slow, isAnswer: Boolean = false) {
    val app = LocalApp.current
    val label = hearLabel(text, slow, isAnswer)
    Box(
        Modifier.size(size.dp).clip(CircleShape).background(KidSky).kidClick(label) { app.tts.speak(text, slow = slow) }
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        // A turtle marks the slow voice where a normal-speed button sits next to it, so a child who cannot
        // read still tells the two apart. A lone play button keeps the speaker icon. The button speaks for both.
        if (turtle) Text(Emoji.of("1F422"), fontSize = (size * 0.45f).sp, modifier = Modifier.clearAndSetSemantics { })
        else Icon(Icons.AutoMirrored.Filled.VolumeUp, null, tint = Color.White, modifier = Modifier.size((size * 0.5f).dp))
    }
}

/** The spoken label of a listen button: the word is named only where it is already on screen. */
internal fun hearLabel(text: String, slow: Boolean, isAnswer: Boolean): String {
    val base = if (slow) "Nghe chậm" else "Nghe"
    return if (isAnswer) (if (slow) base else "$base từ") else "$base $text"
}

/** The normal and the slow listen buttons: the same size, side by side on one centred row. */
@Composable
internal fun KidHearRow(text: String) {
    Row(
        Modifier.fillMaxWidth().padding(16.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically,
    ) {
        HearButton(text)
        HearButton(text, slow = true)
    }
}

/**
 * Speaking for kids. Ages 3-5: record and hear yourself (no score: speech recognition is not reliable for
 * young voices). Ages 6-12: the phone's recognizer checks the words, with a lenient pass mark.
 */
@Composable
private fun SayIt(target: String, onPass: () -> Unit) {
    val app = LocalApp.current
    if (young) {
        val rec = remember { app.platform.recorder() }
        DisposableEffect(Unit) { onDispose { rec.release() } }
        val recording by rec.recording.collectAsState()
        val hearing by rec.playing.collectAsState()
        StudyActivityWhile(hearing)
        var has by remember(target) { mutableStateOf(false) }
        val perm = app.platform.rememberMicPermission { app.tts.stop(); rec.start() }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            Button(onClick = {
                if (!app.platform.hasMic()) { perm.request(); return@Button }
                if (recording) { rec.stop(); has = rec.hasRecording(); if (has) onPass() } else { app.tts.stop(); rec.start() }
            }) {
                Icon(if (recording) Icons.Filled.Stop else Icons.Filled.FiberManualRecord, null)
                Text(if (recording) " Xong" else " Bé nói")
            }
            if (has) OutlinedButton(colors = appOutlinedColors(), onClick = { rec.play() }) { Icon(Icons.Filled.PlayArrow, null); Text(" Nghe bé") }
        }
        if (perm.blocked) MicBlockedNotice() else if (perm.denied) Text(
            micDeniedText(kid = true), style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(top = 6.dp),
        )
        }
    } else {
        val listener = rememberListener()
        var result by remember(target) { mutableStateOf<Int?>(null) }
        MicButton(listener, allowTyping = false, expected = target, beforeStart = { app.tts.stop() }) { res ->
            val (_, m) = Scoring.bestMatch(target, res.alternatives)
            result = m.score
            if (m.score >= 50) onPass()
        }
        result?.let {
            Text(
                if (it >= 50) "${Emoji.of("2B50")} Giỏi quá!" else "Gần đúng rồi, nghe lại rồi nói lần nữa nhé.",
                color = if (it >= 50) Good else MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.titleMedium,
            )
        }
    }
}

// ======================= WORDS =======================

@Composable
fun KidTopicsScreen(back: () -> Unit, go: (String) -> Unit) {
    val app = LocalApp.current
    val topics = app.content.kids.topics(band)
    Column(Modifier.fillMaxSize()) {
        KidBar("Từ và tranh", back)
        LazyVerticalGrid(GridCells.Fixed(3), contentPadding = PaddingValues(12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(topics, key = { it.id }) { t ->
                Column(
                    Modifier.heightIn(min = 130.dp).clip(RoundedCornerShape(22.dp)).background(KidSun.copy(alpha = 0.18f)).kidClick("Mở ${t.titleVi}") { go("k/words/${t.id}") }.padding(8.dp),
                    // Top-aligned: the picture sits at the same height in every tile, whatever the title's line count.
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Top,
                ) {
                    Text(Emoji.of(t.icon), fontSize = 44.sp, modifier = Modifier.padding(top = 10.dp))
                    // Two lines are reserved for the title; with a larger font the tile grows to fit (heightIn), nothing is cut.
                    Text(t.titleVi, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center, minLines = 2)
                }
            }
        }
    }
}

@Composable
fun KidWordsScreen(topicId: String, back: () -> Unit) {
    val app = LocalApp.current
    val reward = LocalReward.current
    val scope = rememberCoroutineScope()
    val topic = app.content.kids.pack.words.first { it.id == topicId }
    val size = topic.words.size
    // i == size is the "Xong!" card after the last word.
    var i by remember { mutableIntStateOf(0) }
    val seen = remember { mutableSetOf<Int>() }
    var rewarded by remember { mutableStateOf(false) }
    val p by app.prefs.profile.collectAsState(initial = null)
    val w = topic.words.getOrNull(i)
    LaunchedEffect(i) {
        if (w == null) return@LaunchedEffect
        seen += i
        app.tts.speak(w.en)
        if (!rewarded && seen.size == size) {
            rewarded = true
            app.awardSticker("words:$topicId")?.let(reward)
        }
    }
    BoxWithConstraints(Modifier.fillMaxSize()) {
    // Sideways on a tablet or a phone the picture would fill the height and push the word and the buttons off the screen: it goes left, the rest right.
    val split = kidSplit(maxWidth, maxHeight)
    val side = kidPictureSide(maxWidth, maxHeight)
    Column(Modifier.fillMaxSize()) {
    Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally) {
        KidBar(topic.titleVi, back)
        if (w == null) {
            KidDoneCard(size, "từ", p?.stickers?.split(',')?.count { it.isNotBlank() } ?: 0, onAgain = { i = 0 }, onList = back)
        } else {
            Text("${i + 1} / $size", style = MaterialTheme.typography.bodyMedium)
            val picture: @Composable (Modifier) -> Unit = { m ->
                Box(
                    m.clip(RoundedCornerShape(32.dp)).background(KidTeal.copy(alpha = 0.12f)).kidClick("Nghe từ ${w.en}") { app.tts.speak(w.en) },
                    contentAlignment = Alignment.Center,
                ) { Text(Emoji.of(w.emoji), fontSize = if (split) 110.sp else 140.sp) }
            }
            val details: @Composable ColumnScope.() -> Unit = {
                Text(w.en, fontSize = 44.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                Text(w.vi, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                KidHearRow(w.en)
                SayIt(w.en) { scope.launch { app.progress.logSpeech("kid", w.en, "", 100, 0) } }
            }
            if (split) KidSplitRow(picture = { picture(Modifier.size(side)) }, details = details)
            else {
                picture(Modifier.padding(16.dp).fillMaxWidth().aspectRatio(1.2f))
                details()
            }
        }
    }
    if (w != null) KidNavButtons(i, size, onPrev = { i-- }, onNext = { i++ })
    }
    }
}

/**
 * The sideways layout of a picture screen: the picture on the left, [details] centred on the right, both half the width.
 * The row has no fixed height, so it sits inside the screen's scrolling column like the stacked layout does.
 */
@Composable
internal fun KidSplitRow(picture: @Composable () -> Unit, details: @Composable ColumnScope.() -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(24.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { picture() }
        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) { details() }
    }
}

// ======================= LISTEN AND TAP =======================

/** Hear a word, tap the right picture of three. Five right answers earn a sticker. */
@Composable
fun KidListenGame(back: () -> Unit) {
    val app = LocalApp.current
    val reward = LocalReward.current
    val scope = rememberCoroutineScope()
    val b = band
    val pool = remember { app.content.kids.topics(b).flatMap { it.words }.distinctBy { it.emoji } }
    fun round(): Pair<KidWord, List<KidWord>> {
        val answer = pool.random()
        val others = pool.filter { it.emoji != answer.emoji }.shuffled().take(2)
        return answer to (others + answer).shuffled()
    }
    var r by remember { mutableStateOf(round()) }
    var picked by remember { mutableStateOf<KidWord?>(null) }
    var score by remember { mutableIntStateOf(0) }
    LaunchedEffect(r) { delay(300); app.tts.speak(r.first.en) }
    // The boxes share what the rest of the screen leaves (88..120 dp each); on a short phone or at font scale 2.0 the column
    // scrolls instead of pushing the last box off the screen.
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val optionHeight = listenOptionHeight(maxHeight)
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally) {
            KidBar("Nghe và chọn", back)
            Text("${Emoji.of("2B50")} $score / 5", style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(8.dp))
            HearButton(r.first.en, size = 88, isAnswer = true)
            Text("Tranh nào là từ bé vừa nghe?", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(12.dp))
            r.second.forEach { opt ->
                val state = when { picked == null -> null; opt == r.first -> true; opt == picked -> false; else -> null }
                Box(
                    Modifier.shakeOnWrong(state == false, haptic = !young).padding(horizontal = 24.dp, vertical = 8.dp).fillMaxWidth().heightIn(min = optionHeight).clip(RoundedCornerShape(28.dp))
                        .background(when (state) { true -> Good.copy(alpha = 0.3f); false -> KidCoral.copy(alpha = 0.25f); null -> KidSun.copy(alpha = 0.16f) })
                        .semantics { if (state != null) stateDescription = if (state) "đúng" else "chưa đúng" }
                        .kidClick("Chọn tranh", enabled = picked == null) {
                            picked = opt
                            if (opt == r.first) {
                                score++
                                scope.launch {
                                    delay(900)
                                    if (score >= 5) { score = 0; app.awardSticker("listen")?.let(reward) }
                                    picked = null; r = round()
                                }
                            } else {
                                app.tts.speak(r.first.en)
                                scope.launch { delay(1400); picked = null }
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(Emoji.of(opt.emoji), fontSize = 72.sp)
                        if (state == true) Text("  ${opt.en}", fontSize = 28.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

// ======================= STORIES =======================

/** Where a story picture stands: still decoding, ready, or not there (a missing or bad file shows nothing, as before). */
internal sealed interface StoryPic {
    data object Loading : StoryPic
    class Ready(val bitmap: androidx.compose.ui.graphics.ImageBitmap) : StoryPic
    data object Missing : StoryPic
}

/**
 * A story picture decoded on Dispatchers.Default, so a page turn or a scrolling list never waits on a WebP decode. While it
 * decodes, a box of the same size holds the place ([modifier] fixes the size), so nothing jumps when the picture arrives.
 */
@Composable
private fun StoryPicture(id: String, n: Int, contentScale: ContentScale, modifier: Modifier) {
    val platform = LocalApp.current.platform
    val path = storyImagePath(id, n)
    val pic by produceState<StoryPic>(StoryPic.Loading, path) {
        value = withContext(Dispatchers.Default) {
            try {
                platform.assetBytes(path)?.decodeToImageBitmap()?.let { StoryPic.Ready(it) } ?: StoryPic.Missing
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                StoryPic.Missing
            }
        }
    }
    when (val p = pic) {
        StoryPic.Loading -> Box(modifier.background(MaterialTheme.colorScheme.surfaceVariant))
        is StoryPic.Ready -> Image(p.bitmap, null, contentScale = contentScale, modifier = modifier)
        StoryPic.Missing -> {}
    }
}

/** The bundled picture of page [n] of story [id]; page 0 is the cover. */
internal fun storyImagePath(id: String, n: Int): String = "kids/stories/$id/" + n.toString().padStart(2, '0') + ".webp"

@Composable
fun KidStoriesScreen(back: () -> Unit, go: (String) -> Unit) {
    val app = LocalApp.current
    val stories = app.content.kids.stories(band)
    val lessons by app.progress.lessons.collectAsState(initial = emptyList())
    val read = lessons.map { it.id }.toSet()
    Column(Modifier.fillMaxSize()) {
        KidBar("Truyện tranh", back)
        LazyVerticalGrid(GridCells.Fixed(2), contentPadding = PaddingValues(12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            items(stories, key = { it.id }) { s ->
                Column(Modifier.clip(RoundedCornerShape(20.dp)).background(MaterialTheme.colorScheme.surfaceContainerLow).kidClick("Mở truyện ${s.title}") { go("k/story/${s.id}") }) {
                    StoryPicture(s.id, 0, ContentScale.Crop, Modifier.fillMaxWidth().aspectRatio(1f))
                    Text(
                        (if ("kid:story:${s.id}" in read) Emoji.of("2705") + " " else "") + s.title,
                        // Two lines are always reserved, so the tiles of a row are the same height and the pictures line up.
                        style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(10.dp), minLines = 2, maxLines = 2,
                    )
                }
            }
        }
    }
}

/** One page at a time: picture, text, read aloud. Ages 3-5 hear it page by page automatically. */
@Composable
fun KidStoryReader(id: String, back: () -> Unit) {
    val app = LocalApp.current
    val reward = LocalReward.current
    val scope = rememberCoroutineScope()
    val s = app.content.kids.stories.first { it.id == id }
    val last = s.pages.size // index s.pages.size = credits page
    var page by remember { mutableIntStateOf(0) }
    var auto by remember { mutableStateOf(false) }
    val isYoung = young
    fun readPage(p: Int) {
        if (p < s.pages.size) app.tts.speak(s.pages[p], slow = isYoung) {
            if (auto && p + 1 <= last) scope.launch { delay(700); page = p + 1 }
        }
    }
    LaunchedEffect(page) {
        if (page < s.pages.size) readPage(page)
        if (page == last) app.awardSticker("story:$id")?.let(reward)
    }
    DisposableEffect(Unit) { onDispose { app.tts.stop() } }
    BoxWithConstraints(Modifier.fillMaxSize()) {
    // Sideways, the square picture would be as tall as the screen is wide: it goes left and the text and buttons right.
    val split = kidSplit(maxWidth, maxHeight)
    val side = kidPictureSide(maxWidth, maxHeight)
    Column(Modifier.fillMaxSize()) {
    Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally) {
        KidBar(s.title, back)
        if (page < s.pages.size) {
            val details: @Composable ColumnScope.() -> Unit = {
                Text(
                    s.pages[page], fontSize = if (isYoung) 26.sp else 22.sp, lineHeight = if (isYoung) 36.sp else 31.sp,
                    textAlign = TextAlign.Center, modifier = Modifier.padding(20.dp).kidClick("Nghe lại trang này", shape = RoundedCornerShape(12.dp)) { readPage(page) },
                )
                Text("${minOf(page + 1, last)} / $last", style = MaterialTheme.typography.bodyMedium)
                FilledTonalButton(onClick = { auto = !auto; if (auto) readPage(page) else app.tts.stop() }, modifier = Modifier.padding(top = 8.dp)) {
                    Text(if (auto) "Dừng kể" else "Kể cả truyện cho bé nghe")
                }
            }
            if (split) KidSplitRow(
                picture = { StoryPicture(s.id, page + 1, ContentScale.Fit, Modifier.size(side).clip(RoundedCornerShape(24.dp))) },
                details = details,
            ) else {
                StoryPicture(s.id, page + 1, ContentScale.Fit, Modifier.padding(horizontal = 16.dp).fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(24.dp)))
                details()
            }
        } else {
            Text(Emoji.of("1F389"), fontSize = 96.sp, modifier = Modifier.padding(top = 24.dp))
            Text("Hết truyện!", style = MaterialTheme.typography.headlineMedium)
            Text(
                "Lời: ${s.author}\nTranh: ${s.illustrator}\nGiấy phép: ${s.license}\n${s.source}",
                style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center, modifier = Modifier.padding(20.dp),
            )
        }
        if (page >= s.pages.size) Text("${minOf(page + 1, last)} / $last", style = MaterialTheme.typography.bodyMedium)
        Spacer(Modifier.height(24.dp))
    }
    KidNavButtons(
        page, last, onPrev = { auto = false; app.tts.stop(); page-- }, onNext = { auto = false; app.tts.stop(); page++ },
        middle = { if (page < s.pages.size) HearButton(s.pages[page], slow = isYoung, size = 56, turtle = false) },
    )
    }
    }
}

// ======================= RHYMES =======================

@Composable
fun KidRhymesScreen(back: () -> Unit, go: (String) -> Unit) {
    val app = LocalApp.current
    val rhymes = app.content.kids.rhymes(band)
    Column(Modifier.fillMaxSize()) {
        KidBar("Đồng dao", back)
        LazyVerticalGrid(GridCells.Fixed(2), contentPadding = PaddingValues(12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            items(rhymes, key = { it.id }) { r ->
                Column(
                    Modifier.clip(RoundedCornerShape(22.dp)).background(KidSky.copy(alpha = 0.14f)).kidClick("Mở bài ${r.title}") { go("k/rhyme/${r.id}") }.padding(14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(Emoji.of(r.icon), fontSize = 48.sp)
                    // Three lines are always reserved (the longest title takes three), so the tiles of a row share one height.
                    Text(r.title, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center, minLines = 3)
                }
            }
        }
    }
}

/** Line by line: the voice says a line, the child says it back. */
@Composable
fun KidRhymeScreen(id: String, back: () -> Unit) {
    val app = LocalApp.current
    val reward = LocalReward.current
    val scope = rememberCoroutineScope()
    val r = app.content.kids.pack.rhymes.first { it.id == id }
    var line by remember { mutableIntStateOf(-1) }
    var said by remember { mutableIntStateOf(0) }
    fun playAll(from: Int = 0) {
        if (from >= r.lines.size) { line = -1; return }
        line = from
        app.tts.speak(r.lines[from]) { scope.launch { delay(250); playAll(from + 1) } }
    }
    DisposableEffect(Unit) { onDispose { app.tts.stop() } }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally) {
        KidBar(r.title, back)
        Text(Emoji.of(r.icon), fontSize = 88.sp)
        Button(onClick = { playAll() }, modifier = Modifier.padding(8.dp)) { Icon(Icons.AutoMirrored.Filled.VolumeUp, null); Text("  Nghe cả bài", fontSize = 18.sp) }
        r.lines.forEachIndexed { i, l ->
            Column(
                Modifier.padding(horizontal = 16.dp, vertical = 4.dp).fillMaxWidth().clip(RoundedCornerShape(18.dp))
                    .background(if (i == line) KidSun.copy(alpha = 0.35f) else MaterialTheme.colorScheme.surfaceContainerLow)
                    .kidClick("Nghe chậm dòng này") { line = i; app.tts.speak(l, slow = true) }.padding(14.dp),
            ) {
                Text(l, fontSize = 21.sp, lineHeight = 29.sp)
                if (i == line) Box(Modifier.padding(top = 8.dp)) {
                    SayIt(l) {
                        said++
                        if (said == minOf(3, r.lines.size)) scope.launch { app.awardSticker("rhyme:$id")?.let(reward) }
                    }
                }
            }
        }
        Text("Bấm một dòng để nghe chậm và nói theo.", style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(16.dp))
    }
}

// ======================= PHONICS =======================

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun KidPhonicsScreen(back: () -> Unit) {
    val app = LocalApp.current
    val reward = LocalReward.current
    val scope = rememberCoroutineScope()
    val phases = app.content.kids.phonics(band)
    var phase by remember { mutableIntStateOf(0) }
    var sel by remember(phase) { mutableIntStateOf(0) }
    var mode by remember { mutableIntStateOf(0) } // 0 sounds, 1 which word
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        KidBar("Chữ và âm", back)
        Row(Modifier.padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(mode == 0, { mode = 0 }, label = { Text("Âm và từ") }, colors = appFilterChipColors())
            FilterChip(mode == 1, { mode = 1 }, label = { Text("Nghe đúng từ") }, colors = appFilterChipColors())
        }
        if (mode == 1) { BlendGame(onWin = { scope.launch { app.awardSticker("blend")?.let(reward) } }); return@Column }
        Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            phases.forEachIndexed { i, p -> FilterChip(phase == i, { phase = i }, label = { Text(p.phase) }, colors = appFilterChipColors()) }
        }
        val sounds = phases[phase].sounds
        FlowRow(Modifier.fillMaxWidth().padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            sounds.forEachIndexed { i, s ->
                Box(
                    Modifier.size(58.dp).clip(RoundedCornerShape(16.dp))
                        .background(if (i == sel) KidCoral else KidSun.copy(alpha = 0.25f)).kidClick("Chọn âm ${s.grapheme.replace("_", "-")}") { sel = i }
                        .semantics { selected = i == sel },
                    contentAlignment = Alignment.Center,
                ) { Text(s.grapheme.replace("_", "-"), fontSize = 24.sp, fontWeight = FontWeight.Bold, color = if (i == sel) Color.White else MaterialTheme.colorScheme.onSurface) }
            }
        }
        val s = sounds[sel]
        Column(Modifier.fillMaxWidth().padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(s.grapheme.replace("_", "-"), fontSize = 96.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            s.examples.forEach { ex ->
                Row(
                    Modifier.padding(6.dp).fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(MaterialTheme.colorScheme.surfaceContainerLow)
                        .kidClick("Nghe từ ${ex.word}") { app.tts.speak(ex.word, slow = true) }.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(if (ex.emoji.isNotEmpty()) Emoji.of(ex.emoji) else Emoji.of("1F524"), fontSize = 44.sp)
                    Spacer(Modifier.size(14.dp))
                    Text(highlight(ex.word, s.grapheme, MaterialTheme.colorScheme.primary), fontSize = 32.sp, modifier = Modifier.weight(1f))
                    HearButton(ex.word, slow = true, size = 48)
                }
            }
            Text(
                "Bé đọc to từ, chú ý phần chữ màu đỏ. Bấm tranh để nghe chậm.",
                style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 8.dp),
            )
        }
    }
}

/** The word with the letters of the sound in red, e.g. "sh" in "ship"; "a_e" marks both a and e. */
private fun highlight(word: String, grapheme: String, color: Color) = androidx.compose.ui.text.buildAnnotatedString {
    val red = androidx.compose.ui.text.SpanStyle(color = color, fontWeight = FontWeight.Bold)
    val marks = BooleanArray(word.length)
    if (grapheme.contains('_')) {
        val (a, e) = grapheme.split('_')
        val i = word.indexOf(a)
        if (i >= 0 && i + 2 < word.length + 1) { marks[i] = true; word.indexOf(e, i + 2).takeIf { it > 0 }?.let { marks[it] = true } }
    } else {
        val i = word.lowercase().indexOf(grapheme)
        if (i >= 0) for (k in i until i + grapheme.length) marks[k] = true
    }
    word.forEachIndexed { k, c -> if (marks[k]) withStyle(red) { append(c) } else append(c) }
}

/** Hear a word, pick its spelling from three that look alike (cat, cot, cut). */
@Composable
private fun BlendGame(onWin: () -> Unit) {
    val app = LocalApp.current
    val scope = rememberCoroutineScope()
    val sets = app.content.kids.pack.blend
    var set by remember { mutableStateOf(sets.random()) }
    val answer = set.first()
    val options = remember(set) { set.shuffled() }
    var picked by remember(set) { mutableStateOf<String?>(null) }
    var score by remember { mutableIntStateOf(0) }
    LaunchedEffect(set) { delay(300); app.tts.speak(answer, slow = true) }
    Column(Modifier.fillMaxWidth().padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text("${Emoji.of("2B50")} $score / 5", style = MaterialTheme.typography.titleLarge)
        HearButton(answer, slow = true, size = 88, turtle = false, isAnswer = true)
        Text("Từ nào bé vừa nghe?", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(12.dp))
        options.forEach { o ->
            val st = when { picked == null -> null; o == answer -> true; o == picked -> false; else -> null }
            Box(
                Modifier.shakeOnWrong(st == false, haptic = !young).padding(6.dp).fillMaxWidth().height(80.dp).clip(RoundedCornerShape(24.dp))
                    .background(when (st) { true -> Good.copy(alpha = 0.3f); false -> KidCoral.copy(alpha = 0.25f); null -> KidSun.copy(alpha = 0.16f) })
                    .border(2.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(24.dp))
                    .semantics { if (st != null) stateDescription = if (st) "đúng" else "chưa đúng" }
                    .kidClick("Chọn từ $o", enabled = picked == null) {
                        picked = o
                        if (o == answer) {
                            score++
                            scope.launch { delay(900); if (score >= 5) { score = 0; onWin() }; set = sets.random() }
                        } else scope.launch { app.tts.speak(answer, slow = true); delay(1400); picked = null }
                    },
                contentAlignment = Alignment.Center,
            ) { Text(o, fontSize = 36.sp, fontWeight = FontWeight.Bold) }
        }
    }
}

// ======================= SIGHT WORDS =======================

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun KidSightScreen(back: () -> Unit) {
    val app = LocalApp.current
    val reward = LocalReward.current
    val scope = rememberCoroutineScope()
    val lists = app.content.kids.pack.sight
    var li by remember { mutableIntStateOf(0) }
    var quiz by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        KidBar("Từ hay gặp", back)
        Row(Modifier.padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            lists.forEachIndexed { i, l -> FilterChip(li == i, { li = i; quiz = false }, label = { Text(l.list) }, colors = appFilterChipColors()) }
        }
        val words = lists[li].words
        Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(!quiz, { quiz = false }, label = { Text("Thẻ từ") }, colors = appFilterChipColors())
            FilterChip(quiz, { quiz = true }, label = { Text("Đố bé") }, colors = appFilterChipColors())
        }
        if (!quiz) {
            FlowRow(Modifier.padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                words.forEach { w ->
                    Box(
                        Modifier.clip(RoundedCornerShape(16.dp)).background(KidTeal.copy(alpha = 0.14f)).kidClick("Nghe từ $w") { app.tts.speak(w) }.padding(horizontal = 16.dp, vertical = 10.dp),
                    ) { Text(w, fontSize = 26.sp, fontWeight = FontWeight.SemiBold) }
                }
            }
            Text("Bấm một từ để nghe. Những từ này xuất hiện rất nhiều trong sách, đọc nhanh được là đọc trôi.", style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(16.dp))
        } else {
            var target by remember(li) { mutableStateOf(words.random()) }
            val opts = remember(target) { (words.filter { it != target }.shuffled().take(3) + target).shuffled() }
            var picked by remember(target) { mutableStateOf<String?>(null) }
            var score by remember(li) { mutableIntStateOf(0) }
            LaunchedEffect(target) { delay(300); app.tts.speak(target) }
            Column(Modifier.fillMaxWidth().padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("${Emoji.of("2B50")} $score / 5", style = MaterialTheme.typography.titleLarge)
                HearButton(target, size = 80, isAnswer = true)
                opts.chunked(2).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(top = 10.dp)) {
                        row.forEach { o ->
                            val st = when { picked == null -> null; o == target -> true; o == picked -> false; else -> null }
                            Box(
                                Modifier.shakeOnWrong(st == false, haptic = !young).size(140.dp, 80.dp).clip(RoundedCornerShape(22.dp))
                                    .background(when (st) { true -> Good.copy(alpha = 0.3f); false -> KidCoral.copy(alpha = 0.25f); null -> KidSun.copy(alpha = 0.16f) })
                                    .semantics { if (st != null) stateDescription = if (st) "đúng" else "chưa đúng" }
                                    .kidClick("Chọn từ $o", enabled = picked == null) {
                                        picked = o
                                        if (o == target) {
                                            score++
                                            scope.launch {
                                                delay(800)
                                                if (score >= 5) { score = 0; app.awardSticker("sight:${lists[li].list}")?.let(reward) }
                                                target = words.random()
                                            }
                                        } else scope.launch { app.tts.speak(target); delay(1300); picked = null }
                                    },
                                contentAlignment = Alignment.Center,
                            ) { Text(o, fontSize = 30.sp, fontWeight = FontWeight.Bold) }
                        }
                    }
                }
            }
        }
    }
}

// ======================= PHRASES =======================

@Composable
fun KidPhrasesScreen(back: () -> Unit) {
    val app = LocalApp.current
    val reward = LocalReward.current
    val scope = rememberCoroutineScope()
    val list = app.content.kids.phrases(band)
    // i == list.size is the "Xong!" card after the last phrase.
    var i by remember { mutableIntStateOf(0) }
    var passed by remember { mutableIntStateOf(0) }
    val p by app.prefs.profile.collectAsState(initial = null)
    val ph = list.getOrNull(i)
    LaunchedEffect(i) { if (ph != null) app.tts.speak(ph.en) }
    BoxWithConstraints(Modifier.fillMaxSize()) {
    val split = kidSplit(maxWidth, maxHeight)
    Column(Modifier.fillMaxSize()) {
    Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally) {
        KidBar("Nói câu", back)
        if (ph == null) {
            KidDoneCard(list.size, "câu", p?.stickers?.split(',')?.count { it.isNotBlank() } ?: 0, onAgain = { i = 0 }, onList = back)
        } else {
            Text("${i + 1} / ${list.size}", style = MaterialTheme.typography.bodyMedium)
            val picture: @Composable () -> Unit = { Text(Emoji.of(ph.emoji), fontSize = 110.sp, modifier = Modifier.padding(12.dp)) }
            val details: @Composable ColumnScope.() -> Unit = {
                Text(ph.en, fontSize = 32.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(horizontal = 16.dp))
                Text(ph.vi, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(8.dp))
                KidHearRow(ph.en)
                SayIt(ph.en) {
                    passed++
                    if (passed == 5) scope.launch { app.awardSticker("phrases")?.let(reward) }
                }
            }
            if (split) KidSplitRow(picture, details)
            else {
                picture()
                details()
            }
        }
    }
    if (ph != null) KidNavButtons(i, list.size, onPrev = { i-- }, onNext = { i++ })
    }
    }
}

// ======================= STICKERS =======================

@Composable
fun KidStickersScreen(back: () -> Unit) {
    val app = LocalApp.current
    val p by app.prefs.profile.collectAsState(initial = null)
    val owned = p?.stickers?.split(',')?.filter { it.isNotBlank() }?.toSet().orEmpty()
    Column(Modifier.fillMaxSize()) {
        KidBar("Nhãn dán của bé", back)
        Text("${owned.size} / ${app.content.kids.pack.stickers.size}", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(horizontal = 16.dp))
        // Until the first one is earned the book says how to get it (above the grid, which fills the screen).
        if (owned.isEmpty()) Text(STICKER_HINT, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
        LazyVerticalGrid(GridCells.Fixed(4), contentPadding = PaddingValues(12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.weight(1f)) {
            items(app.content.kids.pack.stickers, key = { it }) { s ->
                Box(
                    Modifier.aspectRatio(1f).clip(RoundedCornerShape(20.dp)).background(if (s in owned) KidSun.copy(alpha = 0.25f) else MaterialTheme.colorScheme.surfaceVariant),
                    contentAlignment = Alignment.Center,
                ) { Text(if (s in owned) Emoji.of(s) else "?", fontSize = 40.sp, color = MaterialTheme.colorScheme.outline) }
            }
        }
        Text("Học xong một bài là bé được một nhãn dán mới.", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(16.dp))
    }
}

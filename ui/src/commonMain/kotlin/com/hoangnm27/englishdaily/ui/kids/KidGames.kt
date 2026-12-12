package com.hoangnm27.englishdaily.ui.kids

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hoangnm27.englishdaily.data.AgeGroup
import com.hoangnm27.englishdaily.data.Emoji
import com.hoangnm27.englishdaily.data.KidWord
import com.hoangnm27.englishdaily.ui.components.LocalApp
import com.hoangnm27.englishdaily.ui.theme.Good
import com.hoangnm27.englishdaily.ui.theme.KidCoral
import com.hoangnm27.englishdaily.ui.theme.KidGrape
import com.hoangnm27.englishdaily.ui.theme.KidLeaf
import com.hoangnm27.englishdaily.ui.theme.KidSky
import com.hoangnm27.englishdaily.ui.theme.KidSun
import com.hoangnm27.englishdaily.ui.theme.KidTeal
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Picture words for the child's age band, one per picture. */
@Composable
private fun gameWords(): List<KidWord> {
    val app = LocalApp.current
    val band = app.profile.age.band
    return remember(band) { app.content.kids.topics(band).flatMap { it.words }.distinctBy { it.emoji } }
}

private data class Game(val title: String, val sub: String, val icon: String, val color: Color, val route: String)

/** All kids' games in one place. Spelling needs reading, so it is offered from age 6. */
@Composable
fun KidGamesScreen(back: () -> Unit, go: (String) -> Unit) {
    val app = LocalApp.current
    val young = app.profile.age == AgeGroup.KID_3_5
    val games = buildList {
        add(Game("Nghe và chọn", "Nghe từ, chọn đúng tranh", "1F3AF", KidTeal, "k/listen"))
        add(Game("Lật thẻ", if (young) "Tìm hai tranh giống nhau" else "Ghép tranh với chữ", "1F0CF", KidGrape, "k/memory"))
        add(Game("Bắt bong bóng", "Chạm bóng có tranh vừa nghe", "1F388", KidSky, "k/bubbles"))
        if (!young) add(Game("Ghép chữ", "Xếp chữ cái thành từ", "1F524", KidSun, "k/spell"))
    }
    Column(Modifier.fillMaxSize()) {
        KidBar("Trò chơi", back)
        // The tiles take the height the screen has left (like the home grid), so there is no empty band under them.
        BoxWithConstraints(Modifier.fillMaxSize()) {
        val square = (maxWidth - 32.dp - 14.dp) / 2
        val tileHeight = kidTileHeight(maxHeight, (games.size + 1) / 2, 0.dp, square)
        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            contentPadding = PaddingValues(16.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            itemsIndexed(games, key = { _, g -> g.route }) { _, g ->
                Column(
                    Modifier.heightIn(min = tileHeight).clip(RoundedCornerShape(28.dp)).background(g.color.copy(alpha = 0.22f))
                        .kidClick("Mở trò ${g.title}") { go(g.route) }
                        .semantics { contentDescription = "${g.title}. ${g.sub}" }.padding(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Top,
                ) {
                    Text(Emoji.of(g.icon), fontSize = 52.sp)
                    Text(g.title, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
                    Text(g.sub, style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center, minLines = 2)
                }
            }
        }
        }
    }
}

// ======================= MEMORY =======================

private data class Card(val id: Int, val word: KidWord, val showWord: Boolean)

/**
 * Memory: flip two cards to find a pair. Ages 3-5 match two identical pictures; from 6 a picture is
 * matched with its written word. Every flipped card says its word, so the game trains the ear too.
 */
@Composable
fun KidMemoryGame(back: () -> Unit) {
    val app = LocalApp.current
    val reward = LocalReward.current
    val scope = rememberCoroutineScope()
    val pool = gameWords()
    val age = app.profile.age
    val pairs = when (age) { AgeGroup.KID_3_5 -> 3; AgeGroup.KID_6_8 -> 4; else -> 6 }
    val cols = if (pairs >= 6) 3 else 2
    fun deal(): List<Card> = pool.shuffled().take(pairs).flatMapIndexed { i, w ->
        listOf(Card(i * 2, w, false), Card(i * 2 + 1, w, age != AgeGroup.KID_3_5))
    }.shuffled()
    var cards by remember { mutableStateOf(deal()) }
    val open = remember { mutableStateListOf<Int>() }
    val found = remember { mutableStateListOf<String>() }
    var moves by remember { mutableIntStateOf(0) }
    var busy by remember { mutableStateOf(false) }
    // Each deal is a new round: items are keyed by round and id, so the cards of a new deal start face down instead of
    // turning from the old faces.
    var round by remember { mutableIntStateOf(0) }
    val done = found.size == pairs
    val reduce by app.platform.reduceMotion.collectAsState()

    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
        KidBar("Lật thẻ", back)
        Text(if (done) "Bé tìm hết rồi! ($moves lượt)" else "Tìm ${pairs - found.size} cặp nữa", style = MaterialTheme.typography.titleLarge)
        // The cards share the height the screen leaves, so all of them show at once: no scrolling to find the last row.
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
            val grid = memoryGrid(cards.size, maxWidth, maxHeight, minColumns = cols)
            val face = (grid.cardWidth.value * 0.4f).coerceIn(20f, 64f).sp
            Column(verticalArrangement = Arrangement.spacedBy(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                cards.chunked(grid.columns).forEach { rowCards ->
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        rowCards.forEach { c -> key("$round:${c.id}") {
                val faceUp = c.id in open || c.word.emoji in found
                val matched = c.word.emoji in found
                // The card turns about its vertical axis in 300 ms; the face that shows switches when it is edge-on (90 degrees).
                // With reduce motion it snaps.
                val angle by animateFloatAsState(if (faceUp) 180f else 0f, if (reduce) snap() else tween(300), label = "flip")
                val front = angle > 90f
                Box(
                    Modifier.size(grid.cardWidth, grid.cardHeight).graphicsLayer { rotationY = angle; cameraDistance = 12f * density }
                        .clip(RoundedCornerShape(20.dp))
                        .background(if (!front) KidGrape else if (matched) Good.copy(alpha = 0.25f) else KidSun.copy(alpha = 0.25f))
                        .border(2.dp, if (front) KidSun else KidGrape, RoundedCornerShape(20.dp))
                        .kidClick("Lật thẻ", enabled = !faceUp && !busy) {
                            open += c.id
                            app.tts.speak(c.word.en)
                            if (open.size == 2) {
                                moves++
                                val (a, b) = open.map { id -> cards.first { it.id == id } }
                                busy = true
                                scope.launch {
                                    delay(900)
                                    if (a.word.emoji == b.word.emoji) {
                                        found += a.word.emoji
                                        if (found.size == pairs) app.awardSticker("memory")?.let(reward)
                                    }
                                    open.clear()
                                    busy = false
                                }
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    // The front is drawn turned back by 180 degrees, so the picture and the word are not mirrored.
                    when {
                        !front -> Text("?", fontSize = face, fontWeight = FontWeight.Bold, color = Color.White)
                        c.showWord -> Text(c.word.en, fontSize = memoryWordSize(c.word.en, grid.cardWidth.value, face.value).sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, maxLines = 1, softWrap = false, modifier = Modifier.graphicsLayer { rotationY = 180f }.padding(6.dp))
                        else -> Text(Emoji.of(c.word.emoji), fontSize = face, modifier = Modifier.graphicsLayer { rotationY = 180f })
                    }
                }
                        } }
                    }
                }
            }
        }
        if (done) Button(onClick = { round++; cards = deal(); open.clear(); found.clear(); moves = 0 }, modifier = Modifier.padding(16.dp)) {
            Text("Chơi lại", fontSize = 20.sp)
        }
    }
}

// ======================= BUBBLES =======================

/**
 * Bubbles float up with pictures in them. The app says a word; the child pops the bubble with that
 * picture. Five pops earn a sticker. Bubbles keep moving, so there is a little hurry, but no timer.
 */
@Composable
fun KidBubbleGame(back: () -> Unit) {
    val app = LocalApp.current
    val reward = LocalReward.current
    val scope = rememberCoroutineScope()
    val pool = gameWords()
    val n = if (app.profile.age == AgeGroup.KID_3_5) 3 else 4
    fun round(): List<KidWord> = pool.shuffled().take(n)
    var bubbles by remember { mutableStateOf(round()) }
    var target by remember { mutableStateOf(bubbles.random()) }
    var popped by remember { mutableStateOf<String?>(null) }
    var wrong by remember { mutableStateOf<String?>(null) }
    var score by remember { mutableIntStateOf(0) }
    LaunchedEffect(target) { delay(400); app.tts.speak(target.en) }
    val colors = listOf(KidSky, KidCoral, KidLeaf, KidGrape)
    // Younger children get slower bubbles.
    val slowness = if (app.profile.age == AgeGroup.KID_3_5) 9000 else 7000
    val anim = rememberInfiniteTransition(label = "bubbles")
    val rise = (0 until 4).map { i ->
        anim.animateFloat(
            initialValue = 0f, targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(slowness + i * 1100, easing = LinearEasing), RepeatMode.Restart),
            label = "rise$i",
        )
    }

    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
        KidBar("Bắt bong bóng", back)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("${Emoji.of("2B50")} $score / 5   ", style = MaterialTheme.typography.titleLarge)
            HearButton(target.en, size = 64, isAnswer = true)
        }
        Text("Chạm vào bong bóng có tranh bé vừa nghe", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(8.dp))
        BoxWithConstraints(Modifier.fillMaxWidth().weight(1f).padding(8.dp).clip(RoundedCornerShape(24.dp)).background(MaterialTheme.colorScheme.surfaceVariant)) {
            val size = 110.dp
            bubbles.forEachIndexed { i, w ->
                // Each bubble has its own lane, speed and starting height, and always stays inside the box:
                // f goes from 1 (bottom) to 0 (top), then the bubble fades out and comes back at the bottom.
                val f = 1f - ((rise[i].value + i.toFloat() / n) % 1f)
                // Never fully transparent: with system animations off the bubbles stand still and must stay visible.
                val fade = minOf(1f, f * 8f, (1f - f) * 8f).coerceAtLeast(0.3f)
                val isPopped = popped == w.emoji
                Box(
                    Modifier.offset(x = bubbleX(maxWidth, n, i, size), y = (maxHeight - size) * f)
                        .size(size).graphicsLayer { alpha = fade }.clip(CircleShape)
                        .background(if (wrong == w.emoji) KidCoral.copy(alpha = 0.5f) else colors[i % colors.size].copy(alpha = if (isPopped) 0f else 0.35f))
                        .border(3.dp, colors[i % colors.size].copy(alpha = if (isPopped) 0f else 0.8f), CircleShape)
                        .kidClick("Chạm bong bóng", enabled = popped == null) {
                            if (w.emoji == target.emoji) {
                                popped = w.emoji
                                score++
                                app.tts.speak("Yes! ${w.en}")
                                scope.launch {
                                    delay(900)
                                    if (score >= 5) { score = 0; app.awardSticker("bubbles")?.let(reward) }
                                    bubbles = round(); target = bubbles.random(); popped = null
                                }
                            } else {
                                wrong = w.emoji
                                app.tts.speak(target.en)
                                scope.launch { delay(700); wrong = null }
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    if (!isPopped) Text(Emoji.of(w.emoji), fontSize = 54.sp)
                    else Text(Emoji.of("2728"), fontSize = 54.sp)
                }
            }
        }
    }
}

// ======================= SPELLING =======================

/**
 * Spelling for ages 6-12: see the picture, hear the word, tap the letters in order. A wrong letter
 * shakes nothing and costs nothing; the next right letter is shown after two misses in a row.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun KidSpellGame(back: () -> Unit) {
    val app = LocalApp.current
    val reward = LocalReward.current
    val scope = rememberCoroutineScope()
    val all = gameWords()
    val maxLen = if (app.profile.age == AgeGroup.KID_6_8) 5 else 7
    val pool = remember(all) { all.filter { w -> w.en.length in 3..maxLen && w.en.all { it.isLetter() } }.ifEmpty { all } }
    val extra = if (app.profile.age == AgeGroup.KID_9_12) 2 else 0
    fun tiles(w: String): List<Pair<Int, Char>> =
        (w.lowercase().toList() + ('a'..'z').filter { it !in w.lowercase() }.shuffled().take(extra)).shuffled().mapIndexed { i, ch -> i to ch }
    var word by remember { mutableStateOf(pool.random()) }
    var letters by remember { mutableStateOf(tiles(word.en)) }
    val used = remember { mutableStateListOf<Int>() }
    var typed by remember { mutableStateOf("") }
    var misses by remember { mutableIntStateOf(0) }
    var score by remember { mutableIntStateOf(0) }
    val target = word.en.lowercase()
    val complete = typed == target
    LaunchedEffect(word) { delay(300); app.tts.speak(word.en) }

    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
        KidBar("Ghép chữ", back)
        Text("${Emoji.of("2B50")} $score / 5", style = MaterialTheme.typography.titleLarge)
        Text(Emoji.of(word.emoji), fontSize = 96.sp, modifier = Modifier.padding(top = 8.dp))
        HearButton(word.en, size = 64, isAnswer = true)
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            target.forEachIndexed { i, ch ->
                val shown = i < typed.length
                val hint = !shown && i == typed.length && misses >= 2
                Box(
                    Modifier.size(width = 42.dp, height = 54.dp).clip(RoundedCornerShape(10.dp))
                        .background(if (complete) Good.copy(alpha = 0.3f) else KidSun.copy(alpha = 0.18f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        if (shown) ch.toString() else if (hint) ch.toString() else "_", fontSize = 30.sp, fontWeight = FontWeight.Bold,
                        color = if (hint) MaterialTheme.colorScheme.outline else Color.Unspecified,
                    )
                }
            }
        }
        Spacer(Modifier.height(20.dp))
        if (!complete) FlowRow(
            horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(horizontal = 16.dp),
        ) {
            letters.forEach { (i, ch) ->
                val isUsed = i in used
                Box(
                    Modifier.size(58.dp).clip(RoundedCornerShape(14.dp))
                        .background(if (isUsed) Color.Transparent else KidTeal.copy(alpha = 0.35f))
                        .kidClick("Chọn chữ $ch", enabled = !isUsed) {
                            if (ch == target[typed.length]) {
                                used += i; typed += ch; misses = 0
                                if (typed == target) {
                                    app.tts.speak(word.en)
                                    score++
                                    scope.launch {
                                        delay(1300)
                                        if (score >= 5) { score = 0; app.awardSticker("spell")?.let(reward) }
                                        word = pool.random(); letters = tiles(word.en); used.clear(); typed = ""; misses = 0
                                    }
                                }
                            } else {
                                misses++
                                app.tts.speak(word.en, slow = true)
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) { if (!isUsed) Text(ch.toString(), fontSize = 30.sp, fontWeight = FontWeight.Bold) }
            }
        }
        else Text("Giỏi lắm! ${word.en}", style = MaterialTheme.typography.headlineMedium, color = Good)
    }
}

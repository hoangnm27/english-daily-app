package com.hoangnm27.englishdaily.ui.kids

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.material3.HorizontalDivider
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material3.Button
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import androidx.compose.ui.unit.sp
import com.hoangnm27.englishdaily.data.AgeGroup
import com.hoangnm27.englishdaily.data.Emoji
import com.hoangnm27.englishdaily.ui.components.LocalApp
import com.hoangnm27.englishdaily.ui.components.appOutlinedColors

/**
 * The one way a kids screen makes something tappable: a click with a role and a spoken action ([label], "Nghe từ cat"),
 * so a screen reader announces a button. Give [shape] where the box is not already clipped; the ripple then stays inside it.
 * [enabled] false is for a box that must not react (a card already open, an answer already picked).
 */
fun Modifier.kidClick(
    label: String,
    role: Role = Role.Button,
    enabled: Boolean = true,
    shape: Shape? = null,
    onClick: () -> Unit,
): Modifier = (if (shape != null) clip(shape) else this).clickable(enabled = enabled, role = role, onClickLabel = label, onClick = onClick)

/**
 * "Trước" and "Tiếp" in a bottom bar: put it under the scrolling content of a paged screen, never inside it, so the buttons
 * stay at the same place on every page. [i] is the item shown and [last] the index of the final one (a done card counts as
 * an item), so Trước is off at 0 and Tiếp is off at [last]. [middle] sits between the two (the story's listen button).
 * Ages 3-5 cannot read yet, so they get 72 dp arrow buttons; 6-8 get the arrow and the word; 9-12 get the words.
 */
@Composable
internal fun KidNavButtons(i: Int, last: Int, onPrev: () -> Unit, onNext: () -> Unit, modifier: Modifier = Modifier, middle: @Composable () -> Unit = {}) {
    val age = LocalApp.current.profile.age
    val canPrev = i > 0
    val canNext = i < last
    Column(modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background)) {
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    Row(
        horizontalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().padding(12.dp),
    ) {
        when (age) {
            AgeGroup.KID_3_5 -> {
                FilledIconButton(onClick = onPrev, enabled = canPrev, modifier = Modifier.size(72.dp)) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, "Trước", Modifier.size(36.dp))
                }
                middle()
                FilledIconButton(onClick = onNext, enabled = canNext, modifier = Modifier.size(72.dp)) {
                    Icon(Icons.AutoMirrored.Filled.ArrowForward, "Tiếp", Modifier.size(36.dp))
                }
            }
            AgeGroup.KID_6_8 -> {
                OutlinedButton(colors = appOutlinedColors(), enabled = canPrev, onClick = onPrev, modifier = Modifier.heightIn(min = 48.dp)) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, null, Modifier.size(20.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Trước", fontSize = 18.sp)
                }
                middle()
                Button(enabled = canNext, onClick = onNext, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text("Tiếp", fontSize = 18.sp)
                    Spacer(Modifier.width(6.dp))
                    Icon(Icons.AutoMirrored.Filled.ArrowForward, null, Modifier.size(20.dp))
                }
            }
            else -> {
                OutlinedButton(colors = appOutlinedColors(), enabled = canPrev, onClick = onPrev) { Text("Trước", fontSize = 18.sp) }
                middle()
                Button(enabled = canNext, onClick = onNext) { Text("Tiếp", fontSize = 18.sp) }
            }
        }
    }
    }
}

/**
 * The card after the last one of a topic or a phrase list: how much the child saw, how many stickers there are, and
 * two ways on. [noun] is "từ" or "câu".
 */
@Composable
internal fun KidDoneCard(count: Int, noun: String, stickers: Int, onAgain: () -> Unit, onList: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(Emoji.of("1F389"), fontSize = 96.sp)
        Text("Xong!", style = MaterialTheme.typography.headlineLarge, textAlign = TextAlign.Center)
        Text("Bé đã xem hết $count $noun", style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center)
        Text("${Emoji.of("2B50")} $stickers nhãn dán", style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
        Spacer(Modifier.size(6.dp))
        Button(onClick = onAgain, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) { Text("Làm lại", fontSize = 20.sp) }
        OutlinedButton(colors = appOutlinedColors(), onClick = onList, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) { Text("Về danh sách", fontSize = 20.sp) }
    }
}

/**
 * A wrong pick: three swings of 8 dp sideways over 300 ms and a short "reject" tick. [wrong] is true while the box shows the
 * wrong state, so the shake runs when it turns true. No sound (the only sound API in common code plays licensed assets).
 * [haptic] false is for ages 3-5, who get no negative cue. With reduce motion nothing moves and nothing ticks: the tint stays.
 */
@Composable
internal fun Modifier.shakeOnWrong(wrong: Boolean, haptic: Boolean = true): Modifier {
    val reduce by LocalApp.current.platform.reduceMotion.collectAsState()
    val feedback = LocalHapticFeedback.current
    val swing = remember { Animatable(0f) }
    LaunchedEffect(wrong) {
        if (!wrong || reduce) return@LaunchedEffect
        if (haptic) feedback.performHapticFeedback(HapticFeedbackType.Reject)
        try {
            for (to in SHAKE_STEPS) swing.animateTo(to, tween(SHAKE_STEP_MS, easing = LinearEasing))
        } finally {
            // A new pick or a closed screen cancels the swing mid-way: the box must not stay offset.
            withContext(NonCancellable) { swing.snapTo(0f) }
        }
    }
    return offset { IntOffset(swing.value.dp.roundToPx(), 0) }
}

/** Right, left, right, left, right, rest: six steps of 50 ms, three swings of 8 dp. */
internal val SHAKE_STEPS = listOf(8f, -8f, 8f, -8f, 8f, 0f)
internal const val SHAKE_STEP_MS = 50

package com.hoangnm27.englishdaily.ui.kids

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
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
 * "Trước" and "Tiếp" under a card. [i] is the item shown and [last] the index of the final one (a done card counts as
 * an item), so Trước is off at 0 and Tiếp is off at [last]. [middle] sits between the two (the story's listen button).
 * Ages 3-5 cannot read yet, so they get 72 dp arrow buttons; 6-8 get the arrow and the word; 9-12 get the words.
 */
@Composable
internal fun KidNavButtons(i: Int, last: Int, onPrev: () -> Unit, onNext: () -> Unit, modifier: Modifier = Modifier, middle: @Composable () -> Unit = {}) {
    val age = LocalApp.current.profile.age
    val canPrev = i > 0
    val canNext = i < last
    Row(
        horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically,
        modifier = modifier.padding(16.dp),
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

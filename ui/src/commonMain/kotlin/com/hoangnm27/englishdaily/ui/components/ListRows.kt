package com.hoangnm27.englishdaily.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import com.hoangnm27.englishdaily.data.isWeakScore
import com.hoangnm27.englishdaily.ui.theme.Good
import com.hoangnm27.englishdaily.ui.theme.Warn

/** The list screens that show a state per row. [scored] kinds show their best score as a badge. */
enum class ListKind(val scored: Boolean) {
    Grammar(true), Listening(true), Shadowing(true), Story(true), Roleplay(true),
    /** Always saves 100, so a badge would say nothing. */
    Email(false),
    /** Done means its role-play was finished; the role-play's score is not shown here. */
    Global(false),
}

/** A row is done once its lesson has a `LessonDone` row (the data has no pass mark); [score] is the badge, if any. */
data class RowState(val done: Boolean, val score: Int?) {
    /** Done, but the best score is under [WEAK_SCORE]: the lesson still counts as done, the row asks for a review. */
    val weak: Boolean get() = done && isWeakScore(score)
}

/** The label of a weak row ("Cần ôn") and what a screen reader says for it. */
const val WEAK_LABEL = "Cần ôn"

/** The state of the row whose lesson is [doneKey], from the best score per finished lesson id. */
fun rowState(kind: ListKind, doneKey: String, best: Map<String, Int>): RowState {
    val b = best[doneKey] ?: return RowState(false, null)
    return RowState(true, if (kind.scored) b else null)
}

/**
 * What a screen reader says for a row: "<tên>, <chi tiết>, đã xong, 85 phần trăm" or "<tên>, <chi tiết>, chưa học".
 * [details] are the other lines the row shows (Vietnamese title, level, unit, count), so the one sentence loses nothing.
 * A null [state] is a list whose progress has not loaded yet: the state is left out.
 */
fun rowDescription(name: String, state: RowState?, doneWord: String = "đã xong", details: List<String> = emptyList()): String {
    val head = (listOf(name) + details.filter { it.isNotBlank() }).joinToString(", ")
    return when {
        state == null -> head
        !state.done -> "$head, chưa học"
        state.weak -> "$head, cần ôn, ${state.score} phần trăm"
        state.score != null -> "$head, $doneWord, ${state.score} phần trăm"
        else -> "$head, $doneWord"
    }
}

/** How many of the rows (by the key their done state is looked up with) are done. */
fun doneCount(doneKeys: List<String>, best: Map<String, Int>): Int = doneKeys.count { it in best }

fun doneHeaderText(done: Int, total: Int): String = "$done / $total đã xong"

/** "6 / 20 đã xong" with a thin bar, for the rows the list shows. */
@Composable
fun ListProgressHeader(done: Int, total: Int, modifier: Modifier = Modifier) {
    if (total == 0) return
    Column(modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = doneHeaderText(done, total) }) {
        Text(doneHeaderText(done, total), style = MaterialTheme.typography.labelLarge)
        LinearProgressIndicator(
            progress = { done.toFloat() / total },
            modifier = Modifier.fillMaxWidth().padding(top = 6.dp).height(4.dp).clip(RoundedCornerShape(4.dp)),
        )
    }
}

/** A check in the "good" colour for a done row, a refresh icon in the warn colour for a weak one, an outline circle for one not started. 24 dp. */
@Composable
fun DoneMark(done: Boolean, modifier: Modifier = Modifier, weak: Boolean = false) {
    if (done && weak) Icon(Icons.Filled.Refresh, null, tint = Warn, modifier = modifier.size(24.dp))
    else if (done) Icon(Icons.Filled.CheckCircle, null, tint = Good, modifier = modifier.size(24.dp))
    else Icon(Icons.Filled.RadioButtonUnchecked, null, tint = MaterialTheme.colorScheme.outline, modifier = modifier.size(24.dp))
}

/** The score chip's text: "Điểm 85%". */
fun scoreChipText(score: Int): String = "Điểm $score%"

/** The best score of a scored row: "Điểm 85%" in the score colour. */
@Composable
fun ScoreBadge(score: Int, modifier: Modifier = Modifier) {
    Pill(scoreChipText(score), scoreColor(score), modifier)
}

/**
 * One tappable list row: the state mark, the content, and the score badge or [trailing] label. A screen reader gets one
 * sentence for the whole row ([rowDescription]). [state] null = not loaded yet.
 */
@Composable
fun StateRow(
    name: String,
    state: RowState?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    doneWord: String = "đã xong",
    details: List<String> = emptyList(),
    trailing: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    InfoCard(modifier = modifier, onClick = onClick) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = rowDescription(name, state, doneWord, details) },
        ) {
            // Until the progress has loaded no mark is drawn, but its space is kept so the rows do not shift.
            if (state != null) DoneMark(state.done, weak = state.weak) else Spacer(Modifier.size(24.dp))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f), content = content)
            val s = state?.score
            if (s != null) {
                Spacer(Modifier.width(8.dp))
                Column(horizontalAlignment = Alignment.End) {
                    if (state.weak) Text(WEAK_LABEL, style = MaterialTheme.typography.labelMedium, color = Warn, modifier = Modifier.padding(bottom = 2.dp))
                    ScoreBadge(s)
                }
            }
            else if (trailing != null && state?.done == true) { Spacer(Modifier.width(8.dp)); trailing() }
        }
    }
}

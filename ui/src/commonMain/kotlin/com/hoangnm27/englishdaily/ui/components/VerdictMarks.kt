package com.hoangnm27.englishdaily.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.hoangnm27.englishdaily.pron.PhoneVerdict
import com.hoangnm27.englishdaily.ui.theme.Bad
import com.hoangnm27.englishdaily.ui.theme.Good
import com.hoangnm27.englishdaily.ui.theme.Warn

/**
 * The second channel of a pronunciation verdict (v3.20.0, item 10): colour alone is lost on a grey screen and to a colour-blind
 * learner, so each verdict also has a mark. Good is a check, close is a dotted underline, needs work is a wavy one; a word the
 * lab does not score has none.
 */
enum class VerdictMark { Check, Dotted, Wavy, None }

/** The mark of a verdict; [known] false (a word missing from the dictionary) has none. */
fun verdictMark(v: PhoneVerdict, known: Boolean = true): VerdictMark = when {
    !known -> VerdictMark.None
    v == PhoneVerdict.GOOD -> VerdictMark.Check
    v == PhoneVerdict.WEAK -> VerdictMark.Dotted
    v == PhoneVerdict.BAD -> VerdictMark.Wavy
    else -> VerdictMark.None
}

/** Draws a dotted or wavy underline along the bottom edge of the box in [color]; other marks draw nothing here. */
fun Modifier.underlineMark(mark: VerdictMark, color: Color): Modifier =
    if (mark != VerdictMark.Dotted && mark != VerdictMark.Wavy) this
    else this.drawBehind {
        val stroke = 2.dp.toPx()
        val y = size.height - stroke
        if (mark == VerdictMark.Dotted) {
            drawLine(
                color, Offset(0f, y), Offset(size.width, y), strokeWidth = stroke, cap = StrokeCap.Round,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(0.1f, stroke * 2.2f)),
            )
        } else {
            val amp = 1.6.dp.toPx()
            val half = 3.dp.toPx()
            val p = Path().apply {
                moveTo(0f, y)
                var x = 0f
                var up = true
                while (x < size.width) {
                    val nx = minOf(x + half, size.width)
                    quadraticTo((x + nx) / 2, y + if (up) -amp * 2 else amp * 2, nx, y)
                    x = nx
                    up = !up
                }
            }
            drawPath(p, color, style = Stroke(width = stroke, cap = StrokeCap.Round))
        }
    }

/** A small sample of a mark for a legend: the check icon, or a short underline. */
@Composable
fun MarkSample(mark: VerdictMark, color: Color) {
    when (mark) {
        VerdictMark.Check -> Icon(Icons.Filled.Check, null, Modifier.size(16.dp), tint = color)
        VerdictMark.None -> Box(Modifier.size(16.dp))
        else -> Box(Modifier.width(24.dp).height(8.dp).underlineMark(mark, color))
    }
}

/** The legend of the marks: each verdict with its colour and its mark. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VerdictLegend(modifier: Modifier = Modifier) {
    val none = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f)
    FlowRow(modifier, horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        listOf(
            Triple(Good, VerdictMark.Check, "Tốt"), Triple(Warn, VerdictMark.Dotted, "Gần đúng"),
            Triple(Bad, VerdictMark.Wavy, "Cần sửa"), Triple(none, VerdictMark.None, "Không chấm"),
        ).forEach { (c, m, t) ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                MarkSample(m, c)
                Text(" $t", style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(start = 2.dp))
            }
        }
    }
}

/**
 * A line sample for the melody chart's legend: solid for the model voice, dashed for the learner. [dashed] draws the same
 * pattern the chart uses.
 */
@Composable
fun LineSample(color: Color, dashed: Boolean, modifier: Modifier = Modifier) {
    Canvas(modifier.width(28.dp).height(10.dp)) {
        val y = size.height / 2
        drawLine(
            color, Offset(0f, y), Offset(size.width, y), strokeWidth = 3.dp.toPx(), cap = StrokeCap.Butt,
            pathEffect = if (dashed) PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx())) else null,
        )
    }
}

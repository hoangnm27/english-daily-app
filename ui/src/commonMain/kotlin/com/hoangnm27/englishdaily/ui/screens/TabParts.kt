package com.hoangnm27.englishdaily.ui.screens

import com.hoangnm27.englishdaily.ui.fmtDecimal
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hoangnm27.englishdaily.ui.components.InfoCard

@Composable
fun StatTile(icon: ImageVector, color: Color, value: String, label: String, modifier: Modifier) {
    InfoCard(modifier) {
        Icon(icon, null, tint = color)
        Text(value, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
    }
}

/**
 * A line chart with three gridlines labelled on the Y axis (low, middle, high, rounded to [digits] decimals), the
 * first and last day on the X axis ("dd/MM"), and the last point's value written next to it. With [invert] the low
 * values are at the top (for a time, where less is better). A screen reader gets [summary] as one node.
 */
@Composable
fun LineChart(data: ChartData, color: Color, summary: String, invert: Boolean = false, digits: Int = 0) {
    val values = data.values
    val axis = chartAxis(values, digits)
    val measurer = rememberTextMeasurer()
    val label = MaterialTheme.typography.labelSmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
    val lastLabel = MaterialTheme.typography.labelMedium.copy(color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold)
    val grid = MaterialTheme.colorScheme.outlineVariant
    val texts = listOf(axis.lo, axis.mid, axis.hi).map { fmtDecimal(it, digits) }
    val first = dayMonthPadded(data.firstDay)
    val last = dayMonthPadded(data.lastDay)
    val lastValue = fmtDecimal(values.last().toDouble(), digits)
    val textHeightDp = with(LocalDensity.current) { measurer.measure("0", label).size.height.toDp() }
    Canvas(
        Modifier.fillMaxWidth().height(140.dp + textHeightDp * 2 + 14.dp)
            .semantics { contentDescription = summary },
    ) {
        if (values.size < 2) return@Canvas
        val labelH = measurer.measure("0", label).size.height.toFloat()
        val gutter = texts.maxOf { measurer.measure(it, label).size.width } + 8.dp.toPx()
        val top = labelH + 6.dp.toPx()
        val plotH = 140.dp.toPx()
        val left = gutter
        val right = size.width - 6.dp.toPx()
        val stepX = (right - left) / (values.size - 1)
        fun frac(v: Double) = ((v - axis.lo) / (axis.hi - axis.lo)).toFloat()
        fun y(v: Double): Float = top + (if (invert) frac(v) else 1f - frac(v)) * plotH
        fun x(i: Int) = left + i * stepX

        listOf(axis.lo, axis.mid, axis.hi).forEachIndexed { i, v ->
            val gy = y(v)
            drawLine(grid, Offset(left, gy), Offset(right, gy), 1.dp.toPx())
            val m = measurer.measure(texts[i], label)
            drawText(m, topLeft = Offset(gutter - 6.dp.toPx() - m.size.width, gy - m.size.height / 2f))
        }
        val path = Path()
        values.forEachIndexed { i, v -> if (i == 0) path.moveTo(x(i), y(v.toDouble())) else path.lineTo(x(i), y(v.toDouble())) }
        drawPath(path, color, style = Stroke(width = 2.dp.toPx()))
        values.forEachIndexed { i, v -> drawCircle(color, if (i == values.lastIndex) 5.dp.toPx() else 3.dp.toPx(), Offset(x(i), y(v.toDouble()))) }

        val lastY = y(values.last().toDouble())
        val ml = measurer.measure(lastValue, lastLabel)
        val lx = (right - ml.size.width).coerceAtLeast(left)
        val ly = if (lastY - ml.size.height - 6.dp.toPx() >= 0f) lastY - ml.size.height - 6.dp.toPx() else lastY + 6.dp.toPx()
        drawText(ml, topLeft = Offset(lx, ly))

        val mf = measurer.measure(first, label)
        val mx = measurer.measure(last, label)
        val by = top + plotH + 4.dp.toPx()
        drawText(mf, topLeft = Offset(left, by))
        drawText(mx, topLeft = Offset(right - mx.size.width, by))
    }
}

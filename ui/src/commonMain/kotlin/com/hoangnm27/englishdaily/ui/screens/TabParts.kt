package com.hoangnm27.englishdaily.ui.screens

import com.hoangnm27.englishdaily.ui.fmtDecimal
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.text.font.FontWeight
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
        Text(fmtDecimal(values.first(), 0), style = MaterialTheme.typography.labelSmall)
        Text("max " + fmtDecimal(max, 1), style = MaterialTheme.typography.labelSmall)
        Text(fmtDecimal(values.last(), 1), style = MaterialTheme.typography.labelSmall)
    }
}

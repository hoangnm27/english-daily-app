package com.hoangnm27.englishdaily.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.hoangnm27.englishdaily.ui.components.InfoCard

/**
 * A grammar explanation as blocks (item 20): "Quy tắc" (the first paragraph), "Cấu trúc" (the `a | b` lines as a table),
 * "Cách dùng" (one card per later paragraph) and "Lỗi hay gặp" (collapsed). English runs are bold.
 */
@Composable
fun ExplanationView(text: String) {
    val blocks = remember(text) { explanationBlocks(text) }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        var usageTitled = false
        blocks.forEach { b ->
            when (b) {
                is ExplanationBlock.Rule -> {
                    Label("Quy tắc")
                    InfoCard { Text(boldEnglish(b.text), style = MaterialTheme.typography.bodyLarge) }
                }
                is ExplanationBlock.Structure -> {
                    Label("Cấu trúc")
                    Surface(color = MaterialTheme.colorScheme.surfaceContainerHigh, shape = MaterialTheme.shapes.large, modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                            b.rows.forEachIndexed { i, (left, right) ->
                                if (i > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                Row(Modifier.padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    Text(left, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                                    Text(right, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
                is ExplanationBlock.Usage -> {
                    if (!usageTitled) { Label("Cách dùng"); usageTitled = true }
                    InfoCard { Text(boldEnglish(b.text), style = MaterialTheme.typography.bodyLarge) }
                }
                is ExplanationBlock.Mistakes -> Mistakes(b.text)
            }
        }
    }
}

@Composable
private fun Label(text: String) {
    Text(text, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 4.dp))
}

/** "Lỗi hay gặp", closed until the learner opens it: it is the part of the text a beginner reads last. */
@Composable
private fun Mistakes(text: String) {
    var open by rememberSaveable(text) { mutableStateOf(false) }
    val body = text.removePrefix("Lỗi hay gặp").trimStart(':', ' ', '\n')
    InfoCard {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(role = Role.Button, onClickLabel = if (open) "Thu gọn" else "Mở") { open = !open },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Lỗi hay gặp", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            Icon(if (open) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore, null)
        }
        if (open) Text(boldEnglish(body), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(top = 4.dp))
    }
}

package com.hoangnm27.englishdaily.ui.screens

import com.hoangnm27.englishdaily.ui.theme.levelColor
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.sp
import com.hoangnm27.englishdaily.data.Persona
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.hoangnm27.englishdaily.ui.components.InfoCard
import com.hoangnm27.englishdaily.ui.components.LocalApp
import com.hoangnm27.englishdaily.ui.components.Pill
import com.hoangnm27.englishdaily.ui.components.Screen
import com.hoangnm27.englishdaily.ui.components.SpeakButton
import com.hoangnm27.englishdaily.ui.theme.RetroTeal
import com.hoangnm27.englishdaily.ui.components.appOutlinedColors

/** A 48 dp circle with the first letter of the name, and the flag of the country as a small badge (decoration: the row says the country). */
@Composable
private fun PersonaAvatar(p: Persona) {
    Box(Modifier.size(48.dp)) {
        Box(
            Modifier.size(48.dp).clip(CircleShape).background(MaterialTheme.colorScheme.secondaryContainer),
            contentAlignment = Alignment.Center,
        ) { Text(p.nameEn.take(1).uppercase(), style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSecondaryContainer) }
        val flag = personaFlag(p.id)
        if (flag.isNotEmpty()) Box(
            Modifier.align(Alignment.BottomEnd).size(22.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surface).clearAndSetSemantics { },
            contentAlignment = Alignment.Center,
        ) { Text(flag, fontSize = 13.sp) }
    }
}

/** People the learner works with, by country: how they tend to speak, their expressions, role-plays, AI chat. */
@Composable
fun PersonaListScreen(back: () -> Unit, go: (String) -> Unit) {
    val app = LocalApp.current
    val done by app.progress.lessons.collectAsState(initial = emptyList())
    val ids = done.map { it.id }.toSet()
    Screen("Đồng nghiệp các nước", back) { pad ->
        LazyColumn(
            Modifier.fillMaxSize().padding(pad),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                Text(
                    "Mỗi nước nói tiếng Anh một kiểu. Làm quen trước với cách nói, từ hay dùng và văn hoá làm việc của từng người, " +
                        "rồi luyện role-play với giọng nước đó.",
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            items(app.content.personas, key = { it.id }) { p ->
                val n = p.roleplayIds.count { it in ids }
                // One line for a screen reader: "<tên>, <nước>, <n> trên <m> bài" (the flag and the count add nothing to it).
                InfoCard(
                    Modifier.semantics(mergeDescendants = true) { contentDescription = personaRowText(p, n, p.roleplayIds.size) },
                    onClick = { go("persona/${p.id}") },
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        PersonaAvatar(p)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { Pill(p.countryVi, RetroTeal); Pill(p.level, levelColor(p.level)) }
                            Text(p.nameEn, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 4.dp))
                            Text(p.roleEn, style = MaterialTheme.typography.bodySmall)
                        }
                        Text("$n/${p.roleplayIds.size} bài", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
    }
}

@Composable
fun PersonaScreen(id: String, back: () -> Unit, go: (String) -> Unit) {
    val app = LocalApp.current
    val p = app.content.personas.first { it.id == id }
    val roleplays = app.content.speaking.roleplays.filter { it.id in p.roleplayIds }
    Screen("${p.nameEn} - ${p.countryVi}", back) { pad ->
        LazyColumn(
            Modifier.fillMaxSize().padding(pad),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                InfoCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        PersonaAvatar(p)
                        Spacer(Modifier.width(12.dp))
                        Text(p.roleEn, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                    }
                    Text(p.aboutVi, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 8.dp))
                }
            }
            item { Text("Cách nói thường gặp", style = MaterialTheme.typography.titleMedium) }
            items(p.traitsVi) { t -> Text("- $t", style = MaterialTheme.typography.bodyMedium) }
            item { Text("Câu hay gặp và nghĩa thật", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 8.dp)) }
            items(p.phrases) { ph ->
                InfoCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(ph.en, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                        SpeakButton { app.tts.speak(ph.en, voiceTag = p.voice) }
                    }
                    Text(ph.vi, style = MaterialTheme.typography.bodySmall)
                }
            }
            item { Text("Luyện với ${p.nameEn}", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 8.dp)) }
            items(roleplays, key = { it.id }) { r ->
                OutlinedButton(colors = appOutlinedColors(), onClick = { go("roleplay/${r.id}") }, modifier = Modifier.fillMaxWidth()) { Text("${r.level} - ${r.situationVi}") }
            }
            item {
                if (LocalApp.current.platform.features.tutor) Button(onClick = { go("tutor?persona=${p.id}") }, modifier = Modifier.fillMaxWidth()) { Text("Trò chuyện tự do với ${p.nameEn} (AI)") }
                Text(
                    "Giọng đọc dùng giọng ${p.voice} có sẵn trên máy, gần nhất với ${p.countryVi}. Máy không có giọng riêng của mọi nước.",
                    style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 6.dp),
                )
            }
        }
    }
}

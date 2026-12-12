package com.hoangnm27.englishdaily.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.hoangnm27.englishdaily.data.Pillar
import com.hoangnm27.englishdaily.ui.components.InfoCard
import com.hoangnm27.englishdaily.ui.components.LocalApp
import com.hoangnm27.englishdaily.ui.components.Pill
import com.hoangnm27.englishdaily.ui.components.TrackPicker
import com.hoangnm27.englishdaily.ui.theme.pillarColor
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OnboardingScreen(onDone: () -> Unit) {
    val app = LocalApp.current
    val scope = rememberCoroutineScope()
    var page by remember { mutableIntStateOf(0) }
    var name by remember { mutableStateOf("") }
    var goal by remember { mutableIntStateOf(30) }
    var accent by remember { mutableStateOf("UK") }
    var hour by remember { mutableIntStateOf(20) }
    var tracks by remember { mutableStateOf(emptySet<String>()) }
    val perms = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        scope.launch {
            app.prefs.update { it.copy(onboarded = true, name = name.trim(), goalMinutes = goal, accent = accent, reminderHour = hour, reminderMinute = 0, tracks = tracks) }
            onDone()
        }
    }

    Column(
        Modifier.fillMaxSize().safeDrawingPadding().padding(20.dp).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        when (page) {
            0 -> {
                Text("BiKid's English", style = MaterialTheme.typography.headlineMedium)
                Text("Lấy lại gốc rễ tiếng Anh từ đầu, mỗi ngày 30 phút, tập trung vào giao tiếp.", style = MaterialTheme.typography.bodyLarge)
                InfoCard {
                    Text("Lộ trình 5 bước", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    listOf(
                        Pillar.PRONUNCIATION to "IPA 44 âm (Rachel's English / English with Lucy), rồi ngữ điệu bằng shadowing (English Singsing). Thu âm giọng mình, so với băng.",
                        Pillar.GRAMMAR to "Theo lộ trình Essential Grammar in Use - chỉ Elementary là đủ.",
                        Pillar.VOCAB to "Chủ đề như English Vocabulary in Use Elementary, ôn sau 3 ngày, 1 tuần, 2 tuần, 3 tuần, 1 tháng.",
                        Pillar.LISTENING to "Chép chính tả 5 bước như Tactics for Listening Basic.",
                        Pillar.SPEAKING to "Phản xạ kiểu Effortless English (A.J. Hoge): mini story hỏi - đáp, role-play, AI tutor offline.",
                    ).forEachIndexed { i, (p, t) ->
                        Row(Modifier.padding(vertical = 4.dp)) {
                            Pill("${i + 1}. ${p.vi}", pillarColor(p))
                        }
                        Text(t, style = MaterialTheme.typography.bodyMedium)
                    }
                }
                Button(onClick = { page = 1 }, modifier = Modifier.fillMaxWidth()) { Text("Bắt đầu") }
            }
            1 -> {
                Text("Làm quen chút nhé", style = MaterialTheme.typography.headlineMedium)
                OutlinedTextField(name, { name = it }, label = { Text("Tên của bạn") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Text("Mỗi ngày học bao nhiêu phút?", fontWeight = FontWeight.SemiBold)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(15, 30, 45, 60).forEach { m -> FilterChip(goal == m, { goal = m }, label = { Text("$m phút") }) }
                }
                Text("Muốn học giọng nào?", fontWeight = FontWeight.SemiBold)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(accent == "UK", { accent = "UK" }, label = { Text("Anh (English with Lucy)") })
                    FilterChip(accent == "US", { accent = "US" }, label = { Text("Mỹ (Rachel's English)") })
                }
                Text("Nhắc học lúc mấy giờ?", fontWeight = FontWeight.SemiBold)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(7, 12, 20, 22).forEach { h -> FilterChip(hour == h, { hour = h }, label = { Text("%02d:00".format(h)) }) }
                }
                Button(onClick = { page = 2 }, modifier = Modifier.fillMaxWidth()) { Text("Tiếp") }
            }
            2 -> {
                Text("Bạn dùng tiếng Anh cho việc gì?", style = MaterialTheme.typography.headlineMedium)
                TrackPicker(tracks) { tracks = it }
                Text("Đổi lại lúc nào cũng được trong Cài đặt.", style = MaterialTheme.typography.bodySmall)
                Button(onClick = { page = 3 }, modifier = Modifier.fillMaxWidth()) { Text("Tiếp") }
                TextButton(onClick = { page = 1 }) { Text("Quay lại") }
            }
            else -> {
                Text("Kiểm tra trình độ", style = MaterialTheme.typography.headlineMedium)
                Text(
                    "Khoảng 10 phút: ngữ pháp, từ vựng, nghe và nói. App dùng kết quả để chọn bài phù hợp và đo tiến bộ mỗi tuần.\n\n" +
                        "App cần quyền micro (luyện nói) và thông báo (nhắc học). Giọng nói được nhận diện trên máy khi máy có gói tiếng Anh offline; nếu chưa có, máy dùng dịch vụ nhận giọng online của Google.",
                    style = MaterialTheme.typography.bodyLarge,
                )
                Button(onClick = {
                    val list = mutableListOf(Manifest.permission.RECORD_AUDIO)
                    if (Build.VERSION.SDK_INT >= 33) list += Manifest.permission.POST_NOTIFICATIONS
                    perms.launch(list.toTypedArray())
                }, modifier = Modifier.fillMaxWidth()) { Text("Cho phép và làm bài kiểm tra") }
                TextButton(onClick = { page = 2 }) { Text("Quay lại") }
            }
        }
    }
}

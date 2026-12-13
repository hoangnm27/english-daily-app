package com.hoangnm27.englishdaily.ui.screens

import com.hoangnm27.englishdaily.ui.components.appFilterChipColors
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.hoangnm27.englishdaily.data.Pillar
import com.hoangnm27.englishdaily.ui.PlatformBackHandler
import com.hoangnm27.englishdaily.ui.centeredColumn
import com.hoangnm27.englishdaily.ui.components.LocalApp
import com.hoangnm27.englishdaily.ui.components.TOUCH_TARGET
import com.hoangnm27.englishdaily.ui.components.TrackPicker
import com.hoangnm27.englishdaily.ui.platform.Features
import com.hoangnm27.englishdaily.ui.theme.pillarColor
import kotlinx.coroutines.launch

private class IntroSlide(val pillar: Pillar, val icon: ImageVector, val title: String, val text: String)

private val introSlides = listOf(
    IntroSlide(Pillar.SPEAKING, Icons.Filled.RecordVoiceOver, "Nói được", "Trả lời ngay bằng tiếng Anh, không dịch trong đầu."),
    IntroSlide(Pillar.LISTENING, Icons.Filled.Headphones, "Nghe hiểu", "Chép lại câu thật từng bước cho tai quen tốc độ."),
    IntroSlide(Pillar.VOCAB, Icons.Filled.Psychology, "Nhớ lâu", "Từ mới quay lại đúng lúc sắp quên."),
)

/** The learning tracks chosen so far, as a list for the saved instance state. */
private val tracksSaver = listSaver<Set<String>, String>(save = { it.toList() }, restore = { it.toSet() })

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OnboardingScreen(onDone: () -> Unit) {
    val app = LocalApp.current
    val scope = rememberCoroutineScope()
    val features = app.platform.features
    val steps = remember(features) { onboardingSteps(features) }
    // Saved, so Android process death (or "Don't keep activities") does not send the learner back to an empty form.
    var page by rememberSaveable { mutableIntStateOf(0) }
    var name by rememberSaveable { mutableStateOf("") }
    var goal by rememberSaveable { mutableIntStateOf(30) }
    var accent by rememberSaveable { mutableStateOf("UK") }
    var hour by rememberSaveable { mutableIntStateOf(20) }
    var tracks by rememberSaveable(stateSaver = tracksSaver) { mutableStateOf(emptySet<String>()) }
    val pager = rememberPagerState { introSlides.size }
    val slide = pager.currentPage
    PlatformBackHandler(enabled = page > 0) { page-- }

    // A second tap on "Làm bài kiểm tra" while the first is saving would run the save, and the navigation, twice.
    var finishing by remember { mutableStateOf(false) }
    fun finish() {
        if (finishing) return
        finishing = true
        scope.launch {
            // Where turning the reminder on needs a prompt, it stays off until the learner says yes on the card (item 3).
            val needsPrompt = app.platform.notificationsNeedPrompt
            app.prefs.update {
                it.copy(
                    onboarded = true, name = name.trim(), goalMinutes = goal, accent = accent, reminderHour = hour, reminderMinute = 0,
                    tracks = tracks, reminderOn = if (needsPrompt) false else it.reminderOn,
                )
            }
            onDone()
        }
    }

    Column(Modifier.fillMaxSize().safeDrawingPadding().centeredColumn(com.hoangnm27.englishdaily.ui.ReadingMax)) {
        Box(Modifier.weight(1f).fillMaxWidth()) {
            when (steps[page]) {
                OnboardingStep.Intro -> Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("BiKid's English", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 20.dp))
                    HorizontalPager(pager, Modifier.weight(1f).fillMaxWidth()) { i -> SlideView(introSlides[i]) }
                    SlideDots(slide, introSlides.size)
                }
                else -> Column(
                    Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    when (steps[page]) {
                        OnboardingStep.About -> {
                            Text("Làm quen chút nhé", style = MaterialTheme.typography.headlineMedium)
                            OutlinedTextField(name, { name = it }, label = { Text("Tên của bạn") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                            Text("Mỗi ngày học bao nhiêu phút?", fontWeight = FontWeight.SemiBold)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(15, 30, 45, 60).forEach { m -> FilterChip(goal == m, { goal = m }, label = { Text("$m phút") }, colors = appFilterChipColors(), modifier = Modifier.heightIn(min = TOUCH_TARGET)) }
                            }
                            Text("Muốn học giọng nào?", fontWeight = FontWeight.SemiBold)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(accent == "UK", { accent = "UK" }, label = { Text("Anh (English with Lucy)") }, colors = appFilterChipColors(), modifier = Modifier.heightIn(min = TOUCH_TARGET))
                                FilterChip(accent == "US", { accent = "US" }, label = { Text("Mỹ (Rachel's English)") }, colors = appFilterChipColors(), modifier = Modifier.heightIn(min = TOUCH_TARGET))
                            }
                            if (asksReminderHour(features)) {
                                Text("Nhắc học lúc mấy giờ?", fontWeight = FontWeight.SemiBold)
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf(7, 12, 20, 22).forEach { h -> FilterChip(hour == h, { hour = h }, label = { Text("${h.toString().padStart(2, '0')}:00") }, colors = appFilterChipColors(), modifier = Modifier.heightIn(min = TOUCH_TARGET)) }
                                }
                            }
                        }
                        OnboardingStep.Tracks -> {
                            Text("Bạn dùng tiếng Anh cho việc gì?", style = MaterialTheme.typography.headlineMedium)
                            TrackPicker(tracks) { tracks = it }
                            Text("Đổi lại lúc nào cũng được trong Cài đặt.", style = MaterialTheme.typography.bodySmall)
                        }
                        else -> {
                            Text("Kiểm tra trình độ", style = MaterialTheme.typography.headlineMedium)
                            Text(placementIntro(features), style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                }
            }
        }
        OnboardingBar(
            page = page, total = steps.size,
            left = when {
                page > 0 -> "Quay lại" to { page-- }
                slide < introSlides.size - 1 -> "Bỏ qua" to { page = 1 }
                else -> null
            },
            primary = when {
                page == 0 && slide < introSlides.size - 1 -> "Tiếp"
                page == 0 -> "Bắt đầu"
                page == steps.lastIndex -> "Làm bài kiểm tra"
                else -> "Tiếp"
            },
            onPrimary = {
                when {
                    page == 0 && slide < introSlides.size - 1 -> scope.launch { pager.animateScrollToPage(slide + 1) }
                    page == steps.lastIndex -> finish()
                    else -> page++
                }
            },
        )
    }
}

/** One intro slide: a pillar-coloured circle with an icon, a title and one sentence. */
@Composable
private fun SlideView(s: IntroSlide) {
    val color = pillarColor(s.pillar)
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 28.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
    ) {
        Box(Modifier.size(96.dp).clip(CircleShape).background(color.copy(alpha = 0.16f)), contentAlignment = Alignment.Center) {
            Icon(s.icon, null, Modifier.size(48.dp), tint = color)
        }
        Spacer(Modifier.size(24.dp))
        Text(s.title, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
        Spacer(Modifier.size(8.dp))
        Text(s.text, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center)
    }
}

@Composable
private fun SlideDots(current: Int, count: Int) {
    Row(
        Modifier.padding(bottom = 8.dp).semantics(mergeDescendants = true) { contentDescription = "Màn ${current + 1} trên $count" },
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        repeat(count) { i -> Dot(i == current, 6) }
    }
}

@Composable
private fun Dot(on: Boolean, sizeDp: Int) {
    Box(Modifier.size(sizeDp.dp).clip(CircleShape).background(if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant))
}

/** The docked bar: Back (or Skip) on the left, the step dots in the middle (not on the intro), the one filled button on the right. */
@Composable
private fun OnboardingBar(page: Int, total: Int, left: Pair<String, () -> Unit>?, primary: String, onPrimary: () -> Unit) {
    Surface(color = MaterialTheme.colorScheme.surface) {
        Column {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Row(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    if (left != null) TextButton(onClick = left.second) { Text(left.first) }
                }
                // On the intro the slide dots above the pager are the only dots; the step dots start with the first step.
                if (page > 0) Row(
                    Modifier.padding(horizontal = 8.dp).semantics(mergeDescendants = true) { contentDescription = stepSemantics(page, total) },
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    repeat(total) { i -> Dot(i == page, 8) }
                }
                Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
                    Button(onClick = onPrimary, modifier = Modifier.heightIn(min = 52.dp)) { Text(primary) }
                }
            }
        }
    }
}

/** The text before the placement test: what it is, and when the app asks for the microphone. */
fun placementIntro(f: Features): String {
    val what = "Khoảng 10 phút: ngữ pháp, từ vựng, nghe và nói. App dùng kết quả để chọn bài phù hợp và đo tiến bộ mỗi tuần."
    val perms = when {
        f.speech -> "App sẽ xin quyền micro ở câu nói đầu tiên, khi bạn bấm nút micro."
        else -> "Bản này chưa nhận giọng nói: ở phần nói, bạn gõ câu trả lời."
    }
    val speech = if (f.offlineModelDownload)
        " Giọng nói được nhận diện trên máy khi máy có gói tiếng Anh offline; nếu chưa có, máy dùng dịch vụ nhận giọng online của Google."
    else ""
    return "$what\n\n$perms$speech"
}

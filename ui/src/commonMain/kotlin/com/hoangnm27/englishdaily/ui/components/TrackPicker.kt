package com.hoangnm27.englishdaily.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import com.hoangnm27.englishdaily.data.Emoji
import com.hoangnm27.englishdaily.data.Tracks

/**
 * Choose the fields the learner uses English for (ADR 0009). An empty set is a valid answer: daily-life
 * English only. Picking a job clears "daily life only", and clearing every job selects it again.
 * A null [selected] (never chosen) shows nothing selected.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TrackPicker(selected: Set<String>?, onChange: (Set<String>) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            "Bài giao tiếp đời sống, du lịch luôn có sẵn. Chọn thêm nghề của bạn để có từ vựng, bài nghe và role-play theo ngành. Chọn được nhiều nghề.",
            style = MaterialTheme.typography.bodySmall,
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected?.isEmpty() == true, { onChange(emptySet()) }, label = { Text("${Emoji.of("1F3E1")} Chỉ giao tiếp đời sống") }, colors = appFilterChipColors())
            Tracks.jobs.forEach { t ->
                val cur = selected.orEmpty()
                val on = t.id in cur
                FilterChip(on, { onChange(if (on) cur - t.id else cur + t.id) }, label = { Text("${Emoji.of(t.icon)} ${t.labelVi}") }, colors = appFilterChipColors())
            }
        }
    }
}

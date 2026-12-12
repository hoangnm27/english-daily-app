package com.hoangnm27.englishdaily.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

/**
 * A skeleton only when loading is slow enough to be seen: for the first [slowAfterMs] milliseconds it draws a plain
 * empty box, then [skeleton]. The skeleton is one "Đang tải" node for a screen reader.
 */
@Composable
fun DelayedSkeleton(
    slowAfterMs: Long = 200,
    modifier: Modifier = Modifier.fillMaxSize(),
    skeleton: @Composable () -> Unit,
) {
    var slow by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { delay(slowAfterMs); slow = true }
    if (slow) Box(modifier.clearAndSetSemantics { contentDescription = "Đang tải" }) { skeleton() }
    else Box(modifier)
}

/** A button under an empty state's text. */
data class HostAction(val label: String, val onClick: () -> Unit)

/** What a [StateHost] shows. Nothing in the app produces an error state, so there is none. */
sealed interface HostState {
    data object Loading : HostState
    data class Empty(val icon: ImageVector?, val text: String, val action: HostAction? = null) : HostState
    data object Ready : HostState
}

/**
 * One place for "still loading", "nothing here" and "here it is". Content only, with no scaffold of its own, so it
 * fits inside a [LessonScaffold] and inside a plain [Screen]. Loading draws grey blocks after a short delay; Empty
 * draws the icon, the text and an optional text button, centred.
 */
@Composable
fun StateHost(state: HostState, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    when (state) {
        HostState.Loading -> DelayedSkeleton(modifier = modifier.fillMaxWidth()) { BlockSkeleton() }
        is HostState.Empty -> Column(
            modifier.fillMaxWidth().padding(vertical = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (state.icon != null) Icon(state.icon, null, Modifier.size(40.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(state.text, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center)
            if (state.action != null) TextButton(onClick = state.action.onClick) { Text(state.action.label) }
        }
        HostState.Ready -> content()
    }
}

/** Three grey bars where a screen's content will be. */
@Composable
private fun BlockSkeleton() {
    val c = MaterialTheme.colorScheme.surfaceVariant
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(Modifier.fillMaxWidth(0.6f).height(28.dp).clip(RoundedCornerShape(8.dp)).background(c))
        Box(Modifier.fillMaxWidth().height(96.dp).clip(RoundedCornerShape(16.dp)).background(c))
        Box(Modifier.fillMaxWidth().height(64.dp).clip(RoundedCornerShape(12.dp)).background(c))
    }
}

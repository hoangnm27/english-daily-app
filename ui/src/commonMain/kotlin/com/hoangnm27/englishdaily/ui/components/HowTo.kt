package com.hoangnm27.englishdaily.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** What a "Cách học" card shows. [Hidden] is the frame before the stored value has loaded: nothing is drawn. */
enum class HowToState { Hidden, Expanded, Collapsed }

/**
 * The state of the card [key] at the moment the screen opens: nothing until [loaded], then expanded when the key is
 * not in [seen] yet and collapsed when it is.
 */
fun howToState(loaded: Boolean, seen: Set<String>, key: String): HowToState = when {
    !loaded -> HowToState.Hidden
    key in seen -> HowToState.Collapsed
    else -> HowToState.Expanded
}

/**
 * The "how this works" card of a list screen. The first visit shows it open. The key is stored when the screen leaves
 * composition (through the app scope, which outlives the screen), so the card never collapses under the reader; if the
 * process dies before that, it shows open once more. Later visits show a "Cách học" row that opens it again.
 */
@Composable
fun HowToCard(key: String, title: String, body: @Composable ColumnScope.() -> Unit) {
    val app = LocalApp.current
    val initial by produceState(HowToState.Hidden, key) { value = howToState(true, app.prefs.howToSeen.first(), key) }
    DisposableEffect(key) {
        onDispose { app.scope.launch { app.prefs.markHowToSeen(key) } }
    }
    if (initial == HowToState.Hidden) return
    var open by remember(key, initial) { mutableStateOf(initial == HowToState.Expanded) }
    InfoCard {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                .semantics { stateDescription = if (open) "đang mở" else "đang đóng" }
                .clickable(role = Role.Button) { open = !open },
        ) {
            Icon(Icons.Filled.Info, null, tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(12.dp))
            Text(
                if (open) title else "Cách học",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.weight(1f),
            )
            Icon(if (open) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore, null)
        }
        if (open) Column(Modifier.padding(top = 4.dp)) { body() }
    }
}

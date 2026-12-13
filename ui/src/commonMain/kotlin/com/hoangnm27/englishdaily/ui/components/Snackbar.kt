package com.hoangnm27.englishdaily.ui.components

import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * The app-wide snackbar (v3.20.0 plan, item 7). One state lives in AppNav; screens post through [LocalSnackbar]. Every
 * message is Short: with an action Material would make it Indefinite, and a message that never goes away covers the
 * screen. The message in view is replaced by the next one, and dismissed when the route changes.
 */
@Stable
class SnackbarPoster(val state: SnackbarHostState, private val scope: CoroutineScope?) {
    /**
     * Shows [text]. [onAction] runs when the learner taps [actionLabel]; [onClosed] runs when the message ends in any other
     * way (timeout, replaced by another, dismissed on navigation), so a deferred write can be committed there.
     */
    operator fun invoke(text: String, actionLabel: String? = null, onAction: () -> Unit = {}, onClosed: () -> Unit = {}) {
        val s = scope ?: return onClosed()
        s.launch {
            state.currentSnackbarData?.dismiss()
            val r = state.showSnackbar(message = text, actionLabel = actionLabel, withDismissAction = false, duration = SnackbarDuration.Short)
            if (r == SnackbarResult.ActionPerformed) onAction() else onClosed()
        }
    }

    /** Dismisses the message in view; its [onClosed] runs. */
    fun dismiss() { state.currentSnackbarData?.dismiss() }

    companion object {
        /** No host (tests, Kids): nothing is shown and a deferred write is committed at once. */
        val None = SnackbarPoster(SnackbarHostState(), null)
    }
}

val LocalSnackbar = staticCompositionLocalOf { SnackbarPoster.None }

/** The id of the back-stack entry whose screen is composing; null outside a navigation graph. */
val LocalEntryId = staticCompositionLocalOf<String?> { null }

/** The id of the entry on top of the back stack; null outside a navigation graph. */
val LocalTopEntryId = staticCompositionLocalOf<String?> { null }

/**
 * Whether the host of entry [entryId] draws the message. During a slide two entries are composed at once and both own a
 * host of the same state; only the top one draws, so the message never shows twice (R2-6). Outside a graph (either id
 * null) the host always draws.
 */
fun isTopEntry(entryId: String?, topId: String?): Boolean = entryId == null || topId == null || entryId == topId

/** The snackbar host of a screen: put it in a Scaffold's `snackbarHost` slot, which lifts it above the bottom bar. */
@Composable
fun AppSnackbarHost(modifier: Modifier = Modifier) {
    if (isTopEntry(LocalEntryId.current, LocalTopEntryId.current)) SnackbarHost(LocalSnackbar.current.state, modifier)
}

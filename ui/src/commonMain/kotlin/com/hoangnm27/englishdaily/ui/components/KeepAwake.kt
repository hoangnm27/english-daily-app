package com.hoangnm27.englishdaily.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest

/** Runs [keepAwake] while the screen is open. */
@Composable
fun KeepAwake(activity: () -> Any?, wake: () -> Unit) {
    val activityNow by rememberUpdatedState(activity)
    val wakeNow by rememberUpdatedState(wake)
    LaunchedEffect(Unit) { keepAwake({ activityNow() }) { wakeNow() } }
}

/**
 * Calls [wake] when [activity] changes to something other than null (the learner types, speaks or has an answer to send), and
 * again every [WAKE_EVERY_MS] for up to [WAKE_TIMES] times after the last change, so a message left in the field does not
 * keep the model awake for ever.
 */
internal suspend fun keepAwake(activity: () -> Any?, wake: () -> Unit) {
    snapshotFlow(activity).collectLatest { now ->
        if (now != null) repeat(WAKE_TIMES) {
            wake()
            delay(WAKE_EVERY_MS)
        }
    }
}

/** A little over `TutorEngine.WAKE_MS`, which ignores calls that come sooner. */
internal const val WAKE_EVERY_MS = 9_000L
internal const val WAKE_TIMES = 7

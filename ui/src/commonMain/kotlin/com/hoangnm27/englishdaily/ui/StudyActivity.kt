package com.hoangnm27.englishdaily.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import com.hoangnm27.englishdaily.ui.platform.AppServices
import kotlinx.coroutines.delay

/** What the platform root does when the learner shows activity: it restarts the study clock's idle timer. */
val LocalStudyActivity = staticCompositionLocalOf<() -> Unit> { {} }

/** While audio plays or the mic listens the learner may not touch the screen; the hook is called this often then. */
const val AUDIO_TICK_MS = 30_000L

/** Calls [hook] now and then every [periodMs] until cancelled. */
suspend fun runStudyTicks(periodMs: Long = AUDIO_TICK_MS, hook: () -> Unit): Nothing {
    while (true) { hook(); delay(periodMs) }
}

/** Counts as study activity while [active]: a speaking voice, a playing clip or recording, a listening mic. */
@Composable
fun StudyActivityWhile(active: Boolean) {
    val hook by rememberUpdatedState(LocalStudyActivity.current)
    LaunchedEffect(active) { if (active) runStudyTicks { hook() } }
}

/** The voice and the audio clips of the active profile count as activity while they play. */
@Composable
fun StudyAudioActivity(app: AppServices) {
    val speaking by app.tts.speaking.collectAsState()
    val clips by app.audio.playing.collectAsState()
    StudyActivityWhile(speaking || clips)
}

/**
 * Watches every touch and key press under it without consuming any, and reports each to [onActivity]. Touches are
 * read in the Initial pass, before any child sees them.
 */
fun Modifier.studyActivity(onActivity: () -> Unit): Modifier = this
    .pointerInput(onActivity) {
        awaitPointerEventScope { while (true) { awaitPointerEvent(PointerEventPass.Initial); onActivity() } }
    }
    .onPreviewKeyEvent { onActivity(); false }

/** The root of an app: reports touches and key presses to the platform's study clock. */
@Composable
fun StudyActivityRoot(content: @Composable () -> Unit) {
    val hook = LocalStudyActivity.current
    Box(Modifier.fillMaxSize().studyActivity(hook)) { content() }
}

/** Wraps a text field's change handler so a change counts as study activity. */
fun studyChange(hook: () -> Unit, onChange: (String) -> Unit): (String) -> Unit = { hook(); onChange(it) }

/** [studyChange] with the hook of the platform root, for the lesson text fields. */
@Composable
fun studyInput(onChange: (String) -> Unit): (String) -> Unit = studyChange(LocalStudyActivity.current, onChange)

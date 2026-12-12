package com.hoangnm27.englishdaily.ui.components

import com.hoangnm27.englishdaily.ui.res.Res
import com.hoangnm27.englishdaily.ui.res.exit_title
import com.hoangnm27.englishdaily.ui.res.exit_stay
import com.hoangnm27.englishdaily.ui.res.exit_leave
import com.hoangnm27.englishdaily.ui.res.exit_close
import com.hoangnm27.englishdaily.ui.res.say_again
import com.hoangnm27.englishdaily.ui.res.you_said
import com.hoangnm27.englishdaily.ui.res.not_heard
import com.hoangnm27.englishdaily.ui.res.retry
import com.hoangnm27.englishdaily.ui.res.next_lesson
import com.hoangnm27.englishdaily.ui.res.done
import com.hoangnm27.englishdaily.ui.res.done_all_today
import com.hoangnm27.englishdaily.ui.res.tile_xp
import com.hoangnm27.englishdaily.ui.res.tile_result
import com.hoangnm27.englishdaily.ui.res.tile_streak
import com.hoangnm27.englishdaily.ui.res.streak_hint
import org.jetbrains.compose.resources.stringResource
import com.hoangnm27.englishdaily.ui.KeepScreenOn
import com.hoangnm27.englishdaily.ui.PlatformBackHandler
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.ScrollState
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.clip
import com.hoangnm27.englishdaily.ui.screenHeightDp
import com.hoangnm27.englishdaily.ui.centeredColumn
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hoangnm27.englishdaily.data.PlanTask
import com.hoangnm27.englishdaily.ui.theme.Warn
import com.hoangnm27.englishdaily.ui.theme.ext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/*
 * The shared frame of every step-by-step lesson: a close button and a progress bar on top, the content in the
 * middle, the one main action pinned at the bottom, a feedback panel that slides up after an answer, and one
 * completion screen with the XP, the streak and the next lesson of today's plan.
 */

const val DEFAULT_EXIT_TEXT = "Tiến độ bài này sẽ không được lưu."

/**
 * Asks before leaving a lesson in progress. Handles the system back gesture itself and returns the action for a
 * close or back button on the screen. When [dirty] is false (nothing answered yet, or the lesson is finished) it
 * leaves at once.
 */
@Composable
fun rememberExitGuard(dirty: Boolean, onExit: () -> Unit, text: String = DEFAULT_EXIT_TEXT, title: String = stringResource(Res.string.exit_title)): () -> Unit {
    var ask by remember { mutableStateOf(false) }
    PlatformBackHandler(enabled = dirty) { ask = true }
    if (ask) AlertDialog(
        // Tapping outside means "stay": leaving loses work, so it must be a deliberate choice.
        onDismissRequest = { ask = false },
        title = { Text(title) },
        text = { Text(text) },
        confirmButton = { Button(onClick = { ask = false }) { Text(stringResource(Res.string.exit_stay)) } },
        dismissButton = { TextButton(onClick = { ask = false; onExit() }) { Text(stringResource(Res.string.exit_leave)) } },
    )
    return { if (dirty) ask = true else onExit() }
}

/** The lesson bar's fill: 0..1, but never under 3% so the first question shows a sliver of progress. */
internal fun lessonProgressShown(progress: Float): Float = progress.coerceIn(0.03f, 1f)

/**
 * Frame of a lesson. [progress] is 0..1 (null hides the bar), [progressLabel] reads like "3 / 8".
 * [bottomBar] holds [LessonActions] or a [FeedbackPanel].
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LessonScaffold(
    title: String,
    progress: Float?,
    progressLabel: String?,
    dirty: Boolean,
    onExit: () -> Unit,
    exitText: String = DEFAULT_EXIT_TEXT,
    actions: @Composable RowScope.() -> Unit = {},
    bottomBar: @Composable () -> Unit = {},
    content: @Composable ColumnScope.() -> Unit,
) {
    val exit = rememberExitGuard(dirty, onExit, exitText)
    KeepScreenOn()
    Scaffold(
        // Edge-to-edge ignores adjustResize; this lifts the bottom bar above the keyboard.
        modifier = Modifier.imePadding(),
        snackbarHost = { AppSnackbarHost() },
        topBar = {
            Column {
                TopAppBar(
                    navigationIcon = { IconButton(onClick = exit) { Icon(Icons.Filled.Close, stringResource(Res.string.exit_close)) } },
                    title = { Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleMedium) },
                    actions = {
                        actions()
                        if (progressLabel != null) Text(
                            progressLabel, style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(end = 16.dp),
                        )
                    },
                )
                // The track is outlineVariant (the default is nearly the paper colour), and question 1 already shows a sliver of fill.
                if (progress != null) LinearProgressIndicator(
                    progress = { lessonProgressShown(progress) },
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).height(6.dp).clip(RoundedCornerShape(6.dp)),
                    trackColor = MaterialTheme.colorScheme.outlineVariant,
                    drawStopIndicator = {},
                )
            }
        },
        bottomBar = bottomBar,
    ) { pad ->
        val scroll = rememberScrollState()
        if (compactHeight(screenHeightDp())) KeepAnswerVisible(pad.calculateBottomPadding(), scroll)
        Column(
            Modifier.fillMaxSize().padding(pad).centeredColumn(com.hoangnm27.englishdaily.ui.ReadingMax).verticalScroll(scroll).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            content = content,
        )
    }
}

/** A phone held sideways: so little height that the feedback panel and the question compete for it. */
internal fun compactHeight(heightDp: Int): Boolean = heightDp < COMPACT_HEIGHT_DP

internal const val COMPACT_HEIGHT_DP = 480

/**
 * On a short screen the feedback panel takes a big share of the height, and the content above it is scrolled by the
 * same amount, so the option the learner just chose stays on screen: when the bottom bar grows by some height the
 * content scrolls down by that height (what sat at the bottom stays at the bottom); when it shrinks the next
 * question starts at the top. Portrait never calls this.
 */
@Composable
private fun KeepAnswerVisible(bottom: Dp, scroll: ScrollState) {
    val density = LocalDensity.current
    var previous by remember { mutableStateOf(bottom) }
    LaunchedEffect(bottom) {
        val grew = bottom - previous
        previous = bottom
        if (grew == 0.dp) return@LaunchedEffect
        withFrameNanos { } // wait for the layout with the new height, or the scroll range is the old one
        if (grew > 0.dp) scroll.animateScrollBy(with(density) { grew.toPx() }) else scroll.scrollTo(0)
    }
}

/** The pinned action row at the bottom of a lesson. Put one main [Button] (weight 1) and at most one secondary. */
@Composable
fun LessonActions(content: @Composable RowScope.() -> Unit) {
    Surface(color = MaterialTheme.colorScheme.surface) {
        Column {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Row(
                Modifier.centeredColumn(com.hoangnm27.englishdaily.ui.ReadingMax).navigationBarsPadding().padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                content = content,
            )
        }
    }
}

/** Main button of [LessonActions]: full width of its share, tall enough for a thumb. */
@Composable
fun RowScope.MainAction(text: String, enabled: Boolean = true, onClick: () -> Unit) {
    Button(onClick = onClick, enabled = enabled, modifier = Modifier.weight(1f).heightIn(min = 52.dp)) { Text(text) }
}

/** Secondary button of [LessonActions]. */
@Composable
fun RowScope.SecondaryAction(text: String, enabled: Boolean = true, onClick: () -> Unit) {
    OutlinedButton(colors = appOutlinedColors(), onClick = onClick, enabled = enabled, modifier = Modifier.weight(1f).heightIn(min = 52.dp)) { Text(text) }
}

/**
 * Result of one answer, shown in place of the bottom actions. [correct]: true right, false wrong, null neutral
 * (a score or a self-grade). Slides up, ticks the phone (a different tick for right and wrong) and is read out by
 * TalkBack once.
 */
@Composable
fun FeedbackPanel(
    correct: Boolean?,
    title: String,
    actionText: String,
    onAction: () -> Unit,
    secondaryText: String? = null,
    onSecondary: () -> Unit = {},
    titleColor: Color = Color.Unspecified,
    detail: @Composable ColumnScope.() -> Unit = {},
) {
    val ext = MaterialTheme.ext
    val (bg, fg) = when (correct) {
        true -> ext.goodContainer to ext.onGoodContainer
        false -> ext.badContainer to ext.onBadContainer
        null -> MaterialTheme.colorScheme.surfaceContainerHigh to MaterialTheme.colorScheme.onSurface
    }
    val haptic = LocalHapticFeedback.current
    val focus = LocalFocusManager.current
    LaunchedEffect(Unit) {
        focus.clearFocus() // closes the keyboard so it does not cover the panel
        if (correct != null) haptic.performHapticFeedback(if (correct) HapticFeedbackType.Confirm else HapticFeedbackType.Reject)
    }
    val shown = remember { MutableTransitionState(false).apply { targetState = true } }
    val compact = compactHeight(screenHeightDp())
    // Sideways the panel is a row (text left, buttons right) and its text scrolls inside a smaller share of the height,
    // so the question and the chosen option keep room above it.
    val maxDetail = (screenHeightDp() * if (compact) 0.30f else 0.40f).dp
    AnimatedVisibility(shown, enter = slideInVertically { it } + fadeIn()) {
        Surface(color = bg, contentColor = fg, shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)) {
            val message: @Composable (Modifier) -> Unit = { mod ->
                Column(
                    mod.heightIn(max = maxDetail).verticalScroll(rememberScrollState())
                        .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            when (correct) { true -> Icons.Filled.CheckCircle; false -> Icons.Filled.Cancel; null -> Icons.Filled.Info },
                            null, Modifier.size(28.dp),
                        )
                        Spacer(Modifier.size(10.dp))
                        Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = titleColor)
                    }
                    Column(Modifier.padding(top = 6.dp), verticalArrangement = Arrangement.spacedBy(4.dp), content = detail)
                }
            }
            val buttons: @Composable (Modifier) -> Unit = { mod ->
                Row(mod, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (secondaryText != null) OutlinedButton(colors = appOutlinedColors(), 
                        onClick = onSecondary, modifier = Modifier.weight(1f).heightIn(min = 52.dp),
                    ) { Text(secondaryText, color = fg) }
                    Button(onClick = onAction, modifier = Modifier.weight(1f).heightIn(min = 52.dp)) { Text(actionText) }
                }
            }
            if (compact) {
                Row(
                    Modifier.centeredColumn(com.hoangnm27.englishdaily.ui.ReadingMax).navigationBarsPadding().padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically,
                ) {
                    message(Modifier.weight(1f))
                    buttons(Modifier.width(if (secondaryText != null) 340.dp else 200.dp))
                }
            } else {
                Column(Modifier.centeredColumn(com.hoangnm27.englishdaily.ui.ReadingMax).navigationBarsPadding().padding(horizontal = 16.dp, vertical = 16.dp)) {
                    message(Modifier.fillMaxWidth())
                    buttons(Modifier.fillMaxWidth().padding(top = 12.dp))
                }
            }
        }
    }
}

/**
 * Result of a spoken answer: a neutral [FeedbackPanel] (the scores are estimates, not right or wrong), the title
 * coloured by [score] when there is one, then what the app heard and the flow's own [detail].
 * Render it inside `key(step)` so it slides in again for every step.
 */
@Composable
fun SpokenFeedback(
    title: String,
    score: Int?,
    heard: String?,
    actionText: String,
    onAction: () -> Unit,
    secondaryText: String? = stringResource(Res.string.say_again),
    onSecondary: () -> Unit = {},
    detail: @Composable ColumnScope.() -> Unit = {},
) {
    FeedbackPanel(
        correct = null, title = title, actionText = actionText, onAction = onAction,
        secondaryText = secondaryText, onSecondary = onSecondary,
        titleColor = if (score != null) scoreColor(score) else Color.Unspecified,
    ) {
        if (heard != null) Text(stringResource(Res.string.you_said, heard.ifBlank { stringResource(Res.string.not_heard) }))
        detail()
    }
}

/**
 * Runs a lesson's save once, in the app scope, so leaving the screen (or tapping "Bài tiếp theo" at once) does not
 * cancel it. [done] turns true when the save has finished.
 */
@Stable
class OnceSaver internal constructor(private val scope: CoroutineScope) {
    private var started = false
    var done by mutableStateOf(false)
        private set

    fun run(block: suspend () -> Unit) {
        if (started) return
        started = true
        scope.launch {
            try { block() } finally { withContext(Dispatchers.Main) { done = true } }
        }
    }
}

@Composable
fun rememberOnceSaver(vararg keys: Any?): OnceSaver {
    val app = LocalApp.current
    return remember(*keys) { OnceSaver(app.scope) }
}

/** The task to offer after finishing [taskId]: the first open task of today's plan other than this one. */
fun nextTask(plan: List<PlanTask>, taskId: String?): PlanTask? = plan.firstOrNull { !it.done && it.id != taskId }

/**
 * One completion screen for every lesson.
 * [saved]: the lesson's save has finished (buttons wait for it, and the next task is picked only after it).
 * [taskId]: the plan task this lesson ticks, if any. [goNext] opens a route with Home under it.
 */
@Composable
fun LessonComplete(
    title: String,
    xp: Int?,
    score: String?,
    taskId: String?,
    saved: Boolean,
    goNext: (String) -> Unit,
    onDone: () -> Unit,
    onRetry: (() -> Unit)? = null,
    retryText: String = stringResource(Res.string.retry),
    extra: @Composable ColumnScope.() -> Unit = {},
) {
    val app = LocalApp.current
    val stats by app.progress.stats.collectAsState(null)
    // completeLesson writes the lesson and the task in two steps, so wait for the plan in which this task is done
    // (or that does not have it); fall back to the latest plan after a short wait.
    val next by produceState<Pair<Boolean, PlanTask?>>(false to null, saved) {
        if (!saved) return@produceState
        val plan = app.progress.plan()
        val list = withTimeoutOrNull(3000) {
            plan.first { l -> taskId == null || l.none { it.id == taskId } || l.any { it.id == taskId && it.done } }
        } ?: plan.first()
        value = true to nextTask(list, taskId)
    }
    KeepScreenOn()
    Scaffold(
        snackbarHost = { AppSnackbarHost() },
        bottomBar = {
            Surface(color = MaterialTheme.colorScheme.surface) {
                Column(Modifier.centeredColumn(com.hoangnm27.englishdaily.ui.ReadingMax).navigationBarsPadding().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    val (loaded, task) = next
                    if (loaded && task != null) {
                        Button(onClick = { goNext(task.route) }, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
                            Text(stringResource(Res.string.next_lesson, task.title), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            if (onRetry != null) OutlinedButton(colors = appOutlinedColors(), onClick = onRetry, modifier = Modifier.weight(1f)) { Text(retryText) }
                            OutlinedButton(colors = appOutlinedColors(), onClick = onDone, modifier = Modifier.weight(1f)) { Text(stringResource(Res.string.done)) }
                        }
                    } else {
                        Button(
                            onClick = onDone, enabled = saved,
                            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                        ) { Text(stringResource(if (loaded) Res.string.done_all_today else Res.string.done)) }
                        if (onRetry != null) OutlinedButton(colors = appOutlinedColors(), onClick = onRetry, enabled = saved, modifier = Modifier.fillMaxWidth()) { Text(retryText) }
                    }
                }
            }
        },
    ) { pad ->
        Column(
            Modifier.fillMaxSize().padding(pad).centeredColumn(com.hoangnm27.englishdaily.ui.ReadingMax).verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(Icons.Filled.CheckCircle, null, tint = MaterialTheme.ext.good, modifier = Modifier.size(64.dp))
            Text(title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
            Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                if (xp != null) CompleteTile("+$xp", stringResource(Res.string.tile_xp), Modifier.weight(1f).fillMaxHeight())
                if (score != null) CompleteTile(score, stringResource(Res.string.tile_result), Modifier.weight(1f).fillMaxHeight())
                CompleteTile(stats?.streakText ?: "0", stringResource(Res.string.tile_streak), Modifier.weight(1f).fillMaxHeight(), fire = true)
            }
            if (stats != null && !stats!!.todayCounts) Text(
                stringResource(Res.string.streak_hint),
                style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            ReminderCard()
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp), content = extra)
        }
    }
}

@Composable
private fun CompleteTile(value: String, label: String, modifier: Modifier = Modifier, fire: Boolean = false) {
    Surface(
        modifier, shape = MaterialTheme.shapes.large,
        // A result block: tonal, no border (InfoCard's Tonal style).
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Column(Modifier.padding(vertical = 14.dp, horizontal = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (fire) Icon(Icons.Filled.LocalFireDepartment, null, tint = Warn, modifier = Modifier.size(22.dp))
                Text(value, fontSize = 24.sp, fontWeight = FontWeight.Bold, maxLines = 1)
            }
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, textAlign = TextAlign.Center)
        }
    }
}

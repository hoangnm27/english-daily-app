package com.hoangnm27.englishdaily.ui.components

import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.IntrinsicSize
import android.os.Build
import android.view.HapticFeedbackConstants
import androidx.activity.compose.BackHandler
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
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hoangnm27.englishdaily.EnglishDailyApp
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
fun rememberExitGuard(dirty: Boolean, onExit: () -> Unit, text: String = DEFAULT_EXIT_TEXT): () -> Unit {
    var ask by remember { mutableStateOf(false) }
    BackHandler(enabled = dirty) { ask = true }
    if (ask) AlertDialog(
        // Tapping outside means "stay": leaving loses work, so it must be a deliberate choice.
        onDismissRequest = { ask = false },
        title = { Text("Thoát bài?") },
        text = { Text(text) },
        confirmButton = { Button(onClick = { ask = false }) { Text("Ở lại") } },
        dismissButton = { TextButton(onClick = { ask = false; onExit() }) { Text("Thoát") } },
    )
    return { if (dirty) ask = true else onExit() }
}

private var keepOnCount = 0

/** Keeps the screen on while composed. Counted, so the next lesson opening first does not lose the flag. */
@Composable
fun KeepScreenOn() {
    val view = LocalView.current
    DisposableEffect(view) {
        keepOnCount++
        view.keepScreenOn = true
        onDispose {
            keepOnCount = (keepOnCount - 1).coerceAtLeast(0)
            if (keepOnCount == 0) view.keepScreenOn = false
        }
    }
}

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
        topBar = {
            Column {
                TopAppBar(
                    navigationIcon = { IconButton(onClick = exit) { Icon(Icons.Filled.Close, "Thoát bài") } },
                    title = { Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleMedium) },
                    actions = {
                        actions()
                        if (progressLabel != null) Text(
                            progressLabel, style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(end = 16.dp),
                        )
                    },
                )
                if (progress != null) LinearProgressIndicator(
                    progress = { progress.coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).height(6.dp).clip(RoundedCornerShape(6.dp)),
                    drawStopIndicator = {},
                )
            }
        },
        bottomBar = bottomBar,
    ) { pad ->
        Column(
            Modifier.fillMaxSize().padding(pad).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            content = content,
        )
    }
}

/** The pinned action row at the bottom of a lesson. Put one main [Button] (weight 1) and at most one secondary. */
@Composable
fun LessonActions(content: @Composable RowScope.() -> Unit) {
    Surface(color = MaterialTheme.colorScheme.surface) {
        Column {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Row(
                Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 16.dp, vertical = 12.dp),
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
    val view = LocalView.current
    val focus = LocalFocusManager.current
    LaunchedEffect(Unit) {
        focus.clearFocus() // closes the keyboard so it does not cover the panel
        if (correct != null) view.performHapticFeedback(
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                if (correct) HapticFeedbackConstants.CONFIRM else HapticFeedbackConstants.REJECT
            } else HapticFeedbackConstants.CONTEXT_CLICK
        )
    }
    val shown = remember { MutableTransitionState(false).apply { targetState = true } }
    val maxDetail = (LocalConfiguration.current.screenHeightDp * 0.40f).dp
    AnimatedVisibility(shown, enter = slideInVertically { it } + fadeIn()) {
        Surface(color = bg, contentColor = fg, shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)) {
            Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 16.dp, vertical = 16.dp)) {
                Column(
                    Modifier.fillMaxWidth().heightIn(max = maxDetail).verticalScroll(rememberScrollState())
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
                Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (secondaryText != null) OutlinedButton(colors = appOutlinedColors(), 
                        onClick = onSecondary, modifier = Modifier.weight(1f).heightIn(min = 52.dp),
                    ) { Text(secondaryText, color = fg) }
                    Button(onClick = onAction, modifier = Modifier.weight(1f).heightIn(min = 52.dp)) { Text(actionText) }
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
    secondaryText: String? = "Nói lại",
    onSecondary: () -> Unit = {},
    detail: @Composable ColumnScope.() -> Unit = {},
) {
    FeedbackPanel(
        correct = null, title = title, actionText = actionText, onAction = onAction,
        secondaryText = secondaryText, onSecondary = onSecondary,
        titleColor = if (score != null) scoreColor(score) else Color.Unspecified,
    ) {
        if (heard != null) Text("Bạn nói: ${heard.ifBlank { "(không nghe ra)" }}")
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
    val ctx = LocalContext.current
    return remember(*keys) { OnceSaver((ctx.applicationContext as EnglishDailyApp).appScope) }
}

/** The task to offer after finishing [taskId]: the first open task of today's plan other than this one. */
internal fun nextTask(plan: List<PlanTask>, taskId: String?): PlanTask? = plan.firstOrNull { !it.done && it.id != taskId }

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
    retryText: String = "Làm lại",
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
        bottomBar = {
            Surface(color = MaterialTheme.colorScheme.surface) {
                Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    val (loaded, task) = next
                    if (loaded && task != null) {
                        Button(onClick = { goNext(task.route) }, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
                            Text("Bài tiếp theo: ${task.title}", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            if (onRetry != null) OutlinedButton(colors = appOutlinedColors(), onClick = onRetry, modifier = Modifier.weight(1f)) { Text(retryText) }
                            OutlinedButton(colors = appOutlinedColors(), onClick = onDone, modifier = Modifier.weight(1f)) { Text("Xong") }
                        }
                    } else {
                        Button(
                            onClick = onDone, enabled = saved,
                            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                        ) { Text(if (loaded) "Xong - hết bài hôm nay" else "Xong") }
                        if (onRetry != null) OutlinedButton(colors = appOutlinedColors(), onClick = onRetry, enabled = saved, modifier = Modifier.fillMaxWidth()) { Text(retryText) }
                    }
                }
            }
        },
    ) { pad ->
        Column(
            Modifier.fillMaxSize().padding(pad).verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(Icons.Filled.CheckCircle, null, tint = MaterialTheme.ext.good, modifier = Modifier.size(64.dp))
            Text(title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
            Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                if (xp != null) CompleteTile("+$xp", "XP", Modifier.weight(1f).fillMaxHeight())
                if (score != null) CompleteTile(score, "kết quả", Modifier.weight(1f).fillMaxHeight())
                CompleteTile("${stats?.streak ?: 0}", "chuỗi ngày", Modifier.weight(1f).fillMaxHeight(), fire = true)
            }
            if (stats != null && !stats!!.todayCounts) Text(
                "Hoàn thành 1 bài trong kế hoạch hoặc đạt 10 XP để tính ngày hôm nay vào chuỗi.",
                style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp), content = extra)
        }
    }
}

@Composable
private fun CompleteTile(value: String, label: String, modifier: Modifier = Modifier, fire: Boolean = false) {
    Surface(
        modifier, shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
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

/** Wraps content in a centred box (used for empty states inside a lesson). */
@Composable
fun LessonEmpty(text: String) {
    Box(Modifier.fillMaxWidth().padding(vertical = 48.dp), contentAlignment = Alignment.Center) {
        Text(text, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center)
    }
}

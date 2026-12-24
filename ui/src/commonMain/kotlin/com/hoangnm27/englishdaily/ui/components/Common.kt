package com.hoangnm27.englishdaily.ui.components

import com.hoangnm27.englishdaily.ui.res.Res
import com.hoangnm27.englishdaily.ui.res.back
import com.hoangnm27.englishdaily.ui.res.previous_step
import com.hoangnm27.englishdaily.ui.res.listen
import com.hoangnm27.englishdaily.ui.res.speak
import com.hoangnm27.englishdaily.ui.res.mic_listening
import com.hoangnm27.englishdaily.ui.res.mic_idle
import com.hoangnm27.englishdaily.ui.res.type_instead
import com.hoangnm27.englishdaily.ui.res.type_placeholder
import com.hoangnm27.englishdaily.ui.res.send
import com.hoangnm27.englishdaily.ui.res.stop_speaking
import com.hoangnm27.englishdaily.ui.res.all_levels
import org.jetbrains.compose.resources.stringResource
import com.hoangnm27.englishdaily.ui.StudyActivityWhile
import com.hoangnm27.englishdaily.ui.studyInput
import com.hoangnm27.englishdaily.ui.fmtDecimal
import androidx.compose.ui.text.TextStyle
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.ui.graphics.lerp
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.RadioButtonChecked
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import kotlinx.coroutines.flow.first
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.material3.TextButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.lifecycle.repeatOnLifecycle
import androidx.compose.runtime.Stable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hoangnm27.englishdaily.ui.platform.AppServices
import com.hoangnm27.englishdaily.ui.platform.SpeechListener
import com.hoangnm27.englishdaily.core.ListenState
import com.hoangnm27.englishdaily.core.SpeechResult
import com.hoangnm27.englishdaily.core.WordMark
import com.hoangnm27.englishdaily.ui.theme.Bad
import com.hoangnm27.englishdaily.ui.theme.Good
import com.hoangnm27.englishdaily.ui.theme.Warn

val LocalApp = staticCompositionLocalOf<AppServices> { error("AppServices not provided") }

/** The AI status where the platform has no AI tutor ([AppServices.ai] is null). */
val noAi: kotlinx.coroutines.flow.StateFlow<com.hoangnm27.englishdaily.ai.AiStatus> =
    kotlinx.coroutines.flow.MutableStateFlow(com.hoangnm27.englishdaily.ai.AiStatus.Unavailable(com.hoangnm27.englishdaily.ai.TutorAvailability.DeviceNotEligible))

/**
 * Opens the adult Settings from inside a drill. Provided only by AppNav, so Kids mode (no adult Settings without the
 * PIN) never shows the button that uses it.
 */
val LocalOpenSpeechSettings = androidx.compose.runtime.compositionLocalOf<(() -> Unit)?> { null }

/** Makes another profile active and reopens the app on it. */
val LocalProfileSwitcher = staticCompositionLocalOf<(Int) -> Unit> { {} }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Screen(
    title: String,
    onBack: (() -> Unit)? = null,
    actions: @Composable () -> Unit = {},
    content: @Composable (PaddingValues) -> Unit,
) {
    Scaffold(
        // Edge-to-edge ignores adjustResize, so shrink the screen above the keyboard ourselves.
        modifier = Modifier.imePadding(),
        snackbarHost = { AppSnackbarHost() },
        topBar = {
            Column {
                TopAppBar(
                    title = { Text(title, maxLines = 1, style = MaterialTheme.typography.titleLarge) },
                    navigationIcon = {
                        if (onBack != null) IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(Res.string.back)) }
                    },
                    actions = { actions() },
                )
                RetroStripes()
            }
        },
    ) { pad ->
        // Full-width bar, content in a centred reading column on wide windows (same as before on phones).
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            Box(Modifier.widthIn(max = com.hoangnm27.englishdaily.ui.ReadingMax).fillMaxSize()) { content(pad) }
        }
    }
}

/** Three thin bands in the brand tones (titanium red, bronze, teal): the retro signature under titles. */
@Composable
fun RetroStripes(modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth()) {
        listOf(com.hoangnm27.englishdaily.ui.theme.TitanRed, com.hoangnm27.englishdaily.ui.theme.TitanBronze, com.hoangnm27.englishdaily.ui.theme.RetroTeal)
            .forEach { c -> Box(Modifier.fillMaxWidth().height(3.dp).background(c.copy(alpha = 0.85f))) }
    }
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(text, style = MaterialTheme.typography.titleMedium, modifier = modifier.padding(top = 12.dp, bottom = 6.dp))
}

/**
 * How an [InfoCard] sits on the page. [Outlined] is the list card of every screen. [Tonal] has no border and a lifted
 * fill, for a banner, a hero or a result block. [Elevated] floats 1 dp above the page, for a result card.
 */
enum class CardStyle { Outlined, Tonal, Elevated }

@Composable
fun InfoCard(
    modifier: Modifier = Modifier,
    color: Color? = null,
    onClick: (() -> Unit)? = null,
    border: BorderStroke? = null,
    style: CardStyle = CardStyle.Outlined,
    content: @Composable () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val shape = MaterialTheme.shapes.large
    val colors = when (style) {
        CardStyle.Outlined -> CardDefaults.cardColors(containerColor = color ?: scheme.surfaceContainerLow)
        CardStyle.Tonal -> CardDefaults.cardColors(containerColor = color ?: scheme.surfaceContainerHigh)
        CardStyle.Elevated -> CardDefaults.elevatedCardColors(containerColor = color ?: scheme.surfaceContainerLow)
    }
    val elevation = if (style == CardStyle.Elevated) CardDefaults.elevatedCardElevation(defaultElevation = 1.dp) else CardDefaults.cardElevation()
    // A control's edge meets 3:1 (outline), a plain card keeps the quiet outlineVariant, a tonal or elevated one has none.
    val edge = border ?: when {
        style != CardStyle.Outlined -> null
        onClick != null -> BorderStroke(1.dp, scheme.outline)
        else -> BorderStroke(1.dp, scheme.outlineVariant)
    }
    if (onClick != null) {
        // Card(onClick) clips the ripple to the shape; it adds no role, so a tappable card is announced as a button here.
        Card(
            onClick = onClick,
            modifier = modifier.fillMaxWidth().semantics { role = androidx.compose.ui.semantics.Role.Button },
            shape = shape, border = edge, colors = colors, elevation = elevation,
        ) { Column(Modifier.padding(16.dp)) { content() } }
    } else {
        Card(modifier = modifier.fillMaxWidth(), shape = shape, border = edge, colors = colors, elevation = elevation) {
            Column(Modifier.padding(16.dp)) { content() }
        }
    }
}

@Composable
fun Pill(text: String, color: Color, modifier: Modifier = Modifier) {
    // Text is pulled toward the theme's text colour so muted pillar colours stay readable on both themes.
    Text(
        text, color = lerp(color, MaterialTheme.colorScheme.onSurface, 0.35f), fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
        modifier = modifier.clip(RoundedCornerShape(50)).background(color.copy(alpha = 0.18f)).padding(horizontal = 10.dp, vertical = 4.dp),
    )
}

/** Stores [v] as the result of step [i]: replaces it when the learner went back and redid the step. */
fun <T> MutableList<T>.putAt(i: Int, v: T) { if (i < size) this[i] = v else add(v) }

@Composable
fun StepProgress(current: Int, total: Int, modifier: Modifier = Modifier, onPrev: (() -> Unit)? = null) {
    Column(modifier.fillMaxWidth()) {
        LinearProgressIndicator(
            progress = { if (total == 0) 0f else current.toFloat() / total },
            modifier = Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(10.dp)),
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stepLabel(current, total), style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(top = 4.dp).weight(1f))
            // Learning screens pass onPrev so the learner can go back to the previous item; tests do not.
            if (onPrev != null && current > 0) TextButton(onClick = onPrev, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)) {
                Text(stringResource(Res.string.previous_step), style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

/** "n / N" for the item at 0-based [current]: the first item reads "1 / N", never "0 / N". */
fun stepLabel(current: Int, total: Int): String = "${(current + 1).coerceIn(if (total == 0) 0 else 1, total)} / $total"

/** Colours of every filter chip: a selected chip is primaryContainer with onPrimaryContainer text, so it reads as chosen on both themes. */
@Composable
fun appFilterChipColors() = androidx.compose.material3.FilterChipDefaults.filterChipColors(
    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
    selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
    selectedTrailingIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
)

/**
 * Colours for an outlined button with its label in the primary colour. Material 3 1.4 changed the default label colour
 * of outlined buttons to onSurfaceVariant; the app keeps primary so the buttons look as they did before.
 */
@Composable
fun appOutlinedColors() = androidx.compose.material3.ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.primary)

/**
 * One answer option of a multiple-choice question. state: null = not answered, true = correct, false = wrong choice.
 * The text is onSurface (the brand red reads as wrong); before checking a radio circle leads and the border is the outline
 * colour, after checking the border keeps its right or wrong colour and a check or a cross leads. A screen reader gets a
 * radio button with its selected state.
 */
@Composable
fun OptionButton(text: String, state: Boolean?, enabled: Boolean, selected: Boolean = false, onClick: () -> Unit) {
    val border = when (state) {
        true -> Good; false -> Bad
        null -> if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
    }
    val bg = when (state) {
        true -> Good.copy(alpha = 0.10f); false -> Bad.copy(alpha = 0.10f)
        null -> if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.10f) else Color.Transparent
    }
    OutlinedButton(
        onClick = onClick, enabled = enabled,
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
            .semantics {
                role = androidx.compose.ui.semantics.Role.RadioButton
                this.selected = selected
                if (state != null) stateDescription = if (state) "đúng" else "sai"
            },
        border = BorderStroke(if (selected || state != null) 2.dp else 1.5.dp, border),
        shape = RoundedCornerShape(14.dp),
        colors = androidx.compose.material3.ButtonDefaults.outlinedButtonColors(containerColor = bg, disabledContainerColor = bg,
            contentColor = MaterialTheme.colorScheme.onSurface, disabledContentColor = MaterialTheme.colorScheme.onSurface),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            val mark = when (state) {
                true -> Icons.Filled.Check
                false -> Icons.Filled.Close
                null -> if (selected) Icons.Filled.RadioButtonChecked else Icons.Filled.RadioButtonUnchecked
            }
            Icon(mark, null, Modifier.size(22.dp), tint = if (state != null || selected) border else MaterialTheme.colorScheme.outline)
            Spacer(Modifier.width(12.dp))
            Text(text, modifier = Modifier.weight(1f).padding(vertical = 6.dp), textAlign = TextAlign.Start)
        }
    }
}

/**
 * Target words, green with a check when heard and red with a dot when missed, so the result does not rest on colour alone.
 * Each word is a 48 dp tall touch target (a tap reads it aloud) whose coloured box is only as tall as the text.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WordMarks(marks: List<WordMark>) {
    val app = LocalApp.current
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(0.dp)) {
        marks.forEach { m ->
            val c = if (m.ok) Good else Bad
            Box(
                Modifier.heightIn(min = TOUCH_TARGET).clickable { speakWord(app, m.word) }
                    .semantics { stateDescription = if (m.ok) "đúng" else "chưa đúng" },
                contentAlignment = Alignment.Center,
            ) {
                Row(
                    Modifier.clip(RoundedCornerShape(6.dp)).background(c.copy(alpha = 0.08f)).padding(horizontal = 6.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(if (m.ok) Icons.Filled.Check else Icons.Filled.FiberManualRecord, null, Modifier.size(if (m.ok) 16.dp else 10.dp), tint = c)
                    Spacer(Modifier.width(4.dp))
                    Text(m.word, color = c, fontWeight = FontWeight.SemiBold, fontSize = 18.sp)
                }
            }
        }
    }
}

/** The smallest touch target the app asks of a tappable word: 48 dp tall. */
val TOUCH_TARGET = 48.dp

/** Reads one word of a sentence, without the punctuation stuck to it, a little slower than normal. */
private fun speakWord(app: AppServices, raw: String) {
    val w = raw.trim { !it.isLetterOrDigit() && it != '\'' }
    if (w.isNotEmpty()) app.tts.speak(w, slow = true)
}

/**
 * A sentence whose words can each be tapped to hear that word alone. The tapped word stays highlighted
 * until another one is tapped. Line breaks follow the words, as in normal text. A word is as wide as its text and
 * [TOUCH_TARGET] tall, with the text centred in it; the highlight is only as tall as the text, so a tapped word does
 * not turn into a tall block.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TappableSentence(text: String, modifier: Modifier = Modifier, style: TextStyle = MaterialTheme.typography.bodyLarge, color: Color = Color.Unspecified) {
    val app = LocalApp.current
    var active by remember(text) { mutableIntStateOf(-1) }
    val hi = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
    FlowRow(modifier, verticalArrangement = Arrangement.spacedBy(0.dp)) {
        text.split(' ').filter { it.isNotBlank() }.forEachIndexed { i, w ->
            Box(
                Modifier.padding(end = 4.dp).heightIn(min = TOUCH_TARGET).clickable { active = i; speakWord(app, w) },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    w, style = style, color = color,
                    modifier = Modifier.clip(RoundedCornerShape(4.dp)).background(if (i == active) hi else Color.Transparent),
                )
            }
        }
    }
}

/** Text colour for a 0-100 score in the current theme. */
@Composable
@androidx.compose.runtime.ReadOnlyComposable
fun scoreColor(score: Int): Color = when { score >= 80 -> Good; score >= 50 -> Warn; else -> Bad }

@Composable
fun SpeakButton(icon: ImageVector = Icons.AutoMirrored.Filled.VolumeUp, label: String? = null, description: String? = null, onClick: () -> Unit) {
    if (label == null) {
        // [description] tells a screen reader apart two icon buttons that sit side by side ("Nghe" and "Nghe chậm").
        IconButton(onClick = onClick) { Icon(icon, description ?: stringResource(Res.string.listen)) }
    } else {
        OutlinedButton(colors = appOutlinedColors(), onClick = onClick, shape = RoundedCornerShape(50)) {
            Icon(icon, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text(label)
        }
    }
}

/** A speech listener that lives as long as the composable that remembers it. */
@Composable
fun rememberListener(): SpeechListener {
    val app = LocalApp.current
    val l = remember { app.platform.listener() }
    DisposableEffect(Unit) { onDispose { l.destroy() } }
    // Speaking to the phone is activity even though the screen is not touched.
    val state by l.state.collectAsState()
    StudyActivityWhile(state == ListenState.LISTENING || state == ListenState.HEARING)
    return l
}

/**
 * Big round microphone. Tap to speak, tap again to stop. Asks for the microphone permission on first use.
 * Shows live partial text while the learner speaks.
 */
@Composable
fun MicButton(
    listener: SpeechListener,
    enabled: Boolean = true,
    allowTyping: Boolean = true,
    /** The word or sentence to repeat, passed to the recognizer as a hint. Null for free answers. */
    expected: String? = null,
    beforeStart: () -> Unit = {},
    onFail: (String) -> Unit = {},
    /**
     * Where the platform has no speech recognition (the first iPhone build), a mic-only step ([allowTyping] false)
     * shows "Bỏ qua" calling this, so the learner can move on without a score. Null: no button, the step's own
     * actions move on.
     */
    onUnavailable: (() -> Unit)? = null,
    onResult: (SpeechResult) -> Unit,
) {
    val app = LocalApp.current
    if (!app.platform.features.speech) {
        NoSpeechInput(enabled, allowTyping, onUnavailable, onResult)
        return
    }
    val state by listener.state.collectAsState()
    val partial by listener.partial.collectAsState()
    val level by listener.level.collectAsState()
    val onlineOnly by listener.onlineOnly.collectAsState()
    val scale by animateFloatAsState(if (state == ListenState.HEARING) 1f + level * 0.25f else 1f, label = "mic")
    val start = { beforeStart(); listener.start(onResult = onResult, onFail = onFail, expected = expected) }
    val mic = app.platform.rememberMicPermission(onGranted = start)
    val active = state == ListenState.LISTENING || state == ListenState.HEARING
    // When listening starts the mic and its status line scroll into view: on a long page the line sat under the bottom bar.
    val inView = remember { BringIntoViewRequester() }
    LaunchedEffect(active) { if (active) inView.bringIntoView() }
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth().bringIntoViewRequester(inView)) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.size(104.dp)) {
            if (active) Box(
                Modifier.size(104.dp).scale(scale).clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.18f))
            )
            FilledIconButton(
                onClick = {
                    when {
                        !app.platform.hasMic() -> mic.request()
                        active -> listener.stop()
                        else -> start()
                    }
                },
                enabled = enabled,
                modifier = Modifier.size(76.dp),
                colors = IconButtonDefaults.filledIconButtonColors(
                    containerColor = if (active) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary,
                ),
            ) { Icon(if (active) Icons.Filled.Stop else Icons.Filled.Mic, stringResource(Res.string.speak), Modifier.size(36.dp)) }
        }
        Text(
            when (state) {
                ListenState.LISTENING -> stringResource(Res.string.mic_listening)
                ListenState.HEARING -> partial.ifBlank { "..." }
                ListenState.ERROR -> listener.lastError
                ListenState.IDLE -> listener.lastError.ifBlank { stringResource(Res.string.mic_idle) }
            },
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 6.dp).fillMaxWidth(),
        )
        if (mic.blocked) MicBlockedNotice() else if (mic.denied) Text(
            micDeniedText(app.profile.age.isKid),
            style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center, color = Bad,
            modifier = Modifier.padding(top = 4.dp).fillMaxWidth(),
        )
        if (onlineOnly) Text(
            app.platform.onlineOnlyText,
            style = MaterialTheme.typography.bodySmall,
            textAlign = TextAlign.Center,
            color = Bad,
            modifier = Modifier.padding(top = 4.dp).fillMaxWidth(),
        )
        val missHint by listener.missHint.collectAsState()
        LaunchedEffect(expected) { listener.clearMissHint() }
        val openSettings = LocalOpenSpeechSettings.current
        if (missHint && openSettings != null && app.platform.canDownloadSpeechPack) Column(
            Modifier.padding(top = 4.dp).fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                "Từ ngắn nhận qua mạng hay bị trượt. Tải gói nhận giọng offline để nhận chính xác hơn.",
                style = MaterialTheme.typography.bodySmall,
                textAlign = TextAlign.Center,
            )
            TextButton(onClick = openSettings) { Text("Mở Cài đặt") }
        }
        // Typed fallback: when the mic fails or the learner cannot speak right now.
        var typing by remember { mutableStateOf(false) }
        var typed by remember { mutableStateOf("") }
        if (!allowTyping) Unit else if (!typing) {
            TextButton(onClick = { typing = true }, enabled = enabled && !active) { Text(stringResource(Res.string.type_instead)) }
        } else {
            val send = {
                val t = typed.trim()
                if (enabled && t.isNotEmpty()) { typed = ""; typing = false; onResult(SpeechResult(t, listOf(t), 0L)) }
            }
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(top = 6.dp)) {
                OutlinedTextField(
                    typed, studyInput { typed = it }, Modifier.weight(1f), singleLine = true,
                    placeholder = { Text(stringResource(Res.string.type_placeholder)) },
                    // The keyboard's own action key sends, so the answer goes even when the keyboard covers "Gửi".
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(onSend = { send() }),
                )
                TextButton(onClick = send, enabled = enabled) { Text(stringResource(Res.string.send)) }
            }
        }
    }
}

/**
 * A compact microphone for a composer row: a 48 dp icon button that starts listening on a tap and stops on the next, with the
 * same permission path as [MicButton]. [onBlocked] reports whether the permission can only be turned on in the system settings.
 * Where the platform has no speech recognition nothing is drawn.
 */
@Composable
fun MicIconButton(
    listener: SpeechListener,
    enabled: Boolean = true,
    beforeStart: () -> Unit = {},
    onBlocked: (Boolean) -> Unit = {},
    onResult: (SpeechResult) -> Unit,
) {
    val app = LocalApp.current
    if (!app.platform.features.speech) return
    val state by listener.state.collectAsState()
    val start = { beforeStart(); listener.start(onResult = onResult) }
    val mic = app.platform.rememberMicPermission(onGranted = start)
    val active = state == ListenState.LISTENING || state == ListenState.HEARING
    LaunchedEffect(mic.blocked) { onBlocked(mic.blocked) }
    IconButton(
        onClick = {
            when {
                !app.platform.hasMic() -> mic.request()
                active -> listener.stop()
                else -> start()
            }
        },
        enabled = enabled, modifier = Modifier.size(TOUCH_TARGET),
    ) {
        Icon(
            if (active) Icons.Filled.Stop else Icons.Filled.Mic, stringResource(if (active) Res.string.stop_speaking else Res.string.speak),
            tint = if (active) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary,
        )
    }
}

/** [MicButton] where the platform cannot recognize speech: a typed answer, or a way past a mic-only step. */
@Composable
private fun NoSpeechInput(enabled: Boolean, allowTyping: Boolean, onUnavailable: (() -> Unit)?, onResult: (SpeechResult) -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
        Text(
            if (allowTyping) "Trên iPhone bản này chưa nhận giọng nói, hãy gõ câu trả lời."
            else "Trên iPhone bản này chưa nhận giọng nói. Hãy nói to theo mẫu để luyện miệng.",
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.fillMaxWidth(),
        )
        if (allowTyping) {
            var typed by remember { mutableStateOf("") }
            val send = {
                val t = typed.trim()
                if (enabled && t.isNotEmpty()) { typed = ""; onResult(SpeechResult(t, listOf(t), 0L)) }
            }
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(top = 6.dp)) {
                OutlinedTextField(
                    typed, studyInput { typed = it }, Modifier.weight(1f), singleLine = true,
                    placeholder = { Text(stringResource(Res.string.type_placeholder)) },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(onSend = { send() }),
                )
                TextButton(onClick = send, enabled = enabled) { Text(stringResource(Res.string.send)) }
            }
        } else if (onUnavailable != null) {
            TextButton(onClick = onUnavailable, enabled = enabled) { Text("Bỏ qua") }
        }
    }
}

/** What a refused microphone prompt says. For a child it is addressed to the parent. */
internal fun micDeniedText(kid: Boolean): String =
    if (kid) "Bé cần micro để nói. Nhờ ba mẹ bấm micro rồi chọn Cho phép, hoặc bật micro trong cài đặt của máy nhé."
    else "Chưa có quyền micro nên chưa nói được. Bấm micro lần nữa và chọn Cho phép, hoặc bật micro trong cài đặt của máy."

/** The line shown when the microphone is blocked for the app, with a way to Android's settings page for it. */
@Composable
fun MicBlockedNotice() {
    val app = LocalApp.current
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth().padding(top = 4.dp)) {
        if (app.profile.age.isKid) Text(
            "Bé cần micro để nói. Nhờ ba mẹ bật micro cho bé nhé.",
            style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center, color = Bad,
        )
        Text(
            app.platform.micBlockedText,
            style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center, color = Bad,
        )
        TextButton(onClick = { app.platform.openAppSettings() }) { Text("Mở cài đặt") }
    }
}

fun youtube(videoId: String) = "https://www.youtube.com/watch?v=$videoId"

@Composable
fun VideoChip(label: String, url: String) {
    val app = LocalApp.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.clip(RoundedCornerShape(12.dp))
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp))
            .clickable { app.platform.openUrl(url) }.padding(horizontal = 12.dp, vertical = 8.dp),
    ) {
        Icon(Icons.Filled.PlayCircle, null, tint = Color(0xFFE53935))
        Spacer(Modifier.width(8.dp))
        Text(label, style = MaterialTheme.typography.bodyMedium)
    }
}

fun latencyText(ms: Long) = if (ms <= 0) "gõ phím" else fmtDecimal(ms / 1000.0, 1) + "s"

/**
 * The level filter of a course list. [initialised] turns true once the learner's level is loaded; until then [value]
 * is null, which also means "all levels", so a screen that must not draw "all levels" for a frame waits for it.
 */
data class LevelFilter(val initialised: Boolean, val value: String?)

/** The filter as one state. Starts on the learner's level once the profile is loaded; a choice made first is kept. */
@Composable
fun rememberLevelFilterState(): MutableState<LevelFilter> {
    val app = LocalApp.current
    val state = remember { mutableStateOf(LevelFilter(false, null)) }
    androidx.compose.runtime.LaunchedEffect(Unit) {
        val level = app.prefs.profile.first().level
        if (!state.value.initialised) state.value = LevelFilter(true, level)
    }
    return state
}

/**
 * Level filter for course lists. Starts on the learner's current level once the profile is loaded;
 * null means all levels, so lower levels stay one tap away.
 */
@Composable
fun rememberLevelFilter(): MutableState<String?> {
    val full = rememberLevelFilterState()
    return remember(full) {
        object : MutableState<String?> {
            override var value: String?
                get() = full.value.value
                set(v) { full.value = LevelFilter(true, v) }
            override fun component1(): String? = value
            override fun component2(): (String?) -> Unit = { value = it }
        }
    }
}

/**
 * Today as an epoch day, as state: it changes at local midnight, so anything keyed on it (a query window, a
 * suggestion) moves on without the screen being rebuilt. Re-checked at least every minute, so a phone that slept
 * through midnight or changed time zone catches up.
 */
@Composable
fun rememberToday(): Long {
    var day by remember { androidx.compose.runtime.mutableLongStateOf(com.hoangnm27.englishdaily.data.today()) }
    // Runs only while the screen is started: a phone in the pocket does not wake every minute, and the day is read at once when it starts.
    LaunchedWhileStarted {
        day = com.hoangnm27.englishdaily.data.today()
        while (true) {
            kotlinx.coroutines.delay(com.hoangnm27.englishdaily.data.millisToNextDay().coerceIn(1_000L, 60_000L))
            day = com.hoangnm27.englishdaily.data.today()
        }
    }
    return day
}

/**
 * Runs [block] while the lifecycle is at least STARTED: it starts again after each return to the front and is cancelled when
 * the app goes to the background, so a polling loop never runs for an app nobody is looking at. [block] reads the clock first,
 * so what it shows is current as soon as the app is back.
 */
@Composable
fun LaunchedWhileStarted(key: Any? = Unit, block: suspend kotlinx.coroutines.CoroutineScope.() -> Unit) {
    val lifecycle = androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle
    // The latest block runs on each start, without restarting the loop when the caller's lambda is rebuilt.
    val current by rememberUpdatedState(block)
    LaunchedEffect(lifecycle, key) {
        lifecycle.repeatOnLifecycle(androidx.lifecycle.Lifecycle.State.STARTED) { current() }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LevelChips(selected: String?, onSelect: (String?) -> Unit, counts: Map<String, Int> = emptyMap()) {
    // The filter starts on the learner's level; when this list has nothing at that level (a track with
    // no A1 items, say), show every level instead of an empty list.
    val empty = selected != null && counts.isNotEmpty() && (counts[selected] ?: 0) == 0
    androidx.compose.runtime.LaunchedEffect(empty) { if (empty) onSelect(null) }
    // One scrollable line instead of wrapping onto a second row.
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        androidx.compose.material3.FilterChip(selected == null, { onSelect(null) }, { Text(stringResource(Res.string.all_levels)) }, colors = appFilterChipColors())
        com.hoangnm27.englishdaily.data.Cefr.levels.forEach { l ->
            val n = counts[l]
            if (counts.isEmpty() || (n ?: 0) > 0) {
                androidx.compose.material3.FilterChip(selected == l, { onSelect(l) }, { Text(if (n != null) "$l ($n)" else l) }, colors = appFilterChipColors())
            }
        }
    }
}

/** A content list narrowed to the learner's tracks (ADR 0009), and the chips that switch to everything. */
class TrackView<T>(val items: List<T>, val chips: (@Composable () -> Unit)?)

/**
 * Lists show the learner's fields first. When some items are hidden, two chips let the learner see
 * every field; a learner who never chose a field (null) sees everything and no chips.
 */
@Composable
fun <T> trackView(all: List<T>, tracksOf: (T) -> List<String>): TrackView<T> {
    val app = LocalApp.current
    val profile by app.prefs.profile.collectAsState(initial = null)
    var showAll by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    val mine = com.hoangnm27.englishdaily.data.Tracks.filter(all, profile?.tracks, tracksOf)
    if (mine.size == all.size) return TrackView(all, null)
    return TrackView(if (showAll) all else mine) {
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            androidx.compose.material3.FilterChip(!showAll, { showAll = false }, { Text("Lĩnh vực của tôi (${mine.size})") }, colors = appFilterChipColors())
            androidx.compose.material3.FilterChip(showAll, { showAll = true }, { Text("Mọi lĩnh vực (${all.size})") }, colors = appFilterChipColors())
        }
    }
}

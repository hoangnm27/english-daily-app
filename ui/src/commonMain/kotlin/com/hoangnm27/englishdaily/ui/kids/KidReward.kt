package com.hoangnm27.englishdaily.ui.kids

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hoangnm27.englishdaily.data.Emoji
import com.hoangnm27.englishdaily.ui.PlatformBackHandler
import com.hoangnm27.englishdaily.ui.components.LocalApp
import com.hoangnm27.englishdaily.ui.theme.KidCoral
import com.hoangnm27.englishdaily.ui.theme.KidGrape
import com.hoangnm27.englishdaily.ui.theme.KidLeaf
import com.hoangnm27.englishdaily.ui.theme.KidSky
import com.hoangnm27.englishdaily.ui.theme.KidSun
import com.hoangnm27.englishdaily.ui.theme.KidTeal
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

/** One piece of confetti: where it starts (0..1 of the width, above the top), how it drifts and falls, its size and colour index. */
internal data class ConfettiDot(val x: Float, val y0: Float, val drift: Float, val fall: Float, val radius: Float, val color: Int, val phase: Float)

internal const val CONFETTI_COUNT = 24
private const val CONFETTI_MS = 1800

/** The confetti of the reward for sticker [code]: the same pieces every time for the same sticker, so a test can fix them. */
internal fun confettiDots(code: String, n: Int = CONFETTI_COUNT): List<ConfettiDot> {
    val rnd = Random(code.fold(7L) { h, c -> h * 31 + c.code })
    return List(n) {
        ConfettiDot(
            x = rnd.nextFloat(), y0 = -0.35f * rnd.nextFloat(), drift = (rnd.nextFloat() - 0.5f) * 0.2f,
            fall = 0.9f + rnd.nextFloat() * 0.6f, radius = 4f + rnd.nextFloat() * 5f, color = rnd.nextInt(6),
            phase = rnd.nextFloat() * (2 * PI.toFloat()),
        )
    }
}

private val confettiColors = listOf(KidCoral, KidSun, KidTeal, KidSky, KidGrape, KidLeaf)

/**
 * The sticker reward, drawn over the whole kids window (a sibling of the padded content, so the scrim also covers the system
 * bars; not a platform Dialog). Touches stop at the scrim, Back closes it like the button, and the content under it is hidden
 * from the screen reader by [KidsApp]. The sticker springs in, 24 confetti dots fall, the voice says "Well done!" once and the
 * phone gives a confirming tick. With reduce motion the sticker is simply there and nothing falls.
 */
@Composable
internal fun RewardOverlay(sticker: String, onDismiss: () -> Unit) {
    val app = LocalApp.current
    val reduce by app.platform.reduceMotion.collectAsState()
    val haptic = LocalHapticFeedback.current
    PlatformBackHandler(enabled = true, onBack = onDismiss)
    val scale = remember(sticker) { Animatable(if (reduce) 1f else 0f) }
    val fall = remember(sticker) { Animatable(0f) }
    val dots = remember(sticker) { confettiDots(sticker) }
    LaunchedEffect(sticker) {
        app.tts.speak("Well done!")
        haptic.performHapticFeedback(HapticFeedbackType.Confirm)
    }
    LaunchedEffect(sticker, reduce) {
        if (reduce) { scale.snapTo(1f); return@LaunchedEffect }
        scale.snapTo(0f)
        fall.snapTo(0f)
        // The confetti runs on its own clock while the sticker springs 0 -> about 1.15 -> 1.0.
        kotlinx.coroutines.coroutineScope {
            launch { fall.animateTo(1f, tween(CONFETTI_MS, easing = LinearEasing)) }
            scale.animateTo(1f, spring(dampingRatio = 0.5f, stiffness = 300f))
        }
    }
    Box(
        Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.6f)).pointerInput(Unit) { detectTapGestures { } },
        contentAlignment = Alignment.Center,
    ) {
        Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surface, modifier = Modifier.padding(32.dp)) {
            Column(Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    "Bé được nhãn dán mới!", style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
                )
                Text(
                    Emoji.of(sticker), fontSize = 96.sp, textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp).graphicsLayer { scaleX = scale.value; scaleY = scale.value },
                )
                Button(onClick = onDismiss, modifier = Modifier.fillMaxWidth().height(56.dp)) { Text("Tuyệt!", fontSize = 20.sp) }
            }
        }
        if (!reduce) Canvas(Modifier.fillMaxSize()) {
            val p = fall.value
            if (p <= 0f || p >= 1f) return@Canvas
            val alpha = if (p > 0.8f) (1f - p) / 0.2f else 1f
            dots.forEach { d ->
                val x = (d.x + d.drift * p) * size.width + 14f * sin(d.phase + p * 9f)
                val y = (d.y0 + d.fall * p * 1.3f) * size.height
                drawCircle(confettiColors[d.color].copy(alpha = alpha), radius = d.radius * density, center = Offset(x, y))
            }
        }
    }
}

package com.hoangnm27.englishdaily.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import platform.UIKit.UIApplication

// iOS has no system back button; leaving a lesson goes through the screen's own close button and its exit guard.
@Composable
actual fun PlatformBackHandler(enabled: Boolean, onBack: () -> Unit) {}

private var keepOnCount = 0

@Composable
actual fun KeepScreenOn() {
    DisposableEffect(Unit) {
        keepOnCount++
        UIApplication.sharedApplication.idleTimerDisabled = true
        onDispose {
            keepOnCount = (keepOnCount - 1).coerceAtLeast(0)
            if (keepOnCount == 0) UIApplication.sharedApplication.idleTimerDisabled = false
        }
    }
}

@Composable
actual fun screenHeightDp(): Int {
    val size = androidx.compose.ui.platform.LocalWindowInfo.current.containerSize
    val density = androidx.compose.ui.platform.LocalDensity.current.density
    return (size.height / density).toInt()
}

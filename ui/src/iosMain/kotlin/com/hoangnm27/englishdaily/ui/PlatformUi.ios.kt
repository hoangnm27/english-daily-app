package com.hoangnm27.englishdaily.ui

import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.backhandler.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import platform.UIKit.UIApplication

// The iOS left-edge swipe is the back gesture: a lesson in progress asks before leaving, as on Android.
@Composable
@OptIn(ExperimentalComposeUiApi::class)
actual fun PlatformBackHandler(enabled: Boolean, onBack: () -> Unit) {
    // The iOS edge swipe arrives here once the view controller enables the back gesture (MainViewController).
    BackHandler(enabled, onBack)
}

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

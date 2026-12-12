package com.hoangnm27.englishdaily.ui

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalView

@Composable
actual fun PlatformBackHandler(enabled: Boolean, onBack: () -> Unit) = BackHandler(enabled, onBack)

private var keepOnCount = 0

@Composable
actual fun KeepScreenOn() {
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

@Composable
actual fun screenHeightDp(): Int = androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp

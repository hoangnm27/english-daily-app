package com.hoangnm27.englishdaily.ui

import androidx.compose.runtime.Composable

/** Handles the system back gesture while [enabled]. Android: the back button and gesture. iOS: nothing to catch. */
@Composable
expect fun PlatformBackHandler(enabled: Boolean, onBack: () -> Unit)

/** Keeps the screen on while composed. Counted, so the next lesson opening first does not lose the flag. */
@Composable
expect fun KeepScreenOn()

/** Height of the screen in dp, as Android's Configuration.screenHeightDp reports it. */
@Composable
expect fun screenHeightDp(): Int

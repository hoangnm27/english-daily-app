package com.hoangnm27.englishdaily.ui

import androidx.navigation.compose.composable
import com.hoangnm27.englishdaily.ui.screens.PronLabScreen

/** Routes only the Android app has: the on-device AI tutor and Phòng phát âm (ONNX phoneme model). */
val androidRoutes: ExtraRoutes = { go, back ->
    tutorRoute(go, back)
    screen("pronlab") { PronLabScreen(back) }
}

/** The kids app's extra screen on Android: Phòng phát âm, behind the tile that shows once its model is downloaded. */
val androidKidsRoutes: ExtraRoutes = { _, back ->
    composable("k/pronlab") { PronLabScreen(back) }
}

package com.hoangnm27.englishdaily.ui

import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import androidx.savedstate.read
import com.hoangnm27.englishdaily.ui.screens.PronLabScreen
import com.hoangnm27.englishdaily.ui.screens.TutorScreen

/** Routes only the Android app has: the on-device AI tutor and Phòng phát âm (ONNX phoneme model). */
val androidRoutes: ExtraRoutes = { go, back ->
    composable(
        "tutor?persona={persona}",
        arguments = listOf(navArgument("persona") { nullable = true; defaultValue = null }),
    ) { e -> TutorScreen(back, go, e.arguments?.read { getStringOrNull("persona") }) }
    composable("pronlab") { PronLabScreen(back) }
}

/** The kids app's extra screen on Android: Phòng phát âm, behind the tile that shows once its model is downloaded. */
val androidKidsRoutes: ExtraRoutes = { _, back ->
    composable("k/pronlab") { PronLabScreen(back) }
}

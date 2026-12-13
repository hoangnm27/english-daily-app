package com.hoangnm27.englishdaily.ui

import androidx.navigation.NavGraphBuilder
import androidx.navigation.navArgument
import androidx.savedstate.read
import com.hoangnm27.englishdaily.ui.screens.TutorScreen

/** The AI tutor route ("tutor" or "tutor?persona=<id>"), registered by the platforms that have a tutor (see [Features]). */
fun NavGraphBuilder.tutorRoute(go: (String) -> Unit, back: () -> Unit) {
    screen(
        "tutor?persona={persona}",
        arguments = listOf(navArgument("persona") { nullable = true; defaultValue = null }),
    ) { e -> TutorScreen(back, go, e.arguments?.read { getStringOrNull("persona") }) }
}

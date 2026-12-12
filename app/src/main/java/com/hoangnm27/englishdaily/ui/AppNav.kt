package com.hoangnm27.englishdaily.ui

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.InsertChart
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.hoangnm27.englishdaily.ui.screens.CheckScreen
import com.hoangnm27.englishdaily.ui.screens.EmailListScreen
import com.hoangnm27.englishdaily.ui.screens.EmailScreen
import com.hoangnm27.englishdaily.ui.screens.ErrorReviewScreen
import com.hoangnm27.englishdaily.ui.screens.GlobalLessonScreen
import com.hoangnm27.englishdaily.ui.screens.ViEnScreen
import com.hoangnm27.englishdaily.ui.screens.AccentsScreen
import com.hoangnm27.englishdaily.ui.screens.PersonaListScreen
import com.hoangnm27.englishdaily.ui.screens.PersonaScreen
import com.hoangnm27.englishdaily.ui.screens.GlobalListScreen
import com.hoangnm27.englishdaily.ui.screens.GrammarListScreen
import com.hoangnm27.englishdaily.ui.screens.GrammarLessonScreen
import com.hoangnm27.englishdaily.ui.screens.HomeScreen
import com.hoangnm27.englishdaily.ui.screens.IpaListScreen
import com.hoangnm27.englishdaily.ui.screens.IpaSoundScreen
import com.hoangnm27.englishdaily.ui.screens.LearnScreen
import com.hoangnm27.englishdaily.ui.screens.ListeningListScreen
import com.hoangnm27.englishdaily.ui.screens.DictationScreen
import com.hoangnm27.englishdaily.ui.screens.OnboardingScreen
import com.hoangnm27.englishdaily.ui.screens.LevelTestScreen
import com.hoangnm27.englishdaily.ui.screens.PracticeScreen
import com.hoangnm27.englishdaily.ui.screens.ProgressScreen
import com.hoangnm27.englishdaily.ui.screens.QuickScreen
import com.hoangnm27.englishdaily.ui.screens.RoleplayListScreen
import com.hoangnm27.englishdaily.ui.screens.RoleplayScreen
import com.hoangnm27.englishdaily.ui.screens.SettingsScreen
import com.hoangnm27.englishdaily.ui.screens.ShadowListScreen
import com.hoangnm27.englishdaily.ui.screens.ShadowScreen
import com.hoangnm27.englishdaily.ui.screens.SourcesScreen
import com.hoangnm27.englishdaily.ui.screens.StoryListScreen
import com.hoangnm27.englishdaily.ui.screens.StoryScreen
import com.hoangnm27.englishdaily.ui.screens.TutorScreen
import com.hoangnm27.englishdaily.ui.screens.VocabSessionScreen
import com.hoangnm27.englishdaily.ui.screens.VocabTopicScreen
import com.hoangnm27.englishdaily.ui.screens.VocabTopicsScreen

private data class Tab(val route: String, val label: String, val icon: ImageVector)

private val tabs = listOf(
    Tab("home", "Hôm nay", Icons.Filled.Home),
    Tab("learn", "Lộ trình", Icons.AutoMirrored.Filled.MenuBook),
    Tab("practice", "Luyện tập", Icons.Filled.RecordVoiceOver),
    Tab("progress", "Tiến bộ", Icons.Filled.InsertChart),
)

/** The four bottom-bar destinations. Screens move between them only through [LocalTabNavigator]. */
internal val tabRoutes = setOf("home", "learn", "practice", "progress")

/**
 * Opens a tab the way the bottom bar does: one entry per tab, each keeping its own state.
 * Anchored on "home", which is on the stack in every session once onboarding is over. The graph's
 * start destination is not: when the app starts on "onboarding", that entry is popped, and a popUpTo
 * on it popped nothing, so tabs piled up and Back walked back through them.
 */
internal fun NavHostController.navigateTab(route: String) {
    navigate(route) {
        popUpTo("home") { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

/** Switches to one of [tabRoutes] from inside a screen. */
val LocalTabNavigator = staticCompositionLocalOf<(String) -> Unit> { {} }

@Composable
fun AppNav(startOnboarding: Boolean) {
    val nav = rememberNavController()
    val entry by nav.currentBackStackEntryAsState()
    val route = entry?.destination?.route
    val showBar = tabs.any { it.route == route }
    Scaffold(
        bottomBar = {
            if (showBar) NavigationBar {
                tabs.forEach { t ->
                    NavigationBarItem(
                        selected = route == t.route,
                        onClick = { nav.navigateTab(t.route) },
                        // The label already names the tab; a description too made TalkBack read it twice.
                        icon = { Icon(t.icon, null) },
                        label = { Text(t.label) },
                    )
                }
            }
        },
    ) { pad ->
        CompositionLocalProvider(LocalTabNavigator provides { r: String -> nav.navigateTab(r) }) {
            NavHost(nav, startDestination = if (startOnboarding) "onboarding" else "home", modifier = Modifier.padding(bottom = if (showBar) pad.calculateBottomPadding() else androidx.compose.ui.unit.Dp(0f))) {
                graph(nav)
            }
        }
    }
}

private fun androidx.navigation.NavGraphBuilder.graph(nav: NavHostController) {
    val back: () -> Unit = { nav.popBackStack() }
    val go: (String) -> Unit = { nav.navigate(it) }
    // From a lesson's completion screen to the next lesson of the plan: Home stays under it, so Back returns Home.
    val goNext: (String) -> Unit = { nav.navigate(it) { popUpTo("home") } }

    composable("onboarding") {
        OnboardingScreen(onDone = { nav.navigate("test/placement") { popUpTo("onboarding") { inclusive = true } } })
    }
    composable("test/{kind}") { e ->
        val kind = e.arguments?.getString("kind") ?: "placement"
        LevelTestScreen(kind = kind, onDone = {
            nav.navigate("home") { popUpTo(nav.graph.id) { inclusive = true } }
        })
    }
    composable("home") { HomeScreen(go) }
    composable("learn") { LearnScreen(go) }
    composable("practice") { PracticeScreen(go) }
    composable("progress") { ProgressScreen(go) }
    composable("settings") { SettingsScreen(back, go) }
    composable("sources") { SourcesScreen(back) }

    composable("ipa") { IpaListScreen(back, go) }
    composable("ipa/{id}") { e -> IpaSoundScreen(e.arguments?.getString("id")!!, back, go, goNext) }
    composable("grammar") { GrammarListScreen(back, go) }
    composable("grammar/{id}") { e -> GrammarLessonScreen(e.arguments?.getString("id")!!, back, goNext) }
    composable("vocab") { VocabTopicsScreen(back, go) }
    composable("vocab/session") { VocabSessionScreen(back, goNext) }
    composable("vocab/topic/{id}") { e -> VocabTopicScreen(e.arguments?.getString("id")!!, back) }
    composable("listen") { ListeningListScreen(back, go) }
    composable("listen/{id}") { e -> DictationScreen(e.arguments?.getString("id")!!, back, goNext) }
    composable("shadow") { ShadowListScreen(back, go) }
    composable("shadow/{id}") { e -> ShadowScreen(e.arguments?.getString("id")!!, back, goNext) }
    composable("roleplay") { RoleplayListScreen(back, go) }
    composable("roleplay/{id}") { e -> RoleplayScreen(e.arguments?.getString("id")!!, back, goNext) }
    composable("story") { StoryListScreen(back, go) }
    composable("story/{id}") { e -> StoryScreen(e.arguments?.getString("id")!!, back, goNext) }
    composable("quick") { QuickScreen(back, goNext) }
    composable("email") { EmailListScreen(back, go) }
    composable("email/{id}") { e -> EmailScreen(e.arguments?.getString("id")!!, back) }
    composable("global") { GlobalListScreen(back, go) }
    composable("vien") { ViEnScreen(back, goNext) }
    composable("accents") { AccentsScreen(back) }
    composable("global/{id}") { e -> GlobalLessonScreen(e.arguments?.getString("id")!!, back, go) }
    composable(
        "tutor?persona={persona}",
        arguments = listOf(androidx.navigation.navArgument("persona") { nullable = true; defaultValue = null }),
    ) { e -> TutorScreen(back, go, e.arguments?.getString("persona")) }
    composable("personas") { PersonaListScreen(back, go) }
    composable("persona/{id}") { e -> PersonaScreen(e.arguments?.getString("id")!!, back, go) }
    composable("check") { CheckScreen(back, goNext) }
    composable("errors") { ErrorReviewScreen(back, goNext) }
    composable("pronlab") { com.hoangnm27.englishdaily.ui.screens.PronLabScreen(back) }
    composable("profiles") { com.hoangnm27.englishdaily.ui.screens.ProfilesScreen(back) }
}

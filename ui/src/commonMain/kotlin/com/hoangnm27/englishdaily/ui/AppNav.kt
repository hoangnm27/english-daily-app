package com.hoangnm27.englishdaily.ui

import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.SnackbarHostState
import com.hoangnm27.englishdaily.ui.components.AppSnackbarHost
import com.hoangnm27.englishdaily.ui.components.LocalEntryId
import com.hoangnm27.englishdaily.ui.components.LocalSnackbar
import com.hoangnm27.englishdaily.ui.components.LocalTopEntryId
import com.hoangnm27.englishdaily.ui.components.SnackbarPoster
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.text.style.TextOverflow
import androidx.navigation.NavBackStackEntry
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.collectAsState
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.systemBars
import androidx.compose.material3.Surface
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import com.hoangnm27.englishdaily.ui.platform.Features
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.InsertChart
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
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
import com.hoangnm27.englishdaily.ui.screens.SettingsExtras
import androidx.savedstate.read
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
val tabRoutes = setOf("home", "learn", "practice", "progress")

/**
 * Opens a tab the way the bottom bar does: one entry per tab, each keeping its own state.
 * Anchored on "home", which is on the stack in every session once onboarding is over. The graph's
 * start destination is not: when the app starts on "onboarding", that entry is popped, and a popUpTo
 * on it popped nothing, so tabs piled up and Back walked back through them.
 */
fun NavHostController.navigateTab(route: String) {
    navigate(route) {
        popUpTo("home") { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

/** Switches to one of [tabRoutes] from inside a screen. */
val LocalTabNavigator = staticCompositionLocalOf<(String) -> Unit> { {} }

/**
 * Routes only one platform has, added by the platform: on Android the AI tutor ("tutor?persona=...") and Phòng phát
 * âm ("pronlab"). [go] opens a route, [back] pops one.
 */
typealias ExtraRoutes = androidx.navigation.NavGraphBuilder.(go: (String) -> Unit, back: () -> Unit) -> Unit

/**
 * A route the platform can open. A plan task or link may name the AI tutor or Phòng phát âm, which only Android has;
 * elsewhere they open the nearest shared drill (Hỏi nhanh, IPA 44 âm) instead of a missing destination.
 */
fun routeFor(route: String, f: Features): String = when {
    (route == "tutor" || route.startsWith("tutor?")) && !f.tutor -> "quick"
    route == "pronlab" && !f.pronLab -> "ipa"
    else -> route
}

@Composable
fun AppNav(startOnboarding: Boolean, settingsExtras: SettingsExtras = SettingsExtras.None, extraRoutes: ExtraRoutes = { _, _ -> }) {
    val nav = rememberNavController()
    val features = com.hoangnm27.englishdaily.ui.components.LocalApp.current.platform.features
    val entry by nav.currentBackStackEntryAsState()
    val route = entry?.destination?.route
    // The bar's height and the rail's width as laid out, in px (0 = not measured yet). They grow with the font scale, so
    // tab roots reserve what the bar really covers; the 80 dp constants only stand in for the first frames.
    var barHeightPx by remember { mutableIntStateOf(0) }
    var railWidthPx by remember { mutableIntStateOf(0) }
    val motion = rememberSaveable(saver = NavMotion.Saver) { NavMotion() }
    val reduce by com.hoangnm27.englishdaily.ui.components.LocalApp.current.platform.reduceMotion.collectAsState()
    val showBar = tabs.any { it.route == route }
    // One snackbar for the whole app (v3.20.0 plan, item 7); the message in view goes when the route changes.
    val snackScope = androidx.compose.runtime.rememberCoroutineScope()
    val snackbar = remember { SnackbarPoster(SnackbarHostState(), snackScope) }
    androidx.compose.runtime.LaunchedEffect(route) { snackbar.dismiss() }
    // One NavHost in a fixed place for every width, filling the window at all times: a rotation or a Split View resize
    // only adds or removes the bar and the rail, so the screen on top keeps its state (v3.15.0 plan, R1-1). The bar and
    // the rail are drawn over it and fade in and out, so no screen changes size when they come or go (v3.18.0 plan).
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val cls = widthClass(maxWidth)
            val rail = navKind(cls) == NavKind.Rail
            val layoutDirection = LocalLayoutDirection.current
            val bottomInset = WindowInsets.systemBars.only(WindowInsetsSides.Bottom).asPaddingValues().calculateBottomPadding()
            val startInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Start).asPaddingValues()
            val startInset = if (layoutDirection == LayoutDirection.Ltr) startInsets.calculateLeftPadding(layoutDirection)
            else startInsets.calculateRightPadding(layoutDirection)
            val density = LocalDensity.current
            val measuredBar = if (barHeightPx > 0) with(density) { barHeightPx.toDp() } else null
            val measuredRail = if (railWidthPx > 0) with(density) { railWidthPx.toDp() } else null
            CompositionLocalProvider(
                LocalWidthClass provides cls,
                LocalBarInset provides barInsetFor(navKind(cls), bottomInset, startInset, measuredBar, measuredRail),
                LocalTabNavigator provides { r: String -> nav.navigateTab(r) },
                LocalSnackbar provides snackbar,
                LocalTopEntryId provides entry?.id,
                com.hoangnm27.englishdaily.ui.components.LocalOpenSpeechSettings provides { nav.navigate("settings") },
            ) {
                NavHost(
                    nav, startDestination = if (startOnboarding) "onboarding" else "home",
                    modifier = Modifier.fillMaxSize(),
                    // One rule for all four, so the enter and the exit of a change agree (v3.18.0 plan).
                    enterTransition = { enterFor(kindOf(motion, pop = false, reduce)) },
                    exitTransition = { exitFor(kindOf(motion, pop = false, reduce)) },
                    popEnterTransition = { enterFor(kindOf(motion, pop = true, reduce)) },
                    popExitTransition = { exitFor(kindOf(motion, pop = true, reduce)) },
                ) {
                    graph(nav, motion, settingsExtras, features)
                    extraRoutes({ r: String -> nav.navigate(r) }, { nav.popBackStack() })
                }
                // Out fast when a transition starts, in after it has mostly run, so the bar never sits over an
                // incoming lesson's docked action bar.
                AnimatedVisibility(
                    visible = !rail && showBar,
                    modifier = Modifier.align(Alignment.BottomCenter),
                    enter = fadeIn(tween(BAR_FADE_IN_MS, delayMillis = BAR_FADE_IN_DELAY_MS)),
                    exit = fadeOut(tween(BAR_FADE_OUT_MS)),
                ) {
                    NavigationBar(Modifier.onSizeChanged { barHeightPx = it.height }) {
                        tabs.forEach { t ->
                            NavigationBarItem(
                                selected = route == t.route,
                                onClick = { nav.navigateTab(t.route) },
                                // The label already names the tab; a description too made TalkBack read it twice.
                                icon = { Icon(t.icon, null) },
                                label = { BarLabel(t.label) },
                            )
                        }
                    }
                }
                AnimatedVisibility(
                    visible = rail && showBar,
                    modifier = Modifier.align(Alignment.CenterStart),
                    enter = fadeIn(tween(BAR_FADE_IN_MS, delayMillis = BAR_FADE_IN_DELAY_MS)),
                    exit = fadeOut(tween(BAR_FADE_OUT_MS)),
                ) {
                    NavigationRail(
                        modifier = Modifier.fillMaxHeight().onSizeChanged { railWidthPx = it.width },
                        windowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Start + WindowInsetsSides.Vertical),
                    ) {
                        Spacer(Modifier.weight(1f))
                        tabs.forEach { t ->
                            NavigationRailItem(
                                selected = route == t.route,
                                onClick = { nav.navigateTab(t.route) },
                                icon = { Icon(t.icon, null) },
                                label = { BarLabel(t.label) },
                            )
                        }
                        Spacer(Modifier.weight(1f))
                    }
                }
                // On a tab root no Scaffold owns a snackbar host, so the message is drawn here, above the bar (or beside the rail).
                if (showBar) {
                    val inset = LocalBarInset.current
                    AppSnackbarHost(
                        Modifier.align(Alignment.BottomCenter).padding(start = inset.start, bottom = inset.bottom)
                            .then(if (rail) Modifier.navigationBarsPadding() else Modifier),
                    )
                }
            }
        }
    }
}

/** A tab label on one line: it never wraps, and it grows with the system font only up to [BAR_LABEL_MAX_FONT_SCALE]. */
@Composable
private fun BarLabel(text: String) {
    val d = LocalDensity.current
    CompositionLocalProvider(LocalDensity provides Density(d.density, barLabelFontScale(d.fontScale))) {
        Text(text, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
    }
}

/** The bar and the rail fade out in 100 ms when a transition starts and in over 150 ms after a 150 ms delay. */
const val BAR_FADE_OUT_MS = 100
const val BAR_FADE_IN_MS = 150
const val BAR_FADE_IN_DELAY_MS = 150

private fun AnimatedContentTransitionScope<NavBackStackEntry>.kindOf(motion: NavMotion, pop: Boolean, reduce: Boolean): TransitionKind =
    transitionKind(
        initialState.destination.route, targetState.destination.route, pop,
        isNextLesson(initialState.id, targetState.id, motion.nextLessonEntryId), reduce,
    )

/** A destination that tells its screen which back-stack entry it is, so only the top one draws the snackbar. */
fun androidx.navigation.NavGraphBuilder.screen(
    route: String,
    arguments: List<androidx.navigation.NamedNavArgument> = emptyList(),
    content: @Composable (NavBackStackEntry) -> Unit,
) = composable(route, arguments = arguments) { e -> CompositionLocalProvider(LocalEntryId provides e.id) { content(e) } }

private fun androidx.navigation.NavGraphBuilder.graph(nav: NavHostController, motion: NavMotion, settingsExtras: SettingsExtras, features: Features) {
    val back: () -> Unit = { nav.popBackStack() }
    val go: (String) -> Unit = { nav.navigate(routeFor(it, features)) }
    // From a lesson's completion screen to the next lesson of the plan: Home stays under it, so Back returns Home.
    // The entry it creates is remembered, so the change into it (and back out of it) is a fade, not a slide.
    val goNext: (String) -> Unit = { nav.navigate(routeFor(it, features)) { popUpTo("home") }; motion.nextLessonEntryId = nav.currentBackStackEntry?.id }

    screen("onboarding") {
        OnboardingScreen(onDone = { nav.navigate("test/placement") { popUpTo("onboarding") { inclusive = true } } })
    }
    screen("test/{kind}") { e ->
        val kind = e.arguments?.read { getStringOrNull("kind") } ?: "placement"
        val toHome = { nav.navigate("home") { popUpTo(nav.graph.id) { inclusive = true } }; Unit }
        // A weekly test or a retake opened from a screen goes back to it; the first test, reached from onboarding, has
        // nothing under it, and Home (which offers the test again) is where leaving it lands.
        LevelTestScreen(kind = kind, onBack = { if (nav.previousBackStackEntry != null) nav.popBackStack() else toHome() }, onDone = toHome)
    }
    screen("home") { HomeScreen(go) }
    screen("learn") { LearnScreen(go) }
    screen("practice") { PracticeScreen(go) }
    screen("progress") { ProgressScreen(go) }
    screen("settings") { SettingsScreen(back, go, settingsExtras) }
    screen("sources") { SourcesScreen(back) }

    screen("ipa") { IpaListScreen(back, go) }
    screen("ipa/{id}") { e -> IpaSoundScreen(e.arguments?.read { getStringOrNull("id") }!!, back, go, goNext) }
    screen("grammar") { GrammarListScreen(back, go) }
    screen("grammar/{id}") { e -> GrammarLessonScreen(e.arguments?.read { getStringOrNull("id") }!!, back, goNext) }
    screen("vocab") { VocabTopicsScreen(back, go) }
    screen("vocab/session") { VocabSessionScreen(back, goNext) }
    screen("vocab/topic/{id}") { e -> VocabTopicScreen(e.arguments?.read { getStringOrNull("id") }!!, back) }
    screen("listen") { ListeningListScreen(back, go) }
    screen("listen/{id}") { e -> DictationScreen(e.arguments?.read { getStringOrNull("id") }!!, back, goNext) }
    screen("shadow") { ShadowListScreen(back, go) }
    screen("shadow/{id}") { e -> ShadowScreen(e.arguments?.read { getStringOrNull("id") }!!, back, goNext) }
    screen("roleplay") { RoleplayListScreen(back, go) }
    screen("roleplay/{id}") { e -> RoleplayScreen(e.arguments?.read { getStringOrNull("id") }!!, back, goNext) }
    screen("story") { StoryListScreen(back, go) }
    screen("story/{id}") { e -> StoryScreen(e.arguments?.read { getStringOrNull("id") }!!, back, goNext) }
    screen("quick") { QuickScreen(back, goNext) }
    screen("email") { EmailListScreen(back, go) }
    screen("email/{id}") { e -> EmailScreen(e.arguments?.read { getStringOrNull("id") }!!, back) }
    screen("global") { GlobalListScreen(back, go) }
    screen("vien") { ViEnScreen(back, goNext) }
    screen("accents") { AccentsScreen(back) }
    screen("global/{id}") { e -> GlobalLessonScreen(e.arguments?.read { getStringOrNull("id") }!!, back, go) }
    screen("personas") { PersonaListScreen(back, go) }
    screen("persona/{id}") { e -> PersonaScreen(e.arguments?.read { getStringOrNull("id") }!!, back, go) }
    screen("check") { CheckScreen(back, goNext) }
    screen("errors") { ErrorReviewScreen(back, goNext) }
    screen("profiles") { com.hoangnm27.englishdaily.ui.screens.ProfilesScreen(back) }
}

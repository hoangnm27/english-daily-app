package com.hoangnm27.englishdaily.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Guards against the easy mistakes of the adaptive layout (docs/plans/v3.15.0-adaptive-layout.md). The rotate and
 * resize checks mid-lesson on the emulator and the iPad are the real proof.
 */
class AdaptiveSourceTest {
    private val root = File("src/commonMain/kotlin/com/hoangnm27/englishdaily/ui")
    private fun read(path: String): String = File(root, path).readText().also { assertTrue("$path is empty", it.isNotBlank()) }
    private fun code(path: String): String = read(path).lines().filterNot {
        it.trimStart().let { t -> t.startsWith("//") || t.startsWith("*") || t.startsWith("/*") }
    }.joinToString("\n")

    @Test fun oneNavHostFillsTheWindowAndTheBarsAreDrawnOverIt() {
        val nav = code("AppNav.kt")
        assertEquals("NavHost( calls", 1, Regex("""\bNavHost\(""").findAll(nav).count())
        assertFalse("a Scaffold would reserve space for the bar again", Regex("""\bScaffold\(""").containsMatchIn(nav))
        assertFalse("the rail is no longer a Row sibling of the NavHost", "Row(Modifier.fillMaxSize())" in nav)
        val box = nav.indexOf("BoxWithConstraints(Modifier.fillMaxSize())")
        val host = nav.indexOf("NavHost(")
        assertTrue("NavHost is not inside the Box", box in 0 until host)
        // The NavHost call ends where its graph builder starts; it takes no padding and no weight.
        val call = nav.substring(host, nav.indexOf("graph(nav", host))
        assertTrue("NavHost does not fill the window", "Modifier.fillMaxSize()" in call)
        assertFalse("NavHost is padded", ".padding(" in call)
        assertFalse("NavHost shares its width", ".weight(" in call)
        assertFalse("a composable lambda holds the NavHost", Regex("""@Composable\s*\{""").containsMatchIn(nav))
        assertTrue("NavigationRail(" in nav)
        assertTrue("NavigationBar {" in nav || "NavigationBar(" in nav)
        assertTrue("bar aligned bottom", "Modifier.align(Alignment.BottomCenter)" in nav)
        assertTrue("rail aligned start", "Modifier.align(Alignment.CenterStart)" in nav)
        assertEquals("the bar and the rail fade", 2, Regex("""AnimatedVisibility\(""").findAll(nav).count())
        assertTrue("LocalBarInset is provided from the width class", "LocalBarInset provides barInsetFor(navKind(cls)" in nav)
    }

    @Test fun tabsUseTheSafeAreaNotTheStatusBar() {
        listOf("screens/HomeTab.kt", "screens/PracticeTab.kt", "screens/RoadmapTab.kt", "screens/ProgressTab.kt").forEach { f ->
            val text = code(f)
            assertFalse("$f still uses statusBarsPadding", "statusBarsPadding" in text)
            assertTrue("$f does not use tabInsets", "tabInsets()" in text)
            assertTrue("$f does not use tabPadding", "tabPadding(" in text)
        }
        assertTrue("HomeSkeleton", Regex("""fun HomeSkeleton\(\)[\s\S]*?tabInsets\(\)""").containsMatchIn(code("screens/HomeTab.kt")))
        assertTrue("tabInsets is not safeDrawing", "safeDrawing" in code("Adaptive.kt"))
        val adaptive = code("Adaptive.kt")
        assertTrue("the rail's space is the tab roots' start inset", Regex("""fun Modifier\.tabInsets\(\)[\s\S]*?padding\(start = LocalBarInset\.current\.start\)""").containsMatchIn(adaptive))
        assertTrue("the bar's space is in tabPadding", "tabBottomPadding(kind, safeBottom, LocalBarInset.current)" in adaptive)
    }

    @Test fun readingFramesUseReadingMax() {
        assertTrue("Screen", Regex("""fun Screen\([\s\S]*?ReadingMax""").containsMatchIn(code("components/Common.kt")))
        val lesson = code("components/Lesson.kt")
        listOf("fun LessonScaffold(", "fun LessonActions(", "fun FeedbackPanel(", "fun LessonComplete(").forEach { f ->
            val start = lesson.indexOf(f)
            assertTrue("$f missing", start >= 0)
            val next = lesson.indexOf("\nfun ", start + 1).let { if (it < 0) lesson.length else it }
            assertTrue("$f does not use ReadingMax", "ReadingMax" in lesson.substring(start, next))
        }
        assertTrue("Onboarding", "ReadingMax" in code("screens/Onboarding.kt"))
    }

    @Test fun speechHintOnlyWithSettingsAndAPack() {
        val common = code("components/Common.kt")
        assertTrue(Regex("""missHint && openSettings != null && app\.platform\.canDownloadSpeechPack""").containsMatchIn(common))
        assertTrue("default must be null", "LocalOpenSpeechSettings = androidx.compose.runtime.compositionLocalOf<(() -> Unit)?> { null }" in common)
        assertTrue("AppNav provides it", "LocalOpenSpeechSettings provides" in code("AppNav.kt"))
    }

    @Test fun allFourTransitionLambdasUseTheOneRuleAndNextLessonRecordsItsEntry() {
        val nav = code("AppNav.kt")
        listOf("enterTransition", "exitTransition", "popEnterTransition", "popExitTransition").forEach {
            assertTrue("$it is not set on the NavHost", Regex("""\b$it = \{ (enterFor|exitFor)\(kindOf\(motion, pop = (true|false), reduce\)\) \}""").containsMatchIn(nav))
        }
        assertTrue("goNext does not record its entry", Regex("""val goNext[^\n]*motion\.nextLessonEntryId = nav\.currentBackStackEntry\?\.id""").containsMatchIn(nav))
        assertTrue("the rule reads the reduce-motion flow", "platform.reduceMotion.collectAsState()" in nav)
    }

    @Test fun reduceMotionDefaultsToAFalseFlowAndIosObservesTheSystem() {
        val services = code("platform/Services.kt")
        assertTrue("default flow", "val reduceMotion: StateFlow<Boolean> get() = NoReduceMotion" in services)
        val ios = File("src/iosMain/kotlin/com/hoangnm27/englishdaily/ios/IosPlatform.kt").readText()
        assertTrue("iOS observes the notification", "UIAccessibilityReduceMotionStatusDidChangeNotification" in ios)
        assertTrue("iOS reads the setting", "UIAccessibilityIsReduceMotionEnabled()" in ios)
    }

    @Test fun nextLessonIdSurvivesRotation() {
        assertTrue("NavMotion is not saved", "rememberSaveable(saver = NavMotion.Saver) { NavMotion() }" in code("AppNav.kt"))
    }

    @Test fun howToStateLivesAtScreenScopeNotInALazyItem() {
        val card = code("components/HowTo.kt")
        val holder = card.substringAfter("fun rememberHowTo(").substringBefore("fun HowToCard(")
        assertTrue("one-shot read is not saveable", "rememberSaveable(key) { mutableStateOf<Int?>(null) }" in holder)
        assertTrue("open is not saved", "var open by rememberSaveable(key)" in holder)
        assertTrue("mark-seen is not in rememberHowTo", "DisposableEffect(key)" in holder && "markHowToSeen" in holder)
        assertTrue("HowToCard must not own effects", "DisposableEffect" !in card.substringAfter("fun HowToCard("))
        listOf("Study", "Listening", "Speaking", "Pronunciation", "Email", "Global").forEach { f ->
            val text = code("screens/$f.kt")
            Regex("""val howTo = rememberHowTo\("(\w+)"\)""").findAll(text).forEach { m ->
                val after = text.substring(m.range.last)
                val key = m.groupValues[1]
                assertTrue("$f: HowToCard($key) is missing", "HowToCard(howTo," in after)
                assertTrue("$f: rememberHowTo must come before the LazyColumn", after.indexOf("LazyColumn(") > 0)
            }
        }
        listOf("grammar", "listen", "story", "ipa", "shadow", "email", "global").forEach { k ->
            assertEquals("rememberHowTo(\"$k\") calls", 1, UI_FILES.sumOf { Regex("""rememberHowTo\("$k"\)""").findAll(code(it)).count() })
        }
    }

    @Test fun listsStartUnloadedSoNoFrameReadsZeroOfN() {
        listOf("Study", "Listening", "Speaking", "Pronunciation", "Email", "Global").forEach { f ->
            val text = code("screens/$f.kt")
            assertTrue("$f still starts its lessons with an empty list", "lessons.collectAsState(initial = emptyList())" !in text)
        }
        assertTrue("IPA profile starts null", "prefs.profile.collectAsState(initial = null)" in code("screens/Pronunciation.kt"))
    }

    private val UI_FILES = listOf("Study", "Listening", "Speaking", "Pronunciation", "Email", "Global").map { "screens/$it.kt" }

    @Test fun barAndRailAreMeasuredAndLabelsStayOnOneLine() {
        val nav = code("AppNav.kt")
        assertTrue("bar height is not measured", "NavigationBar(Modifier.onSizeChanged { barHeightPx = it.height })" in nav)
        assertTrue("rail width is not measured", ".onSizeChanged { railWidthPx = it.width }" in nav)
        assertTrue("measured sizes do not reach LocalBarInset", "barInsetFor(navKind(cls), bottomInset, startInset, measuredBar, measuredRail)" in nav)
        assertEquals("every tab label goes through BarLabel", 2, Regex("""label = \{ BarLabel\(t\.label\) \}""").findAll(nav).count())
        val label = nav.substringAfter("private fun BarLabel(")
        assertTrue("label wraps", "maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis" in label)
        assertTrue("label font scale is not capped", "barLabelFontScale(d.fontScale)" in label)
        val practice = code("screens/PracticeTab.kt")
        assertTrue("Practice columns ignore the font scale", "practiceColumns(maxWidth, LocalDensity.current.fontScale)" in practice)
        assertTrue("tile titles cannot wrap to two lines", Regex("""Text\(t\.title,[^\n]*maxLines = 2""").containsMatchIn(practice))
    }
}

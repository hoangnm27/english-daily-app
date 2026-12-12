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

    @Test fun oneScaffoldAndOneNavHostInAFixedPlace() {
        val nav = code("AppNav.kt")
        assertEquals("NavHost( calls", 1, Regex("""\bNavHost\(""").findAll(nav).count())
        assertEquals("Scaffold( calls", 1, Regex("""\bScaffold\(""").findAll(nav).count())
        val row = nav.indexOf("Row(Modifier.fillMaxSize())")
        val host = nav.indexOf("NavHost(")
        assertTrue("NavHost is not inside the Row", row in 0 until host)
        // The NavHost must be inside the Row's own block, not after it closed.
        var depth = 0
        var i = nav.indexOf('{', row)
        val end: Int
        while (true) {
            when (nav[i]) { '{' -> depth++; '}' -> if (--depth == 0) { end = i; break } }
            i++
        }
        assertTrue("NavHost is after the Row closed", host < end)
        assertFalse("a composable lambda holds the NavHost", Regex("""@Composable\s*\{""").containsMatchIn(nav))
        assertTrue("NavigationRail(" in nav)
        assertTrue("NavigationBar {" in nav || "NavigationBar(" in nav)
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
}

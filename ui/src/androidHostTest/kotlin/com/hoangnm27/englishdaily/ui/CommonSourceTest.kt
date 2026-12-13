package com.hoangnm27.englishdaily.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.util.Locale

/** Checks on the shared UI code that only a JVM test can do: its sources, and String.format as the reference. */
class CommonSourceTest {
    private val common = File("src/commonMain/kotlin").walkTopDown().filter { it.extension == "kt" }.toList()

    @Test fun commonCodeHasNoAndroidOrJvmImports() {
        assertTrue("no common sources found", common.size >= 20)
        val bad = common.flatMap { f ->
            f.readLines().filter { Regex("""^import (android\.|java\.|androidx\.activity)""").containsMatchIn(it) }.map { "${f.name}: $it" }
        }
        assertTrue("Android or JVM imports in common code: $bad", bad.isEmpty())
    }

    @Test fun kidsCodeLivesInCommonAndKnowsNoAndroidContainer() {
        // 3.19.0: the kids screens run on iOS too, so they only see AppServices and the Platform.
        val kids = common.filter { it.path.replace('\\', '/').contains("/ui/kids/") }
        assertTrue("kids sources not found in common code", kids.size >= 4)
        kids.forEach { f ->
            val code = f.readLines().filterNot { it.trimStart().let { t -> t.startsWith("*") || t.startsWith("//") || t.startsWith("/*") } }.joinToString("\n")
            assertTrue("${f.name} names AppContainer", "AppContainer" !in code)
            assertTrue("${f.name} uses String.format", Regex("""\.format\(|String\.format""").containsMatchIn(code).not())
        }
    }

    @Test fun androidOnlyRoutesAreGated() {
        common.forEach { f ->
            f.readLines().forEachIndexed { i, line ->
                val comment = line.trimStart().let { it.startsWith("*") || it.startsWith("//") || it.startsWith("/*") }
                if (!comment && Regex("""(go|navigate|composable)\(\s*"(tutor|pronlab)\b""").containsMatchIn(line)) {
                    assertTrue(
                        "${f.name}:${i + 1} names an Android-only route without a feature check: $line",
                        "features.tutor" in line || "features.pronLab" in line || "route !=" in line,
                    )
                }
            }
        }
    }

    private fun text(path: String) = File("src/commonMain/kotlin/com/hoangnm27/englishdaily/ui/$path").readText()

    @Test fun noScreenGroupsByAUtcDay() {
        // The app's day is epochDayOf (the phone's zone); dividing millis by a day is the UTC day (3.17.0).
        val bad = common.filter { Regex("""/\s*86_?400_?000L?""").containsMatchIn(it.readText()) }.map { it.name }
        assertTrue("UTC day arithmetic in $bad", bad.isEmpty())
    }

    @Test fun streakAndTotalsHaveOneSource() {
        // Home, Tiến bộ and the lesson-complete screen read the same flow; none of them counts a streak itself.
        listOf("screens/HomeTab.kt", "screens/ProgressTab.kt", "components/Lesson.kt").forEach { f ->
            assertTrue("$f does not read progress.stats", "app.progress.stats" in text(f))
            assertTrue("$f counts a streak itself", "statsOf(" !in text(f))
        }
        assertTrue("Home's week strip keeps its days", "app.progress.recentDays" in text("screens/HomeTab.kt"))
    }

    @Test fun progressTabHasOnePrimaryButtonAndNoLessonEmpty() {
        val tab = text("screens/ProgressTab.kt")
        assertEquals("filled primary buttons", 1, Regex("""(?<![A-Za-z])Button\(""").findAll(tab).count())
        assertTrue("Ôn ngay is a tonal button", "FilledTonalButton(onClick = { go(\"vocab/session\") }" in tab)
        assertTrue("OutlinedButton" !in tab)
        assertTrue("LessonEmpty is gone", common.none { "LessonEmpty" in it.readText() })
    }

    @Test fun stateHostIsUsedWhereScreensWaitOrAreEmpty() {
        listOf("screens/Study.kt", "screens/Misc.kt", "screens/ProgressTab.kt").forEach { f ->
            assertTrue("$f has no StateHost", "StateHost(" in text(f))
        }
        // Misc.kt: Check while loading, ErrorReview while loading, and its two empty texts.
        assertEquals(4, Regex("""StateHost\(""").findAll(text("screens/Misc.kt")).count())
        assertTrue("Home draws its skeleton through DelayedSkeleton", "DelayedSkeleton {" in text("screens/HomeTab.kt"))
        assertTrue("Tiến bộ draws its skeleton through DelayedSkeleton", "DelayedSkeleton {" in text("screens/ProgressTab.kt"))
        assertTrue("the skeleton is announced", "\"Đang tải\"" in text("components/StateHost.kt"))
    }

    @Test fun fmtDecimalAgreesWithStringFormat() {
        listOf(3.14159, 12.0, 0.0, -1.25, 2.675, 0.05, 1234.5678, -0.04).forEach { x ->
            listOf(0, 1, 2).forEach { d ->
                assertEquals("$x/$d", String.format(Locale.US, "%.${d}f", x), fmtDecimal(x, d, '.'))
            }
        }
    }
}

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

    @Test fun fmtDecimalAgreesWithStringFormat() {
        listOf(3.14159, 12.0, 0.0, -1.25, 2.675, 0.05, 1234.5678, -0.04).forEach { x ->
            listOf(0, 1, 2).forEach { d ->
                assertEquals("$x/$d", String.format(Locale.US, "%.${d}f", x), fmtDecimal(x, d, '.'))
            }
        }
    }
}

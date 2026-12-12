package com.hoangnm27.englishdaily.ui

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Material 3 1.4 draws outlined button labels in onSurfaceVariant instead of primary. Every outlined button in the app
 * passes its colours (appOutlinedColors() or its own), so the labels stay in the primary colour (3.13.0).
 */
class OutlinedButtonColorTest {
    private val root = File("src/main/java/com/hoangnm27/englishdaily")

    /** The argument list of each OutlinedButton( call, found by matching parentheses. */
    private fun calls(src: String): List<String> = Regex("""\bOutlinedButton\(""").findAll(src).map { m ->
        var i = m.range.last + 1; var depth = 1
        while (depth > 0) { if (src[i] == '(') depth++ else if (src[i] == ')') depth--; i++ }
        src.substring(m.range.last + 1, i - 1)
    }.toList()

    @Test fun everyOutlinedButtonSetsItsColours() {
        val files = root.walkTopDown().filter { it.extension == "kt" }.toList()
        assertTrue("no sources found under $root", files.isNotEmpty())
        val all = files.flatMap { f -> calls(f.readText()).map { f.name to it } }
        assertTrue("no OutlinedButton calls found", all.size >= 20)
        val missing = all.filterNot { "colors" in it.second }.map { it.first }
        assertTrue("OutlinedButton without colors in $missing", missing.isEmpty())
    }
}

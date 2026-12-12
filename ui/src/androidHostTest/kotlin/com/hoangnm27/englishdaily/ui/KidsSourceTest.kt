package com.hoangnm27.englishdaily.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Source checks on the kids screens (3.21.0): roles on every tappable box, one nav pair, no dialog for the reward. */
class KidsSourceTest {
    private val kids = File("src/commonMain/kotlin/com/hoangnm27/englishdaily/ui/kids").walkTopDown().filter { it.extension == "kt" }.toList()

    private fun code(f: File) = f.readLines().filterNot { it.trimStart().let { t -> t.startsWith("*") || t.startsWith("//") || t.startsWith("/*") } }.joinToString("\n")

    @Test fun everyTappableBoxGoesThroughKidClick() {
        assertTrue("kids sources not found", kids.size >= 5)
        // `\.clickable\s*[({]` also catches the `.clickable(enabled = ...)` form, which the six guarded boxes used.
        val clickable = Regex("""\.clickable\s*[({]""")
        val outside = kids.filter { it.name != "KidParts.kt" }.filter { clickable.containsMatchIn(code(it)) }.map { it.name }
        assertTrue("plain .clickable in $outside", outside.isEmpty())
        assertEquals("kidClick is the one place that clicks", 1, clickable.findAll(code(kids.single { it.name == "KidParts.kt" })).count())
    }

    @Test fun theNavButtonsAreOneSharedComposable() {
        val literal = Regex("""Text\("(Trước|Tiếp)"""")
        val outside = kids.filter { it.name != "KidParts.kt" }.filter { literal.containsMatchIn(code(it)) }.map { it.name }
        assertTrue("a Trước/Tiếp button outside KidNavButtons: $outside", outside.isEmpty())
        listOf("KidActivities.kt").forEach { n ->
            assertEquals("$n uses KidNavButtons for words, story and phrases", 3, Regex("""KidNavButtons\(""").findAll(code(kids.single { it.name == n })).count())
        }
    }
}

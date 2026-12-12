package com.hoangnm27.englishdaily.ui

import com.hoangnm27.englishdaily.data.GrammarFile
import com.hoangnm27.englishdaily.data.PersonaFile
import com.hoangnm27.englishdaily.ui.screens.englishRuns
import com.hoangnm27.englishdaily.ui.screens.personaFlagCodes
import com.hoangnm27.englishdaily.ui.screens.vietnameseAscii
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** v3.20.0: checks that read the sources and the bundled content. The behaviour itself is in :ui tests and on devices. */
class PracticeOnboardingSourceTest {
    private fun code(path: String) = UiSources.read(path).lines().filterNot { it.trimStart().let { t -> t.startsWith("//") || t.startsWith("*") || t.startsWith("/*") } }.joinToString("\n")
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }
    private val content = File("src/main/assets/content")

    @Test fun emailAndProfilesPostThroughTheSnackbarNotAToast() {
        assertFalse("Email still toasts", "toast(" in code("ui/screens/Email.kt"))
        val toasts = Regex("""toast\(""").findAll(code("ui/screens/Profiles.kt")).count()
        // The one left runs from a dialog that closes with the screen, where a snackbar host would be gone (the PIN-off message).
        assertEquals(1, toasts)
        assertTrue(code("ui/screens/Profiles.kt").contains("Đã tắt PIN"))
    }

    @Test fun tutorAndEmailTextFieldsReportStudyActivity() {
        listOf("ui/screens/TutorScreen.kt", "ui/screens/Email.kt").forEach { f ->
            val src = code(f)
            val fields = Regex("""OutlinedTextField\(""").findAll(src).count()
            assertTrue("$f has no text field", fields >= 1)
            assertEquals("$f fields vs studyInput", fields, Regex("""studyInput\s*\{""").findAll(src).count())
        }
    }

    @Test fun noAiExceptionTextReachesTheLearner() {
        listOf("ui/screens/TutorScreen.kt", "ui/screens/Email.kt").forEach { f ->
            val src = code(f)
            assertFalse("$f shows it.message", Regex("""\bit\.message\b""").containsMatchIn(src))
            assertFalse("$f shows e.message", Regex("""\be\.message\b""").containsMatchIn(src))
            assertFalse("$f shows localizedMessage", "localizedMessage" in src)
        }
    }

    @Test fun theTestScreenCanBeLeftAndTheProfileCardIsNotOneBigButton() {
        assertTrue(Regex("""fun LevelTestScreen\([^)]*onBack""").containsMatchIn(code("ui/screens/LevelTest.kt")))
        val profiles = code("ui/screens/Profiles.kt")
        assertFalse("the profile card is clickable", Regex("""\.clickable\b""").containsMatchIn(profiles))
        assertTrue(profiles.contains("\"Chuyển\""))
    }

    @Test fun everyPersonaHasAFlag() {
        val ids = json.decodeFromString<PersonaFile>(File(content, "personas.json").readText(Charsets.UTF_8)).personas.map { it.id }
        assertTrue(ids.isNotEmpty())
        assertEquals("personas without a flag", emptyList<String>(), ids.filter { it !in personaFlagCodes })
    }

    @Test fun noBoldRunInGrammarIsOnlyDiacriticFreeVietnamese() {
        val lessons = json.decodeFromString<GrammarFile>(File(content, "grammar.json").readText(Charsets.UTF_8)).lessons
        val bad = mutableListOf<String>()
        var runs = 0
        lessons.forEach { l ->
            val t = l.explanationVi
            englishRuns(t).forEach { r ->
                runs++
                val s = t.substring(r.first, r.last + 1)
                val words = Regex("""[\p{L}\p{N}'’]+""").findAll(s).map { it.value.lowercase() }.toList()
                if (words.all { it in vietnameseAscii }) bad += "${l.id}: \"$s\""
                // A run never starts or ends inside a word.
                if (r.first > 0) assertFalse("${l.id}: run \"$s\" starts inside a word", t[r.first - 1].isLetterOrDigit())
                if (r.last + 1 < t.length) assertFalse("${l.id}: run \"$s\" ends inside a word", t[r.last + 1].isLetterOrDigit())
                // And never a word with a Vietnamese diacritic.
                assertTrue("${l.id}: run \"$s\" has a non-ASCII letter", s.all { it.code < 128 || !it.isLetter() })
            }
        }
        assertTrue("no bold runs found in 100 lessons: $runs", runs > 100)
        assertEquals("stop-list words alone in bold", emptyList<String>(), bad)
    }
}

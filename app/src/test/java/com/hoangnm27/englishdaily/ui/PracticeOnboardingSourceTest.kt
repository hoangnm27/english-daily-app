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
        listOf("ui/screens/TutorChat.kt", "ui/screens/Email.kt").forEach { f ->
            val src = code(f)
            val fields = Regex("""OutlinedTextField\(""").findAll(src).count()
            assertTrue("$f has no text field", fields >= 1)
            assertEquals("$f fields vs studyInput", fields, Regex("""studyInput\s*\{""").findAll(src).count())
        }
    }

    @Test fun noAiExceptionTextReachesTheLearner() {
        listOf("ui/screens/TutorScreen.kt", "ui/screens/TutorChat.kt", "ui/screens/Email.kt").forEach { f ->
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

    @Test fun theDeviceFileIsLeftOutOfBothBackupsAndTheMainSettingsAreNot() {
        val device = "datastore/device.preferences_pb"
        val legacy = File("src/main/res/xml/backup_rules.xml").readText()
        assertTrue("backup_rules.xml does not exclude the device file", Regex("""<exclude\s+domain="file"\s+path="$device"\s*/>""").containsMatchIn(legacy))
        val rules = File("src/main/res/xml/data_extraction_rules.xml").readText()
        listOf("cloud-backup", "device-transfer").forEach { section ->
            val body = Regex("""<$section>(.*?)</$section>""", RegexOption.DOT_MATCHES_ALL).find(rules)?.groupValues?.get(1)
            assertTrue("no $section section", body != null)
            assertTrue("$section does not exclude the device file", Regex("""path="$device"""").containsMatchIn(body!!))
        }
        listOf(legacy, rules).forEach { assertFalse("the main datastore must stay in the backup", Regex("""path="datastore/(?!device)""").containsMatchIn(it)) }
    }

    @Test fun theReminderCardReadsTheDeviceFileNotTheProfile() {
        val card = code("ui/components/ReminderCard.kt")
        assertTrue("app.device.notifyAsked" in card && "app.device.markNotifyAsked" in card)
        assertFalse("app.prefs.notifyAsked" in card || "app.prefs.markNotifyAsked" in card)
    }

    @Test fun theLessonSavesOfEmailAndTheTestRunOnTheAppScope() {
        assertTrue("Email pays without a saved flag", Regex("""var paid by rememberSaveable""").containsMatchIn(code("ui/screens/Email.kt")))
        assertTrue(Regex("""var thinking by remember \{""").containsMatchIn(code("ui/screens/Email.kt")))
        assertTrue("the test result is saved on the app scope", "app.scope.async" in code("ui/screens/LevelTest.kt"))
    }

    @Test fun followUpFixesStayInPlace() {
        val onboarding = code("ui/screens/Onboarding.kt")
        assertTrue("step dots show on the intro", "if (page > 0) Row(" in onboarding)
        assertTrue("finish has no double-tap guard", "if (finishing) return" in onboarding)
        val vien = code("ui/screens/ViEn.kt")
        assertTrue("undo is not limited to the phrase after the hidden one", "idx == hiddenAt + 1" in vien)
        assertTrue("the last hide leaves the earlier snackbar up", Regex("""hiddenLast = true[^\n]*\n\s*snackbar\.dismiss\(\)""").containsMatchIn(vien))
        val tutor = code("ui/screens/TutorScreen.kt")
        assertTrue("firstMessage depends on typed text", "val firstMessage = state.msgs.isEmpty()\n" in tutor.replace("\r", ""))
        assertFalse("a mic result is sent at once", Regex("""res -> send\(""").containsMatchIn(tutor))
        val profiles = code("ui/screens/Profiles.kt")
        assertTrue("the avatar row is not a selectable group", "FlowRow(Modifier.selectableGroup()" in profiles)
        assertTrue(profiles.contains("stateDescription = if (shown) \"đang hiện\" else \"đang ẩn\""))
    }
}

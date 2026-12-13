package com.hoangnm27.englishdaily.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * v3.19.0 plan, item 8: study activity comes from touches, key presses, the lesson text fields and audio. Onboarding,
 * Profiles and Settings fields are not study and stay out. The behaviour itself is checked in :ui tests and on devices.
 */
class StudyActivitySourceTest {
    private fun code(path: String) = UiSources.read(path).lines().filterNot { it.trimStart().startsWith("//") || it.trimStart().startsWith("*") }.joinToString("\n")

    @Test fun theLessonTextFieldsInTheAppModuleReportActivity() {
        listOf("ui/screens/PronLab.kt", "ui/screens/TutorScreen.kt").forEach { f ->
            assertEquals("$f text fields", Regex("""OutlinedTextField\(""").findAll(code(f)).count(), Regex("""studyInput\s*\{""").findAll(code(f)).count())
        }
    }

    @Test fun everyLessonTextFieldInTheSharedUiReportsActivity() {
        // One studyInput per OutlinedTextField in the lesson files; the two wrappers in Common.kt are the typed-answer fields.
        listOf("ui/components/Common.kt", "ui/screens/Email.kt", "ui/screens/Listening.kt", "ui/screens/Misc.kt", "ui/screens/Study.kt").forEach { f ->
            val src = code(f)
            assertEquals("$f text fields", Regex("""OutlinedTextField\(""").findAll(src).count(), Regex("""studyInput\s*\{""").findAll(src).count())
        }
        listOf("ui/screens/Onboarding.kt", "ui/screens/Profiles.kt", "ui/screens/Settings.kt").forEach { f ->
            assertFalse("$f is not study", "studyInput" in code(f))
        }
    }

    @Test fun bothRootsWatchTouchesKeysAndAudio() {
        listOf("ui/App.kt", "ui/kids/KidsRoot.kt").forEach { f ->
            val src = code(f)
            assertTrue("$f has no StudyActivityRoot", "StudyActivityRoot {" in src)
            assertTrue("$f has no StudyAudioActivity", "StudyAudioActivity(" in src)
        }
        val a = code("ui/StudyActivity.kt")
        assertTrue("touches are read before the children", "PointerEventPass.Initial" in a)
        assertTrue("key presses are watched and never consumed", Regex("""onPreviewKeyEvent \{ onActivity\(\); false \}""").containsMatchIn(a))
    }

    @Test fun listeningAndRecordedPlaybackCountAsActivity() {
        assertTrue(code("ui/components/Common.kt").contains("StudyActivityWhile(state == ListenState.LISTENING"))
        assertTrue(code("ui/screens/Pronunciation.kt").contains("StudyActivityWhile(playing)"))
        assertTrue(code("ui/kids/KidActivities.kt").contains("StudyActivityWhile(hearing)"))
    }
}

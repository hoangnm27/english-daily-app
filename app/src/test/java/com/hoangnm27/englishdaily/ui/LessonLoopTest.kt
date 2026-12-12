package com.hoangnm27.englishdaily.ui

import com.hoangnm27.englishdaily.data.PlanTask
import com.hoangnm27.englishdaily.ui.components.nextTask
import com.hoangnm27.englishdaily.ui.components.stepLabel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Guards the lesson loop of docs/plans/v3.8.0-lesson-loop.md and v3.9.0-lesson-loop-2.md. */
class LessonLoopTest {
    private fun read(path: String) = UiSources.read("ui/$path")

    @Test fun stepLabelCountsFromOne() {
        assertEquals("1 / 8", stepLabel(0, 8))
        assertEquals("8 / 8", stepLabel(7, 8))
        assertEquals("8 / 8", stepLabel(8, 8))
        assertEquals("0 / 0", stepLabel(0, 0))
    }

    private fun task(id: String, done: Boolean) = PlanTask(id, null, id, "", "r/$id", 5, done)

    @Test fun nextTaskSkipsDoneTasksAndTheOneJustFinished() {
        val plan = listOf(task("pron", true), task("grammar", false), task("vocab", false))
        // The plan can still show the finished task as open for a moment; it must not be offered again.
        assertEquals("vocab", nextTask(plan, "grammar")?.id)
        assertEquals("grammar", nextTask(plan, "check")?.id)
        assertNull(nextTask(listOf(task("pron", true), task("grammar", true)), "grammar"))
    }

    /** Screen function name -> file. Every step-by-step lesson must ask before leaving mid-lesson. */
    private val stepFlows = mapOf(
        "GrammarLessonScreen" to "screens/Study.kt",
        "VocabSessionScreen" to "screens/Study.kt",
        "DictationScreen" to "screens/Listening.kt",
        "CheckScreen" to "screens/Misc.kt",
        "RoleplayScreen" to "screens/Speaking.kt",
        "StoryScreen" to "screens/Speaking.kt",
        "QuickScreen" to "screens/Speaking.kt",
        "ViEnScreen" to "screens/ViEn.kt",
        "IpaSoundScreen" to "screens/Pronunciation.kt",
        "ShadowScreen" to "screens/Pronunciation.kt",
        "ErrorReviewScreen" to "screens/Misc.kt",
    )

    private fun body(file: String, fn: String): String {
        val s = read(file)
        val start = s.indexOf("fun $fn(")
        assertTrue("$fn not found in $file", start >= 0)
        val next = Regex("""\n(@Composable\s*\n)?(private |internal )?fun """).find(s, start + 10)?.range?.first ?: s.length
        return s.substring(start, next)
    }

    @Test fun everyStepFlowHasTheExitGuard() {
        stepFlows.forEach { (fn, file) ->
            val b = body(file, fn)
            assertTrue("$fn has no exit guard", "LessonScaffold(" in b || "rememberExitGuard(" in b)
        }
    }

    @Test fun migratedFlowsUseTheSharedFrameAndCompletion() {
        listOf("GrammarLessonScreen", "VocabSessionScreen", "DictationScreen", "CheckScreen").forEach { fn ->
            val b = body(stepFlows.getValue(fn), fn)
            assertTrue("$fn does not use LessonScaffold", "LessonScaffold(" in b)
            assertTrue("$fn does not use LessonComplete", "LessonComplete(" in b)
            assertTrue("$fn does not save once", "rememberOnceSaver(" in b)
            assertFalse("$fn still uses the old Screen frame", Regex("""\bScreen\(""").containsMatchIn(b.replace("LessonScaffold(", "")))
        }
    }

    /** 3.9.0 flows: shared frame and completion, and a "Bài tiếp theo" route. */
    private val flows390 = listOf("RoleplayScreen", "StoryScreen", "QuickScreen", "ViEnScreen", "IpaSoundScreen", "ShadowScreen", "ErrorReviewScreen")

    @Test fun speakingAndPronunciationFlowsUseTheSharedFrame() {
        val nav = read("AppNav.kt")
        flows390.forEach { fn ->
            val b = body(stepFlows.getValue(fn), fn)
            assertTrue("$fn does not use LessonScaffold", "LessonScaffold(" in b)
            assertTrue("$fn does not use LessonComplete", "LessonComplete(" in b)
            assertTrue("$fn takes no goNext", "goNext: (String) -> Unit" in b.substringBefore('\n'))
            assertTrue("AppNav does not pass goNext to $fn", Regex("""$fn\([^\n]*goNext\)""").containsMatchIn(nav))
        }
    }

    @Test fun everySaveInTheseFlowsRunsOnce() {
        flows390.forEach { fn ->
            val b = body(stepFlows.getValue(fn), fn)
            Regex("""\b(completeLesson|addXp)\(""").findAll(b).forEach { m ->
                val at = m.range.first
                assertTrue("$fn saves outside saver.run at ${b.substring(at, minOf(b.length, at + 40))}", b.lastIndexOf("saver.run", at) in (at - 400) until at)
            }
        }
    }

    @Test fun saversLiveAtTheTopOfTheFlowNotInsideTheCompletionBranch() {
        // A saver remembered inside the completion branch is recreated when the branch leaves and comes back (the
        // error review's notebook does that), and the new one pays again.
        flows390.filter { it != "QuickScreen" }.forEach { fn ->
            val b = body(stepFlows.getValue(fn), fn)
            val line = b.lines().firstOrNull { "rememberOnceSaver(" in it }
            assertTrue("$fn has no saver", line != null)
            assertTrue("$fn remembers its saver inside a branch: $line", line!!.startsWith("    val saver") )
        }
    }

    @Test fun retriesThatPayAgainStartANewRound() {
        listOf("RoleplayScreen", "ViEnScreen").forEach { fn ->
            val b = body(stepFlows.getValue(fn), fn)
            assertTrue("$fn saver is not keyed by round", Regex("""rememberOnceSaver\([^)]*round""").containsMatchIn(b))
            assertTrue("$fn retry does not start a new round", "round++" in b)
        }
    }

    @Test fun lateAiRepliesGoOnlyToTheAnswerTheyWereAskedFor() {
        assertTrue("answer === pending" in body("screens/Speaking.kt", "RoleplayScreen"))
        assertTrue("retell == t" in body("screens/Speaking.kt", "StoryScreen"))
    }

    @Test fun errorReviewNotebookIsNotInsideTheLessonColumn() {
        val b = body("screens/Misc.kt", "ErrorReviewScreen")
        val scaffold = b.indexOf("LessonScaffold(")
        assertTrue("LazyColumn must be outside the scaffold", b.indexOf("LazyColumn(") in 0 until scaffold)
        assertFalse("XP must not be paid from a list item", Regex("""item \{[^}]*addXp""").containsMatchIn(b))
    }

    @Test fun dictationAndShadowSaveOnceNotFromAButton() {
        listOf("DictationScreen" to "screens/Listening.kt", "ShadowScreen" to "screens/Pronunciation.kt").forEach { (fn, file) ->
            val b = body(file, fn)
            val calls = Regex("""completeLesson\(""").findAll(b).count()
            assertEquals("$fn should save in exactly one place", 1, calls)
            val at = b.indexOf("completeLesson(")
            assertTrue("$fn saves outside saver.run", b.lastIndexOf("saver.run", at) in (at - 400) until at)
        }
    }

    @Test fun nextLessonKeepsHomeUnderneath() {
        val nav = read("AppNav.kt")
        assertTrue("goNext must pop up to home", Regex("""goNext[^\n]*popUpTo\("home"\)""").containsMatchIn(nav))
    }

    @Test fun rotationDoesNotRestartTheActivity() {
        val manifest = File("src/main/AndroidManifest.xml").readText()
        listOf("orientation", "screenSize", "uiMode").forEach { assertTrue("configChanges misses $it", Regex("""configChanges="[^"]*\b$it\b""").containsMatchIn(manifest)) }
    }

    @Test fun micDenialHasAWayOut() {
        val common = read("components/Common.kt")
        assertTrue("Mở cài đặt" in common)
        assertTrue("ACTION_APPLICATION_DETAILS_SETTINGS" in UiSources.read("AndroidPlatform.kt"))
        assertTrue("the blocked notice no longer opens app settings", "openAppSettings()" in common)
        assertFalse("the dead-end Toast is back", "Cần quyền micro để luyện nói\", Toast" in common)
        // A refused prompt is remembered, so MicButton says why nothing happened (a note for the parent on a kids profile).
        assertTrue("the Android platform does not record a refusal", "perm.denied = true" in UiSources.read("AndroidPlatform.kt"))
        assertTrue("MicButton does not show a refusal", "micDeniedText(app.profile.age.isKid)" in common)
        // Every adult record button goes through the shared helper; no launcher that ignores the answer is left.
        listOf("screens/Pronunciation.kt", "screens/PronLab.kt").forEach { f ->
            val s = read(f)
            assertFalse("$f still has a launcher that ignores the answer", Regex("""RequestPermission\(\)\)\s*\{\s*\}""").containsMatchIn(s))
            assertTrue("$f does not use rememberMicPermission", "rememberMicPermission(" in s)
        }
    }
}

package com.hoangnm27.englishdaily.ui

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** 3.22.0 UI polish pinned in the sources (docs/plans/v3.22.0-selftest-fixes.md, items C and D). */
class PolishSourceTest {
    private fun text(path: String) = File("src/commonMain/kotlin/com/hoangnm27/englishdaily/ui/$path").readText()

    /** The source between the line holding [start] and the first later line that begins with "}" (the end of the function). */
    private fun body(path: String, start: String): String {
        val s = text(path)
        val i = s.indexOf(start)
        assertTrue("$start not found in $path", i >= 0)
        val end = s.indexOf("\n}", i)
        return s.substring(i, if (end < 0) s.length else end)
    }

    @Test fun lessonBarHasAVisibleTrackAndASliverAtQuestionOne() {
        val b = body("components/Lesson.kt", "fun LessonScaffold(")
        assertTrue("trackColor = MaterialTheme.colorScheme.outlineVariant" in b)
        assertTrue("lessonProgressShown(progress)" in b)
    }

    @Test fun optionButtonIsNeutralBeforeCheckingAndARadioForTalkBack() {
        val b = body("components/Common.kt", "fun OptionButton(")
        assertTrue("Role.RadioButton" in b)
        assertTrue("contentColor = MaterialTheme.colorScheme.onSurface" in b)
        assertFalse("brand red text reads as wrong", "contentColor = MaterialTheme.colorScheme.primary" in b)
        assertTrue("Icons.Filled.RadioButtonUnchecked" in b && "Icons.Filled.Check" in b && "Icons.Filled.Close" in b)
    }

    @Test fun theHowToBannerIconIsQuiet() {
        assertTrue("Icons.Filled.Info, null, tint = MaterialTheme.colorScheme.onSurfaceVariant" in text("components/HowTo.kt"))
    }
}

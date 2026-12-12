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

    @Test fun noArrowsInTheTextTheUserReads() {
        // 3.22.0 C5: the three arrows of the plan are words now (settings breadcrumbs "Cài đặt -> ..." keep theirs).
        listOf("screens/RoadmapTab.kt", "screens/PracticeTab.kt", "screens/ViEn.kt", "screens/Pronunciation.kt").forEach { f ->
            val bad = text(f).lines().filter { l -> l.contains("\"") && Regex("\"[^\"]* -> [^\"]*\"").containsMatchIn(l) && !l.trimStart().startsWith("//") }
            assertTrue("$f has an arrow in a string: $bad", bad.isEmpty())
        }
        assertFalse("\"Việt -> Anh\"" in text("screens/PracticeTab.kt"))
    }

    @Test fun theCopyOfC4() {
        val all = File("src/commonMain/kotlin").walkTopDown().filter { it.extension == "kt" }.joinToString("\n") { it.readText() }
        assertFalse("đúng như video" in all)
        assertFalse("Ngưỡng ngập ngừng" in all)
        assertFalse("đọc cho hay" in all)
        assertTrue("Thời gian chờ gợi ý" in text("screens/Settings.kt"))
        assertTrue("Giai đoạn 2 - đọc tự nhiên" in text("screens/Pronunciation.kt"))
    }

    @Test fun subtitlesAndTheRingFollowFontScale() {
        val home = text("screens/HomeTab.kt")
        assertTrue("ringLabelFontScale(density.fontScale)" in home)
        assertTrue("maxLines = 2" in body("screens/HomeTab.kt", "private fun TaskRow("))
        val practice = body("screens/PracticeTab.kt", "private fun PracticeTile(")
        assertTrue("Text(t.sub" in practice && "maxLines = 2" in practice.substringAfter("Text(t.sub").substringBefore("\n"))
    }
}

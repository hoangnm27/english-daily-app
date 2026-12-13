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

    @Test fun everySelectedFilterChipUsesTheSharedColours() {
        val files = File("src/commonMain/kotlin").walkTopDown().filter { it.extension == "kt" && it.name != "TutorScreen.kt" }.toList() +
            File("../app/src/main/java").walkTopDown().filter { it.extension == "kt" && it.name != "TutorScreen.kt" }.toList()
        val bad = files.flatMap { f ->
            val t = f.readText()
            Regex("""FilterChip\(""").findAll(t).filter { m ->
                val before = t.substring(maxOf(0, t.lastIndexOf('\n', m.range.first) + 1), m.range.first)
                !before.contains("fun ") && !before.trimStart().startsWith("import")
            }.filterNot { m -> "appFilterChipColors()" in t.substring(m.range.first, minOf(t.length, m.range.first + 400)) }
                .map { m -> "${f.name}:${t.substring(0, m.range.first).count { it == '\n' } + 1}" }.toList()
        }
        assertTrue("FilterChip without appFilterChipColors(): $bad", bad.isEmpty())
        assertTrue("primaryContainer" in body("components/Common.kt", "fun appFilterChipColors("))
    }

    @Test fun smallItemsOfC6() {
        assertTrue("Icons.Filled.Info, \"Phiên bản\"" in text("screens/Settings.kt"))
        assertTrue("trackColor = MaterialTheme.colorScheme.outlineVariant" in body("screens/Pronunciation.kt", "fun IpaListScreen(").ifEmpty { text("screens/Pronunciation.kt") })
        assertTrue("Nghe mẫu" in text("screens/Pronunciation.kt") && "Nghe lại bản thu" in text("screens/Pronunciation.kt"))
        assertTrue("\"Cả bài\"" in text("screens/Listening.kt"))
        // one level colour for every level badge
        listOf("screens/Study.kt", "screens/Listening.kt", "screens/Email.kt", "screens/Global.kt", "screens/Personas.kt", "screens/ViEn.kt").forEach {
            assertTrue("$it: level badge without levelColor", "levelColor(" in text(it))
        }
        // the tip of a sound never breaks an IPA token
        assertTrue("softWrap = false" in body("screens/Pronunciation.kt", "private fun IpaTipText("))
    }

    @Test fun kidsLayoutOfC7() {
        val acts = text("kids/KidActivities.kt")
        // Trước/Tiếp sit in a bottom bar under the scrolling column on every paged screen
        listOf("fun KidWordsScreen(", "fun KidStoryReader(", "fun KidPhrasesScreen(").forEach { fn ->
            val b = body("kids/KidActivities.kt", fn)
            val bar = b.indexOf("KidNavButtons(")
            assertTrue("$fn has no nav bar", bar > 0)
            assertTrue("$fn: the nav bar is inside the scrolling column", b.substring(bar).count { it == '}' } >= 2 && "verticalScroll" in b.substring(0, bar))
            assertTrue("$fn: scrolling column takes the room above the bar", "Modifier.weight(1f).fillMaxWidth().verticalScroll" in b)
        }
        // one hear row of two same-size buttons, on a centred row
        assertTrue("size = 52" !in acts)
        assertTrue("spacedBy(16.dp, Alignment.CenterHorizontally)" in body("kids/KidActivities.kt", "internal fun KidHearRow("))
        assertTrue("KidHearRow(w.en)" in acts && "KidHearRow(ph.en)" in acts)
        // the sticker book explains itself while empty
        assertTrue("Xong một hoạt động để nhận nhãn dán" in acts && "if (owned.isEmpty())" in acts)
        // the phonics letters are centred
        assertTrue("Alignment.CenterHorizontally), verticalArrangement = Arrangement.spacedBy(8.dp)) {\n            sounds.forEachIndexed" in acts.replace("\r", ""))
        // grid tiles of one row share a height
        assertTrue("minLines = 2, maxLines = 2" in acts && "minLines = 3" in acts)
        // the bubble arena is the kids surfaceVariant and bubbles are clamped
        val games = text("kids/KidGames.kt")
        assertTrue("background(MaterialTheme.colorScheme.surfaceVariant)" in body("kids/KidGames.kt", "fun KidBubbleGame("))
        assertTrue("bubbleX(maxWidth, n, i, size)" in games)
    }

    @Test fun d2KidsStoryPicturesDecodeOffTheMainThreadWithAPlaceholder() {
        val acts = text("kids/KidActivities.kt")
        val b = body("kids/KidActivities.kt", "private fun StoryPicture(")
        assertTrue("produceState<StoryPic>(StoryPic.Loading" in b)
        assertTrue("withContext(Dispatchers.Default)" in b)
        assertTrue("StoryPic.Loading -> Box(modifier" in b)
        assertFalse("the old in-frame decode is gone", "remember(path) { runCatching" in acts)
        assertTrue(Regex("StoryPicture\\(").findAll(acts).count() >= 3)
    }

    @Test fun d4KidsGridsHaveStableKeys() {
        val acts = text("kids/KidActivities.kt")
        listOf("items(topics, key = { it.id })", "items(stories, key = { it.id })", "items(rhymes, key = { it.id })", "key = { it }) { s ->").forEach {
            assertTrue("missing $it", it in acts)
        }
        assertTrue("items(list, key = { it.route })" in text("kids/KidsApp.kt"))
        assertTrue("key = { _, g -> g.route }" in text("kids/KidGames.kt"))
    }

    @Test fun d5PollingLoopsRunOnlyWhileStarted() {
        assertTrue("repeatOnLifecycle(androidx.lifecycle.Lifecycle.State.STARTED" in body("components/Common.kt", "fun LaunchedWhileStarted("))
        assertTrue("LaunchedWhileStarted" in body("components/Common.kt", "fun rememberToday("))
        assertTrue("LaunchedWhileStarted(on)" in body("kids/KidLogic.kt", "fun rememberKidNight("))
        val app = body("kids/KidsApp.kt", "fun KidsApp(")
        assertTrue("LaunchedWhileStarted {" in app)
        assertFalse("a bare 15 s loop", Regex("""LaunchedEffect\(Unit\) \{ while \(true\) \{ delay\(15_000\)""").containsMatchIn(app))
    }

    @Test fun reviewFixesKeepTilesAndOptionsAccessible() {
        // tiles grow with the font instead of clipping
        assertTrue("heightIn(min = tileHeight)" in text("kids/KidGames.kt"))
        assertFalse("Modifier.height(tileHeight)" in text("kids/KidGames.kt"))
        val acts = text("kids/KidActivities.kt")
        assertTrue("Modifier.heightIn(min = 130.dp)" in acts && "aspectRatio(0.9f)" !in acts)
        // options keep their selected state after checking, and sit in a selectable group
        listOf("screens/LevelTest.kt", "screens/Listening.kt", "screens/Misc.kt", "screens/Pronunciation.kt", "screens/Study.kt").forEach { f ->
            val t = text(f)
            assertTrue("$f: options in a selectableGroup", "Modifier.selectableGroup()" in t)
            assertFalse("$f: selected dropped after checking", Regex("""selected = (open|qPick == null|vPick == null) && """).containsMatchIn(t))
        }
        // the latest block runs without restarting the loop
        assertTrue("rememberUpdatedState(block)" in body("components/Common.kt", "fun LaunchedWhileStarted("))
    }
}

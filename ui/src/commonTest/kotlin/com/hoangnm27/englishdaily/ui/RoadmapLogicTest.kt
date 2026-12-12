package com.hoangnm27.englishdaily.ui

import com.hoangnm27.englishdaily.data.CardState
import com.hoangnm27.englishdaily.data.Example
import com.hoangnm27.englishdaily.data.GlobalLesson
import com.hoangnm27.englishdaily.data.GrammarLesson
import com.hoangnm27.englishdaily.data.IpaSound
import com.hoangnm27.englishdaily.data.ListeningUnit
import com.hoangnm27.englishdaily.data.Pillar
import com.hoangnm27.englishdaily.data.PlanTask
import com.hoangnm27.englishdaily.data.ShadowSet
import com.hoangnm27.englishdaily.data.VocabTopic
import com.hoangnm27.englishdaily.data.Word
import com.hoangnm27.englishdaily.ui.components.LevelFilter
import com.hoangnm27.englishdaily.ui.screens.HeaderNote
import com.hoangnm27.englishdaily.ui.screens.RoadmapCounts
import com.hoangnm27.englishdaily.ui.screens.RoadmapUi
import com.hoangnm27.englishdaily.ui.screens.StepCount
import com.hoangnm27.englishdaily.ui.screens.StepState
import com.hoangnm27.englishdaily.ui.screens.roadmapCounts
import com.hoangnm27.englishdaily.ui.screens.roadmapCredits
import com.hoangnm27.englishdaily.ui.screens.roadmapStepOf
import com.hoangnm27.englishdaily.ui.screens.roadmapUi
import com.hoangnm27.englishdaily.ui.screens.headerDescription
import com.hoangnm27.englishdaily.ui.screens.headerNote
import com.hoangnm27.englishdaily.ui.screens.showsTestButton
import com.hoangnm27.englishdaily.ui.screens.stepDescription
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class RoadmapLogicTest {
    private fun c(done: Int, total: Int) = StepCount(done, total)

    /** Counts with every step started, so each state test changes one thing. */
    private fun counts(
        ipa: StepCount = c(5, 44), shadow: StepCount = c(0, 10), grammar: StepCount = c(4, 20), vocab: StepCount = c(12, 100),
        listening: StepCount = c(1, 8), roleplay: StepCount = c(0, 6), story: StepCount = c(0, 4), global: StepCount = c(0, 3),
    ) = RoadmapCounts(ipa, shadow, grammar, vocab, listening, roleplay, story, global)

    private fun task(id: String, done: Boolean = false, route: String = id) =
        PlanTask(id, Pillar.GRAMMAR, "t-$id", "s", route, 5, done)

    private fun plan(done: Set<String> = emptySet(), pronRoute: String = "ipa/p") = listOf(
        task("pron", "pron" in done, pronRoute), task("grammar", "grammar" in done, "grammar/g01"), task("vocab", "vocab" in done, "vocab/session"),
        task("listen", "listen" in done, "listen/l01"), task("speak", "speak" in done, "story/m01"), task("check", "check" in done),
    )

    private val prog = Triple("A1", 34, "A2" as String?)

    private fun ui(
        level: String? = "A1", filter: LevelFilter = LevelFilter(true, "A1"), counts: RoadmapCounts? = counts(),
        plan: List<PlanTask>? = plan(), levelProgress: Triple<String, Int, String?>? = prog,
    ) = roadmapUi(level, filter, counts, plan, levelProgress)

    // ---------- loading ----------

    @Test fun nullUntilEverythingHasLoaded() {
        assertNotNull(ui())
        assertNull(ui(level = null))
        assertNull(ui(filter = LevelFilter(false, null)))
        assertNull(ui(counts = null))
        assertNull(ui(plan = null))
        assertNull(ui(levelProgress = null))
    }

    // ---------- states ----------

    @Test fun newA1LearnerHasEmptySpeakingStepsAndTodayOnTheNextPlanTask() {
        val u = ui(counts = counts(ipa = c(0, 44), grammar = c(0, 20), vocab = c(0, 100), listening = c(0, 8), roleplay = c(0, 0), story = c(0, 0), global = c(0, 0)))!!
        assertEquals(StepState.NotStarted, u.steps[0].state)
        assertEquals(StepState.Empty, u.steps[5].state)
        assertEquals(StepState.Empty, u.steps[6].state)
        assertEquals(c(0, 0), u.steps[5].count)
        assertEquals(listOf(1), u.steps.filter { it.today != null }.map { it.n })
        assertEquals("pron", u.steps[0].today!!.id)
    }

    @Test fun skipsIpaFromB2() {
        val u = ui(level = "B2", filter = LevelFilter(true, "B2"), plan = plan(pronRoute = "shadow/s1"), levelProgress = Triple("B2", 10, "C1"))!!
        assertEquals(StepState.Skipped, u.steps[0].state)
        assertEquals(2, u.steps.first { it.today != null }.n)
        assertEquals(StepState.Started, ui(level = "B1", filter = LevelFilter(true, "B1"))!!.steps[0].state)
    }

    @Test fun doneStartedNotStartedAndTotalZero() {
        val u = ui(counts = counts(grammar = c(20, 20), shadow = c(3, 10), vocab = c(0, 100), listening = c(0, 0)))!!
        assertEquals(StepState.Done, u.steps[2].state)
        assertEquals(StepState.Started, u.steps[1].state)
        assertEquals(StepState.NotStarted, u.steps[3].state)
        assertEquals(StepState.Empty, u.steps[4].state)
    }

    @Test fun anotherLevelAndAllLevelsShowCountersOnly() {
        listOf("B1", null).forEach { f ->
            val u = ui(filter = LevelFilter(true, f))!!
            assertTrue(u.steps.all { it.state == null && it.today == null }, "filter $f")
            assertEquals(c(4, 20), u.steps[2].count)
            assertFalse(u.levelFinished)
        }
    }

    @Test fun stepSixAddsRoleplaysAndStories() {
        val u = ui(counts = counts(roleplay = c(2, 6), story = c(1, 4)))!!
        assertEquals(c(3, 10), u.steps[5].count)
        assertEquals(c(2, 6), u.roleplay)
        assertEquals(c(1, 4), u.story)
        assertNull(u.steps[5].route)
    }

    @Test fun levelFinishedWhenEveryStepIsDoneSkippedOrEmpty() {
        val done = counts(ipa = c(44, 44), shadow = c(10, 10), grammar = c(20, 20), vocab = c(100, 100), listening = c(8, 8), roleplay = c(0, 0), story = c(0, 0), global = c(3, 3))
        assertTrue(ui(counts = done)!!.levelFinished)
        assertFalse(ui(counts = done.copy(global = c(2, 3)))!!.levelFinished)
        // B2: step 1 is Skipped whatever its count
        val b2 = done.copy(ipa = c(0, 44))
        assertTrue(ui(level = "B2", filter = LevelFilter(true, "B2"), counts = b2, levelProgress = Triple("B2", 100, "C1"))!!.levelFinished)
    }

    @Test fun skippedStepOutranksDone() {
        val u = ui(level = "C1", filter = LevelFilter(true, "C1"), counts = counts(ipa = c(44, 44)), levelProgress = Triple("C1", 10, null))!!
        assertEquals(StepState.Skipped, u.steps[0].state)
    }

    // ---------- Hom nay ----------

    @Test fun everyPlanTaskMapsToItsStep() {
        assertEquals(1, roadmapStepOf(task("pron", route = "ipa/p")))
        assertEquals(2, roadmapStepOf(task("pron", route = "shadow/s1")))
        assertEquals(3, roadmapStepOf(task("grammar")))
        assertEquals(4, roadmapStepOf(task("vocab")))
        assertEquals(5, roadmapStepOf(task("listen")))
        assertEquals(6, roadmapStepOf(task("speak", route = "roleplay/r1")))
        assertEquals(6, roadmapStepOf(task("speak", route = "tutor")))
        assertNull(roadmapStepOf(task("check")))
        assertNull(roadmapStepOf(task("something-new")))
    }

    @Test fun todayMovesWithThePlanLikeHomesNextStep() {
        listOf(
            emptySet<String>() to 1, setOf("pron") to 3, setOf("pron", "grammar") to 4, setOf("pron", "grammar", "vocab") to 5,
            setOf("pron", "grammar", "vocab", "listen") to 6,
        ).forEach { (done, step) ->
            val p = plan(done)
            val u = ui(plan = p)!!
            assertEquals(step, u.steps.single { it.today != null }.n, "done $done")
            assertEquals(p.first { !it.done }.id, u.steps.single { it.today != null }.today!!.id)
        }
    }

    @Test fun onlyTheCheckLeftPutsNoMarkerAndIsNotFinished() {
        val u = ui(plan = plan(setOf("pron", "grammar", "vocab", "listen", "speak")))!!
        assertTrue(u.steps.all { it.today == null })
        assertFalse(u.planFinished)
    }

    @Test fun finishedPlanHasNoMarkerAndSaysSo() {
        val u = ui(plan = plan(setOf("pron", "grammar", "vocab", "listen", "speak", "check")))!!
        assertTrue(u.steps.all { it.today == null })
        assertTrue(u.planFinished)
    }

    @Test fun markerOnAnEmptyStep() {
        val u = ui(counts = counts(roleplay = c(0, 0), story = c(0, 0)), plan = plan(setOf("pron", "grammar", "vocab", "listen")))!!
        val s = u.steps[5]
        assertEquals(StepState.Empty, s.state)
        assertNotNull(s.today)
    }

    // ---------- counts ----------

    private fun grammar(id: String, level: String) = GrammarLesson(id, id, id, level, "", "x", emptyList(), emptyList())
    private fun listening(id: String, level: String, tracks: List<String> = emptyList()) = ListeningUnit(id, id, id, level, emptyList(), emptyList(), tracks)
    private fun shadow(id: String, level: String, tracks: List<String> = emptyList()) = ShadowSet(id, "", level, id, id, "k", listOf(Example("a", "b")), tracks)
    private fun topic(id: String, level: String, n: Int, tracks: List<String> = emptyList()) =
        VocabTopic(id, id, id, level, List(n) { Word("w$it", "n", "v", "e") }, tracks)
    private fun ipa(id: String) = IpaSound(id, id, "consonant", emptyList(), "")
    private fun global(id: String, level: String, practice: String) = GlobalLesson(id, id, id, level, "", emptyList(), emptyList(), practice)

    @Test fun countsFollowLevelAndTracks() {
        val ids = setOf("g1", "ipa:a", "l1", "l3", "s1", "r9")
        val cards = listOf(CardState("t1:w0", "t1", 1, 0), CardState("t1:w1", "t1", 1, 0), CardState("t2:w0", "t2", 1, 0))
        fun counts(level: String?, tracks: Set<String>?) = roadmapCounts(
            level, tracks, ids, cards,
            ipa = listOf(ipa("a"), ipa("b")),
            shadowing = listOf(shadow("s1", "A1"), shadow("s2", "A1", listOf("it")), shadow("s3", "B1")),
            grammar = listOf(grammar("g1", "A1"), grammar("g2", "B1")),
            vocab = listOf(topic("t1", "A1", 5), topic("t2", "B1", 4, listOf("it"))),
            listening = listOf(listening("l1", "A1"), listening("l2", "A1", listOf("it")), listening("l3", "B1", listOf("hr"))),
            roleplays = emptyList(), stories = emptyList(),
            global = listOf(global("x1", "A1", "r9"), global("x2", "A1", "")),
        )
        val a1 = counts("A1", null)
        assertEquals(c(1, 2), a1.ipa)               // IPA has no level
        assertEquals(c(1, 2), a1.shadow)
        assertEquals(c(1, 1), a1.grammar)
        assertEquals(c(2, 5), a1.vocab)             // words with a card
        assertEquals(c(1, 2), a1.listening)
        assertEquals(c(0, 0), a1.roleplay)
        assertEquals(c(1, 2), a1.global)
        // A nurse sees neither the IT shadowing set nor the IT listening unit
        val nurse = counts("A1", setOf("healthcare"))
        assertEquals(c(1, 1), nurse.shadow)
        assertEquals(c(1, 1), nurse.listening)
        // every level
        val all = counts(null, null)
        assertEquals(c(1, 3), all.shadow)
        assertEquals(c(3, 9), all.vocab)
        assertEquals(c(2, 3), all.listening)
    }

    // ---------- header ----------

    private val everyStepDone = counts(ipa = c(44, 44), shadow = c(10, 10), grammar = c(20, 20), vocab = c(100, 100), listening = c(8, 8), roleplay = c(6, 6), story = c(4, 4), global = c(3, 3))

    @Test fun headerNoteByProgress() {
        assertEquals(HeaderNote.NeedEighty, headerNote(ui()!!))
        assertEquals(HeaderNote.None, headerNote(ui(levelProgress = Triple("A1", 80, "A2"))!!))
        assertEquals(HeaderNote.LevelDone, headerNote(ui(counts = everyStepDone, levelProgress = Triple("A1", 100, "A2"))!!))
    }

    @Test fun theHighestLevelWinsOverLevelFinished() {
        val c1 = ui(level = "C1", filter = LevelFilter(true, "C1"), counts = everyStepDone, levelProgress = Triple("C1", 100, null))!!
        assertTrue(c1.levelFinished)
        assertEquals(HeaderNote.Highest, headerNote(c1))
        assertFalse(showsTestButton(c1))
        assertEquals("Cấp C1, đã xong 100%, cấp cao nhất", headerDescription(c1))
    }

    @Test fun testButtonFrom80PercentOrWhenTheLevelIsDone() {
        assertFalse(showsTestButton(ui()!!))
        assertTrue(showsTestButton(ui(levelProgress = Triple("A1", 80, "A2"))!!))
        assertTrue(showsTestButton(ui(counts = everyStepDone, levelProgress = Triple("A1", 50, "A2"))!!))
    }

    @Test fun headerIsOneSentenceWithoutArrows() {
        assertEquals("Cấp A1, đã xong 34%, tiếp theo A2, xong 80% để làm bài kiểm tra lên cấp", headerDescription(ui()!!))
        val done = ui(plan = plan(setOf("pron", "grammar", "vocab", "listen", "speak", "check")), levelProgress = Triple("A1", 85, "A2"))!!
        assertEquals("Cấp A1, đã xong 85%, tiếp theo A2, xong bài hôm nay", headerDescription(done))
        assertFalse("->" in headerDescription(ui()!!))
    }

    // ---------- words ----------

    @Test fun stepSentenceForAScreenReader() {
        val s = ui()!!.steps
        assertEquals("Bước 3, Ngữ pháp, đang học, 4 trên 20 bài", stepDescription(s[2]))
        val today = ui(plan = plan(setOf("pron")))!!.steps[2]
        assertEquals("Bước 3, Ngữ pháp, đang học, 4 trên 20 bài, hôm nay", stepDescription(today))
        assertEquals("Bước 4, Từ vựng, đang học, 12 trên 100 từ", stepDescription(s[3]))
        assertEquals("Bước 2, Ngữ điệu, chưa bắt đầu", stepDescription(s[1]))
        val e = ui(counts = counts(global = c(0, 0)))!!.steps[6]
        assertEquals("Bước 7, Giao tiếp quốc tế, chưa có bài", stepDescription(e))
        val skipped = ui(level = "B2", filter = LevelFilter(true, "B2"), plan = plan(pronRoute = "shadow/s1"), levelProgress = Triple("B2", 10, "C1"))!!.steps[0]
        assertEquals("Bước 1, Âm IPA, bỏ qua, 5 trên 44 âm", stepDescription(skipped))
    }

    @Test fun stepsAreNamedWithoutTheNumber() {
        assertEquals(
            listOf("Âm IPA", "Ngữ điệu", "Ngữ pháp", "Từ vựng", "Nghe chép chính tả", "Phản xạ nói", "Giao tiếp quốc tế"),
            ui()!!.steps.map { it.title },
        )
        assertEquals(listOf(1, 2, 3, 4, 5, 6, 7), ui()!!.steps.map { it.n })
        assertTrue(ui()!!.steps.all { it.benefit.isNotBlank() })
    }

    @Test fun creditsCoverEveryStepAndKeepBooksOutOfTheCards() {
        val r: RoadmapUi = ui()!!
        listOf("A1", "B2", "C1", null).forEach { l ->
            val cr = roadmapCredits(l)
            assertEquals(7, cr.size)
            assertEquals(r.steps.map { it.title }, cr.map { it.first })
            assertFalse(cr.any { "(sách trong video)" in it.second }, "level $l")
        }
        assertTrue("Rachel's English" in roadmapCredits("A1")[0].second && "English with Lucy" in roadmapCredits("A1")[0].second)
        listOf("A1", "A2", "B1", "B2", "C1", null).forEach { l ->
            assertTrue("A.J. Hoge" in roadmapCredits(l)[5].second && "(sách gợi ý trong video gốc)" in roadmapCredits(l)[5].second, "step 6 at $l")
        }
        // every book the old cards marked "(sách trong video)" is marked in the sheet
        listOf(2, 3, 4).forEach { i -> assertTrue("(sách gợi ý trong video gốc)" in roadmapCredits("A2")[i].second, "step ${i + 1}") }
        assertTrue("sách gợi ý trong video gốc" in roadmapCredits("A1")[2].second)
        assertFalse(r.steps.any { s -> listOf("Rachel", "Hoge", "Singsing", "Grammar in Use").any { it in s.benefit } })
    }
}

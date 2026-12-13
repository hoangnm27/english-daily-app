package com.hoangnm27.englishdaily.ui

import com.hoangnm27.englishdaily.data.LevelTest
import com.hoangnm27.englishdaily.data.PlacementFile
import com.hoangnm27.englishdaily.data.PlacementQ
import com.hoangnm27.englishdaily.data.Persona
import com.hoangnm27.englishdaily.data.SpeakPrompt
import com.hoangnm27.englishdaily.ui.components.isTopEntry
import com.hoangnm27.englishdaily.ui.platform.Features
import com.hoangnm27.englishdaily.ui.screens.AiErrorKind
import com.hoangnm27.englishdaily.ui.screens.ExplanationBlock
import com.hoangnm27.englishdaily.ui.screens.OnboardingStep
import com.hoangnm27.englishdaily.ui.screens.PendingHide
import com.hoangnm27.englishdaily.ui.screens.TestPhase
import com.hoangnm27.englishdaily.ui.screens.TestProgress
import com.hoangnm27.englishdaily.ui.screens.aiErrorText
import com.hoangnm27.englishdaily.ui.screens.asksReminderHour
import com.hoangnm27.englishdaily.ui.screens.boldEnglish
import com.hoangnm27.englishdaily.ui.screens.defaultLevel
import com.hoangnm27.englishdaily.ui.screens.emailMissing
import com.hoangnm27.englishdaily.ui.screens.emailOutcome
import com.hoangnm27.englishdaily.ui.screens.englishRuns
import com.hoangnm27.englishdaily.ui.screens.explanationBlocks
import com.hoangnm27.englishdaily.ui.screens.levelCardAction
import com.hoangnm27.englishdaily.ui.screens.notifyCardVisible
import com.hoangnm27.englishdaily.ui.screens.onboardingSteps
import com.hoangnm27.englishdaily.ui.screens.personaFlag
import com.hoangnm27.englishdaily.ui.screens.personaFlagCodes
import com.hoangnm27.englishdaily.ui.screens.personaRowText
import com.hoangnm27.englishdaily.ui.screens.shouldPersist
import com.hoangnm27.englishdaily.ui.screens.stepSemantics
import com.hoangnm27.englishdaily.ui.screens.swipeDirection
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The pure rules of 3.20.0: first run, tests that can be left, the practice screens, grammar text and the flashcard swipe. */
class PracticeOnboardingTest {
    // ---------- onboarding ----------

    @Test fun everyPlatformShowsTheSameFourSteps() {
        val steps = listOf(Features.All, Features.All.copy(reminders = false, tutor = false, pronLab = false)).map { onboardingSteps(it) }
        steps.forEach { assertEquals(listOf(OnboardingStep.Intro, OnboardingStep.About, OnboardingStep.Tracks, OnboardingStep.Placement), it) }
        assertTrue(asksReminderHour(Features.All))
        assertFalse(asksReminderHour(Features.All.copy(reminders = false)))
        assertEquals("Bước 2 trên 4", stepSemantics(1, 4))
    }

    @Test fun reminderCardShowsOnceForAnAdultWhereRemindersExist() {
        val f = Features.All
        assertTrue(notifyCardVisible(false, f, false, false, NotifStatus.NotDetermined))
        assertTrue(notifyCardVisible(false, f, false, true, NotifStatus.Denied)) // on, but the system would not show it
        assertFalse(notifyCardVisible(false, f, false, true, NotifStatus.Authorized))
        assertFalse(notifyCardVisible(true, f, false, false, NotifStatus.NotDetermined)) // answered once
        assertFalse(notifyCardVisible(false, f, true, false, NotifStatus.NotDetermined)) // a kid
        assertFalse(notifyCardVisible(false, f.copy(reminders = false), false, false, NotifStatus.NotDetermined))
        assertFalse(notifyCardVisible(false, f, false, false, null)) // status not read yet
    }

    // ---------- placement and weekly test ----------

    private fun q(id: String, skill: String, level: String) = PlacementQ(id, skill, level, "p", options = listOf("a", "b"), answer = "a")
    private val file = PlacementFile(
        questions = listOf("grammar", "vocab", "listening").flatMap { s -> listOf("A1", "A2", "B1").flatMap { l -> (1..4).map { q("$s-$l-$it", s, l) } } },
        speaking = listOf(SpeakPrompt("A1", "say a"), SpeakPrompt("A2", "say b"), SpeakPrompt("B1", "say c"), SpeakPrompt("B1", "say d")),
    )

    @Test fun answeringSkippingAndGoingBackMoveOneStepEach() {
        var t = TestProgress(listOf("q1", "q2", "q3"), listOf("say"), startedAt = 5)
        assertEquals(4, t.total)
        t = t.answer(true).answer(false)
        assertEquals(2, t.idx)
        assertEquals(setOf("q1"), t.correctIds())
        t = t.back()
        assertEquals(1, t.idx)
        // Going back after a skip drops the skip, and the question can be answered again.
        t = t.skip()
        assertEquals(2, t.idx)
        t = t.back().answer(true)
        assertEquals(setOf("q1", "q2"), t.correctIds())
        // The first step has no step before it.
        assertEquals(t.back().back().back().idx, 0)
        assertEquals(0, TestProgress(listOf("a"), emptyList(), startedAt = 1).back().idx)
        // The speaking step comes after the questions, with its score clamped.
        t = t.answer(true)
        assertFalse(t.inQuestions)
        t = t.speak(140)
        assertTrue(t.finished)
        assertEquals(listOf(100), t.speakScores())
        assertEquals(t, t.answer(true)) // nothing past the end
    }

    @Test fun savedStateKeepsTheWeeklyQuestionsPromptsAndPhase() {
        val t = TestProgress.start("weekly", file, now = 42L, random = Random(7)).answer(true).answer(false).withPhase(TestPhase.Saving)
        val back = TestProgress.fromSaveable(t.toSaveable())
        assertEquals(t, back)
        assertEquals(t.questionIds, back.questionIds)
        assertEquals(t.promptTexts, back.promptTexts)
        assertEquals(42L, back.startedAt)
        // The restore must not draw a new shuffle: only the saved lists count.
        assertEquals(TestProgress.start("weekly", file, 42L, Random(7)).questionIds, back.questionIds)
    }

    @Test fun placementIsTheFixedListAndWeeklyTakesTwoPerSkillAndLevel() {
        val p = TestProgress.start("placement", file, 1L)
        assertEquals(file.questions.map { it.id }, p.questionIds)
        assertEquals(listOf("say a", "say b", "say c"), p.promptTexts)
        val w = TestProgress.start("weekly", file, 1L)
        assertEquals(3 * 3 * 2, w.questionIds.size)
        assertEquals(2, w.promptTexts.size)
    }

    @Test fun aTestIsWrittenOnceEvenWhenTheResultScreenIsRestored() {
        val row = { at: Long, kind: String -> LevelTest(at = at, kind = kind, cefr = "B1", grammar = 1, vocab = 1, listening = 1, speaking = 1) }
        assertTrue(shouldPersist(emptyList(), "weekly", 100))
        assertFalse(shouldPersist(listOf(row(100, "weekly")), "weekly", 100)) // process died in `saving`, row is there
        assertFalse(shouldPersist(listOf(row(150, "weekly")), "weekly", 100))
        assertTrue(shouldPersist(listOf(row(99, "weekly")), "weekly", 100)) // an older test
        assertTrue(shouldPersist(listOf(row(150, "placement")), "weekly", 100)) // another kind
    }

    // ---------- progress level card ----------

    @Test fun theLevelCardOffersThePlacementTestUntilThereIsOne() {
        val none = levelCardAction(emptyList())
        assertEquals("test/placement", none.route)
        assertEquals("Làm bài kiểm tra đầu vào", none.label)
        val some = levelCardAction(listOf(LevelTest(kind = "placement", cefr = "A2", grammar = 1, vocab = 1, listening = 1, speaking = 1)))
        assertEquals("test/weekly", some.route)
        assertEquals("Kiểm tra lại ngay", some.label)
    }

    // ---------- snackbar, email, AI, level ----------

    @Test fun onlyTheTopEntryDrawsTheSnackbarHost() {
        assertTrue(isTopEntry("a", "a"))
        assertFalse(isTopEntry("a", "b"))
        assertTrue(isTopEntry(null, "b")) // a host outside the graph always draws
        assertTrue(isTopEntry("a", null))
    }

    @Test fun anEmailPassesAtFourAndCanBeConfirmedBelow() {
        listOf(3, 4, 5).forEach { n ->
            assertEquals(if (n >= 4) 100 else null, emailOutcome(n, false), "$n unconfirmed")
            assertEquals(if (n >= 4) 100 else 60, emailOutcome(n, true), "$n confirmed")
        }
        assertEquals("Còn thiếu: a; c", emailMissing(listOf(false to "a", true to "b", false to "c")))
        assertNull(emailMissing(listOf(true to "a")))
    }

    @Test fun aiErrorsNeverShowTheException() {
        AiErrorKind.entries.forEach { k ->
            val t = aiErrorText(k)
            assertTrue(t.isNotBlank())
            assertFalse("Exception" in t || "null" in t || "java" in t, t)
        }
    }

    @Test fun globalStartsOnTheLearnersLevelOnlyWhenThatLevelHasLessons() {
        val counts = mapOf("A2" to 5, "B1" to 8, "B2" to 3)
        assertNull(defaultLevel("A1", counts)) // no A1 lesson: all levels, not an empty list
        assertEquals("B1", defaultLevel("B1", counts))
        assertNull(defaultLevel("C2", counts))
        assertEquals("A1", defaultLevel("A1", counts + ("A1" to 2))) // switches by itself once A1 has content
    }

    // ---------- Vi-En hide with undo ----------

    @Test fun undoBeforeTheCommitWritesNothing() {
        val (s1, written1) = PendingHide<String>().hide("A")
        assertNull(written1)
        val s2 = s1.undo()
        assertNull(s2.pending)
        val (s3, written3) = s2.commit()
        assertNull(written3)
        assertNull(s3.pending)
    }

    @Test fun commitWritesThePendingPhraseOnce() {
        val (s, _) = PendingHide<String>().hide("A")
        val (s2, w) = s.commit()
        assertEquals("A", w)
        assertNull(s2.commit().second) // "Tiếp" on the last phrase after the snackbar closed: no second write
    }

    @Test fun hidingTwoPhrasesCommitsTheFirstAndUndoKeepsIt() {
        val (a, _) = PendingHide<String>().hide("A")
        val (b, committed) = a.hide("B")
        assertEquals("A", committed) // A is written when B is hidden
        val afterUndo = b.undo()
        assertNull(afterUndo.pending) // B is back; A stays hidden, already written
        assertNull(afterUndo.commit().second)
    }

    // ---------- personas ----------

    @Test fun everyPersonaFlagIsATwoLetterRegionalIndicatorPair() {
        personaFlagCodes.values.forEach { cps ->
            assertEquals(2, cps.size)
            cps.forEach { assertTrue(it in 0x1F1E6..0x1F1FF) }
        }
        assertEquals("\uD83C\uDDEC\uD83C\uDDE7", personaFlag("p_uk"))
        assertEquals("", personaFlag("p_zz"))
        val p = Persona("p_in", "India", "Ấn Độ", "en-IN", "Priya", "PO", "B1", "x", systemPrompt = "s")
        assertEquals("Priya, Ấn Độ, 2 trên 5 bài", personaRowText(p, 2, 5))
    }

    // ---------- grammar explanation ----------

    @Test fun anExplanationWithATableHasRuleStructureAndUsage() {
        val text = "Be nghĩa là là.\n\nI am | I'm\nhe is | he's\n\nDùng be để nói nghề nghiệp: I am a tester.\n\nKhi nói, hay dùng dạng rút gọn."
        val b = explanationBlocks(text)
        assertEquals(
            listOf(
                ExplanationBlock.Rule("Be nghĩa là là."),
                ExplanationBlock.Structure(listOf("I am" to "I'm", "he is" to "he's")),
                ExplanationBlock.Usage("Dùng be để nói nghề nghiệp: I am a tester."),
                ExplanationBlock.Usage("Khi nói, hay dùng dạng rút gọn."),
            ),
            b,
        )
    }

    @Test fun twoParagraphsAreARuleAndOneCard() {
        val b = explanationBlocks("Quy tắc một.\n\nThêm một ý.")
        assertEquals(listOf(ExplanationBlock.Rule("Quy tắc một."), ExplanationBlock.Usage("Thêm một ý.")), b)
        assertEquals(emptyList(), explanationBlocks(""))
    }

    @Test fun aMistakesParagraphIsItsOwnCollapsedBlock() {
        val b = explanationBlocks("Quy tắc.\n\nCách dùng.\n\nLỗi hay gặp: Walking to the office, my phone rang.")
        assertTrue(b.last() is ExplanationBlock.Mistakes)
        assertEquals(1, b.count { it is ExplanationBlock.Mistakes })
        assertEquals(1, b.count { it is ExplanationBlock.Rule })
    }

    private fun bold(text: String): List<String> = englishRuns(text).map { text.substring(it.first, it.last + 1) }

    @Test fun vietnameseWordsAreNeverCutOrBold() {
        assertEquals(emptyList(), bold("Tiếp tục làm bài, nhé."))
        assertEquals(emptyList(), bold("khi hai việc xảy ra cho ngay"))
        assertEquals(emptyList(), bold("Dùng khi hai việc cùng lúc"))
        // A single bare English word in prose stays plain.
        assertEquals(emptyList(), bold("Dùng bug để nói về lỗi."))
    }

    @Test fun stopListWordsStayPlainAfterAColonAndInsideQuotes() {
        assertEquals(emptyList(), bold("Ví dụ: cho"))
        assertEquals(emptyList(), bold("Ví dụ: khi hai"))
        assertEquals(emptyList(), bold("Câu \"ngay\" nghĩa là"))
        assertEquals(listOf("I am a tester"), bold("Dùng be để nói nghề: I am a tester."))
        assertEquals(listOf("She is tired"), bold("Ví dụ: cho She is tired"))
    }

    @Test fun englishRunsFindQuotesApostrophesDigitsAndRuns() {
        assertEquals(listOf("said"), bold("Nghĩa của \"said\" là nói."))
        assertEquals(listOf("I'm"), bold("Rút gọn thành I'm khi nói."))
        assertEquals(listOf("V3"), bold("Dùng V3 sau have."))
        assertEquals(listOf("have worked"), bold("Dạng have worked rất hay gặp."))
        assertEquals(listOf("I am a tester", "She is tired"), bold("Dùng be: I am a tester. Rồi She is tired."))
    }

    @Test fun boldEnglishStylesExactlyTheRuns() {
        val a = boldEnglish("Dạng have worked ở đây")
        assertEquals("Dạng have worked ở đây", a.text)
        assertEquals(1, a.spanStyles.size)
        assertEquals(5, a.spanStyles[0].start)
        assertEquals(16, a.spanStyles[0].end)
    }

    // ---------- flashcard swipe ----------

    @Test fun aSwipeCountsPastFortyPercentOfTheWidth() {
        assertEquals(-1, swipeDirection(-401f, 1000f))
        assertEquals(1, swipeDirection(400f, 1000f))
        assertEquals(0, swipeDirection(399f, 1000f))
        assertEquals(0, swipeDirection(-100f, 1000f))
        assertEquals(0, swipeDirection(500f, 0f))
    }
}

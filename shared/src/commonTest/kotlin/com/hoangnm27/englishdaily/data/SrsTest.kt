package com.hoangnm27.englishdaily.data

import kotlin.test.assertEquals
import kotlin.test.Test

class SrsTest {
    private fun card(stage: Int) = CardState("k", "t", stage = stage, dueDay = today())

    @Test fun intervalsFollowTheVideo() {
        // 3 days, 1 week, 2 weeks, 3 weeks, 1 month
        assertEquals(listOf(3, 7, 14, 21, 30), Srs.intervals)
    }

    @Test fun newCardIsDueInThreeDays() {
        val c = Srs.learnedNow("k", "t")
        assertEquals(1, c.stage)
        assertEquals(today() + 3, c.dueDay)
    }

    @Test fun rememberedCardMovesOneStep() {
        val c = Srs.review(card(1), remembered = true)
        assertEquals(2, c.stage)
        assertEquals(today() + 7, c.dueDay)
        assertEquals(today() + 30, Srs.review(card(4), true).dueDay)
    }

    @Test fun lastStepMastersTheCard() {
        assertEquals(Srs.MASTERED, Srs.review(card(5), true).stage)
    }

    @Test fun forgottenCardGoesBackAndIsDueTomorrow() {
        val c = Srs.review(card(3), remembered = false)
        assertEquals(2, c.stage)
        assertEquals(today() + 1, c.dueDay)
        assertEquals(1, c.lapses)
        assertEquals(1, Srs.review(card(1), false).stage)
    }
}

class SrsGradeTest {
    private fun card(stage: Int) = CardState("k", "t", stage = stage, dueDay = today())

    @Test fun easyAndForgotMatchTheTwoOutcomeReview() {
        listOf(1, 3, 5).forEach { st ->
            val easy = Srs.review(card(st), Grade.Easy)
            val yes = Srs.review(card(st), true)
            assertEquals(yes.stage, easy.stage, "easy stage at $st")
            assertEquals(yes.dueDay, easy.dueDay, "easy due at $st")
            val forgot = Srs.review(card(st), Grade.Forgot)
            val no = Srs.review(card(st), false)
            assertEquals(no.stage, forgot.stage, "forgot stage at $st")
            assertEquals(no.dueDay, forgot.dueDay, "forgot due at $st")
            assertEquals(no.lapses, forgot.lapses, "forgot lapses at $st")
        }
    }

    @Test fun hardKeepsTheStageAndComesBackAtHalfTheInterval() {
        // intervals: stage 1 = 3 days, stage 3 = 14, stage 5 = 30
        val one = Srs.review(card(1), Grade.Hard)
        assertEquals(1, one.stage)
        assertEquals(today() + 1, one.dueDay) // 3 / 2 = 1
        assertEquals(0, one.lapses)
        val three = Srs.review(card(3), Grade.Hard)
        assertEquals(3, three.stage)
        assertEquals(today() + 7, three.dueDay)
        val five = Srs.review(card(5), Grade.Hard)
        assertEquals(5, five.stage)
        assertEquals(today() + 15, five.dueDay)
        assertEquals(0, five.lapses)
    }

    @Test fun hardNeverComesBackSoonerThanTomorrow() {
        assertEquals(today() + 1, Srs.review(card(0), Grade.Hard).dueDay)
    }

    @Test fun aMasteredCardIsLeftAloneByEveryGrade() {
        val m = CardState("k", "t", stage = Srs.MASTERED, dueDay = Long.MAX_VALUE / 2, lapses = 2, lastReviewed = 7)
        Grade.entries.forEach { g -> assertEquals(m, Srs.review(m, g), "grade $g") }
        assertEquals(m, Srs.review(m, true))
        assertEquals(m, Srs.review(m, false))
    }
}

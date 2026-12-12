package com.hoangnm27.englishdaily.data

import org.junit.Assert.assertEquals
import org.junit.Test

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

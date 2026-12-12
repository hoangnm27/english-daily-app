package com.hoangnm27.englishdaily.ui

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class MotionTest {
    private fun kind(from: String?, to: String?, pop: Boolean = false, next: Boolean = false, reduce: Boolean = false) =
        transitionKind(from, to, pop, next, reduce)

    @Test fun tabToTabCrossFades() {
        assertEquals(TransitionKind.TabFade, kind("home", "practice"))
        assertEquals(TransitionKind.TabFade, kind("progress", "home", pop = true))
    }

    @Test fun tabToLessonPushesAndBackPops() {
        assertEquals(TransitionKind.Push, kind("practice", "grammar"))
        assertEquals(TransitionKind.Push, kind("grammar", "grammar/g01"))
        assertEquals(TransitionKind.Pop, kind("grammar/g01", "grammar", pop = true))
        assertEquals(TransitionKind.Pop, kind("grammar", "practice", pop = true))
    }

    @Test fun reduceMotionIsAlwaysAShortFade() {
        assertEquals(TransitionKind.Fade, kind("home", "practice", reduce = true))
        assertEquals(TransitionKind.Fade, kind("practice", "grammar", reduce = true))
        assertEquals(TransitionKind.Fade, kind("grammar/g01", "grammar", pop = true, reduce = true))
        assertEquals(TransitionKind.Fade, kind("grammar/g01", "listen/l1", next = true, reduce = true))
    }

    @Test fun nextLessonFadesInsteadOfSliding() {
        assertEquals(TransitionKind.NextLesson, kind("grammar/g01", "listen/l1", next = true))
        // Back out of the next lesson to Home is part of the same change of entries.
        assertEquals(TransitionKind.NextLesson, kind("listen/l1", "home", pop = true, next = true))
    }

    @Test fun nextLessonIsRecognisedByTheRecordedEntryId() {
        assertFalse(isNextLesson("a", "b", null), "nothing recorded yet")
        assertTrue(isNextLesson("a", "b", "b"), "into the recorded entry")
        assertTrue(isNextLesson("b", "home", "b"), "out of it")
        assertFalse(isNextLesson("a", "c", "b"), "an unrelated change")
        // Replaced, not cleared: the next "next lesson" records a new id and the old one stops matching.
        assertFalse(isNextLesson("a", "b", "c"))
        assertTrue(isNextLesson("b", "c", "c"))
    }

    @Test fun everyKindHasAnEnterAndAnExit() {
        TransitionKind.entries.forEach { enterFor(it); exitFor(it) }
    }
}

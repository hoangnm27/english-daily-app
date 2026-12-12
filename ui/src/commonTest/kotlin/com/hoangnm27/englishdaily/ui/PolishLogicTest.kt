package com.hoangnm27.englishdaily.ui

import com.hoangnm27.englishdaily.ui.components.lessonProgressShown
import kotlin.test.Test
import kotlin.test.assertEquals

/** Pure rules behind the 3.22.0 UI polish (docs/plans/v3.22.0-selftest-fixes.md, item C). */
class PolishLogicTest {
    @Test fun lessonBarShowsASliverAtQuestionOneAndNeverMoreThanFull() {
        assertEquals(0.03f, lessonProgressShown(0f))
        assertEquals(0.03f, lessonProgressShown(-1f))
        assertEquals(0.125f, lessonProgressShown(0.125f))
        assertEquals(1f, lessonProgressShown(1f))
        assertEquals(1f, lessonProgressShown(2f))
    }
}

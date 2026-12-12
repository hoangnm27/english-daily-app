package com.hoangnm27.englishdaily.data

import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.Test

class CefrTest {
    @Test fun ranksInOrder() {
        assertEquals(listOf(0, 1, 2, 3, 4), Cefr.levels.map { Cefr.rank(it) })
    }

    @Test fun unknownLevelRanksAsA1() {
        assertEquals(0, Cefr.rank("Z9"))
    }

    @Test fun nextLevel() {
        assertEquals("B2", Cefr.next("B1"))
        assertNull(Cefr.next("C1"))
    }
}

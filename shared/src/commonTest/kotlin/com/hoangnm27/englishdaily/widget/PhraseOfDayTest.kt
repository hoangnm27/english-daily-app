package com.hoangnm27.englishdaily.widget

import com.hoangnm27.englishdaily.data.Phrase
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.test.Test

class PhraseOfDayTest {
    private val bank = (1L..40L).map { id ->
        Phrase(en = "en $id", vi = "vi $id", level = listOf("A1", "A2", "B1", "B2", "C1")[(id % 5).toInt()], enId = id)
    }

    @Test fun sameDaySamePhrase() {
        assertEquals(PhraseOfDay.pick(bank, "B1", 20000), PhraseOfDay.pick(bank, "B1", 20000))
    }

    @Test fun changesFromDayToDay() {
        val picks = (20000L until 20007L).map { PhraseOfDay.pick(bank, "C1", it) }.toSet()
        assertTrue(picks.size >= 5, "a week should show several different phrases")
    }

    @Test fun neverAboveLevel() {
        for (day in 20000L until 20100L) {
            val p = PhraseOfDay.pick(bank, "A2", day)!!
            assertTrue(p.level == "A1" || p.level == "A2")
        }
    }

    @Test fun staysNearLevel() {
        for (day in 20000L until 20100L) {
            val p = PhraseOfDay.pick(bank, "B2", day)!!
            assertTrue(p.level == "B1" || p.level == "B2")
        }
    }

    @Test fun skipsHiddenPairs() {
        val first = PhraseOfDay.pick(bank, "C1", 20000)!!
        val next = PhraseOfDay.pick(bank, "C1", 20000, setOf("phrase:${first.enId}"))!!
        assertNotEquals(first.enId, next.enId)
    }

    @Test fun fallsBackWhenNothingAtLevel() {
        val hard = bank.filter { it.level == "C1" }
        assertEquals("C1", PhraseOfDay.pick(hard, "A1", 20000)!!.level)
    }

    @Test fun emptyBankGivesNull() {
        assertNull(PhraseOfDay.pick(emptyList(), "A2", 20000))
    }
}

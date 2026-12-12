package com.hoangnm27.englishdaily.ui

import androidx.compose.ui.unit.dp
import com.hoangnm27.englishdaily.data.IpaSound
import com.hoangnm27.englishdaily.ui.components.HowToState
import com.hoangnm27.englishdaily.ui.components.ListKind
import com.hoangnm27.englishdaily.ui.components.RowState
import com.hoangnm27.englishdaily.ui.components.doneCount
import com.hoangnm27.englishdaily.ui.components.doneHeaderText
import com.hoangnm27.englishdaily.ui.components.howToState
import com.hoangnm27.englishdaily.ui.components.rowDescription
import com.hoangnm27.englishdaily.ui.components.rowState
import com.hoangnm27.englishdaily.ui.screens.ipaDone
import com.hoangnm27.englishdaily.ui.screens.ipaDoneCount
import com.hoangnm27.englishdaily.ui.screens.ipaRingDescription
import com.hoangnm27.englishdaily.ui.screens.ipaTileDescription
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ListStateTest {
    @Test fun howToCardWaitsForTheStoredValueThenOpensOnlyOnce() {
        assertEquals(HowToState.Hidden, howToState(false, emptySet(), "grammar"))
        assertEquals(HowToState.Hidden, howToState(false, setOf("grammar"), "grammar"))
        assertEquals(HowToState.Expanded, howToState(true, emptySet(), "grammar"))
        assertEquals(HowToState.Expanded, howToState(true, setOf("ipa"), "grammar"))
        assertEquals(HowToState.Collapsed, howToState(true, setOf("ipa", "grammar"), "grammar"))
    }

    private val best = mapOf("g1" to 85, "g2" to 0, "e1" to 100, "r1" to 60)

    @Test fun scoredKindsShowTheirBestScore() {
        listOf(ListKind.Grammar, ListKind.Listening, ListKind.Shadowing, ListKind.Story, ListKind.Roleplay).forEach {
            assertEquals(RowState(true, 85), rowState(it, "g1", best), "$it")
            assertEquals(RowState(true, 0), rowState(it, "g2", best), "$it: a finished lesson at 0 is still done")
            assertEquals(RowState(false, null), rowState(it, "g9", best), "$it")
        }
    }

    @Test fun aScoredLessonUnderFiftyIsDoneButWeak() {
        val b = mapOf("a" to 12, "b" to 49, "c" to 50, "d" to 100, "e" to 3)
        listOf("a" to true, "b" to true, "c" to false, "d" to false).forEach { (id, weak) ->
            val s = rowState(ListKind.Grammar, id, b)
            assertEquals(true, s.done, id)
            assertEquals(weak, s.weak, id)
        }
        assertEquals("Present simple, cần ôn, 12 phần trăm", rowDescription("Present simple", rowState(ListKind.Grammar, "a", b)))
        assertEquals("Present simple, đã xong, 50 phần trăm", rowDescription("Present simple", rowState(ListKind.Grammar, "c", b)))
        // an unscored kind carries no score, so it is never weak even when the stored best is low
        val email = rowState(ListKind.Email, "e", b)
        assertEquals(true, email.done)
        assertEquals(false, email.weak)
        assertEquals(false, rowState(ListKind.Grammar, "none", b).weak)
    }

    @Test fun emailAndGlobalAreDoneButNeverBadged() {
        assertEquals(RowState(true, null), rowState(ListKind.Email, "e1", best))
        assertEquals(RowState(false, null), rowState(ListKind.Email, "e2", best))
        assertEquals(RowState(true, null), rowState(ListKind.Global, "r1", best))
        assertEquals(RowState(false, null), rowState(ListKind.Global, "", best))
    }

    @Test fun rowSentencesForAScreenReader() {
        assertEquals("Present simple, đã xong, 85 phần trăm", rowDescription("Present simple", RowState(true, 85)))
        assertEquals("Present simple, chưa học", rowDescription("Present simple", RowState(false, null)))
        assertEquals("Email 1, đã xong", rowDescription("Email 1", RowState(true, null)))
        assertEquals("Chợ, đã luyện", rowDescription("Chợ", RowState(true, null), "đã luyện"))
    }

    @Test fun rowSentenceKeepsTheOtherLinesOfTheRow() {
        val d = listOf("Thì hiện tại đơn", "A1", "Unit 1", "")
        assertEquals("Present simple, Thì hiện tại đơn, A1, Unit 1, đã xong, 85 phần trăm", rowDescription("Present simple", RowState(true, 85), details = d))
        assertEquals("Present simple, Thì hiện tại đơn, A1, Unit 1, chưa học", rowDescription("Present simple", RowState(false, null), details = d))
        assertEquals("Mini story 1, B1, 8 câu hỏi, đã xong", rowDescription("Mini story 1", RowState(true, null), details = listOf("B1", "8 câu hỏi")))
    }

    @Test fun beforeTheProgressHasLoadedTheRowSaysNothingAboutState() {
        assertEquals("Present simple, Thì hiện tại đơn, A1", rowDescription("Present simple", null, details = listOf("Thì hiện tại đơn", "A1")))
        assertEquals("sh, nhóm phụ âm", ipaTileDescription(IpaSound("c1", "ʃ", "consonant", listOf("sh"), ""), null, false))
    }

    @Test fun headerCountsTheRowsTheListShows() {
        assertEquals(2, doneCount(listOf("g1", "g9", "r1"), best))
        assertEquals(0, doneCount(emptyList(), best))
        // Global counts by role-play id; a lesson without one is never done.
        assertEquals(1, doneCount(listOf("r1", "", "r9"), best))
        assertEquals("6 / 20 đã xong", doneHeaderText(6, 20))
    }

    private val see = IpaSound("p2", "i:", "long_vowel", listOf("see", "tea"), "")

    @Test fun ipaTilesAreSpokenFromTheExampleAndGroup() {
        assertEquals("see, nhóm nguyên âm dài, đã xong", ipaTileDescription(see, done = true, today = false))
        assertEquals("see, nhóm nguyên âm dài, chưa học, học hôm nay", ipaTileDescription(see, done = false, today = true))
        assertEquals("sh, nhóm phụ âm, chưa học", ipaTileDescription(IpaSound("c1", "ʃ", "consonant", listOf("sh"), ""), false, false))
        assertEquals("12 trên 44 âm đã xong", ipaRingDescription(12, 44))
    }

    @Test fun ipaDoneUsesTheIpaPrefix() {
        assertTrue(ipaDone(see, setOf("ipa:p2")))
        assertFalse(ipaDone(see, setOf("p2", "g01")))
        assertEquals(1, ipaDoneCount(listOf(see, IpaSound("p3", "e", "short_vowel", listOf("bed"), "")), setOf("ipa:p2")))
    }

    @Test fun ipaColumnsFourOnPhonesSixFrom600() {
        assertEquals(4, ipaColumns(320.dp))
        assertEquals(4, ipaColumns(599.9.dp))
        assertEquals(6, ipaColumns(600.dp))
        assertEquals(6, ipaColumns(1024.dp))
    }

    @Test fun ipaColumnsDropToThreeOnPhonesWhenTheFontIsVeryLarge() {
        assertEquals(4, ipaColumns(411.dp, 1.0f))
        assertEquals(4, ipaColumns(411.dp, 1.5f))
        assertEquals(3, ipaColumns(411.dp, 1.51f))
        assertEquals(3, ipaColumns(320.dp, 2.0f))
        // A wide window has room for six whatever the font scale.
        assertEquals(6, ipaColumns(600.dp, 2.0f))
    }
}

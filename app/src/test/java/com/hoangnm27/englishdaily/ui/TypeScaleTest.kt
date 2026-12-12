package com.hoangnm27.englishdaily.ui

import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.hoangnm27.englishdaily.data.Exercise
import com.hoangnm27.englishdaily.ui.screens.ExerciseState
import com.hoangnm27.englishdaily.ui.screens.orderBank
import com.hoangnm27.englishdaily.ui.theme.AppTypography
import com.hoangnm27.englishdaily.ui.theme.KidsTypography
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Guards docs/plans/v3.10.0-type-scale.md: readable small text and the word-order exercise. */
class TypeScaleTest {
    @Test fun smallRolesAreRaisedForTheAdultTheme() {
        with(AppTypography.bodySmall) { assertEquals(14.sp, fontSize); assertEquals(20.sp, lineHeight); assertEquals(0.25.sp, letterSpacing) }
        with(AppTypography.labelMedium) { assertEquals(13.sp, fontSize); assertEquals(18.sp, lineHeight); assertEquals(0.5.sp, letterSpacing) }
        with(AppTypography.labelSmall) { assertEquals(12.sp, fontSize); assertEquals(16.sp, lineHeight); assertEquals(0.5.sp, letterSpacing) }
    }

    @Test fun labelRolesKeepTheirMediumWeight() {
        assertEquals(FontWeight.Medium, AppTypography.labelMedium.fontWeight)
        assertEquals(FontWeight.Medium, AppTypography.labelSmall.fontWeight)
    }

    @Test fun kidsTypographyKeepsItsSmallRoles() {
        // Kids screens set their own sizes; this release does not touch them (Material 3 defaults).
        assertEquals(12.sp, KidsTypography.bodySmall.fontSize)
        assertEquals(11.sp, KidsTypography.labelSmall.fontSize)
        assertEquals(12.sp, KidsTypography.labelMedium.fontSize)
    }

    @Test fun bankKeepsTheShuffleOrderAndDropsPlacedWords() {
        val shuffled = listOf(3, 0, 5, 2, 1, 4)
        assertEquals(listOf(3, 0, 5, 2, 1, 4), orderBank(shuffled, emptyList()))
        assertEquals(listOf(3, 0, 1, 4), orderBank(shuffled, listOf(5, 2)))
        // A word taken back returns to its old slot.
        assertEquals(listOf(3, 0, 2, 1, 4), orderBank(shuffled, listOf(5)))
        assertEquals(emptyList<Int>(), orderBank(shuffled, shuffled))
    }

    private fun order(vararg words: String) = Exercise(type = "order", answer = JsonPrimitive(words.joinToString(" ")), words = words.toList())

    @Test fun repeatedWordsStayApart() {
        // "the" at indices 2 and 5.
        val st = ExerciseState(order("put", "on", "the", "box", "near", "the", "door"))
        st.picked.addAll(listOf(0, 2, 3, 4, 5))
        st.picked.remove(5)
        assertEquals(listOf(0, 2, 3, 4), st.picked.toList())
        assertEquals("put the box near", st.builtText())
        assertTrue(5 in orderBank(st.shuffled, st.picked))
        assertFalse(2 in orderBank(st.shuffled, st.picked))
    }

    @Test fun takingAWordBackBlocksTheCheckAndKeepsTheOrder() {
        val st = ExerciseState(order("I", "like", "green", "tea"))
        st.picked.addAll(listOf(0, 1, 2, 3))
        assertTrue(st.canCheck)
        st.picked.remove(1)
        assertFalse(st.canCheck)
        assertEquals("I green tea", st.builtText())
    }

    @Test fun everyStatTileRowSharesOneHeight() {
        val s = File("src/main/java/com/hoangnm27/englishdaily/ui/screens").listFiles()!!
            .filter { it.name.endsWith("Tab.kt") }.joinToString("\n") { it.readText() }
        val calls = Regex("StatTile\\(Icons[^\n]*").findAll(s).map { it.value }.toList()
        assertEquals(3, calls.size)
        calls.forEach { assertTrue(it, it.contains("fillMaxHeight()")) }
    }

    @Test fun wordOrderBankReplacesTheSelectedChips() {
        val s = File("src/main/java/com/hoangnm27/englishdaily/ui/screens/Study.kt").readText()
        val body = s.substringAfter("fun ExerciseBody(").substringBefore("\n}\n")
        assertTrue(body.contains("orderBank("))
        assertFalse("used words are no longer shown as selected in the bank", body.contains("selected = used"))
        assertTrue(body.contains("st.picked.remove(i)"))
        assertTrue(s.contains("else -> builtText()"))
    }
}

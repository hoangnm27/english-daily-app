package com.hoangnm27.englishdaily.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The kids palette picks its coral and teal by these checks, not by eye (3.21.0): white text on either, and either as text on
 * the kids background and cards, reach 4.5:1 (WCAG AA).
 */
class KidsContrastTest {
    private fun contrast(a: Color, b: Color): Double {
        val (hi, lo) = listOf(a.luminance(), b.luminance()).sortedDescending()
        return (hi + 0.05) / (lo + 0.05)
    }

    private fun atLeast(min: Double, name: String, a: Color, b: Color) =
        assertTrue("$name: ${"%.2f".format(contrast(a, b))}:1 is below $min", contrast(a, b) >= min)

    @Test fun whiteReadsOnCoralAndTeal() {
        atLeast(4.5, "white on coral", Color.White, KidCoral)
        atLeast(4.5, "white on teal", Color.White, KidTeal)
        atLeast(4.5, "onPrimary on primary", KidsLight.onPrimary, KidsLight.primary)
        atLeast(4.5, "onTertiary on tertiary", KidsLight.onTertiary, KidsLight.tertiary)
    }

    @Test fun coralAndTealReadAsTextOnTheKidsSurfaces() = with(KidsLight) {
        listOf("coral" to KidCoral, "teal" to KidTeal).forEach { (n, c) ->
            listOf("background" to background, "surface" to surface, "surfaceContainerLow" to surfaceContainerLow).forEach { (sn, s) ->
                atLeast(4.5, "$n on $sn", c, s)
            }
        }
    }

    @Test fun theFaceDownMemoryCardShowsItsQuestionMark() = atLeast(4.5, "white ? on KidGrape", Color.White, KidGrape)
}

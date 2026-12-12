package com.hoangnm27.englishdaily.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Feedback text colours must stay readable (WCAG AA, 4.5:1) on every surface a lesson draws them on, in both
 * themes. The 3.7.0 colours failed this (warn on paper 2.74:1), which is why the tokens exist.
 */
class ThemeContrastTest {
    private fun contrast(a: Color, b: Color): Double {
        val (hi, lo) = listOf(a.luminance(), b.luminance()).sortedDescending()
        return (hi + 0.05) / (lo + 0.05)
    }

    private fun check(name: String, ext: ExtColors, surfaces: List<Color>) {
        listOf("good" to ext.good, "warn" to ext.warn, "bad" to ext.bad).forEach { (n, c) ->
            surfaces.forEach { s -> assertTrue("$name $n on $s: ${contrast(c, s)}", contrast(c, s) >= 4.5) }
        }
        listOf(
            "good container" to (ext.onGoodContainer to ext.goodContainer),
            "warn container" to (ext.onWarnContainer to ext.warnContainer),
            "bad container" to (ext.onBadContainer to ext.badContainer),
        ).forEach { (n, p) -> assertTrue("$name $n: ${contrast(p.first, p.second)}", contrast(p.first, p.second) >= 4.5) }
    }

    // Pillar colours are graphics (bars, nodes, leading bars, icons): 3:1 on every surface they sit on.
    // The numeral on a filled pillar circle is text: 4.5:1.
    private fun checkPillars(name: String, p: PillarColors, surfaces: List<Color>) {
        p.all.forEach { c ->
            surfaces.forEach { s -> assertTrue("$name pillar $c on $s: ${contrast(c, s)}", contrast(c, s) >= 3.0) }
            assertTrue("$name onPillar on $c: ${contrast(p.onPillar, c)}", contrast(p.onPillar, c) >= 4.5)
        }
    }

    @Test fun lightPillarsShowOnLightSurfaces() = with(LightScheme) {
        checkPillars("light", LightExt.pillars, listOf(background, surface, surfaceContainerLow, surfaceContainer, surfaceContainerHigh))
    }

    @Test fun darkPillarsShowOnDarkSurfaces() = with(DarkScheme) {
        checkPillars("dark", DarkExt.pillars, listOf(background, surface, surfaceContainerLow, surfaceContainer, surfaceContainerHigh))
    }

    @Test fun lightTokensReadOnLightSurfaces() = with(LightScheme) {
        check("light", LightExt, listOf(background, surface, surfaceContainerLow, surfaceContainer, surfaceContainerHigh))
    }

    @Test fun darkTokensReadOnDarkSurfaces() = with(DarkScheme) {
        check("dark", DarkExt, listOf(background, surface, surfaceContainerLow, surfaceContainer, surfaceContainerHigh))
    }
}

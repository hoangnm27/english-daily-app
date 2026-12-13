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

    // 3.16.0: what Lộ trình and Practice draw. All of these are graphics, so 3:1.
    private fun composite(top: Color, alpha: Float, over: Color): Color = Color(
        red = top.red * alpha + over.red * (1 - alpha), green = top.green * alpha + over.green * (1 - alpha),
        blue = top.blue * alpha + over.blue * (1 - alpha), alpha = 1f,
    )

    private fun checkRoadmap(name: String, s: androidx.compose.material3.ColorScheme, p: PillarColors) {
        // The Hôm nay card's 2 dp primary border on its lifted surface.
        assertTrue("$name primary border on surfaceContainerHigh: ${contrast(s.primary, s.surfaceContainerHigh)}", contrast(s.primary, s.surfaceContainerHigh) >= 3.0)
        p.all.forEach { c ->
            // A pillar icon over its own 16% tint, on a card (Practice tiles and the suggestion card).
            listOf(s.surfaceContainerLow, s.surfaceContainerHigh).forEach { card ->
                val tint = composite(c, 0.16f, card)
                assertTrue("$name pillar $c over its 16% tint on $card: ${contrast(c, tint)}", contrast(c, tint) >= 3.0)
            }
            // The progress bar on its track.
            assertTrue("$name pillar bar $c on surfaceVariant: ${contrast(c, s.surfaceVariant)}", contrast(c, s.surfaceVariant) >= 3.0)
        }
    }

    @Test fun lightRoadmapGraphicsReadOnTheirSurfaces() = checkRoadmap("light", LightScheme, LightExt.pillars)

    @Test fun darkRoadmapGraphicsReadOnTheirSurfaces() = checkRoadmap("dark", DarkScheme, DarkExt.pillars)

    /**
     * 3.20.0: the wavy and dotted underlines and the check of the pronunciation lab are non-text marks drawn in the good, warn
     * and bad tokens, over the tinted chip on a card: 3:1 on every card surface.
     */
    private fun checkMarks(name: String, s: androidx.compose.material3.ColorScheme, ext: ExtColors) {
        listOf("good" to ext.good, "warn" to ext.warn, "bad" to ext.bad).forEach { (n, c) ->
            listOf(s.surface, s.surfaceContainerLow, s.surfaceContainer, s.surfaceContainerHigh).forEach { card ->
                val tinted = composite(c, 0.14f, card)
                assertTrue("$name $n mark on $card: ${contrast(c, card)}", contrast(c, card) >= 3.0)
                assertTrue("$name $n mark over its tint on $card: ${contrast(c, tinted)}", contrast(c, tinted) >= 3.0)
            }
        }
    }

    @Test fun lightVerdictMarksReadOnCards() = checkMarks("light", LightScheme, LightExt)

    @Test fun darkVerdictMarksReadOnCards() = checkMarks("dark", DarkScheme, DarkExt)

    /**
     * 3.21.0: a tappable InfoCard draws its edge in `outline`, so the control meets 3:1 against the page behind it and against
     * the card it encloses (WCAG 1.4.11). The quiet `outlineVariant` is kept for cards that are not tappable.
     */
    @Test fun tappableCardEdgeIsAControlBoundary() {
        listOf("light" to LightScheme, "dark" to DarkScheme).forEach { (name, s) ->
            assertTrue("$name outline on background: ${contrast(s.outline, s.background)}", contrast(s.outline, s.background) >= 3.0)
            assertTrue("$name outline on the card: ${contrast(s.outline, s.surfaceContainerLow)}", contrast(s.outline, s.surfaceContainerLow) >= 3.0)
        }
    }

    /**
     * The greyed nodes and the connector are outlineVariant on the background. They are recorded, not required: the
     * greyed state is also carried by text ("Chưa có bài ở cấp này", "Bỏ qua từ B2"), so a low ratio is not a failure.
     */
    @Test fun outlineVariantNodesAreRecorded() {
        listOf("light" to LightScheme, "dark" to DarkScheme).forEach { (name, s) ->
            val r = contrast(s.outlineVariant, s.background)
            println("RECORD $name outlineVariant on background: ${"%.2f".format(r)}:1")
            assertTrue("$name outlineVariant is invisible on the background: $r", r > 1.0)
        }
    }
}

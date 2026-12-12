package com.hoangnm27.englishdaily.ui

import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Layout decisions for the width the app actually has (docs/plans/v3.15.0-adaptive-layout.md). The width is the
 * app's window, not the screen, so iPad Split View and Stage Manager windows get the right layout and switch
 * live when resized. Thresholds are Material 3's window size classes.
 */
enum class WidthClass { Compact, Medium, Expanded }

fun widthClass(width: Dp): WidthClass = when {
    width < 600.dp -> WidthClass.Compact
    width < 840.dp -> WidthClass.Medium
    else -> WidthClass.Expanded
}

enum class NavKind { Bar, Rail }

fun navKind(c: WidthClass): NavKind = if (c == WidthClass.Compact) NavKind.Bar else NavKind.Rail

/** Home shows its summary and today's plan side by side only when there is room for both. */
fun homeColumns(c: WidthClass): Int = if (c == WidthClass.Expanded) 2 else 1

/** Practice tiles per row for the width of the tile area. */
fun tilesPerRow(contentWidth: Dp): Int = if (contentWidth >= 700.dp) 3 else 2

/**
 * Practice columns for a tab [tabWidth] wide: one column on a phone (under 600 dp) when the font is scaled past 1.5,
 * so a tile title has room to wrap; otherwise [tilesPerRow] of the tile area.
 */
fun practiceColumns(tabWidth: Dp, fontScale: Float = 1f): Int =
    if (tabWidth < 600.dp && fontScale > 1.5f) 1 else tilesPerRow(practiceContentWidth(tabWidth))

/** Bar and rail labels grow with the system font only up to this scale, so a label stays on one line. */
const val BAR_LABEL_MAX_FONT_SCALE = 1.3f

fun barLabelFontScale(fontScale: Float): Float = minOf(fontScale, BAR_LABEL_MAX_FONT_SCALE)

/**
 * IPA sound tiles per row for the width of the IPA list: 6 from 600 dp, otherwise 4, or 3 when the font is scaled past
 * 1.5 so a symbol and its example word still fit a tile.
 */
fun ipaColumns(width: Dp, fontScale: Float = 1f): Int = when {
    width >= 600.dp -> 6
    fontScale > 1.5f -> 3
    else -> 4
}

/** The Practice tile area: the tab's width minus its 16 dp padding on each side, at most [PracticeMax]. */
fun practiceContentWidth(maxWidth: Dp): Dp = (maxWidth - 32.dp).coerceIn(0.dp, PracticeMax)

/** The side padding that centres a column of at most [max] in [available]. */
fun sideGutter(available: Dp, max: Dp): Dp = ((available - max) / 2).coerceAtLeast(0.dp)

/** Comfortable reading width for text and lesson content. Wider than any phone in portrait. */
val ReadingMax = 720.dp
val PracticeMax = ReadingMax
val HomeWideMax = 1200.dp

/** Provided by AppNav from its own constraints. Readers recompose only when the class changes. */
val LocalWidthClass = compositionLocalOf { WidthClass.Compact }

/**
 * Full width up to [max], centred beyond it. Below [max] (every phone in portrait) it lays out exactly like
 * fillMaxWidth(), so phone layouts do not change.
 */
fun Modifier.centeredColumn(max: Dp = ReadingMax): Modifier =
    this.fillMaxWidth().wrapContentWidth(Alignment.CenterHorizontally).widthIn(max = max).fillMaxWidth()

/** Material 3's navigation bar height and navigation rail width: the space the bar or the rail covers at rest. */
val BarHeight = 80.dp
val RailWidth = 80.dp

/**
 * What the bottom bar or the rail covers of a tab root, as constants at rest. The bar and the rail are drawn over the
 * NavHost (v3.18.0 plan), so a tab root reserves their space itself and a screen never changes size when they fade.
 * [start] is the rail (its width plus its own safe-area start inset); [bottom] is the bar (its height plus the
 * navigation-bar inset). One of them is 0.
 */
data class BarInset(val start: Dp = 0.dp, val bottom: Dp = 0.dp)

/** Provided by AppNav from the width class alone, never from the current route, so it does not change mid-transition. */
val LocalBarInset = compositionLocalOf { BarInset() }

/**
 * The inset for a [kind] of navigation. [bottomInset] is the system bars' bottom inset, [startInset] the safe-area start.
 * [measuredBar] and [measuredRail] are the bar's height and the rail's width as laid out (they include those insets and
 * grow with the font scale); until they are known the 80 dp constants stand in.
 */
fun barInsetFor(kind: NavKind, bottomInset: Dp, startInset: Dp, measuredBar: Dp? = null, measuredRail: Dp? = null): BarInset =
    if (kind == NavKind.Rail) BarInset(start = measuredRail ?: (RailWidth + startInset))
    else BarInset(bottom = measuredBar ?: (BarHeight + bottomInset))

/** The bottom content padding of a tab list: 16 dp, plus the bar's space, or the bottom safe area when the rail shows. */
fun tabBottomPadding(kind: NavKind, safeBottom: Dp, inset: BarInset): Dp =
    16.dp + if (kind == NavKind.Rail) safeBottom else inset.bottom

/**
 * The safe area a tab root pads itself: top and end, plus the rail's space at the start. Applied to the tab's
 * BoxWithConstraints, so the maxWidth its gutters and tile counts see is the window minus the rail, as before the
 * rail was drawn over the NavHost.
 */
@androidx.compose.runtime.Composable
fun Modifier.tabInsets(): Modifier = this
    .windowInsetsPadding(
        androidx.compose.foundation.layout.WindowInsets.safeDrawing.only(
            androidx.compose.foundation.layout.WindowInsetsSides.Top + androidx.compose.foundation.layout.WindowInsetsSides.End,
        ),
    )
    .padding(start = LocalBarInset.current.start)

/**
 * Content padding of a tab list [width] wide: 16 dp, plus the gutter that keeps the content at most [max] wide,
 * plus the space the bottom bar covers (or the bottom safe area when the rail shows). On a phone in portrait: 16 dp
 * plus the bar.
 */
@androidx.compose.runtime.Composable
fun tabPadding(width: Dp, max: Dp): androidx.compose.foundation.layout.PaddingValues {
    val kind = navKind(LocalWidthClass.current)
    val safeBottom = androidx.compose.foundation.layout.WindowInsets.safeDrawing
        .only(androidx.compose.foundation.layout.WindowInsetsSides.Bottom).asPaddingValues().calculateBottomPadding()
    val g = 16.dp + sideGutter(width - 32.dp, max)
    return androidx.compose.foundation.layout.PaddingValues(
        start = g, end = g, top = 16.dp, bottom = tabBottomPadding(kind, safeBottom, LocalBarInset.current),
    )
}

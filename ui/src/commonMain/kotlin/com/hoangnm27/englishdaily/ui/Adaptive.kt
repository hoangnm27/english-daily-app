package com.hoangnm27.englishdaily.ui

import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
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

/** IPA sound tiles per row for the width of the IPA list: 4 on phones, 6 from 600 dp. */
fun ipaColumns(width: Dp): Int = if (width >= 600.dp) 6 else 4

/** The Practice tile area: the tab's width minus its 16 dp padding on each side, at most [PracticeMax]. */
fun practiceContentWidth(maxWidth: Dp): Dp = (maxWidth - 32.dp).coerceIn(0.dp, PracticeMax)

/** The side padding that centres a column of at most [max] in [available]. */
fun sideGutter(available: Dp, max: Dp): Dp = ((available - max) / 2).coerceAtLeast(0.dp)

/** Comfortable reading width for text and lesson content. Wider than any phone in portrait. */
val ReadingMax = 720.dp
val PracticeMax = 1040.dp
val HomeWideMax = 1200.dp

/** Provided by AppNav from its own constraints. Readers recompose only when the class changes. */
val LocalWidthClass = compositionLocalOf { WidthClass.Compact }

/**
 * Full width up to [max], centred beyond it. Below [max] (every phone in portrait) it lays out exactly like
 * fillMaxWidth(), so phone layouts do not change.
 */
fun Modifier.centeredColumn(max: Dp = ReadingMax): Modifier =
    this.fillMaxWidth().wrapContentWidth(Alignment.CenterHorizontally).widthIn(max = max).fillMaxWidth()

/**
 * The safe area a tab root pads itself: top and end. The start side belongs to the rail when it shows, and the
 * bottom is either the bar (Scaffold padding) or added to the list's content padding by [tabPadding].
 */
@androidx.compose.runtime.Composable
fun Modifier.tabInsets(): Modifier = this.windowInsetsPadding(
    androidx.compose.foundation.layout.WindowInsets.safeDrawing.only(
        androidx.compose.foundation.layout.WindowInsetsSides.Top + androidx.compose.foundation.layout.WindowInsetsSides.End,
    ),
)

/**
 * Content padding of a tab list [width] wide: 16 dp, plus the gutter that keeps the content at most [max] wide,
 * plus the bottom safe area when the rail shows (no bar below the list then). On a phone in portrait: 16 dp.
 */
@androidx.compose.runtime.Composable
fun tabPadding(width: Dp, max: Dp): androidx.compose.foundation.layout.PaddingValues {
    val rail = navKind(LocalWidthClass.current) == NavKind.Rail
    val bottom = if (rail) androidx.compose.foundation.layout.WindowInsets.safeDrawing
        .only(androidx.compose.foundation.layout.WindowInsetsSides.Bottom).asPaddingValues().calculateBottomPadding() else 0.dp
    val g = 16.dp + sideGutter(width - 32.dp, max)
    return androidx.compose.foundation.layout.PaddingValues(start = g, end = g, top = 16.dp, bottom = 16.dp + bottom)
}

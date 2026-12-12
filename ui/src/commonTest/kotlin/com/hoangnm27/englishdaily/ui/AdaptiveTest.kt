package com.hoangnm27.englishdaily.ui

import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals

/** The width decisions of docs/plans/v3.15.0-adaptive-layout.md, at and around every threshold. */
class AdaptiveTest {
    @Test fun widthClassThresholds() {
        assertEquals(WidthClass.Compact, widthClass(0.dp))
        assertEquals(WidthClass.Compact, widthClass(411.dp))
        assertEquals(WidthClass.Compact, widthClass(599.9.dp))
        assertEquals(WidthClass.Medium, widthClass(600.dp))
        assertEquals(WidthClass.Medium, widthClass(820.dp))
        assertEquals(WidthClass.Medium, widthClass(839.9.dp))
        assertEquals(WidthClass.Expanded, widthClass(840.dp))
        assertEquals(WidthClass.Expanded, widthClass(1180.dp))
    }

    @Test fun barOnPhonesRailElsewhere() {
        assertEquals(NavKind.Bar, navKind(WidthClass.Compact))
        assertEquals(NavKind.Rail, navKind(WidthClass.Medium))
        assertEquals(NavKind.Rail, navKind(WidthClass.Expanded))
    }

    @Test fun homeSplitsOnlyWhenExpanded() {
        assertEquals(1, homeColumns(WidthClass.Compact))
        assertEquals(1, homeColumns(WidthClass.Medium))
        assertEquals(2, homeColumns(WidthClass.Expanded))
    }

    @Test fun practiceTilesPerRow() {
        assertEquals(2, tilesPerRow(320.dp))
        assertEquals(2, tilesPerRow(520.dp))
        assertEquals(2, tilesPerRow(699.9.dp))
        assertEquals(3, tilesPerRow(700.dp))
        assertEquals(3, tilesPerRow(1040.dp))
    }

    @Test fun practiceContentWidthSubtractsPaddingAndCaps() {
        assertEquals(488.dp, practiceContentWidth(520.dp))
        assertEquals(668.dp, practiceContentWidth(700.dp))
        assertEquals(700.dp, practiceContentWidth(732.dp))
        assertEquals(3, tilesPerRow(practiceContentWidth(732.dp)))
        assertEquals(2, tilesPerRow(practiceContentWidth(731.9.dp)))
        assertEquals(1040.dp, practiceContentWidth(1366.dp))
        assertEquals(0.dp, practiceContentWidth(10.dp))
    }

    @Test fun sideGutterCentresAColumn() {
        assertEquals(0.dp, sideGutter(500.dp, ReadingMax))
        assertEquals(0.dp, sideGutter(720.dp, ReadingMax))
        assertEquals(100.dp, sideGutter(920.dp, ReadingMax))
    }

    @Test fun barInsetIsAConstantPerNavigationKind() {
        // Phone: the bar's 80 dp plus the navigation-bar inset at the bottom, nothing at the start.
        assertEquals(BarInset(start = 0.dp, bottom = 80.dp), barInsetFor(NavKind.Bar, 0.dp, 0.dp))
        assertEquals(BarInset(start = 0.dp, bottom = 104.dp), barInsetFor(NavKind.Bar, 24.dp, 48.dp))
        // Tablet: the rail's 80 dp plus its own safe-area start inset (a cutout in landscape), nothing at the bottom.
        assertEquals(BarInset(start = 80.dp, bottom = 0.dp), barInsetFor(NavKind.Rail, 24.dp, 0.dp))
        assertEquals(BarInset(start = 128.dp, bottom = 0.dp), barInsetFor(NavKind.Rail, 0.dp, 48.dp))
    }

    @Test fun tabListsReserveTheBarAtTheBottomOrTheSafeAreaUnderTheRail() {
        val bar = barInsetFor(NavKind.Bar, 24.dp, 0.dp)
        val rail = barInsetFor(NavKind.Rail, 24.dp, 0.dp)
        assertEquals(16.dp + 104.dp, tabBottomPadding(NavKind.Bar, safeBottom = 24.dp, inset = bar))
        assertEquals(16.dp + 24.dp, tabBottomPadding(NavKind.Rail, safeBottom = 24.dp, inset = rail))
        assertEquals(16.dp, tabBottomPadding(NavKind.Rail, safeBottom = 0.dp, inset = rail))
    }

    @Test fun railWidthComesOffTheTabRootNotTheWindow() {
        // maxWidth a tab root sees in rail mode = window - start inset (the rail) - 0 end inset: the same as when the
        // rail was a Row sibling of the NavHost.
        val window = 1180.dp
        val rail = barInsetFor(NavKind.Rail, 0.dp, 0.dp)
        assertEquals(window - RailWidth, window - rail.start)
        val cutout = barInsetFor(NavKind.Rail, 0.dp, 48.dp)
        assertEquals(window - RailWidth - 48.dp, window - cutout.start)
    }
}

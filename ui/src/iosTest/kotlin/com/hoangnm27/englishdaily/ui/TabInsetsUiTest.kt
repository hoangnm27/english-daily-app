package com.hoangnm27.englishdaily.ui

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * v3.18.0 plan, R3-2: with the rail drawn over the NavHost, the width a tab root's BoxWithConstraints sees in rail
 * mode is still the window minus the rail, so its gutters and tile counts are unchanged. Compose UI tests run on the
 * iOS simulator only in this project (CI: :ui:iosSimulatorArm64Test).
 */
@OptIn(ExperimentalTestApi::class)
class TabInsetsUiTest {
    private fun seenWidth(window: Dp, cls: WidthClass, inset: BarInset): Dp {
        var seen = 0.dp
        // runComposeUiTest has no window insets, so the end and start safe areas are 0 here.
        runComposeUiTest {
            setContent {
                CompositionLocalProvider(LocalWidthClass provides cls, LocalBarInset provides inset) {
                    // requiredSize: the test window is the simulator's screen, narrower than 1180 dp; size() would be clamped to it.
                    Box(Modifier.requiredSize(window, 820.dp)) {
                        BoxWithConstraints(Modifier.fillMaxSize().tabInsets()) { seen = maxWidth }
                    }
                }
            }
            waitForIdle()
        }
        return seen
    }

    @Test fun railModeSeesTheWindowMinusTheRail() {
        assertEquals(1180.dp - RailWidth, seenWidth(1180.dp, WidthClass.Expanded, barInsetFor(NavKind.Rail, 0.dp, 0.dp)))
        assertEquals(700.dp - RailWidth, seenWidth(700.dp, WidthClass.Medium, barInsetFor(NavKind.Rail, 0.dp, 0.dp)))
    }

    @Test fun barModeSeesTheFullWidth() {
        assertEquals(411.dp, seenWidth(411.dp, WidthClass.Compact, barInsetFor(NavKind.Bar, 24.dp, 0.dp)))
    }
}

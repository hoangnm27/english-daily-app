package com.hoangnm27.englishdaily.ui

import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertTrue

/** A touch and a key press under the root each reach the study clock's hook; nothing is consumed. Runs on the iOS simulator in CI. */
@OptIn(ExperimentalTestApi::class)
class StudyActivityUiTest {
    @Test fun aTouchReachesTheHook() = runComposeUiTest {
        var hooks = 0
        setContent {
            CompositionLocalProvider(LocalStudyActivity provides { hooks++ }) {
                StudyActivityRoot { Box(Modifier.size(100.dp).testTag("box")) }
            }
        }
        onNodeWithTag("box").performClick()
        waitForIdle()
        assertTrue(hooks > 0, "no activity reported for a touch")
    }

    @Test fun aKeyPressReachesTheHook() = runComposeUiTest {
        var hooks = 0
        setContent {
            CompositionLocalProvider(LocalStudyActivity provides { hooks++ }) {
                StudyActivityRoot { Box(Modifier.size(100.dp).testTag("box").focusable()) }
            }
        }
        onNodeWithTag("box").requestFocus()
        onNodeWithTag("box").performKeyInput { pressKey(Key.A) }
        waitForIdle()
        assertTrue(hooks > 0, "no activity reported for a key press")
    }
}

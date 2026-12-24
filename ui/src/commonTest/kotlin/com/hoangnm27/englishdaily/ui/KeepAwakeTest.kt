package com.hoangnm27.englishdaily.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import com.hoangnm27.englishdaily.ai.TutorEngine
import com.hoangnm27.englishdaily.ui.components.WAKE_EVERY_MS
import com.hoangnm27.englishdaily.ui.components.WAKE_TIMES
import com.hoangnm27.englishdaily.ui.components.keepAwake
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class KeepAwakeTest {
    private var draft by mutableStateOf("")

    @Test fun wakesWhileTheLearnerWritesAndStopsAboutAMinuteAfterTheLastChange() = runTest {
        assertTrue(WAKE_EVERY_MS > TutorEngine.WAKE_MS)
        var wakes = 0
        val job = launch { keepAwake({ draft.takeIf { it.isNotBlank() } }) { wakes++ } }
        runCurrent()
        advanceTimeBy(60_000)
        assertEquals(0, wakes) // nothing typed: the model may sleep
        fun type(s: String) { draft = s; Snapshot.sendApplyNotifications(); runCurrent() }
        type("H")
        assertEquals(1, wakes) // at the first letter
        advanceTimeBy(WAKE_EVERY_MS + 1); runCurrent()
        assertEquals(2, wakes)
        type("Hi")
        advanceTimeBy(10 * 60_000L)
        assertEquals(2 + WAKE_TIMES, wakes) // a forgotten draft does not keep it awake
        type("")
        advanceTimeBy(60_000)
        assertEquals(2 + WAKE_TIMES, wakes)
        job.cancel()
    }
}

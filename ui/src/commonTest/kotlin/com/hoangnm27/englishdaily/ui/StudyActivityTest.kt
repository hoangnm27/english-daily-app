package com.hoangnm27.englishdaily.ui

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

class StudyActivityTest {
    @Test fun aTextChangeCallsTheHookAndPassesTheValueOn() {
        var hooks = 0
        var typed = ""
        val onChange = studyChange({ hooks++ }, { typed = it })
        onChange("he")
        onChange("hel")
        assertEquals(2, hooks)
        assertEquals("hel", typed)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test fun theAudioTickCallsTheHookEveryThirtySecondsUntilCancelled() = runTest {
        var hooks = 0
        val job = launch { runStudyTicks { hooks++ } }
        runCurrent()
        assertEquals(1, hooks, "at once when the audio starts")
        advanceTimeBy(AUDIO_TICK_MS - 1)
        assertEquals(1, hooks)
        advanceTimeBy(1)
        runCurrent()
        assertEquals(2, hooks)
        advanceTimeBy(2 * AUDIO_TICK_MS)
        runCurrent()
        assertEquals(4, hooks)
        job.cancel()
        advanceTimeBy(5 * AUDIO_TICK_MS)
        assertEquals(4, hooks, "the ticks stop with the audio")
    }
}

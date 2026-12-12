package com.hoangnm27.englishdaily.ui

import com.hoangnm27.englishdaily.core.VoiceOption
import com.hoangnm27.englishdaily.data.Profile
import com.hoangnm27.englishdaily.ui.kids.confettiDots
import com.hoangnm27.englishdaily.ui.kids.kidLiveSeconds
import com.hoangnm27.englishdaily.ui.kids.kidUsedMinutes
import com.hoangnm27.englishdaily.ui.kids.storyImagePath
import com.hoangnm27.englishdaily.ui.platform.Speaker
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class KidsLogicTest {
    @Test fun storyPicturePathPadsThePageToTwoDigits() {
        assertEquals("kids/stories/s1/00.webp", storyImagePath("s1", 0))
        assertEquals("kids/stories/s1/07.webp", storyImagePath("s1", 7))
        assertEquals("kids/stories/fox-and-hen/12.webp", storyImagePath("fox-and-hen", 12))
    }

    @Test fun liveSecondsCountFromTheClockOnlyWhileInFront() {
        assertEquals(0, kidLiveSeconds(0L, 5_000_000L))
        assertEquals(90, kidLiveSeconds(1_000_000L, 1_090_000L))
        assertEquals(0, kidLiveSeconds(1_000_000L, 1_000_999L))
    }

    @Test fun usedMinutesAddSavedAndLiveSeconds() {
        assertEquals(0, kidUsedMinutes(0, 0))
        assertEquals(0, kidUsedMinutes(30, 29))
        assertEquals(1, kidUsedMinutes(30, 30))
        assertEquals(15, kidUsedMinutes(840, 60))
    }

    @Test fun kidsLimitReachedAtTheDailyLimitPlusBonus() {
        val limit = 20
        val bonus = 15
        assertEquals(false, kidUsedMinutes(34 * 60, 59) >= limit + bonus)
        assertEquals(true, kidUsedMinutes(34 * 60, 60) >= limit + bonus)
    }

    private class FakeSpeaker : Speaker {
        override val speaking: StateFlow<Boolean> = MutableStateFlow(false)
        override var accent = ""
        override var rate = 0f
        override var voiceName = ""
        override var pitch = 0f
        override val lastVoiceCountry = ""
        override fun speak(text: String, slow: Boolean, voiceTag: String?, speaker: Int?, onDone: (() -> Unit)?) {}
        override fun stop() {}
        override fun voicesFor(country: String): List<VoiceOption> = emptyList()
        override fun preview(name: String, text: String) {}
        override fun englishVoiceCountries(): List<String> = emptyList()
    }

    @Test fun kidVoiceIsHigherOnlyWithHighPitch() {
        val tts = FakeSpeaker()
        tts.applyProfileVoice(Profile(highPitch = true, accent = "US", speechRate = 0.8f, voice = "v1"), kid = true)
        assertEquals(1.25f, tts.pitch)
        assertEquals("US", tts.accent)
        assertEquals(0.8f, tts.rate)
        assertEquals("v1", tts.voiceName)
        tts.applyProfileVoice(Profile(highPitch = false), kid = true)
        assertEquals(1.0f, tts.pitch)
    }

    @Test fun adultVoiceStaysAtNormalPitchEvenWithHighPitchSet() {
        val tts = FakeSpeaker()
        tts.applyProfileVoice(Profile(highPitch = true), kid = false)
        assertEquals(1.0f, tts.pitch)
    }

    @Test fun theConfettiOfAStickerIsTheSameEveryTime() {
        val a = confettiDots("1F436")
        assertEquals(24, a.size)
        assertEquals(a, confettiDots("1F436"))
        assertNotEquals(a, confettiDots("1F431"))
        assertTrue(a.all { it.x in 0f..1f && it.y0 <= 0f && it.color in 0..5 })
    }
}

package com.hoangnm27.englishdaily.data

import kotlin.test.Test
import kotlin.test.assertEquals

class ProfileBoundsTest {
    private fun c(p: Profile) = ProfileBounds.coerce(p)

    @Test fun reminderHourAndMinuteStayOnTheClock() {
        assertEquals(23, c(Profile(reminderHour = 99)).reminderHour)
        assertEquals(0, c(Profile(reminderHour = -5)).reminderHour)
        assertEquals(59, c(Profile(reminderMinute = 600)).reminderMinute)
        assertEquals(0, c(Profile(reminderMinute = -1)).reminderMinute)
        assertEquals(20, c(Profile(reminderHour = 20)).reminderHour)
    }

    @Test fun hesitationFollowsTheSettingsSlider() {
        assertEquals(10, c(Profile(hesitationSec = 50)).hesitationSec)
        assertEquals(2, c(Profile(hesitationSec = 0)).hesitationSec)
        assertEquals(5, c(Profile(hesitationSec = 5)).hesitationSec)
    }

    @Test fun speechRateStaysInTheSliderRangeAndNeverNaN() {
        assertEquals(SPEECH_RATE_MAX, c(Profile(speechRate = 9f)).speechRate)
        assertEquals(SPEECH_RATE_MIN, c(Profile(speechRate = -1f)).speechRate)
        assertEquals(0.9f, c(Profile(speechRate = Float.NaN)).speechRate)
        assertEquals(0.9f, c(Profile(speechRate = Float.POSITIVE_INFINITY)).speechRate)
        assertEquals(1.0f, c(Profile(speechRate = 1.0f)).speechRate)
        assertEquals(0.5f, SPEECH_RATE_MIN)
        assertEquals(1.3f, SPEECH_RATE_MAX)
    }

    @Test fun minutesAreCappedAndZeroIsValid() {
        assertEquals(240, c(Profile(goalMinutes = 100000)).goalMinutes)
        assertEquals(0, c(Profile(goalMinutes = 0)).goalMinutes)
        assertEquals(0, c(Profile(goalMinutes = -3)).goalMinutes)
        assertEquals(240, c(Profile(bonusMinutes = 241)).bonusMinutes)
        assertEquals(0, c(Profile(bonusMinutes = -15)).bonusMinutes)
        assertEquals(45, c(Profile(bonusMinutes = 45)).bonusMinutes)
    }

    @Test fun unknownEnumValuesFallBack() {
        assertEquals("A1", c(Profile(level = "Z9")).level)
        assertEquals("B2", c(Profile(level = "B2")).level)
        assertEquals("UK", c(Profile(accent = "AU")).accent)
        assertEquals("MIX", c(Profile(accent = "MIX")).accent)
        assertEquals("system", c(Profile(darkMode = "purple")).darkMode)
        assertEquals("dark", c(Profile(darkMode = "dark")).darkMode)
        assertEquals("CPU", c(Profile(aiBackend = "TPU")).aiBackend)
        assertEquals("GPU", c(Profile(aiBackend = "GPU")).aiBackend)
    }

    @Test fun voiceAndStickersAreCapped() {
        assertEquals(200, c(Profile(voice = "v".repeat(5000))).voice.length)
        val many = (1..900).joinToString(",") { "1F$it" }
        val cut = c(Profile(stickers = many)).stickers
        assertEquals(500, cut.split(',').size)
        assertEquals(many.split(',').take(500).joinToString(","), cut)
        val ok = (1..40).joinToString(",") { "1F$it" }
        assertEquals(ok, c(Profile(stickers = ok)).stickers)
        // Hundreds of empty entries are still entries.
        assertEquals(500, c(Profile(stickers = ",".repeat(800))).stickers.split(',').size)
    }

    @Test fun nameIsTrimmedButNotCapped() {
        val long = "n".repeat(3000)
        assertEquals(long, c(Profile(name = "  $long \n")).name)
    }

    @Test fun aValidProfileIsUnchanged() {
        val p = Profile(
            onboarded = true, name = "Hoang", goalMinutes = 45, accent = "US", level = "B1", reminderHour = 7,
            reminderMinute = 30, aiBackend = "GPU", speechRate = 1.1f, hesitationSec = 4, darkMode = "dark",
            stickers = "1F600,1F601", bonusDay = 20000, bonusMinutes = 15, voice = "en-us-x-tpd", tracks = setOf("QA"),
        )
        assertEquals(p, c(p))
        assertEquals(Profile(), c(Profile()))
    }
}

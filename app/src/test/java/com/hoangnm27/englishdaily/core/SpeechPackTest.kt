package com.hoangnm27.englishdaily.core

import android.speech.RecognizerIntent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** The Android speech fixes of 3.15.0 (docs/plans/v3.15.0-adaptive-layout.md, "Android speech: single words"). */
class SpeechPackTest {
    @Test fun silenceLengthIsAnInt() {
        val v = recognizerExtras(onDevice = false, expected = null, sdk = 34)[RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS]
        assertTrue("silence length is ${v?.let { it::class }}, the service reads an Int", v is Int)
        assertEquals(1500, v)
    }

    @Test fun extrasKeepEverythingTheListenerSet() {
        val online = recognizerExtras(onDevice = false, expected = "sit", sdk = 34)
        assertEquals(RecognizerIntent.LANGUAGE_MODEL_FREE_FORM, online[RecognizerIntent.EXTRA_LANGUAGE_MODEL])
        assertEquals("en-US", online[RecognizerIntent.EXTRA_LANGUAGE])
        assertEquals(true, online[RecognizerIntent.EXTRA_PARTIAL_RESULTS])
        assertEquals(5, online[RecognizerIntent.EXTRA_MAX_RESULTS])
        assertFalse(RecognizerIntent.EXTRA_PREFER_OFFLINE in online)
        assertEquals(arrayListOf("sit"), online[RecognizerIntent.EXTRA_BIASING_STRINGS])
        assertEquals(true, recognizerExtras(onDevice = true, expected = null, sdk = 34)[RecognizerIntent.EXTRA_PREFER_OFFLINE])
        assertFalse("biasing needs API 33", RecognizerIntent.EXTRA_BIASING_STRINGS in recognizerExtras(false, "sit", 32))
        assertFalse("no biasing for a free answer", RecognizerIntent.EXTRA_BIASING_STRINGS in recognizerExtras(false, " ", 34))
        assertEquals(6, recognizerExtras(onDevice = true, expected = null, sdk = 34).size)
    }

    @Test fun packStateFromLanguageLists() {
        assertEquals(PackState.Installed, packState(listOf("en-US"), emptyList(), listOf("en-US")))
        assertEquals(PackState.Installed, packState(listOf("en_us"), emptyList(), emptyList()))
        assertEquals(PackState.Downloading, packState(emptyList(), listOf("en_US"), listOf("en-US")))
        assertEquals(PackState.Available, packState(emptyList(), emptyList(), listOf("vi-VN", "en-US")))
        assertEquals(PackState.Unsupported, packState(emptyList(), emptyList(), listOf("en-GB")))
        assertEquals(PackState.Unsupported, packState(emptyList(), emptyList(), emptyList()))
    }

    @Test fun packRowTexts() {
        assertEquals("Đang tải 40%", packText(PackState.Progress(40)))
        assertTrue(packTappable(PackState.Available) && packTappable(PackState.Unknown) && packTappable(PackState.Failed))
        assertFalse(packTappable(PackState.Installed) || packTappable(PackState.Downloading) || packTappable(PackState.Unsupported))
    }

    @Test fun shortWordMissOnlyWhenAWordWasHeardOnline() {
        assertTrue(shortWordMiss("sit", onDevice = false, endedWith = MissEnd.NoMatch, speechStarted = true))
        assertTrue(shortWordMiss(" sit ", onDevice = false, endedWith = MissEnd.EmptyResults, speechStarted = true))
        assertFalse("nothing heard", shortWordMiss("sit", false, MissEnd.SpeechTimeout, true))
        assertFalse("no speech start", shortWordMiss("sit", false, MissEnd.NoMatch, false))
        assertFalse("on-device", shortWordMiss("sit", true, MissEnd.NoMatch, true))
        assertFalse("sentence", shortWordMiss("Good morning", false, MissEnd.NoMatch, true))
        assertFalse("free answer", shortWordMiss(null, false, MissEnd.NoMatch, true))
        assertFalse("other error", shortWordMiss("sit", false, MissEnd.Other, true))
    }

    @Test fun kidsNeverGetTheAdultSettingsButton() {
        val kids = File("../ui/src/commonMain/kotlin/com/hoangnm27/englishdaily/ui/kids").walkTopDown().filter { it.extension == "kt" }.toList()
        assertTrue("kids sources not found", kids.isNotEmpty())
        kids.forEach { assertFalse("${it.name} provides LocalOpenSpeechSettings", "LocalOpenSpeechSettings" in it.readText()) }
    }

    @Test fun listenerUsesTheExtrasAndSettingsOwnsThePack() {
        val voice = File("src/main/java/com/hoangnm27/englishdaily/core/Voice.kt").readText()
        assertTrue("putAll(recognizerExtras(" in voice)
        assertFalse("a Long silence length is back", "SILENCE_LENGTH_MILLIS, 1500L" in voice)
        val settings = File("src/main/java/com/hoangnm27/englishdaily/ui/screens/SettingsAndroid.kt").readText()
        assertTrue("the pack must be owned by the overlay", Regex("""overlay = \{[\s\S]*SpeechPack\(""").containsMatchIn(settings))
        assertTrue("and destroyed with it", "pack.destroy()" in settings)
    }
}

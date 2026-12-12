package com.hoangnm27.englishdaily.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Source checks for the 3.22.0 locking and lifecycle rules that a host test cannot run (they need the native engines). */
class EngineSourceTest {
    private fun src(path: String) = File("src/main/java/com/hoangnm27/englishdaily/$path").readText()

    @Test fun enginesDeclareNoSecondLockAndDeleteGoesThroughTheSlot() {
        for (f in listOf("ai/Tutor.kt", "pron/PhonemeEngine.kt")) {
            val t = src(f)
            assertTrue("$f has its own Mutex", "Mutex()" !in t)
            assertTrue("$f deletes under the slot lock", "deleteModel() = slot.withLock" in t)
            assertTrue("$f can release", "suspend fun release() = slot.release()" in t)
        }
    }

    @Test fun completionAndScoringReloadThroughTheSlot() {
        assertTrue("slot.use { llm ->" in src("ai/Tutor.kt"))
        assertTrue("slot.use { loaded ->" in src("pron/PhonemeEngine.kt"))
    }

    @Test fun nothingInsideTheLockCallsAPublicLockingMethod() {
        // refreshLocked and the withLock bodies use only loadLocked / releaseLocked / forgetLocked.
        val tutor = src("ai/Tutor.kt")
        val body = tutor.substringAfter("private suspend fun refreshLocked()").substringBefore("/** Hashes a model file")
        assertTrue(!Regex("""(?<!\.)\b(refresh|reload|load|release|deleteModel)\(\)""").containsMatchIn(body))
        assertTrue("slot.loadLocked()" in body)
    }

    @Test fun trimMemoryReleasesBothModelsInTheAppScope() {
        val app = src("EnglishDailyApp.kt")
        val trim = app.substringAfter("override fun onTrimMemory").substringBefore("/** Makes [id]")
        assertTrue("shouldReleaseModels(level)" in trim)
        assertTrue("appScope.launch" in trim)
        assertTrue("shared.tutor.release()" in trim && "shared.pron.release()" in trim)
        assertEquals("one onTrimMemory", 1, Regex("""override fun onTrimMemory""").findAll(app).count())
    }

    @Test fun theKidsLabTileReadsTheMarkerOncePerResume() {
        val main = src("MainActivity.kt")
        assertTrue("a state, not a file read in the lambda", "pronLabReady = { pronLabReady }" in main)
        assertTrue("no file length read in MainActivity", "modelFile.length()" !in main)
        val resume = main.substringAfter("override fun onResume()").substringBefore("override fun onPause()")
        assertTrue("refreshed on resume", "pronLabReady = app.shared.pron.labReady()" in resume)
        val pron = src("pron/PhonemeEngine.kt")
        assertTrue("the marker decides, a legacy sized file counts until the start-up check ends",
            "ModelFile.isReady(modelFile) || (!legacyChecked && modelFile.length() == MODEL_BYTES)" in pron)
    }

    @Test fun theVersionIs322() {
        val gradle = File("build.gradle.kts").readText()
        assertTrue("versionCode = 32200" in gradle && "versionName = \"3.22.0\"" in gradle)
    }

    @Test fun onPauseStopsTheAudioPlayerToo() {
        val main = src("MainActivity.kt")
        val pause = main.substringAfter("override fun onPause()").substringBefore("BikidWidget.refresh")
        assertTrue("tts.stop()" in pause)
        assertTrue("audio.stop()" in pause)
    }
}

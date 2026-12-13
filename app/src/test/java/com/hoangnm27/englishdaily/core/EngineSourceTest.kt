package com.hoangnm27.englishdaily.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Source checks for the 3.22.0 locking and lifecycle rules that a host test cannot run (they need the native engines). */
class EngineSourceTest {
    private fun src(path: String) = File("src/main/java/com/hoangnm27/englishdaily/$path").takeIf { it.exists() }?.readText()
        ?: File("../shared/src/commonMain/kotlin/com/hoangnm27/englishdaily/$path").readText()

    @Test fun enginesDeclareNoSecondLockAndDelegateTheStatusRulesToTheController() {
        for (f in listOf("ai/Tutor.kt", "pron/PhonemeEngine.kt")) {
            val t = src(f)
            assertTrue("$f has its own Mutex", "Mutex()" !in t)
            assertTrue("$f deletes through the controller", "suspend fun deleteModel() = ctl.deleteModel()" in t)
            assertTrue("$f downloads through the controller", "suspend fun download() = ctl.download()" in t)
            assertTrue("$f can release", "suspend fun release() = slot.release()" in t)
        }
    }

    @Test fun completionAndScoringReloadThroughTheSlot() {
        assertTrue("slot.use { llm ->" in src("ai/Tutor.kt"))
        assertTrue("slot.use { loaded ->" in src("pron/PhonemeEngine.kt"))
    }

    @Test fun nothingInsideTheLockCallsAPublicLockingMethod() {
        // refreshLocked and the deleteModel body use only loadLocked / releaseLocked / forgetLocked of the slot.
        val ctl = src("core/ModelController.kt")
        val body = ctl.substringAfter("suspend fun refreshLocked").substringBefore("/** Hashes a model file")
        assertTrue(!Regex("""(?<!\.)\b(refresh|reload|load|release|deleteModel)\(\)""").containsMatchIn(body))
        assertTrue("slot.loadLocked()" in body)
        val del = ctl.substringAfter("suspend fun deleteModel()")
        assertTrue("slot.releaseLocked()" in del && "slot.load()" !in del && "slot.release()" !in del)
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
            "verifier.isReady() || (!legacyChecked && modelFile.length() == MODEL_BYTES)" in pron)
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

    @Test fun theDownloaderFindsAnOlderJobOnThePartFileAndCleansUpAFailedOne() {
        val d = src("core/ModelDownloader.kt")
        assertTrue("asks the manager for a job on the part file", "COLUMN_LOCAL_URI" in d && "jobForPart()" in d)
        val failed = d.substringAfter("DownloadManager.STATUS_FAILED ->").substringBefore("else ->")
        assertTrue("a failed job is removed from the manager", "dm.remove(id)" in failed)
        val cancel = d.substringAfter("override suspend fun cancel()").substringBefore("override suspend fun run")
        assertTrue("cancel removes the job and the part file", "dm.remove" in cancel && "part.delete()" in cancel)
    }

    @Test fun aNegativeDeclaredImportSizeIsUnknownNotARejection() {
        val s = src("ui/screens/SettingsAndroid.kt")
        assertTrue(".takeIf { it >= 0 }" in s)
    }
}

package com.hoangnm27.englishdaily.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** v3.18.0 plan: predictive back is on for Android 14 and 15, as it already is on 16 for an app targeting SDK 36. */
class PredictiveBackSourceTest {
    @Test fun applicationOptsInToPredictiveBack() {
        val manifest = File("src/main/AndroidManifest.xml").readText()
        val application = manifest.substringAfter("<application").substringBefore(">")
        assertTrue("android:enableOnBackInvokedCallback=\"true\" is missing from <application>",
            Regex("""android:enableOnBackInvokedCallback="true"""").containsMatchIn(application))
        assertEquals("the attribute is set once", 1, Regex("enableOnBackInvokedCallback").findAll(manifest).count())
    }

    @Test fun lessonExitGuardsKeepConsumingTheGesture() {
        val lesson = UiSources.read("ui/components/Lesson.kt")
        val guard = lesson.substringAfter("fun rememberExitGuard(").substringBefore("\nfun ").substringBefore("\n@Composable")
        assertTrue("rememberExitGuard no longer handles back", "PlatformBackHandler(" in guard || "BackHandler(" in guard)
    }
}

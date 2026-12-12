package com.hoangnm27.englishdaily.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Source checks for Lộ trình and Luyện tập (docs/plans/v3.16.0-roadmap-practice.md). */
class RoadmapPracticeSourceTest {
    private val roadmap = UiSources.read("ui/screens/RoadmapTab.kt")
    private val practice = UiSources.read("ui/screens/PracticeTab.kt")

    @Test fun roadmapHasNoPracticeTabJumpAndNoBookNamesInVideo() {
        assertFalse("step 6 must open its sheet, not the Practice tab", """tab("practice")""" in roadmap)
        assertFalse("LocalTabNavigator" in roadmap)
        assertFalse("\"sách trong video\" is a book name that belongs in the sheet as \"sách gợi ý trong video gốc\"", "sách trong video" in roadmap)
        assertFalse("OutlinedButton" in roadmap)
        assertFalse("the bottom sources button is gone", "Nguồn học gốc trong video" in roadmap)
        assertTrue("Nguồn học" in roadmap && "go(\"sources\")" in roadmap)
    }

    @Test fun roadmapWaitsForTheFilterAndEverySource() {
        assertTrue("rememberLevelFilterState()" in roadmap)
        assertFalse("rememberLevelFilter()" in roadmap)
        assertTrue("roadmapUi(" in roadmap)
        // plan and level progress are held in remember, so a recomposition does not restart the flows
        assertTrue("remember { app.progress.plan() }" in roadmap)
        assertTrue("remember { app.progress.levelProgress() }" in roadmap)
    }

    @Test fun otherListsKeepRememberLevelFilter() {
        val users = UiSources.files().filter { "rememberLevelFilter()" in it.readText() && it.name != "Common.kt" }.map { it.name }
        assertEquals(setOf("Email.kt", "Listening.kt", "Pronunciation.kt", "Speaking.kt", "Study.kt"), users.toSet())
        val common = UiSources.read("ui/components/Common.kt")
        assertTrue("fun rememberLevelFilter(): MutableState<String?>" in common)
        assertTrue("val full = rememberLevelFilterState()" in common)
    }

    @Test fun practiceUsesTheBoundedQueryAndTheMidnightKey() {
        assertTrue("attemptsSince(since)" in practice)
        assertTrue("remember(today)" in practice)
        assertFalse("recentAttempts" in practice)
        assertFalse(Regex("""app\.progress\.attempts\b""").containsMatchIn(practice))
    }

    @Test fun practiceReadsBadgesOnResumeFromThePlatform() {
        assertTrue("repeatOnLifecycle(Lifecycle.State.RESUMED)" in practice)
        assertTrue("LocalLifecycleOwner" in practice)
        assertTrue("app.platform.practiceBadge(" in practice)
        val services = UiSources.read("ui/platform/Services.kt")
        assertTrue("suspend fun practiceBadge(route: String): String? = null" in services)
        val iosFiles = java.io.File("../ui/src/iosMain").walkTopDown().filter { it.extension == "kt" }.toList()
        assertTrue("no iOS sources found", iosFiles.size >= 3)
        val ios = iosFiles.joinToString("\n") { it.readText() }
        assertFalse("iOS has no badge", "practiceBadge" in ios)
    }

    @Test fun aTappableCardIsAButton() {
        val common = UiSources.read("ui/components/Common.kt")
        assertTrue("Modifier.clickable(role = androidx.compose.ui.semantics.Role.Button)" in common)
    }

    @Test fun errorReviewMarksTheDayItFinishes() {
        val misc = UiSources.read("ui/screens/Misc.kt")
        assertTrue("app.prefs.setErrorsReviewedDay(" in misc)
    }
}

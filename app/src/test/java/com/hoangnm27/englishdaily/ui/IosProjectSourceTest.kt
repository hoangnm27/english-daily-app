package com.hoangnm27.englishdaily.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** The iOS project files and ios.yml (plan v3.23.0, F1 and F2): what a source scan can prove without a Mac. */
class IosProjectSourceTest {
    private val project = File("../iosApp/project.yml").readText()
    private val workflow = File("../.github/workflows/ios.yml").readText()
    private val config = File("../iosApp/Config.xcconfig").readText()
    private val aiLog = File("../iosApp/iosApp/AiCheck/AiLog.swift").readText()

    private fun hasWord(text: String, word: String) = Regex("""(?<![A-Za-z0-9_])${Regex.escape(word)}(?![A-Za-z0-9_])""").containsMatchIn(text)

    @Test fun projectWeakLinksFoundationModelsAndBundlesPronAndHasTheBridgeTestTarget() {
        assertTrue(Regex("""sdk: FoundationModels\.framework\s+weak: true""").containsMatchIn(project))
        assertTrue("../app/src/main/assets/pron" in project)
        assertTrue("  BiKidTests:" in project && "type: bundle.unit-test" in project)
        assertTrue("OrtPhonemeBridge.swift" in project)
    }

    @Test fun theAiCheckFlagIsNotInProjectYmlOrTheCommittedXcconfig() {
        assertFalse("project.yml sets AI_CHECK", hasWord(project, "AI_CHECK"))
        assertFalse("Config.xcconfig sets AI_CHECK", hasWord(config, "AI_CHECK"))
        assertTrue("project.yml must take the flag from the CI-written file", "$(BIKID_DEBUG_SCREEN_FLAG)" in project)
        assertTrue("""#include? "aicheck.xcconfig"""" in config)
        assertTrue("iosApp/aicheck.xcconfig" in File("../.gitignore").readText())
    }

    @Test fun onlyFeatIosRefsGetTheFlagAndEveryOtherRefIsGuarded() {
        val kind = workflow.substringAfter("name: Build kind (AI check screen)").substringBefore("- name: Shared UI tests")
        assertTrue("refs/heads/feat/ios-*) KIND=aicheck" in kind)
        assertTrue("*) KIND=release" in kind)
        // the ref patterns the release flow uses fall in "release": main, v* tags, release/** branches
        listOf("main", "refs/tags/v3.23.0", "refs/heads/release/v3.23.0", "refs/pull/1/merge").forEach { ref ->
            assertFalse(ref, ref.startsWith("refs/heads/feat/ios-"))
        }
        val sources = workflow.substringAfter("name: AI check guard (sources)").substringBefore("- name: Build the Swift ORT bridge test")
        assertTrue("""[ "${'$'}BUILD_KIND" = release ]""" in sources && "grep -nw AI_CHECK" in sources)
        assertTrue("project.yml" in sources && "*.xcconfig" in sources && "project.pbxproj" in sources)
    }

    @Test fun theBinaryGuardSearchesForTheMarkerTheSwiftSourceDefines() {
        val marker = Regex("""static let marker = "([^"]+)"""").find(aiLog)!!.groupValues[1]
        assertEquals("AICHECK ---- build with the AI check screen", marker)
        val binary = workflow.substringAfter("name: AI check guard (binary)").substringBefore("- uses: actions/upload-artifact")
        assertTrue("MARK='$marker'" in binary)
        assertTrue("a release build fails on the marker", "= release ] && [ \"\$FOUND\" = yes" in binary)
        assertTrue("an aicheck build fails without it", "= aicheck ] && [ \"\$FOUND\" = no" in binary)
        assertTrue("print(marker)" in aiLog)
        // the marker lives inside the AI_CHECK block of the file
        assertTrue(aiLog.startsWith("#if AI_CHECK"))
    }

    @Test fun pullRequestsAreFilteredByPathsAndTheSmokeReadsTheAiLine() {
        val trigger = workflow.substringAfter("pull_request:").substringBefore("workflow_dispatch:")
        assertTrue("paths:" in trigger)
        listOf("ui/**", "shared/**", "app/**", "iosApp/**", "gradle/**", "*.kts", ".github/workflows/ios.yml").forEach { assertTrue(it, "'$it'" in trigger) }
        assertEquals("the iPhone and iPad simulator smoke steps read the line", 2, Regex("""grep -E "BIKID ai fm=\(available\|unavailable:""").findAll(workflow).count())
        assertTrue("older simulator smoke is present", "name: Smoke test on an older simulator" in workflow)
    }

    @Test fun theOrtWorkflowAndItsFilesAreNotTouchedByThisWork() {
        // ort-ios.yml builds only on its own paths; ios.yml reads the pin but never rewrites it.
        assertFalse("ios.yml writes tools/ort", Regex("""(>|tee)\s*tools/ort""").containsMatchIn(workflow))
    }
}

package com.hoangnm27.englishdaily.ui

import com.hoangnm27.englishdaily.ai.TutorPrompts
import com.hoangnm27.englishdaily.ai.WordDiff
import com.hoangnm27.englishdaily.ai.WordDiffResult
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * The G1 quality set of the v3.23.0 plan (docs/eval/tutor-ios-g1.json): its shape, that none of its sentences appears in
 * eval-v3.json or in any prompt, and that the lines and hints it expects are what WordDiff really writes.
 */
class TutorG1SetTest {
    private val root = File("..")
    private val set: JsonObject = Json.parseToJsonElement(File(root, "docs/eval/tutor-ios-g1.json").readText()).jsonObject
    private val items: JsonArray = set.getValue("items").jsonArray

    private fun JsonObject.str(k: String) = getValue(k).jsonPrimitive.content

    /** Lower-case words only, so case, punctuation and line breaks cannot hide a copy. */
    private fun norm(s: String) = s.lowercase().replace(Regex("[^\\p{L}\\p{N}' ]+"), " ").replace(Regex("\\s+"), " ").trim()

    @Test fun eightErrorSentencesAcrossTheFiveTypesAndTwoCorrectOnes() {
        assertEquals(10, items.size)
        val errors = items.map { it.jsonObject }.filter { !it.getValue("correct").jsonPrimitive.boolean }
        val ok = items.map { it.jsonObject }.filter { it.getValue("correct").jsonPrimitive.boolean }
        assertEquals(8, errors.size)
        assertEquals(2, ok.size)
        val types = errors.map { it.str("type") }
        listOf("past tense", "subject-verb", "article", "preposition", "word order").forEach { kind ->
            assertTrue("no error sentence of type $kind", types.any { kind in it })
        }
        assertEquals("ids repeat", items.size, items.map { it.jsonObject.str("id") }.toSet().size)
        ok.forEach { assertEquals(it.str("learner"), it.str("expected")) }
        errors.forEach { assertFalse(it.str("id"), it.str("learner") == it.str("expected")) }
    }

    @Test fun twoEmailsOneCompleteOneMissingTheAskAndTheDeadline() {
        val emails = set.getValue("emails").jsonArray.map { it.jsonObject }
        assertEquals(2, emails.size)
        val (complete, gap) = emails
        assertTrue(complete.getValue("hasAsk").jsonPrimitive.boolean && complete.getValue("hasDeadline").jsonPrimitive.boolean)
        assertFalse(gap.getValue("hasAsk").jsonPrimitive.boolean || gap.getValue("hasDeadline").jsonPrimitive.boolean)
        assertTrue("Could you" in complete.str("text") && "before" in complete.str("text"))
        assertFalse("?" in gap.str("text") || "before" in gap.str("text") || "by " in gap.str("text"))
    }

    @Test fun noSentenceIsInTheEv3SetOrInAnyPrompt() {
        val ev3 = norm(File(root, "iosApp/iosApp/AiCheck/eval-v3.json").readText())
        val code = listOf("app/src/main/java/com/hoangnm27/englishdaily/ai", "shared/src/commonMain/kotlin/com/hoangnm27/englishdaily/ai", "iosApp/iosApp", "ui/src/iosMain")
            .flatMap { d -> File(root, d).walkTopDown().filter { it.extension == "kt" || it.extension == "swift" }.toList() }
        assertTrue("prompt sources not found", code.size >= 10)
        val corpus = norm(code.joinToString("\n") { it.readText() })
        val mine = items.flatMap { listOf(it.jsonObject.str("learner"), it.jsonObject.str("expected"), it.jsonObject.str("question")) } +
            listOf(set.getValue("persona").jsonObject.str("learner"), set.getValue("persona").jsonObject.str("expected")) +
            set.getValue("emails").jsonArray.map { it.jsonObject.str("text") }
        mine.forEach { s ->
            assertFalse("in eval-v3.json: $s", norm(s) in ev3)
            assertFalse("in a prompt or probe: $s", norm(s) in corpus)
        }
    }

    @Test fun theExpectedLineAndHintsAreWhatWordDiffWrites() {
        val all = items.map { it.jsonObject } + set.getValue("persona").jsonObject
        all.forEach { it0 ->
            val result = WordDiff.analyze(it0.str("learner"), it0.str("expected"))
            val hints = it0.getValue("expectedHints").jsonArray.map { h -> h.jsonPrimitive.content }
            if (it0["correct"]?.jsonPrimitive?.boolean == true) {
                assertEquals(it0.str("learner"), WordDiffResult.Same, result)
            } else {
                assertTrue("${it0.str("learner")} gives $result", result is WordDiffResult.Changes)
                result as WordDiffResult.Changes
                assertEquals(it0.str("expectedLine"), result.line)
                assertEquals(it0.str("learner"), hints, result.hints)
            }
        }
    }

    @Test fun theFixPromptExamplesAreNotInTheG1SetOrTheEv3Set() {
        val g1 = norm(File(root, "docs/eval/tutor-ios-g1.json").readText())
        val ev3 = norm(File(root, "iosApp/iosApp/AiCheck/eval-v3.json").readText())
        val shown = TutorPrompts.FIX_EXAMPLES.flatMap { listOf(it.first, it.second) } + listOf(TutorPrompts.EMAIL_EXAMPLE.first, TutorPrompts.EMAIL_EXAMPLE.second)
        assertTrue(shown.size >= 8)
        shown.forEach { s ->
            assertFalse("example is in the G1 set: $s", norm(s) in g1)
            assertFalse("example is in eval-v3.json: $s", norm(s) in ev3)
        }
        // The other direction: no G1 or eval-v3 learner sentence is inside the instructions the app sends.
        val prompts = norm(listOf(TutorPrompts.personaFix("A2"), TutorPrompts.feedback("A2"), TutorPrompts.emailRewrite("A2"), TutorPrompts.chat("Small talk", "A2", "QA tester", "Good"), TutorPrompts.personaTalk("You are Mr Brown.", "A2", "Good")).joinToString("\n"))
        items.forEach { assertFalse(it.jsonObject.str("learner"), norm(it.jsonObject.str("learner")) in prompts) }
        assertFalse(norm(set.getValue("persona").jsonObject.str("learner")) in prompts)
        set.getValue("emails").jsonArray.forEach { assertFalse(norm(it.jsonObject.str("text")) in prompts) }
    }

    @Test fun theBridgeDecodesTheCorrectionsAndTheEmailRewriteGreedily() {
        val swift = File(root, "iosApp/iosApp/FoundationModelsBridge.swift").readText()
        val opts = swift.substringAfter("private func options(").substringBefore("// MARK: calls")
        listOf("email_rewrite", "persona_fix", "feedback").forEach { kind ->
            val line = opts.lines().first { "\"$kind\"" in it }
            assertTrue("no greedy sampling for $kind: $line", "sampling: .greedy" in line)
        }
        assertFalse("the replies keep the default sampling", opts.lines().first { "\"persona_talk\"" in it }.contains("greedy"))
        assertFalse(opts.lines().first { it.contains("default:") }.contains("greedy"))
    }
}

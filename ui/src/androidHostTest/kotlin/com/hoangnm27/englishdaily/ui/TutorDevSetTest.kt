package com.hoangnm27.englishdaily.ui

import com.hoangnm27.englishdaily.ai.GrammarRules
import com.hoangnm27.englishdaily.ai.WordDiff
import com.hoangnm27.englishdaily.ai.WordDiffResult
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * The dev set of the tuning round after build 71 (docs/eval/tutor-ios-dev.json): its shape, that none of its sentences is in
 * (or a near copy of one in) G1, eval-v3.json or any prompt, and what the rule layer ([GrammarRules]) does to it.
 */
class TutorDevSetTest {
    private val root = File("..")
    private val set: JsonObject = Json.parseToJsonElement(File(root, "docs/eval/tutor-ios-dev.json").readText()).jsonObject
    private val items: List<JsonObject> = set.getValue("items").jsonArray.map { it.jsonObject }

    private fun JsonObject.str(k: String) = getValue(k).jsonPrimitive.content
    private fun JsonObject.isCorrect() = getValue("correct").jsonPrimitive.boolean

    private fun norm(s: String) = s.lowercase().replace('\u2019', '\'').replace(Regex("[^\\p{L}\\p{N}' ]+"), " ").replace(Regex("\\s+"), " ").trim()
    private fun tokens(s: String): Set<String> = norm(s).split(' ').filter { it.isNotEmpty() }.toSet()
    private fun jaccard(a: String, b: String): Double {
        val x = tokens(a)
        val y = tokens(b)
        if (x.isEmpty() || y.isEmpty()) return 0.0
        return x.intersect(y).size.toDouble() / x.union(y).size
    }

    private fun strings(e: JsonElement, out: MutableList<String>) {
        when (e) {
            is JsonObject -> e.values.forEach { strings(it, out) }
            is JsonArray -> e.forEach { strings(it, out) }
            else -> if (e.jsonPrimitive.isString) out += e.jsonPrimitive.content
        }
    }

    private fun sentencesOf(file: String): List<String> {
        val all = ArrayList<String>()
        strings(Json.parseToJsonElement(File(root, file).readText()), all)
        return all.filter { tokens(it).size >= 3 }
    }

    private val classes = listOf(
        "past -ed", "irregular past", "subject-verb agreement", "plural -s", "missing article", "extra article",
        "preposition of time/place", "adverb word order",
    )

    @Test fun twentyFourErrorSentencesInEightClassesAndSixCorrectOnes() {
        assertEquals(30, items.size)
        val errors = items.filter { !it.isCorrect() }
        val ok = items.filter { it.isCorrect() }
        assertEquals(24, errors.size)
        assertEquals(6, ok.size)
        assertEquals("ids repeat", items.size, items.map { it.str("id") }.toSet().size)
        classes.forEach { c -> assertEquals(c, 3, errors.count { it.str("class") == c }) }
        assertEquals(classes.toSet(), errors.map { it.str("class") }.toSet())
        assertEquals(setOf("correct"), ok.map { it.str("class") }.toSet())
        ok.forEach { assertEquals(it.str("learner"), it.str("expected")) }
        errors.forEach { assertFalse(it.str("id"), it.str("learner") == it.str("expected")) }
        assertEquals("topics", setOf("everyday", "family", "work", "travel"), items.map { it.str("topic") }.toSet())
        items.forEach { assertTrue(it.str("id"), it.str("learner").all { c -> c.code < 128 } && it.str("expected").all { c -> c.code < 128 }) }
    }

    @Test fun everyErrorIsOneSmallEditThatWordDiffCanShow() {
        items.filter { !it.isCorrect() }.forEach {
            val d = WordDiff.analyze(it.str("learner"), it.str("expected"))
            assertTrue("${it.str("id")} gives $d", d is WordDiffResult.Changes)
            assertTrue(it.str("id"), WordDiff.plausibleCorrection(it.str("learner"), it.str("expected")))
        }
    }

    @Test fun noSentenceIsInOrNearG1OrEv3() {
        val reference = sentencesOf("docs/eval/tutor-ios-g1.json") + sentencesOf("iosApp/iosApp/AiCheck/eval-v3.json")
        assertTrue("reference sets not found", reference.size >= 30)
        items.flatMap { listOf(it.str("learner"), it.str("expected")) }.forEach { mine ->
            reference.forEach { other ->
                assertTrue("'$mine' is a copy of or too close to '$other'", norm(mine) != norm(other) && jaccard(mine, other) < 0.6)
            }
        }
    }

    @Test fun noSentenceIsInOrNearAnyPrompt() {
        val code = listOf(
            "app/src/main/java/com/hoangnm27/englishdaily/ai", "shared/src/commonMain/kotlin/com/hoangnm27/englishdaily/ai",
            "iosApp/iosApp", "ui/src/iosMain",
        ).flatMap { d -> File(root, d).walkTopDown().filter { it.extension == "kt" || it.extension == "swift" }.toList() }
        assertTrue("prompt sources not found", code.size >= 10)
        val corpus = norm(code.joinToString("\n") { it.readText() })
        val literal = Regex("\"((?:[^\"\\\\]|\\\\.)*)\"")
        val pieces = code.flatMap { f ->
            literal.findAll(f.readText()).map { it.groupValues[1].replace("\\\"", "\"").replace("\\n", " ") }.toList()
        }.flatMap { it.split(Regex("(?<=[.?!])\\s+")) + it }.filter { tokens(it).size >= 3 }
        assertTrue("no string literals found", pieces.size > 50)
        items.flatMap { listOf(it.str("learner"), it.str("expected")) }.forEach { mine ->
            assertFalse("in a prompt or probe: $mine", norm(mine) in corpus)
            pieces.forEach { p -> assertTrue("'$mine' is too close to '$p'", jaccard(mine, p) < 0.6) }
        }
    }

    @Test fun theBlindSetIsWholeAndNotNearG1OrEv3() {
        val blind = Json.parseToJsonElement(File(root, "docs/eval/tutor-ios-blind.json").readText()).jsonObject.getValue("items").jsonArray.map { it.jsonObject }
        assertEquals(96, blind.size)
        assertEquals(30, blind.count { it.isCorrect() })
        classes.forEach { c -> assertEquals(c, 7, blind.count { it.str("class") == c }) }
        val reference = sentencesOf("docs/eval/tutor-ios-g1.json") + sentencesOf("iosApp/iosApp/AiCheck/eval-v3.json")
        blind.forEach { b ->
            val accepted = b.getValue("accepted").jsonArray.map { it.jsonPrimitive.content }
            assertEquals(b.str("id"), accepted.first(), b.str("expected"))
            if (!b.isCorrect()) assertFalse(b.str("id"), b.str("learner") in accepted)
            reference.forEach { assertTrue("'${b.str("learner")}' is too close to '$it'", jaccard(b.str("learner"), it) < 0.6) }
            if (b.isCorrect()) assertNull(b.str("id"), GrammarRules.fix(b.str("learner")))
        }
    }

    @Test fun theLabChatScriptIsNewToo() {
        val swift = File(root, "iosApp/iosApp/AiCheck/TutorLabProbe.swift").readText()
        val block = swift.substringAfter("static let script: [String] = [").substringBefore("]")
        val script = Regex("\"([^\"]+)\"").findAll(block).map { it.groupValues[1] }.toList()
        assertEquals(8, script.size)
        val reference = sentencesOf("docs/eval/tutor-ios-g1.json") + sentencesOf("iosApp/iosApp/AiCheck/eval-v3.json") +
            items.flatMap { listOf(it.str("learner"), it.str("expected")) }
        script.forEach { mine ->
            reference.forEach { other -> assertTrue("'$mine' is too close to '$other'", norm(mine) != norm(other) && jaccard(mine, other) < 0.6) }
        }
    }

    @Test fun aRuleThatFiresOnTheDevSetGivesExactlyTheExpectedSentence() {
        items.forEach {
            val fixed = GrammarRules.fix(it.str("learner"))
            if (it.isCorrect()) assertNull(it.str("id"), fixed)
            else if (fixed != null) assertEquals(it.str("id"), it.str("expected"), fixed)
        }
    }

    @Test fun ruleRecallPerClassOnTheDevSet() {
        val hits = items.filter { !it.isCorrect() && GrammarRules.fix(it.str("learner")) != null }.groupBy { it.str("class") }.mapValues { it.value.size }
        println("RULES RECALL " + classes.joinToString(", ") { "$it ${hits[it] ?: 0}/3" })
        assertEquals(
            mapOf(
                "past -ed" to 3, "irregular past" to 2, "extra article" to 2, "preposition of time/place" to 2, "adverb word order" to 3,
            ),
            hits,
        )
    }
}

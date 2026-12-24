package com.hoangnm27.englishdaily.ui

import com.hoangnm27.englishdaily.ai.GrammarRules
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Precision of the rule layer: every sentence of every string in the shipped course content (app/src/main/assets/content),
 * the correct dev sentences and the correct G1 sentences must come out of each rule unchanged.
 */
class GrammarRulesCorpusTest {
    private val root = File("..")

    private fun strings(e: JsonElement, out: MutableList<String>) {
        when (e) {
            is JsonObject -> e.values.forEach { strings(it, out) }
            is JsonArray -> e.forEach { strings(it, out) }
            else -> if (e.jsonPrimitive.isString) out += e.jsonPrimitive.content
        }
    }

    private fun sentences(text: String): List<String> =
        text.split(Regex("[\\r\\n]+")).flatMap { it.split(Regex("(?<=[.?!])\\s+")) }.map { it.trim() }.filter { it.isNotEmpty() }

    private val rules: Map<String, (String) -> String?> = mapOf(
        "weekday" to GrammarRules::weekdayPreposition,
        "clock" to GrammarRules::clockPreposition,
        "fronted" to GrammarRules::frontedAdverb,
        "adverb" to GrammarRules::adverbPosition,
        "meal" to GrammarRules::mealArticle,
        "past" to GrammarRules::pastTime,
        "sport" to GrammarRules::sportArticle,
        "date" to GrammarRules::datePreposition,
        "never" to GrammarRules::neverPosition,
        "phrase" to GrammarRules::adverbPhrasePosition,
        "all" to GrammarRules::fix,
    )

    private fun contentSentences(): List<String> {
        val files = File(root, "app/src/main/assets/content").listFiles { f -> f.extension == "json" }!!.sortedBy { it.name }
        assertTrue("content files not found", files.size >= 10)
        return files.flatMap { f ->
            val all = ArrayList<String>()
            strings(Json.parseToJsonElement(f.readText()), all)
            all.flatMap { sentences(it) }
        }
    }

    @Test fun noRuleChangesAnySentenceOfTheShippedContentOrTheCorrectEvalSentences() {
        val content = contentSentences()
        val dev = Json.parseToJsonElement(File(root, "docs/eval/tutor-ios-dev.json").readText()).jsonObject.getValue("items").jsonArray
            .map { it.jsonObject }.filter { it.getValue("correct").jsonPrimitive.boolean }.map { it.getValue("learner").jsonPrimitive.content }
        val g1 = Json.parseToJsonElement(File(root, "docs/eval/tutor-ios-g1.json").readText()).jsonObject.getValue("items").jsonArray
            .map { it.jsonObject }.filter { it.getValue("correct").jsonPrimitive.boolean }.map { it.getValue("learner").jsonPrimitive.content }
        assertEquals(6, dev.size)
        assertEquals(2, g1.size)
        val corpus = content + dev + g1
        println("RULES CORPUS sentences checked: ${corpus.size} (content ${content.size}, dev correct ${dev.size}, G1 correct ${g1.size})")
        assertTrue("corpus too small: ${corpus.size}", corpus.size > 30000)
        rules.forEach { (name, rule) ->
            val changed = corpus.mapNotNull { s -> rule(s)?.let { s to it } }
            println("RULES CORPUS $name: ${changed.size} changed of ${corpus.size}" + changed.take(10).joinToString("") { "\n  ${it.first}  ->  ${it.second}" })
            assertEquals("rule $name changed correct sentences: " + changed.take(5), 0, changed.size)
        }
    }
}

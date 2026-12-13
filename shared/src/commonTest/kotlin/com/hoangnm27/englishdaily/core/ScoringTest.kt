package com.hoangnm27.englishdaily.core

import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.test.Test

class ScoringTest {
    @Test fun wordsLowercasesAndDropsPunctuation() {
        assertEquals(listOf("hello", "world"), Scoring.words("Hello, WORLD!"))
    }

    @Test fun contractionsExpand() {
        assertEquals(listOf("it", "is", "fine"), Scoring.words("It's fine"))
        assertEquals(listOf("i", "do", "not", "know"), Scoring.words("I dont know"))
    }

    @Test fun ambiguousApostropheFreeFormsStayWords() {
        // "its", "were", "well" are real words, so they must not be expanded.
        assertEquals(listOf("its", "tail"), Scoring.words("its tail"))
        assertEquals(listOf("we", "were", "here"), Scoring.words("we were here"))
    }

    @Test fun numbersBecomeWords() {
        assertEquals(listOf("i", "have", "two", "cats"), Scoring.words("I have 2 cats"))
    }

    @Test fun exactMatchScores100() {
        assertEquals(100, Scoring.match("I'm glad I could help.", "I am glad I could help").score)
    }

    @Test fun partialMatchMarksMissingWords() {
        val r = Scoring.match("I am glad I could help", "I am glad I can help you")
        assertEquals(83, r.score)
        assertEquals(listOf("could"), r.marks.filter { !it.ok }.map { it.word })
        assertEquals(listOf("can", "you"), r.extra)
    }

    @Test fun emptyTargetScoresZero() {
        assertEquals(0, Scoring.match("", "anything").score)
    }

    @Test fun bestMatchPicksHighestAlternative() {
        val (text, r) = Scoring.bestMatch("good morning", listOf("good mourning", "good morning"))
        assertEquals("good morning", text)
        assertEquals(100, r.score)
    }

    @Test fun bestMatchHandlesNoAlternatives() {
        assertEquals(0, Scoring.bestMatch("hello", emptyList()).second.score)
    }

    @Test fun keywordScoreCountsKeywords() {
        assertEquals(100, Scoring.keywordScore("We need to fix the login bug today", listOf("fix", "bug")))
        assertEquals(50, Scoring.keywordScore("We need to fix it", listOf("fix", "bug")))
        assertTrue(Scoring.keywordScore("yes", emptyList()) < 100)
    }

    @Test fun sameTextForgivesCaseAndContractions() {
        assertTrue(Scoring.sameText("It's OK.", "it is ok"))
    }

    @Test fun digitsMatchSpokenNumbers() {
        assertEquals("fifty", Scoring.numberWords(50))
        assertEquals("forty five", Scoring.numberWords(45))
        assertEquals("three hundred", Scoring.numberWords(300))
        assertEquals("two thousand eighty seven", Scoring.numberWords(2087))
        assertEquals(listOf("i", "need", "fifty", "units"), Scoring.words("I need 50 units."))
        assertEquals(listOf("twenty", "percent", "more"), Scoring.words("20% more"))
        assertEquals(listOf("one", "thousand", "two", "hundred"), Scoring.words("1,200"))
        assertEquals(100, Scoring.keywordScore("We need 50 units before Friday", listOf("fifty", "friday")))
        assertEquals(100, Scoring.keywordScore("We'd like 45-day payment terms", listOf("forty-five", "payment terms")))
        assertEquals(100, Scoring.keywordScore("Can you change blue to gray", listOf("change", "grey")))
    }

    @Test fun keywordMarksAgreeWithKeywordScore() {
        val cases = listOf(
            "We need fifty units before Friday" to listOf("fifty", "friday", "invoice"),
            "I was walking to the office" to listOf("walk", "office"),
            "We'd like 45-day payment terms" to listOf("forty-five", "payment terms", "discount"),
            "um" to listOf("price"),
            "" to emptyList(),
        )
        cases.forEach { (answer, keys) ->
            val marks = Scoring.keywordMarks(answer, keys)
            assertEquals(keys, marks.map { it.word }, "words for \"$answer\"")
            if (keys.isNotEmpty()) assertEquals(Scoring.keywordScore(answer, keys), marks.count { it.ok } * 100 / keys.size, "score for \"$answer\"")
        }
        val m = Scoring.keywordMarks("We need fifty units", listOf("fifty", "friday")).map { it.ok }
        assertEquals(listOf(true, false), m)
    }
}

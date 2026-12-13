package com.hoangnm27.englishdaily.core

/** A target word and whether the learner's speech / typing contained it in order. */
data class WordMark(val word: String, val ok: Boolean)

data class MatchResult(val score: Int, val marks: List<WordMark>, val extra: List<String>)

object Scoring {
    private val contractions = mapOf(
        "i'm" to "i am", "you're" to "you are", "he's" to "he is", "she's" to "she is", "it's" to "it is",
        "we're" to "we are", "they're" to "they are", "that's" to "that is", "there's" to "there is",
        "what's" to "what is", "where's" to "where is", "how's" to "how is", "who's" to "who is",
        "isn't" to "is not", "aren't" to "are not", "wasn't" to "was not", "weren't" to "were not",
        "don't" to "do not", "doesn't" to "does not", "didn't" to "did not", "can't" to "can not",
        "cannot" to "can not", "won't" to "will not", "wouldn't" to "would not", "couldn't" to "could not",
        "shouldn't" to "should not", "haven't" to "have not", "hasn't" to "has not", "hadn't" to "had not",
        "i've" to "i have", "you've" to "you have", "we've" to "we have", "they've" to "they have",
        "i'll" to "i will", "you'll" to "you will", "he'll" to "he will", "she'll" to "she will",
        "we'll" to "we will", "they'll" to "they will", "it'll" to "it will", "i'd" to "i would",
        "let's" to "let us", "gonna" to "going to", "wanna" to "want to",
    ).let { m ->
        // Typed answers often drop the apostrophe ("im", "dont"). Add those forms where they are not real words.
        val ambiguous = setOf("hes", "shes", "its", "were", "well", "shell", "id", "lets", "hell", "wed", "ill", "whos")
        m + m.mapKeys { it.key.replace("'", "") }.filterKeys { it !in ambiguous && it !in m }
    }
    /** US and UK spellings speech recognition may return for the same word: compare in one form. */
    private val spellings = mapOf(
        "gray" to "grey", "color" to "colour", "colors" to "colours", "favorite" to "favourite",
        "center" to "centre", "authorized" to "authorised", "canceled" to "cancelled", "program" to "programme",
    )

    private val ones = listOf(
        "zero", "one", "two", "three", "four", "five", "six", "seven", "eight", "nine", "ten",
        "eleven", "twelve", "thirteen", "fourteen", "fifteen", "sixteen", "seventeen", "eighteen", "nineteen",
    )
    private val tens = listOf("", "", "twenty", "thirty", "forty", "fifty", "sixty", "seventy", "eighty", "ninety")

    /**
     * Digits as spoken words, so speech recognition that writes "50" matches "fifty" ("2087" -> "two thousand
     * eighty seven"). No "and", hyphens become spaces. Numbers over 999,999 stay as digits.
     */
    fun numberWords(n: Int): String = when {
        n < 20 -> ones[n]
        n < 100 -> tens[n / 10] + if (n % 10 != 0) " " + ones[n % 10] else ""
        n < 1000 -> ones[n / 100] + " hundred" + if (n % 100 != 0) " " + numberWords(n % 100) else ""
        n < 1_000_000 -> numberWords(n / 1000) + " thousand" + if (n % 1000 != 0) " " + numberWords(n % 1000) else ""
        else -> n.toString()
    }

    /** Lowercase words without punctuation, contractions expanded, so "It's" == "it is". */
    fun words(s: String): List<String> {
        val cleaned = s.lowercase()
            .replace('’', '\'')
            .replace("%", " percent ")
            .replace(Regex("(\\d)[,.](\\d{3})\\b"), "$1$2")
            .replace(Regex("[^a-z0-9' ]"), " ")
        return cleaned.split(Regex("\\s+")).filter { it.isNotBlank() }.flatMap { w0 ->
            val w = w0.trim('\'')
            val exp = contractions[w] ?: spellings[w] ?: w.takeIf { it.length in 1..6 && it.all(Char::isDigit) }?.let { numberWords(it.toInt()) } ?: w
            exp.split(" ")
        }.filter { it.isNotBlank() }
    }

    /** Longest common subsequence alignment of target vs heard words. score = % of target words matched. */
    fun match(target: String, heard: String): MatchResult {
        val t = words(target)
        val h = words(heard)
        if (t.isEmpty()) return MatchResult(0, emptyList(), h)
        val dp = Array(t.size + 1) { IntArray(h.size + 1) }
        for (i in t.indices.reversed()) for (j in h.indices.reversed()) {
            dp[i][j] = if (t[i] == h[j]) dp[i + 1][j + 1] + 1 else maxOf(dp[i + 1][j], dp[i][j + 1])
        }
        val okIdx = mutableSetOf<Int>()
        val usedH = mutableSetOf<Int>()
        var i = 0; var j = 0
        while (i < t.size && j < h.size) {
            when {
                t[i] == h[j] -> { okIdx += i; usedH += j; i++; j++ }
                dp[i + 1][j] >= dp[i][j + 1] -> i++
                else -> j++
            }
        }
        val marks = t.mapIndexed { idx, w -> WordMark(w, idx in okIdx) }
        val extra = h.filterIndexed { idx, _ -> idx !in usedH }
        return MatchResult((okIdx.size * 100) / t.size, marks, extra)
    }

    /** Best score over the recognizer's alternatives. */
    fun bestMatch(target: String, alternatives: List<String>): Pair<String, MatchResult> =
        alternatives.ifEmpty { listOf("") }.map { it to match(target, it) }.maxBy { it.second.score }

    /**
     * Whether [keyword] is among the [heard] words (see [words]): every word of the keyword is there, or some heard word starts
     * like it (its first four letters, so "walking" meets "walk"). The one rule behind [keywordScore] and [keywordMarks].
     */
    fun keywordHit(heard: Set<String>, keyword: String): Boolean =
        words(keyword).all { it in heard } || heard.any { it.startsWith(keyword.lowercase().take(4)) }

    /** Loose check for open answers: share of keywords present. */
    fun keywordScore(answer: String, keywords: List<String>): Int {
        if (keywords.isEmpty()) return if (words(answer).size >= 3) 100 else 50
        val w = words(answer).toSet()
        val hit = keywords.count { k -> keywordHit(w, k) }
        return (hit * 100) / keywords.size
    }

    /** Each keyword and whether the answer has it, by the same rule as [keywordScore]. */
    fun keywordMarks(answer: String, keywords: List<String>): List<WordMark> {
        val w = words(answer).toSet()
        return keywords.map { WordMark(it, keywordHit(w, it)) }
    }

    /** Typed answer equality, forgiving case, punctuation and contractions. */
    fun sameText(a: String, b: String): Boolean = words(a) == words(b)

    fun verdict(score: Int): String = when {
        score >= 90 -> "Rất rõ"
        score >= 70 -> "Khá rõ"
        score >= 50 -> "Cần rõ hơn"
        else -> "Chưa nghe ra"
    }
}

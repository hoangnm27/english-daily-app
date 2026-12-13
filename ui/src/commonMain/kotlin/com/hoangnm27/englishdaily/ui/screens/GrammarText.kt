package com.hoangnm27.englishdaily.ui.screens

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.buildAnnotatedString

// A grammar explanation is one string: Vietnamese prose with English examples. These pure functions split it into the
// blocks the screen shows (rule, structure table, usage cards, common mistakes) and find the English runs to set in
// bold (docs/plans/v3.20.0-practice-onboarding.md, item 20). The content is not touched: the structure is in the text.

/** One block of an explanation. */
sealed interface ExplanationBlock {
    /** The first paragraph: the rule in one breath. */
    data class Rule(val text: String) : ExplanationBlock

    /** Lines written as `left | right`, shown as a two-column table. */
    data class Structure(val rows: List<Pair<String, String>>) : ExplanationBlock

    /** Any later paragraph: one card each. */
    data class Usage(val text: String) : ExplanationBlock

    /** A paragraph that starts with "Lỗi hay gặp": collapsed until the learner opens it. */
    data class Mistakes(val text: String) : ExplanationBlock
}

private const val MISTAKES = "Lỗi hay gặp"
private const val PIPE = " | "

/** Splits [text] into blocks, in reading order. */
fun explanationBlocks(text: String): List<ExplanationBlock> {
    val out = mutableListOf<ExplanationBlock>()
    val paragraphs = text.replace("\r\n", "\n").split(Regex("\n\\s*\n")).map { it.trim('\n', ' ') }.filter { it.isNotEmpty() }
    paragraphs.forEachIndexed { pi, p ->
        if (pi > 0 && p.startsWith(MISTAKES)) { out += ExplanationBlock.Mistakes(p); return@forEachIndexed }
        // Consecutive lines with a pipe are one table; the lines around them keep their paragraph's role.
        val lines = p.split('\n').filter { it.isNotBlank() }
        var i = 0
        while (i < lines.size) {
            if (PIPE in lines[i]) {
                val rows = mutableListOf<Pair<String, String>>()
                while (i < lines.size && PIPE in lines[i]) {
                    rows += lines[i].substringBefore(PIPE).trim() to lines[i].substringAfter(PIPE).trim()
                    i++
                }
                out += ExplanationBlock.Structure(rows)
            } else {
                val run = mutableListOf<String>()
                while (i < lines.size && PIPE !in lines[i]) { run += lines[i]; i++ }
                val t = run.joinToString("\n")
                out += if (pi == 0 && out.none { it is ExplanationBlock.Rule }) ExplanationBlock.Rule(t) else ExplanationBlock.Usage(t)
            }
        }
    }
    return out
}

/**
 * Vietnamese words written without diacritics (a habit of the lesson texts: "khi", "cho", "hai"). They are ASCII, so a
 * plain "every ASCII word is English" rule would bold them; they are never English runs, in any branch.
 */
val vietnameseAscii: Set<String> = setOf(
    "khi", "cho", "hai", "di", "ta", "ngay", "ba", "trong", "ra", "danh", "sau", "hay", "nhau", "quan", "gian", "quy", "lai", "thay",
    "trang", "theo", "quen", "tin", "chung", "nghe", "anh", "mang", "xong", "chia", "sai", "mong", "xin", "xa", "kia",
    "la", "va", "co", "den", "ve", "nen", "duoc", "dung", "mot", "nhung", "voi", "khong", "cua", "cac", "nhu", "neu", "thi",
    "hoac", "roi", "da", "se", "dang", "nay", "nam", "sao", "cung",
)

private class Token(val start: Int, val end: Int, val word: String)

private fun isQuote(c: Char) = c == '"' || c == '\u201C' || c == '\u201D'
private fun isApostrophe(c: Char) = c == '\'' || c == '\u2019'

/** Words of whole letters and digits; an apostrophe between two of them stays inside ("I'm", "wasn't"). */
private fun tokens(text: String): List<Token> {
    val out = mutableListOf<Token>()
    var i = 0
    while (i < text.length) {
        if (!text[i].isLetterOrDigit()) { i++; continue }
        var j = i
        while (j < text.length && (text[j].isLetterOrDigit() || (isApostrophe(text[j]) && j + 1 < text.length && text[j + 1].isLetterOrDigit() && j > i))) j++
        out += Token(i, j, text.substring(i, j))
        i = j
    }
    return out
}

/**
 * The ranges (end inclusive) of English runs to set in bold. A word is a whole run of Unicode letters ("tiếp" is one word, never cut
 * at "ế"); an ASCII-only word is a candidate, and the diacritic-less Vietnamese of [vietnameseAscii] is removed everywhere.
 * A candidate is bold when it is inside quotes, after a colon on its line, has an apostrophe, mixes a letter with a digit
 * ("V3"), or has another candidate next to it. A single bare word is never bold. Neighbouring bold words join into one run.
 */
fun englishRuns(text: String): List<IntRange> {
    val toks = tokens(text)
    if (toks.isEmpty()) return emptyList()
    val candidate = toks.map { t ->
        t.word.all { it.code < 128 } && t.word.lowercase() !in vietnameseAscii && t.word.any { it.isLetter() }
    }
    // Quote state and colon state at each token start.
    val inQuote = BooleanArray(toks.size)
    val afterColon = BooleanArray(toks.size)
    run {
        var q = false
        var ti = 0
        var colonOnLine = false
        for (pos in text.indices) {
            if (text[pos] == '\n') colonOnLine = false
            if (isQuote(text[pos])) q = !q
            if (text[pos] == ':') colonOnLine = true
            while (ti < toks.size && toks[ti].start == pos) {
                inQuote[ti] = q; afterColon[ti] = colonOnLine; ti++
            }
        }
    }
    // Two candidates are neighbours when only spaces, commas, slashes or hyphens lie between them.
    fun joined(a: Token, b: Token) = text.substring(a.end, b.start).all { it == ' ' || it == ',' || it == '/' || it == '-' } && text.substring(a.end, b.start).isNotEmpty()
    val bold = BooleanArray(toks.size) { k ->
        val t = toks[k]
        candidate[k] && (
            inQuote[k] || afterColon[k] ||
                t.word.any { isApostrophe(it) } ||
                (t.word.any { it.isDigit() } && t.word.any { it.isLetter() }) ||
                (k > 0 && candidate[k - 1] && joined(toks[k - 1], t)) ||
                (k + 1 < toks.size && candidate[k + 1] && joined(t, toks[k + 1]))
            )
    }
    val runs = mutableListOf<IntRange>()
    var k = 0
    while (k < toks.size) {
        if (!bold[k]) { k++; continue }
        var e = k
        while (e + 1 < toks.size && bold[e + 1] && joined(toks[e], toks[e + 1])) e++
        runs += toks[k].start until toks[e].end
        k = e + 1
    }
    return runs
}

/** [text] with its English runs in bold. */
fun boldEnglish(text: String): AnnotatedString = buildAnnotatedString {
    append(text)
    englishRuns(text).forEach { addStyle(SpanStyle(fontWeight = FontWeight.Bold), it.first, it.last + 1) }
}

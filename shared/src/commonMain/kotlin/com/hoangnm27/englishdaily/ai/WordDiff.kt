package com.hoangnm27.englishdaily.ai

/** What the learner is shown about the difference between their sentence and the corrected one. */
sealed interface WordDiffResult {
    /** Same words once case and punctuation are ignored: nothing to correct. */
    data object Same : WordDiffResult

    /** Too many separate changes for a line: the full corrected sentence is shown instead. */
    data object Rewrite : WordDiffResult

    /** [line] is "Sửa: ..." (see [WordDiff]); [hints] are at most two fixed Vietnamese sentences. */
    data class Changes(val line: String, val hints: List<String>) : WordDiffResult
}

/**
 * The "why" of a correction, computed from the two sentences only (never from model text): a word diff, and a fixed
 * Vietnamese hint when the change fits one of six closed classes by word shape. No model or platform code.
 */
object WordDiff {
    const val HINT_ORDER = "Trật tự từ: thường là chủ ngữ + động từ + tân ngữ, rồi mới đến trạng từ."
    const val HINT_ARTICLE_MISSING = "Thiếu mạo từ (a, an, the) trước danh từ."
    const val HINT_ARTICLE_EXTRA = "Thừa mạo từ ở đây."
    const val HINT_A_AN = "Dùng an trước âm nguyên âm, a trước âm phụ âm."
    const val HINT_PREPOSITION = "Giới từ thường đi theo cụm cố định: học cả cụm, đừng dịch từng từ."
    const val HINT_S = "Thêm hoặc bỏ -s/-es: động từ sau he/she/it, hoặc danh từ số nhiều."
    const val HINT_ED = "Thêm -ed: thường là động từ ở thì quá khứ đơn."

    private const val MAX_SEGMENTS = 3
    private const val MAX_HINTS = 2

    private val articles = setOf("a", "an", "the")
    private val prepositions = setOf(
        "in", "on", "at", "to", "for", "of", "with", "by", "from", "about", "into", "over", "under",
        "between", "during", "since", "until", "through", "across", "after", "before",
    )

    /** Whitespace split, edge characters that are not letters or digits stripped (an inner apostrophe stays), empties dropped. */
    internal fun tokens(text: String): List<String> =
        text.split(Regex("\\s+")).map { it.trim { c -> !c.isLetterOrDigit() } }.filter { it.isNotEmpty() }

    /** Share of the learner's words that [plausibleCorrection] needs to find again in the corrected sentence. */
    const val MIN_KEPT = 0.4

    /**
     * True when [better] can be a correction of [answer]: it keeps at least [MIN_KEPT] of the answer's words (a word counts
     * as kept when the other sentence has the same word, or one with the same first four letters: visit / visited) and it is
     * not a question when the answer is not one. A model that echoes the tutor's question or an earlier learner sentence
     * keeps almost nothing (device run, build 65: 0 to 1 word of 8), a real correction keeps at least half (the largest
     * rewrite in the tests keeps 5 of 8). Pure text, so it is the same on every platform.
     */
    fun plausibleCorrection(answer: String, better: String): Boolean {
        val a = tokens(answer).map { it.lowercase() }
        val b = tokens(better).map { it.lowercase() }
        if (a.isEmpty() || b.isEmpty()) return false
        if (better.trimEnd().endsWith("?") && !answer.trimEnd().endsWith("?")) return false
        val kept = a.count { w -> b.any { v -> w == v || (w.length >= 4 && v.length >= 4 && w.take(4) == v.take(4)) } }
        return kept.toDouble() / a.size >= MIN_KEPT
    }

    private class Segment(val deleted: List<String>, val inserted: List<String>)

    fun analyze(learner: String, better: String): WordDiffResult {
        val a = tokens(learner)
        val b = tokens(better)
        val la = a.map { it.lowercase() }
        val lb = b.map { it.lowercase() }
        if (la == lb) return WordDiffResult.Same
        if (la.isEmpty() || lb.isEmpty()) return WordDiffResult.Rewrite
        if (la.sorted() == lb.sorted()) {
            return WordDiffResult.Changes("Sửa: đổi thứ tự từ -> ${b.joinToString(" ")}", listOf(HINT_ORDER))
        }
        val segments = segments(a, b, la, lb)
        if (segments.size > MAX_SEGMENTS) return WordDiffResult.Rewrite
        val line = "Sửa: " + segments.joinToString("; ") { s ->
            when {
                s.deleted.isEmpty() -> "thêm ${s.inserted.joinToString(" ")}"
                s.inserted.isEmpty() -> "bỏ ${s.deleted.joinToString(" ")}"
                else -> "${s.deleted.joinToString(" ")} -> ${s.inserted.joinToString(" ")}"
            }
        }
        val hints = segments.mapNotNull { hintFor(it) }.distinct().take(MAX_HINTS)
        return WordDiffResult.Changes(line, hints)
    }

    /** Longest common subsequence; on a tie the walk deletes learner words before it inserts better ones. */
    private fun segments(a: List<String>, b: List<String>, la: List<String>, lb: List<String>): List<Segment> {
        val n = la.size
        val m = lb.size
        val lcs = Array(n + 1) { IntArray(m + 1) }
        for (i in n - 1 downTo 0) for (j in m - 1 downTo 0) {
            lcs[i][j] = if (la[i] == lb[j]) lcs[i + 1][j + 1] + 1 else maxOf(lcs[i + 1][j], lcs[i][j + 1])
        }
        val out = ArrayList<Segment>()
        var del = ArrayList<String>()
        var ins = ArrayList<String>()
        fun flush() {
            if (del.isNotEmpty() || ins.isNotEmpty()) out += Segment(del, ins)
            del = ArrayList()
            ins = ArrayList()
        }
        var i = 0
        var j = 0
        while (i < n || j < m) {
            when {
                i < n && j < m && la[i] == lb[j] -> { flush(); i++; j++ }
                j >= m || (i < n && lcs[i + 1][j] >= lcs[i][j + 1]) -> { del += a[i]; i++ }
                else -> { ins += b[j]; j++ }
            }
        }
        flush()
        return out
    }

    private fun hintFor(s: Segment): String? {
        val d = s.deleted.singleOrNull()?.lowercase()
        val ins = s.inserted.singleOrNull()?.lowercase()
        return when {
            s.deleted.isEmpty() && ins != null && ins in articles -> HINT_ARTICLE_MISSING
            s.inserted.isEmpty() && d != null && d in articles -> HINT_ARTICLE_EXTRA
            d == null || ins == null -> null
            d != ins && setOf(d, ins) == setOf("a", "an") -> HINT_A_AN
            d != ins && d in prepositions && ins in prepositions -> HINT_PREPOSITION
            plusS(d, ins) || plusS(ins, d) -> HINT_S
            plusEd(d, ins) -> HINT_ED
            else -> null
        }
    }

    /** [long] is [short] plus s, es, or ies for a final y. */
    private fun plusS(short: String, long: String): Boolean =
        long == short + "s" || long == short + "es" || (short.endsWith("y") && long == short.dropLast(1) + "ies")

    /** [long] is [short] plus ed, d for a final e, or ied for a final y. */
    private fun plusEd(short: String, long: String): Boolean =
        long == short + "ed" || (short.endsWith("e") && long == short + "d") || (short.endsWith("y") && long == short.dropLast(1) + "ied")
}

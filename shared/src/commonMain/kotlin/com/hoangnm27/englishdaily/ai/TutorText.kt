package com.hoangnm27.englishdaily.ai

/**
 * One chat message. [better] is the corrected version of the learner's sentence (on the learner's message), [raw] the
 * model's unparsed output (Android keeps it for the next prompt), [why] a short explanation line under [better]
 * (iOS computes it; Android never sets it).
 */
data class ChatMsg(val fromUser: Boolean, val text: String, val better: String? = null, val raw: String? = null, val why: String? = null)

/** Text handling around the tutor model's replies: no model or platform code, so iOS reuses it. */
object TutorText {
    /**
     * Persona lines are English only. The 1.5B model sometimes ends a line with byte-level tokenizer
     * debris (measured 2026-12-08: the characters U+00C4 U+0129 repeated at the end of a reply), so keep
     * printable ASCII after mapping typographic quotes and dashes to plain ones.
     */
    fun englishOnly(text: String): String = text
        .replace('\u2019', '\'').replace('\u2018', '\'').replace('\u201C', '"').replace('\u201D', '"')
        .replace('\u2013', '-').replace('\u2014', '-').replace("\u2026", "...")
        .filter { it.code in 32..126 }
        .replace(Regex(" {2,}"), " ")
        .trim()

    /** True when two sentences differ only in case, spacing or punctuation: no real correction. */
    fun sameSentence(a: String, b: String): Boolean {
        fun norm(x: String) = x.lowercase().filter { it.isLetterOrDigit() || it == ' ' }.replace(Regex(" +"), " ").trim()
        return norm(a) == norm(b)
    }

    fun parseTurn(raw: String): ChatMsg {
        val lines = raw.lines().map { it.trim() }.filter { it.isNotBlank() }
        val better = lines.firstOrNull { it.startsWith("Better:", true) }?.substringAfter(":")?.trim()
        val reply = lines.firstOrNull { it.startsWith("Reply:", true) }?.substringAfter(":")?.trim()
            ?: lines.filterNot { it.startsWith("Better:", true) }.joinToString(" ").ifBlank { raw.trim() }
        val b = better?.takeUnless { it.equals("OK", true) || it.equals("OK.", true) || it.isBlank() }
        return ChatMsg(false, reply, b)
    }
}

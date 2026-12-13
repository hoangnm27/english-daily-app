package com.hoangnm27.englishdaily.ai

/**
 * The part of the tutor that does not depend on which model answers: the history window and the refusal check. The
 * Android engine (ChatML, MediaPipe, Gemini Nano) and the iOS engine (Foundation Models) both use it; neither prompt
 * format lives here. [TutorText] has the text helpers (`englishOnly`, `sameSentence`), [WordDiff] the "why" line.
 */
object TutorCore {
    /** One turn of the conversation as the prompt builder needs it. */
    data class Turn(val fromUser: Boolean, val text: String)

    /**
     * The last [maxTurns] turns of [history], oldest first. Each text is cut at [maxChars] when given; with [preferRaw]
     * a turn's raw model output (when it has one) is used instead of the shown text. With [endWithLearner] any
     * trailing assistant turns are dropped, so the window always ends with the learner's message.
     */
    fun turns(
        history: List<ChatMsg>,
        maxTurns: Int,
        maxChars: Int? = null,
        preferRaw: Boolean = false,
        endWithLearner: Boolean = false,
    ): List<Turn> {
        var h = history
        if (endWithLearner) h = h.dropLastWhile { !it.fromUser }
        return h.takeLast(maxTurns).map { m ->
            val t = if (preferRaw) m.raw ?: m.text else m.text
            Turn(m.fromUser, if (maxChars != null) t.take(maxChars) else t)
        }
    }

    private val refusalEnglish = listOf(
        "sorry, i can", "i can't assist", "i cannot assist", "i can't help", "i cannot help", "i'm unable to", "i am unable to",
    )
    private val refusalVietnamese = listOf("xin lỗi", "không thể")

    /** True when a reply looks like a refusal or an apology instead of an answer (English and Vietnamese openers). */
    fun isRefusal(text: String): Boolean {
        val l = text.lowercase()
        return (refusalEnglish + refusalVietnamese).any { l.contains(it) }
    }
}

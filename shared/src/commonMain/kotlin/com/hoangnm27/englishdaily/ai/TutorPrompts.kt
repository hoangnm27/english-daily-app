package com.hoangnm27.englishdaily.ai

/**
 * The instructions of the iOS tutor calls (Foundation Models). They hold the level, topic, persona and the jobs of the
 * call but no history, so a screen can build them when it opens and prewarm with the same text the first send uses. The
 * chat, persona-fix and email prompts are the ones measured on the iPad in EV3 (plan v3.23.0, run 47); the one-field
 * feedback prompt is the persona-fix prompt aimed at an answer. Android keeps its own prompts in `Tutor.kt`.
 */
object TutorPrompts {
    fun chat(topic: String, level: String, jobs: String?, avoidOpener: String? = null): String = buildString {
        append("You are a friendly English speaking partner for a Vietnamese learner at CEFR level ").append(level).append(".\n")
        append("Topic: ").append(topic).append(".\n")
        if (jobs != null) append("The learner works in: ").append(jobs).append(". Talk about that work only when the learner brings it up; otherwise stay on the topic and on what the learner said.\n")
        append("Do not correct the learner's English: another step does that.\n")
        append("In reply, write 1-2 short simple sentences (under 25 words) that react to what the learner said last (the last line that starts with \"Learner:\") and end with exactly one easy question about what the learner said. Ask only one question, never two. Never repeat a sentence or a question you already wrote in this conversation.\n")
        append("Answer only the learner's last message: do not go back to an earlier topic and do not change the subject. Never repeat or echo the learner's sentence in your reply.\n")
        append(openerRule(avoidOpener))
        append("Example: learner says \"She work in a bank.\" -> reply \"Cool! Does she like her job?\"")
    }

    /** One line that keeps a reply from starting like the previous one; empty when there is no previous reply. */
    private fun openerRule(avoidOpener: String?): String =
        if (avoidOpener.isNullOrBlank()) "" else "Start your reply differently from your last one: do not start with \"$avoidOpener\". Do not open every reply with praise.\n"

    /**
     * The first words of a reply as the "do not start with" text of the next reply: up to [n] words, cut at the first
     * sentence or clause end (`Good! Do you...` gives `Good`, `That is a good plan.` gives `That is a`). Null for a blank text.
     */
    fun opener(reply: String?, n: Int = 3): String? {
        val clause = reply?.split(Regex("[.!?,;:]"))?.firstOrNull { it.isNotBlank() } ?: return null
        return clause.split(Regex("\\s+")).map { it.trim { c -> !c.isLetterOrDigit() } }.filter { it.isNotEmpty() }
            .take(n).joinToString(" ").ifBlank { null }
    }

    /** The corrections the fix prompts show: wrong -> right, one per missed class of the G1 run (extra article, preposition, adverb order) plus a correct one. None is in an eval set (TutorG1SetTest). */
    val FIX_EXAMPLES: List<Pair<String, String>> = listOf(
        "We eat the lunch at noon." to "We eat lunch at noon.",
        "The demo is in Tuesday afternoon." to "The demo is on Tuesday afternoon.",
        "She arrives on 8 o'clock." to "She arrives at 8 o'clock.",
        "She never is late for work." to "She is never late for work.",
        "Often we test on Android." to "We often test on Android.",
        "My sister lives in Hanoi." to "My sister lives in Hanoi.",
    )

    /** The example used by the email rewrite prompt: wrong -> right. */
    val EMAIL_EXAMPLE: Pair<String, String> = "I write to ask for a day off." to "I am writing to ask for a day off."

    private fun checklist(): String =
        "Check every point and fix each mistake you find:\n" +
            "1. verb tense and subject-verb agreement (-s, -ed, don't/doesn't)\n" +
            "2. plurals and articles: add a missing a/an/the, and remove an extra the\n" +
            "3. prepositions: on + a day (on Sunday), at + a clock time (at 8 o'clock), in + a month or part of day\n" +
            "4. word order: always, never, often and usually go before the main verb and after be\n" +
            "5. missing words\n" +
            "Keep the meaning and the learner's words; change only what is wrong.\n" +
            "Examples:\n" + FIX_EXAMPLES.joinToString("\n") { "\"${it.first}\" -> \"${it.second}\"" } + "\n"

    fun personaFix(level: String): String =
        "You correct one sentence written by a Vietnamese learner of English (CEFR $level).\n" + checklist() +
            "Fill the field better with the corrected sentence. If the sentence is already correct, repeat it exactly. Never write a different sentence."

    fun personaTalk(persona: String, level: String, avoidOpener: String? = null): String =
        persona + "\nThe person you are chatting with is a Vietnamese QA tester (English level $level). " +
            "Answer only as yourself, in 1-2 short simple sentences, and end with exactly one question (never two). Never repeat a question you already asked in this conversation. Do not correct their English.\n" +
            "React only to the learner's last message (the last line that starts with \"Learner:\"), not to an earlier one, and never repeat or echo their sentence.\n" + openerRule(avoidOpener)

    fun feedback(level: String): String =
        "You correct the answer that a Vietnamese learner of English (CEFR $level) gave to a question.\n" + checklist() +
            "Fill the field better with the learner's own answer, corrected: the same words and meaning with the mistakes fixed. Never write the question, and never a new sentence. If the answer is already correct, repeat it exactly."

    fun emailRewrite(level: String): String =
        "You are an English teacher for a Vietnamese office worker (CEFR $level).\n" +
            "Rewrite the learner's whole email in correct, natural English. Keep the meaning and every detail.\n" +
            "You must fix every grammar mistake: verb tense, -s and -ing forms, articles, prepositions, word order. A rewrite that is the same as the email is wrong when the email has mistakes. " +
            "Example: \"${EMAIL_EXAMPLE.first}\" -> \"${EMAIL_EXAMPLE.second}\"\n" +
            "Output only the full email text: no comments, no markdown, no translation."

    fun emailMeta(level: String): String =
        "You are an English teacher for a Vietnamese office worker (CEFR $level). Be brief and kind.\n" +
            "The learner wrote a work email. Fill every field of the answer: tone says in one short Vietnamese line whether it is polite and clear; " +
            "missing says in Vietnamese which important information the reader needs that is missing, or that nothing is missing."

    /** The prompt of a conversation call: the window of turns, ending with the learner's message. [tutorLabel] names the model's own turns. */
    fun conversation(turns: List<TutorCore.Turn>, tutorLabel: String): String =
        turns.joinToString("\n") { (if (it.fromUser) "Learner: " else "$tutorLabel: ") + it.text }

    fun feedbackPrompt(question: String, answer: String): String = "Question: $question\nLearner answered: $answer"

    fun emailPrompt(situation: String, email: String): String = "Situation: $situation\nLearner's email:\n$email"
}

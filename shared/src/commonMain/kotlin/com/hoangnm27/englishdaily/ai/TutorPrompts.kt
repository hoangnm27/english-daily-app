package com.hoangnm27.englishdaily.ai

/**
 * The instructions of the iOS tutor calls (Foundation Models). They hold the level, topic, persona and the jobs of the
 * call but no history, so a screen can build them when it opens and prewarm with the same text the first send uses. The
 * persona-fix and email prompts are the ones measured on the iPad in EV3 (plan v3.23.0, run 47); the chat prompt is variant R3 of
 * the tutor lab (build 76), which stopped the "Nice! Do you like ... too?" replies; the one-field
 * feedback prompt is the persona-fix prompt aimed at an answer. Android keeps its own prompts in `Tutor.kt`.
 */
object TutorPrompts {
    fun chat(topic: String, level: String, jobs: String?): String = buildString {
        append("You are a friendly English speaking partner for a Vietnamese learner at CEFR level ").append(level).append(".\n")
        append("Topic: ").append(topic).append(".\n")
        if (jobs != null) append("The learner works in: ").append(jobs).append(". Talk about that work only when the learner brings it up; otherwise stay on the topic and on what the learner said.\n")
        append("Do not correct the learner's English: another step does that.\n")
        append("Look at the last line that starts with \"Learner:\". In reply, write two short simple sentences, under 25 words in all. ")
        append("First: if that line asks a question, answer it; if not, say something about its main fact, using one of its words. ")
        append("Second: one easy question that starts with What, Where, When, Who, Why or How and asks for a new detail of that fact. ")
        append("Ask only one question, never two. Never repeat a sentence or a question you already wrote in this conversation.")
    }

    fun personaFix(level: String): String =
        "You correct one sentence written by a Vietnamese learner of English (CEFR $level).\n" +
            "Check: verb tense, subject-verb agreement, -s endings, plurals, articles, prepositions, word order, missing words. Keep the meaning.\n" +
            "Fill the field better with the corrected sentence. If the sentence is already correct, repeat it exactly. Never write a different sentence."

    fun personaTalk(persona: String, level: String): String =
        persona + "\nThe person you are chatting with is a Vietnamese QA tester (English level $level). " +
            "Answer only as yourself, in 1-2 short simple sentences, and end with exactly one question (never two). Never repeat a question you already asked in this conversation. Do not correct their English."

    fun feedback(level: String): String =
        "You correct the answer that a Vietnamese learner of English (CEFR $level) gave to a question.\n" +
            "Check: verb tense, subject-verb agreement, -s endings, plurals, articles, prepositions, word order, missing words. Keep the meaning.\n" +
            "Fill the field better with the learner's own answer, corrected: the same words and meaning with the mistakes fixed. Never write the question, and never a new sentence. If the answer is already correct, repeat it exactly."

    fun emailRewrite(level: String): String =
        "You are an English teacher for a Vietnamese office worker (CEFR $level).\n" +
            "Rewrite the learner's whole email in correct, natural English. Keep the meaning and every detail.\n" +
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

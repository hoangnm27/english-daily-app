package com.hoangnm27.englishdaily.ios.bridge

import com.hoangnm27.englishdaily.ai.GrammarRules
import com.hoangnm27.englishdaily.ai.TutorPrompts
import com.hoangnm27.englishdaily.ai.WordDiff

/**
 * What the Swift "Tutor lab" of the AI check screen (`AiCheck/TutorLabProbe.swift`) needs from the shared code: the exact
 * prompt texts the tutor ships and the rule layer. The `shared` module is not exported from the framework, so Swift reaches
 * it through this object. Nothing here is called by the app itself.
 */
object TutorLab {
    /** The instructions of the fix call (`persona_fix`) of the shipped tutor. */
    fun fixInstructions(level: String): String = TutorPrompts.personaFix(level)

    /** The instructions of the topic-chat reply call of the shipped tutor. */
    fun chatInstructions(topic: String, level: String, jobs: String?): String = TutorPrompts.chat(topic, level, jobs)

    /** [GrammarRules.fix]: the corrected sentence, or null when no rule fires. */
    fun rulesFix(sentence: String): String? = GrammarRules.fix(sentence)

    /** [WordDiff.plausibleCorrection]: whether the engine would keep [better] as a correction of [answer]. */
    fun plausible(answer: String, better: String): Boolean = WordDiff.plausibleCorrection(answer, better)
}

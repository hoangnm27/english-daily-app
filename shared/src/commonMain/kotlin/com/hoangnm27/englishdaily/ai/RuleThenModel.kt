package com.hoangnm27.englishdaily.ai

/**
 * The rule layer in front of the fix call: the model reads the sentence a [GrammarRules] rule already corrected, so a second
 * mistake in the same sentence is still found, and a rule's correction is never lost when the model fails or undoes it.
 */
object RuleThenModel {
    /** What the model is asked to correct: the rule's sentence, or the learner's own when no rule fires. */
    fun input(learner: String): String = GrammarRules.fix(learner) ?: learner

    /**
     * The final correction from the model's answer to [input]. When no rule fired it is that answer as it is (null when the call
     * failed). When a rule fired, the model's answer counts only if it is usable, a plausible correction of the rule's sentence
     * and not the learner's sentence again; otherwise the rule's sentence stands.
     */
    fun merge(learner: String, modelBetter: String?): String? {
        val ruled = GrammarRules.fix(learner) ?: return modelBetter
        val better = modelBetter?.takeIf { it.isNotBlank() && !TutorText.hasVietnameseLetters(it) && !TutorCore.isRefusal(it) }
            ?.let { TutorText.englishOnly(it) }?.takeIf { it.isNotBlank() } ?: return ruled
        return if (WordDiff.plausibleCorrection(ruled, better) && !TutorText.sameSentence(better, learner)) better else ruled
    }
}

package com.hoangnm27.englishdaily.pron

/** One word of a scored sentence. phones is empty when the word is not in the dictionary. */
data class WordResult(val word: String, val phones: List<Gop.PhoneScore>, val verdicts: List<PhoneVerdict>, val known: Boolean)

data class SentenceResult(val words: List<WordResult>, val score: Int, val seconds: Float) {
    val tooShort get() = seconds < 0.4f
    /** Bad phones first, then weak ones, each phone kind once. */
    val problems: List<Pair<Gop.PhoneScore, PhoneVerdict>>
        get() = words.flatMap { w -> w.phones.zip(w.verdicts) }
            .filter { it.second == PhoneVerdict.BAD || it.second == PhoneVerdict.WEAK }
            .sortedWith(compareBy({ it.second != PhoneVerdict.BAD }, { it.first.gop }))
            .distinctBy { it.first.phone }
}

/**
 * The scoring maths of the phoneme model, with no model or platform code: frame log-probabilities (from the engine's
 * session) in, a [SentenceResult] out. The engine of each platform owns the session, [classes] and [lexicon].
 */
class PhonemeScorer(private val classes: Gop.Classes, private val lexicon: Lexicon) {
    fun score(lp: Array<FloatArray>, text: String, seconds: Float): SentenceResult {
        val words = Lexicon.words(text)
        val known = words.map { w -> w to lexicon.lookup(w) }
        if (lp.isEmpty() || known.none { it.second.isNotEmpty() }) {
            return SentenceResult(words.map { WordResult(it, emptyList(), emptyList(), lexicon.contains(it)) }, 0, seconds)
        }
        // Pick, word by word, the dictionary pronunciation that best fits the audio ("the" as DH AH or DH IY).
        val chosen = known.map { it.second.firstOrNull().orEmpty() }.toMutableList()
        known.forEachIndexed { i, (_, variants) ->
            if (variants.size > 1) {
                chosen[i] = variants.maxBy { v ->
                    val seq = chosen.toMutableList().also { it[i] = v }.flatten().mapNotNull { classes.index[it] }.toIntArray()
                    Gop.pathScore(lp, seq, classes.blank)
                }
            }
        }
        val scored = Gop.score(lp, classes, words.zip(chosen))
        val verdicts = Judge.verdicts(scored)
        val byWord = words.indices.map { wi ->
            val idx = scored.indices.filter { scored[it].wordIndex == wi }
            WordResult(words[wi], idx.map { scored[it] }, idx.map { verdicts[it] }, chosen[wi].isNotEmpty())
        }
        return SentenceResult(byWord, Judge.wordScore(byWord.filter { it.known }.map { it.verdicts }), seconds)
    }

    /**
     * Minimal pair: did the learner say [target] or [other] ("think" or "sink")? Compares the best alignment score of
     * both phone sequences on the same audio. Returns the margin per frame: positive means closer to [target], or null
     * when there is no audio.
     */
    fun pairMargin(lp: Array<FloatArray>, target: String, other: String): Float? {
        if (lp.isEmpty()) return null
        fun ids(w: String) = lexicon.lookup(w).firstOrNull().orEmpty().mapNotNull { classes.index[it] }.toIntArray()
        val a = Gop.pathScore(lp, ids(target), classes.blank)
        val b = Gop.pathScore(lp, ids(other), classes.blank)
        return (a - b) / lp.size
    }
}

package com.hoangnm27.englishdaily.pron

import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.max

/**
 * Phoneme scoring with a CTC phoneme model: forced alignment of the expected phones, then a
 * Goodness of Pronunciation (GOP) value per phone.
 *
 * GOP here is the mean, over the frames aligned to a phone, of log P(expected phone) minus the log
 * probability of the best phone in that frame. 0 means the model heard exactly that phone; large
 * negative values mean it heard something else.
 *
 * The model's vocabulary has stress and error variants of each phone (AA0, AA1, AA*, ...). They are
 * merged into one class per base phone by summing probabilities, so stress does not count as an error.
 *
 * Measured on 2026-12-08 with the Speech Accent Archive paragraph (natives against Vietnamese speakers)
 * to choose [Judge] thresholds; see docs/adr/0006-phoneme-scoring.md.
 */
object Gop {

    /** Base phone class of a vocabulary token: "AA1" -> "AA", "AE*" -> "AE", "[PAD]" stays. */
    fun baseOf(token: String): String = when {
        token.startsWith("[") -> token
        token.startsWith("<") -> token.trimEnd('0', '1', '2')
        else -> token.trimEnd('0', '1', '2', '*')
    }

    /** Groups vocabulary ids by base phone. The blank is "[PAD]"; " " (word gap) is folded into it. */
    class Classes(vocab: Map<String, Int>) {
        val names: List<String>
        val members: List<IntArray>
        val index: Map<String, Int>
        val blank: Int

        init {
            val groups = LinkedHashMap<String, MutableList<Int>>()
            for ((tok, id) in vocab) {
                val b = if (tok == " ") "[PAD]" else baseOf(tok)
                groups.getOrPut(b) { mutableListOf() } += id
            }
            names = groups.keys.toList()
            members = groups.values.map { it.toIntArray() }
            index = names.withIndex().associate { it.value to it.index }
            blank = index.getValue("[PAD]")
        }
    }

    /** Frame log-probabilities per class from raw logits [T][V]: log-softmax, then log-sum-exp per class. */
    fun classLogProbs(logits: Array<FloatArray>, classes: Classes): Array<FloatArray> = Array(logits.size) { t ->
        val row = logits[t]
        var m = Float.NEGATIVE_INFINITY
        for (v in row) if (v > m) m = v
        var sum = 0.0
        for (v in row) sum += exp((v - m).toDouble())
        val logZ = m + ln(sum)
        FloatArray(classes.names.size) { c ->
            var cm = Float.NEGATIVE_INFINITY
            for (id in classes.members[c]) if (row[id] > cm) cm = row[id]
            var s = 0.0
            for (id in classes.members[c]) s += exp((row[id] - cm).toDouble())
            (cm + ln(s) - logZ).toFloat()
        }
    }

    private const val NEG = -1e9f

    private fun states(ids: IntArray, blank: Int): IntArray {
        val s = IntArray(ids.size * 2 + 1) { blank }
        for (i in ids.indices) s[2 * i + 1] = ids[i]
        return s
    }

    /**
     * CTC Viterbi alignment. Returns, for each expected phone, the frames assigned to it (possibly
     * empty when the audio is shorter than the phone sequence).
     */
    fun align(lp: Array<FloatArray>, ids: IntArray, blank: Int): List<IntArray> {
        val s = states(ids, blank)
        val n = s.size
        val t = lp.size
        if (t == 0 || ids.isEmpty()) return List(ids.size) { IntArray(0) }
        val back = Array(t) { IntArray(n) }
        var dp = FloatArray(n) { NEG }
        dp[0] = lp[0][s[0]]
        if (n > 1) dp[1] = lp[0][s[1]]
        for (f in 1 until t) {
            val nd = FloatArray(n) { NEG }
            for (k in 0 until n) {
                var best = dp[k]; var from = k
                if (k > 0 && dp[k - 1] > best) { best = dp[k - 1]; from = k - 1 }
                if (k > 1 && s[k] != blank && s[k] != s[k - 2] && dp[k - 2] > best) { best = dp[k - 2]; from = k - 2 }
                if (best > NEG / 2) nd[k] = best + lp[f][s[k]]
                back[f][k] = from
            }
            dp = nd
        }
        var k = if (n > 1 && dp[n - 2] > dp[n - 1]) n - 2 else n - 1
        val path = IntArray(t)
        for (f in t - 1 downTo 0) { path[f] = k; if (f > 0) k = back[f][k] }
        val frames = List(ids.size) { mutableListOf<Int>() }
        for (f in 0 until t) if (path[f] % 2 == 1) frames[path[f] / 2] += f
        return frames.map { it.toIntArray() }
    }

    /** Best total log-probability of one phone sequence (used to compare minimal pairs). */
    fun pathScore(lp: Array<FloatArray>, ids: IntArray, blank: Int): Float {
        val s = states(ids, blank)
        val n = s.size
        if (lp.isEmpty()) return NEG
        var dp = FloatArray(n) { NEG }
        dp[0] = lp[0][s[0]]
        if (n > 1) dp[1] = lp[0][s[1]]
        for (f in 1 until lp.size) {
            val nd = FloatArray(n) { NEG }
            for (k in 0 until n) {
                var best = dp[k]
                if (k > 0) best = max(best, dp[k - 1])
                if (k > 1 && s[k] != blank && s[k] != s[k - 2]) best = max(best, dp[k - 2])
                if (best > NEG / 2) nd[k] = best + lp[f][s[k]]
            }
            dp = nd
        }
        return if (n > 1) max(dp[n - 1], dp[n - 2]) else dp[n - 1]
    }

    /** One expected phone with its GOP and the most likely other phone in its frames. */
    data class PhoneScore(val word: String, val wordIndex: Int, val phone: String, val gop: Float, val heardInstead: String?)

    fun score(lp: Array<FloatArray>, classes: Classes, words: List<Pair<String, List<String>>>): List<PhoneScore> {
        val flat = words.flatMapIndexed { wi, (w, ph) -> ph.map { Triple(w, wi, it) } }
            .filter { classes.index.containsKey(it.third) }
        val ids = flat.map { classes.index.getValue(it.third) }.toIntArray()
        val frames = align(lp, ids, classes.blank)
        return flat.mapIndexed { i, (w, wi, p) ->
            val fr = frames[i]
            if (fr.isEmpty()) return@mapIndexed PhoneScore(w, wi, p, -30f, null)
            var g = 0f
            val avg = FloatArray(classes.names.size)
            for (f in fr) {
                val row = lp[f]
                var mx = Float.NEGATIVE_INFINITY
                for (v in row) if (v > mx) mx = v
                g += row[ids[i]] - mx
                for (c in row.indices) avg[c] += row[c]
            }
            avg[classes.blank] = Float.NEGATIVE_INFINITY
            avg[ids[i]] = Float.NEGATIVE_INFINITY
            var bc = 0
            for (c in avg.indices) if (avg[c] > avg[bc]) bc = c
            PhoneScore(w, wi, p, g / fr.size, classes.names[bc].takeIf { it != "[PAD]" })
        }
    }
}

/** Verdict for one phone, from GOP plus rules that keep native connected speech from being flagged. */
enum class PhoneVerdict { GOOD, WEAK, BAD, SKIPPED }

object Judge {
    /** Thresholds chosen on real recordings (2026-12-08): natives about 1% flagged, Vietnamese speakers 4-9%. */
    const val CONSONANT_BAD = -6f
    const val CONSONANT_WEAK = -4f
    const val VOWEL_BAD = -7f

    val VOWELS = setOf("AA", "AE", "AH", "AO", "AW", "AY", "EH", "ER", "EY", "IH", "IY", "OW", "OY", "UH", "UW")

    /** Function words are usually reduced in natural speech ("and" -> "n"), so they are not graded. */
    val FUNCTION_WORDS = setOf(
        "a", "an", "the", "of", "and", "to", "for", "her", "him", "his", "from", "with", "at", "into", "in", "on",
        "we", "will", "she", "he", "can", "be", "is", "are", "was", "were", "you", "your", "it", "its", "as", "or",
        "but", "do", "does", "has", "have", "had", "that", "them", "they", "our", "us", "me", "my", "by", "so",
    )

    /**
     * Phones the model hears badly even from native speakers (measured 2026-12-08: /OY/ in "toy" was
     * flagged for 2 of 4 natives). They are shown as near misses at most, never as errors.
     */
    val UNRELIABLE = setOf("OY")

    fun verdicts(scores: List<Gop.PhoneScore>): List<PhoneVerdict> = scores.mapIndexed { i, s ->
        val prev = scores.getOrNull(i - 1)
        val next = scores.getOrNull(i + 1)
        when {
            s.word in FUNCTION_WORDS -> PhoneVerdict.SKIPPED
            // "six spoons": the same consonant at the end of a word and the start of the next is said once.
            next != null && next.wordIndex != s.wordIndex && next.phone == s.phone && s.phone !in VOWELS -> PhoneVerdict.SKIPPED
            s.phone in UNRELIABLE -> if (s.gop < VOWEL_BAD) PhoneVerdict.WEAK else PhoneVerdict.GOOD
            // British and many other accents drop R after a vowel ("car", "for"): never a mistake.
            s.phone == "R" && prev != null && prev.wordIndex == s.wordIndex && prev.phone in VOWELS -> PhoneVerdict.SKIPPED
            s.phone in VOWELS -> if (s.gop < VOWEL_BAD) PhoneVerdict.BAD else PhoneVerdict.GOOD
            s.gop < CONSONANT_BAD -> PhoneVerdict.BAD
            s.gop < CONSONANT_WEAK -> PhoneVerdict.WEAK
            else -> PhoneVerdict.GOOD
        }
    }

    /**
     * 0-100 by word, which matches how a listener hears it: a word with a wrong sound counts 0, a word
     * with only near-misses counts half, a clean word counts 1. Function words are left out.
     */
    fun wordScore(words: List<List<PhoneVerdict>>): Int {
        val graded = words.filter { v -> v.any { it != PhoneVerdict.SKIPPED } }
        if (graded.isEmpty()) return 0
        val pts = graded.sumOf { v ->
            when {
                v.any { it == PhoneVerdict.BAD } -> 0
                v.any { it == PhoneVerdict.WEAK } -> 1
                else -> 2
            }.toInt()
        }
        return pts * 100 / (graded.size * 2)
    }

    /** 0-100: share of graded phones that are fine, a weak phone counting half. */
    fun overall(v: List<PhoneVerdict>): Int {
        val graded = v.filter { it != PhoneVerdict.SKIPPED }
        if (graded.isEmpty()) return 0
        val pts = graded.sumOf { when (it) { PhoneVerdict.GOOD -> 2; PhoneVerdict.WEAK -> 1; else -> 0 }.toInt() }
        return pts * 100 / (graded.size * 2)
    }
}

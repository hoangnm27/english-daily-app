package com.hoangnm27.englishdaily.pron

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The scoring maths on a tiny made-up vocabulary: no model, no assets. */
class PhonemeScorerTest {
    private val vocab = mapOf("[PAD]" to 0, "HH" to 1, "AH0" to 2, "L" to 3, "OW1" to 4, "S" to 5, "IH1" to 6, "N" to 7, "TH" to 8, "K" to 9)
    private val classes = Gop.Classes(vocab)
    private val lexicon = Lexicon.parse(
        sequenceOf("hello  HH AH0 L OW1", "think  TH IH1 N K", "sink  S IH1 N K"),
    )
    private val scorer = PhonemeScorer(classes, lexicon)

    /** Frames that say each phone in turn for [perPhone] frames with probability ~[p]. */
    private fun frames(phones: List<String>, perPhone: Int = 4, p: Float = 0.9f): Array<FloatArray> {
        val n = classes.names.size
        val out = ArrayList<FloatArray>()
        for (ph in phones) repeat(perPhone) {
            val row = FloatArray(n) { kotlin.math.ln((1f - p) / (n - 1)) }
            row[classes.index.getValue(ph)] = kotlin.math.ln(p)
            out += row
        }
        return out.toTypedArray()
    }

    @Test fun noAudioGivesAZeroScoreAndMarksKnownWords() {
        val r = scorer.score(emptyArray(), "hello zzzz", 1.5f)
        assertEquals(0, r.score)
        assertEquals(listOf("hello", "zzzz"), r.words.map { it.word })
        assertEquals(listOf(true, false), r.words.map { it.known })
        assertTrue(r.words.all { it.phones.isEmpty() })
        assertEquals(1.5f, r.seconds)
    }

    @Test fun aWordMissingFromTheDictionaryIsUnknownAndHasNoPhones() {
        val r = scorer.score(frames(listOf("HH", "AH", "L", "OW")), "zzzz", 1f)
        assertEquals(0, r.score)
        assertFalse(r.words.single().known)
    }

    @Test fun aCleanSayingScoresHighAndEveryPhoneIsScored() {
        val r = scorer.score(frames(listOf("HH", "AH", "L", "OW")), "hello", 1f)
        val w = r.words.single()
        assertTrue(w.known)
        assertEquals(listOf("HH", "AH", "L", "OW"), w.phones.map { it.phone })
        assertTrue(r.score >= 80, "score ${r.score}")
    }

    @Test fun tooShortIsUnder04Seconds() {
        assertTrue(scorer.score(emptyArray(), "hello", 0.3f).tooShort)
        assertFalse(scorer.score(emptyArray(), "hello", 0.4f).tooShort)
    }

    @Test fun pairMarginIsPositiveTowardTheWordSaid() {
        val said = frames(listOf("TH", "IH", "N", "K"))
        assertTrue(scorer.pairMargin(said, "think", "sink")!! > 0f)
        val other = frames(listOf("S", "IH", "N", "K"))
        assertTrue(scorer.pairMargin(other, "think", "sink")!! < 0f)
    }

    @Test fun pairMarginWithoutAudioIsNull() {
        assertNull(scorer.pairMargin(emptyArray(), "think", "sink"))
    }
}

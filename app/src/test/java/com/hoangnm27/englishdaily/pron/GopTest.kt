package com.hoangnm27.englishdaily.pron

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.float
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Checks the Kotlin scorer against the Python reference (gop2.py) on real Speech Accent Archive
 * recordings: the same model logits (stored as int16, scale 1/256) must give the same GOP per phone.
 */
class GopTest {
    private val classes by lazy {
        val text = File("src/main/assets/pron/phoneme-vocab.json").readText()
        Gop.Classes(Json.parseToJsonElement(text).jsonObject.mapValues { it.value.jsonPrimitive.int })
    }
    private val lexicon by lazy { File("src/main/assets/pron/cmudict.txt").bufferedReader().use { Lexicon.parse(it.lineSequence()) } }
    private val expected by lazy { Json.parseToJsonElement(res("expected.json").readText()).jsonObject }

    private fun res(name: String) = File(javaClass.classLoader!!.getResource("pron/$name")!!.toURI())

    private fun logits(name: String): Array<FloatArray> {
        val b = ByteBuffer.wrap(res("$name.logits").readBytes()).order(ByteOrder.LITTLE_ENDIAN)
        val t = b.int; val v = b.int
        return Array(t) { FloatArray(v) { b.short / 256f } }
    }

    private fun scores(name: String): List<Gop.PhoneScore> {
        val text = expected["text"]!!.jsonPrimitive.content
        val words = Lexicon.words(text).map { it to lexicon.lookup(it).first() }
        return Gop.score(Gop.classLogProbs(logits(name), classes), classes, words)
    }

    @Test fun blankIsPadAndStressVariantsMerge() {
        assertEquals("[PAD]", classes.names[classes.blank])
        assertTrue("AA" in classes.index && "AA1" !in classes.index && "AE*" !in classes.index)
    }

    @Test fun matchesPythonReferenceOnRealSpeech() {
        for (name in listOf("vietnamese3", "english1")) {
            val want = expected[name]!!.jsonArray
            val got = scores(name)
            assertEquals(want.size, got.size)
            got.forEachIndexed { i, s ->
                val w = want[i].jsonArray
                assertEquals(w[1].jsonPrimitive.content, s.phone)
                assertEquals("$name phone $i ${s.word}/${s.phone}", w[2].jsonPrimitive.float, s.gop, 0.02f)
            }
        }
    }

    @Test fun judgeFlagsTheLearnerMoreThanTheNative() {
        val native = Judge.verdicts(scores("english1"))
        val learner = Judge.verdicts(scores("vietnamese3"))
        val nBad = native.count { it == PhoneVerdict.BAD }
        val lBad = learner.count { it == PhoneVerdict.BAD }
        assertTrue("native flagged $nBad", nBad <= 4)
        assertTrue("learner flagged $lBad vs native $nBad", lBad >= nBad + 5)
        assertTrue(Judge.overall(native) > Judge.overall(learner))
    }

    @Test fun functionWordsAndPostVocalicRAreNeverGraded() {
        val s = listOf(
            Gop.PhoneScore("the", 0, "DH", -20f, "D"),
            Gop.PhoneScore("car", 1, "K", -1f, null),
            Gop.PhoneScore("car", 1, "AA", -1f, null),
            Gop.PhoneScore("car", 1, "R", -20f, null),
            Gop.PhoneScore("red", 2, "R", -20f, "L"),
        )
        assertEquals(
            listOf(PhoneVerdict.SKIPPED, PhoneVerdict.GOOD, PhoneVerdict.GOOD, PhoneVerdict.SKIPPED, PhoneVerdict.BAD),
            Judge.verdicts(s),
        )
    }

    @Test fun sharedConsonantAcrossWordsAndUnreliablePhonesAreLenient() {
        val s = listOf(
            Gop.PhoneScore("six", 0, "K", -1f, null),
            Gop.PhoneScore("six", 0, "S", -12f, "K"),
            Gop.PhoneScore("spoons", 1, "S", -1f, null),
            Gop.PhoneScore("toy", 2, "T", -1f, null),
            Gop.PhoneScore("toy", 2, "OY", -12f, "UW"),
        )
        assertEquals(
            listOf(PhoneVerdict.GOOD, PhoneVerdict.SKIPPED, PhoneVerdict.GOOD, PhoneVerdict.GOOD, PhoneVerdict.WEAK),
            Judge.verdicts(s),
        )
    }

    @Test fun alignmentFollowsTheEmissions() {
        // Three classes: blank 0, A 1, B 2. Frames say: blank, A, A, blank, B, B.
        val hot = intArrayOf(0, 1, 1, 0, 2, 2)
        val lp = Array(hot.size) { t -> FloatArray(3) { c -> if (c == hot[t]) -0.05f else -4f } }
        val frames = Gop.align(lp, intArrayOf(1, 2), blank = 0)
        assertEquals(listOf(1, 2), frames[0].toList())
        assertEquals(listOf(4, 5), frames[1].toList())
        assertTrue(Gop.pathScore(lp, intArrayOf(1, 2), 0) > Gop.pathScore(lp, intArrayOf(2, 1), 0))
    }

    @Test fun repeatedPhoneNeedsABlankBetween() {
        // "A A" must pass through a blank; frames A, blank, A fit, frames A, A force a merge penalty.
        val hot = intArrayOf(1, 0, 1)
        val lp = Array(hot.size) { t -> FloatArray(2) { c -> if (c == hot[t]) -0.05f else -4f } }
        val frames = Gop.align(lp, intArrayOf(1, 1), blank = 0)
        assertEquals(listOf(0), frames[0].toList())
        assertEquals(listOf(2), frames[1].toList())
    }
}

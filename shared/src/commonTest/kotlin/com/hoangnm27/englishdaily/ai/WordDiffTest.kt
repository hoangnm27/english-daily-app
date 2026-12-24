package com.hoangnm27.englishdaily.ai

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class WordDiffTest {
    private val hintEd = "Thêm -ed: thường là động từ ở thì quá khứ đơn."
    private val hintS = "Thêm hoặc bỏ -s/-es: động từ sau he/she/it, hoặc danh từ số nhiều."
    private val hintAAn = "Dùng an trước âm nguyên âm, a trước âm phụ âm."
    private val hintPrep = "Giới từ thường đi theo cụm cố định: học cả cụm, đừng dịch từng từ."
    private val hintOrder = "Trật tự từ: thường là chủ ngữ + động từ + tân ngữ, rồi mới đến trạng từ."
    private val hintMissing = "Thiếu mạo từ (a, an, the) trước danh từ."
    private val hintExtra = "Thừa mạo từ ở đây."

    private fun changes(learner: String, better: String): WordDiffResult.Changes =
        assertIs(WordDiff.analyze(learner, better))

    private fun assertIs(r: WordDiffResult): WordDiffResult.Changes =
        r as? WordDiffResult.Changes ?: throw AssertionError("expected Changes, got $r")

    private fun check(learner: String, better: String, line: String, vararg hints: String) {
        val c = changes(learner, better)
        assertEquals(line, c.line)
        assertEquals(hints.toList(), c.hints)
    }

    // ---- the seven EV3 items (iPad run 47, `diff(learner->expected)` lines of ai-check3-ipad.log) ----

    @Test fun ev3PastTense() = check("Last weekend we visit my grandmother.", "Last weekend we visited my grandmother.", "Sửa: visit -> visited", hintEd)

    @Test fun ev3SubjectVerb() = check("My brother play football every Sunday.", "My brother plays football every Sunday.", "Sửa: play -> plays", hintS)

    @Test fun ev3Article() = check("I need a umbrella because it is raining.", "I need an umbrella because it is raining.", "Sửa: a -> an", hintAAn)

    @Test fun ev3Preposition() = check("She is good in math.", "She is good at math.", "Sửa: in -> at", hintPrep)

    @Test fun ev3WordOrder() = check("I like very much music.", "I like music very much.", "Sửa: đổi thứ tự từ -> I like music very much", hintOrder)

    @Test fun ev3CorrectSentencesAreSame() {
        assertEquals(WordDiffResult.Same, WordDiff.analyze("I usually take the bus to work.", "I usually take the bus to work."))
        assertEquals(WordDiffResult.Same, WordDiff.analyze("My sister works in a hospital.", "My sister works in a hospital."))
    }

    // ---- other lines from the plan ----

    @Test fun personaFix() = check("The developer fix the login bug yesterday.", "The developer fixed the login bug yesterday.", "Sửa: fix -> fixed", hintEd)

    @Test fun twoSegmentsOneHint() = check(
        "I am agree with the plan because it save time.", "I agree with the plan because it saves time.",
        "Sửa: bỏ am; save -> saves", hintS,
    )

    @Test fun irregularVerbGetsALineAndNoHint() = check("Yesterday I go to school.", "Yesterday I went to school.", "Sửa: go -> went")

    @Test fun insertOfAnArticle() = check("I have umbrella.", "I have an umbrella.", "Sửa: thêm an", hintMissing)

    @Test fun deleteOfAnArticle() = check("She is the happy.", "She is happy.", "Sửa: bỏ the", hintExtra)

    @Test fun fourOrMoreGapsIsARewrite() {
        assertEquals(
            WordDiffResult.Rewrite,
            WordDiff.analyze("I like cat and dog and bird and fish.", "I love cats and dogs and birds and fishes."),
        )
    }

    @Test fun threeGapsIsStillALineAndAHintIsNeverRepeated() {
        val c = changes("I like big cat and dog and bird.", "I love big cats and dogs and bird.")
        assertEquals("Sửa: like -> love; cat -> cats; dog -> dogs", c.line)
        assertEquals(listOf(hintS), c.hints)
    }

    @Test fun caseAndPunctuationOnlyIsSame() {
        assertEquals(WordDiffResult.Same, WordDiff.analyze("i like music!", "I like Music."))
        assertEquals(WordDiffResult.Same, WordDiff.analyze("  Hello,   world ", "hello world"))
    }

    @Test fun emptyAndIdenticalInput() {
        assertEquals(WordDiffResult.Same, WordDiff.analyze("", ""))
        assertEquals(WordDiffResult.Same, WordDiff.analyze("  ... ", ""))
        assertEquals(WordDiffResult.Same, WordDiff.analyze("Same words here", "Same words here"))
        assertEquals(WordDiffResult.Rewrite, WordDiff.analyze("", "Hello there"))
        assertEquals(WordDiffResult.Rewrite, WordDiff.analyze("Hello there", ""))
    }

    // ---- the seven hint sentences, each with its exact text ----

    @Test fun eachHintSentenceHasItsExactText() {
        assertEquals(hintOrder, WordDiff.HINT_ORDER)
        assertEquals(hintMissing, WordDiff.HINT_ARTICLE_MISSING)
        assertEquals(hintExtra, WordDiff.HINT_ARTICLE_EXTRA)
        assertEquals(hintAAn, WordDiff.HINT_A_AN)
        assertEquals(hintPrep, WordDiff.HINT_PREPOSITION)
        assertEquals(hintS, WordDiff.HINT_S)
        assertEquals(hintEd, WordDiff.HINT_ED)
    }

    @Test fun anToABothWays() {
        check("I need an book.", "I need a book.", "Sửa: an -> a", hintAAn)
    }

    @Test fun finalYBecomesIes() {
        check("I have two baby.", "I have two babies.", "Sửa: baby -> babies", hintS)
        check("He studyed hard.", "He studied hard.", "Sửa: studyed -> studied")
        check("They cry loudly.", "They cried loudly.", "Sửa: cry -> cried", hintEd)
    }

    @Test fun finalEGetsJustD() = check("We love it yesterday.", "We loved it yesterday.", "Sửa: love -> loved", hintEd)

    // ---- near misses: no hint where the sentence would be false ----

    @Test fun aOneWordInsertThatIsNotAnArticleHasNoHint() = check("I like music.", "I really like music.", "Sửa: thêm really")

    @Test fun aSwapWhereOnlyOneWordIsAPrepositionHasNoHint() = check("I live in Hanoi.", "I live near Hanoi.", "Sửa: in -> near")

    @Test fun aSwapOfTwoArticlesThatIsNotAAnHasNoHint() = check("I need a book.", "I need the book.", "Sửa: a -> the")

    @Test fun busToBusesIsThePluralHintNotTheEdHint() = check("I take the bus.", "I take the buses.", "Sửa: bus -> buses", hintS)

    @Test fun visitToVisitsIsSNotEd() = check("She visit us.", "She visits us.", "Sửa: visit -> visits", hintS)

    @Test fun aChangeOfSeveralWordsInARunGetsNoHint() = check("We play game.", "We played.", "Sửa: play game -> played")

    // ---- caps and order ----

    @Test fun atMostTwoHintsInSegmentOrder() {
        val c = changes("He visit it with a umbrella in Hanoi.", "He visited it with an umbrella at Hanoi.")
        assertEquals("Sửa: visit -> visited; a -> an; in -> at", c.line)
        assertEquals(listOf(hintEd, hintAAn), c.hints)
    }

    @Test fun reorderIgnoresCaseAndKeepsTheBetterTokensAsWritten() {
        check("Music like I.", "I like Music.", "Sửa: đổi thứ tự từ -> I like Music", hintOrder)
    }

    // ---- tokens and the walk ----

    @Test fun tokensStripEdgePunctuationButKeepAnInnerApostrophe() {
        assertEquals(listOf("Hello", "don't", "go", "3pm"), WordDiff.tokens("\"Hello,\" don't (go)... 3pm!"))
        assertEquals(emptyList(), WordDiff.tokens(" ... ?! "))
    }

    @Test fun onATieDeletedWordsComeBeforeInsertedOnes() = check("x y", "z", "Sửa: x y -> z")

    @Test fun displayKeepsTheOriginalCase() = check("I like Hanoi.", "I like Hue.", "Sửa: Hanoi -> Hue")

    @Test fun theResultDependsOnTheTwoSentencesOnly() {
        val a = WordDiff.analyze("She is good in math.", "She is good at math.")
        val b = WordDiff.analyze("She is good in math.", "She is good at math.")
        assertEquals(a, b)
        // case of the better sentence changes neither the hint nor, for lower-case words, the line shape
        assertEquals((a as WordDiffResult.Changes).hints, (WordDiff.analyze("she is good IN math", "SHE IS GOOD AT MATH") as WordDiffResult.Changes).hints)
        assertTrue(a.hints.size <= 2)
    }
}

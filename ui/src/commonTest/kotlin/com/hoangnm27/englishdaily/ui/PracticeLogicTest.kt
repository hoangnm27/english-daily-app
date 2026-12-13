package com.hoangnm27.englishdaily.ui

import com.hoangnm27.englishdaily.data.ErrorNote
import com.hoangnm27.englishdaily.data.SpeechAttempt
import com.hoangnm27.englishdaily.ui.platform.Features
import com.hoangnm27.englishdaily.ui.screens.PracticeSuggestion
import com.hoangnm27.englishdaily.ui.screens.practiceSuggestion
import com.hoangnm27.englishdaily.ui.screens.recentKinds
import kotlinx.datetime.TimeZone
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PracticeLogicTest {
    // 2026-12-12; attempts are stamped at noon UTC of a day, and the tests run in UTC.
    private val today = 20799L
    private val utc = TimeZone.UTC
    private fun at(daysAgo: Int, hour: Int = 12) = (today - daysAgo) * 86_400_000L + hour * 3_600_000L

    private fun a(kind: String, daysAgo: Int = 0, score: Int = 100, latency: Long = 0, hour: Int = 12) =
        SpeechAttempt(kind = kind, target = "t", heard = "h", score = score, latencyMs = latency, at = at(daysAgo, hour))

    private fun e(daysAgo: Int, reviews: Int = 0) = ErrorNote(createdAt = at(daysAgo), source = "grammar", wrong = "w", correct = "c", reviews = reviews)

    private val allKinds = setOf("quick", "vien", "shadow", "roleplay", "story")
    private val all = Features.All

    private fun suggest(
        attempts: List<SpeechAttempt> = emptyList(), errors: List<ErrorNote> = emptyList(), reviewed: Long = 0, hesitationMs: Long = 5000,
        level: String = "A1", content: Set<String> = allKinds, features: Features = all,
    ): PracticeSuggestion? = practiceSuggestion(attempts, errors, reviewed, hesitationMs, level, content, features, today, utc)

    // ---------- (a) errors ----------

    @Test fun threeOpenErrorsSuggestTheReview() {
        val s = suggest(errors = listOf(e(0), e(1), e(5)))!!
        assertEquals("errors", s.route)
        assertEquals("Ôn sổ lỗi (3 câu)", s.title)
    }

    @Test fun reviewDoneTodayHidesTheErrorRule() {
        val errors = listOf(e(0), e(1), e(5))
        assertEquals("errors", suggest(errors = errors, reviewed = today - 1)!!.route)
        assertTrue(suggest(errors = errors, reviewed = today)!!.route != "errors")
    }

    @Test fun errorsOlderThanFourteenDaysOrReviewedAreIgnored() {
        assertTrue(suggest(errors = listOf(e(0), e(1), e(14), e(20)))!!.route != "errors")
        assertTrue(suggest(errors = listOf(e(0), e(1), e(2, reviews = 1)))!!.route != "errors")
        // The 14th day counts: today and the 13 days before it
        assertEquals("Ôn sổ lỗi (3 câu)", suggest(errors = listOf(e(0), e(1), e(13)))!!.title)
    }

    // ---------- (b) slow reflex ----------

    @Test fun slowestMedianAboveTheThresholdWins() {
        val att = List(3) { a("vien", latency = 6200) } + List(3) { a("quick", latency = 7000) } + List(3) { a("story", latency = 3000) }
        val s = suggest(attempts = att)!!
        assertEquals("quick", s.route)
        assertEquals("Luyện thêm: Hỏi nhanh", s.title)
        assertEquals("Phản xạ trung bình 7s (ngưỡng 5s)", s.reason)
        assertEquals("Phản xạ trung bình 6.2s (ngưỡng 5s)", suggest(attempts = List(3) { a("vien", latency = 6200) })!!.reason)
        assertEquals("Luyện thêm: Việt sang Anh", suggest(attempts = List(3) { a("vien", latency = 6200) })!!.title)
    }

    @Test fun medianNotMeanAndTheThresholdIsStrict() {
        // the mean is above 5 s, the median is 1 s: no reflex reason; quick was tried today, so Việt sang Anh is next
        val att = listOf(a("quick", latency = 1000), a("quick", latency = 1000), a("quick", latency = 20_000))
        assertEquals("Thử: Việt sang Anh", suggest(attempts = att)!!.title)
        // a median of exactly the threshold is not above it
        assertEquals("Thử: Hỏi nhanh", suggest(attempts = List(3) { a("vien", latency = 5000) })!!.title)
    }

    @Test fun typedAnswersAndFewAttemptsAreIgnored() {
        val typed = List(5) { a("quick", latency = 0) }
        assertEquals("Thử: Việt sang Anh", suggest(attempts = typed)!!.title)
        // two timed answers plus typed ones: under 3 with a latency
        val mixed = List(2) { a("vien", latency = 9000) } + List(4) { a("vien", latency = 0) }
        assertEquals("Thử: Hỏi nhanh", suggest(attempts = mixed)!!.title)
    }

    @Test fun otherKindsAreNotReflexKinds() {
        val att = List(5) { a("shadow", latency = 9000, score = 100) } + List(5) { a("tutor", latency = 9000) }
        assertEquals("Thử: Hỏi nhanh", suggest(attempts = att)!!.title)
    }

    // ---------- (c) low match ----------

    @Test fun lowAverageMatchSuggestsShadowingAndIpaOnlyBelowB2() {
        val shadow = List(3) { a("shadow", score = 58) }
        val s = suggest(attempts = shadow)!!
        assertEquals("shadow", s.route)
        assertEquals("Luyện thêm: Shadowing", s.title)
        assertEquals("Điểm khớp trung bình 58", s.reason)
        val ipa = List(3) { a("ipa", score = 40) }
        assertEquals("ipa", suggest(attempts = ipa, level = "B1")!!.route)
        assertEquals("Thử: Hỏi nhanh", suggest(attempts = ipa, level = "B2")!!.title)
        // an average of 70 is not low; two attempts are too few
        assertEquals("Thử: Hỏi nhanh", suggest(attempts = List(3) { a("shadow", score = 70) })!!.title)
        assertEquals("Thử: Hỏi nhanh", suggest(attempts = List(2) { a("shadow", score = 10) })!!.title)
    }

    @Test fun matchScoresOfReflexKindsAreIgnored() {
        // quick scores measure length only (3+ words = 100), so a 50 there says nothing
        val att = List(5) { a("quick", score = 50) } + List(5) { a("vien", score = 20) }
        assertEquals("Thử: Shadowing", suggest(attempts = att)!!.title)
    }

    // ---------- (d) rotation ----------

    @Test fun neverTriedFirstInOrder() {
        assertEquals("Thử: Hỏi nhanh", suggest()!!.title)
        assertEquals("quick", suggest()!!.route)
        val att = listOf(a("quick", 1), a("vien", 1))
        assertEquals("Thử: Shadowing", suggest(attempts = att)!!.title)
    }

    @Test fun kindsWithoutContentAtTheLevelAreSkipped() {
        val att = listOf(a("quick", 1), a("vien", 1), a("shadow", 1))
        // roleplay and story have nothing at this level; IPA is on below B2, never tried
        assertEquals("ipa", suggest(attempts = att, content = setOf("quick", "vien", "shadow"))!!.route)
        // from B2 IPA is off, so everything left has been tried: the least recent wins
        val old = listOf(a("quick", 1), a("vien", 2), a("shadow", 1))
        val s = suggest(attempts = old, level = "B2", content = setOf("quick", "vien", "shadow"))!!
        assertEquals("Lâu chưa luyện: Việt sang Anh (2 ngày)", s.title)
    }

    @Test fun leastRecentKindWinsWithItsAge() {
        val att = listOf(a("quick", 1), a("vien", 5), a("shadow", 2), a("roleplay", 3), a("story", 4), a("ipa", 2))
        val s = suggest(attempts = att)!!
        assertEquals("vien", s.route)
        assertEquals("Lâu chưa luyện: Việt sang Anh (5 ngày)", s.title)
    }

    @Test fun usesTheLatestAttemptOfAKind() {
        val att = listOf(a("vien", 9), a("vien", 1), a("quick", 3), a("shadow", 4), a("roleplay", 5), a("story", 6), a("ipa", 7))
        assertEquals("ipa", suggest(attempts = att)!!.route)
    }

    @Test fun everythingPracticedTodayHasNoSuggestion() {
        val att = listOf("quick", "vien", "shadow", "roleplay", "story", "ipa").map { a(it, 0) }
        assertNull(suggest(attempts = att))
    }

    @Test fun neverTheTutorOrTheLabOrTheTests() {
        val att = listOf("tutor", "pronlab", "pronpair", "check", "test", "kid").flatMap { k -> List(6) { a(k, 0, score = 10, latency = 20_000) } }
        val s = suggest(attempts = att)!!
        assertEquals("quick", s.route)
        listOf("tutor", "pronlab", "pronpair", "check", "test", "kid").forEach { k -> assertTrue(s.route != k) }
    }

    @Test fun aTileThePlatformLacksIsNotSuggested() {
        val none = Features(false, false, false, false, false, false, false, false, false)
        assertNotNull(suggest(features = none))
        assertTrue(suggest(features = none)!!.route in listOf("quick", "vien", "shadow", "roleplay", "story", "ipa"))
    }

    @Test fun priorityIsErrorsThenReflexThenMatchThenRotation() {
        val errors = listOf(e(0), e(1), e(2))
        val slow = List(3) { a("quick", latency = 9000) }
        val weak = List(3) { a("shadow", score = 10) }
        assertEquals("errors", suggest(attempts = slow + weak, errors = errors)!!.route)
        assertEquals("quick", suggest(attempts = slow + weak)!!.route)
        assertEquals("shadow", suggest(attempts = weak)!!.route)
        assertEquals("quick", suggest()!!.route)
    }

    // ---------- Gan day ----------

    @Test fun recentChipsAreDistinctNewestFirstAndAtMostThree() {
        val att = listOf(a("quick", 5), a("vien", 1), a("vien", 2), a("shadow", 0), a("ipa", 3), a("story", 4))
        assertEquals(listOf("shadow", "vien", "ipa"), recentKinds(att, all))
        assertEquals(emptyList(), recentKinds(emptyList(), all))
    }

    @Test fun recentChipsUseTheNewestWhateverTheListOrder() {
        val att = listOf(a("quick", 5), a("story", 0, hour = 9), a("roleplay", 0, hour = 18))
        assertEquals(listOf("roleplay", "story", "quick"), recentKinds(att, all))
    }

    @Test fun recentChipsOnlyKnownKindsAndFeatureGated() {
        val att = listOf(a("tutor", 0), a("pronlab", 1), a("check", 0), a("test", 0), a("kid", 0), a("pronpair", 0), a("quick", 2))
        assertEquals(listOf("tutor", "pronlab", "quick"), recentKinds(att, all))
        val none = Features(false, false, false, false, false, false, false, false, false)
        assertEquals(listOf("quick"), recentKinds(att, none))
    }
}

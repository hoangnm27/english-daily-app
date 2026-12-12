package com.hoangnm27.englishdaily.ui

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The idle cut of the study clock (docs/plans/v3.19.0-ios-parity-1.md, item 9). Times are in milliseconds. */
class SessionClockTest {
    private val min = 60_000L
    private val saved = mutableListOf<Pair<String, Int>>()

    /** "adult" containers cut after 5 minutes of nothing; "kid" containers never cut. */
    private fun clock() = SessionClock<String>({ c, s -> saved += c to s }, { c -> if (c.startsWith("kid")) null else SessionClock.IDLE_MS })

    private fun total(who: String) = saved.filter { it.first == who }.sumOf { it.second }

    @Test fun anIdleGapCountsOnlyTheGraceTime() {
        val c = clock()
        c.resume(0, "adult")
        c.pause(20 * min)
        assertEquals(5 * 60, total("adult"))
    }

    @Test fun theFirstTapAfterALongGapCreditsNothingExtra() {
        val c = clock()
        c.resume(0, "adult")
        c.activity(20 * min)
        assertEquals(5 * 60, total("adult"))
        c.pause(20 * min + 30_000)
        assertEquals(5 * 60 + 30, total("adult"))
    }

    @Test fun activityEveryMinuteCountsEverything() {
        val c = clock()
        c.resume(0, "adult")
        for (m in 1..20) { c.activity(m * min); c.tick(m * min) }
        c.pause(20 * min)
        assertEquals(20 * 60, total("adult"))
    }

    @Test fun minuteTicksDuringAnIdleStretchStillCountOnlyTheGrace() {
        val c = clock()
        c.resume(0, "adult")
        for (m in 1..20) c.tick(m * min)
        c.pause(20 * min)
        assertEquals(5 * 60, total("adult"))
    }

    @Test fun anActivityJustInsideTheGraceKeepsTheStretchWhole() {
        val c = clock()
        c.resume(0, "adult")
        c.activity(5 * min)
        c.activity(10 * min)
        c.pause(10 * min)
        assertEquals(10 * 60, total("adult"))
    }

    @Test fun switchToResetsTheActivityTimer() {
        val c = clock()
        c.resume(0, "adult")
        c.switchTo(6 * min, "adult2")
        assertEquals(5 * 60, total("adult"), "the 6 idle minutes of the first profile count 5")
        c.pause(10 * min)
        assertEquals(4 * 60, total("adult2"), "the new profile starts fresh, 4 minutes count in full")
    }

    @Test fun switchingFromAnAdultToAKidChangesTheRule() {
        val c = clock()
        c.resume(0, "adult")
        c.switchTo(2 * min, "kid")
        c.pause(2 * min + 30 * min)
        assertEquals(2 * 60, total("adult"))
        assertEquals(30 * 60, total("kid"), "a kid's time in front counts in full, however long")
    }

    @Test fun aKidClockNeverCutsAndDoesNotOverflowOnALargeClock() {
        val c = clock()
        val t0 = 1_000_000_000_000L
        c.resume(t0, "kid")
        c.activity(t0 + 7 * min)
        c.pause(t0 + 90 * min)
        assertEquals(90 * 60, total("kid"))
    }

    @Test fun anAdultClockAtALargeValueCutsToo() {
        val c = clock()
        val t0 = 1_000_000_000_000L
        c.resume(t0, "adult")
        c.pause(t0 + 60 * min)
        assertEquals(5 * 60, total("adult"))
    }

    @Test fun aSessionIsStillCappedAtThreeHours() {
        val c = clock()
        c.resume(0, "kid")
        c.pause(10L * 3600 * 1000)
        assertEquals(SessionClock.MAX_SECONDS, total("kid"))
    }

    @Test fun activityWhileNotInFrontIsIgnored() {
        val c = clock()
        c.activity(5 * min)
        assertEquals(0L, c.resumedAt)
        c.resume(10 * min, "adult")
        c.pause(11 * min)
        assertEquals(60, total("adult"))
        assertTrue(saved.size == 1)
    }

    @Test fun resumedAtFollowsTheCurrentStretch() {
        val c = clock()
        c.resume(7_000, "kid")
        assertEquals(7_000L, c.resumedAt)
        c.tick(67_000)
        assertEquals(67_000L, c.resumedAt)
        c.pause(70_000)
        assertEquals(0L, c.resumedAt)
    }

    @Test fun holdSavesTheTimeSoFarAndStopsCounting() {
        val c = clock()
        c.resume(0, "kid")
        c.hold(10 * min, true)
        assertEquals(10 * 60, total("kid"))
        assertEquals(0L, c.resumedAt, "a held clock reads as not in front")
        c.pause(40 * min)
        assertEquals(10 * 60, total("kid"), "the held 30 minutes are not saved")
    }

    @Test fun tickAndActivityWhileHeldSaveNothing() {
        val c = clock()
        c.resume(0, "kid")
        c.hold(5 * min, true)
        c.tick(6 * min)
        c.activity(7 * min)
        c.tick(8 * min)
        assertEquals(5 * 60, total("kid"))
        assertEquals(1, saved.size)
    }

    @Test fun releasingTheHoldStartsAFreshStretch() {
        val c = clock()
        c.resume(0, "kid")
        c.hold(5 * min, true)
        c.hold(25 * min, false)
        assertEquals(25 * min, c.resumedAt)
        c.pause(27 * min)
        assertEquals(7 * 60, total("kid"), "5 minutes before the hold plus 2 after the release")
    }

    @Test fun resumeAndSwitchWhileHeldStayHeld() {
        val c = clock()
        c.resume(0, "kid")
        c.hold(1 * min, true)
        c.pause(2 * min)
        c.resume(3 * min, "kid")
        assertEquals(0L, c.resumedAt)
        c.switchTo(4 * min, "kid2")
        assertEquals(0L, c.resumedAt)
        c.tick(10 * min)
        assertEquals(1 * 60, total("kid"))
        assertEquals(0, total("kid2"))
        c.hold(20 * min, false)
        assertEquals(20 * min, c.resumedAt)
        c.pause(21 * min)
        assertEquals(60, total("kid2"))
    }

    @Test fun holdingTwiceOrReleasingWithoutAHoldChangesNothing() {
        val c = clock()
        c.resume(7_000, "kid")
        c.hold(1 * min, false)
        assertEquals(7_000L, c.resumedAt, "releasing a clock that is not held leaves the stretch alone")
        c.hold(2 * min, true)
        c.hold(3 * min, true)
        c.pause(4 * min)
        assertEquals(113, total("kid"), "the second hold call does not flush again")
    }
}

package com.hoangnm27.englishdaily.data

import kotlin.test.Test
import kotlin.test.assertEquals

class GateStateTest {
    private val now = 1_000_000L

    @Test fun theFirstFourMissesDoNotLock() {
        var s = GateState()
        repeat(4) { s = s.miss(now) }
        assertEquals(4, s.fails)
        assertEquals(0, s.lockLeftSec(now))
    }

    @Test fun theFifthMissLocksFor30SecondsThenItDoubles() {
        var s = GateState()
        repeat(5) { s = s.miss(now) }
        assertEquals(30, s.lockLeftSec(now))
        s = s.miss(now); assertEquals(60, s.lockLeftSec(now))
        s = s.miss(now); assertEquals(120, s.lockLeftSec(now))
    }

    @Test fun theLockNeverPasses15Minutes() {
        var s = GateState()
        repeat(40) { s = s.miss(now) }
        assertEquals(900, s.lockLeftSec(now))
    }

    @Test fun aLockInThePastIsClearedButTheCountStays() {
        val s = GateState(fails = 6, lockedUntil = now - 10).normalized(now)
        assertEquals(0, s.lockedUntil)
        assertEquals(6, s.fails)
        // The next miss locks again, longer.
        assertEquals(120, s.miss(now).lockLeftSec(now))
    }

    @Test fun aLockFurtherAheadThanTheMaximumIsCut() {
        val s = GateState(fails = 9, lockedUntil = now + 10 * 60 * 60 * 1000L).normalized(now)
        assertEquals(now + 900_000L, s.lockedUntil)
        assertEquals(900, s.lockLeftSec(now))
    }

    @Test fun aReasonableLockIsKept() {
        val s = GateState(fails = 5, lockedUntil = now + 20_000)
        assertEquals(s, s.normalized(now))
        assertEquals(20, s.lockLeftSec(now))
    }

    @Test fun anEmptyStateStaysEmpty() {
        assertEquals(GateState(), GateState().normalized(now))
    }
}

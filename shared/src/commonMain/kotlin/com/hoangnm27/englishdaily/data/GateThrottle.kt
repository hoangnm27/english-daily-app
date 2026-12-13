package com.hoangnm27.englishdaily.data

/**
 * Wrong answers in a row at the parent gate (the PIN, the recovery code, or the sum asked when no PIN is set), and until
 * when the gate stays shut. After [FREE_MISSES] misses each further miss shuts it for 30 s, doubling up to
 * [MAX_LOCK_MS] (15 minutes), which makes guessing a 4-digit PIN impractical for a child. The state is kept in the
 * device prefs file ([DevicePrefs]), so closing the dialog or killing the app does not reset it.
 */
data class GateState(val fails: Int = 0, val lockedUntil: Long = 0) {
    fun lockLeftSec(now: Long): Long = ((lockedUntil - now + 999) / 1000).coerceAtLeast(0)

    fun miss(now: Long): GateState {
        val n = fails + 1
        if (n < FREE_MISSES) return GateState(n, lockedUntil)
        val lock = (BASE_LOCK_MS shl (n - FREE_MISSES).coerceAtMost(5)).coerceAtMost(MAX_LOCK_MS)
        return GateState(n, now + lock)
    }

    /**
     * A stored lock is trusted only so far: one that ended is cleared (the miss count stays, so the next miss locks
     * again, longer), and one further ahead than [MAX_LOCK_MS] (a clock set back, a damaged file) is cut to the maximum.
     */
    fun normalized(now: Long): GateState = when {
        lockedUntil <= now -> if (lockedUntil == 0L) this else copy(lockedUntil = 0)
        lockedUntil > now + MAX_LOCK_MS -> copy(lockedUntil = now + MAX_LOCK_MS)
        else -> this
    }

    companion object {
        const val FREE_MISSES = 5
        const val BASE_LOCK_MS = 30_000L
        const val MAX_LOCK_MS = 900_000L
    }
}

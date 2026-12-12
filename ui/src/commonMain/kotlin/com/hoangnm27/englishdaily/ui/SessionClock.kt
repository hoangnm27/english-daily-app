package com.hoangnm27.englishdaily.ui

import androidx.compose.runtime.staticCompositionLocalOf

/** What the screens may read of the study clock: when the current stretch in front started (0 while not in front). */
interface StudyClockView {
    val resumedAt: Long
}

/** The platform root's study clock, read-only; null where no root provides one. The kids daily limit reads it. */
val LocalStudyClock = staticCompositionLocalOf<StudyClockView?> { null }

/**
 * Counts study time the way the Android MainActivity does: from resume to pause, saved every minute while the app is
 * in front, a session capped at 3 hours, and the time so far saved to the profile being left before a switch.
 * [T] is the profile's container; [save] adds seconds to it. Times are milliseconds from any monotonic clock.
 */
class SessionClock<T : Any>(private val save: (T, Int) -> Unit) : StudyClockView {
    private var target: T? = null
    private var since = 0L

    /** When the current stretch started, or 0 while the app is not in front. */
    override val resumedAt: Long get() = if (target != null) since else 0L

    fun resume(now: Long, container: T) { target = container; since = now }

    /** The minute ticker: saves the time so far, so a killed app loses at most a minute. */
    fun tick(now: Long) { flush(now) }

    fun pause(now: Long) { flush(now); target = null }

    /** Saves the time so far to the profile being left, then counts for [next]. */
    fun switchTo(now: Long, next: T) { flush(now); target = next; since = now }

    private fun flush(now: Long) {
        val t = target ?: return
        val sec = ((now - since) / 1000).toInt().coerceIn(0, MAX_SECONDS)
        since = now
        if (sec > 0) save(t, sec)
    }

    companion object {
        const val MAX_SECONDS = 3 * 3600
        const val TICK_MS = 60_000L
    }
}

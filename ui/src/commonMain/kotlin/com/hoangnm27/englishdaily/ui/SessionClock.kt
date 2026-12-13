package com.hoangnm27.englishdaily.ui

import androidx.compose.runtime.staticCompositionLocalOf

/** What the screens may read of the study clock: when the current stretch in front started (0 while not in front). */
interface StudyClockView {
    val resumedAt: Long

    /**
     * Holds the clock while [held] is true: the time so far is saved and nothing counts until the hold is released. The
     * kids lock screen uses it, so the minutes spent locked do not eat a grant.
     */
    fun hold(now: Long, held: Boolean)
}

/** The platform root's study clock, read-only; null where no root provides one. The kids daily limit reads it. */
val LocalStudyClock = staticCompositionLocalOf<StudyClockView?> { null }

/**
 * Counts study time the way the Android MainActivity does: from resume to pause, saved every minute while the app is
 * in front, a session capped at 3 hours, and the time so far saved to the profile being left before a switch.
 *
 * Idle time is not study time: [idleMs] gives, per container, how long the learner may do nothing before the time
 * stops counting (null = never cut, which is how a kid's container keeps counting real time in front for the daily
 * limit). [activity] tells the clock the learner did something; a gap longer than [idleMs] is credited only up to
 * [idleMs], never in full, even when the next activity comes much later.
 *
 * [T] is the profile's container; [save] adds seconds to it. Times are milliseconds from any monotonic clock.
 */
class SessionClock<T : Any>(
    private val save: (T, Int) -> Unit,
    private val idleMs: (T) -> Long?,
) : StudyClockView {
    private var target: T? = null
    private var since = 0L
    private var lastActivity = 0L
    private var held = false

    /** When the current stretch started, or 0 while the app is not in front or the clock is held. */
    override val resumedAt: Long get() = if (target != null && !held) since else 0L

    /**
     * Holding saves the time so far and stops counting; releasing starts a fresh stretch at [now]. pause, resume and
     * switchTo keep the flag: while held, tick, activity and flush save nothing.
     */
    override fun hold(now: Long, held: Boolean) {
        if (held == this.held) return
        if (held) { flush(now); this.held = true } else { this.held = false; since = now; lastActivity = now }
    }

    fun resume(now: Long, container: T) { target = container; since = now; lastActivity = now }

    /** The minute ticker: saves the time so far, so a killed app loses at most a minute. */
    fun tick(now: Long) { flush(now) }

    fun pause(now: Long) { flush(now); target = null }

    /** Saves the time so far to the profile being left, then counts for [next]. */
    fun switchTo(now: Long, next: T) { flush(now); target = next; since = now; lastActivity = now }

    /** The learner touched, typed, or is hearing audio: the idle clock restarts. Ignored while not in front. */
    fun activity(now: Long) {
        if (held) return
        val t = target ?: return
        val idle = idleMs(t)
        // The gap is closed out first, so only its first [idle] milliseconds count.
        if (idle != null && now - lastActivity > idle) flush(now)
        lastActivity = now
    }

    private fun flush(now: Long) {
        if (held) return
        val t = target ?: return
        val idle = idleMs(t)
        val end = if (idle == null) now else minOf(now, lastActivity + idle)
        val sec = ((end - since) / 1000).toInt().coerceIn(0, MAX_SECONDS)
        since = now
        if (sec > 0) save(t, sec)
    }

    companion object {
        const val MAX_SECONDS = 3 * 3600
        const val TICK_MS = 60_000L
        /** How long an adult may do nothing before the time stops counting. */
        const val IDLE_MS = 5 * 60_000L
    }
}

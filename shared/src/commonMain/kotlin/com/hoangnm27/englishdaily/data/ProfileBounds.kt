package com.hoangnm27.englishdaily.data

/** The slider range for the speech rate in Settings; also the range a stored or imported value is clamped to. */
const val SPEECH_RATE_MIN = 0.5f
const val SPEECH_RATE_MAX = 1.3f

/**
 * One place that keeps a [Profile] inside the ranges the UI itself offers. A backup file is typed by whoever made it,
 * and a stored value can predate a range, so every read and every write goes through [coerce]: a value out of range
 * is clamped (an old export always restores) and nothing downstream, such as the reminder clock, can be handed an
 * hour of 99.
 */
object ProfileBounds {
    const val MAX_VOICE_CHARS = 200
    const val MAX_STICKERS = 500
    const val MAX_MINUTES = 240
    private val accents = setOf("UK", "US", "MIX")
    private val backends = setOf("CPU", "GPU")
    private val darkModes = setOf("system", "light", "dark")
    private const val DEFAULT_RATE = 0.9f

    fun coerce(p: Profile): Profile = p.copy(
        name = p.name.trim(),
        goalMinutes = p.goalMinutes.coerceIn(0, MAX_MINUTES),
        accent = if (p.accent in accents) p.accent else "UK",
        level = if (p.level in Cefr.levels) p.level else "A1",
        reminderHour = p.reminderHour.coerceIn(0, 23),
        reminderMinute = p.reminderMinute.coerceIn(0, 59),
        aiBackend = if (p.aiBackend in backends) p.aiBackend else "CPU",
        speechRate = if (p.speechRate.isFinite()) p.speechRate.coerceIn(SPEECH_RATE_MIN, SPEECH_RATE_MAX) else DEFAULT_RATE,
        hesitationSec = p.hesitationSec.coerceIn(2, 10),
        darkMode = if (p.darkMode in darkModes) p.darkMode else "system",
        stickers = capStickers(p.stickers),
        bonusMinutes = p.bonusMinutes.coerceIn(0, MAX_MINUTES),
        voice = p.voice.take(MAX_VOICE_CHARS),
    )

    /** Keeps the first [MAX_STICKERS] entries of the comma separated sticker list. */
    private fun capStickers(s: String): String {
        // More than MAX_STICKERS entries need at least MAX_STICKERS commas, so a shorter string is within the cap.
        if (s.length < MAX_STICKERS) return s
        val parts = s.split(',')
        return if (parts.size <= MAX_STICKERS) s else parts.take(MAX_STICKERS).joinToString(",")
    }
}

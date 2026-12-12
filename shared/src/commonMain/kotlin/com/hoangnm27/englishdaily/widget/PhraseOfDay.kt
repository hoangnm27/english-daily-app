package com.hoangnm27.englishdaily.widget

import com.hoangnm27.englishdaily.data.Cefr
import com.hoangnm27.englishdaily.data.Phrase

/**
 * Picks the "phrase of the day" for the home-screen widget.
 *
 * The pick is stable for a whole day (same day + same level = same phrase), comes from the learner's
 * level or the one just below it, and skips pairs the learner has hidden. It widens to anything at or
 * below the level, then to any visible phrase, and gives null only when the bank is empty.
 */
object PhraseOfDay {
    fun pick(phrases: List<Phrase>, level: String, epochDay: Long, hidden: Set<String> = emptySet()): Phrase? {
        val visible = phrases.filter { "phrase:${it.enId}" !in hidden }
        if (visible.isEmpty()) return null
        val max = Cefr.rank(level)
        val pool = visible.filter { Cefr.rank(it.level) in (max - 1)..max }
            .ifEmpty { visible.filter { Cefr.rank(it.level) <= max } }
            .ifEmpty { visible }
        // A fixed odd multiplier spreads consecutive days across the bank instead of walking it in order.
        val index = (epochDay * 7919L).mod(pool.size.toLong()).toInt()
        return pool[index]
    }
}

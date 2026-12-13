package com.hoangnm27.englishdaily.ui.kids

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.hoangnm27.englishdaily.core.weekdayOf
import com.hoangnm27.englishdaily.data.DayLog
import com.hoangnm27.englishdaily.data.LearnerProfile
import com.hoangnm27.englishdaily.data.ProfilesState
import com.hoangnm27.englishdaily.data.nowMillis
import com.hoangnm27.englishdaily.ui.components.LaunchedWhileStarted
import com.hoangnm27.englishdaily.ui.components.LocalApp
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import kotlin.time.Instant
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime

// Pure rules of the kids screens, kept out of the composables so a plain test can pin them.

/**
 * Height of one answer box in the listen game. [fixed] is what the rest of the screen needs (bar 68, score about 32, gap 8,
 * hear button 88, prompt 52, padding 48 = 296 dp); what is left is shared by the three boxes, clamped to 88..120 dp. On a short
 * phone the boxes reach the screen and the column scrolls for the rest.
 */
internal fun listenOptionHeight(maxHeight: Dp, fixed: Dp = 296.dp): Dp = ((maxHeight - fixed) / 3).coerceIn(88.dp, 120.dp)

/** One card size of the memory game and how many cards sit in a row, so the whole grid fits the area it is given. */
internal data class MemoryGrid(val columns: Int, val cardWidth: Dp, val cardHeight: Dp)

/** Width / height of a memory card (a little taller than wide). */
internal const val MEMORY_CARD_RATIO = 0.85f

/**
 * Lays [count] cards into [width] x [height] without scrolling: tries every column count from [minColumns] up and keeps
 * the one with the biggest card, so a phone in portrait gets few wide columns and a landscape phone or a tablet gets
 * more columns and fewer rows. A card keeps [MEMORY_CARD_RATIO] and is never bigger than [maxCard] wide.
 */
internal fun memoryGrid(count: Int, width: Dp, height: Dp, minColumns: Int = 2, gap: Dp = 12.dp, maxCard: Dp = 200.dp): MemoryGrid {
    var best = MemoryGrid(minColumns, 0.dp, 0.dp)
    for (cols in minColumns.coerceAtLeast(1)..count.coerceAtLeast(minColumns)) {
        val rows = (count + cols - 1) / cols
        val cellW = (width - gap * (cols - 1)) / cols
        val cellH = (height - gap * (rows - 1)) / rows
        val w = minOf(cellW, cellH * MEMORY_CARD_RATIO, maxCard).coerceAtLeast(0.dp)
        if (w > best.cardWidth) best = MemoryGrid(cols, w, w / MEMORY_CARD_RATIO)
    }
    return best
}

/**
 * True when a picture screen (a word, a phrase, a story page) lays the picture beside its text: the window is at least 560 dp
 * wide and clearly wider than tall (a tablet or a phone sideways). Stacked, the picture would fill the height and push the
 * word and the buttons off the screen. A phone or a tablet upright is never split.
 */
internal fun kidSplit(width: Dp, height: Dp): Boolean = width >= 560.dp && width > height * 1.25f

/**
 * Side of the square picture in the split layout: what the window leaves below the bar, the counter and the navigation
 * buttons (about 200 dp), at most just under half the width, at least 120 dp.
 */
internal fun kidPictureSide(width: Dp, height: Dp): Dp = minOf(height - 200.dp, (width - 56.dp) / 2).coerceAtLeast(120.dp)

/** What the kids home needs above its tiles: the avatar row, and the time bar row when the profile has a limit. */
internal val KID_HOME_HEADER = 78.dp
internal val KID_HOME_TIME_ROW = 40.dp
private val KID_HOME_PADDING = 32.dp
private val KID_HOME_GAP = 14.dp

/**
 * Height of one home tile so that [rows] rows of tiles use the height of the window below a [header]: at least 140 dp (a short
 * phone scrolls instead of squashing), at most 1.5 times [square], the old square tile, so a tall phone gets taller tiles and
 * the lower third is no longer empty. On a [tablet] (600 dp wide or more) the ceiling is 2.5 times [square], so the tiles
 * share the whole height instead of leaving the bottom third empty.
 */
internal fun kidTileHeight(maxHeight: Dp, rows: Int, header: Dp, square: Dp, tablet: Boolean = false): Dp {
    val floor = 140.dp
    val ceiling = maxOf(floor, square * if (tablet) 2.5f else 1.5f)
    val share = (maxHeight - header - KID_HOME_PADDING - KID_HOME_GAP * (rows - 1).coerceAtLeast(0)) / rows.coerceAtLeast(1)
    return share.coerceIn(floor, ceiling)
}

/**
 * Columns of the home grid: two on a phone; from 600 dp wide as many as fit at 180 dp or more (an iPad in landscape would
 * otherwise get flat strips two tiles wide).
 */
internal fun kidColumns(maxWidth: Dp): Int =
    if (maxWidth < 600.dp) 2 else ((maxWidth - KID_HOME_PADDING + KID_HOME_GAP) / (180.dp + KID_HOME_GAP)).toInt().coerceAtLeast(2)

/** The time left today and its share of the day's allowance (limit plus any bonus), or null when the profile has no limit. */
internal data class KidTimeLeft(val minutes: Int, val fraction: Float)

internal fun kidTimeLeft(limitMin: Int, bonusMin: Int, usedMin: Int): KidTimeLeft? {
    if (limitMin <= 0) return null
    val total = limitMin + bonusMin
    val left = (total - usedMin).coerceIn(0, total)
    return KidTimeLeft(left, left.toFloat() / total)
}

/**
 * The kids lock, latched: once the time is up it stays up until the caller resets [prev] (a grant, a new limit or a new day
 * changes its key). Holding the clock saves the live seconds through an asynchronous write, so the used minutes can dip for
 * a moment; without the latch that dip would show the home grid again.
 */
internal fun kidLocked(prev: Boolean, usedMin: Int, limitMin: Int, bonusMin: Int): Boolean =
    limitMin > 0 && (prev || usedMin >= limitMin + bonusMin)

/** Minutes of extra time a parent's grant adds. */
internal const val KID_GRANT_MIN = 15

/**
 * The bonus to store for today after a grant: the bonus already given today, or the overshoot past the limit when the
 * child went over (used time rounded UP to whole minutes), plus [KID_GRANT_MIN]. So a grant always gives at least that many
 * minutes from now, never fewer. [usedSeconds] is the time used today in seconds.
 */
internal fun kidGrantedBonus(currentBonusToday: Int, usedSeconds: Int, limitMin: Int): Int =
    maxOf(currentBonusToday, (usedSeconds + 59) / 60 - limitMin) + KID_GRANT_MIN

/**
 * Left edge of the bubble in lane [lane] of [lanes] in an arena [arenaWidth] wide: centred in its lane, then kept inside the
 * arena (a lane narrower than the bubble would push it past the edge).
 */
internal fun bubbleX(arenaWidth: Dp, lanes: Int, lane: Int, size: Dp): Dp {
    val laneW = arenaWidth / lanes.coerceAtLeast(1)
    val x = laneW * lane + (laneW - size) / 2
    return x.coerceIn(0.dp, maxOf(0.dp, arenaWidth - size))
}

/** The emoji at the start of the home time bar: a sun by day, a crescent moon while the night scheme shows. */
internal fun kidTimeIcon(night: Boolean): String = if (night) "1F319" else "1F31E"

/** One bar of the parent chart: a day, its weekday (0 = Monday) and the minutes studied. */
internal data class DayBar(val day: Long, val weekday: Int, val minutes: Int, val isToday: Boolean)

/** The seven days up to and including [today], oldest first. A day with no log is 0 minutes; [todayMinutes] replaces today's logged minutes when given. */
internal fun lastSevenDays(days: List<DayLog>, today: Long, todayMinutes: Int? = null): List<DayBar> {
    val byDay = days.associateBy { it.day }
    return (6 downTo 0).map { back ->
        val d = today - back
        // Today's bar can take the live minutes (saved plus the stretch not yet saved), the same number the screen says.
        DayBar(d, weekdayOf(d), if (back == 0 && todayMinutes != null) todayMinutes else (byDay[d]?.seconds ?: 0) / 60, back == 0)
    }
}

/** The text a screen reader gets for the chart: "Phút học 7 ngày: T2 12, T3 0, ...". */
internal fun weekChartSummary(bars: List<DayBar>, names: List<String>): String =
    "Phút học 7 ngày: " + bars.joinToString(", ") { "${names[it.weekday]} ${it.minutes}" }

/** The learner of [id] as the profile list holds it now, so a limit changed in the parent area applies at once; null when it is gone. */
internal fun kidFrom(state: ProfilesState, id: Int): LearnerProfile? = state.profiles.firstOrNull { it.id == id }

/** The active kid, read live from the profile store (the constructor's snapshot would never see a new limit). */
@Composable
internal fun rememberKid(): LearnerProfile {
    val app = LocalApp.current
    val state by app.profiles.state.collectAsState()
    return kidFrom(state, app.profile.id) ?: app.profile
}

/** From 19:00 until 06:00 the dark kids scheme is on when the parent chose it. */
fun isKidNight(hour: Int, on: Boolean): Boolean = on && (hour >= 19 || hour < 6)

/** The hour of day (0..23) in the phone's time zone. */
fun kidLocalHour(now: Long = nowMillis(), zone: TimeZone = TimeZone.currentSystemDefault()): Int =
    Instant.fromEpochMilliseconds(now).toLocalDateTime(zone).hour

/**
 * [isKidNight] over time: emits now, then again after every [tick] and only when the answer changed, so the theme flips at
 * 19:00 and at 06:00 without a restart. [hour] and [tick] are parameters so a test can run it with a fake clock.
 */
internal fun kidNightFlow(on: Boolean, hour: () -> Int, tick: suspend () -> Unit): Flow<Boolean> = flow {
    while (true) {
        emit(isKidNight(hour(), on))
        tick()
    }
}.distinctUntilChanged()

/**
 * True while the kids night scheme should show: switched on by the parent and between 19:00 and 06:00. Checked every minute
 * while the app is started, and at once when it comes back to the front.
 */
@Composable
fun rememberKidNight(on: Boolean): Boolean {
    var night by androidx.compose.runtime.remember(on) { androidx.compose.runtime.mutableStateOf(isKidNight(kidLocalHour(), on)) }
    LaunchedWhileStarted(on) { kidNightFlow(on, { kidLocalHour() }, { delay(60_000) }).collect { night = it } }
    return night
}

/**
 * Font size in sp for a word on a memory card, so a long word such as "television" stays on one line.
 * A bold glyph is taken as about 0.62 em wide; 12 dp of the card is padding.
 */
internal fun memoryWordSize(word: String, cardWidthDp: Float, faceSp: Float): Float {
    val fit = (cardWidthDp - 12f) / (word.length.coerceAtLeast(1) * 0.62f)
    return minOf(faceSp * 0.55f, fit).coerceAtLeast(10f)
}

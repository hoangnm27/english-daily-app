package com.hoangnm27.englishdaily.ui.kids

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.hoangnm27.englishdaily.core.weekdayOf
import com.hoangnm27.englishdaily.data.DayLog
import com.hoangnm27.englishdaily.data.LearnerProfile
import com.hoangnm27.englishdaily.data.ProfilesState
import com.hoangnm27.englishdaily.ui.components.LocalApp

// Pure rules of the kids screens, kept out of the composables so a plain test can pin them.

/**
 * Height of one answer box in the listen game. [fixed] is what the rest of the screen needs (bar 68, score about 32, gap 8,
 * hear button 88, prompt 52, padding 48 = 296 dp); what is left is shared by the three boxes, clamped to 88..120 dp. On a short
 * phone the boxes reach the screen and the column scrolls for the rest.
 */
internal fun listenOptionHeight(maxHeight: Dp, fixed: Dp = 296.dp): Dp = ((maxHeight - fixed) / 3).coerceIn(88.dp, 120.dp)

/** What the kids home needs above its tiles: the avatar row, and the time bar row when the profile has a limit. */
internal val KID_HOME_HEADER = 78.dp
internal val KID_HOME_TIME_ROW = 40.dp
private val KID_HOME_PADDING = 32.dp
private val KID_HOME_GAP = 14.dp

/**
 * Height of one home tile so that [rows] rows of tiles use the height of the window below a [header]: at least 140 dp (a short
 * phone scrolls instead of squashing), at most 1.5 times [square], the old square tile, so a tall phone gets taller tiles and
 * the lower third is no longer empty.
 */
internal fun kidTileHeight(maxHeight: Dp, rows: Int, header: Dp, square: Dp): Dp {
    val floor = 140.dp
    val ceiling = maxOf(floor, square * 1.5f)
    val share = (maxHeight - header - KID_HOME_PADDING - KID_HOME_GAP * (rows - 1).coerceAtLeast(0)) / rows.coerceAtLeast(1)
    return share.coerceIn(floor, ceiling)
}

/** The time left today and its share of the day's allowance (limit plus any bonus), or null when the profile has no limit. */
internal data class KidTimeLeft(val minutes: Int, val fraction: Float)

internal fun kidTimeLeft(limitMin: Int, bonusMin: Int, usedMin: Int): KidTimeLeft? {
    if (limitMin <= 0) return null
    val total = limitMin + bonusMin
    val left = (total - usedMin).coerceIn(0, total)
    return KidTimeLeft(left, left.toFloat() / total)
}

/** One bar of the parent chart: a day, its weekday (0 = Monday) and the minutes studied. */
internal data class DayBar(val day: Long, val weekday: Int, val minutes: Int, val isToday: Boolean)

/** The seven days up to and including [today], oldest first. A day with no log is 0 minutes. */
internal fun lastSevenDays(days: List<DayLog>, today: Long): List<DayBar> {
    val byDay = days.associateBy { it.day }
    return (6 downTo 0).map { back ->
        val d = today - back
        DayBar(d, weekdayOf(d), (byDay[d]?.seconds ?: 0) / 60, back == 0)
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

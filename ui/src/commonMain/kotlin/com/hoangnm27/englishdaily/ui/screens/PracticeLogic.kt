package com.hoangnm27.englishdaily.ui.screens

import com.hoangnm27.englishdaily.data.Cefr
import com.hoangnm27.englishdaily.data.ErrorNote
import com.hoangnm27.englishdaily.data.MiniStory
import com.hoangnm27.englishdaily.data.Roleplay
import com.hoangnm27.englishdaily.data.ShadowSet
import com.hoangnm27.englishdaily.data.SpeechAttempt
import com.hoangnm27.englishdaily.data.Tracks
import com.hoangnm27.englishdaily.data.epochDayOf
import com.hoangnm27.englishdaily.ui.fmtDecimal
import com.hoangnm27.englishdaily.ui.platform.Features
import kotlinx.datetime.TimeZone

// Pure logic of the Luyện tập tab: what to suggest today and which kinds the learner used lately.

/** Attempts and errors count as recent for this many days, today included. */
const val RECENT_DAYS = 14

/** The reasons need at least this many attempts of one kind. */
private const val MIN_ATTEMPTS = 3

/** Errors worth a review before the suggestion offers one. */
private const val MIN_ERRORS = 3

/** A match score below this is a weak one. */
private const val LOW_MATCH = 70

/** One suggestion card. [route] is a destination of the nav graph; [reason] is the line under the title. */
data class PracticeSuggestion(val route: String, val title: String, val reason: String)

/** Speech attempts are logged with these kinds, and each has a Practice tile of the same route. */
private val reflexKinds = listOf("quick", "vien", "roleplay", "story")

/** The order of rule (d): the first kind never tried wins. IPA joins below B2. */
private val rotation = listOf("quick", "vien", "shadow", "roleplay", "story", "ipa")

private fun tileTitle(route: String): String =
    allPracticeSections.flatMap { it.second }.firstOrNull { it.route == route }?.title ?: route

private fun tileSub(route: String): String =
    allPracticeSections.flatMap { it.second }.firstOrNull { it.route == route }?.sub ?: ""

private fun median(xs: List<Long>): Long {
    val s = xs.sorted()
    return if (s.size % 2 == 1) s[s.size / 2] else (s[s.size / 2 - 1] + s[s.size / 2]) / 2
}

private fun seconds(ms: Long): String =
    if (ms % 1000 == 0L) "${ms / 1000}s" else fmtDecimal(ms / 1000.0, 1) + "s"

/**
 * The one thing Practice suggests today, or null. First match wins:
 * (a) 3 or more unreviewed errors of the last 14 days and the error review not done today;
 * (b) the reflex kind with the slowest median answer above [hesitationMs] (typed answers, latency 0, are ignored);
 * (c) IPA (below B2) or shadowing with a low average match score;
 * (d) the kind practised least recently, among those with content at [level] ([levelHasContent]), or never tried.
 * The AI tutor, Phòng phát âm, minimal pairs, the check, tests and kids activities are never suggested.
 * [attempts] are the last 14 days. A kind whose tile the platform lacks ([features]) is not suggested.
 */
fun practiceSuggestion(
    attempts: List<SpeechAttempt>,
    errors: List<ErrorNote>,
    reviewedErrorsDay: Long,
    hesitationMs: Long,
    level: String,
    levelHasContent: Set<String>,
    features: Features,
    today: Long,
    zone: TimeZone = TimeZone.currentSystemDefault(),
): PracticeSuggestion? {
    val offered = practiceSections(features).flatMap { it.second }.map { it.route }.toSet()
    val byKind = attempts.groupBy { it.kind }
    val ipaOn = Cefr.rank(level) < Cefr.rank("B2")

    // (a)
    val open = errors.count { it.reviews == 0 && epochDayOf(it.createdAt, zone) > today - RECENT_DAYS }
    if (open >= MIN_ERRORS && reviewedErrorsDay != today) {
        return PracticeSuggestion("errors", "Ôn sổ lỗi ($open câu)", "Lỗi chưa ôn trong $RECENT_DAYS ngày qua")
    }

    // (b)
    reflexKinds.filter { it in offered }
        .mapNotNull { k ->
            val lat = byKind[k].orEmpty().map { it.latencyMs }.filter { it > 0 }
            if (lat.size >= MIN_ATTEMPTS) k to median(lat) else null
        }
        .filter { it.second > hesitationMs }
        .maxByOrNull { it.second }
        ?.let { (k, m) ->
            return PracticeSuggestion(k, "Luyện thêm: ${tileTitle(k)}", "Phản xạ trung bình ${seconds(m)} (ngưỡng ${seconds(hesitationMs)})")
        }

    // (c)
    (listOf("shadow") + if (ipaOn) listOf("ipa") else emptyList()).filter { it in offered }
        .mapNotNull { k ->
            val sc = byKind[k].orEmpty().map { it.score }
            if (sc.size >= MIN_ATTEMPTS) k to sc.average().toInt() else null
        }
        .filter { it.second < LOW_MATCH }
        .minByOrNull { it.second }
        ?.let { (k, avg) -> return PracticeSuggestion(k, "Luyện thêm: ${tileTitle(k)}", "Điểm khớp trung bình $avg") }

    // (d)
    val candidates = rotation.filter { it in offered && (if (it == "ipa") ipaOn else it in levelHasContent) }
    candidates.firstOrNull { byKind[it].isNullOrEmpty() }?.let { k ->
        return PracticeSuggestion(k, "Thử: ${tileTitle(k)}", tileSub(k))
    }
    val stale = candidates.map { k -> k to epochDayOf(byKind.getValue(k).maxOf { it.at }, zone) }.minByOrNull { it.second } ?: return null
    val days = (today - stale.second).toInt()
    if (days < 1) return null
    return PracticeSuggestion(stale.first, "Lâu chưa luyện: ${tileTitle(stale.first)} ($days ngày)", tileSub(stale.first))
}

/** Kinds shown as "Gần đây" chips, with their route (the same word). The tutor and the lab only where [Features] has them. */
private val chipKinds = listOf("quick", "vien", "shadow", "ipa", "roleplay", "story", "tutor", "pronlab")

/** Up to 3 distinct kinds of the last 14 days, newest first. Returns routes. */
fun recentKinds(attempts: List<SpeechAttempt>, features: Features): List<String> {
    val offered = practiceSections(features).flatMap { it.second }.map { it.route }.toSet()
    return attempts.sortedByDescending { it.at }.map { it.kind }
        .filter { it in chipKinds && it in offered }
        .distinct().take(3)
}

/** The Practice tile title of a route, for chips. */
fun practiceTitle(route: String): String = tileTitle(route)

/**
 * The drill kinds that have content at the learner's [level] and tracks, for rule (d). Hỏi nhanh and Việt sang Anh
 * have content at every level (the phrase bank falls back to what it has); the others need an item of the level.
 */
fun levelContentKinds(
    level: String,
    tracks: Set<String>?,
    shadowing: List<ShadowSet>,
    roleplays: List<Roleplay>,
    stories: List<MiniStory>,
): Set<String> = buildSet {
    add("quick")
    add("vien")
    if (Tracks.filter(shadowing, tracks) { it.tracks }.any { it.level == level }) add("shadow")
    if (Tracks.filter(roleplays, tracks) { it.tracks }.any { it.level == level }) add("roleplay")
    if (Tracks.filter(stories, tracks) { it.tracks }.any { it.level == level }) add("story")
}

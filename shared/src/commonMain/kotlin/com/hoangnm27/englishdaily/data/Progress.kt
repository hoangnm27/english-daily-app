package com.hoangnm27.englishdaily.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Instant

/** The epoch day, in [zone], of a moment given in epoch milliseconds. */
fun epochDayOf(millis: Long, zone: TimeZone = TimeZone.currentSystemDefault()): Long =
    Instant.fromEpochMilliseconds(millis).toLocalDateTime(zone).date.toEpochDays()

/** The first millisecond of epoch day [day] in [zone]. */
fun dayStartMillis(day: Long, zone: TimeZone = TimeZone.currentSystemDefault()): Long =
    LocalDate.fromEpochDays(day).atStartOfDayIn(zone).toEpochMilliseconds()

/** Milliseconds from [now] to the start of the next day in [zone]. */
fun millisToNextDay(now: Long = nowMillis(), zone: TimeZone = TimeZone.currentSystemDefault()): Long =
    dayStartMillis(epochDayOf(now, zone) + 1, zone) - now

/** Today as an epoch day, in the phone's time zone. */
fun today(zone: TimeZone = TimeZone.currentSystemDefault(), now: Long = nowMillis()): Long = epochDayOf(now, zone)

/** How well a word came back: forgotten ("Quên"), hard ("Khó") or easy ("Dễ"). */
enum class Grade { Forgot, Hard, Easy }

/**
 * Spaced repetition exactly as the roadmap video describes it:
 * learn, then review after 3 days, 1 week, 2 weeks, 3 weeks, 1 month.
 * A forgotten card goes back one step (never below step 1) and is due again tomorrow.
 */
object Srs {
    val intervals = listOf(3, 7, 14, 21, 30) // days, for stage 1..5
    const val MASTERED = 6

    fun learnedNow(key: String, topicId: String): CardState =
        CardState(key, topicId, stage = 1, dueDay = today() + intervals[0])

    /** The two-outcome review of before 3.20.0: remembered is [Grade.Easy], forgotten is [Grade.Forgot]. */
    fun review(c: CardState, remembered: Boolean): CardState = review(c, if (remembered) Grade.Easy else Grade.Forgot)

    /**
     * How a card moves after a review. [Grade.Easy] moves it up a step and [Grade.Forgot] back one, exactly as before.
     * [Grade.Hard] keeps the stage and brings the next review forward to half the interval of its stage (at least a day),
     * with no lapse: the learner knew it, but not comfortably. A mastered card is returned unchanged for every grade.
     */
    fun review(c: CardState, grade: Grade): CardState = if (c.stage >= MASTERED) c else when (grade) {
        Grade.Easy -> {
            val next = c.stage + 1
            if (next >= MASTERED) c.copy(stage = MASTERED, dueDay = Long.MAX_VALUE / 2, lastReviewed = nowMillis())
            else c.copy(stage = next, dueDay = today() + intervals[next - 1], lastReviewed = nowMillis())
        }
        Grade.Forgot -> c.copy(stage = maxOf(1, c.stage - 1), dueDay = today() + 1, lapses = c.lapses + 1, lastReviewed = nowMillis())
        Grade.Hard -> c.copy(dueDay = today() + maxOf(1, intervals[c.stage.coerceIn(1, intervals.size) - 1] / 2), lastReviewed = nowMillis())
    }

    fun stageLabel(stage: Int): String = when (stage) {
        0, 1 -> "Mới học"
        2 -> "3 ngày"
        3 -> "1 tuần"
        4 -> "2 tuần"
        5 -> "3 tuần"
        else -> "Đã thuộc"
    }
}

enum class Pillar(val vi: String, val en: String) {
    PRONUNCIATION("Phát âm", "Pronunciation"),
    GRAMMAR("Ngữ pháp", "Grammar"),
    VOCAB("Từ vựng", "Vocabulary"),
    LISTENING("Nghe", "Listening"),
    SPEAKING("Nói", "Speaking"),
}

/** One item of today's plan. route is the navigation route that opens it. */
data class PlanTask(
    val id: String,
    val pillar: Pillar?,
    val title: String,
    val subtitle: String,
    val route: String,
    val minutes: Int,
    val done: Boolean,
    /** A scored lesson that is done but whose best score is under [WEAK_SCORE]: it stays done, the row asks for a review. */
    val weak: Boolean = false,
)

/** A scored lesson whose best score is under this is done but needs another go ("Cần ôn"). */
const val WEAK_SCORE = 50

/** True when [best] (the best score of a finished lesson, null when there is none) is under [WEAK_SCORE]. */
fun isWeakScore(best: Int?): Boolean = best != null && best < WEAK_SCORE

data class Stats(
    val streak: Int,
    val totalXp: Int,
    val todayXp: Int,
    val daysLearned: Int,
    /** Today already counts toward the streak. */
    val todayCounts: Boolean = false,
) {
    /** The streak is counted over the latest [ProgressRepository.STATS_DAYS] days, so a longer one reads "400+". */
    val streakCapped: Boolean get() = streak >= ProgressRepository.STATS_DAYS
    val streakText: String get() = if (streakCapped) "${ProgressRepository.STATS_DAYS}+" else "$streak"
}

/** Sounds a learner works on each day. */
const val SOUNDS_PER_DAY = 3

/**
 * The next [SOUNDS_PER_DAY] IPA sounds not yet finished ([doneIds] holds lesson ids, so a sound is done when
 * "ipa:<id>" is in it). Empty from B2: the roadmap then moves on to intonation. Used by the daily plan and by the IPA list.
 */
fun nextSounds(ipa: List<IpaSound>, doneIds: Set<String>, level: String): List<IpaSound> =
    if (Cefr.rank(level) >= Cefr.rank("B2")) emptyList() else ipa.filter { "ipa:${it.id}" !in doneIds }.take(SOUNDS_PER_DAY)

class ProgressRepository(
    private val dao: AppDao,
    private val content: ContentRepository,
    private val prefs: Prefs,
) {

    val lessons: Flow<List<LessonDone>> = dao.lessons()
    val todayLog: Flow<DayLog?> get() = dao.dayFlow(today())
    val dueCount: Flow<Int> get() = dao.dueCount(today())
    val recentDays: Flow<List<DayLog>> = dao.recentDays(60)
    val errors = dao.errors()
    val tests = dao.tests()
    val attempts = dao.recentAttempts(200)
    val cardCount = dao.cardCount()
    val strongCards = dao.strongCardCount()
    val allCards = dao.allCards()

    /**
     * The one source of streak, total XP and days learned, read by Home, Tiến bộ, the lesson-complete screen and the
     * widget. The streak comes from the latest [STATS_DAYS] days; total XP and days learned cover all history.
     */
    val stats: Flow<Stats> = combine(dao.recentDays(STATS_DAYS), dao.totalXp(), dao.daysLearned()) { days, xp, learned ->
        statsOf(days, today()).copy(totalXp = xp, daysLearned = learned)
    }

    /** Speech answers with a latency at or after [since] (epoch milliseconds), of the [kinds], oldest first. */
    fun latencySince(since: Long, kinds: List<String> = LATENCY_KINDS): Flow<List<LatencyRow>> = dao.latencySince(since, kinds)

    suspend fun addXp(xp: Int, taskId: String? = null) {
        val d = dao.day(today()) ?: DayLog(today())
        val tasks = d.tasks.split(",").filter { it.isNotBlank() }.toMutableSet()
        if (taskId != null) tasks += taskId
        dao.upsertDay(d.copy(xp = d.xp + xp, tasks = tasks.joinToString(",")))
    }

    suspend fun addSeconds(sec: Int) {
        if (sec <= 0) return
        val d = dao.day(today()) ?: DayLog(today())
        dao.upsertDay(d.copy(seconds = d.seconds + sec))
    }

    suspend fun saveCheck(score: Int, detail: String) {
        val d = dao.day(today()) ?: DayLog(today())
        val tasks = (d.tasks.split(",").filter { it.isNotBlank() } + "check").toSet()
        dao.upsertDay(d.copy(checkScore = score, checkDetail = detail, xp = d.xp + 15, tasks = tasks.joinToString(",")))
    }

    suspend fun completeLesson(id: String, kind: String, score: Int, xp: Int = 10, taskId: String? = null) {
        val old = dao.lesson(id)
        dao.upsertLesson(
            LessonDone(
                id = id, kind = kind,
                bestScore = maxOf(score, old?.bestScore ?: 0),
                lastScore = score,
                count = (old?.count ?: 0) + 1,
                completedAt = nowMillis(),
            )
        )
        addXp(xp, taskId)
    }

    // ---------- vocabulary / SRS ----------

    suspend fun learnWord(topicId: String, word: String) {
        val key = content.wordKey(topicId, word)
        if (dao.card(key) == null) dao.upsertCard(Srs.learnedNow(key, topicId))
    }

    suspend fun reviewWord(key: String, remembered: Boolean) = reviewWord(key, if (remembered) Grade.Easy else Grade.Forgot)

    suspend fun reviewWord(key: String, grade: Grade) {
        val c = dao.card(key) ?: return
        dao.upsertCard(Srs.review(c, grade))
    }

    suspend fun dueCards(limit: Int = 30) = dao.dueCards(today(), limit)

    /** Next words never studied, in course order, from the first topic that still has new words. */
    suspend fun newWords(n: Int): Pair<VocabTopic, List<Word>>? {
        // Topics at the learner's level and above come first; lower-level topics only when those run out.
        val p = prefs.profile.first()
        val r = Cefr.rank(p.level)
        val topics = Tracks.filter(content.vocab, p.tracks) { it.tracks }
        val ordered = topics.filter { Cefr.rank(it.level) >= r } + topics.filter { Cefr.rank(it.level) < r }
        for (t in ordered) {
            val known = dao.cardsOfTopic(t.id).map { it.key }.toSet()
            val fresh = t.words.filter { content.wordKey(t.id, it.word) !in known }
            if (fresh.isNotEmpty()) return t to fresh.take(n)
        }
        return null
    }

    suspend fun topicCards(topicId: String) = dao.cardsOfTopic(topicId)

    suspend fun lessonsNowIds(): Set<String> = dao.lessonsNow().map { it.id }.toSet()

    // ---------- errors / speech / tests ----------

    suspend fun logError(source: String, wrong: String, correct: String, noteVi: String = "") {
        if (wrong.isBlank() || wrong.equals(correct, true)) return
        dao.insertError(ErrorNote(source = source, wrong = wrong.take(200), correct = correct.take(200), noteVi = noteVi.take(200)))
    }

    suspend fun errorsToReview(n: Int) = dao.errorsToReview(n)
    suspend fun markErrorReviewed(e: ErrorNote) = dao.upsertError(e.copy(reviews = e.reviews + 1))
    suspend fun deleteError(id: Long) = dao.deleteError(id)
    /** Puts a deleted note back as it was (same id, counters and date): the undo of a delete. */
    suspend fun restoreError(e: ErrorNote) = dao.upsertError(e)

    suspend fun logSpeech(kind: String, target: String, heard: String, score: Int, latencyMs: Long) =
        dao.insertAttempt(SpeechAttempt(kind = kind, target = target, heard = heard, score = score, latencyMs = latencyMs))

    /** Every speech attempt at or after [since] (epoch milliseconds), newest first. */
    fun attemptsSince(since: Long): Flow<List<SpeechAttempt>> = dao.attemptsSince(since)

    suspend fun saveTest(t: LevelTest) = dao.insertTest(t)
    suspend fun lastTest() = dao.lastTest()

    // ---------- daily plan ----------

    /**
     * Today's plan follows the roadmap of the video, every day touching each pillar:
     * pronunciation first (IPA, then shadowing for intonation), grammar, vocabulary with
     * spaced repetition, listening by dictation, and speaking reflexes; then the daily check.
     */
    /**
     * Share of the learner's current level already finished (grammar, listening, role-plays, stories),
     * and the next level. Home suggests a level-up test from 80%.
     */
    fun levelProgress(): Flow<Triple<String, Int, String?>> = combine(lessons, prefs.profile) { done, p ->
        val ids = done.map { it.id }.toSet()
        val lv = p.level
        // Only the learner's tracks count, so a nurse does not need the QA role-plays to level up.
        val items = content.grammar.filter { it.level == lv }.map { it.id } +
            Tracks.filter(content.listening, p.tracks) { it.tracks }.filter { it.level == lv }.map { it.id } +
            Tracks.filter(content.speaking.roleplays, p.tracks) { it.tracks }.filter { it.level == lv }.map { it.id } +
            Tracks.filter(content.speaking.stories, p.tracks) { it.tracks }.filter { it.level == lv }.map { it.id }
        val pct = if (items.isEmpty()) 0 else items.count { it in ids } * 100 / items.size
        Triple(lv, pct, Cefr.next(lv))
    }.flowOn(Dispatchers.Default)

    fun plan(): Flow<List<PlanTask>> = combine(lessons, todayLog, dueCount, prefs.profile) { done, log, due, profile ->
        val ids = done.map { it.id }.toSet()
        val bestOf = done.associate { it.id to it.bestScore }
        // A scored task that is done today is weak when the lesson finished with a best score under WEAK_SCORE.
        fun weak(taskDone: Boolean, lessonId: String?) = taskDone && lessonId != null && isWeakScore(bestOf[lessonId])
        val todayTasks = log?.tasks?.split(",")?.toSet() ?: emptySet()
        val list = mutableListOf<PlanTask>()
        // A lesson finished today stays on today's plan (ticked) instead of rolling over to the next one.
        val todayIds = done.filter { epochDayOf(it.completedAt) == today() }.map { it.id }.toSet()
        // Next unfinished item; once the task is ticked today, keep showing the item finished today.
        // Level-aware: start at the learner's level, move up when it runs out, fall back to lower levels last.
        val cur = Cefr.rank(profile.level)
        val tracks = profile.tracks
        fun <T> pick(items: List<T>, task: String, id: (T) -> String, level: (T) -> String): T? =
            (if (task in todayTasks) items.lastOrNull { id(it) in todayIds } else null)
                ?: items.firstOrNull { id(it) !in ids && Cefr.rank(level(it)) >= cur }
                ?: items.firstOrNull { id(it) !in ids }

        // 1. Pronunciation: IPA first (3 sounds a day), shadowing once all sounds are seen
        // IPA comes first for A1-B1, as the video says; from B2 the learner goes straight to intonation work.
        val nextSounds = nextSounds(content.ipa, ids, profile.level)
        if (nextSounds.isNotEmpty()) {
            list += PlanTask(
                "pron", Pillar.PRONUNCIATION, "Phát âm: ${nextSounds.joinToString("  ") { "/${it.symbol}/" }}",
                "IPA 44 âm - nghe mẫu, nói, thu âm so sánh", "ipa/${nextSounds.first().id}", 5, "pron" in todayTasks,
            )
        } else {
            val sets = Tracks.filter(content.shadowing, tracks) { it.tracks }
            val s = pick(sets, "pron", { it.id }) { it.level } ?: sets.random()
            list += PlanTask(
                "pron", Pillar.PRONUNCIATION, "Ngữ điệu: ${s.theme}",
                "Shadowing - nghe 1 câu, dừng, nhại lại y chang", "shadow/${s.id}", 5, "pron" in todayTasks,
                weak("pron" in todayTasks, s.id),
            )
        }
        // 2. Grammar
        pick(content.grammar, "grammar", { it.id }) { it.level }?.let { g ->
            list += PlanTask("grammar", Pillar.GRAMMAR, "Ngữ pháp: ${g.title}", g.titleVi, "grammar/${g.id}", 6, "grammar" in todayTasks, weak("grammar" in todayTasks, g.id))
        }
        // 3. Vocabulary: review due + new words
        list += PlanTask(
            "vocab", Pillar.VOCAB,
            if (due > 0) "Từ vựng: ôn $due từ + học 5 từ mới" else "Từ vựng: học 5 từ mới",
            "Lặp lại ngắt quãng: 3 ngày, 1 tuần, 2 tuần, 3 tuần, 1 tháng", "vocab/session", 6, "vocab" in todayTasks,
        )
        // 4. Listening
        pick(Tracks.filter(content.listening, tracks) { it.tracks }, "listen", { it.id }) { it.level }?.let { u ->
            list += PlanTask("listen", Pillar.LISTENING, "Nghe chép chính tả: ${u.title}", u.titleVi, "listen/${u.id}", 6, "listen" in todayTasks, weak("listen" in todayTasks, u.id))
        }
        // 5. Speaking: roleplay and mini story alternate day by day
        val rp = pick(Tracks.filter(content.speaking.roleplays, tracks) { it.tracks }, "speak", { it.id }) { it.level }
        val st = pick(Tracks.filter(content.speaking.stories, tracks) { it.tracks }, "speak", { it.id }) { it.level }
        val rpToday = rp?.id in todayIds && "speak" in todayTasks
        val stToday = st?.id in todayIds && "speak" in todayTasks
        val speak = if (rpToday) "roleplay/${rp!!.id}" to rp.situation
        else if (stToday) "story/${st!!.id}" to st.title
        else if (today() % 2L == 0L) (rp?.let { "roleplay/${it.id}" to it.situation } ?: st?.let { "story/${it.id}" to it.title })
        else (st?.let { "story/${it.id}" to it.title } ?: rp?.let { "roleplay/${it.id}" to it.situation })
        val (route, title) = speak ?: ("tutor" to "Nói chuyện với AI tutor")
        list += PlanTask("speak", Pillar.SPEAKING, "Nói: $title",
            if (route.startsWith("story")) "Mini story - trả lời thật nhanh" else "Role-play phản xạ bằng giọng nói",
            route, 6, "speak" in todayTasks, weak("speak" in todayTasks, route.substringAfter('/', "").ifEmpty { null }))
        // 6. Daily check
        list += PlanTask("check", null, "Kiểm tra hôm nay", "5 câu - đo trình độ và tốc độ phản xạ", "check", 3, log?.checkScore != null)
        list
    }.flowOn(Dispatchers.Default)

    companion object {
        /**
         * XP that makes a day count toward the streak, when no lesson of the daily plan was finished.
         * Until 3.0 it was 20, so the first lesson of the day (10 XP) did not move the streak.
         */
        const val STREAK_XP = 10

        /** How many day rows the streak is counted over. */
        const val STATS_DAYS = 400

        /** Every kind of speech attempt that records a real reaction latency. */
        val LATENCY_KINDS = listOf("quick", "vien", "roleplay", "story", "check", "tutor", "test")

        /** A day counts when one lesson of the daily plan is finished, or 10 XP were earned in other practice. */
        fun countsForStreak(d: DayLog) = d.tasks.split(",").any { it.isNotBlank() } || d.xp >= STREAK_XP

        fun statsOf(days: List<DayLog>, t: Long): Stats {
            val active = days.filter { countsForStreak(it) }.map { it.day }.toSet()
            var streak = 0
            var d = if (active.contains(t)) t else t - 1
            while (active.contains(d)) { streak++; d-- }
            return Stats(
                streak = streak,
                totalXp = days.sumOf { it.xp },
                todayXp = days.firstOrNull { it.day == t }?.xp ?: 0,
                daysLearned = days.count { it.xp > 0 },
                todayCounts = t in active,
            )
        }
    }
}

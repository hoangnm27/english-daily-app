package com.hoangnm27.englishdaily.ui.screens

import com.hoangnm27.englishdaily.data.CardState
import com.hoangnm27.englishdaily.data.Cefr
import com.hoangnm27.englishdaily.data.GlobalLesson
import com.hoangnm27.englishdaily.data.GrammarLesson
import com.hoangnm27.englishdaily.data.IpaSound
import com.hoangnm27.englishdaily.data.ListeningUnit
import com.hoangnm27.englishdaily.data.MiniStory
import com.hoangnm27.englishdaily.data.Pillar
import com.hoangnm27.englishdaily.data.PlanTask
import com.hoangnm27.englishdaily.data.Roleplay
import com.hoangnm27.englishdaily.data.ShadowSet
import com.hoangnm27.englishdaily.data.Tracks
import com.hoangnm27.englishdaily.data.VocabTopic
import com.hoangnm27.englishdaily.ui.components.LevelFilter

// Pure logic of the Lộ trình tab: what each step counts, which state it is in, and where today's marker goes.

/** How far one step of the roadmap is: [done] of [total] items. */
data class StepCount(val done: Int, val total: Int) {
    operator fun plus(o: StepCount) = StepCount(done + o.done, total + o.total)
}

/** Counts of the roadmap's content for one level filter and the learner's tracks. Step 6 is [roleplay] + [story]. */
data class RoadmapCounts(
    val ipa: StepCount,
    val shadow: StepCount,
    val grammar: StepCount,
    val vocab: StepCount,
    val listening: StepCount,
    val roleplay: StepCount,
    val story: StepCount,
    val global: StepCount,
)

/**
 * What each step counts: the items of [level] (null = every level) that belong to the learner's [tracks], the same
 * filters levelProgress() and plan() use. IPA has no level; vocabulary counts words with a card.
 */
fun roadmapCounts(
    level: String?,
    tracks: Set<String>?,
    lessonIds: Set<String>,
    cards: List<CardState>,
    ipa: List<IpaSound>,
    shadowing: List<ShadowSet>,
    grammar: List<GrammarLesson>,
    vocab: List<VocabTopic>,
    listening: List<ListeningUnit>,
    roleplays: List<Roleplay>,
    stories: List<MiniStory>,
    global: List<GlobalLesson>,
): RoadmapCounts {
    fun ok(l: String) = level == null || l == level
    fun <T> count(items: List<T>, id: (T) -> String) = StepCount(items.count { id(it) in lessonIds }, items.size)
    val topics = Tracks.filter(vocab, tracks) { it.tracks }.filter { ok(it.level) }
    val topicIds = topics.map { it.id }.toSet()
    return RoadmapCounts(
        ipa = StepCount(ipa.count { "ipa:${it.id}" in lessonIds }, ipa.size),
        shadow = count(Tracks.filter(shadowing, tracks) { it.tracks }.filter { ok(it.level) }) { it.id },
        grammar = count(grammar.filter { ok(it.level) }) { it.id },
        vocab = StepCount(cards.count { it.topicId in topicIds }, topics.sumOf { it.words.size }),
        listening = count(Tracks.filter(listening, tracks) { it.tracks }.filter { ok(it.level) }) { it.id },
        roleplay = count(Tracks.filter(roleplays, tracks) { it.tracks }.filter { ok(it.level) }) { it.id },
        story = count(Tracks.filter(stories, tracks) { it.tracks }.filter { ok(it.level) }) { it.id },
        global = count(global.filter { ok(it.level) }) { it.practiceId },
    )
}

/** The state of a step at the learner's own level. A step with no content at the level is [Empty], whatever else is true. */
enum class StepState { Empty, Skipped, Done, Started, NotStarted }

/** The step of the roadmap that a plan task belongs to (1..7), or null for a task with none, like the daily check. */
fun roadmapStepOf(task: PlanTask): Int? = when (task.id) {
    "pron" -> if (task.route.startsWith("ipa")) 1 else 2
    "grammar" -> 3
    "vocab" -> 4
    "listen" -> 5
    "speak" -> 6
    else -> null
}

/** From this level on the learner goes straight to intonation work, so IPA is skipped (the plan does the same). */
const val IPA_SKIPPED_FROM = "B2"

fun stepState(step: Int, c: StepCount, learnerLevel: String): StepState = when {
    c.total == 0 -> StepState.Empty
    step == 1 && Cefr.rank(learnerLevel) >= Cefr.rank(IPA_SKIPPED_FROM) -> StepState.Skipped
    c.done >= c.total -> StepState.Done
    c.done > 0 -> StepState.Started
    else -> StepState.NotStarted
}

/**
 * One step of the path. [state] and [today] are set only when the filter shows the learner's own level; on another
 * level the card has counters only. [today] is today's next unfinished plan task when it belongs to this step.
 */
data class RoadmapStep(
    val n: Int,
    val pillar: Pillar,
    val title: String,
    val benefit: String,
    /** The list route the card opens; step 6 opens a sheet instead and has none. */
    val route: String?,
    val count: StepCount,
    val state: StepState?,
    val today: PlanTask?,
)

data class RoadmapUi(
    val learnerLevel: String,
    val percent: Int,
    val nextLevel: String?,
    val steps: List<RoadmapStep>,
    val roleplay: StepCount,
    val story: StepCount,
    /** Every task of today's plan is done. */
    val planFinished: Boolean,
    /** Every step at the learner's level is Done, Skipped or Empty (false when the filter is on another level). */
    val levelFinished: Boolean,
)

private val titles = listOf("Âm IPA", "Ngữ điệu", "Ngữ pháp", "Từ vựng", "Nghe chép chính tả", "Phản xạ nói", "Giao tiếp quốc tế")
private val benefits = listOf(
    "44 âm, mỗi ngày 3 âm - khoảng 5 phút",
    "Nghe 1 câu, nhại lại y chang - ngữ điệu tự nhiên",
    "Mỗi bài 1 điểm ngữ pháp, 8 câu luyện",
    "5 từ mới mỗi ngày, ôn đúng lúc sắp quên",
    "Nghe và chép 5 bước - tai quen tốc độ thật",
    "Trả lời liên tục, không dịch trong đầu",
    "Hỏi lại, xác nhận, nói đơn giản - người nước nào cũng hiểu",
)
private val pillars = listOf(
    Pillar.PRONUNCIATION, Pillar.PRONUNCIATION, Pillar.GRAMMAR, Pillar.VOCAB, Pillar.LISTENING, Pillar.SPEAKING, Pillar.SPEAKING,
)
private val routes = listOf("ipa", "shadow", "grammar", "vocab", "listen", null, "global")

/**
 * The roadmap, or null while anything is still loading (profile, lessons and cards inside [counts], the plan, the
 * level progress, the filter). Nothing is drawn from partial data, so the first frame never shows "all levels" for a
 * filter that is about to become the learner's level.
 */
fun roadmapUi(
    learnerLevel: String?,
    filter: LevelFilter,
    counts: RoadmapCounts?,
    plan: List<PlanTask>?,
    levelProgress: Triple<String, Int, String?>?,
): RoadmapUi? {
    if (learnerLevel == null || !filter.initialised || counts == null || plan == null || levelProgress == null) return null
    val atOwnLevel = filter.value == learnerLevel
    val next = plan.firstOrNull { !it.done }
    val nextStep = next?.let { roadmapStepOf(it) }
    val perStep = listOf(counts.ipa, counts.shadow, counts.grammar, counts.vocab, counts.listening, counts.roleplay + counts.story, counts.global)
    val steps = perStep.mapIndexed { i, c ->
        val n = i + 1
        RoadmapStep(
            n = n, pillar = pillars[i], title = titles[i], benefit = benefits[i], route = routes[i], count = c,
            state = if (atOwnLevel) stepState(n, c, learnerLevel) else null,
            today = if (atOwnLevel && n == nextStep) next else null,
        )
    }
    val (_, pct, nextLevel) = levelProgress
    return RoadmapUi(
        learnerLevel = learnerLevel, percent = pct, nextLevel = nextLevel, steps = steps,
        roleplay = counts.roleplay, story = counts.story,
        planFinished = plan.isNotEmpty() && plan.all { it.done },
        levelFinished = atOwnLevel && steps.all { it.state == StepState.Done || it.state == StepState.Skipped || it.state == StepState.Empty },
    )
}

/** The line under the level in the header. The highest level wins over "level finished": there is no test to take. */
enum class HeaderNote { Highest, LevelDone, NeedEighty, None }

fun headerNote(ui: RoadmapUi): HeaderNote = when {
    ui.nextLevel == null -> HeaderNote.Highest
    ui.levelFinished -> HeaderNote.LevelDone
    ui.percent < 80 -> HeaderNote.NeedEighty
    else -> HeaderNote.None
}

/** The level-up test button shows from 80%, or when the whole level is done, and never at the highest level. */
fun showsTestButton(ui: RoadmapUi): Boolean = ui.nextLevel != null && (ui.percent >= 80 || ui.levelFinished)

/** The header's title: "Lên A2: 6%" while there is a next level, "C1: 100%" at the top. No arrow, so nothing is read oddly aloud. */
fun roadmapHeaderTitle(level: String, next: String?, percent: Int): String =
    if (next != null) "Lên $next: $percent%" else "$level: $percent%"

/** One sentence for the whole header row: "Cấp A1, đã xong 34%, tiếp theo A2, xong 80% để làm bài kiểm tra lên cấp". */
fun headerDescription(ui: RoadmapUi): String = buildString {
    append("Cấp ${ui.learnerLevel}, đã xong ${ui.percent}%")
    ui.nextLevel?.let { append(", tiếp theo $it") }
    when (headerNote(ui)) {
        HeaderNote.Highest -> append(", cấp cao nhất")
        HeaderNote.LevelDone -> append(", đã xong lộ trình ${ui.learnerLevel}")
        HeaderNote.NeedEighty -> append(", xong 80% để làm bài kiểm tra lên cấp")
        HeaderNote.None -> {}
    }
    if (ui.planFinished) append(", xong bài hôm nay")
}

/** Spoken form of a step for a screen reader: "Bước 3, Ngữ pháp, đang học, 4 trên 20 bài, hôm nay". */
fun stepDescription(s: RoadmapStep): String = buildString {
    append("Bước ${s.n}, ${s.title}")
    val state = s.state
    if (s.count.total == 0) append(", chưa có bài")
    else {
        if (state != null) append(", ").append(when (state) {
            StepState.Empty -> "chưa có bài"
            StepState.Skipped -> "bỏ qua"
            StepState.Done -> "xong"
            StepState.Started -> "đang học"
            StepState.NotStarted -> "chưa bắt đầu"
        })
        val unit = when (s.n) { 1 -> "âm"; 4 -> "từ"; else -> "bài" }
        if (s.count.done > 0 || state != StepState.NotStarted) append(", ${s.count.done} trên ${s.count.total} $unit")
    }
    if (s.today != null) append(", hôm nay")
}

/**
 * The sources of each step for the "Nguồn học" sheet, with the book of the filtered level. The books are suggestions of
 * the original video; the app's lessons are written separately.
 */
fun roadmapCredits(level: String?): List<Pair<String, String>> {
    val low = level == "A1" || level == "A2"
    val grammar = when (level) {
        "A1", "A2" -> "Essential Grammar in Use (sách gợi ý trong video gốc)"
        "B1", "B2" -> "English Grammar in Use (Intermediate)"
        "C1" -> "Advanced Grammar in Use"
        else -> "Essential -> Intermediate -> Advanced Grammar in Use"
    }
    val vocab = when (level) {
        "A1", "A2" -> "English Vocabulary in Use Elementary (sách gợi ý trong video gốc)"
        "B1" -> "Vocabulary in Use Pre-intermediate & Intermediate"
        "B2" -> "Vocabulary in Use Upper-intermediate"
        "C1" -> "Vocabulary in Use Advanced"
        else -> "Vocabulary in Use Elementary -> Advanced"
    } + " + lặp lại ngắt quãng"
    val listen = when (level) {
        "A1", "A2" -> "Tactics for Listening Basic (sách gợi ý trong video gốc)"
        "B1" -> "Tactics for Listening Developing"
        "B2" -> "Tactics for Listening Expanding"
        "C1" -> "Họp, bài nói, podcast - BBC Learning English"
        else -> "Tactics for Listening Basic -> Developing -> Expanding"
    } + " - chép chính tả 5 bước"
    val shadow = if (low) "English Singsing - nghe 1 câu, dừng, nhại lại y chang"
        else "Singsing (A1-A2), Rachel's English (B1-C1) - nghe, dừng, nhại lại"
    return listOf(
        titles[0] to "Rachel's English (Mỹ) / English with Lucy (Anh) - mọi cấp",
        titles[1] to shadow,
        titles[2] to grammar,
        titles[3] to vocab,
        titles[4] to listen,
        titles[5] to "Mini story kiểu A.J. Hoge (sách gợi ý trong video gốc) + role-play công việc",
        titles[6] to "Hỏi lại, xác nhận, nói đơn giản, nghe nhiều giọng - nội dung viết riêng theo lộ trình trong video",
    )
}

package com.hoangnm27.englishdaily.ui.screens

import androidx.compose.runtime.saveable.Saver
import com.hoangnm27.englishdaily.data.LevelTest
import com.hoangnm27.englishdaily.data.PlacementFile
import com.hoangnm27.englishdaily.data.PlacementQ

enum class TestPhase { Answering, Saving, Saved }

/**
 * Everything a placement or weekly test needs to continue after Android restarted the process: which questions, which
 * speaking prompts, what the learner answered and where saving stands. The weekly test shuffles its questions and
 * prompts, so both lists are kept in order here and never drawn again.
 *
 * [results] has one entry per step passed: for a question 1 (right) or 0 (wrong or skipped), for a speaking step its
 * 0..100 score. The step the learner sees is `results.size`.
 */
data class TestProgress(
    val questionIds: List<String>,
    val promptTexts: List<String>,
    val results: List<Int> = emptyList(),
    val phase: TestPhase = TestPhase.Answering,
    val startedAt: Long,
) {
    val idx: Int get() = results.size
    val total: Int get() = questionIds.size + promptTexts.size
    val inQuestions: Boolean get() = idx < questionIds.size
    val finished: Boolean get() = idx >= total

    fun answer(right: Boolean) = if (finished) this else copy(results = results + (if (right) 1 else 0))
    fun skip() = if (finished) this else copy(results = results + 0)
    fun speak(score: Int) = if (finished) this else copy(results = results + score.coerceIn(0, 100))

    /** One step back: drops the last result (also after a skip). From the first step it changes nothing. */
    fun back() = if (results.isEmpty()) this else copy(results = results.dropLast(1), phase = TestPhase.Answering)

    fun withPhase(p: TestPhase) = copy(phase = p)

    /** Ids of the questions answered right. */
    fun correctIds(): Set<String> = questionIds.filterIndexed { i, _ -> results.getOrNull(i) == 1 }.toSet()

    /** The scores of the speaking steps passed so far. */
    fun speakScores(): List<Int> = results.drop(questionIds.size)

    /** Plain lists of strings, numbers and one long: what Android's saved instance state can hold. */
    fun toSaveable(): List<Any> = listOf(ArrayList(questionIds), ArrayList(promptTexts), ArrayList(results), phase.name, startedAt)

    companion object {
        @Suppress("UNCHECKED_CAST")
        fun fromSaveable(l: List<Any>): TestProgress = TestProgress(
            questionIds = (l[0] as List<String>).toList(),
            promptTexts = (l[1] as List<String>).toList(),
            results = (l[2] as List<Int>).toList(),
            phase = TestPhase.valueOf(l[3] as String),
            startedAt = l[4] as Long,
        )

        val Saver: Saver<TestProgress, Any> = Saver(save = { it.toSaveable() }, restore = { fromSaveable(it as List<Any>) })

        /**
         * A new test. The placement test is the fixed list; the weekly test takes two questions of each skill and level, shuffled,
         * and two random prompts. [now] stamps [startedAt].
         */
        fun start(kind: String, placement: PlacementFile, now: Long, random: kotlin.random.Random = kotlin.random.Random): TestProgress {
            val qs: List<PlacementQ> =
                if (kind == "placement") placement.questions
                else placement.questions.groupBy { it.skill }
                    .flatMap { (_, l) -> l.groupBy { it.level }.flatMap { (_, x) -> x.shuffled(random).take(2) } }
                    .shuffled(random)
            val prompts =
                if (kind == "placement") placement.speaking.groupBy { it.level }.map { it.value.first() }
                else placement.speaking.shuffled(random).take(2)
            return TestProgress(qs.map { it.id }, prompts.map { it.prompt }, startedAt = now)
        }
    }
}

/**
 * Whether finishing must write the test row and the 30 XP: only when no test of this [kind] was saved since
 * [startedAt]. A restored result screen (process death after the row was written) therefore never saves twice.
 */
fun shouldPersist(tests: List<LevelTest>, kind: String, startedAt: Long): Boolean =
    tests.none { it.kind == kind && it.at >= startedAt }

package com.hoangnm27.englishdaily.ui

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally

/**
 * How a screen change moves (docs/plans/v3.18.0-lists-motion.md). Chosen by [transitionKind], so the enter and the exit of
 * one change always agree.
 */
enum class TransitionKind {
    /** Both screens are tabs: a 200 ms cross-fade. */
    TabFade,
    /** Into a screen: a 300 ms horizontal slide with a fade. */
    Push,
    /** Back out of a screen: the same slide the other way. */
    Pop,
    /** Reduce motion: a 150 ms cross-fade, whatever the screens. */
    Fade,
    /** To the next lesson of the plan: a fade, so the finished lesson does not slide away. */
    NextLesson,
}

const val TAB_FADE_MS = 200
const val SLIDE_MS = 300
const val REDUCED_FADE_MS = 150
const val NEXT_LESSON_FADE_MS = 200

/**
 * The kind of change from the screen at route [from] to the one at [to]. [isPop] is true for a back navigation,
 * [nextLesson] for a change to or from the lesson the last "next lesson" opened ([isNextLesson]), [reduce] when the
 * system asks for less motion.
 */
fun transitionKind(from: String?, to: String?, isPop: Boolean, nextLesson: Boolean, reduce: Boolean): TransitionKind = when {
    reduce -> TransitionKind.Fade
    nextLesson -> TransitionKind.NextLesson
    from in tabRoutes && to in tabRoutes -> TransitionKind.TabFade
    isPop -> TransitionKind.Pop
    else -> TransitionKind.Push
}

/**
 * Whether a change involves the entry the last "next lesson" created ([recorded], null before the first one). The
 * id is never cleared, only replaced by the next one, so the enter and the exit lambdas of one change agree.
 */
fun isNextLesson(initialId: String?, targetId: String?, recorded: String?): Boolean =
    recorded != null && (initialId == recorded || targetId == recorded)

/** The back-stack entry that "next lesson" created last. Not state: only the transition lambdas read it. */
class NavMotion {
    var nextLessonEntryId: String? = null

    companion object {
        /** Keeps the id across a rotation or a process restart; "" stands for none. */
        val Saver: androidx.compose.runtime.saveable.Saver<NavMotion, String> = androidx.compose.runtime.saveable.Saver(
            save = { it.nextLessonEntryId.orEmpty() },
            restore = { id -> NavMotion().also { m -> m.nextLessonEntryId = id.ifEmpty { null } } },
        )
    }
}

fun enterFor(kind: TransitionKind): EnterTransition = when (kind) {
    TransitionKind.TabFade -> fadeIn(tween(TAB_FADE_MS))
    TransitionKind.Push -> slideInHorizontally(tween(SLIDE_MS)) { it } + fadeIn(tween(SLIDE_MS))
    TransitionKind.Pop -> slideInHorizontally(tween(SLIDE_MS)) { -it / 4 } + fadeIn(tween(SLIDE_MS))
    TransitionKind.Fade -> fadeIn(tween(REDUCED_FADE_MS))
    TransitionKind.NextLesson -> fadeIn(tween(NEXT_LESSON_FADE_MS))
}

fun exitFor(kind: TransitionKind): ExitTransition = when (kind) {
    TransitionKind.TabFade -> fadeOut(tween(TAB_FADE_MS))
    TransitionKind.Push -> slideOutHorizontally(tween(SLIDE_MS)) { -it / 4 } + fadeOut(tween(SLIDE_MS))
    TransitionKind.Pop -> slideOutHorizontally(tween(SLIDE_MS)) { it } + fadeOut(tween(SLIDE_MS))
    TransitionKind.Fade -> fadeOut(tween(REDUCED_FADE_MS))
    TransitionKind.NextLesson -> fadeOut(tween(NEXT_LESSON_FADE_MS))
}

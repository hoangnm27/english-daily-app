package com.hoangnm27.englishdaily.ui.screens

import com.hoangnm27.englishdaily.data.Persona

// Small pure rules of the practice screens (v3.20.0): friendly AI errors, the email outcome, Global's default level,
// the undo of "hide this phrase" and the persona badges.

/** Why an AI call produced no text. */
enum class AiErrorKind { Failed, Empty }

/** What the learner reads when the on-device AI gave no answer. The exception itself goes to the log, never to the screen. */
fun aiErrorText(kind: AiErrorKind = AiErrorKind.Failed): String = when (kind) {
    AiErrorKind.Failed -> "AI chưa trả lời được lúc này. Thử lại sau ít phút."
    AiErrorKind.Empty -> "AI chưa có góp ý cho bài này. Thử lại sau ít phút."
}

/** A draft that passes this many of the five checks is saved without asking. */
const val EMAIL_PASS = 4

/** What a finished email scores: 100 when [passed] reaches [EMAIL_PASS]; 60 when the learner says it is done; else nothing yet. */
fun emailOutcome(passed: Int, confirmed: Boolean): Int? = when {
    passed >= EMAIL_PASS -> 100
    confirmed -> 60
    else -> null
}

/** "Còn thiếu: ..." from the checklist, or null when nothing is missing. */
fun emailMissing(checks: List<Pair<Boolean, String>>): String? =
    checks.filter { !it.first }.map { it.second }.takeIf { it.isNotEmpty() }?.let { "Còn thiếu: " + it.joinToString("; ") }

/**
 * Global's starting level: the learner's own when that level has lessons, otherwise null (all levels). Global has no A1
 * lesson, so a plain level default would open an empty list at A1; this switches by itself once A1 content exists.
 */
fun defaultLevel(level: String, counts: Map<String, Int>): String? = level.takeIf { (counts[it] ?: 0) > 0 }

/**
 * The hide of Vi-En phrases that can still be undone. Only the newest hide is pending: hiding another phrase commits the
 * earlier one at that moment, and undo drops the pending one without a write.
 */
data class PendingHide<T : Any>(val pending: T? = null) {
    /** Hides [item]; returns the new state and the item that must be written to the database now (the earlier pending one). */
    fun hide(item: T): Pair<PendingHide<T>, T?> = PendingHide(item) to pending
    /** Undo: nothing is written, the phrase is back. */
    fun undo(): PendingHide<T> = PendingHide(null)
    /** The snackbar closed, or the learner pressed "Tiếp": returns the phrase to write now, if any. */
    fun commit(): Pair<PendingHide<T>, T?> = PendingHide<T>(null) to pending
}

/** The flag of a persona by its id, as Unicode code points (regional indicator pairs): Anh, Pakistan, An Do, Uc, Nigeria, My. */
val personaFlagCodes: Map<String, List<Int>> = mapOf(
    "p_uk" to listOf(0x1F1EC, 0x1F1E7),
    "p_pk" to listOf(0x1F1F5, 0x1F1F0),
    "p_in" to listOf(0x1F1EE, 0x1F1F3),
    "p_au" to listOf(0x1F1E6, 0x1F1FA),
    "p_ng" to listOf(0x1F1F3, 0x1F1EC),
    "p_us" to listOf(0x1F1FA, 0x1F1F8),
)

/** The row of a persona for a screen reader: "<tên>, <nước>, <n> trên <m> bài". */
fun personaRowText(p: Persona, done: Int, total: Int): String = "${p.nameEn}, ${p.countryVi}, $done trên $total bài"

/** The flag emoji of persona [id], or an empty string for an id without one. */
fun personaFlag(id: String): String = personaFlagCodes[id].orEmpty().joinToString("") { cp ->
    val v = cp - 0x10000
    charArrayOf((0xD800 + (v shr 10)).toChar(), (0xDC00 + (v and 0x3FF)).toChar()).concatToString()
}

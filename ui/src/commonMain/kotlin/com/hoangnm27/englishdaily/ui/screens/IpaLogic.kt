package com.hoangnm27.englishdaily.ui.screens

import com.hoangnm27.englishdaily.data.IpaSound

/** The Vietnamese name of an IPA group. */
fun groupVi(g: String) = when (g) {
    "short_vowel" -> "Nguyên âm ngắn"
    "long_vowel" -> "Nguyên âm dài"
    "diphthong" -> "Nguyên âm đôi"
    else -> "Phụ âm"
}

/** The IPA lesson ids of the finished sounds are "ipa:<id>". */
fun ipaDone(s: IpaSound, doneIds: Set<String>): Boolean = "ipa:${s.id}" in doneIds

/** How many of the [ipa] sounds are finished. */
fun ipaDoneCount(ipa: List<IpaSound>, doneIds: Set<String>): Int = ipa.count { ipaDone(it, doneIds) }

/**
 * What a screen reader says for a sound tile: the example word, the group, and the state, e.g.
 * "see, nhóm nguyên âm dài, đã xong". A symbol alone ("i:") is not speakable, and the content has no spoken name for
 * a sound. A null [done] is progress that has not loaded yet: the state is left out.
 */
fun ipaTileDescription(s: IpaSound, done: Boolean?, today: Boolean): String =
    "${s.examples.firstOrNull().orEmpty()}, nhóm ${groupVi(s.group).lowercase()}" +
        (if (done == null) "" else if (done) ", đã xong" else ", chưa học") + (if (today) ", học hôm nay" else "")

/** The header's ring text and spoken form. */
fun ipaRingText(done: Int, total: Int) = "$done / $total"
fun ipaRingDescription(done: Int, total: Int) = "$done trên $total âm đã xong"

const val IPA_B2_NOTE = "Từ B2 lộ trình chuyển sang ngữ điệu - ôn âm tùy ý"
const val IPA_DAILY_NOTE = "Mỗi ngày 3 âm. Âm có nhãn Hôm nay là bài của bạn."

/**
 * The words of an IPA tip, each with the space that follows it (the last one without), so they can be laid out one by one
 * and still read as the tip when put back together. An IPA token like "/ɪ/" holds no space, so it is always one piece.
 */
fun ipaTipPieces(tip: String): List<String> {
    val words = tip.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
    return words.mapIndexed { i, w -> if (i < words.lastIndex) "$w " else w }
}

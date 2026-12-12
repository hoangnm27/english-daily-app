package com.hoangnm27.englishdaily.pron

/**
 * Word -> expected phones, from the CMU Pronouncing Dictionary (BSD-2, notice in assets/pron).
 * Stress digits are removed: the phoneme model's classes are merged across stress anyway.
 *
 * Only the raw text of each entry is kept in memory and split on demand, so loading the 135k entries
 * stays cheap.
 */
class Lexicon private constructor(private val entries: Map<String, List<String>>) {

    /** All pronunciations of [word] (lower case), most common first; empty when the word is unknown. */
    fun lookup(word: String): List<List<String>> = entries[word.lowercase()].orEmpty().map { line ->
        line.split(' ').filter { it.isNotEmpty() }.map { it.trimEnd('0', '1', '2') }
    }

    /** Like [lookup] but keeps the stress digits (AH0, AH1), for display: unstressed AH is shown as schwa. */
    fun lookupStressed(word: String): List<List<String>> = entries[word.lowercase()].orEmpty().map { line ->
        line.split(' ').filter { it.isNotEmpty() }
    }

    fun contains(word: String) = entries.containsKey(word.lowercase())

    val size get() = entries.size

    companion object {
        /** Splits a sentence into dictionary words: letters and inner apostrophes, lower case. */
        fun words(text: String): List<String> = Regex("[A-Za-z]+(?:'[A-Za-z]+)*").findAll(text)
            .map { it.value.lowercase() }.toList()

        /** Reads "word PH ON ES" lines; "word(2) ..." lines add another pronunciation of the same word. */
        fun parse(lines: Sequence<String>): Lexicon {
            val map = HashMap<String, MutableList<String>>(140_000)
            lines.forEach { raw ->
                val sp = raw.indexOf(' ')
                if (sp <= 0 || raw.startsWith(";;;")) return@forEach
                var w = raw.substring(0, sp)
                val paren = w.indexOf('(')
                if (paren > 0) w = w.substring(0, paren)
                map.getOrPut(w) { ArrayList(1) } += raw.substring(sp + 1).trim()
            }
            return Lexicon(map)
        }
    }
}

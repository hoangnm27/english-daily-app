package com.hoangnm27.englishdaily.data

import kotlinx.serialization.Serializable

/** Kids' content: assets/kids/kids.json (tools/build_kids_content.py) and stories.json (tools/build_kids_stories.py). */
@Serializable
data class KidWord(val en: String, val vi: String, val emoji: String)

@Serializable
data class KidTopic(val id: String, val titleVi: String, val icon: String, val bands: List<String>, val words: List<KidWord>)

@Serializable
data class KidRhyme(val id: String, val title: String, val icon: String, val bands: List<String>, val lines: List<String>)

@Serializable
data class KidExample(val word: String, val emoji: String)

@Serializable
data class KidSound(val grapheme: String, val examples: List<KidExample>)

@Serializable
data class KidPhase(val phase: String, val bands: List<String>, val sounds: List<KidSound>)

@Serializable
data class KidSightList(val list: String, val words: List<String>)

@Serializable
data class KidPhrase(val en: String, val vi: String, val emoji: String, val bands: List<String>)

@Serializable
data class KidsPack(
    val words: List<KidTopic>,
    val rhymes: List<KidRhyme>,
    val phonics: List<KidPhase>,
    val blend: List<List<String>>,
    val sight: List<KidSightList>,
    val phrases: List<KidPhrase>,
    val stickers: List<String>,
    val avatars: List<String>,
)

/** A picture book: page images are kids/stories/<id>/<nn>.webp, 00 = cover, page i = i + 1. */
@Serializable
data class KidStory(
    val id: String,
    val title: String,
    val band: String,
    val pages: List<String>,
    val author: String,
    val illustrator: String,
    val license: String,
    val source: String,
    val words: Int,
)

@Serializable
data class KidStoriesFile(val stories: List<KidStory>)

class KidsContent(val pack: KidsPack, val stories: List<KidStory>) {
    fun topics(band: String) = pack.words.filter { band in it.bands }
    fun rhymes(band: String) = pack.rhymes.filter { band in it.bands }
    fun phonics(band: String) = pack.phonics.filter { band in it.bands }
    fun phrases(band: String) = pack.phrases.filter { band in it.bands }
    fun stories(band: String) = stories.filter { it.band == band }
}

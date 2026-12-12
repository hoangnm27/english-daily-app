package com.hoangnm27.englishdaily.data

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonPrimitive

// ---------- CEFR levels ----------

/** The five course levels, in order. Content items carry one of these in their level field. */
object Cefr {
    val levels = listOf("A1", "A2", "B1", "B2", "C1")
    fun rank(level: String): Int = levels.indexOf(level).coerceAtLeast(0)
    fun next(level: String): String? = levels.getOrNull(rank(level) + 1)
}

// ---------- Sources (the resources named in the roadmap video) ----------

@Serializable
data class SourceLink(
    val id: String,
    val pillar: String,
    val title: String,
    val author: String,
    val kind: String, // youtube_playlist | youtube_channel | book | website
    val url: String,
    val noteVi: String,
    val free: Boolean,
)

@Serializable
data class SourcesFile(val sources: List<SourceLink>)

// ---------- Pronunciation (IPA 44 sounds) ----------

@Serializable
data class IpaSound(
    val id: String,
    val symbol: String,
    val group: String, // short_vowel | long_vowel | diphthong | consonant
    val examples: List<String>,
    val tipVi: String,
    val pairs: List<List<String>> = emptyList(),
    val videoUs: String = "",
    val videoUk: String = "",
)

@Serializable
data class IpaFile(val sounds: List<IpaSound>)

// ---------- Grammar ----------

@Serializable
data class Example(val en: String, val vi: String)

@Serializable
data class Exercise(
    val type: String, // mcq | fill | order
    val prompt: String = "",
    val options: List<String> = emptyList(),
    val answer: kotlinx.serialization.json.JsonElement,
    val words: List<String> = emptyList(),
    val explainVi: String = "",
    val vi: String = "",
) {
    /** All accepted answers, as plain strings. */
    fun accepted(): List<String> = when (answer) {
        is kotlinx.serialization.json.JsonArray -> answer.map { it.jsonPrimitive.content }
        else -> listOf(answer.jsonPrimitive.content)
    }
}

@Serializable
data class GrammarLesson(
    val id: String,
    val title: String,
    val titleVi: String,
    val level: String,
    val unitRef: String = "",   // the book this lesson follows
    val explanationVi: String,
    val examples: List<Example>,
    val exercises: List<Exercise>,
)

@Serializable
data class GrammarFile(val lessons: List<GrammarLesson>)

// ---------- Vocabulary ----------

@Serializable
data class Word(
    val word: String,
    val pos: String,
    val vi: String,
    val example: String,
    val exampleVi: String = "",
    val ipa: String = "",
)

@Serializable
data class VocabTopic(
    val id: String,
    val title: String,
    val titleVi: String,
    val level: String,
    val words: List<Word>,
    val tracks: List<String> = emptyList(),
)

@Serializable
data class VocabFile(val topics: List<VocabTopic>)

// ---------- Listening (dictation) ----------

@Serializable
data class Mcq(val q: String, val options: List<String>, val answer: String)

@Serializable
data class ListeningUnit(
    val id: String,
    val title: String,
    val titleVi: String,
    val level: String,
    val sentences: List<String>,
    val questions: List<Mcq>,
    val tracks: List<String> = emptyList(),
)

@Serializable
data class ListeningFile(val units: List<ListeningUnit>)

// ---------- Shadowing ----------

@Serializable
data class ShadowSet(
    val id: String,
    val videoId: String = "",   // English Singsing video; empty for sets that use text-to-speech only
    val level: String = "A1",
    val theme: String,
    val themeVi: String,
    val keyPhrase: String,
    val sentences: List<Example>,
    val tracks: List<String> = emptyList(),
)

@Serializable
data class ShadowFile(val sets: List<ShadowSet>)

// ---------- Speaking ----------

@Serializable
data class Turn(
    val partner: String,
    val hintVi: String,
    val sample: String,
    val keywords: List<String> = emptyList(),
)

@Serializable
data class Roleplay(
    val id: String,
    val situation: String,
    val situationVi: String,
    val category: String,
    val level: String,
    val partnerRole: String,
    val turns: List<Turn>,
    val tracks: List<String> = emptyList(),
)

@Serializable
data class StoryQ(val q: String, val answer: String, val keywords: List<String> = emptyList())

@Serializable
data class MiniStory(
    val id: String,
    val title: String,
    val level: String,
    val story: String,
    val questions: List<StoryQ>,
    val povRetell: String = "",
    val tracks: List<String> = emptyList(),
)

@Serializable
data class QuickQ(val topic: String, val q: String, val level: String = "A2", val tracks: List<String> = emptyList())

@Serializable
data class SpeakingFile(
    val roleplays: List<Roleplay>,
    val stories: List<MiniStory>,
    val quick: List<QuickQ>,
)

// ---------- Global communication (talking with people from many countries) ----------

@Serializable
data class GlobalLesson(
    val id: String,
    val title: String,
    val titleVi: String,
    val level: String,
    val whyVi: String,               // why this skill matters with international speakers
    val tipsVi: List<String> = emptyList(),
    val phrases: List<Example>,      // ready-to-use phrases with Vietnamese meaning
    val practiceId: String = "",     // a role-play (category "global") to practise the phrases
)

@Serializable
data class GlobalFile(val lessons: List<GlobalLesson>)

// ---------- Work email templates ----------

@Serializable
data class EmailTemplate(
    val id: String,
    val title: String,
    val titleVi: String,
    val level: String,
    val situationVi: String,          // when to send it, in Vietnamese
    val subject: String,
    val body: List<String>,           // one paragraph or line per entry, greeting and sign-off included
    val phrases: List<Example>,       // key phrases with Vietnamese meaning
    val tracks: List<String> = emptyList(),
)

@Serializable
data class EmailFile(val emails: List<EmailTemplate>)

// ---------- Phrase bank (Tatoeba English-Vietnamese pairs, CC BY 2.0 FR) ----------

@Serializable
data class Phrase(
    val en: String,
    val vi: String,
    val level: String,
    val topic: String = "other",
    val enId: Long = 0,
    val viId: Long = 0,
    val enAuthor: String = "",
    val viAuthor: String = "",
    val license: String = "CC BY 2.0 FR",
    val audioBy: String = "",        // Tatoeba user who recorded the English sentence, "" = no recording
    val audioLicense: String = "",
)

@Serializable
data class PhraseFile(val source: String = "", val license: String = "", val exported: String = "", val phrases: List<Phrase>)

// ---------- Placement ----------

@Serializable
data class PlacementQ(
    val id: String,
    val skill: String,
    val level: String,
    val prompt: String,
    val audio: String = "",
    val options: List<String>,
    val answer: String,
)

@Serializable
data class SpeakPrompt(val level: String, val prompt: String)

@Serializable
data class PlacementFile(
    val questions: List<PlacementQ>,
    @SerialName("speaking") val speaking: List<SpeakPrompt>,
)

// ---------- Country personas (people the learner meets at work) ----------

@Serializable
data class Persona(
    val id: String,
    val country: String,
    val countryVi: String,
    val voice: String,               // BCP-47 tag of the offline TTS voice to use, e.g. en-GB, en-IN
    val nameEn: String,
    val roleEn: String,
    val level: String,
    val aboutVi: String,
    val traitsVi: List<String> = emptyList(),
    val phrases: List<Example> = emptyList(),
    val roleplayIds: List<String> = emptyList(),
    val systemPrompt: String,
)

@Serializable
data class PersonaFile(val personas: List<Persona>)

// ---------- Many accents (Speech Accent Archive: everyone reads the same paragraph) ----------

@Serializable
data class AccentSpeaker(
    val id: String,
    val file: String,                // asset path, e.g. accent/urdu1.mp3
    val country: String,
    val nativeLanguage: String,
    val city: String = "",
    val gender: String = "",
    val age: Int = 0,
    val englishOnsetAge: Int = 0,
    val learningStyle: String = "",
    val englishResidence: String = "",
    val durationSec: Int = 0,
)

@Serializable
data class AccentFile(val source: String, val license: String, val paragraph: String, val speakers: List<AccentSpeaker>)

/**
 * Loads the bundled course content once, lazily. [readText] returns the UTF-8 text of a bundled file
 * by its path, such as "content/vocab.json"; each platform reads its own app bundle.
 */
class ContentRepository(private val readText: (String) -> String) {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    private inline fun <reified T> load(name: String): T = json.decodeFromString<T>(readText("content/$name"))

    val sources: List<SourceLink> by lazy { load<SourcesFile>("sources.json").sources }
    val ipa: List<IpaSound> by lazy { load<IpaFile>("ipa.json").sounds }
    val grammar: List<GrammarLesson> by lazy { load<GrammarFile>("grammar.json").lessons }
    val vocab: List<VocabTopic> by lazy { load<VocabFile>("vocab.json").topics }
    val listening: List<ListeningUnit> by lazy { load<ListeningFile>("listening.json").units }
    val shadowing: List<ShadowSet> by lazy { load<ShadowFile>("shadowing.json").sets }
    val speaking: SpeakingFile by lazy { load<SpeakingFile>("speaking.json") }
    val placement: PlacementFile by lazy { load<PlacementFile>("placement.json") }
    val global: List<GlobalLesson> by lazy { load<GlobalFile>("global.json").lessons }
    val emails: List<EmailTemplate> by lazy { load<EmailFile>("emails.json").emails }
    val phrasebank: PhraseFile by lazy { load<PhraseFile>("phrasebank.json") }
    val accents: AccentFile by lazy { load<AccentFile>("accents.json") }
    val personas: List<Persona> by lazy { load<PersonaFile>("personas.json").personas }
    val kids: KidsContent by lazy {
        fun <T> kid(name: String, de: kotlinx.serialization.DeserializationStrategy<T>): T =
            json.decodeFromString(de, readText("kids/$name"))
        KidsContent(kid("kids.json", KidsPack.serializer()), kid("stories.json", KidStoriesFile.serializer()).stories)
    }

    fun allWords(): List<Pair<VocabTopic, Word>> = vocab.flatMap { t -> t.words.map { t to it } }
    fun wordKey(topicId: String, word: String) = "$topicId:$word"
    fun findWord(key: String): Pair<VocabTopic, Word>? {
        val (tid, w) = key.split(":", limit = 2).let { it[0] to it.getOrElse(1) { "" } }
        val t = vocab.firstOrNull { it.id == tid } ?: return null
        return t.words.firstOrNull { it.word == w }?.let { t to it }
    }
}

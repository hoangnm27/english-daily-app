package com.hoangnm27.englishdaily.data

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Parses every bundled content file with the app's own models and checks the rules the screens rely on:
 * unique ids, valid CEFR levels, role-plays with turns, links that exist, attribution on every phrase.
 * A content edit that breaks the app fails here instead of on the phone.
 */
class ContentAssetsTest {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }
    private val dir = File("src/main/assets/content")

    private inline fun <reified T> load(name: String): T =
        json.decodeFromString(File(dir, name).readText(Charsets.UTF_8))

    private fun assertUnique(what: String, ids: List<String>) {
        val dupes = ids.groupBy { it }.filter { it.value.size > 1 }.keys
        assertTrue("$what has duplicate ids: $dupes", dupes.isEmpty())
    }

    private fun assertLevels(what: String, levels: List<String>) {
        val bad = levels.filter { it !in Cefr.levels }.distinct()
        assertTrue("$what has invalid levels: $bad", bad.isEmpty())
    }

    @Test fun grammar() {
        val l = load<GrammarFile>("grammar.json").lessons
        assertTrue(l.size >= 100)
        assertUnique("grammar", l.map { it.id })
        assertLevels("grammar", l.map { it.level })
    }

    @Test fun vocab() {
        val t = load<VocabFile>("vocab.json").topics
        assertUnique("vocab", t.map { it.id })
        assertLevels("vocab", t.map { it.level })
    }

    @Test fun listening() {
        val u = load<ListeningFile>("listening.json").units
        assertUnique("listening", u.map { it.id })
        assertLevels("listening", u.map { it.level })
    }

    @Test fun shadowing() {
        val s = load<ShadowFile>("shadowing.json").sets
        assertUnique("shadowing", s.map { it.id })
        assertLevels("shadowing", s.map { it.level })
    }

    @Test fun speaking() {
        val s = load<SpeakingFile>("speaking.json")
        assertUnique("roleplays", s.roleplays.map { it.id })
        assertUnique("stories", s.stories.map { it.id })
        assertLevels("roleplays", s.roleplays.map { it.level })
        assertLevels("quick", s.quick.map { it.level })
        val empty = s.roleplays.filter { it.turns.isEmpty() }.map { it.id }
        assertTrue("role-plays without turns: $empty", empty.isEmpty())
    }

    @Test fun tracksAreKnownIdsAndEveryJobListIsReachable() {
        val sp = load<SpeakingFile>("speaking.json")
        val all = load<VocabFile>("vocab.json").topics.map { it.id to it.tracks } +
            load<ListeningFile>("listening.json").units.map { it.id to it.tracks } +
            load<ShadowFile>("shadowing.json").sets.map { it.id to it.tracks } +
            sp.roleplays.map { it.id to it.tracks } + sp.stories.map { it.id to it.tracks } +
            sp.quick.map { it.topic to it.tracks } +
            load<EmailFile>("emails.json").emails.map { it.id to it.tracks }
        all.forEach { (id, t) -> t.forEach { assertTrue("$id has unknown track $it", it in Tracks.all) } }
        // A learner who picks a job with no content yet still gets a full course from general + work items.
        val nurse = setOf("healthcare")
        assertTrue(load<VocabFile>("vocab.json").topics.count { Tracks.eligible(it.tracks, nurse) } >= 40)
        assertTrue(sp.roleplays.count { Tracks.eligible(it.tracks, nurse) } >= 20)
    }

    @Test fun emails() {
        val e = load<EmailFile>("emails.json").emails
        assertTrue(e.size >= 14)
        assertUnique("emails", e.map { it.id })
        assertLevels("emails", e.map { it.level })
        e.forEach {
            assertTrue("${it.id} body", it.body.size >= 3)
            assertTrue("${it.id} phrases", it.phrases.size >= 3)
            assertTrue("${it.id} subject", it.subject.isNotBlank())
        }
    }

    @Test fun purchasingLearnerGetsACourse() {
        val me = setOf("purchasing", "office")
        val sp = load<SpeakingFile>("speaking.json")
        assertTrue(load<VocabFile>("vocab.json").topics.count { it.tracks.any { t -> t in me } } >= 11)
        assertTrue(load<ListeningFile>("listening.json").units.count { "purchasing" in it.tracks } >= 8)
        assertTrue(sp.roleplays.count { it.category == "purchasing" && "purchasing" in it.tracks } >= 10)
        assertTrue(sp.quick.count { it.topic == "purchasing" } >= 20)
        // Nothing written for IT reaches her.
        assertTrue(sp.roleplays.none { "it" in it.tracks && Tracks.eligible(it.tracks, me) && "work" !in it.tracks })
    }

    @Test fun globalLessonsPointAtRealRoleplays() {
        val lessons = load<GlobalFile>("global.json").lessons
        val roleplays = load<SpeakingFile>("speaking.json").roleplays.map { it.id }.toSet()
        assertUnique("global", lessons.map { it.id })
        assertLevels("global", lessons.map { it.level })
        val missing = lessons.filter { it.practiceId.isNotEmpty() && it.practiceId !in roleplays }.map { it.id }
        assertTrue("global lessons with a missing role-play: $missing", missing.isEmpty())
    }

    @Test fun phraseBankKeepsAttribution() {
        val f = load<PhraseFile>("phrasebank.json")
        assertTrue(f.phrases.size >= 1000)
        assertLevels("phrasebank", f.phrases.map { it.level })
        val noCredit = f.phrases.filter { it.enId <= 0 || it.viId <= 0 || it.enAuthor.isBlank() || it.viAuthor.isBlank() }
        assertEquals("phrases without Tatoeba ids or authors", 0, noCredit.size)
        assertUnique("phrasebank", f.phrases.map { it.enId.toString() })
    }

    @Test fun sourcesAreHttps() {
        val s = load<SourcesFile>("sources.json").sources
        assertUnique("sources", s.map { it.id })
        val bad = s.filter { !it.url.startsWith("https://") }.map { it.id }
        assertTrue("sources without https links: $bad", bad.isEmpty())
    }

    @Test fun placementCoversEveryLevel() {
        val p = load<PlacementFile>("placement.json")
        assertTrue(p.questions.isNotEmpty())
        assertTrue(Cefr.levels.all { lv -> p.questions.any { it.level == lv } })
    }

    @Test fun accentPackFilesExist() {
        val a = load<AccentFile>("accents.json")
        assertTrue(a.speakers.size >= 30)
        assertUnique("accents", a.speakers.map { it.id })
        val missing = a.speakers.filter { !File("src/main/assets/${it.file}").exists() }.map { it.file }
        assertTrue("accent audio missing: $missing", missing.isEmpty())
        assertTrue(a.license.isNotBlank() && a.paragraph.startsWith("Please call Stella"))
    }

    @Test fun recordingsCarryTheirLicence() {
        val bad = load<PhraseFile>("phrasebank.json").phrases.filter { it.audioBy.isNotEmpty() && it.audioLicense.isBlank() }
        assertEquals(0, bad.size)
    }

    @Test fun personasPointAtRealRoleplays() {
        val personas = load<PersonaFile>("personas.json").personas
        val roleplays = load<SpeakingFile>("speaking.json").roleplays.map { it.id }.toSet()
        assertUnique("personas", personas.map { it.id })
        assertLevels("personas", personas.map { it.level })
        val missing = personas.flatMap { p -> p.roleplayIds.filter { it !in roleplays } }
        assertTrue("persona role-plays missing: $missing", missing.isEmpty())
        assertTrue(personas.all { it.voice.startsWith("en-") && it.systemPrompt.isNotBlank() && it.phrases.isNotEmpty() })
    }
}

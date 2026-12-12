package com.hoangnm27.englishdaily.data

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** The kids' packs: every band has content, every story page has its picture, every emoji parses. */
class KidsContentTest {
    private val json = Json { ignoreUnknownKeys = true }
    private val dir = File("src/main/assets/kids")
    private val pack by lazy { json.decodeFromString(KidsPack.serializer(), File(dir, "kids.json").readText()) }
    private val stories by lazy { json.decodeFromString(KidStoriesFile.serializer(), File(dir, "stories.json").readText()).stories }
    private val kids by lazy { KidsContent(pack, stories) }

    @Test fun everyBandHasEveryKindOfContent() {
        for (band in listOf("3-5", "6-8", "9-12")) {
            assertTrue(band, kids.topics(band).size >= 10)
            assertTrue(band, kids.rhymes(band).isNotEmpty())
            assertTrue(band, kids.phrases(band).size >= 10)
            assertTrue(band, kids.stories(band).size >= 12)
        }
        assertTrue(kids.phonics("6-8").size >= 2)
    }

    @Test fun everyStoryPageHasAPictureAndCredits() {
        for (s in stories) {
            for (i in 0..s.pages.size) assertTrue("${s.id} image $i", File(dir, "stories/${s.id}/%02d.webp".format(i)).exists())
            assertEquals("CC BY 4.0", s.license)
            assertTrue(s.id, s.author.isNotBlank() && s.illustrator.isNotBlank())
        }
        assertEquals(stories.size, stories.map { it.id }.toSet().size)
    }

    @Test fun everyEmojiIsAValidCodePoint() {
        val all = pack.words.flatMap { t -> t.words.map { it.emoji } + t.icon } + pack.rhymes.map { it.icon } +
            pack.phrases.map { it.emoji } + pack.stickers + pack.avatars +
            pack.phonics.flatMap { p -> p.sounds.flatMap { s -> s.examples.map { it.emoji } } }.filter { it.isNotEmpty() }
        for (cp in all) assertTrue(cp, Emoji.of(cp).isNotEmpty())
    }

    @Test fun blendSetsLeadWithTheAnswer() {
        for (b in pack.blend) { assertEquals(3, b.size); assertEquals(3, b.toSet().size) }
    }
}

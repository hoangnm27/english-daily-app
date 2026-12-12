package com.hoangnm27.englishdaily.data

import kotlin.test.Test
import kotlin.test.assertEquals

class NextSoundsTest {
    private val ipa = (1..6).map { IpaSound("s$it", "x$it", "consonant", listOf("w$it"), "") }

    @Test fun takesThreeUnfinishedSoundsInCourseOrder() {
        assertEquals(listOf("s1", "s2", "s3"), nextSounds(ipa, emptySet(), "A1").map { it.id })
        assertEquals(listOf("s2", "s3", "s4"), nextSounds(ipa, setOf("ipa:s1"), "A2").map { it.id })
        assertEquals(listOf("s1", "s3", "s5"), nextSounds(ipa, setOf("ipa:s2", "ipa:s4"), "B1").map { it.id })
    }

    @Test fun otherLessonIdsDoNotCount() {
        assertEquals(listOf("s1", "s2", "s3"), nextSounds(ipa, setOf("s1", "g01"), "A1").map { it.id })
    }

    @Test fun fewerThanThreeLeft() {
        assertEquals(listOf("s6"), nextSounds(ipa, (1..5).map { "ipa:s$it" }.toSet(), "A1").map { it.id })
        assertEquals(emptyList(), nextSounds(ipa, ipa.map { "ipa:${it.id}" }.toSet(), "A1"))
    }

    @Test fun emptyFromB2() {
        assertEquals(emptyList(), nextSounds(ipa, emptySet(), "B2"))
        assertEquals(emptyList(), nextSounds(ipa, emptySet(), "C1"))
    }
}

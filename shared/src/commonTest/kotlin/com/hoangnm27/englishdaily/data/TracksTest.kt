package com.hoangnm27.englishdaily.data

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class TracksTest {
    @Test fun noChoiceMeansNoFilter() {
        assertTrue(Tracks.eligible(listOf("it"), null))
        assertTrue(Tracks.eligible(listOf("work"), null))
    }

    @Test fun generalContentIsForEveryone() {
        assertTrue(Tracks.eligible(emptyList(), emptySet()))
        assertTrue(Tracks.eligible(emptyList(), setOf("healthcare")))
    }

    @Test fun jobContentOnlyForThatJob() {
        assertTrue(Tracks.eligible(listOf("it"), setOf("it")))
        assertFalse(Tracks.eligible(listOf("it"), setOf("healthcare")))
        assertFalse(Tracks.eligible(listOf("it"), emptySet()))
    }

    @Test fun workContentForAnyJobButNotDailyLifeOnly() {
        assertTrue(Tracks.eligible(listOf("work"), setOf("healthcare")))
        assertFalse(Tracks.eligible(listOf("work"), emptySet()))
    }

    @Test fun filterFallsBackToEverythingWhenNothingFits() {
        val items = listOf(listOf("it"), listOf("it"))
        assertEquals(2, Tracks.filter(items, setOf("banking")) { it }.size)
        val mixed = listOf(listOf("it"), emptyList())
        assertEquals(listOf(emptyList<String>()), Tracks.filter(mixed, setOf("banking")) { it })
    }

    @Test fun storedValueRoundTrips() {
        assertNull(Tracks.parse(null))
        assertEquals(emptySet(), Tracks.parse(""))
        assertEquals(setOf("it", "sales"), Tracks.parse(Tracks.format(setOf("sales", "it", "nonsense"))))
    }

    @Test fun everyJobHasAUniqueId() {
        assertEquals(Tracks.jobs.size, Tracks.jobs.map { it.id }.toSet().size)
        assertFalse(Tracks.WORK in Tracks.jobs.map { it.id })
    }

    @Test fun tutorGetsTheJobsInEnglish() {
        assertNull(Tracks.jobsEnglish(null))
        assertNull(Tracks.jobsEnglish(emptySet()))
        assertEquals("sales, healthcare and pharmacy", Tracks.jobsEnglish(setOf("healthcare", "sales")))
    }
}

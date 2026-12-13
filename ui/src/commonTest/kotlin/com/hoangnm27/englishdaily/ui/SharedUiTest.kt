package com.hoangnm27.englishdaily.ui

import com.hoangnm27.englishdaily.ui.platform.Features
import com.hoangnm27.englishdaily.ui.screens.allPracticeSections
import com.hoangnm27.englishdaily.ui.screens.greetingFor
import com.hoangnm27.englishdaily.ui.screens.practiceSections
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SharedUiTest {
    @Test fun fmtDecimalMatchesStringFormat() {
        assertEquals("3.14", fmtDecimal(3.14159, 2, '.'))
        assertEquals("12.0", fmtDecimal(12.0, 1, '.'))
        assertEquals("0.0", fmtDecimal(0.0, 1, '.'))
        assertEquals("-1.3", fmtDecimal(-1.25, 1, '.'))
        assertEquals("1,05", fmtDecimal(1.05f, 2, ','))
        assertEquals("7", fmtDecimal(6.5, 0, '.'))
        assertEquals("09", twoDigits(9))
    }

    @Test fun greetingByHour() {
        mapOf(
            4 to "Chào buổi sáng", 5 to "Chào buổi sáng", 10 to "Chào buổi sáng", 11 to "Chào buổi chiều",
            17 to "Chào buổi chiều", 18 to "Chào buổi tối", 23 to "Chào buổi tối",
        ).forEach { (h, g) -> assertEquals(g, greetingFor(h), "hour $h") }
    }

    @Test fun practiceTilesFollowTheFeatures() {
        val none = Features(false, false, false, false, false, false, false, false, false)
        val routes = practiceSections(none).flatMap { it.second }.map { it.route }
        assertFalse("tutor" in routes)
        assertFalse("pronlab" in routes)
        assertEquals(allPracticeSections.flatMap { it.second }.size - 2, routes.size)
        assertEquals(allPracticeSections, practiceSections(Features.All))
        assertEquals("quick", routeFor("tutor", none))
        assertEquals("quick", routeFor("tutor?persona=raj", none))
        assertEquals("ipa", routeFor("pronlab", none))
        assertEquals("tutor?persona=raj", routeFor("tutor?persona=raj", Features.All))
        assertEquals("roleplay/r1", routeFor("roleplay/r1", none))
    }

    @Test fun sessionClockAddsUpAndSavesToTheRightProfile() {
        val saved = mutableListOf<Pair<String, Int>>()
        val clock = SessionClock<String>({ p, s -> saved += p to s }, { null })
        clock.resume(0, "adult")
        clock.tick(60_000)
        clock.pause(90_000)
        assertEquals(listOf("adult" to 60, "adult" to 30), saved)
        assertEquals(0L, clock.resumedAt)

        saved.clear()
        clock.resume(0, "adult")
        clock.pause(10L * 3600 * 1000)
        assertEquals(listOf("adult" to SessionClock.MAX_SECONDS), saved, "a session is capped at 3 h")

        saved.clear()
        clock.resume(0, "adult")
        clock.switchTo(20_000, "kid")
        clock.pause(20_000)
        assertEquals(listOf("adult" to 20), saved, "the switch saves to the old profile, the pause right after saves nothing")
        clock.resume(30_000, "kid")
        clock.pause(45_000)
        assertTrue(saved.last() == ("kid" to 15))
    }
}

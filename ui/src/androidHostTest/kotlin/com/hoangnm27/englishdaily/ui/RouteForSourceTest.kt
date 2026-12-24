package com.hoangnm27.englishdaily.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * routeFor and the routes that exist (plan v3.23.0, E4). The tutor and Phòng phát âm routes are registered by the
 * platform, so every way into them from the shared graph must go through routeFor, and what routeFor falls back to
 * must be a route the shared graph registers.
 */
class RouteForSourceTest {
    private fun src(path: String) = File("src/$path").readText()
    private val appNav = src("commonMain/kotlin/com/hoangnm27/englishdaily/ui/AppNav.kt")

    private fun registered(text: String): Set<String> =
        Regex("""(?:composable|screen)\(\s*"([^"]+)"""").findAll(text).map { it.groupValues[1].substringBefore('?') }.toSet()

    private val routeForBody = appNav.substringAfter("fun routeFor(").substringBefore("\n}\n")

    @Test fun everyFallbackOfRouteForIsRegisteredInTheSharedGraph() {
        val targets = Regex("""->\s*"([^"]+)"""").findAll(routeForBody).map { it.groupValues[1] }.toSet()
        assertEquals(setOf("quick", "ipa"), targets)
        val shared = registered(appNav)
        targets.forEach { assertTrue("routeFor falls back to $it, which AppNav does not register", it in shared) }
    }

    @Test fun theGatedRoutesAreRegisteredByThePlatformNotBySharedNav() {
        val shared = registered(appNav)
        assertTrue("tutor must not be registered in AppNav", "tutor" !in shared && "pronlab" !in shared)
        val tutor = registered(src("commonMain/kotlin/com/hoangnm27/englishdaily/ui/TutorRoute.kt"))
        assertTrue("tutorRoute lost its route", "tutor" in tutor)
        val iosPron = registered(src("iosMain/kotlin/com/hoangnm27/englishdaily/ios/IosPronRoutes.kt"))
        assertTrue("iOS lost the pronlab route", "pronlab" in iosPron)
        val iosTutor = src("iosMain/kotlin/com/hoangnm27/englishdaily/ios/IosRoutes.kt")
        assertTrue("iOS does not add the tutor route", "tutorRoute(go, back)" in iosTutor)
    }

    @Test fun everyNavigationFromTheSharedGraphGoesThroughRouteFor() {
        assertTrue(appNav.contains("val go: (String) -> Unit = { nav.navigate(routeFor(it, features)) }"))
        assertTrue(appNav.contains("val goNext: (String) -> Unit = { nav.navigate(routeFor(it, features))"))
        // No other navigate call may name a gated route by hand.
        val direct = Regex("""navigate\(\s*"(tutor|pronlab)""").findAll(appNav).toList()
        assertTrue("AppNav navigates to a gated route without routeFor", direct.isEmpty())
    }

    @Test fun routeForGatesExactlyTheTwoPlatformRoutes() {
        assertTrue("tutor" in routeForBody && "f.tutor" in routeForBody)
        assertTrue("pronlab" in routeForBody && "f.pronLab" in routeForBody)
        assertEquals("a third fallback needs its own gate and test", 2, Regex("""->\s*"""").findAll(routeForBody).count())
    }
}

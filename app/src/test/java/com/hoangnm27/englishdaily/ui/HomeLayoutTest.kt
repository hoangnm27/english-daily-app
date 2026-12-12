package com.hoangnm27.englishdaily.ui

import android.app.UiModeManager
import com.hoangnm27.englishdaily.ui.theme.WindowTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Source-structure checks for the 3.12.0 Home and tab navigation (see docs/plans/v3.12.0-tabs.md). */
class HomeLayoutTest {
    private val ui = File("src/main/java/com/hoangnm27/englishdaily/ui")
    private val home = File(ui, "screens/HomeTab.kt").readText()

    @Test fun homeHasOneHeroAndNoBannerCard() {
        assertEquals(1, Regex("containerColor = TitanRed").findAll(home).count())
        assertFalse("the test prompt is a row, not a primaryContainer card", home.contains("primaryContainer"))
    }

    @Test fun homeWaitsForEverySourceBeforeDrawing() {
        assertTrue(home.contains("homeUi("))
        listOf("profile", "plan", "tests", "days", "levelProg", "errors").forEach { v ->
            assertTrue("$v starts as null", Regex("val $v by .*collectAsState\\(initial = null\\)").containsMatchIn(home))
        }
        assertFalse("today's minutes come from recentDays", home.contains("todayLog"))
    }

    @Test fun screensOpenTabsOnlyThroughTheTabNavigator() {
        val call = Regex("""\bgo\("(home|learn|practice|progress)"\)""")
        ui.walkTopDown().filter { it.extension == "kt" }.forEach { f ->
            assertFalse("${f.name} opens a tab with go()", call.containsMatchIn(f.readText()))
        }
        val nav = File(ui, "AppNav.kt").readText()
        assertTrue(nav.contains("popUpTo(\"home\") { saveState = true }"))
        assertFalse("the popped start destination is not an anchor", nav.contains("findStartDestination"))
    }

    @Test fun tabIconsAreNotReadTwice() {
        assertTrue(File(ui, "AppNav.kt").readText().contains("icon = { Icon(t.icon, null) }"))
    }

    @Test fun profileSwitchReadsTheNewProfilesTheme() {
        val main = File("src/main/java/com/hoangnm27/englishdaily/MainActivity.kt").readText()
        val body = main.substringAfter("val switchProfile").substringBefore("setContent {")
        assertTrue(body.indexOf("app.switchProfile(id)") < body.indexOf("WindowTheme.apply"))
        assertTrue(body.indexOf("WindowTheme.apply") < body.indexOf("startActivity("))
        assertTrue("reads the new container", body.contains("app.container") && body.contains("next.prefs.profile.first()"))
        assertFalse("never the captured old container", body.contains("c.prefs"))
    }

    @Test fun kidTargetsAreConfirmedOnBothSwitchers() {
        assertTrue(home.contains("if (p.age.isKid) confirmKid = p"))
        assertTrue(File(ui, "screens/Profiles.kt").readText().contains("if (p.age.isKid) confirmKid = p"))
    }

    @Test fun windowModeFollowsTheProfile() {
        assertEquals(UiModeManager.MODE_NIGHT_NO, WindowTheme.wantedMode(isKid = true, darkMode = "dark"))
        assertEquals(UiModeManager.MODE_NIGHT_YES, WindowTheme.wantedMode(isKid = false, darkMode = "dark"))
        assertEquals(UiModeManager.MODE_NIGHT_NO, WindowTheme.wantedMode(isKid = false, darkMode = "light"))
        assertEquals(UiModeManager.MODE_NIGHT_AUTO, WindowTheme.wantedMode(isKid = false, darkMode = "system"))
    }

    @Test fun nightWindowIsGraphite() {
        val night = File("src/main/res/values-night/themes.xml").readText()
        assertTrue(night.contains("#FF1F1E1C"))
        assertTrue(night.contains("parent=\"android:Theme.Material.NoActionBar\""))
    }
}

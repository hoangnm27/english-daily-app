package com.hoangnm27.englishdaily.data

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class ProfilesTest {
    private fun store(dir: File = kotlin.io.path.createTempDirectory().toFile()) = ProfileStore(File(dir, "profiles.json"))

    @Test fun firstStartKeepsTheExistingLearnerAsProfileOne() {
        val s = store().state.value
        assertEquals(1, s.profiles.size)
        assertEquals(1, s.activeId)
        // Profile 1 must use the single-profile app's file names, so updating moves no data.
        assertEquals("english-daily.db", s.active.dbName)
        assertEquals("profile", s.active.prefsName)
    }

    @Test fun addedProfilesGetTheirOwnFilesAndIdsAreNeverReused() = runBlocking {
        val dir = kotlin.io.path.createTempDirectory().toFile()
        val st = store(dir)
        val kid = st.add("Bi", AgeGroup.KID_3_5, "1F98A")
        assertEquals(2, kid.id)
        assertEquals("english-daily-p2.db", kid.dbName)
        assertEquals(15, kid.dailyLimitMin)
        st.remove(2)
        val next = st.add("Na", AgeGroup.KID_9_12, "1F43C")
        assertEquals(3, next.id)
        // Survives a restart.
        val again = store(dir).state.value
        assertEquals(listOf(1, 3), again.profiles.map { it.id })
        assertEquals(AgeGroup.KID_9_12, again.profiles[1].age)
    }

    @Test fun profileOneAndTheActiveProfileCannotBeRemoved() = runBlocking {
        val st = store()
        val kid = st.add("Bi", AgeGroup.KID_6_8, "1F98A")
        st.setActive(kid.id)
        st.remove(1); st.remove(kid.id)
        assertEquals(2, st.state.value.profiles.size)
    }

    @Test fun pinAndRecoveryCode() = runBlocking {
        val st = store()
        assertTrue("no PIN set means nothing to check", st.checkPin("anything"))
        val code = st.setPin("2468")
        assertTrue(Regex("[A-Z2-9]{5}-[A-Z2-9]{5}").matches(code))
        assertTrue(st.checkPin("2468"))
        assertFalse(st.checkPin("1357"))
        assertTrue(st.checkRecovery(code.lowercase().replace("-", " ")))
        assertFalse(st.checkRecovery("AAAAA-BBBBB"))
        assertFalse("the file never holds the PIN", st.state.value.pinHash!!.contains("2468"))
        st.clearPin()
        assertFalse(st.state.value.hasPin)
    }

    @Test fun pinRules() {
        assertTrue(Pin.isValid("1234")); assertTrue(Pin.isValid("12345678"))
        assertFalse(Pin.isValid("123")); assertFalse(Pin.isValid("12a4"))
        assertNotEquals(Pin.hash("1234", "aa"), Pin.hash("1234", "bb"))
    }

    @Test fun brokenFileFallsBackToProfileOne() {
        val dir = kotlin.io.path.createTempDirectory().toFile()
        File(dir, "profiles.json").writeText("{not json")
        assertEquals(1, store(dir).state.value.active.id)
    }

    @Test fun emojiCodePoints() {
        assertEquals("🦊", Emoji.of("1F98A"))
        assertEquals("1️⃣", Emoji.of("0031-FE0F-20E3"))
    }
}

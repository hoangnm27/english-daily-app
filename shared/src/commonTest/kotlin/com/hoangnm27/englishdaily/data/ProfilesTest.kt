package com.hoangnm27.englishdaily.data

import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import okio.FileSystem
import okio.ForwardingFileSystem
import okio.IOException
import okio.Path
import okio.Path.Companion.toPath
import okio.fakefilesystem.FakeFileSystem
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class ProfilesTest {
    private val dir = "/data/files".toPath()
    private val file = dir / "profiles.json"

    private fun store(fs: FileSystem = FakeFileSystem()) = ProfileStore(file, fs)

    @Test fun firstStartKeepsTheExistingLearnerAsProfileOne() {
        val s = store().state.value
        assertEquals(1, s.profiles.size)
        assertEquals(1, s.activeId)
        // Profile 1 must use the single-profile app's file names, so updating moves no data.
        assertEquals("english-daily.db", s.active.dbName)
        assertEquals("profile", s.active.prefsName)
    }

    @Test fun addedProfilesGetTheirOwnFilesAndIdsAreNeverReused() = runTest {
        val fs = FakeFileSystem()
        val st = store(fs)
        val kid = st.add("Bi", AgeGroup.KID_3_5, "1F98A")
        assertEquals(2, kid.id)
        assertEquals("english-daily-p2.db", kid.dbName)
        assertEquals(15, kid.dailyLimitMin)
        st.remove(2)
        val next = st.add("Na", AgeGroup.KID_9_12, "1F43C")
        assertEquals(3, next.id)
        // Survives a restart.
        val again = store(fs).state.value
        assertEquals(listOf(1, 3), again.profiles.map { it.id })
        assertEquals(AgeGroup.KID_9_12, again.profiles[1].age)
    }

    @Test fun aSaveLeavesNoTemporaryFile() = runTest {
        val fs = FakeFileSystem()
        store(fs).add("Bi", AgeGroup.KID_6_8, "1F98A")
        assertEquals(listOf(file), fs.list(dir))
    }

    @Test fun aFailedMoveFallsBackAndStillSaves() = runTest {
        val fake = FakeFileSystem()
        var failures = 1
        val flaky = object : ForwardingFileSystem(fake) {
            override fun atomicMove(source: Path, target: Path) {
                if (failures-- > 0) throw IOException("move refused")
                super.atomicMove(source, target)
            }
        }
        val st = store(flaky)
        st.add("Bi", AgeGroup.KID_6_8, "1F98A")
        assertEquals(2, st.state.value.profiles.size)
        assertEquals(listOf(1, 2), store(fake).state.value.profiles.map { it.id })
        assertEquals(listOf(file), fake.list(dir))
    }

    @Test fun profileOneAndTheActiveProfileCannotBeRemoved() = runTest {
        val st = store()
        val kid = st.add("Bi", AgeGroup.KID_6_8, "1F98A")
        st.setActive(kid.id)
        st.remove(1); st.remove(kid.id)
        assertEquals(2, st.state.value.profiles.size)
    }

    @Test fun pinAndRecoveryCode() = runTest {
        val st = store()
        assertTrue(st.checkPin("anything"), "no PIN set means nothing to check")
        val code = st.setPin("2468")
        assertTrue(Regex("[A-Z2-9]{5}-[A-Z2-9]{5}").matches(code))
        assertTrue(st.checkPin("2468"))
        assertFalse(st.checkPin("1357"))
        assertTrue(st.checkRecovery(code.lowercase().replace("-", " ")))
        assertFalse(st.checkRecovery("AAAAA-BBBBB"))
        assertFalse(st.state.value.pinHash!!.contains("2468"), "the file never holds the PIN")
        st.clearPin()
        assertFalse(st.state.value.hasPin)
    }

    @Test fun pinRules() {
        assertTrue(Pin.isValid("1234")); assertTrue(Pin.isValid("12345678"))
        assertFalse(Pin.isValid("123")); assertFalse(Pin.isValid("12a4"))
        assertNotEquals(Pin.hash("1234", "aa"), Pin.hash("1234", "bb"))
    }

    @Test fun pinHashMatchesHashesStoredBeforeTheMove() {
        // PBKDF2-HMAC-SHA256, 20000 rounds, from Python's hashlib: the bytes 3.10.0 stored for this PIN and salt.
        assertEquals(
            "6b4fd5b89963ceb41cce0b7208fea4559044ae809de7825bf34803ec8ef08d9a",
            Pin.hash("2468", "00112233445566778899aabbccddeeff"),
        )
    }

    @Test fun recoveryCodesUseOnlyTheUnambiguousAlphabet() {
        val shape = Regex("[ABCDEFGHJKMNPQRSTUVWXYZ23456789]{5}-[ABCDEFGHJKMNPQRSTUVWXYZ23456789]{5}")
        repeat(1000) { val c = Pin.newRecoveryCode(); assertTrue(shape.matches(c), c) }
    }

    @Test fun brokenFileFallsBackToProfileOne() {
        val fs = FakeFileSystem()
        fs.createDirectories(dir)
        fs.write(file) { writeUtf8("{not json") }
        assertEquals(1, store(fs).state.value.active.id)
    }

    @Test fun emojiCodePoints() {
        assertEquals("\uD83E\uDD8A", Emoji.of("1F98A"))
        assertEquals("1\uFE0F\u20E3", Emoji.of("0031-FE0F-20E3"))
        assertEquals("\u2B50", Emoji.of("2B50"))
    }

    @Test fun emojiRejectsWhatIsNotACharacter() {
        assertFailsWith<IllegalArgumentException> { Emoji.of("110000") }
        assertFailsWith<IllegalArgumentException> { Emoji.of("D800") }
    }

    @Test fun renameTrimsAndNeverBlanksAName() = runTest {
        val st = store()
        st.rename(1, "  Henry ")
        assertEquals("Henry", st.state.value.profiles.single().name)
        st.rename(1, "   ")
        assertEquals("Henry", st.state.value.profiles.single().name)
        st.rename(99, "Nobody")
        assertEquals(1, st.state.value.profiles.size)
    }

    @Test fun aBlankNameInTheListIsFilledFromThatProfilesOwnSettings() = runTest {
        val fs = FakeFileSystem()
        val st = store(fs)
        val kid = st.add("Bi", AgeGroup.KID_6_8, "1F98A")
        // Profile 1 has no name in the list; its settings hold "Henry" (set in onboarding). The kid already has one.
        st.repairBlankNames { p -> if (p.id == 1) "Henry" else "Other" }
        assertEquals(listOf("Henry", "Bi"), st.state.value.profiles.map { it.name })
        assertEquals("Henry", st.state.value.profiles.first { it.id == 1 }.let { it.name })
        assertEquals(kid.id, st.state.value.profiles[1].id)
        // It survives a restart, and a second repair changes nothing.
        st.repairBlankNames { "Changed" }
        assertEquals("Henry", store(fs).state.value.profiles.first().name)
    }

    @Test fun theListFollowsAnameSavedInSettings() = runTest {
        val st = store()
        val names = kotlinx.coroutines.flow.MutableStateFlow("")
        val job = backgroundScope.launch { st.followName(1, names) }
        testScheduler.runCurrent()
        assertEquals("", st.state.value.profiles.single().name)
        names.value = "Henry"
        testScheduler.runCurrent()
        assertEquals("Henry", st.state.value.profiles.single().name)
        names.value = "Henri"
        testScheduler.runCurrent()
        assertEquals("Henri", st.state.value.profiles.single().name)
        job.cancel()
    }
}

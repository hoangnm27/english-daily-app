package com.hoangnm27.englishdaily.data

import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.test.Test

class BackupFileTest {
    private val sample = BackupFile(
        versionName = "1.5.0", schema = 2, exportedAt = 1,
        profile = Profile(onboarded = true, name = "Hoang", level = "B2", accent = "UK"),
        cards = listOf(CardState("w1", "t1", stage = 2, dueDay = 20000, lapses = 1, lastReviewed = 5)),
        lessons = listOf(LessonDone("g01", "grammar", 90, 80, 2, 3)),
        days = listOf(DayLog(20000, xp = 50, seconds = 600, tasks = "grammar", checkScore = 70)),
        errors = listOf(ErrorNote(1, 2, "vien", "I like it", "I love it", "", 0)),
        speech = listOf(SpeechAttempt(1, 2, "tutor", "t", "h", 100, 700)),
        tests = listOf(LevelTest(1, 2, "placement", "B2", 66, 66, 88, 85)),
        hidden = listOf(HiddenItem("phrase:1", "phrase", "", 9)),
    )

    @Test fun roundTripKeepsEverything() {
        val text = BackupFile.json.encodeToString(BackupFile.serializer(), sample)
        assertEquals(sample, BackupFile.parse(text, currentSchema = 2).getOrThrow())
    }

    @Test fun rejectsOtherFiles() {
        assertTrue(BackupFile.parse("""{"app":"Other"}""", 2).isFailure)
        assertTrue(BackupFile.parse("not json", 2).isFailure)
    }

    @Test fun rejectsFilesFromNewerApps() {
        val newer = BackupFile.json.encodeToString(BackupFile.serializer(), sample.copy(schema = 9))
        val e = BackupFile.parse(newer, currentSchema = 2).exceptionOrNull()
        assertTrue(e!!.message!!.contains("mới hơn"))
    }

    @Test fun ignoresUnknownFieldsFromLaterMinorVersions() {
        val text = BackupFile.json.encodeToString(BackupFile.serializer(), sample).replaceFirst("{", """{"futureField":1,""")
        assertEquals(sample.lessons, BackupFile.parse(text, 2).getOrThrow().lessons)
    }

    @Test fun kidNightSurvivesTheRoundTripAndAnOldBackupRestoresItOff() {
        val on = sample.copy(profile = sample.profile.copy(kidNight = true))
        val text = BackupFile.json.encodeToString(BackupFile.serializer(), on)
        assertTrue(BackupFile.parse(text, 2).getOrThrow().profile.kidNight)
        // A backup written before 3.21.0 has no such key.
        val old = BackupFile.json.encodeToString(BackupFile.serializer(), sample).replace(""","kidNight":false""", "")
        assertTrue(!old.contains("kidNight"))
        assertEquals(false, BackupFile.parse(old, 2).getOrThrow().profile.kidNight)
    }

    private fun encode(b: BackupFile) = BackupFile.json.encodeToString(BackupFile.serializer(), b)

    @Test fun aCraftedProfileIsClampedOnImportAndNeverThrows() {
        val crafted = encode(sample.copy(profile = sample.profile.copy(reminderHour = 99, hesitationSec = 50, speechRate = 40f, level = "Z")))
        val b = BackupFile.parse(crafted, 2, forImport = true).getOrThrow()
        assertEquals(23, b.profile.reminderHour)
        assertEquals(10, b.profile.hesitationSec)
        assertEquals(SPEECH_RATE_MAX, b.profile.speechRate)
        assertEquals("A1", b.profile.level)
        assertEquals(sample.cards, b.cards)
    }

    @Test fun theExportSelfCheckStaysLenient() {
        val crafted = encode(sample.copy(profile = sample.profile.copy(reminderHour = 99)))
        assertEquals(99, BackupFile.parse(crafted, 2).getOrThrow().profile.reminderHour)
    }

    @Test fun aCurrentExportRoundTripsUnchangedOnImport() {
        assertEquals(sample, BackupFile.parse(encode(sample), 2, forImport = true).getOrThrow())
        assertEquals(sample.profile, ProfileBounds.coerce(sample.profile))
    }

    @Test fun aFileWithTooManyRowsIsRejectedOnImportOnly() {
        val rows = List(BackupFile.MAX_IMPORT_ROWS + 1) { HiddenItem("phrase:$it", "phrase", "", 1) }
        val text = encode(sample.copy(hidden = rows))
        val e = BackupFile.parse(text, 2, forImport = true).exceptionOrNull()
        assertTrue(e is IllegalArgumentException && e.message!!.startsWith("File"))
        assertTrue(BackupFile.parse(text, 2).isSuccess)
        val atCap = encode(sample.copy(hidden = rows.take(BackupFile.MAX_IMPORT_ROWS - sample.rowCount() + sample.hidden.size)))
        assertTrue(BackupFile.parse(atCap, 2, forImport = true).isSuccess)
    }

    @Test fun nonFiniteNumbersAreRejectedOnImport() {
        val lenient = kotlinx.serialization.json.Json { allowSpecialFloatingPointValues = true }
        val text = lenient.encodeToString(BackupFile.serializer(), sample.copy(profile = sample.profile.copy(speechRate = Float.NaN)))
        assertTrue(text.contains("NaN"))
        assertTrue(BackupFile.parse(text, 2, forImport = true).isFailure)
    }

    @Test fun theSizeCapHelper() {
        assertTrue(BackupFile.sizeAllowed(0))
        assertTrue(BackupFile.sizeAllowed(BackupFile.MAX_IMPORT_BYTES))
        assertTrue(!BackupFile.sizeAllowed(BackupFile.MAX_IMPORT_BYTES + 1))
        assertTrue(!BackupFile.sizeAllowed(-1))
        assertEquals(20L * 1024 * 1024, BackupFile.MAX_IMPORT_BYTES)
    }
}

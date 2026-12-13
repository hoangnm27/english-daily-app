package com.hoangnm27.englishdaily.data

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * The shared data layer on Android, with the framework SQLite the app ships (no driver set), so this is the code
 * path learners run. Debug builds have their own application id, so these tests never touch the real app's data.
 */
@RunWith(AndroidJUnit4::class)
class DataLayerTest {
    private val ctx = InstrumentationRegistry.getInstrumentation().targetContext
    private lateinit var db: AppDb
    private val prefs by lazy { Prefs(PrefsStores.get(ctx, "test-restore")) }

    @Before fun open() {
        db = Room.inMemoryDatabaseBuilder<AppDb>(ctx).build()
    }

    @After fun close() {
        db.close()
        File(ctx.filesDir, "datastore/test-restore.preferences_pb").delete()
    }

    private fun progress() = ProgressRepository(db.dao(), ContentRepository { "" }, prefs)

    @Test fun dueCardsLeaveOutFutureAndMasteredCards() = runBlocking {
        val dao = db.dao()
        dao.upsertCard(CardState("due", "t", stage = 2, dueDay = today() - 1))
        dao.upsertCard(CardState("later", "t", stage = 2, dueDay = today() + 3))
        dao.upsertCard(CardState("mastered", "t", stage = Srs.MASTERED, dueDay = today() - 5))
        assertEquals(listOf("due"), dao.dueCards(today(), 30).map { it.key })
        assertEquals(1, dao.dueCount(today()).first())
    }

    @Test fun reviewWordByGradeMovesTheStoredCard() = runBlocking {
        val dao = db.dao()
        val repo = progress()
        dao.upsertCard(CardState("w", "t", stage = 3, dueDay = today()))
        repo.reviewWord("w", Grade.Hard)
        assertEquals(3, dao.card("w")!!.stage)
        assertEquals(today() + 7, dao.card("w")!!.dueDay)
        assertEquals(0, dao.card("w")!!.lapses)
        repo.reviewWord("w", Grade.Easy)
        assertEquals(4, dao.card("w")!!.stage)
        repo.reviewWord("w", Grade.Forgot)
        assertEquals(3, dao.card("w")!!.stage)
        assertEquals(today() + 1, dao.card("w")!!.dueDay)
        assertEquals(1, dao.card("w")!!.lapses)
        repo.reviewWord("w", true) // the two-outcome overload still means Easy
        assertEquals(4, dao.card("w")!!.stage)
        repo.reviewWord("missing", Grade.Hard) // no card, no row
        assertEquals(null, dao.card("missing"))
    }

    @Test fun attemptsSinceReturnsOnlyTheWindowNewestFirst() = runBlocking {
        val dao = db.dao()
        dao.insertAttempt(SpeechAttempt(at = 1_000, kind = "quick", target = "a", heard = "a", score = 100, latencyMs = 1))
        dao.insertAttempt(SpeechAttempt(at = 5_000, kind = "vien", target = "b", heard = "b", score = 90, latencyMs = 2))
        dao.insertAttempt(SpeechAttempt(at = 9_000, kind = "shadow", target = "c", heard = "c", score = 80, latencyMs = 3))
        assertEquals(listOf("shadow", "vien"), dao.attemptsSince(5_000).first().map { it.kind })
        assertEquals(emptyList<String>(), dao.attemptsSince(9_001).first().map { it.kind })
        assertEquals(listOf("shadow", "vien", "quick"), progress().attemptsSince(0).first().map { it.kind })
    }

    @Test fun latencySinceReadsRealLatenciesOfTheGivenKindsOldestFirst() = runBlocking {
        val dao = db.dao()
        dao.insertAttempt(SpeechAttempt(at = 1_000, kind = "quick", target = "a", heard = "a", score = 1, latencyMs = 1500))
        dao.insertAttempt(SpeechAttempt(at = 3_000, kind = "vien", target = "b", heard = "b", score = 1, latencyMs = 2500))
        dao.insertAttempt(SpeechAttempt(at = 2_000, kind = "test", target = "c", heard = "c", score = 1, latencyMs = 3500))
        dao.insertAttempt(SpeechAttempt(at = 4_000, kind = "shadow", target = "d", heard = "d", score = 1, latencyMs = 4500))
        dao.insertAttempt(SpeechAttempt(at = 5_000, kind = "quick", target = "e", heard = "e", score = 1, latencyMs = 0))
        val kinds = ProgressRepository.LATENCY_KINDS
        assertEquals(listOf(1_000L to 1500L, 2_000L to 3500L, 3_000L to 2500L), dao.latencySince(0, kinds).first().map { it.at to it.latencyMs })
        assertEquals(listOf(2_000L, 3_000L), dao.latencySince(2_000, kinds).first().map { it.at })
        assertEquals(listOf(3_000L), dao.latencySince(0, listOf("vien")).first().map { it.at })
        assertEquals(listOf(1_000L, 2_000L, 3_000L), progress().latencySince(0).first().map { it.at })
    }

    @Test fun totalXpAndDaysLearnedCoverAllHistory() = runBlocking {
        val dao = db.dao()
        assertEquals(0, dao.totalXp().first())
        assertEquals(0, dao.daysLearned().first())
        // A day with study time but no XP is not a learned day.
        dao.insertDays(listOf(DayLog(1, xp = 10), DayLog(2, xp = 0, seconds = 300), DayLog(3, xp = 25)))
        assertEquals(35, dao.totalXp().first())
        assertEquals(2, dao.daysLearned().first())
    }

    @Test fun oneStatsFlowGivesTheSameStreakToEveryReader() = runBlocking {
        // Home, Tiến bộ, LessonComplete and the widget all read ProgressRepository.stats; a 70-day streak is 70 on each.
        val dao = db.dao()
        dao.insertDays((0 until 70).map { DayLog(today() - it, xp = 10, tasks = "pron") })
        val s = progress().stats.first()
        assertEquals(70, s.streak)
        assertEquals("70", s.streakText)
        assertEquals(700, s.totalXp)
        assertEquals(70, s.daysLearned)
        // Past the 400 days the streak is counted over, it reads "400+"; the totals still cover everything.
        dao.insertDays((70 until 450).map { DayLog(today() - it, xp = 10, tasks = "pron") })
        val long = progress().stats.first()
        assertEquals("400+", long.streakText)
        assertEquals(4500, long.totalXp)
        assertEquals(450, long.daysLearned)
    }

    @Test fun errorsReviewedDayLivesOutsideTheProfileAndTheBackup() = runBlocking {
        assertEquals(0L, prefs.errorsReviewedDay.first())
        prefs.setErrorsReviewedDay(20_799)
        // profile updates and a restore leave it alone
        prefs.update { it.copy(name = "x") }
        assertEquals(20_799L, prefs.errorsReviewedDay.first())
        BackupRepository(db, prefs).restore(backup("new"))
        assertEquals(20_799L, prefs.errorsReviewedDay.first())
        assertEquals("new", prefs.current().name)
    }

    @Test fun howToSeenLivesOutsideTheProfileAndTheBackup() = runBlocking {
        assertEquals(emptySet<String>(), prefs.howToSeen.first())
        prefs.markHowToSeen("grammar")
        prefs.markHowToSeen("ipa")
        assertEquals(setOf("grammar", "ipa"), prefs.howToSeen.first())
        val json = BackupRepository(db, prefs).export("test")
        assertFalse("how_to_seen" in json)
        BackupRepository(db, prefs).restore(backup("restored"))
        assertEquals(setOf("grammar", "ipa"), prefs.howToSeen.first())
    }

    @Test fun xpOfAPlanTaskStartsTheStreak() = runBlocking {
        val p = progress()
        p.addXp(10, "vocab")
        val s = p.stats.first()
        assertEquals(1, s.streak)
        assertTrue(s.todayCounts)
    }

    @Test fun completingALessonKeepsTheBestScore() = runBlocking {
        val p = progress()
        p.completeLesson("g01", "grammar", 80)
        p.completeLesson("g01", "grammar", 60)
        val l = db.dao().lesson("g01")!!
        assertEquals(80, l.bestScore)
        assertEquals(60, l.lastScore)
        assertEquals(2, l.count)
        assertEquals(20, db.dao().day(today())!!.xp)
    }

    private fun backup(tag: String) = BackupFile(
        schema = AppDb.VERSION,
        profile = Profile(onboarded = true, name = tag),
        cards = listOf(CardState("$tag-card", "t", stage = 1, dueDay = 1)),
        lessons = listOf(LessonDone("$tag-lesson", "grammar", 90, 90, 1, 1)),
        days = listOf(DayLog(1, xp = 10)),
        hidden = listOf(HiddenItem("$tag-hidden", "phrase", "", 1)),
    )

    private suspend fun seed() {
        val dao = db.dao()
        dao.upsertCard(CardState("old-card", "t", stage = 1, dueDay = 1))
        dao.upsertLesson(LessonDone("old-lesson", "grammar", 50, 50, 1, 1))
        dao.insertHidden(listOf(HiddenItem("old-hidden", "phrase", "", 1)))
    }

    @Test fun restoreReplacesEveryTable() = runBlocking {
        seed()
        BackupRepository(db, prefs).restore(backup("new"))
        val dao = db.dao()
        assertEquals(listOf("new-card"), dao.allCardsNow().map { it.key })
        assertEquals(listOf("new-lesson"), dao.lessonsNow().map { it.id })
        assertEquals(listOf("new-hidden"), dao.allHiddenNow().map { it.key })
        assertEquals("new", prefs.current().name)
    }

    @Test fun aFailedRestoreLeavesTheOldProgress() = runBlocking {
        seed()
        // The last table restore writes refuses every insert, so the restore fails after clearing everything.
        db.openHelper.writableDatabase.execSQL(
            "CREATE TRIGGER fail BEFORE INSERT ON HiddenItem BEGIN SELECT RAISE(ABORT, 'x'); END"
        )
        try {
            BackupRepository(db, prefs).restore(backup("new"))
            fail("restore should have failed")
        } catch (e: Exception) {
            // expected
        }
        val dao = db.dao()
        assertEquals(listOf("old-card"), dao.allCardsNow().map { it.key })
        assertEquals(listOf("old-lesson"), dao.lessonsNow().map { it.id })
        assertEquals(listOf("old-hidden"), dao.allHiddenNow().map { it.key })
    }
}

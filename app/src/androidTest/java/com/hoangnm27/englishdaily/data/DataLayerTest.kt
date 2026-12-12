package com.hoangnm27.englishdaily.data

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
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

    @Test fun attemptsSinceReturnsOnlyTheWindowNewestFirst() = runBlocking {
        val dao = db.dao()
        dao.insertAttempt(SpeechAttempt(at = 1_000, kind = "quick", target = "a", heard = "a", score = 100, latencyMs = 1))
        dao.insertAttempt(SpeechAttempt(at = 5_000, kind = "vien", target = "b", heard = "b", score = 90, latencyMs = 2))
        dao.insertAttempt(SpeechAttempt(at = 9_000, kind = "shadow", target = "c", heard = "c", score = 80, latencyMs = 3))
        assertEquals(listOf("shadow", "vien"), dao.attemptsSince(5_000).first().map { it.kind })
        assertEquals(emptyList<String>(), dao.attemptsSince(9_001).first().map { it.kind })
        assertEquals(listOf("shadow", "vien", "quick"), progress().attemptsSince(0).first().map { it.kind })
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

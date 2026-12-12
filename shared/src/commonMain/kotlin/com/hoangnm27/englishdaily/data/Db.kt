package com.hoangnm27.englishdaily.data

import androidx.room.Dao
import androidx.room.Database
import kotlinx.serialization.Serializable
import androidx.room.AutoMigration
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.ConstructedBy
import androidx.room.RoomDatabaseConstructor
import androidx.room.RoomDatabase
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

/** Spaced-repetition state of one vocabulary card. key = "topicId:word". */
@Serializable
@Entity
data class CardState(
    @PrimaryKey val key: String,
    val topicId: String,
    val stage: Int,          // 0 = learned today, 1..5 = interval steps, 6 = mastered
    val dueDay: Long,        // epoch day when the card is due
    val lapses: Int = 0,
    val lastReviewed: Long = nowMillis(),
)

/** A finished lesson / unit / set. id examples: g01, l03, s05, r02, m01, ipa:p. */
@Serializable
@Entity
data class LessonDone(
    @PrimaryKey val id: String,
    val kind: String,        // ipa | grammar | listening | shadowing | roleplay | story | quick
    val bestScore: Int,
    val lastScore: Int,
    val count: Int,
    val completedAt: Long,
)

/** One row per day the app was used. */
@Serializable
@Entity
data class DayLog(
    @PrimaryKey val day: Long,
    val xp: Int = 0,
    val seconds: Int = 0,
    val tasks: String = "",          // comma separated task ids finished today
    val checkScore: Int? = null,     // daily check result 0..100
    val checkDetail: String = "",    // "grammar:80,vocab:60,listening:100,speaking:70"
)

@Serializable
@Entity
data class ErrorNote(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val createdAt: Long = nowMillis(),
    val source: String,      // grammar | speaking | listening | vocab | tutor
    val wrong: String,
    val correct: String,
    val noteVi: String = "",
    val reviews: Int = 0,
)

@Serializable
@Entity
data class SpeechAttempt(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val at: Long = nowMillis(),
    val kind: String,        // ipa | shadow | roleplay | story | quick | check | tutor
    val target: String,
    val heard: String,
    val score: Int,
    val latencyMs: Long,
)

@Serializable
@Entity
data class LevelTest(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val at: Long = nowMillis(),
    val kind: String,        // placement | weekly
    val cefr: String,
    val grammar: Int,
    val vocab: Int,
    val listening: Int,
    val speaking: Int,
)

/** The two columns the reaction-speed card reads from a speech attempt. */
data class LatencyRow(val at: Long, val latencyMs: Long)

@Dao
interface AppDao {
    // cards
    @Upsert suspend fun upsertCard(c: CardState)
    @Query("SELECT * FROM CardState WHERE `key` = :key") suspend fun card(key: String): CardState?
    @Query("SELECT * FROM CardState WHERE dueDay <= :today AND stage < 6 ORDER BY dueDay, lastReviewed LIMIT :limit")
    suspend fun dueCards(today: Long, limit: Int): List<CardState>
    @Query("SELECT COUNT(*) FROM CardState WHERE dueDay <= :today AND stage < 6") fun dueCount(today: Long): Flow<Int>
    @Query("SELECT COUNT(*) FROM CardState") fun cardCount(): Flow<Int>
    @Query("SELECT COUNT(*) FROM CardState WHERE stage >= 3") fun strongCardCount(): Flow<Int>
    @Query("SELECT * FROM CardState WHERE topicId = :topicId") suspend fun cardsOfTopic(topicId: String): List<CardState>
    @Query("SELECT * FROM CardState") fun allCards(): Flow<List<CardState>>

    // lessons
    @Upsert suspend fun upsertLesson(l: LessonDone)
    @Query("SELECT * FROM LessonDone WHERE id = :id") suspend fun lesson(id: String): LessonDone?
    @Query("SELECT * FROM LessonDone") fun lessons(): Flow<List<LessonDone>>
    @Query("SELECT * FROM LessonDone") suspend fun lessonsNow(): List<LessonDone>

    // days
    @Upsert suspend fun upsertDay(d: DayLog)
    @Query("SELECT * FROM DayLog WHERE day = :day") suspend fun day(day: Long): DayLog?
    @Query("SELECT * FROM DayLog WHERE day = :day") fun dayFlow(day: Long): Flow<DayLog?>
    @Query("SELECT * FROM DayLog ORDER BY day DESC LIMIT :n") fun recentDays(n: Int): Flow<List<DayLog>>
    @Query("SELECT * FROM DayLog ORDER BY day DESC") suspend fun allDaysDesc(): List<DayLog>
    @Query("SELECT COALESCE(SUM(xp), 0) FROM DayLog") fun totalXp(): Flow<Int>
    @Query("SELECT COUNT(*) FROM DayLog WHERE xp > 0") fun daysLearned(): Flow<Int>

    // errors
    @Insert suspend fun insertError(e: ErrorNote)
    @Upsert suspend fun upsertError(e: ErrorNote)
    @Query("SELECT * FROM ErrorNote ORDER BY createdAt DESC") fun errors(): Flow<List<ErrorNote>>
    @Query("SELECT * FROM ErrorNote ORDER BY reviews ASC, createdAt ASC LIMIT :n") suspend fun errorsToReview(n: Int): List<ErrorNote>
    @Query("DELETE FROM ErrorNote WHERE id = :id") suspend fun deleteError(id: Long)

    // speech
    @Insert suspend fun insertAttempt(a: SpeechAttempt)
    @Query("SELECT * FROM SpeechAttempt ORDER BY at DESC LIMIT :n") fun recentAttempts(n: Int): Flow<List<SpeechAttempt>>
    @Query("SELECT * FROM SpeechAttempt WHERE at >= :since ORDER BY at DESC") fun attemptsSince(since: Long): Flow<List<SpeechAttempt>>
    /** (at, latencyMs) of answers with a real latency, at or after [since], of the given [kinds], oldest first. */
    @Query("SELECT at, latencyMs FROM SpeechAttempt WHERE latencyMs > 0 AND at >= :since AND kind IN (:kinds) ORDER BY at")
    fun latencySince(since: Long, kinds: List<String>): Flow<List<LatencyRow>>

    // level tests
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertTest(t: LevelTest)
    @Query("SELECT * FROM LevelTest ORDER BY at DESC") fun tests(): Flow<List<LevelTest>>
    @Query("SELECT * FROM LevelTest ORDER BY at DESC LIMIT 1") suspend fun lastTest(): LevelTest?

    // hidden (reported) content
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun hide(h: HiddenItem)
    @Query("SELECT key FROM HiddenItem WHERE kind = :kind") fun hiddenKeys(kind: String): Flow<List<String>>

    // backup: read everything, and replace everything
    @Query("SELECT * FROM CardState") suspend fun allCardsNow(): List<CardState>
    @Query("SELECT * FROM ErrorNote") suspend fun allErrorsNow(): List<ErrorNote>
    @Query("SELECT * FROM SpeechAttempt") suspend fun allAttemptsNow(): List<SpeechAttempt>
    @Query("SELECT * FROM LevelTest") suspend fun allTestsNow(): List<LevelTest>
    @Query("SELECT * FROM HiddenItem") suspend fun allHiddenNow(): List<HiddenItem>
    @Query("DELETE FROM CardState") suspend fun clearCards()
    @Query("DELETE FROM LessonDone") suspend fun clearLessons()
    @Query("DELETE FROM DayLog") suspend fun clearDays()
    @Query("DELETE FROM ErrorNote") suspend fun clearErrors()
    @Query("DELETE FROM SpeechAttempt") suspend fun clearAttempts()
    @Query("DELETE FROM LevelTest") suspend fun clearTests()
    @Query("DELETE FROM HiddenItem") suspend fun clearHidden()
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertCards(x: List<CardState>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertLessons(x: List<LessonDone>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertDays(x: List<DayLog>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertErrors(x: List<ErrorNote>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertAttempts(x: List<SpeechAttempt>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertTests(x: List<LevelTest>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertHidden(x: List<HiddenItem>)
}

/** Content the learner reported as wrong (e.g. a bad translation); hidden from drills on this phone. */
@Serializable
@Entity
data class HiddenItem(
    @PrimaryKey val key: String,     // "<kind>:<id>", e.g. "phrase:2549130"
    val kind: String,
    val note: String = "",
    val at: Long = nowMillis(),
)

/**
 * Schema history (JSON in shared/schemas, checked by MigrationTest):
 * 1 - first release. 2 - HiddenItem (auto-migration, additive).
 * Every schema change needs a new version and a migration: never destructive, progress must survive updates.
 */
@Database(
    entities = [
        CardState::class, LessonDone::class, DayLog::class, ErrorNote::class, SpeechAttempt::class, LevelTest::class,
        HiddenItem::class,
    ],
    version = AppDb.VERSION,
    exportSchema = true,
    autoMigrations = [AutoMigration(from = 1, to = 2)],
)
@ConstructedBy(AppDbConstructor::class)
abstract class AppDb : RoomDatabase() {
    abstract fun dao(): AppDao

    companion object {
        /** The schema version, also written into backups. */
        const val VERSION = 2
    }
}

/** Generated by Room for each platform. */
@Suppress("KotlinNoActualForExpect")
expect object AppDbConstructor : RoomDatabaseConstructor<AppDb> {
    override fun initialize(): AppDb
}

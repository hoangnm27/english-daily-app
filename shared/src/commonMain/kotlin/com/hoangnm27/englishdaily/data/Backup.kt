package com.hoangnm27.englishdaily.data

import androidx.room.immediateTransaction
import androidx.room.useWriterConnection
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * Everything the learner has done, in one JSON file they can keep, move to a new phone, or restore after a
 * reinstall. `format` changes only when the file layout changes in a way old readers cannot handle.
 */
@Serializable
data class BackupFile(
    val format: Int = FORMAT,
    val app: String = APP,
    val versionName: String = "",
    val schema: Int = 0,
    val exportedAt: Long = 0,
    val profile: Profile = Profile(),
    val cards: List<CardState> = emptyList(),
    val lessons: List<LessonDone> = emptyList(),
    val days: List<DayLog> = emptyList(),
    val errors: List<ErrorNote> = emptyList(),
    val speech: List<SpeechAttempt> = emptyList(),
    val tests: List<LevelTest> = emptyList(),
    val hidden: List<HiddenItem> = emptyList(),
) {
    /** Rows over all tables. */
    fun rowCount(): Int = cards.size + lessons.size + days.size + errors.size + speech.size + tests.size + hidden.size

    fun summaryVi(): String =
        "${days.size} ngày học, ${lessons.size} bài, ${cards.size} từ, ${errors.size} lỗi, ${tests.size} bài kiểm tra"

    companion object {
        const val FORMAT = 1
        const val APP = "BiKid's English"
        val json = Json { ignoreUnknownKeys = true; encodeDefaults = true; prettyPrint = false }

        /** Most bytes a backup file may have on import; a real export of years of study is a few MB. */
        const val MAX_IMPORT_BYTES = 20L * 1024 * 1024

        /** Most rows, over all tables, that an imported file may carry. */
        const val MAX_IMPORT_ROWS = 200_000

        /** What the learner sees when a file is too large or cannot be read. */
        const val UNREADABLE = "Không đọc được file."

        /** True when a file of [size] bytes is within [MAX_IMPORT_BYTES]. An unknown size is checked while reading. */
        fun sizeAllowed(size: Long): Boolean = size in 0..MAX_IMPORT_BYTES

        /**
         * Parses and checks a backup file; the message is shown to the learner when it is not usable. [forImport] is the
         * restore path: it also rejects a file with too many rows or a non-finite number, and clamps the profile into the
         * ranges the UI offers (so an old export always restores). The export self-check leaves it off and stays lenient.
         */
        fun parse(text: String, currentSchema: Int, forImport: Boolean = false): Result<BackupFile> = runCatching {
            val b = json.decodeFromString<BackupFile>(text)
            require(b.app == APP) { "File này không phải bản sao lưu của BiKid's English." }
            require(b.format <= FORMAT) { "File được tạo bởi bản app mới hơn. Hãy cập nhật app rồi nhập lại." }
            require(b.schema <= currentSchema) { "File được tạo bởi bản app mới hơn. Hãy cập nhật app rồi nhập lại." }
            if (!forImport) return@runCatching b
            require(b.rowCount() <= MAX_IMPORT_ROWS) { "File sao lưu quá lớn." }
            require(b.profile.speechRate.isFinite()) { "File sao lưu có số không hợp lệ." }
            b.copy(profile = ProfileBounds.coerce(b.profile))
        }.recoverCatching { e ->
            if (e is IllegalArgumentException && e.message?.startsWith("File") == true) throw e
            throw IllegalArgumentException("Không đọc được file sao lưu (${e::class.simpleName}).")
        }
    }
}

class BackupRepository(private val db: AppDb, private val prefs: Prefs) {
    private val dao = db.dao()

    suspend fun export(versionName: String): String {
        val b = BackupFile(
            versionName = versionName,
            schema = AppDb.VERSION,
            exportedAt = nowMillis(),
            profile = prefs.current(),
            cards = dao.allCardsNow(),
            lessons = dao.lessonsNow(),
            days = dao.allDaysDesc(),
            errors = dao.allErrorsNow(),
            speech = dao.allAttemptsNow(),
            tests = dao.allTestsNow(),
            hidden = dao.allHiddenNow(),
        )
        return BackupFile.json.encodeToString(BackupFile.serializer(), b)
    }

    /** Replaces all progress with the file's content, in one transaction: either everything or nothing changes. */
    suspend fun restore(b: BackupFile) {
        db.useWriterConnection { it.immediateTransaction {
            dao.clearCards(); dao.clearLessons(); dao.clearDays(); dao.clearErrors()
            dao.clearAttempts(); dao.clearTests(); dao.clearHidden()
            dao.insertCards(b.cards); dao.insertLessons(b.lessons); dao.insertDays(b.days); dao.insertErrors(b.errors)
            dao.insertAttempts(b.speech); dao.insertTests(b.tests); dao.insertHidden(b.hidden)
        } }
        prefs.update { b.profile.copy(onboarded = true) }
    }
}

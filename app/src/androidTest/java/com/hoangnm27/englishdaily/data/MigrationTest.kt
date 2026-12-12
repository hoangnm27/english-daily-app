package com.hoangnm27.englishdaily.data

import androidx.room.Room
import androidx.room.testing.MigrationTestHelper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Progress written by an older version must still be there after the update. */
@RunWith(AndroidJUnit4::class)
class MigrationTest {
    private val name = "migration-test.db"

    @get:Rule
    val helper = MigrationTestHelper(InstrumentationRegistry.getInstrumentation(), AppDb::class.java)

    @Test fun v1ToV2KeepsProgress() {
        helper.createDatabase(name, 1).apply {
            execSQL("INSERT INTO LessonDone (id, kind, bestScore, lastScore, count, completedAt) VALUES ('g01', 'grammar', 90, 80, 2, 1)")
            execSQL("INSERT INTO DayLog (day, xp, seconds, tasks, checkScore, checkDetail) VALUES (20000, 50, 600, 'grammar', 70, '')")
            close()
        }
        helper.runMigrationsAndValidate(name, 2, true)

        val db = Room.databaseBuilder(InstrumentationRegistry.getInstrumentation().targetContext, AppDb::class.java, name).build()
        try {
            db.openHelper.writableDatabase.query("SELECT bestScore FROM LessonDone WHERE id = 'g01'").use {
                it.moveToFirst(); assertEquals(90, it.getInt(0))
            }
            db.openHelper.writableDatabase.query("SELECT xp FROM DayLog WHERE day = 20000").use {
                it.moveToFirst(); assertEquals(50, it.getInt(0))
            }
        } finally {
            db.close()
        }
    }
}

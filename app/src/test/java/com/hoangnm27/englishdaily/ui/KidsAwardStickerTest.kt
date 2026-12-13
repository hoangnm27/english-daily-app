package com.hoangnm27.englishdaily.ui

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.hoangnm27.englishdaily.data.AppDao
import com.hoangnm27.englishdaily.data.AppDb
import com.hoangnm27.englishdaily.data.BackupRepository
import com.hoangnm27.englishdaily.data.ContentRepository
import com.hoangnm27.englishdaily.data.DayLog
import com.hoangnm27.englishdaily.data.LearnerProfile
import com.hoangnm27.englishdaily.data.LessonDone
import com.hoangnm27.englishdaily.data.Prefs
import com.hoangnm27.englishdaily.data.ProfileStore
import com.hoangnm27.englishdaily.data.ProgressRepository
import com.hoangnm27.englishdaily.ui.kids.awardSticker
import com.hoangnm27.englishdaily.ui.platform.AiPort
import com.hoangnm27.englishdaily.ui.platform.AppServices
import com.hoangnm27.englishdaily.ui.platform.AudioClips
import com.hoangnm27.englishdaily.ui.platform.Platform
import com.hoangnm27.englishdaily.ui.platform.Speaker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.runBlocking
import okio.Path.Companion.toOkioPath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.lang.reflect.Proxy
import java.nio.file.Files

/** awardSticker works on any AppServices (it moved to common code): a fake with a real Prefs and an in-memory DAO. */
class KidsAwardStickerTest {
    private val lessons = mutableMapOf<String, LessonDone>()
    private val days = mutableMapOf<Long, DayLog>()

    @Suppress("UNCHECKED_CAST")
    private val dao: AppDao = Proxy.newProxyInstance(javaClass.classLoader, arrayOf(AppDao::class.java)) { _, m, args ->
        when (m.name) {
            "lesson" -> lessons[args[0] as String]
            "upsertLesson" -> { (args[0] as LessonDone).let { lessons[it.id] = it }; Unit }
            "day" -> days[args[0] as Long]
            "upsertDay" -> { (args[0] as DayLog).let { days[it.day] = it }; Unit }
            // ProgressRepository builds its flows when it is created; none of them is read here.
            else -> if (m.returnType == Flow::class.java) emptyFlow<Any>() else error("unexpected DAO call ${m.name}")
        }
    } as AppDao

    private fun withServices(block: suspend (AppServices) -> Unit) {
        val dir = Files.createTempDirectory("sticker").toFile()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        try {
            val prefs = Prefs(PreferenceDataStoreFactory.createWithPath(scope = scope) { dir.resolve("p.preferences_pb").toOkioPath() })
            val content = ContentRepository { path -> File("src/main/assets/$path").readText() }
            val progress = ProgressRepository(dao, content, prefs)
            val services = object : AppServices {
                override val profile: LearnerProfile get() = error("unused")
                override val db: AppDb get() = error("unused")
                override val content = content
                override val prefs = prefs
                override val device: com.hoangnm27.englishdaily.data.DevicePrefs get() = error("unused")
                override val progress = progress
                override val backup: BackupRepository get() = error("unused")
                override val profiles: ProfileStore get() = error("unused")
                override val tts: Speaker get() = error("unused")
                override val audio: AudioClips get() = error("unused")
                override val ai: AiPort? = null
                override val pron: com.hoangnm27.englishdaily.ui.platform.PronPort? = null
                override val platform: Platform get() = error("unused")
                override val scope = scope
            }
            runBlocking { block(services) }
        } finally {
            scope.cancel(); dir.deleteRecursively()
        }
    }

    @Test fun eachActivityGivesTheNextStickerAndFiveXpUntilAllAreOwned() = withServices { app ->
        val all = app.content.kids.pack.stickers
        assertTrue(all.size >= 3)
        assertEquals(all[0], app.awardSticker("a1"))
        assertEquals(all[1], app.awardSticker("a2"))
        assertEquals(all.take(2).joinToString(","), app.prefs.current().stickers)
        assertEquals(10, days.values.sumOf { it.xp })
        assertEquals(setOf("kid:a1", "kid:a2"), lessons.keys)
        repeat(all.size - 2) { assertTrue(app.awardSticker("b$it") != null) }
        assertNull(app.awardSticker("last"))
        assertEquals(all.joinToString(","), app.prefs.current().stickers)
    }
}

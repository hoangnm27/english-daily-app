package com.hoangnm27.englishdaily.data

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import okio.Path.Companion.toOkioPath
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** "The reminder card was answered" lives in Prefs but outside Profile, so a backup never carries it (v3.20.0). */
class NotifyAskedPrefsTest {
    private fun withPrefs(block: suspend (Prefs) -> Unit) {
        val dir = Files.createTempDirectory("notify").toFile()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        try {
            val store = PreferenceDataStoreFactory.createWithPath(scope = scope) { dir.resolve("p.preferences_pb").toOkioPath() }
            runBlocking { block(Prefs(store)) }
        } finally {
            scope.cancel(); dir.deleteRecursively()
        }
    }

    @Test fun startsFalseAndStaysTrueOnceMarked() = withPrefs { prefs ->
        assertFalse(prefs.notifyAsked.first())
        prefs.markNotifyAsked()
        prefs.markNotifyAsked()
        assertTrue(prefs.notifyAsked.first())
    }

    @Test fun profileUpdatesAndRestoresLeaveItAloneAndTheBackupDoesNotHaveIt() = withPrefs { prefs ->
        prefs.markNotifyAsked()
        prefs.update { it.copy(name = "x", reminderOn = true) }
        assertTrue(prefs.notifyAsked.first())
        val json = BackupFile.json.encodeToString(BackupFile.serializer(), BackupFile(profile = prefs.current()))
        assertFalse("notify_asked" in json)
        assertFalse("notifyAsked" in json)
        prefs.update { Profile(name = "restored", onboarded = true) }
        assertEquals(true, prefs.notifyAsked.first())
    }
}

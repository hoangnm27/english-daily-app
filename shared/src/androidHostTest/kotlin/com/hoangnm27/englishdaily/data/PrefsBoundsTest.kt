package com.hoangnm27.englishdaily.data

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import okio.Path.Companion.toOkioPath
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals

/** Values already on disk, and values written through [Prefs.update], both come back inside the UI's ranges (v3.22.0). */
class PrefsBoundsTest {
    private fun withPrefs(block: suspend (Prefs, androidx.datastore.core.DataStore<androidx.datastore.preferences.core.Preferences>) -> Unit) {
        val dir = Files.createTempDirectory("prefs").toFile()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        try {
            val store = PreferenceDataStoreFactory.createWithPath(scope = scope) { dir.resolve("p.preferences_pb").toOkioPath() }
            runBlocking { block(Prefs(store), store) }
        } finally {
            scope.cancel(); dir.deleteRecursively()
        }
    }

    @Test fun aStoredHourOf99ReadsAs23() = withPrefs { prefs, store ->
        store.edit { it[intPreferencesKey("reminder_h")] = 99; it[intPreferencesKey("hesitation_sec")] = 50; it[intPreferencesKey("speech_rate_x100")] = 4000 }
        val p = prefs.current()
        assertEquals(23, p.reminderHour)
        assertEquals(10, p.hesitationSec)
        assertEquals(SPEECH_RATE_MAX, p.speechRate)
    }

    @Test fun updateStoresTheCoercedValue() = withPrefs { prefs, store ->
        prefs.update { it.copy(reminderHour = 77, reminderMinute = 80, goalMinutes = 9999) }
        assertEquals(23, prefs.current().reminderHour)
        assertEquals(59, prefs.current().reminderMinute)
        assertEquals(240, prefs.current().goalMinutes)
    }

    @Test fun anUntouchedProfileKeepsItsDefaults() = withPrefs { prefs, _ ->
        assertEquals(Profile(), prefs.current())
        prefs.update { it.copy(name = "  Hoang ") }
        assertEquals("Hoang", prefs.current().name)
    }
}

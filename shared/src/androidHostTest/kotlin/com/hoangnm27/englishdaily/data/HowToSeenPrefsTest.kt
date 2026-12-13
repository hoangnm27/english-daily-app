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

/** The "Cách học" cards the learner has seen live in Prefs but outside Profile, so a backup never carries them. */
class HowToSeenPrefsTest {
    private fun withPrefs(block: suspend (Prefs) -> Unit) {
        val dir = Files.createTempDirectory("howto").toFile()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        try {
            val store = PreferenceDataStoreFactory.createWithPath(scope = scope) { dir.resolve("p.preferences_pb").toOkioPath() }
            runBlocking { block(Prefs(store)) }
        } finally {
            scope.cancel(); dir.deleteRecursively()
        }
    }

    @Test fun roundTripAddsKeysAndKeepsTheOthers() = withPrefs { prefs ->
        assertEquals(emptySet(), prefs.howToSeen.first())
        prefs.markHowToSeen("grammar")
        prefs.markHowToSeen("ipa")
        prefs.markHowToSeen("grammar")
        assertEquals(setOf("grammar", "ipa"), prefs.howToSeen.first())
    }

    @Test fun profileUpdatesLeaveItAloneAndTheBackupJsonDoesNotHaveIt() = withPrefs { prefs ->
        prefs.markHowToSeen("listen")
        prefs.update { it.copy(name = "x", level = "B1") }
        assertEquals(setOf("listen"), prefs.howToSeen.first())
        val json = BackupFile.json.encodeToString(BackupFile.serializer(), BackupFile(profile = prefs.current()))
        assertFalse("how_to_seen" in json)
        assertFalse("listen" in json)
        // A restore writes the profile only.
        prefs.update { Profile(name = "restored", onboarded = true) }
        assertTrue("listen" in prefs.howToSeen.first())
    }
}

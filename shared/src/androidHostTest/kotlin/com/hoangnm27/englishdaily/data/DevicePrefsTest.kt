package com.hoangnm27.englishdaily.data

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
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

/** The device-only file: the reminder card answer and the one-time migration (v3.20.0). It is never part of a profile backup. */
class DevicePrefsTest {
    private fun withDevice(block: suspend (DevicePrefs, Prefs) -> Unit) {
        val dir = Files.createTempDirectory("device").toFile()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        try {
            val device = DevicePrefs(PreferenceDataStoreFactory.createWithPath(scope = scope) { dir.resolve("device.preferences_pb").toOkioPath() })
            val profile = Prefs(PreferenceDataStoreFactory.createWithPath(scope = scope) { dir.resolve("profile.preferences_pb").toOkioPath() })
            runBlocking { block(device, profile) }
        } finally {
            scope.cancel(); dir.deleteRecursively()
        }
    }

    @Test fun startsFalseAndStaysTrueOnceMarked() = withDevice { device, _ ->
        assertFalse(device.notifyAsked.first())
        device.markNotifyAsked()
        device.markNotifyAsked()
        assertTrue(device.notifyAsked.first())
    }

    @Test fun anAlreadyOnboardedLearnerNeverSeesTheCardAfterTheUpgrade() = withDevice { device, _ ->
        assertFalse(device.migrated())
        device.migrate(alreadyOnboarded = true)
        assertTrue(device.migrated())
        assertTrue(device.notifyAsked.first())
    }

    @Test fun aNewLearnerStillGetsTheCardAndTheMigrationDoesNotRunAgain() = withDevice { device, _ ->
        device.migrate(alreadyOnboarded = false)
        assertTrue(device.migrated())
        assertFalse(device.notifyAsked.first())
        // The learner finishes onboarding later; a second start must not mark the card as answered.
        device.migrate(alreadyOnboarded = true)
        assertFalse(device.notifyAsked.first())
    }

    @Test fun theProfileFileAndItsBackupJsonCarryNothingOfIt() = withDevice { device, profile ->
        device.markNotifyAsked()
        profile.update { it.copy(name = "x", reminderOn = true) }
        val json = BackupFile.json.encodeToString(BackupFile.serializer(), BackupFile(profile = profile.current()))
        assertFalse("notify_asked" in json)
        assertFalse("notifyAsked" in json)
        profile.update { Profile(name = "restored", onboarded = true) }
        assertTrue(device.notifyAsked.first())
    }

    @Test fun aDownloadIdIsKeptPerModelUntilCleared() = withDevice { device, _ ->
        assertEquals(null, device.downloadId("tutor"))
        device.setDownloadId("tutor", 41L)
        device.setDownloadId("pron", 7L)
        assertEquals(41L, device.downloadId("tutor"))
        assertEquals(7L, device.downloadId("pron"))
        device.setDownloadId("tutor", null)
        assertEquals(null, device.downloadId("tutor"))
        assertEquals(7L, device.downloadId("pron"))
    }

    @Test fun theGateThrottleSurvivesAReopenedStore() {
        val dir = Files.createTempDirectory("gate").toFile()
        try {
            val now = 5_000_000L
            fun open(scope: CoroutineScope) = DevicePrefs(PreferenceDataStoreFactory.createWithPath(scope = scope) { dir.resolve("device.preferences_pb").toOkioPath() })
            val first = CoroutineScope(SupervisorJob() + Dispatchers.IO)
            runBlocking {
                val d = open(first)
                repeat(5) { d.gateMiss(now) }
                assertEquals(30, d.gateState(now).lockLeftSec(now))
            }
            // The file is released only when the first scope has finished; a plain cancel() races the second open.
            runBlocking { first.coroutineContext[Job]!!.cancelAndJoin() }
            // A new process: a new DataStore over the same file still sees the lock.
            val second = CoroutineScope(SupervisorJob() + Dispatchers.IO)
            runBlocking {
                val d = open(second)
                assertEquals(GateState(5, now + 30_000), d.gateState(now))
                // Later, the lock has run out; the count stays.
                assertEquals(GateState(5, 0), d.gateState(now + 31_000))
                d.gateOk()
                assertEquals(GateState(), d.gateState(now))
            }
            runBlocking { second.coroutineContext[Job]!!.cancelAndJoin() }
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test fun aStoredLockHoursAheadIsCutToFifteenMinutes() = withDevice { device, _ ->
        val now = 1_000L
        repeat(5) { device.gateMiss(now) }
        assertEquals(30, device.gateState(now).lockLeftSec(now))
        // The clock set back three hours makes the same stored lock look hours away: it is cut to 15 minutes.
        val earlier = now - 3 * 60 * 60 * 1000L
        assertEquals(900, device.gateState(earlier).lockLeftSec(earlier))
    }
}

package com.hoangnm27.englishdaily.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

/**
 * State of this phone, not of a learner: it lives in its own small DataStore file ([FILE]), which Android backup rules
 * leave out. A restore onto another phone therefore brings the profile and progress but not these answers, which belong
 * to the system on this device (for example whether the notification question was already put to the learner here).
 */
class DevicePrefs(private val dataStore: DataStore<Preferences>) {
    private object K {
        val notifyAsked = booleanPreferencesKey("notify_asked")
        val migrated = booleanPreferencesKey("migrated_3_20")
        val gateFails = intPreferencesKey("gate_fails")
        val gateUntil = longPreferencesKey("gate_until")
    }

    /** True once the learner answered the one-time reminder card on this phone (accepted or put off). */
    val notifyAsked: Flow<Boolean> = dataStore.data.map { it[K.notifyAsked] ?: false }

    suspend fun markNotifyAsked() {
        dataStore.edit { it[K.notifyAsked] = true }
    }

    /**
     * Runs once per phone, at the first start of the version that has the reminder card: a learner who was already
     * onboarded before it (they chose their reminder in the old first run) never sees the card. A new learner, not yet
     * onboarded, still gets it after their first lesson. Later calls change nothing.
     */
    suspend fun migrate(alreadyOnboarded: Boolean) {
        dataStore.edit {
            if (it[K.migrated] == true) return@edit
            it[K.migrated] = true
            if (alreadyOnboarded) it[K.notifyAsked] = true
        }
    }

    /**
     * The DownloadManager job id of the model download in progress for [model] ("tutor", "pron"), or null when none.
     * It lives here (device only) so that a restarted app follows the job that is already running instead of
     * starting a second one; a job id means nothing on another phone.
     */
    suspend fun downloadId(model: String): Long? = dataStore.data.first()[longPreferencesKey("dl_$model")]

    suspend fun setDownloadId(model: String, id: Long?) {
        dataStore.edit { if (id == null) it.remove(longPreferencesKey("dl_$model")) else it[longPreferencesKey("dl_$model")] = id }
    }

    /** The parent gate's miss count and lock, cut to what is believable at [now] (see [GateState.normalized]). */
    suspend fun gateState(now: Long): GateState = read(dataStore.data.first()).normalized(now)

    /** Records a wrong answer at the parent gate and returns the new state. Read and write happen in one edit. */
    suspend fun gateMiss(now: Long): GateState {
        var result = GateState()
        dataStore.edit {
            result = read(it).normalized(now).miss(now)
            it[K.gateFails] = result.fails
            it[K.gateUntil] = result.lockedUntil
        }
        return result
    }

    /** A right answer at the parent gate: the count and the lock are cleared. */
    suspend fun gateOk() {
        dataStore.edit { it.remove(K.gateFails); it.remove(K.gateUntil) }
    }

    private fun read(p: Preferences) = GateState((p[K.gateFails] ?: 0).coerceIn(0, 1000), p[K.gateUntil] ?: 0L)

    /** True when [migrate] has run on this phone. */
    suspend fun migrated(): Boolean = dataStore.data.first()[K.migrated] == true

    companion object {
        /** The DataStore file name (without extension): `device.preferences_pb`. Excluded from Android backup. */
        const val FILE = "device"
    }
}

package com.hoangnm27.englishdaily.data

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.preferencesDataStoreFile
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

/**
 * One DataStore per file for the whole process (DataStore forbids two instances on one file).
 * "profile" is the file the single-profile app used, so profile 1 keeps its settings.
 */
private object Stores {
    private val map = HashMap<String, DataStore<Preferences>>()
    @Synchronized
    fun get(context: Context, name: String): DataStore<Preferences> = map.getOrPut(name) {
        PreferenceDataStoreFactory.create { context.applicationContext.preferencesDataStoreFile(name) }
    }
}

@kotlinx.serialization.Serializable
data class Profile(
    val onboarded: Boolean = false,
    val name: String = "",
    val goalMinutes: Int = 30,
    val accent: String = "UK",          // UK (default) | US | MIX
    val level: String = "A1",           // CEFR estimate
    val reminderHour: Int = 20,
    val reminderMinute: Int = 0,
    val reminderOn: Boolean = true,
    val aiBackend: String = "CPU",      // CPU | GPU
    val speechRate: Float = 0.9f,
    val hesitationSec: Int = 5,
    val darkMode: String = "system",    // system | light | dark
    val stickers: String = "",          // kids: comma separated sticker code points, in the order earned
    val bonusDay: Long = 0,             // kids: epoch day of the parent's extra time
    val bonusMinutes: Int = 0,          // kids: extra minutes granted that day
    val voice: String = "",             // TTS voice name chosen in Settings; empty = the engine's default for the accent
    val highPitch: Boolean = true,      // kids: read a little higher, which children find friendlier
    /** Learning tracks (ADR 0009). null = never chosen (profiles made before 3.4.0): no filter. Empty = daily life only. */
    val tracks: Set<String>? = null,
)

class Prefs(context: Context, storeName: String = "profile") {
    private val dataStore = Stores.get(context, storeName)

    private object K {
        val onboarded = booleanPreferencesKey("onboarded")
        val name = stringPreferencesKey("name")
        val goal = intPreferencesKey("goal")
        val accent = stringPreferencesKey("accent")
        val level = stringPreferencesKey("level")
        val rh = intPreferencesKey("reminder_h")
        val rm = intPreferencesKey("reminder_m")
        val ron = booleanPreferencesKey("reminder_on")
        val ai = stringPreferencesKey("ai_backend")
        val rate = intPreferencesKey("speech_rate_x100")
        val hes = intPreferencesKey("hesitation_sec")
        val dark = stringPreferencesKey("dark_mode")
        val stickers = stringPreferencesKey("stickers")
        val bonusDay = androidx.datastore.preferences.core.longPreferencesKey("bonus_day")
        val bonusMin = intPreferencesKey("bonus_min")
        val voice = stringPreferencesKey("voice")
        val highPitch = booleanPreferencesKey("high_pitch")
        val tracks = stringPreferencesKey("tracks")
    }

    val profile: Flow<Profile> = dataStore.data.map { it.toProfile() }

    suspend fun current(): Profile = profile.first()

    private fun Preferences.toProfile() = Profile(
        onboarded = this[K.onboarded] ?: false,
        name = this[K.name] ?: "",
        goalMinutes = this[K.goal] ?: 30,
        accent = this[K.accent] ?: "UK",
        level = this[K.level] ?: "A1",
        reminderHour = this[K.rh] ?: 20,
        reminderMinute = this[K.rm] ?: 0,
        reminderOn = this[K.ron] ?: true,
        aiBackend = this[K.ai] ?: "CPU",
        speechRate = (this[K.rate] ?: 90) / 100f,
        hesitationSec = this[K.hes] ?: 5,
        darkMode = this[K.dark] ?: "system",
        stickers = this[K.stickers] ?: "",
        bonusDay = this[K.bonusDay] ?: 0L,
        bonusMinutes = this[K.bonusMin] ?: 0,
        voice = this[K.voice] ?: "",
        highPitch = this[K.highPitch] ?: true,
        tracks = Tracks.parse(this[K.tracks]),
    )

    suspend fun update(block: (Profile) -> Profile) {
        dataStore.edit { p ->
            val n = block(p.toProfile())
            p[K.onboarded] = n.onboarded
            p[K.name] = n.name
            p[K.goal] = n.goalMinutes
            p[K.accent] = n.accent
            p[K.level] = n.level
            p[K.rh] = n.reminderHour
            p[K.rm] = n.reminderMinute
            p[K.ron] = n.reminderOn
            p[K.ai] = n.aiBackend
            p[K.rate] = (n.speechRate * 100).toInt()
            p[K.hes] = n.hesitationSec
            p[K.dark] = n.darkMode
            p[K.stickers] = n.stickers
            p[K.bonusDay] = n.bonusDay
            p[K.bonusMin] = n.bonusMinutes
            p[K.voice] = n.voice
            p[K.highPitch] = n.highPitch
            // The key stays absent until the learner chooses, so "never chosen" is not turned into "none".
            n.tracks?.let { p[K.tracks] = Tracks.format(it) }
        }
    }
}

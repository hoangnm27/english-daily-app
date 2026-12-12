package com.hoangnm27.englishdaily.data

import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.core.DataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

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

/** A profile's settings. [dataStore] comes from the platform (one instance per file per process). */
class Prefs(private val dataStore: DataStore<Preferences>) {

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
        val bonusDay = longPreferencesKey("bonus_day")
        val bonusMin = intPreferencesKey("bonus_min")
        val voice = stringPreferencesKey("voice")
        val highPitch = booleanPreferencesKey("high_pitch")
        val tracks = stringPreferencesKey("tracks")
        /** UI state, not part of [Profile] and so not in backups: the epoch day the error review was last finished. */
        val errorsReviewedDay = longPreferencesKey("errors_reviewed_day")
        /** UI state, not part of [Profile] and so not in backups: the "Cách học" cards the learner has already seen. */
        val howToSeen = stringSetPreferencesKey("how_to_seen")
        /** UI state, not part of [Profile] and so not in backups: the one-time reminder card was answered (accepted or put off). */
        val notifyAsked = booleanPreferencesKey("notify_asked")
    }

    val profile: Flow<Profile> = dataStore.data.map { it.toProfile() }

    suspend fun current(): Profile = profile.first()

    /** The epoch day the error-review drill was last finished; 0 = never. Kept outside [Profile], so backups skip it. */
    val errorsReviewedDay: Flow<Long> = dataStore.data.map { it[K.errorsReviewedDay] ?: 0L }

    suspend fun setErrorsReviewedDay(day: Long) {
        dataStore.edit { it[K.errorsReviewedDay] = day }
    }

    /** Keys of the "Cách học" cards already seen (one per list screen). Kept outside [Profile], so backups skip it. */
    val howToSeen: Flow<Set<String>> = dataStore.data.map { it[K.howToSeen] ?: emptySet() }

    suspend fun markHowToSeen(key: String) {
        dataStore.edit { it[K.howToSeen] = (it[K.howToSeen] ?: emptySet()) + key }
    }

    /** True once the learner answered the reminder card on the completion screen. Kept outside [Profile], so backups skip it. */
    val notifyAsked: Flow<Boolean> = dataStore.data.map { it[K.notifyAsked] ?: false }

    suspend fun markNotifyAsked() {
        dataStore.edit { it[K.notifyAsked] = true }
    }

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

package com.hoangnm27.englishdaily

import android.app.Application
import kotlinx.coroutines.launch
import com.hoangnm27.englishdaily.ai.Tutor
import com.hoangnm27.englishdaily.core.AudioPlayer
import com.hoangnm27.englishdaily.core.CrashLog
import com.hoangnm27.englishdaily.core.shouldReleaseModels
import com.hoangnm27.englishdaily.core.Tts
import com.hoangnm27.englishdaily.data.createAppDb
import com.hoangnm27.englishdaily.data.BackupRepository
import com.hoangnm27.englishdaily.data.ContentRepository
import com.hoangnm27.englishdaily.data.LearnerProfile
import com.hoangnm27.englishdaily.data.Prefs
import com.hoangnm27.englishdaily.data.DevicePrefs
import com.hoangnm27.englishdaily.data.PrefsStores
import okio.Path.Companion.toOkioPath
import com.hoangnm27.englishdaily.data.ProfileStore
import com.hoangnm27.englishdaily.data.ProgressRepository
import com.hoangnm27.englishdaily.pron.PhonemeEngine
import java.io.File
import com.hoangnm27.englishdaily.ui.platform.AiPort
import com.hoangnm27.englishdaily.ui.platform.AppServices

/** Services shared by every profile: voices, models, course content, the profile list. */
class Shared(app: EnglishDailyApp) {
    val content = ContentRepository { path -> app.assets.open(path).bufferedReader(Charsets.UTF_8).use { it.readText() } }
    val device = DevicePrefs(PrefsStores.get(app, DevicePrefs.FILE))
    val tts = Tts(app)
    val audio = AudioPlayer(app)
    val tutor = Tutor(app, device)
    val pron = PhonemeEngine(app, device)
    val profiles = ProfileStore(File(app.filesDir, "profiles.json").toOkioPath())
    val platform = AndroidPlatform(app)

    /**
     * Start-up check for models downloaded before 3.22.0 (no marker yet): hashes each correctly sized file once,
     * writes its marker, or deletes a file that does not match. Run on Dispatchers.IO; never loads a model.
     */
    suspend fun migrateModels() {
        runCatching { pron.migrateLegacy() }
        runCatching { tutor.migrateLegacy() }
    }
}

/**
 * Hand-made dependency container for the active profile: its own database and settings, plus the
 * shared services. Switching profile builds a new container (see [EnglishDailyApp.switchProfile]).
 */
class AppContainer(app: EnglishDailyApp, shared: Shared, override val profile: LearnerProfile) : AppServices {
    override val db = createAppDb(app, profile.dbName)
    override val content = shared.content
    override val prefs = Prefs(PrefsStores.get(app, profile.prefsName))
    override val device = shared.device
    override val progress = ProgressRepository(db.dao(), content, prefs)
    override val backup = BackupRepository(db, prefs)
    override val tts = shared.tts
    override val audio = shared.audio
    val tutor = shared.tutor
    override val ai: AiPort get() = tutor
    override val pron: PhonemeEngine = shared.pron
    override val profiles = shared.profiles
    override val platform = shared.platform
    override val scope = app.appScope

    // Once per phone: a learner onboarded before the reminder card existed does not get it (see DevicePrefs.migrate).
    init { scope.launch { device.migrate(prefs.current().onboarded) } }
}

class EnglishDailyApp : Application() {
    lateinit var shared: Shared
        private set
    lateinit var container: AppContainer
        private set

    /** The resumed activity, for intents that should open on top of it (set by MainActivity). */
    @Volatile var currentActivity: android.app.Activity? = null

    /** Work that must outlive an activity, such as saving study time while the activity finishes. */
    val appScope = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob() + kotlinx.coroutines.Dispatchers.Default)

    override fun onCreate() {
        super.onCreate()
        CrashLog.install(this, BuildConfig.VERSION_NAME)
        shared = Shared(this)
        container = AppContainer(this, shared, shared.profiles.state.value.active)
        appScope.launch(kotlinx.coroutines.Dispatchers.IO) { shared.migrateModels() }
        // Parse the course JSON off the main thread at start-up, so the first screens open without a stall.
        kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Default).launch {
            with(container.content) { grammar; vocab; listening; shadowing; speaking; ipa; sources; global; phrasebank; placement; accents; personas; kids }
        }
    }

    /**
     * When the system asks for memory and the app is no longer in front, the two AI models are closed. The next use loads
     * them again (the Tutor is also reached through Speaking and Email, so a per-screen timer would miss uses). Launched
     * in the app scope: a running completion holds the model lock for seconds and the main thread must not wait for it.
     */
    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (!shouldReleaseModels(level) || !::shared.isInitialized) return
        appScope.launch {
            runCatching { shared.tutor.release() }
            runCatching { shared.pron.release() }
        }
    }

    /** Makes [id] the active profile and rebuilds the container; the caller restarts the activity. */
    suspend fun switchProfile(id: Int) {
        shared.profiles.setActive(id)
        val p = shared.profiles.state.value.active
        if (p.id == container.profile.id) return
        container = AppContainer(this, shared, p)
        // The old profile's database stays open. Closing it (5 s after the switch, until 3.6.0) crashed the app
        // when a screen of the old profile was still writing: "connection pool has been closed" (crash log of
        // 2026-12-09, 3.0.1). Profile switches are rare, an idle Room database costs one open file, and the
        // process ending releases it.
    }

    /** Deletes a profile that is not active, with its database and settings files. */
    suspend fun deleteProfile(id: Int) {
        val p = shared.profiles.state.value.profiles.firstOrNull { it.id == id } ?: return
        if (id == 1 || id == container.profile.id) return
        shared.profiles.remove(id)
        deleteDatabase(p.dbName)
        File(filesDir, "datastore/${p.prefsName}.preferences_pb").delete()
    }
}

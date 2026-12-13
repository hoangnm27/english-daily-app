package com.hoangnm27.englishdaily.ios

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.ComposeUIViewController
import com.hoangnm27.englishdaily.data.AppDb
import com.hoangnm27.englishdaily.data.BackupRepository
import com.hoangnm27.englishdaily.data.ContentRepository
import com.hoangnm27.englishdaily.data.LearnerProfile
import com.hoangnm27.englishdaily.data.Prefs
import com.hoangnm27.englishdaily.data.PrefsStores
import com.hoangnm27.englishdaily.data.ProfileStore
import com.hoangnm27.englishdaily.data.ProgressRepository
import com.hoangnm27.englishdaily.data.createAppDb
import com.hoangnm27.englishdaily.data.today
import com.hoangnm27.englishdaily.ai.aiSmokeLine
import com.hoangnm27.englishdaily.ai.tutorFeatureOn
import com.hoangnm27.englishdaily.ios.bridge.IosBridges
import com.hoangnm27.englishdaily.ui.App
import com.hoangnm27.englishdaily.ui.LocalStudyActivity
import com.hoangnm27.englishdaily.ui.LocalStudyClock
import com.hoangnm27.englishdaily.ui.REMINDER_XP
import com.hoangnm27.englishdaily.ui.SessionClock
import com.hoangnm27.englishdaily.ui.reminderKey
import com.hoangnm27.englishdaily.ui.kids.KidsRoot
import com.hoangnm27.englishdaily.ui.components.LocalProfileSwitcher
import com.hoangnm27.englishdaily.ui.platform.AiPort
import com.hoangnm27.englishdaily.ui.platform.AppServices
import com.hoangnm27.englishdaily.ui.platform.Platform
import com.hoangnm27.englishdaily.ui.platform.PronPort
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okio.Path.Companion.toPath
import platform.AVFAudio.AVAudioSessionInterruptionNotification
import platform.Foundation.NSNotificationCenter
import platform.Foundation.NSOperationQueue
import platform.Foundation.NSSystemTimeZoneDidChangeNotification
import platform.UIKit.UIApplicationDidBecomeActiveNotification
import platform.UIKit.UIApplicationWillResignActiveNotification
import platform.UIKit.UIViewController

/** The active profile's services on iPhone: its own database and settings, plus the shared voice and content. */
class IosContainer(root: IosRootState, override val profile: LearnerProfile) : AppServices {
    override val db: AppDb = createAppDb(IosStorage.dir + "/" + profile.dbName)
    override val content: ContentRepository = root.content
    override val prefs = Prefs(PrefsStores.get(IosStorage.dir, profile.prefsName))
    override val device = root.device
    override val progress = ProgressRepository(db.dao(), content, prefs)
    override val backup = BackupRepository(db, prefs)
    override val profiles: ProfileStore = root.profiles
    override val tts = root.tts
    override val audio = root.audio
    override val ai: AiPort? = root.tutor
    override val pron: PronPort? = root.pron
    override val platform: Platform = root.platform
    override val scope: CoroutineScope = root.scope

    // Once per phone: a learner onboarded before the reminder card existed does not get it (see DevicePrefs.migrate).
    init { scope.launch { device.migrate(prefs.current().onboarded) } }
}

/** Services shared by every profile, the active container, profile switching, study time and messages. */
class IosRootState(val bridges: IosBridges = IosBridges()) {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    val device = com.hoangnm27.englishdaily.data.DevicePrefs(PrefsStores.get(IosStorage.dir, com.hoangnm27.englishdaily.data.DevicePrefs.FILE))
    val content = ContentRepository { IosStorage.bundleText(it) }
    val profiles = ProfileStore((IosStorage.dir + "/profiles.json").toPath())
    /** The pronunciation engine: one for every profile, as on Android; null in a build without ONNX Runtime. */
    val pron: PronPort? = IosPron.create(bridges, scope)
    val tts = IosTts()
    val audio = IosAudio()
    // The system model decides at start whether the tutor exists at all (a device that can never run it has none);
    // a transient reason (not ready, not enabled) keeps it, and the screen shows the reason with a retry.
    val tutor: IosTutor? = bridges.tutor?.let { b -> IosTutor(b, scope, bridges.log).takeIf { tutorFeatureOn(it.availability()) } }
    val platform = IosPlatform(this)
    val container = MutableStateFlow(IosContainer(this, profiles.state.value.active))
    val message = MutableStateFlow<String?>(null)
    val reminders = IosReminderScheduler(scope)
    private var messageJob: Job? = null

    // Adults: time without a touch, key press or audio for 5 minutes stops counting. Kids: real time in front, for the daily limit.
    val clock = SessionClock<IosContainer>(
        { c, sec -> c.scope.launch { c.progress.addSeconds(sec) } },
        { c -> if (c.profile.age.isKid) null else SessionClock.IDLE_MS },
    )
    /** Reported by the UI on every touch, key press, typed character and while audio plays. */
    val activity: () -> Unit = { clock.activity(now()) }
    private fun now(): Long = platform.uptimeMillis()
    private var ticker: Job? = null

    private val _refresh = MutableStateFlow(0)
    /** Counts the times the date or time zone may have changed under the app (it became active, the zone changed). */
    val refresh: StateFlow<Int> = _refresh

    fun toast(text: String, long: Boolean) {
        messageJob?.cancel()
        message.value = text
        messageJob = MainScope().launch { delay(if (long) 3500 else 2000); message.value = null }
    }

    /** Applies the Android MainActivity's study-time rules to the app becoming active and resigning. */
    fun startClock() {
        val center = NSNotificationCenter.defaultCenter
        center.addObserverForName(UIApplicationDidBecomeActiveNotification, null, NSOperationQueue.mainQueue) { _ -> resumed() }
        center.addObserverForName(UIApplicationWillResignActiveNotification, null, NSOperationQueue.mainQueue) { _ -> paused() }
        // A new time zone can change today's date and the hour the reminder fires at.
        center.addObserverForName(NSSystemTimeZoneDidChangeNotification, null, NSOperationQueue.mainQueue) { _ -> _refresh.value++ }
        // A call or Siri takes the audio: stop listening and speaking; they restart only on the next tap.
        center.addObserverForName(AVAudioSessionInterruptionNotification, null, NSOperationQueue.mainQueue) { _ ->
            IosSpeech.cancelAll(); tts.stop(); audio.stop()
        }
        resumed()
    }

    private fun resumed() {
        // The permission, the date or today's XP may have changed while the app was away: the UI collects todayLog again.
        _refresh.value++
        clock.resume(now(), container.value)
        ticker?.cancel()
        ticker = MainScope().launch { while (true) { delay(SessionClock.TICK_MS); clock.tick(now()) } }
    }

    private fun paused() {
        ticker?.cancel()
        IosSpeech.cancelAll()
        clock.pause(now())
        tts.stop()
        audio.stop()
    }

    /** Makes [id] the active profile: the time so far goes to the profile being left, then a fresh composition. */
    suspend fun switchProfile(id: Int) {
        profiles.setActive(id)
        val p = profiles.state.value.active
        if (p.id == container.value.profile.id) return
        tts.stop()
        val next = IosContainer(this, p)
        clock.switchTo(now(), next)
        container.value = next
    }

    suspend fun deleteProfile(id: Int) {
        val p = profiles.state.value.profiles.firstOrNull { it.id == id } ?: return
        if (id == 1 || id == container.value.profile.id) return
        profiles.remove(id)
        listOf("", "-wal", "-shm").forEach { IosStorage.delete(IosStorage.dir + "/" + p.dbName + it) }
        IosStorage.delete(IosStorage.dir + "/datastore/" + p.prefsName + ".preferences_pb")
    }

    /** Parses every content file, as the Android app does at start, and returns how many loaded. */
    suspend fun warmUp(): Int = withContext(Dispatchers.Default) {
        with(content) {
            listOf({ grammar }, { vocab }, { listening }, { shadowing }, { speaking }, { ipa }, { sources }, { global },
                { phrasebank }, { placement }, { accents }, { personas }, { kids })
                .count { runCatching { it() }.onFailure { e -> println("BIKID content failed: $e") }.isSuccess }
        }
    }
}

@Composable
fun IosRoot(root: IosRootState) {
    val c by root.container.collectAsState()
    val message by root.message.collectAsState()
    LaunchedEffect(Unit) {
        val n = root.warmUp()
        // home=1: the learner has finished onboarding, so the app opens on Home; 0: it opens on onboarding.
        val onboarded = runCatching { c.prefs.profile.first().onboarded }.getOrDefault(false)
        // Before the ready line, so a smoke test that waits for "BIKID ready" always finds it (plan v3.23.0, F2).
        println(aiSmokeLine(root.bridges.tutor?.availability(), root.bridges.phoneme != null))
        println("BIKID ready content=$n home=${if (onboarded) 1 else 0}")
    }
    DisposableEffect(Unit) { IosReminders.install(); root.startClock(); onDispose { } }
    // Reschedules the reminders on any change of the settings or of today's XP (so "20 XP today" removes today's).
    // todayLog fixes its day when collected, so it is collected again after local midnight, and after the app was
    // away (a timer does not count the time the phone slept, so it cannot be trusted to have fired at midnight).
    val refresh by root.refresh.collectAsState()
    var day by remember { mutableLongStateOf(today()) }
    LaunchedEffect(refresh) {
        day = today()
        while (true) { delay(millisToNextMidnight()); day = today() }
    }
    LaunchedEffect(c, day, refresh) {
        // Only what decides the schedule restarts it; earning more XP or a profile edit elsewhere does not.
        combine(c.prefs.profile, c.progress.todayLog) { p, log -> reminderKey(p, c.profile.age.isKid, log?.xp ?: 0) }
            .distinctUntilChanged()
            .collect { k ->
                root.reminders.update(
                    ReminderInputs(k.on, k.hour, k.minute, k.onboarded, k.isKid, if (k.studiedToday) REMINDER_XP else 0) { c.db.dao().allDaysDesc() },
                )
            }
    }
    val settingsExtras = remember { iosSettingsExtras() }
    val switcher: (Int) -> Unit = { id -> root.scope.launch { root.switchProfile(id) } }
    Box(Modifier.fillMaxSize()) {
        CompositionLocalProvider(LocalProfileSwitcher provides switcher, LocalStudyClock provides root.clock, LocalStudyActivity provides root.activity) {
            // A new composition per profile: a fresh back stack, as the new activity gives on Android.
            key(c.profile.id) {
                if (c.profile.age.isKid) KidsRoot(c, iosPronKidsRoutes, pronLabReady = { c.pron?.labReady() == true })
                else App(c, settingsExtras, iosAllRoutes)
            }
        }
        AnimatedVisibility(
            message != null, enter = fadeIn(), exit = fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 96.dp, start = 24.dp, end = 24.dp),
        ) {
            Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.inverseSurface) {
                Text(message.orEmpty(), color = MaterialTheme.colorScheme.inverseOnSurface, modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp))
            }
        }
    }
}

/** Entry point called from Swift. */
@OptIn(ExperimentalForeignApi::class)
fun MainViewController(bridges: IosBridges): UIViewController {
    val root = IosRootState(bridges)
    CrashHook.install(root.platform.versionName)
    // Compose Multiplatform 1.11 turns the left-edge back swipe on by default; it pops the navigation back stack
    // and reaches PlatformBackHandler, as Android's back gesture does.
    return ComposeUIViewController { IosRoot(root) }
}

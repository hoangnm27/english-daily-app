package com.hoangnm27.englishdaily

import com.hoangnm27.englishdaily.ui.App
import com.hoangnm27.englishdaily.ui.androidRoutes
import com.hoangnm27.englishdaily.ui.screens.androidSettingsExtras
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.lifecycle.lifecycleScope
import com.hoangnm27.englishdaily.widget.BikidWidget
import com.hoangnm27.englishdaily.data.Profile
import com.hoangnm27.englishdaily.notify.Reminder
import com.hoangnm27.englishdaily.ui.AppNav
import com.hoangnm27.englishdaily.ui.components.LocalApp
import com.hoangnm27.englishdaily.ui.theme.EnglishDailyTheme
import com.hoangnm27.englishdaily.ui.components.LocalProfileSwitcher
import com.hoangnm27.englishdaily.ui.SessionClock
import com.hoangnm27.englishdaily.ui.LocalStudyActivity
import com.hoangnm27.englishdaily.ui.LocalStudyClock
import com.hoangnm27.englishdaily.ui.androidKidsRoutes
import com.hoangnm27.englishdaily.ui.kids.KidsRoot
import com.hoangnm27.englishdaily.ui.kids.isKidNight
import com.hoangnm27.englishdaily.ui.kids.kidLocalHour
import com.hoangnm27.englishdaily.ui.kids.rememberKidNight
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import com.hoangnm27.englishdaily.ui.theme.WindowTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private var ticker: Job? = null
    private var switching = false
    // The latest save the clock started, so the widget refresh on pause can wait for it.
    private var lastSave: Job? = null
    // Whether the kids' Phòng phát âm tile shows: read from the model's marker once per resume, not on every recomposition.
    private var pronLabReady by mutableStateOf(false)
    private fun now() = android.os.SystemClock.elapsedRealtime()

    // Study time: counted from resume to pause and saved every minute, to the container (profile) it belongs to.
    // The kids' daily limit reads it through LocalStudyClock. The widget is refreshed on pause, after any save.
    // Adults: time without a touch, key press or audio for 5 minutes stops counting. Kids: real time in front, for the daily limit.
    private val clock = SessionClock<AppContainer>(
        { c, sec -> lastSave = c.scope.launch { c.progress.addSeconds(sec) } },
        { c -> if (c.profile.age.isKid) null else SessionClock.IDLE_MS },
    )
    private val studyActivity: () -> Unit = { clock.activity(now()) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as EnglishDailyApp
        val c = app.container
        pronLabReady = app.shared.pron.labReady()
        // Switching profile rebuilds the container, then starts a fresh activity so every screen gets the new
        // one. Not recreate(): that restores the old navigation back stack, which could put a child straight
        // into the parent area, or keep an adult on the screen they switched from.
        // The first tap wins: the screen stays touchable for a moment while the switch runs, and a second
        // touch on another profile card (a slip or a double tap) used to switch again to that profile.
        val switchProfile: (Int) -> Unit = sw@{ id ->
            if (!switching) switching = true else return@sw
            lifecycleScope.launch {
                app.switchProfile(id)
                // Time so far belongs to the profile being left; the clock saves it, then counts for the new one.
                clock.switchTo(now(), app.container)
                // The next activity's window is drawn before it reads any setting: give it the new profile's
                // colour now. Read through app.container (the new profile), never through c (the old one).
                val next = app.container
                val nextPrefs = next.prefs.profile.first()
                WindowTheme.apply(
                    this@MainActivity,
                    WindowTheme.wantedMode(next.profile.age.isKid, nextPrefs.darkMode, next.profile.age.isKid && isKidNight(kidLocalHour(), nextPrefs.kidNight)),
                )
                startActivity(Intent(this@MainActivity, MainActivity::class.java))
                finish()
            }
        }
        val settingsExtras = androidSettingsExtras()
        setContent {
            val profile by c.prefs.profile.collectAsState(initial = null)
            val p = profile
            LaunchedEffect(p?.aiBackend) { if (p != null) c.tutor.backend = p.aiBackend }
            LaunchedEffect(p?.reminderOn, p?.reminderHour, p?.reminderMinute) {
                // Reminders belong to the adult who installed the app, not to a child's profile.
                if (p != null && p.onboarded && !c.profile.age.isKid) Reminder.schedule(this@MainActivity, p.reminderHour, p.reminderMinute, p.reminderOn)
            }
            // Status and navigation bar icons follow the app's own theme, not only the system one:
            // with the system in dark mode and the app set to "Sáng", light icons on paper were invisible.
            val systemDark = isSystemInDarkTheme()
            // A kid is light, or dark in the evening when the parent chose it: the same rule the kids theme follows.
            val kidNight = rememberKidNight(c.profile.age.isKid && p?.kidNight == true)
            val appDark = if (c.profile.age.isKid) kidNight else when (p?.darkMode) { "dark" -> true; "light" -> false; else -> systemDark }
            if (p != null) {
                val mode = WindowTheme.wantedMode(c.profile.age.isKid, p.darkMode, kidNight)
                LaunchedEffect(mode) { WindowTheme.apply(this@MainActivity, mode) }
            }
            DisposableEffect(appDark) {
                val transparent = android.graphics.Color.TRANSPARENT
                val style = if (appDark) SystemBarStyle.dark(transparent) else SystemBarStyle.light(transparent, transparent)
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
                onDispose { }
            }
            CompositionLocalProvider(LocalApp provides c, LocalProfileSwitcher provides switchProfile, LocalStudyClock provides clock, LocalStudyActivity provides studyActivity) {
                if (c.profile.age.isKid) {
                    // Adults: App() applies the voice settings; KidsRoot applies the child's, with the optional higher pitch.
                    KidsRoot(c, androidKidsRoutes, pronLabReady = { pronLabReady })
                } else {
                    App(c, settingsExtras, androidRoutes)
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        val app = application as EnglishDailyApp
        app.currentActivity = this
        pronLabReady = app.shared.pron.labReady()
        clock.resume(now(), app.container)
        // Save the time every minute too, so a killed process (crash, force stop, update) loses at most
        // a minute of a child's daily limit instead of the whole session.
        ticker?.cancel()
        ticker = lifecycleScope.launch {
            while (true) {
                delay(SessionClock.TICK_MS)
                clock.tick(now())
            }
        }
    }

    override fun onPause() {
        super.onPause()
        val app = application as EnglishDailyApp
        if (app.currentActivity === this) app.currentActivity = null
        ticker?.cancel()
        ticker = null
        app.container.tts.stop()
        app.container.audio.stop() // a recorded clip must not go on playing behind a locked screen or another app
        lastSave = null
        clock.pause(now())
        // Always refresh the widget on pause, after the save that the pause started (a flush of 0 seconds saves nothing).
        val save = lastSave
        app.appScope.launch {
            save?.join()
            BikidWidget.refresh(applicationContext)
        }
    }
}

@Suppress("unused")
private fun Profile.isNew() = !onboarded

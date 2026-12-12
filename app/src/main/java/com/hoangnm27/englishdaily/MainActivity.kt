package com.hoangnm27.englishdaily

import com.hoangnm27.englishdaily.ui.App
import com.hoangnm27.englishdaily.ui.androidRoutes
import com.hoangnm27.englishdaily.ui.screens.androidSettingsExtras
import android.content.Intent
import android.os.Bundle
import android.os.SystemClock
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
import androidx.compose.runtime.remember
import androidx.lifecycle.lifecycleScope
import com.hoangnm27.englishdaily.widget.BikidWidget
import com.hoangnm27.englishdaily.data.Profile
import com.hoangnm27.englishdaily.notify.Reminder
import com.hoangnm27.englishdaily.ui.AppNav
import com.hoangnm27.englishdaily.ui.components.LocalApp
import com.hoangnm27.englishdaily.ui.theme.EnglishDailyTheme
import com.hoangnm27.englishdaily.ui.theme.KidsTheme
import com.hoangnm27.englishdaily.ui.components.LocalProfileSwitcher
import com.hoangnm27.englishdaily.ui.kids.KidsApp
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import com.hoangnm27.englishdaily.ui.theme.WindowTheme
import kotlinx.coroutines.launch

/** When the app came to the foreground (elapsed realtime), 0 while in the background; kids' time limit reads it. */
object Session {
    @Volatile var resumedAt = 0L
}

class MainActivity : ComponentActivity() {
    private var resumedAt = 0L
    // The container (profile) that the foreground time belongs to. Switching profile replaces
    // app.container before this activity pauses, so onPause must not read app.container.
    private var resumedContainer: AppContainer? = null
    private var ticker: Job? = null
    private var switching = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as EnglishDailyApp
        val c = app.container
        // Switching profile rebuilds the container, then starts a fresh activity so every screen gets the new
        // one. Not recreate(): that restores the old navigation back stack, which could put a child straight
        // into the parent area, or keep an adult on the screen they switched from.
        // The first tap wins: the screen stays touchable for a moment while the switch runs, and a second
        // touch on another profile card (a slip or a double tap) used to switch again to that profile.
        val switchProfile: (Int) -> Unit = sw@{ id ->
            if (!switching) switching = true else return@sw
            lifecycleScope.launch {
                // Time so far belongs to the profile being left: save it before the container changes.
                val now = SystemClock.elapsedRealtime()
                if (resumedAt > 0) c.progress.addSeconds(((now - resumedAt) / 1000).toInt().coerceAtMost(3 * 3600))
                resumedAt = now
                app.switchProfile(id)
                // The next activity's window is drawn before it reads any setting: give it the new profile's
                // colour now. Read through app.container (the new profile), never through c (the old one).
                val next = app.container
                WindowTheme.apply(
                    this@MainActivity,
                    WindowTheme.wantedMode(next.profile.age.isKid, if (next.profile.age.isKid) "light" else next.prefs.profile.first().darkMode),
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
            // Adults: App() applies the voice settings. Kids keep their own, with the optional higher pitch.
            if (c.profile.age.isKid) LaunchedEffect(p?.accent, p?.speechRate, p?.voice, p?.highPitch) {
                if (p != null) {
                    c.tts.accent = p.accent
                    c.tts.rate = p.speechRate
                    c.tts.voiceName = p.voice
                    c.tts.pitch = if (p.highPitch) 1.25f else 1f
                }
            }
            LaunchedEffect(p?.reminderOn, p?.reminderHour, p?.reminderMinute) {
                // Reminders belong to the adult who installed the app, not to a child's profile.
                if (p != null && p.onboarded && !c.profile.age.isKid) Reminder.schedule(this@MainActivity, p.reminderHour, p.reminderMinute, p.reminderOn)
            }
            // Status and navigation bar icons follow the app's own theme, not only the system one:
            // with the system in dark mode and the app set to "Sáng", light icons on paper were invisible.
            val systemDark = isSystemInDarkTheme()
            val appDark = if (c.profile.age.isKid) false else when (p?.darkMode) { "dark" -> true; "light" -> false; else -> systemDark }
            if (p != null) {
                val mode = WindowTheme.wantedMode(c.profile.age.isKid, p.darkMode)
                LaunchedEffect(mode) { WindowTheme.apply(this@MainActivity, mode) }
            }
            DisposableEffect(appDark) {
                val transparent = android.graphics.Color.TRANSPARENT
                val style = if (appDark) SystemBarStyle.dark(transparent) else SystemBarStyle.light(transparent, transparent)
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
                onDispose { }
            }
            CompositionLocalProvider(LocalApp provides c, LocalProfileSwitcher provides switchProfile) {
                if (c.profile.age.isKid) {
                    KidsTheme { if (p != null) KidsApp() }
                } else {
                    App(c, settingsExtras, androidRoutes)
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        (application as EnglishDailyApp).currentActivity = this
        resumedAt = SystemClock.elapsedRealtime()
        resumedContainer = (application as EnglishDailyApp).container
        Session.resumedAt = resumedAt
        // Save the time every minute too, so a killed process (crash, force stop, update) loses at most
        // a minute of a child's daily limit instead of the whole session.
        ticker?.cancel()
        ticker = lifecycleScope.launch {
            while (true) {
                delay(60_000)
                val app = application as EnglishDailyApp
                if (resumedContainer !== app.container) break
                val now = SystemClock.elapsedRealtime()
                val sec = ((now - resumedAt) / 1000).toInt()
                resumedAt = now
                Session.resumedAt = now
                app.container.progress.addSeconds(sec)
            }
        }
    }

    override fun onPause() {
        super.onPause()
        (application as EnglishDailyApp).let { if (it.currentActivity === this) it.currentActivity = null }
        ticker?.cancel()
        ticker = null
        val app = application as EnglishDailyApp
        val c = resumedContainer ?: app.container
        val sec = ((SystemClock.elapsedRealtime() - resumedAt) / 1000).toInt().coerceAtMost(3 * 3600)
        Session.resumedAt = 0L
        c.tts.stop()
        // After a profile switch the time was already saved for the profile that was left.
        if (c !== app.container) return
        app.appScope.launch {
            c.progress.addSeconds(sec)
            BikidWidget.refresh(applicationContext)
        }
    }
}

@Suppress("unused")
private fun Profile.isNew() = !onboarded

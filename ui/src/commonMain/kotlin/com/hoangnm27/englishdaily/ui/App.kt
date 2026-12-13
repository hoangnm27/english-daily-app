package com.hoangnm27.englishdaily.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import com.hoangnm27.englishdaily.data.Profile
import com.hoangnm27.englishdaily.ui.components.LocalApp
import com.hoangnm27.englishdaily.ui.platform.Speaker
import com.hoangnm27.englishdaily.ui.platform.AppServices
import com.hoangnm27.englishdaily.ui.screens.SettingsExtras
import com.hoangnm27.englishdaily.ui.theme.EnglishDailyTheme

/** Applies the profile's voice settings. Adults always read at normal pitch; kids read higher when [Profile.highPitch]. */
fun Speaker.applyProfileVoice(p: Profile, kid: Boolean) {
    accent = p.accent
    rate = p.speechRate
    voiceName = p.voice
    pitch = if (kid && p.highPitch) KID_PITCH else 1f
}

/** The raised pitch of a kid's voice (the phone has no child voice; an adult voice is lifted a little). */
const val KID_PITCH = 1.25f

/**
 * The adult app, shared by Android and iOS (docs/plans/phase-4a-ios-app.md): applies the voice settings, picks the
 * theme, and opens onboarding or Home. The platform root provides LocalProfileSwitcher and, on Android, the kids app.
 */
@Composable
fun App(services: AppServices, settingsExtras: SettingsExtras = SettingsExtras.None, extraRoutes: ExtraRoutes = { _, _ -> }) {
    val profile by services.prefs.profile.collectAsState(initial = null)
    val p = profile
    LaunchedEffect(p?.accent, p?.speechRate, p?.voice) {
        if (p != null) {
            services.tts.applyProfileVoice(p, kid = false)
        }
    }
    ProfileNameSync(services)
    CompositionLocalProvider(LocalApp provides services) {
        EnglishDailyTheme(darkMode = p?.darkMode ?: "system") {
            // Decided once, when the profile is first read: later profile edits must not reset navigation.
            val startOnboarding = remember(p != null) { p?.onboarded == false }
            StudyActivityRoot {
                StudyAudioActivity(services)
                if (p != null) AppNav(startOnboarding = startOnboarding, settingsExtras = settingsExtras, extraRoutes = extraRoutes)
            }
        }
    }
}

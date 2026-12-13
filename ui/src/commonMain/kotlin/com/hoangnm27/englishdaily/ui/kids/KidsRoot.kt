package com.hoangnm27.englishdaily.ui.kids

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.hoangnm27.englishdaily.ui.ExtraRoutes
import com.hoangnm27.englishdaily.ui.ProfileNameSync
import com.hoangnm27.englishdaily.ui.StudyActivityRoot
import com.hoangnm27.englishdaily.ui.StudyAudioActivity
import com.hoangnm27.englishdaily.ui.applyProfileVoice
import com.hoangnm27.englishdaily.ui.components.LocalApp
import com.hoangnm27.englishdaily.ui.platform.AppServices
import com.hoangnm27.englishdaily.ui.theme.KidsTheme

/**
 * The kids app for both platforms: the child's voice settings (with the optional higher pitch), the kids theme and
 * [KidsApp]. The platform root provides LocalProfileSwitcher and the study clock. [extraRoutes] and [pronLabReady]
 * are passed on to [KidsApp].
 */
@Composable
fun KidsRoot(services: AppServices, extraRoutes: ExtraRoutes = { _, _ -> }, pronLabReady: () -> Boolean = { false }) {
    val profile by services.prefs.profile.collectAsState(initial = null)
    val p = profile
    LaunchedEffect(p?.accent, p?.speechRate, p?.voice, p?.highPitch) {
        if (p != null) services.tts.applyProfileVoice(p, kid = true)
    }
    ProfileNameSync(services)
    CompositionLocalProvider(LocalApp provides services) {
        KidsTheme(night = rememberKidNight(p?.kidNight == true)) {
            StudyActivityRoot {
                StudyAudioActivity(services)
                if (p != null) KidsApp(extraRoutes, pronLabReady)
            }
        }
    }
}

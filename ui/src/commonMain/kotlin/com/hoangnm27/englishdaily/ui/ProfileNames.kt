package com.hoangnm27.englishdaily.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import com.hoangnm27.englishdaily.ui.platform.AppServices
import kotlinx.coroutines.flow.map

/**
 * Keeps the profile list's names right (the list is what the kids' parent area, the lock-out screen and the switcher read):
 * first every blank name is filled from that profile's own settings, then the active profile's name is followed whenever
 * onboarding or Settings saves it.
 */
@Composable
fun ProfileNameSync(services: AppServices) {
    LaunchedEffect(services) {
        services.profiles.repairBlankNames { p -> services.platform.prefsFor(p.prefsName).current().name }
        services.profiles.followName(services.profile.id, services.prefs.profile.map { it.name })
    }
}

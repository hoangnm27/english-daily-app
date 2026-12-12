package com.hoangnm27.englishdaily.ui.theme

import android.app.UiModeManager
import android.content.Context
import android.os.Build

/**
 * Keeps the window's first frame in the app's own theme. The window background comes from `values` (paper)
 * or `values-night` (graphite), picked by the night mode, so on API 31+ the app tells the system its own mode:
 * kid profiles are light (dark in the evening when a parent turned the kids night scheme on), adults follow "Sáng" / "Tối" / "Theo máy". Before API 31 the system's mode
 * decides and a mismatch can still show one frame of the other colour.
 *
 * UiModeManager has a setter for the app's mode but no getter, so the last value set is kept in a private
 * file. It is window state, not a learner setting: not in DataStore and not in backups.
 */
object WindowTheme {
    /** [kidNight]: the kids night scheme is showing now (the parent's switch is on and it is between 19:00 and 06:00). */
    fun wantedMode(isKid: Boolean, darkMode: String, kidNight: Boolean = false): Int = when {
        isKid -> if (kidNight) UiModeManager.MODE_NIGHT_YES else UiModeManager.MODE_NIGHT_NO
        darkMode == "dark" -> UiModeManager.MODE_NIGHT_YES
        darkMode == "light" -> UiModeManager.MODE_NIGHT_NO
        else -> UiModeManager.MODE_NIGHT_AUTO
    }

    /** Sets [mode] only when it differs from the last value set (the activity handles `uiMode` changes itself). */
    fun apply(context: Context, mode: Int) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
        val store = context.getSharedPreferences("window_theme", Context.MODE_PRIVATE)
        if (store.getInt("mode", -1) == mode) return
        context.getSystemService(UiModeManager::class.java)?.setApplicationNightMode(mode)
        store.edit().putInt("mode", mode).apply()
    }
}

package com.hoangnm27.englishdaily.ios

import com.hoangnm27.englishdaily.ui.ExtraRoutes
import com.hoangnm27.englishdaily.ui.tutorRoute

/** Routes only the iOS app adds to the shared graph: the AI tutor (the entry shows only when `Features.tutor` is on). */
val iosRoutes: ExtraRoutes = { go, back ->
    tutorRoute(go, back)
}

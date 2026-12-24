package com.hoangnm27.englishdaily.ios

import androidx.navigation.compose.composable
import com.hoangnm27.englishdaily.ui.ExtraRoutes
import com.hoangnm27.englishdaily.ui.screen
import com.hoangnm27.englishdaily.ui.screens.PronLabScreen

/** Routes only the iOS app has so far: Phòng phát âm (the tutor adds its own). */
val iosPronRoutes: ExtraRoutes = { _, back ->
    screen("pronlab") { PronLabScreen(back) }
}

/** Every adult route the iOS app adds: the tutor's and Phòng phát âm's. */
val iosAllRoutes: ExtraRoutes = { go, back ->
    iosRoutes(this, go, back)
    iosPronRoutes(this, go, back)
}

/** The kids app's extra screen: Phòng phát âm, behind the tile that shows once its model is downloaded. */
val iosPronKidsRoutes: ExtraRoutes = { _, back ->
    composable("k/pronlab") { PronLabScreen(back) }
}

package com.hoangnm27.englishdaily.core

/** True when the system asks apps to give memory back and the app is no longer in front: the models are released. */
fun shouldReleaseModels(trimLevel: Int): Boolean = trimLevel >= android.content.ComponentCallbacks2.TRIM_MEMORY_BACKGROUND

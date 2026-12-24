package com.hoangnm27.englishdaily.core

import android.content.ComponentCallbacks2
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MemoryTrimTest {
    @Test fun onlyTheBackgroundTrimLevelsReleaseTheModels() {
        assertFalse(shouldReleaseModels(ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN))
        assertFalse(shouldReleaseModels(ComponentCallbacks2.TRIM_MEMORY_RUNNING_CRITICAL))
        assertTrue(shouldReleaseModels(ComponentCallbacks2.TRIM_MEMORY_BACKGROUND))
        assertTrue(shouldReleaseModels(ComponentCallbacks2.TRIM_MEMORY_MODERATE))
        assertTrue(shouldReleaseModels(ComponentCallbacks2.TRIM_MEMORY_COMPLETE))
    }
}

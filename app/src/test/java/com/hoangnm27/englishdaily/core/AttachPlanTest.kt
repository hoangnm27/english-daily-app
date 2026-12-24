package com.hoangnm27.englishdaily.core

import android.app.DownloadManager
import org.junit.Assert.assertEquals
import org.junit.Test

class AttachPlanTest {
    // restart: follow or restart a stored DownloadManager job
    @Test fun attachPlanFollowsALiveJobAndRestartsTheRest() {
        assertEquals(AttachPlan.Attach, attachPlan(DownloadManager.STATUS_RUNNING, false))
        assertEquals(AttachPlan.Attach, attachPlan(DownloadManager.STATUS_PENDING, false))
        assertEquals(AttachPlan.Attach, attachPlan(DownloadManager.STATUS_PAUSED, false))
        assertEquals(AttachPlan.Attach, attachPlan(DownloadManager.STATUS_SUCCESSFUL, true))
        assertEquals(AttachPlan.Fresh, attachPlan(DownloadManager.STATUS_SUCCESSFUL, false))
        assertEquals(AttachPlan.Fresh, attachPlan(DownloadManager.STATUS_FAILED, true))
        assertEquals(AttachPlan.Fresh, attachPlan(null, true))
    }
}

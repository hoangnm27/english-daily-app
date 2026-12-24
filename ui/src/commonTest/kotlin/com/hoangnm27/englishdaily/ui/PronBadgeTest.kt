package com.hoangnm27.englishdaily.ui

import com.hoangnm27.englishdaily.pron.PronStatus
import com.hoangnm27.englishdaily.pron.pronPracticeBadge
import kotlin.test.Test
import kotlin.test.assertEquals

/** The Practice badge of Phòng phát âm on iOS (plan E4). */
class PronBadgeTest {
    @Test fun aLiveDownloadOrHashCheckWinsOverAnOldMarker() {
        assertEquals("Đang tải", pronPracticeBadge(PronStatus.Downloading(10), labReady = false))
        assertEquals("Đang tải", pronPracticeBadge(PronStatus.Verifying, labReady = true))
    }

    @Test fun aReadyModelOrAVerifiedFileIsReady() {
        assertEquals("Sẵn sàng", pronPracticeBadge(PronStatus.Ready, labReady = false))
        assertEquals("Sẵn sàng", pronPracticeBadge(PronStatus.Loading, labReady = true))
        assertEquals("Sẵn sàng", pronPracticeBadge(PronStatus.NeedDownload, labReady = true))
    }

    @Test fun otherwiseTheModelNeedsADownload() {
        assertEquals("Cần tải 357 MB", pronPracticeBadge(PronStatus.NeedDownload, labReady = false))
        assertEquals("Cần tải 357 MB", pronPracticeBadge(PronStatus.Failed("x"), labReady = false))
        assertEquals("Cần tải 357 MB", pronPracticeBadge(PronStatus.Loading, labReady = false))
    }
}

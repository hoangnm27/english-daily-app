package com.hoangnm27.englishdaily.ui

import com.hoangnm27.englishdaily.pron.PronStatus
import com.hoangnm27.englishdaily.ui.screens.pronSummary
import kotlin.test.Test
import kotlin.test.assertEquals

/** The summary of the pronunciation model row, which moved from the Android Settings file to common code (plan E3). */
class SettingsModelsTest {
    @Test fun pronSummaryNamesEachState() {
        assertEquals("sẵn sàng", pronSummary(PronStatus.Ready))
        assertEquals("đang tải 42%", pronSummary(PronStatus.Downloading(42)))
        assertEquals("lỗi", pronSummary(PronStatus.Failed("x")))
        assertEquals("đang kiểm tra", pronSummary(PronStatus.Verifying))
        assertEquals("chưa tải", pronSummary(PronStatus.NeedDownload))
    }
}

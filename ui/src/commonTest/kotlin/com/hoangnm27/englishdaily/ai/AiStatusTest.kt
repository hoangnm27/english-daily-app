package com.hoangnm27.englishdaily.ai

import com.hoangnm27.englishdaily.ui.components.noAi
import com.hoangnm27.englishdaily.ui.screens.aiSummary
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class AiStatusTest {
    @Test fun everyReasonHasItsOwnVietnameseLine() {
        assertEquals("Máy này không hỗ trợ Apple Intelligence, nên AI tutor không dùng được.", unavailableLine(TutorAvailability.DeviceNotEligible))
        assertEquals("Bật Apple Intelligence trong Cài đặt để dùng AI tutor.", unavailableLine(TutorAvailability.AppleIntelligenceNotEnabled))
        assertEquals("Model AI của máy đang tải, thử lại sau ít phút.", unavailableLine(TutorAvailability.ModelNotReady))
        assertEquals("Ngôn ngữ của máy chưa được Apple Intelligence hỗ trợ.", unavailableLine(TutorAvailability.UnsupportedLanguage))
        assertTrue(unavailableLine(TutorAvailability.Other).isNotBlank())
        assertEquals(TutorAvailability.entries.size, TutorAvailability.entries.map { unavailableLine(it) }.toSet().size)
    }

    @Test fun settingsSummaryOfUnavailableAndOfTheUnchangedStates() {
        assertEquals("không dùng được", aiSummary(AiStatus.Unavailable(TutorAvailability.ModelNotReady)))
        assertEquals("chưa tải", aiSummary(AiStatus.NeedDownload))
        assertEquals("sẵn sàng", aiSummary(AiStatus.Ready(AiSource.LOCAL_MODEL)))
        assertEquals("đang tải 40%", aiSummary(AiStatus.Downloading(40)))
        assertEquals("lỗi", aiSummary(AiStatus.Failed("x")))
    }

    @Test fun aPlatformWithNoAiReportsUnavailableNotNeedDownload() {
        assertEquals(AiStatus.Unavailable(TutorAvailability.DeviceNotEligible), noAi.value)
    }

    @Test fun everyAvailabilityMapsToTheRightStatus() {
        assertEquals(AiStatus.Ready(AiSource.SYSTEM_MODEL), systemModelStatus(null))
        TutorAvailability.entries.forEach { assertEquals(AiStatus.Unavailable(it), systemModelStatus(it)) }
    }

    @Test fun onlyTheReasonsThatCanChangeOfferARetry() {
        assertTrue(isTransient(TutorAvailability.ModelNotReady))
        assertTrue(isTransient(TutorAvailability.AppleIntelligenceNotEnabled))
        assertTrue(isTransient(TutorAvailability.Other))
        assertTrue(!isTransient(TutorAvailability.DeviceNotEligible))
        assertTrue(!isTransient(TutorAvailability.UnsupportedLanguage))
    }
}

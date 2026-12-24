package com.hoangnm27.englishdaily.ui

import com.hoangnm27.englishdaily.data.Profile
import com.hoangnm27.englishdaily.data.Tracks
import com.hoangnm27.englishdaily.ui.screens.goalSummary
import com.hoangnm27.englishdaily.ui.screens.practiceSections
import com.hoangnm27.englishdaily.ui.screens.rateSummary
import com.hoangnm27.englishdaily.ui.screens.reminderTime
import com.hoangnm27.englishdaily.ui.screens.tracksSummary
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Guards the Settings screen (docs/plans/v3.7.0-settings-sheets.md) and the practice tab: no tile may point to a
 * route the nav graph does not have, no Settings control may disappear, and texts that name a Settings place
 * must name a row that exists.
 */
class SettingsLayoutTest {
    private fun read(path: String) = UiSources.read("ui/$path")

    /** The Settings screen: its shared part and the Android rows, sheets and dialogs. */
    private val settingsText by lazy { read("screens/Settings.kt") + "\n" + read("screens/SettingsAndroid.kt") + "\n" + read("screens/SettingsModels.kt") }

    /** Route patterns registered with composable("...") or the screen("...") wrapper, without the "?arg=" part. */
    private val routes: Set<String> by lazy {
        Regex("""(?:composable|screen)\(\s*"([^"]+)"""").findAll(read("AppNav.kt") + read("AndroidRoutes.kt") + read("TutorRoute.kt")).map { it.groupValues[1].substringBefore('?') }.toSet()
    }

    @Test fun everyPracticeTileOpensARegisteredRoute() {
        val tiles = practiceSections(com.hoangnm27.englishdaily.ui.platform.Features.All).flatMap { it.second }
        assertEquals(13, tiles.size)
        tiles.forEach { assertTrue("no route for tile ${it.title}: ${it.route}", it.route in routes) }
        assertEquals(tiles.size, tiles.map { it.route }.toSet().size)
    }

    @Test fun settingsIsOneScreen() {
        assertTrue("settings" in routes)
        assertFalse("the 3.6.0 sub-page route is back", "settings/{id}" in routes)
        assertTrue("profiles" in routes)
        assertTrue("sources" in routes)
        assertFalse(read("screens/Settings.kt").contains("SettingsPageScreen"))
    }

    /** The controls of the 3.5.0 Settings page (S1-S31 in the 3.6.0 plan, S26 removed), by a label each one shows. */
    @Test fun noSettingsControlWasLost() {
        val settings = settingsText
        val labels = listOf(
            "Hồ sơ người học và mã PIN", "\"Tên\"", "Mục tiêu mỗi ngày", "Cấp độ đang học", "Chưa chọn: app đang cho học mọi lĩnh vực",
            "TrackPicker(", "\"Anh\"", "\"Mỹ\"", "\"Nhiều nước\"", "Nghe thử", "VoicePicker(", "Mỗi câu một giọng khác nhau",
            "Tốc độ đọc", "Gói nhận giọng offline (en-US)", "SpeechPack(", "packText(st)",
            "Thời gian chờ gợi ý", "Nhắc mỗi ngày", "TimePicker(", "reminderMinute = state.minute",
            "Theo máy", "\"Sáng\"", "\"Tối\"", "Thêm widget ra màn hình chính", "isRequestPinAppWidgetSupported",
            "AiStatusCard(", "Chạy AI bằng", "CPU nạp nhanh, GPU trả lời nhanh", "app.tutor.backend = b", "Xoá model AI",
            "ai.modelPresent()", "Mô hình đã sẵn sàng", "Xoá mô hình chấm âm", "Vào Luyện tập, chọn Phòng phát âm",
            "Xuất ra file", "Nhập từ file", "Thay tiến độ hiện tại?", "Đã xuất: ", "Không nhập được",
            "Nguồn học và giấy phép", "Gửi nhật ký lỗi của app", "Xoá nhật ký lỗi", "Phiên bản", "Giới hạn cần biết",
            "Chưa thấy giọng nam offline", "Mở cài đặt giọng đọc của Android", "POST_NOTIFICATIONS",
        )
        labels.forEach { assertTrue("Settings lost: $it", it in settings) }
    }

    /** Downloads must not run in a composable scope that a closing sheet or screen cancels. */
    @Test fun aiDownloadRunsInTheAppScope() {
        listOf("screens/SettingsModels.kt" to "ai.download()", "screens/TutorScreen.kt" to "ai.download()").forEach { (f, call) ->
            val text = read(f)
            assertFalse("$f: download in a composable scope", Regex("""(?<!app\.)scope\.launch \{ ${Regex.escape(call)} \}""").containsMatchIn(text))
            assertTrue("$f: download not in the app scope", "app.scope.launch { $call }" in text)
        }
    }

    /** The pron download keeps polling after the lab closes, so the Practice badge and the file stay right (3.16.0). */
    @Test fun pronDownloadRunsInTheAppScope() {
        val text = read("screens/PronLab.kt")
        assertFalse("PronLab: download in a composable scope", Regex("""(?<!app\.)scope\.launch \{ pron\.download\(\) \}""").containsMatchIn(text))
        assertTrue("PronLab: download not in the app scope", "app.scope.launch { pron.download() }" in text)
    }

    @Test fun textsPointToRowsThatExist() {
        val settings = settingsText
        val all = UiSources.files("ui").joinToString("\n") { it.readText() } + UiSources.read("core/Voice.kt")
        val pointers = Regex("""Cài đặt -> ([^."\n)]+)""").findAll(all).map { it.groupValues[1].substringBefore(" ->").trim() }.toList()
        assertTrue(pointers.isNotEmpty())
        pointers.forEach { assertTrue("pointer to a missing Settings row: $it", "\"$it" in settings) }
        listOf("Micro và nói", "Giao diện và widget", "Mở Luyện nói ->", "\"Luyện nói\"").forEach { assertTrue("stale pointer: $it", it !in all) }
    }

    @Test fun summaries() {
        assertEquals("45 phút", goalSummary(Profile(goalMinutes = 45)))
        assertEquals("Mọi lĩnh vực", tracksSummary(Profile(tracks = null)))
        assertEquals("Chỉ giao tiếp đời sống", tracksSummary(Profile(tracks = emptySet())))
        assertFalse(tracksSummary(Profile(tracks = setOf(Tracks.WORK, Tracks.all.first { it != Tracks.WORK }))).contains("Công sở"))
        assertEquals("18:45", reminderTime(Profile(reminderHour = 18, reminderMinute = 45)))
        assertEquals("07:05", reminderTime(Profile(reminderHour = 7, reminderMinute = 5)))
        assertEquals("0.90x", rateSummary(0.9f))
    }
}

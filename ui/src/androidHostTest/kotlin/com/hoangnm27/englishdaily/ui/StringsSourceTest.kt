package com.hoangnm27.englishdaily.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** 3.21.0: the shared frame wording lives in strings.xml, and the Material 3 Expressive opt-in stays in one file if it is ever adopted. */
class StringsSourceTest {
    private val xml = File("src/commonMain/composeResources/values/strings.xml").readText()
    private val entries = Regex("""<string name="([a-z_0-9]+)">([^<]*)</string>""").findAll(xml).map { it.groupValues[1] to it.groupValues[2] }.toList()
    private val common = File("src/commonMain/kotlin").walkTopDown().filter { it.extension == "kt" }.toList()

    @Test fun noKeyIsBlankAndEveryKeyIsUsed() {
        assertTrue("about 25 strings expected, found ${entries.size}", entries.size in 20..40)
        assertEquals("duplicate keys", entries.size, entries.map { it.first }.toSet().size)
        entries.forEach { (k, v) -> assertTrue("$k is blank", v.isNotBlank()) }
        val code = common.joinToString("\n") { it.readText() }
        entries.forEach { (k, _) -> assertTrue("$k is never used", "Res.string.$k" in code) }
    }

    @Test fun theLessonFrameAndTheSharedControlsReadTheirWordsFromResources() {
        val lesson = File("src/commonMain/kotlin/com/hoangnm27/englishdaily/ui/components/Lesson.kt").readText()
        val commonKt = File("src/commonMain/kotlin/com/hoangnm27/englishdaily/ui/components/Common.kt").readText()
        listOf("Ở lại", "Thoát bài?", "Bài tiếp theo:", "Xong - hết bài hôm nay").forEach { assertTrue("Lesson.kt still has \"$it\"", "\"$it" !in lesson) }
        listOf("Quay lại", "Gõ câu trả lời tiếng Anh", "Không nói được? Gõ thay").forEach { assertTrue("Common.kt still has \"$it\"", "\"$it\"" !in commonKt) }
    }

    @Test fun theExpressiveOptInAppearsOnlyInExpressiveKt() {
        // Material 3 1.4.0 has no reader of LocalUsingExpressiveTheme, so 3.21.0 does not adopt the wrapper (docs/plans/v3.21.0-kids-polish.md).
        val users = common.filter { "ExperimentalMaterial3ExpressiveApi" in it.readText() }.map { it.name }
        assertTrue("the opt-in is outside Expressive.kt: $users", users.all { it == "Expressive.kt" })
    }
}

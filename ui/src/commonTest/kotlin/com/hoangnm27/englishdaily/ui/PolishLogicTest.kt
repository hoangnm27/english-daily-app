package com.hoangnm27.englishdaily.ui

import androidx.compose.ui.unit.dp
import com.hoangnm27.englishdaily.ui.components.lessonProgressShown
import com.hoangnm27.englishdaily.ui.components.scoreChipText
import com.hoangnm27.englishdaily.ui.screens.ipaTipPieces
import com.hoangnm27.englishdaily.ui.screens.planRowSubtitle
import com.hoangnm27.englishdaily.ui.theme.LevelBand
import com.hoangnm27.englishdaily.ui.theme.levelBand
import com.hoangnm27.englishdaily.ui.screens.ringLabelFontScale
import com.hoangnm27.englishdaily.ui.screens.ringNumberSp
import com.hoangnm27.englishdaily.ui.screens.ringUnitSp
import com.hoangnm27.englishdaily.ui.screens.roadmapHeaderTitle
import com.hoangnm27.englishdaily.ui.screens.withoutGroupName
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Pure rules behind the 3.22.0 UI polish (docs/plans/v3.22.0-selftest-fixes.md, item C). */
class PolishLogicTest {
    @Test fun lessonBarShowsASliverAtQuestionOneAndNeverMoreThanFull() {
        assertEquals(0.03f, lessonProgressShown(0f))
        assertEquals(0.03f, lessonProgressShown(-1f))
        assertEquals(0.125f, lessonProgressShown(0.125f))
        assertEquals(1f, lessonProgressShown(1f))
        assertEquals(1f, lessonProgressShown(2f))
    }

    @Test fun ringLabelStopsGrowingAtOnePointOneFive() {
        assertEquals(1f, ringLabelFontScale(1f))
        assertEquals(1.15f, ringLabelFontScale(1.15f))
        assertEquals(1.15f, ringLabelFontScale(1.5f))
        assertEquals(1.15f, ringLabelFontScale(2f))
        // sized from the ring: the number is bigger than the unit, both grow with the diameter
        assertTrue(ringNumberSp(56.dp) > ringUnitSp(56.dp))
        assertTrue(ringNumberSp(80.dp) > ringNumberSp(56.dp))
        // at the capped scale the number and the unit still fit the 44 dp inside the stroke
        assertTrue(ringNumberSp(56.dp) * 1.15f * 3 * 0.6f < 44f, "three digits fit the ring")
    }

    @Test fun scoreChipReadsDiemAndAPercent() {
        assertEquals("Điểm 25%", scoreChipText(25))
        assertEquals("Điểm 100%", scoreChipText(100))
    }

    @Test fun roadmapTitleHasNoArrow() {
        assertEquals("Lên A2: 6%", roadmapHeaderTitle("A1", "A2", 6))
        assertEquals("C1: 100%", roadmapHeaderTitle("C1", null, 100))
    }

    @Test fun planSubtitleDropsAPillarNameTheTitleAlreadyStartsWith() {
        assertEquals("Thì hiện tại đơn", planRowSubtitle("Ngữ pháp: am / is / are", "Ngữ pháp", "Thì hiện tại đơn"))
        assertEquals("IPA 44 âm", planRowSubtitle("Phát âm: /iː/ /ɪ/", "Phát âm", "IPA 44 âm"))
        assertEquals("5 câu", planRowSubtitle("Kiểm tra hôm nay", "Kiểm tra", "5 câu"))
        assertEquals("Tên và giới thiệu", planRowSubtitle("Nghe chép chính tả: Names", "Nghe", "Tên và giới thiệu"))
        // the title's kind differs from the pillar: Ngữ điệu (shadowing) is a Phát âm task
        assertEquals("Phát âm - Shadowing", planRowSubtitle("Ngữ điệu: Greeting", "Phát âm", "Shadowing"))
        // a title that only starts with the same letters is not the same word
        assertEquals("Nghe - Tên", planRowSubtitle("Nghệ thuật nói", "Nghe", "Tên"))
    }

    @Test fun roleplayRowsDropTheGroupNameTheHeaderShows() {
        assertEquals("Normal day", withoutGroupName("Daily standup - normal day", "Daily standup"))
        assertEquals("Ngày bình thường", withoutGroupName("Daily standup - ngày bình thường", "Daily standup"))
        assertEquals("Standup - progress and a risk", withoutGroupName("Standup - progress and a risk", "Daily standup"))
        assertEquals("Daily standup - ", withoutGroupName("Daily standup - ", "Daily standup"))
        assertEquals("Hello", withoutGroupName("Hello", "Small talk"))
    }

    @Test fun ipaTipPiecesKeepEveryTokenWholeAndJoinBackToTheTip() {
        val tip = "Kéo dài, miệng cười nhẹ, lưỡi cao. Khác /ɪ/ ngắn."
        val pieces = ipaTipPieces(tip)
        assertEquals(tip, pieces.joinToString(""))
        assertTrue("/ɪ/ " in pieces, "the token is one piece")
        assertEquals("ngắn.", pieces.last())
        listOf("Trượt từ /ɪ/ sang /ə/. Giọng Mỹ thêm /r/.", "Ngắn, môi tròn nhẹ, không kéo dài như /uː/.").forEach { t ->
            val ps = ipaTipPieces(t)
            assertEquals(t, ps.joinToString(""))
            Regex("/[^/\\s]+/").findAll(t).forEach { m -> assertTrue(ps.any { m.value in it }, "${m.value} stays inside one piece") }
        }
        assertEquals(emptyList(), ipaTipPieces("   "))
    }

    @Test fun levelBadgesHaveOneBandPerCefrLetter() {
        assertEquals(LevelBand.Basic, levelBand("A1"))
        assertEquals(LevelBand.Basic, levelBand("A2"))
        assertEquals(LevelBand.Intermediate, levelBand("B1"))
        assertEquals(LevelBand.Intermediate, levelBand("B2"))
        assertEquals(LevelBand.Advanced, levelBand("C1"))
        assertEquals(LevelBand.Other, levelBand(""))
        assertEquals(LevelBand.Other, levelBand("Pro"))
    }
}

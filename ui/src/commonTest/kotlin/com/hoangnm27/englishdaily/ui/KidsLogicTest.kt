package com.hoangnm27.englishdaily.ui

import com.hoangnm27.englishdaily.ui.kids.kidTimeIcon
import com.hoangnm27.englishdaily.core.VoiceOption
import com.hoangnm27.englishdaily.data.Profile
import com.hoangnm27.englishdaily.ui.kids.confettiDots
import com.hoangnm27.englishdaily.ui.kids.bubbleX
import com.hoangnm27.englishdaily.ui.kids.kidGrantedBonus
import com.hoangnm27.englishdaily.ui.kids.kidLiveSeconds
import com.hoangnm27.englishdaily.ui.kids.kidLocked
import com.hoangnm27.englishdaily.ui.kids.kidUsedMinutes
import com.hoangnm27.englishdaily.ui.kids.storyImagePath
import com.hoangnm27.englishdaily.ui.platform.Speaker
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import androidx.compose.ui.unit.dp
import com.hoangnm27.englishdaily.core.weekdayShortVi
import com.hoangnm27.englishdaily.data.AgeGroup
import com.hoangnm27.englishdaily.data.DayLog
import com.hoangnm27.englishdaily.data.ProfileStore
import com.hoangnm27.englishdaily.ui.kids.KidTimeLeft
import com.hoangnm27.englishdaily.ui.kids.isKidNight
import com.hoangnm27.englishdaily.ui.kids.kidColumns
import com.hoangnm27.englishdaily.ui.kids.kidFrom
import com.hoangnm27.englishdaily.ui.kids.kidNightFlow
import com.hoangnm27.englishdaily.ui.kids.kidPictureSide
import com.hoangnm27.englishdaily.ui.kids.kidSplit
import com.hoangnm27.englishdaily.ui.kids.kidTileHeight
import com.hoangnm27.englishdaily.ui.kids.kidTimeLeft
import com.hoangnm27.englishdaily.ui.kids.lastSevenDays
import com.hoangnm27.englishdaily.ui.kids.listenOptionHeight
import com.hoangnm27.englishdaily.ui.kids.hearLabel
import com.hoangnm27.englishdaily.ui.kids.memoryGrid
import com.hoangnm27.englishdaily.ui.kids.memoryWordSize
import com.hoangnm27.englishdaily.ui.components.compactHeight
import com.hoangnm27.englishdaily.ui.components.micDeniedText
import com.hoangnm27.englishdaily.ui.kids.weekChartSummary
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import okio.Path.Companion.toPath
import okio.fakefilesystem.FakeFileSystem

class KidsLogicTest {
    @Test fun storyPicturePathPadsThePageToTwoDigits() {
        assertEquals("kids/stories/s1/00.webp", storyImagePath("s1", 0))
        assertEquals("kids/stories/s1/07.webp", storyImagePath("s1", 7))
        assertEquals("kids/stories/fox-and-hen/12.webp", storyImagePath("fox-and-hen", 12))
    }

    @Test fun liveSecondsCountFromTheClockOnlyWhileInFront() {
        assertEquals(0, kidLiveSeconds(0L, 5_000_000L))
        assertEquals(90, kidLiveSeconds(1_000_000L, 1_090_000L))
        assertEquals(0, kidLiveSeconds(1_000_000L, 1_000_999L))
        // a stale `now` from before the app was backgrounded never gives negative time
        assertEquals(0, kidLiveSeconds(1_000_000L, 940_000L))
    }

    @Test fun usedMinutesAddSavedAndLiveSeconds() {
        assertEquals(0, kidUsedMinutes(0, 0))
        assertEquals(0, kidUsedMinutes(30, 29))
        assertEquals(1, kidUsedMinutes(30, 30))
        assertEquals(15, kidUsedMinutes(840, 60))
    }

    @Test fun kidsLimitReachedAtTheDailyLimitPlusBonus() {
        val limit = 20
        val bonus = 15
        assertEquals(false, kidUsedMinutes(34 * 60, 59) >= limit + bonus)
        assertEquals(true, kidUsedMinutes(34 * 60, 60) >= limit + bonus)
    }

    @Test fun grantGivesFifteenMinutesFromNowWithAndWithoutOvershoot() {
        // limit 10, nothing granted, exactly at the limit: bonus 15, so 15 minutes left
        assertEquals(15, kidGrantedBonus(0, 10 * 60, 10))
        // 3 minutes over the limit (the lock screen showed a while): bonus 18 -> used 13, left 15
        assertEquals(18, kidGrantedBonus(0, 13 * 60, 10))
        // a second grant after the first ran out: bonus 15, used 25 -> 30, left 15
        assertEquals(30, kidGrantedBonus(15, 25 * 60, 10))
        // a stale low used count never lowers an existing bonus
        assertEquals(30, kidGrantedBonus(15, 0, 10))
    }

    @Test fun grantRoundsTheUsedTimeUpSoItNeverGivesLessThanFifteenMinutes() {
        // 10 min 40 s used with a 10 minute limit: the display shows 10 (floor), but 11 are spent, so the bonus is 16, not 15
        assertEquals(16, kidGrantedBonus(0, 10 * 60 + 40, 10))
        // 59 s past the limit still counts as one more minute
        assertEquals(16, kidGrantedBonus(0, 10 * 60 + 59, 10))
        // whatever the seconds, limit + bonus - used time is at least 15 minutes
        for (s in 600..900 step 7) {
            val bonus = kidGrantedBonus(0, s, 10)
            assertTrue((10 + bonus) * 60 - s >= 15 * 60, "at $s s")
        }
    }

    @Test fun lockLatchSurvivesTheFlushThenLagSequence() {
        val limit = 10
        // before the limit
        var locked = kidLocked(false, 9, limit, 0)
        assertEquals(false, locked)
        // the limit is reached
        locked = kidLocked(locked, 10, limit, 0)
        assertEquals(true, locked)
        // the hold flushes the live seconds: used dips for a moment before the database write lands
        locked = kidLocked(locked, 9, limit, 0)
        assertEquals(true, locked, "the dip must not show the home grid")
        // a grant changes the key, so the latch starts again from false and the new bonus applies
        assertEquals(false, kidLocked(false, 10, limit, 15))
        // a limit of 0 is no limit at all
        assertEquals(false, kidLocked(false, 500, 0, 0))
        // an exact boundary with a bonus
        assertEquals(true, kidLocked(false, 25, limit, 15))
    }

    @Test fun bubblesStayInsideTheArenaWhateverTheLaneCount() {
        val size = 110.dp
        listOf(300.dp, 340.dp, 420.dp, 800.dp).forEach { w ->
            listOf(3, 4).forEach { n ->
                for (lane in 0 until n) {
                    val x = bubbleX(w, n, lane, size)
                    assertTrue(x >= 0.dp, "x >= 0 at width $w, $n lanes, lane $lane")
                    assertTrue(x + size <= w, "right edge inside at width $w, $n lanes, lane $lane")
                }
            }
        }
        // lanes wide enough for the bubble keep it centred in its lane
        assertEquals(15.dp, bubbleX(420.dp, 3, 0, size))
        // an arena narrower than the bubble puts it at 0
        assertEquals(0.dp, bubbleX(90.dp, 3, 2, size))
    }

    private class FakeSpeaker : Speaker {
        override val speaking: StateFlow<Boolean> = MutableStateFlow(false)
        override var accent = ""
        override var rate = 0f
        override var voiceName = ""
        override var pitch = 0f
        override val lastVoiceCountry = ""
        override fun speak(text: String, slow: Boolean, voiceTag: String?, speaker: Int?, onDone: (() -> Unit)?) {}
        override fun stop() {}
        override fun voicesFor(country: String): List<VoiceOption> = emptyList()
        override fun preview(name: String, text: String) {}
        override fun englishVoiceCountries(): List<String> = emptyList()
    }

    @Test fun kidVoiceIsHigherOnlyWithHighPitch() {
        val tts = FakeSpeaker()
        tts.applyProfileVoice(Profile(highPitch = true, accent = "US", speechRate = 0.8f, voice = "v1"), kid = true)
        assertEquals(1.25f, tts.pitch)
        assertEquals("US", tts.accent)
        assertEquals(0.8f, tts.rate)
        assertEquals("v1", tts.voiceName)
        tts.applyProfileVoice(Profile(highPitch = false), kid = true)
        assertEquals(1.0f, tts.pitch)
    }

    @Test fun adultVoiceStaysAtNormalPitchEvenWithHighPitchSet() {
        val tts = FakeSpeaker()
        tts.applyProfileVoice(Profile(highPitch = true), kid = false)
        assertEquals(1.0f, tts.pitch)
    }

    @Test fun theConfettiOfAStickerIsTheSameEveryTime() {
        val a = confettiDots("1F436")
        assertEquals(24, a.size)
        assertEquals(a, confettiDots("1F436"))
        assertNotEquals(a, confettiDots("1F431"))
        assertTrue(a.all { it.x in 0f..1f && it.y0 <= 0f && it.color in 0..5 })
    }

    @Test fun listenOptionsShareWhatTheScreenLeavesBetween88And120() {
        assertEquals(120.dp, listenOptionHeight(800.dp))
        assertEquals(120.dp, listenOptionHeight(656.dp))
        assertEquals(100.dp, listenOptionHeight(596.dp))
        assertEquals(88.dp, listenOptionHeight(500.dp))
        assertEquals(88.dp, listenOptionHeight(0.dp))
    }

    @Test fun theMemoryGridFitsTheHeightItIsGivenWithoutScrolling() {
        // 8 cards, a phone in portrait (about 360 x 560 after the bar and the padding): 2 columns, 4 rows, all inside the height.
        val portrait = memoryGrid(8, 328.dp, 560.dp, minColumns = 2)
        assertEquals(2, portrait.columns)
        assertTrue(portrait.cardHeight * 4 + 12.dp * 3 <= 560.dp, "4 rows of ${portrait.cardHeight} do not fit")
        assertTrue(portrait.cardWidth * 2 + 12.dp <= 328.dp)
        // A phone sideways (700 x 200): more columns and fewer rows, so the cards are not squashed to nothing.
        val landscape = memoryGrid(8, 700.dp, 200.dp, minColumns = 2)
        assertTrue(landscape.columns >= 4, "landscape kept ${landscape.columns} columns")
        val rows = (8 + landscape.columns - 1) / landscape.columns
        assertTrue(landscape.cardHeight * rows + 12.dp * (rows - 1) <= 200.dp)
        assertTrue(landscape.cardHeight >= 80.dp, "the cards are tiny: ${landscape.cardHeight}")
        // A tablet: the cards stop growing at 200 dp wide.
        assertEquals(200.dp, memoryGrid(8, 1000.dp, 1200.dp).cardWidth)
        // The card keeps its shape.
        assertEquals(0.85f, portrait.cardWidth / portrait.cardHeight, 0.001f)
    }

    @Test fun theMemoryGridFitsAnIpadAirInBothOrientations() {
        // iPad Air 5 upright: 820 x 1180 pt less the bar, the counter and the padding is about 788 x 1000 dp.
        val upright = memoryGrid(8, 788.dp, 1000.dp, minColumns = 2)
        val uprightRows = (8 + upright.columns - 1) / upright.columns
        assertTrue(upright.cardHeight * uprightRows + 12.dp * (uprightRows - 1) <= 1000.dp, "${uprightRows} rows of ${upright.cardHeight} do not fit")
        assertTrue(upright.cardWidth * upright.columns + 12.dp * (upright.columns - 1) <= 788.dp)
        // Sideways: 1180 x 820 pt is about 1148 x 640 dp for the grid.
        val sideways = memoryGrid(8, 1148.dp, 640.dp, minColumns = 2)
        val sidewaysRows = (8 + sideways.columns - 1) / sideways.columns
        assertTrue(sideways.cardHeight * sidewaysRows + 12.dp * (sidewaysRows - 1) <= 640.dp, "${sidewaysRows} rows of ${sideways.cardHeight} do not fit")
        assertTrue(sideways.cardWidth * sideways.columns + 12.dp * (sideways.columns - 1) <= 1148.dp)
        // The 12-card deal (3 columns at least) fits as well.
        val twelve = memoryGrid(12, 1148.dp, 640.dp, minColumns = 3)
        val twelveRows = (12 + twelve.columns - 1) / twelve.columns
        assertTrue(twelve.cardHeight * twelveRows + 12.dp * (twelveRows - 1) <= 640.dp)
    }

    @Test fun aPictureScreenSplitsOnlyWhenItIsClearlyWiderThanTall() {
        // iPad Air landscape and upright, a phone sideways and upright.
        assertTrue(kidSplit(1148.dp, 700.dp))
        assertTrue(!kidSplit(788.dp, 1000.dp))
        assertTrue(kidSplit(700.dp, 330.dp))
        assertTrue(!kidSplit(360.dp, 700.dp))
        // Too narrow for two halves, or nearly square: stacked.
        assertTrue(!kidSplit(500.dp, 200.dp))
        assertTrue(!kidSplit(900.dp, 800.dp))
        // The picture takes what the height leaves, at most just under half the width, at least 120 dp.
        assertEquals(500.dp, kidPictureSide(1148.dp, 700.dp))
        assertEquals(546.dp, kidPictureSide(1148.dp, 746.dp))
        assertEquals(272.dp, kidPictureSide(600.dp, 700.dp))
        assertEquals(130.dp, kidPictureSide(700.dp, 330.dp))
        assertEquals(120.dp, kidPictureSide(700.dp, 250.dp))
    }

    @Test fun homeTilesOnATabletMayGrowToTwoAndAHalfTimesTheSquare() {
        // iPad Air upright, 8 tiles in 4 columns (2 rows) under a 118 dp header: the share is 508 dp, not capped at 1.5 x 186 = 279 dp.
        val square = 186.dp
        assertEquals(279.dp, kidTileHeight(1180.dp, 2, 118.dp, square))
        assertEquals(465.dp, kidTileHeight(1180.dp, 2, 118.dp, square, tablet = true))
        // A phone keeps the old cap.
        assertEquals(240.dp, kidTileHeight(900.dp, 3, 78.dp, 160.dp, tablet = false))
    }

    @Test fun aListenButtonNamesTheWordOnlyWhereItIsOnScreen() {
        assertEquals("Nghe cat", hearLabel("cat", slow = false, isAnswer = false))
        assertEquals("Nghe chậm cat", hearLabel("cat", slow = true, isAnswer = false))
        assertEquals("Nghe từ", hearLabel("cat", slow = false, isAnswer = true))
        assertEquals("Nghe chậm", hearLabel("cat", slow = true, isAnswer = true))
    }

    @Test fun aRefusedMicrophoneSaysWhatToDoAndAKidMessageIsForTheParent() {
        assertTrue("ba mẹ" in micDeniedText(kid = true))
        assertTrue("ba mẹ" !in micDeniedText(kid = false))
        assertTrue("cài đặt" in micDeniedText(kid = true) && "cài đặt" in micDeniedText(kid = false))
    }

    @Test fun aShortScreenIsOneUnder480dp() {
        assertTrue(compactHeight(360))
        assertTrue(compactHeight(479))
        assertTrue(!compactHeight(480))
        assertTrue(!compactHeight(800))
    }

    @Test fun homeTilesGrowWithATallWindowAndKeepAFloorOnAShortOne() {
        val square = 160.dp
        // A tall phone, three rows: the share is 254 dp, capped at 1.5 times the old square.
        assertEquals(240.dp, kidTileHeight(900.dp, 3, 78.dp, square))
        // Four rows and a time bar: the share is 177 dp, between the floor and the cap.
        assertEquals(177.dp, kidTileHeight(900.dp, 4, 118.dp, square))
        // A short phone: never below 140 dp (the grid scrolls instead).
        assertEquals(140.dp, kidTileHeight(600.dp, 4, 118.dp, square))
        // A narrow window whose square is under the floor still gets a valid range.
        assertEquals(150.dp, kidTileHeight(2000.dp, 2, 78.dp, 100.dp))
    }

    @Test fun timeLeftIsTheShareOfTheDayAndNothingWithoutALimit() {
        assertNull(kidTimeLeft(0, 0, 12))
        assertEquals(KidTimeLeft(15, 0.5f), kidTimeLeft(20, 10, 15))
        assertEquals(KidTimeLeft(0, 0f), kidTimeLeft(20, 0, 25))
        assertEquals(KidTimeLeft(20, 1f), kidTimeLeft(20, 0, 0))
    }

    @Test fun lastSevenDaysEndsToday_andMissingDaysAreZero() {
        val today = 20000L // a Friday
        val bars = lastSevenDays(listOf(DayLog(20000, seconds = 600), DayLog(19998, seconds = 125), DayLog(19000, seconds = 3600)), today)
        assertEquals((19994L..20000L).toList(), bars.map { it.day })
        assertEquals(listOf(0, 0, 0, 0, 2, 0, 10), bars.map { it.minutes })
        assertEquals(1, bars.count { it.isToday })
        assertTrue(bars.last().isToday)
        assertEquals(4, bars.last().weekday)
        assertEquals(5, bars.first().weekday)
        assertEquals("Phút học 7 ngày: T7 0, CN 0, T2 0, T3 0, T4 2, T5 0, T6 10", weekChartSummary(bars, weekdayShortVi))
    }

    @Test fun kidFromSeesANewLimitAtOnce() = runTest {
        val store = ProfileStore("/data/profiles.json".toPath(), FakeFileSystem())
        val kid = store.add("Bi", AgeGroup.KID_6_8, "1F98A")
        assertEquals(20, kidFrom(store.state.value, kid.id)?.dailyLimitMin)
        store.update { s -> s.copy(profiles = s.profiles.map { if (it.id == kid.id) it.copy(dailyLimitMin = 45) else it }) }
        assertEquals(45, kidFrom(store.state.value, kid.id)?.dailyLimitMin)
        assertNull(kidFrom(store.state.value, 99))
    }

    @Test fun nightIsFromSevenPmToSixAmAndOnlyWhenSwitchedOn() {
        assertEquals(false, isKidNight(18, true))
        assertEquals(true, isKidNight(19, true))
        assertEquals(true, isKidNight(23, true))
        assertEquals(true, isKidNight(0, true))
        assertEquals(true, isKidNight(5, true))
        assertEquals(false, isKidNight(6, true))
        assertEquals(false, isKidNight(12, true))
        assertEquals(false, isKidNight(20, false))
        assertEquals(false, isKidNight(3, false))
    }

    @Test fun theNightTickerFlipsAcrossSevenPmWithAFakeClock() = runTest {
        var minute = 18 * 60 + 58
        val seen = mutableListOf<Boolean>()
        backgroundScope.launch { kidNightFlow(true, { minute / 60 }, { delay(60_000); minute++ }).collect { seen += it } }
        advanceTimeBy(5 * 60_000L)
        runCurrent()
        // 18:58 and 18:59 are day, 19:00 turns night once; the minutes after it add nothing.
        assertEquals(listOf(false, true), seen)
        // Across 06:00 the other way.
        minute = 5 * 60 + 58
        advanceTimeBy(5 * 60_000L)
        runCurrent()
        assertEquals(listOf(false, true, false), seen)
    }

    @Test fun wideWindowsGetMoreHomeColumnsAndTilesStayTall() {
        assertEquals(2, kidColumns(390.dp))
        assertEquals(2, kidColumns(599.dp))
        assertEquals(3, kidColumns(600.dp))
        assertEquals(4, kidColumns(820.dp))
        assertEquals(5, kidColumns(1180.dp))
        // An iPad in landscape, eight tiles: two rows of tiles about 218 dp wide get 1.5 times that in height, not a flat strip.
        val columns = kidColumns(1180.dp)
        val square = (1180.dp - 32.dp - 14.dp * (columns - 1)) / columns
        val h = kidTileHeight(820.dp, (8 + columns - 1) / columns, 78.dp, square)
        assertTrue(h >= square, "tile $h is flatter than it is wide ($square)")
    }

    @Test fun todaysBarCanTakeTheLiveMinutes() {
        val bars = lastSevenDays(listOf(DayLog(20000, seconds = 600)), 20000L, todayMinutes = 13)
        assertEquals(13, bars.last().minutes)
        assertEquals(10, lastSevenDays(listOf(DayLog(20000, seconds = 600)), 20000L).last().minutes)
    }

    @Test fun theTimeBarShowsAMoonAtNightAndASunByDay() {
        assertEquals("1F319", kidTimeIcon(true))
        assertEquals("1F31E", kidTimeIcon(false))
    }

    @Test fun memoryWordSizeKeepsLongWordOnOneLine() {
        // "television" on a 150 dp card: 10 letters x 0.62 em must fit in 138 dp.
        val size = memoryWordSize("television", 150f, 60f)
        assertTrue(size * 0.62f * 10 <= 138f, "size $size")
        // A short word keeps the normal size.
        assertEquals(60f * 0.55f, memoryWordSize("cat", 150f, 60f))
        // Never below the floor.
        assertEquals(10f, memoryWordSize("supercalifragilistic", 60f, 60f))
    }
}

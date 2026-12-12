package com.hoangnm27.englishdaily.ui

import com.hoangnm27.englishdaily.ui.screens.speakerOf
import com.hoangnm27.englishdaily.ui.screens.stripSpeaker
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SpeakerTagTest {
    @Test fun speakerIndexFromTag() {
        assertEquals(0, speakerOf("A: Excuse me, how much is this?"))
        assertEquals(1, speakerOf("B: It's five pounds."))
        assertEquals(2, speakerOf("C: I agree."))
    }

    @Test fun noTag() {
        assertNull(speakerOf("Excuse me, how much is this?"))
        assertNull(speakerOf("Debate: quality versus speed"))
    }

    @Test fun tagIsNotRead() {
        assertEquals("It's five pounds.", stripSpeaker("B: It's five pounds."))
    }
}

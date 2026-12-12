package com.hoangnm27.englishdaily.ai

import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.test.Test

class TutorTextTest {
    @Test fun dropsTokenizerDebris() {
        assertEquals("Sounds good, I'll be there.", TutorText.englishOnly("Sounds good, I'll be there. \u00C4\u0129\u00C4\u0129"))
    }

    @Test fun keepsTypographicQuotesAsPlainOnes() {
        assertEquals("It's fine - really \"fine\"...", TutorText.englishOnly("It\u2019s fine \u2013 really \u201Cfine\u201D\u2026"))
    }

    @Test fun sameSentenceIgnoresCaseAndPunctuation() {
        assertTrue(TutorText.sameSentence("We have a meeting.", "we have a meeting"))
        assertFalse(TutorText.sameSentence("We have a meeting.", "We has a meeting"))
    }

    @Test fun parseTurnReadsBothLines() {
        val m = TutorText.parseTurn("Better: She works in a bank.\nReply: Cool! Does she like it?")
        assertEquals("She works in a bank.", m.better)
        assertEquals("Cool! Does she like it?", m.text)
    }

    @Test fun parseTurnTreatsOkAsNoCorrection() {
        assertNull(TutorText.parseTurn("Better: OK\nReply: Me too!").better)
    }
}

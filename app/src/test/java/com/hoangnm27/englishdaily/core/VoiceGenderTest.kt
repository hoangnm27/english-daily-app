package com.hoangnm27.englishdaily.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class VoiceGenderTest {
    @Test fun googleVoiceCodes() {
        assertEquals(VoiceGender.MALE, VoiceGender.of("en-gb-x-gbb-local"))
        assertEquals(VoiceGender.MALE, VoiceGender.of("en-gb-x-rjs-local"))
        assertEquals(VoiceGender.FEMALE, VoiceGender.of("en-gb-x-gba-local"))
        assertEquals(VoiceGender.MALE, VoiceGender.of("en-us-x-iom-local"))
        assertEquals(VoiceGender.FEMALE, VoiceGender.of("en-us-x-sfg-local"))
    }

    @Test fun samsungVoiceNames() {
        assertEquals(VoiceGender.FEMALE, VoiceGender.of("en-GB-SMTf00"))
        assertEquals(VoiceGender.MALE, VoiceGender.of("en-US-SMTm00"))
    }

    @Test fun unknownNames() {
        assertNull(VoiceGender.of("en-GB-language"))
        assertNull(VoiceGender.of("en-us-x-zzz-local"))
    }
}

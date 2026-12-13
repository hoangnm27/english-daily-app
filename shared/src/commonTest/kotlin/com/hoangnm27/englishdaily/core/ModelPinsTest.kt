package com.hoangnm27.englishdaily.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ModelPinsTest {
    private val hex64 = Regex("[0-9a-f]{64}")

    @Test fun everyPinHasAHexShaAnHttpsUrlAndASize() {
        for (p in ModelPins.android + ModelPins.ios) {
            assertTrue(hex64.matches(p.sha256), "${p.key} sha")
            assertTrue(p.url.startsWith("https://huggingface.co/"), "${p.key} url")
            assertTrue(p.bytes > 0, "${p.key} bytes")
            assertTrue(p.fileName.isNotBlank(), "${p.key} file")
        }
    }

    @Test fun androidHasTheTutorAndThePronModelAndIosThePronModelOnly() {
        assertEquals(listOf("tutor", "pron"), ModelPins.android.map { it.key })
        assertEquals(listOf("pron"), ModelPins.ios.map { it.key })
        assertEquals(ModelPins.android.single { it.key == "pron" }, ModelPins.ios.single())
    }

    /** The values 3.22.0 shipped: a change here would make every installed model look wrong. */
    @Test fun theAndroidValuesAreThoseOf3_22() {
        val tutor = ModelPins.android.single { it.key == "tutor" }
        assertEquals("qwen2.5-1.5b-instruct-q8.task", tutor.fileName)
        assertEquals("https://huggingface.co/litert-community/Qwen2.5-1.5B-Instruct/resolve/60257f9f1d00ca1f24cc5ce3b829b4139be1ca2b/Qwen2.5-1.5B-Instruct_multi-prefill-seq_q8_ekv1280.task", tutor.url)
        assertEquals(1_597_913_616L, tutor.bytes)
        assertEquals("8d867a7c93a6acf2892f08e0174e2f6f351ad256b7e3cfb6d6cd9c89794b42e0", tutor.sha256)
        val pron = ModelPins.android.single { it.key == "pron" }
        assertEquals("phoneme-en-v1.int8.onnx", pron.fileName)
        assertEquals("https://huggingface.co/asingingbird/buddy-pronunciation-onnx/resolve/bbc37113ff91fdda6b2b1a79f44fbb78bdc4c588/en/v1/model.int8.onnx", pron.url)
        assertEquals(357_382_272L, pron.bytes)
        assertEquals("616794bd723a99e00ed9d1ce5360e7fad9bf66a539ff2d843d4a58c0e5125e70", pron.sha256)
    }
}

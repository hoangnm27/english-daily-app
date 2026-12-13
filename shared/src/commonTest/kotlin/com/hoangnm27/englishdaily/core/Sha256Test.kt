package com.hoangnm27.englishdaily.core

import kotlin.test.Test
import kotlin.test.assertEquals

class Sha256Test {
    private fun hashOf(bytes: ByteArray, chunk: Int = bytes.size.coerceAtLeast(1)): String {
        val h = Sha256()
        var i = 0
        while (i < bytes.size) {
            val n = minOf(chunk, bytes.size - i)
            h.update(bytes, i, n)
            i += n
        }
        return h.hex()
    }

    @Test fun emptyInput() {
        assertEquals("e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855", Sha256().hex())
    }

    @Test fun abc() {
        assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad", hashOf("abc".encodeToByteArray()))
    }

    @Test fun aFiveMebibytePatternInOneCallAndInOddChunks() {
        val data = ByteArray(5 * 1024 * 1024) { (it % 251).toByte() }
        val expected = "16b632f11cf950dda67dc4c184a3f9e0aa1ffa4c18927bb8977e7da97ca25bca"
        assertEquals(expected, hashOf(data))
        assertEquals(expected, hashOf(data, chunk = 1 shl 20))
        assertEquals(expected, hashOf(data, chunk = 65_537))
    }

    @Test fun anOffsetAndLengthHashOnlyThatSlice() {
        val h = Sha256()
        h.update("xxabcyy".encodeToByteArray(), 2, 3)
        assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad", h.hex())
    }
}

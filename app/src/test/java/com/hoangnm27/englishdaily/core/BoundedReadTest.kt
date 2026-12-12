package com.hoangnm27.englishdaily.core

import java.io.ByteArrayInputStream
import java.io.InputStream
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BoundedReadTest {
    @Test fun aStreamWithinTheCapIsReadWhole() {
        val data = ByteArray(1000) { (it % 251).toByte() }
        assertArrayEquals(data, readCapped(ByteArrayInputStream(data), 1000))
        assertArrayEquals(ByteArray(0), readCapped(ByteArrayInputStream(ByteArray(0)), 10))
    }

    @Test fun oneByteOverTheCapIsRefused() {
        assertNull(readCapped(ByteArrayInputStream(ByteArray(1001)), 1000))
    }

    @Test fun aHugeStreamIsStoppedAtTheCapNotReadToTheEnd() {
        var served = 0L
        val endless = object : InputStream() {
            override fun read(): Int { served++; return 0 }
            override fun read(b: ByteArray, off: Int, len: Int): Int { served += len; return len }
        }
        assertNull(readCapped(endless, 200_000))
        assertEquals(true, served <= 200_000 + 64 * 1024)
    }
}

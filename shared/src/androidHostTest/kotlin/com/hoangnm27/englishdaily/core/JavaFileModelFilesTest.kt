package com.hoangnm27.englishdaily.core

import java.io.File
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals

/** The Android implementation must stamp exactly as 3.22.0 did, or every installed model would be hashed again. */
class JavaFileModelFilesTest {
    private val dir: File = Files.createTempDirectory("jfm").toFile()

    @AfterTest fun tearDown() { dir.deleteRecursively() }

    @Test fun stampIsLengthColonLastModifiedOfJavaIoFile() {
        val f = File(dir, "m.task").also { it.writeText("abcdef") }
        f.setLastModified(1_700_000_123_456L)
        assertEquals("${f.length()}:${f.lastModified()}", JavaFileModelFiles.stamp(f.absolutePath))
        assertEquals("6:1700000123456", JavaFileModelFiles.stamp(f.absolutePath))
    }

    @Test fun aMissingFileStampsAsZeroLength() {
        assertEquals("0:0", JavaFileModelFiles.stamp(File(dir, "none").absolutePath))
    }
}

package com.hoangnm27.englishdaily.core

import java.io.File
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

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

    @Test fun aMarkerWrittenTheWay3_22WroteItIsReadyAndAChangedFileIsNot() {
        val f = File(dir, "m2.task").also { it.writeText("abcdef") }
        val model = ModelFile(JavaFileModelFiles)
        // What 3.22.0 wrote: "<length>:<lastModified>" in "<file>.ok" next to the file.
        File(dir, "m2.task.ok").writeText("${f.length()}:${f.lastModified()}")
        assertTrue(model.isReady(f.absolutePath))
        f.setLastModified(f.lastModified() + 5000)
        assertFalse(model.isReady(f.absolutePath))
        // and what this code writes is what 3.22.0 would accept: the same text
        f.setLastModified(1_700_000_000_000L)
        model.writeMarker(f.absolutePath)
        assertEquals("6:1700000000000", File(dir, "m2.task.ok").readText())
    }
}

package com.hoangnm27.englishdaily.core

import okio.Path.Companion.toPath
import okio.fakefilesystem.FakeFileSystem
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** [OkioModelFiles] (the iOS implementation) on a fake file system: the operations the model manager relies on. */
class ModelFilesTest {
    private val fs = FakeFileSystem()
    private val files = OkioModelFiles(fs)
    private val dir = "/models"

    init { fs.createDirectories(dir.toPath()) }

    @Test fun missingFileHasNoLengthAndIsNotAFile() {
        assertFalse(files.isFile("$dir/m"))
        assertEquals(0L, files.length("$dir/m"))
        assertNull(files.readText("$dir/m"))
    }

    @Test fun aDirectoryIsNotAFile() {
        fs.createDirectories("$dir/d".toPath())
        assertFalse(files.isFile("$dir/d"))
    }

    @Test fun writeReadLengthAndStampFormat() {
        assertTrue(files.writeText("$dir/m", "abcdef"))
        assertTrue(files.isFile("$dir/m"))
        assertEquals(6L, files.length("$dir/m"))
        assertEquals("abcdef", files.readText("$dir/m"))
        // "<length>:<lastModified in ms>"
        assertTrue(Regex("""6:\d+""").matches(files.stamp("$dir/m")), files.stamp("$dir/m"))
    }

    @Test fun renameMovesTheFileAndFailsWhenADirectoryIsInTheWay() {
        files.writeText("$dir/a", "x")
        assertTrue(files.rename("$dir/a", "$dir/b"))
        assertFalse(files.isFile("$dir/a"))
        assertTrue(files.isFile("$dir/b"))
        fs.createDirectories("$dir/d".toPath())
        files.writeText("$dir/d/child", "x")
        files.writeText("$dir/c", "y")
        assertFalse(files.rename("$dir/c", "$dir/d"))
        assertTrue(files.isFile("$dir/c"))
    }

    @Test fun deleteIgnoresAMissingFile() {
        files.delete("$dir/none")
        files.writeText("$dir/a", "x")
        files.delete("$dir/a")
        assertFalse(files.isFile("$dir/a"))
    }

    @Test fun readChunksCoversTheWholeFileInOrder() {
        val data = ByteArray(2500) { (it % 7).toByte() }
        fs.write("$dir/big".toPath()) { write(data) }
        val got = ArrayList<Byte>()
        var chunks = 0
        files.readChunks("$dir/big", bufferSize = 1000) { b, n -> chunks++; for (i in 0 until n) got += b[i] }
        assertEquals(data.toList(), got)
        assertTrue(chunks >= 3)
    }

    @Test fun sha256OfAFile() {
        files.writeText("$dir/abc", "abc")
        assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad", sha256Of(files, "$dir/abc"))
    }
}

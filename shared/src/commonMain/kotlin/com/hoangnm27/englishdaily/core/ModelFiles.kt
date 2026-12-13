package com.hoangnm27.englishdaily.core

import okio.FileSystem
import okio.Path.Companion.toPath

/**
 * The few file operations the model manager needs, on plain string paths. Android uses [JavaFileModelFiles]
 * (java.io.File, so the stamp is exactly what 3.22 wrote); iOS uses [OkioModelFiles].
 */
interface ModelFiles {
    fun isFile(path: String): Boolean

    /** Length in bytes, 0 when there is no such file. */
    fun length(path: String): Long

    /** What the marker of the file at [path] must say right now: "<length>:<lastModified in ms>". */
    fun stamp(path: String): String

    /** The whole text of a small file, or null when it is missing or unreadable. */
    fun readText(path: String): String?

    fun writeText(path: String, text: String): Boolean

    /** Moves [from] to [to]; false when it could not (a directory in the way, no space, ...). */
    fun rename(from: String, to: String): Boolean

    /** Deletes the file; a missing file is not an error. */
    fun delete(path: String)

    /** Reads the file front to back in chunks of up to [bufferSize] bytes; [onChunk] gets the buffer and the count. */
    fun readChunks(path: String, bufferSize: Int = 1 shl 20, onChunk: (ByteArray, Int) -> Unit)
}

/** The lower-case SHA-256 of the file at [path], read in 1 MiB chunks. Call it off the main thread. */
fun sha256Of(files: ModelFiles, path: String): String {
    val h = Sha256()
    files.readChunks(path) { buf, n -> h.update(buf, 0, n) }
    return h.hex()
}

/** [ModelFiles] over okio, for iOS and for tests with a fake file system. */
class OkioModelFiles(private val fs: FileSystem) : ModelFiles {
    override fun isFile(path: String) = fs.metadataOrNull(path.toPath())?.isRegularFile == true

    override fun length(path: String) = fs.metadataOrNull(path.toPath())?.size ?: 0L

    override fun stamp(path: String): String {
        val m = fs.metadataOrNull(path.toPath())
        return "${m?.size ?: 0L}:${m?.lastModifiedAtMillis ?: 0L}"
    }

    override fun readText(path: String): String? = runCatching { fs.read(path.toPath()) { readUtf8() } }.getOrNull()

    override fun writeText(path: String, text: String): Boolean =
        runCatching { fs.write(path.toPath()) { writeUtf8(text) }; true }.getOrDefault(false)

    override fun rename(from: String, to: String): Boolean =
        runCatching { fs.atomicMove(from.toPath(), to.toPath()); true }.getOrDefault(false)

    override fun delete(path: String) {
        runCatching { fs.delete(path.toPath(), mustExist = false) }
    }

    override fun readChunks(path: String, bufferSize: Int, onChunk: (ByteArray, Int) -> Unit) {
        fs.read(path.toPath()) {
            val buf = ByteArray(bufferSize)
            while (true) {
                val n = read(buf, 0, buf.size)
                if (n < 0) break
                onChunk(buf, n)
            }
        }
    }
}

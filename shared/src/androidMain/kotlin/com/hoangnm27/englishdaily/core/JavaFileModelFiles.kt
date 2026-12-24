package com.hoangnm27.englishdaily.core

import java.io.File

/** [ModelFiles] on java.io.File: the stamp is "${length()}:${lastModified()}", exactly as 3.22.0 wrote it. */
object JavaFileModelFiles : ModelFiles {
    override fun isFile(path: String) = File(path).isFile

    override fun length(path: String) = File(path).length()

    override fun stamp(path: String): String {
        val f = File(path)
        return "${f.length()}:${f.lastModified()}"
    }

    override fun readText(path: String): String? = runCatching { File(path).readText() }.getOrNull()

    override fun writeText(path: String, text: String): Boolean = runCatching { File(path).writeText(text); true }.getOrDefault(false)

    override fun rename(from: String, to: String) = File(from).renameTo(File(to))

    override fun delete(path: String) { File(path).delete() }

    override fun readChunks(path: String, bufferSize: Int, onChunk: (ByteArray, Int) -> Unit) {
        File(path).inputStream().use { inp ->
            val buf = ByteArray(bufferSize)
            while (true) {
                val n = inp.read(buf)
                if (n < 0) break
                onChunk(buf, n)
            }
        }
    }
}

package com.hoangnm27.englishdaily.core

/** An in-memory [ModelFiles] whose modification time the test controls, so a "stale marker" can be made exactly. */
class MemModelFiles : ModelFiles {
    private val data = HashMap<String, ByteArray>()
    private val mtimes = HashMap<String, Long>()
    private val dirs = HashSet<String>()
    private var clock = 1_000L

    /** Creates or replaces a file; its modification time moves forward. */
    fun write(path: String, text: String) { data[path] = text.encodeToByteArray(); mtimes[path] = ++clock }

    fun exists(path: String) = path in data || path in dirs

    fun mtime(path: String) = mtimes[path] ?: 0L

    fun setMtime(path: String, millis: Long) { mtimes[path] = millis }

    /** A directory with a file in it, so a rename onto [path] fails. */
    fun makeDirWithChild(path: String) { dirs += path; data["$path/x"] = ByteArray(1) }

    override fun isFile(path: String) = path in data
    override fun length(path: String) = data[path]?.size?.toLong() ?: 0L
    override fun stamp(path: String) = "${length(path)}:${mtime(path)}"
    override fun readText(path: String) = data[path]?.decodeToString()
    override fun writeText(path: String, text: String): Boolean { write(path, text); return true }

    override fun rename(from: String, to: String): Boolean {
        if (to in dirs || from !in data) return false
        data[to] = data.remove(from)!!
        mtimes[to] = mtimes.remove(from) ?: ++clock
        return true
    }

    override fun delete(path: String) { data.remove(path); mtimes.remove(path) }

    override fun readChunks(path: String, bufferSize: Int, onChunk: (ByteArray, Int) -> Unit) {
        val d = data[path] ?: error("no such file: $path")
        var i = 0
        while (i < d.size) {
            val n = minOf(bufferSize, d.size - i)
            onChunk(d.copyOfRange(i, i + n), n)
            i += n
        }
    }
}

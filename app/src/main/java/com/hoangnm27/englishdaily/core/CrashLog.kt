package com.hoangnm27.englishdaily.core

import android.content.Context
import android.os.Build
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Keeps the last crashes in a local file. Nothing is uploaded: the learner can copy the log from Settings
 * and send it when reporting a problem.
 */
object CrashLog {
    private const val FILE = "crash.log"
    private const val MAX_BYTES = 64 * 1024

    fun file(context: Context) = File(context.filesDir, FILE)

    fun install(context: Context, versionName: String) {
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            runCatching { append(context, versionName, thread.name, error) }
            previous?.uncaughtException(thread, error)
        }
    }

    internal fun format(versionName: String, threadName: String, error: Throwable, at: Date = Date()): String {
        val trace = StringWriter().also { error.printStackTrace(PrintWriter(it)) }.toString()
        val time = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(at)
        return "=== $time  v$versionName  Android ${Build.VERSION.RELEASE}  ${Build.MODEL}  thread=$threadName\n$trace\n"
    }

    private fun append(context: Context, versionName: String, threadName: String, error: Throwable) {
        val f = file(context)
        val old = if (f.exists()) f.readText() else ""
        val text = old + format(versionName, threadName, error)
        // Keep only the newest part so the file never grows without limit.
        f.writeText(if (text.length > MAX_BYTES) text.takeLast(MAX_BYTES) else text)
    }

    /** Records an error that was caught and survived (nothing crashed), so it still shows in the log Settings can copy. */
    fun caught(context: Context, versionName: String, what: String, error: Throwable) {
        runCatching { append(context, versionName, what, error) }
    }

    fun read(context: Context): String = file(context).takeIf { it.exists() }?.readText().orEmpty()

    fun clear(context: Context) { file(context).delete() }
}

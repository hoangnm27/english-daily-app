package com.hoangnm27.englishdaily.ui

import java.io.File

/**
 * The app's Kotlin sources for tests that read code. Since 3.14.0 the adult UI lives in the shared :ui module
 * (docs/plans/phase-4a-ios-app.md), so a file is looked up in the Android app and in both :ui source sets, by its
 * path under com/hoangnm27/englishdaily. Unit tests run with the :app module as working directory.
 */
object UiSources {
    val roots = listOf(
        File("src/main/java/com/hoangnm27/englishdaily"),
        File("../ui/src/commonMain/kotlin/com/hoangnm27/englishdaily"),
        File("../ui/src/androidMain/kotlin/com/hoangnm27/englishdaily"),
    )

    /** The one file at [path], wherever it lives now; fails when it is missing or exists twice. */
    fun file(path: String): File {
        val found = roots.map { File(it, path) }.filter { it.isFile }
        require(found.size == 1) { "$path found ${found.size} times under $roots" }
        return found.single()
    }

    fun read(path: String): String = file(path).readText()

    /** Every .kt file under [dir] in all roots. */
    fun files(dir: String = ""): List<File> =
        roots.map { File(it, dir) }.filter { it.isDirectory }.flatMap { d -> d.walkTopDown().filter { it.extension == "kt" }.toList() }
}

package com.hoangnm27.englishdaily.data

import androidx.room.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO

/** [path] is the absolute file path of the profile's database in the app's documents directory. */
fun createAppDb(path: String): AppDb =
    Room.databaseBuilder<AppDb>(name = path)
        .setDriver(BundledSQLiteDriver())
        .setQueryCoroutineContext(Dispatchers.IO)
        .build()

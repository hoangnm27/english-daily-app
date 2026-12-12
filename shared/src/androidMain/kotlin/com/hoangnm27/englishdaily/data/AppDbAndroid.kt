package com.hoangnm27.englishdaily.data

import android.content.Context
import androidx.room.Room

/**
 * [name] is the profile's file (see LearnerProfile.dbName); every profile has the same schema.
 * Android keeps the framework SQLite (no driver set), exactly as before the move to shared code.
 */
fun createAppDb(context: Context, name: String = "english-daily.db"): AppDb =
    Room.databaseBuilder<AppDb>(context.applicationContext, name).build()

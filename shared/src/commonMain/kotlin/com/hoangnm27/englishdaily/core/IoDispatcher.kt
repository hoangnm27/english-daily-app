package com.hoangnm27.englishdaily.core

import kotlinx.coroutines.CoroutineDispatcher

/** Where file hashing and moving run: Dispatchers.IO on both platforms (it is not in the common API). */
expect val ioDispatcher: CoroutineDispatcher

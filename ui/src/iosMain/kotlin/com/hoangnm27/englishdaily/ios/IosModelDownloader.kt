package com.hoangnm27.englishdaily.ios

import com.hoangnm27.englishdaily.core.FaultTransport
import com.hoangnm27.englishdaily.core.ModelDownload
import com.hoangnm27.englishdaily.core.ModelDownloadJob
import com.hoangnm27.englishdaily.core.ModelPin
import com.hoangnm27.englishdaily.core.ModelVerifier
import kotlinx.cinterop.ExperimentalForeignApi
import platform.UIKit.UIApplication
import platform.UIKit.UIBackgroundTaskInvalid

/**
 * The iOS model download of [pin]: [ModelDownloadJob] over a foreground NSURLSession, wrapped in a UIKit background task
 * so a short app switch does not end it. [fault] is one of the debug faults (plan M2: net-drop, disk-full, truncate),
 * passed in only by AI_CHECK builds; null in every other build.
 */
@OptIn(ExperimentalForeignApi::class)
object IosModelDownloader {
    fun create(pin: ModelPin, verifier: ModelVerifier, fault: String? = null): ModelDownload = ModelDownloadJob(
        files = IosModelStore.files,
        verifier = verifier,
        transport = FaultTransport(UrlSessionTransport(), fault),
        url = pin.url,
        expectedBytes = pin.bytes,
        partPath = IosModelStore.partPath(pin),
        resumePath = IosModelStore.resumePath(pin),
        freeBytes = if (fault == "disk-full") ({ 0L }) else ({ IosModelStore.freeBytes() }),
        guard = { body -> inBackgroundTask(body) },
    )

    private suspend fun inBackgroundTask(body: suspend () -> ModelDownload.Result): ModelDownload.Result {
        val app = UIApplication.sharedApplication
        var id = UIBackgroundTaskInvalid
        id = app.beginBackgroundTaskWithName("bikid-model-download") {
            // Time is up: the job is cancelled by the system's suspension; the next start resumes from the resume data.
            if (id != UIBackgroundTaskInvalid) { app.endBackgroundTask(id); id = UIBackgroundTaskInvalid }
        }
        try {
            return body()
        } finally {
            if (id != UIBackgroundTaskInvalid) { app.endBackgroundTask(id); id = UIBackgroundTaskInvalid }
        }
    }
}

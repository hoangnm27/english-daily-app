package com.hoangnm27.englishdaily.core

import android.app.DownloadManager
import android.content.Context
import android.net.Uri
import androidx.core.net.toUri
import com.hoangnm27.englishdaily.data.DevicePrefs
import kotlinx.coroutines.delay
import java.io.File
import java.util.concurrent.atomic.AtomicInteger

/** What to do with a DownloadManager job left over from an earlier run of the app. */
enum class AttachPlan { Attach, Fresh }

/**
 * [dmStatus] is the DownloadManager status of the stored job, or null when the manager no longer knows it. A job that
 * is running, pending or paused is followed, never deleted. A finished one is followed only while its part file is
 * there in full (it then goes straight to the check); anything else is removed and started again.
 */
fun attachPlan(dmStatus: Int?, partIsComplete: Boolean): AttachPlan = when (dmStatus) {
    DownloadManager.STATUS_RUNNING, DownloadManager.STATUS_PENDING, DownloadManager.STATUS_PAUSED -> AttachPlan.Attach
    DownloadManager.STATUS_SUCCESSFUL -> if (partIsComplete) AttachPlan.Attach else AttachPlan.Fresh
    else -> AttachPlan.Fresh
}

/**
 * One model download through the system DownloadManager (3.22.0): one job per model even across a restart of the app
 * (the job id is kept in the device-only prefs file, and a job that the manager still holds for the part file is found
 * by its local URI), then the check and the rename through [verifier].
 */
class ModelDownloader(
    private val context: Context,
    private val device: DevicePrefs,
    private val key: String,
    private val verifier: ModelVerifier,
    private val part: File,
    private val url: String,
    private val title: String,
    private val description: String,
    private val expectedBytes: Long,
) : ModelDownload {
    /** Bumped by [cancel]: a poll loop that started under an older number stops. */
    private val generation = AtomicInteger(0)

    private fun dm() = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager

    private fun statusOf(id: Long): Int? =
        dm().query(DownloadManager.Query().setFilterById(id))?.use { c ->
            if (c.moveToFirst()) c.getInt(c.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS)) else null
        }

    /** A job the manager holds that writes to the part file: (id, status), e.g. one started by 3.21 and still running. */
    private fun jobForPart(): Pair<Long, Int>? {
        val target = Uri.fromFile(part).toString()
        dm().query(DownloadManager.Query())?.use { c ->
            while (c.moveToNext()) {
                val uri = c.getString(c.getColumnIndexOrThrow(DownloadManager.COLUMN_LOCAL_URI)) ?: continue
                if (uri == target) {
                    return c.getLong(c.getColumnIndexOrThrow(DownloadManager.COLUMN_ID)) to
                        c.getInt(c.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS))
                }
            }
        }
        return null
    }

    override suspend fun forget() = device.setDownloadId(key, null)

    override suspend fun cancel() {
        generation.incrementAndGet()
        val dm = dm()
        device.downloadId(key)?.let { runCatching { dm.remove(it) } }
        jobForPart()?.let { runCatching { dm.remove(it.first) } }
        part.delete()
        forget()
    }

    override suspend fun run(onProgress: (Int) -> Unit, onVerifying: () -> Unit): ModelDownload.Result {
        val dm = dm()
        val mine = generation.get()
        part.parentFile?.mkdirs()
        var id: Long? = null
        // The stored id first; with none (an older version's download still running) the manager is asked for a job on this file.
        val known: Pair<Long, Int>? = device.downloadId(key)?.let { it to (statusOf(it) ?: -1) } ?: jobForPart()
        if (known != null) {
            val plan = attachPlan(known.second.takeIf { it >= 0 }, part.isFile && part.length() == expectedBytes)
            if (plan == AttachPlan.Attach) {
                id = known.first
                device.setDownloadId(key, id)
            } else {
                dm.remove(known.first)
            }
        }
        if (id == null) {
            part.delete()
            val req = DownloadManager.Request(url.toUri())
                .setTitle(title)
                .setDescription(description)
                .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE)
                .setDestinationUri(Uri.fromFile(part))
                .setAllowedOverMetered(true)
            id = dm.enqueue(req)
            device.setDownloadId(key, id)
        }
        onProgress(0)
        while (true) {
            if (generation.get() != mine) return ModelDownload.Result.Cancelled
            val c = dm.query(DownloadManager.Query().setFilterById(id))
            if (c == null) { forget(); return ModelDownload.Result.Failed("Tải model bị huỷ") }
            val st: Int
            val done: Long
            c.use {
                if (!it.moveToFirst()) { forget(); return ModelDownload.Result.Failed("Tải model bị huỷ") }
                st = it.getInt(it.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS))
                done = it.getLong(it.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR))
            }
            when (st) {
                DownloadManager.STATUS_SUCCESSFUL -> {
                    onVerifying()
                    val outcome = verifier.verifyDownloaded(part.absolutePath)
                    if (generation.get() != mine) return ModelDownload.Result.Cancelled
                    forget()
                    dm.remove(id) // frees the manager's record; the part file is already renamed or deleted
                    return when (outcome) {
                        ModelVerifier.Outcome.Verified -> ModelDownload.Result.Verified
                        ModelVerifier.Outcome.Mismatch -> ModelDownload.Result.Failed("File tải về bị hỏng, hãy tải lại")
                        ModelVerifier.Outcome.RenameFailed -> ModelDownload.Result.Failed("Không lưu được file model, kiểm tra dung lượng rồi thử lại")
                    }
                }
                DownloadManager.STATUS_FAILED -> {
                    forget()
                    dm.remove(id)
                    return ModelDownload.Result.Failed("Tải model thất bại, kiểm tra mạng rồi thử lại")
                }
                else -> onProgress(((done * 100) / expectedBytes).toInt().coerceIn(0, 99))
            }
            delay(1000)
        }
    }
}

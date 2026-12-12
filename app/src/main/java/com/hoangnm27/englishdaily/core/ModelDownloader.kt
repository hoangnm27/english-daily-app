package com.hoangnm27.englishdaily.core

import android.app.DownloadManager
import android.content.Context
import android.net.Uri
import androidx.core.net.toUri
import com.hoangnm27.englishdaily.data.DevicePrefs
import kotlinx.coroutines.delay
import java.io.File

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
 * (the job id is kept in the device-only prefs file), then the check and the rename through [verifier].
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
) {
    sealed interface Result {
        data object Verified : Result
        data class Failed(val message: String) : Result
    }

    private fun dm() = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager

    private fun statusOf(id: Long): Int? =
        dm().query(DownloadManager.Query().setFilterById(id))?.use { c ->
            if (c.moveToFirst()) c.getInt(c.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS)) else null
        }

    /** Forgets the stored job, after a delete, a failure or a success. */
    suspend fun forget() = device.setDownloadId(key, null)

    suspend fun run(onProgress: (Int) -> Unit, onVerifying: () -> Unit): Result {
        val dm = dm()
        part.parentFile?.mkdirs()
        var id: Long? = null
        val stored = device.downloadId(key)
        if (stored != null) {
            val plan = attachPlan(statusOf(stored), part.isFile && part.length() == expectedBytes)
            if (plan == AttachPlan.Attach) id = stored else { dm.remove(stored); part.delete() }
        } else {
            part.delete()
        }
        if (id == null) {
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
            val c = dm.query(DownloadManager.Query().setFilterById(id))
            if (c == null) { forget(); return Result.Failed("Tải model bị huỷ") }
            val st: Int
            val done: Long
            c.use {
                if (!it.moveToFirst()) { forget(); return Result.Failed("Tải model bị huỷ") }
                st = it.getInt(it.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS))
                done = it.getLong(it.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR))
            }
            when (st) {
                DownloadManager.STATUS_SUCCESSFUL -> {
                    onVerifying()
                    val outcome = verifier.verifyDownloaded(part)
                    forget()
                    dm.remove(id) // frees the manager's record; the part file is already renamed or deleted
                    return when (outcome) {
                        ModelVerifier.Outcome.Verified -> Result.Verified
                        ModelVerifier.Outcome.Mismatch -> Result.Failed("File tải về bị hỏng, hãy tải lại")
                        ModelVerifier.Outcome.RenameFailed -> Result.Failed("Không lưu được file model, kiểm tra dung lượng rồi thử lại")
                    }
                }
                DownloadManager.STATUS_FAILED -> {
                    forget()
                    return Result.Failed("Tải model thất bại, kiểm tra mạng rồi thử lại")
                }
                else -> onProgress(((done * 100) / expectedBytes).toInt().coerceIn(0, 99))
            }
            delay(1000)
        }
    }
}

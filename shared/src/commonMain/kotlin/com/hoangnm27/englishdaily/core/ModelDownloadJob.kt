package com.hoangnm27.englishdaily.core

import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi

/**
 * The one network step of a model download, with no platform types: iOS implements it with a foreground NSURLSession,
 * tests with a fake. [download] writes the finished file to [DownloadRequest.dest] (the platform moves its temporary
 * file there before its callback returns) and never keeps a half file there. A transport that can resume gives the
 * resume data to [DownloadRequest.saveResume] whenever a task ends early (a cancel or a failure that carries it).
 */
interface DownloadTransport {
    class DownloadRequest(
        val url: String,
        val dest: String,
        /** Resume data saved by an earlier, interrupted run; null for a fresh start. */
        val resume: ByteArray?,
        /** Bytes written so far and the total the server announced (0 when unknown). */
        val onProgress: (written: Long, total: Long) -> Unit,
        val saveResume: (ByteArray) -> Unit,
    )

    sealed interface Result {
        data object Finished : Result
        data object Cancelled : Result
        data class Failed(val message: String) : Result
    }

    suspend fun download(request: DownloadRequest): Result

    /** Stops the running task now. With [keepResume] the resume data goes to the request's sink first. */
    fun cancel(keepResume: Boolean)
}

/**
 * The platform-free download job of one model (iOS pron model): checks the free space, resumes from saved resume data,
 * hands the finished file to the [ModelVerifier] (size, SHA-256, rename, marker) and reports progress as a percent of
 * the pinned size, never above 99 before the check has passed. [ModelController] runs it unchanged.
 */
class ModelDownloadJob(
    private val files: ModelFiles,
    private val verifier: ModelVerifier,
    private val transport: DownloadTransport,
    private val url: String,
    private val expectedBytes: Long,
    /** Where a download is written before the check. */
    private val partPath: String,
    /** Where the resume data of an interrupted download is kept (as Base64 text). */
    private val resumePath: String,
    /** Free bytes on the volume that holds the model (the platform's "important usage" figure). */
    private val freeBytes: () -> Long,
    /** Runs the whole job inside a platform guard (iOS: a background task, so a short app switch does not end it). */
    private val guard: suspend (suspend () -> ModelDownload.Result) -> ModelDownload.Result = { it() },
) : ModelDownload {

    @OptIn(ExperimentalEncodingApi::class)
    private fun loadResume(): ByteArray? =
        files.readText(resumePath)?.takeIf { it.isNotBlank() }?.let { runCatching { Base64.decode(it.trim()) }.getOrNull() }

    @OptIn(ExperimentalEncodingApi::class)
    private fun saveResume(data: ByteArray) { files.writeText(resumePath, Base64.encode(data)) }

    override suspend fun run(onProgress: (Int) -> Unit, onVerifying: () -> Unit): ModelDownload.Result = guard {
        val need = expectedBytes * 11L / 10L
        if (freeBytes() < need) {
            return@guard ModelDownload.Result.Failed(
                "Không đủ dung lượng trống: cần khoảng ${(need + MB - 1) / MB} MB. Hãy xóa bớt dữ liệu rồi thử lại.",
            )
        }
        val resume = loadResume()
        files.delete(partPath)
        val result = transport.download(
            DownloadTransport.DownloadRequest(
                url = url, dest = partPath, resume = resume,
                onProgress = { written, total ->
                    val whole = if (expectedBytes > 0) expectedBytes else total
                    if (whole > 0) onProgress(((written * 100L) / whole).toInt().coerceIn(0, 99))
                },
                saveResume = { saveResume(it) },
            ),
        )
        when (result) {
            DownloadTransport.Result.Finished -> {
                files.delete(resumePath)
                onVerifying()
                when (verifier.verifyDownloaded(partPath)) {
                    ModelVerifier.Outcome.Verified -> ModelDownload.Result.Verified
                    ModelVerifier.Outcome.Mismatch ->
                        ModelDownload.Result.Failed("File model tải về không đúng (sai dung lượng hoặc mã kiểm tra). Hãy tải lại.")
                    ModelVerifier.Outcome.RenameFailed ->
                        ModelDownload.Result.Failed("Không lưu được file model. Kiểm tra dung lượng trống rồi tải lại.")
                }
            }
            DownloadTransport.Result.Cancelled -> ModelDownload.Result.Cancelled
            is DownloadTransport.Result.Failed -> ModelDownload.Result.Failed(result.message)
        }
    }

    override suspend fun cancel() {
        transport.cancel(keepResume = false)
        files.delete(partPath)
        files.delete(resumePath)
    }

    override suspend fun forget() { files.delete(resumePath) }

    private companion object { const val MB = 1024L * 1024L }
}

/**
 * Debug faults for the device checks (plan M2), switched on from a launch argument by AI_CHECK builds only. Each one
 * fires once per process, so the retry that follows works.
 */
class FaultTransport(private val inner: DownloadTransport, private val mode: String?, private val dropAtPercent: Int = 30) : DownloadTransport {
    private var fired = false

    override suspend fun download(request: DownloadTransport.DownloadRequest): DownloadTransport.Result {
        if (mode != "net-drop" || fired) return inner.download(request)
        var dropped = false
        val wrapped = DownloadTransport.DownloadRequest(
            request.url, request.dest, request.resume,
            onProgress = { w, t ->
                request.onProgress(w, t)
                if (!dropped && t > 0 && w * 100L / t >= dropAtPercent) { dropped = true; fired = true; inner.cancel(keepResume = true) }
            },
            saveResume = request.saveResume,
        )
        val r = inner.download(wrapped)
        return if (dropped) DownloadTransport.Result.Failed("Mất kết nối mạng giữa chừng. Bấm Thử lại để tải tiếp.") else r
    }

    override fun cancel(keepResume: Boolean) = inner.cancel(keepResume)
}

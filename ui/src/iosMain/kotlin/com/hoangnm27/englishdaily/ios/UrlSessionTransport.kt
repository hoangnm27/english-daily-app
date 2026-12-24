package com.hoangnm27.englishdaily.ios

import com.hoangnm27.englishdaily.core.DownloadTransport
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.ObjCSignatureOverride
import kotlinx.coroutines.suspendCancellableCoroutine
import platform.Foundation.NSData
import platform.Foundation.NSError
import platform.Foundation.NSFileManager
import platform.Foundation.NSHTTPURLResponse
import platform.Foundation.NSOperationQueue
import platform.Foundation.NSURL
import platform.Foundation.NSURLErrorCancelled
import platform.Foundation.NSURLSession
import platform.Foundation.NSURLSessionConfiguration
import platform.Foundation.NSURLSessionDownloadDelegateProtocol
import platform.Foundation.NSURLSessionDownloadTask
import platform.Foundation.NSURLSessionDownloadTaskResumeData
import platform.Foundation.NSURLSessionTask
import platform.darwin.NSObject
import kotlin.coroutines.resume

/**
 * One model download on a foreground NSURLSession (measured: 357 MB in 7.3 s on the iPad; no background session). The
 * delegate is a named class held by this object, because the session keeps its delegate strongly only until it is
 * invalidated. When the system finishes the download it moves its temporary file to the request's destination before
 * the callback returns (the file is deleted when it returns); resume data goes to the request's sink on a cancel or a
 * failure that carries it.
 */
@OptIn(ExperimentalForeignApi::class)
class UrlSessionTransport : DownloadTransport {
    private var task: NSURLSessionDownloadTask? = null
    private var session: NSURLSession? = null
    private var request: DownloadTransport.DownloadRequest? = null
    private var finish: ((DownloadTransport.Result) -> Unit)? = null
    private var moved = false
    private var badStatus: Int? = null
    private var done = false

    private val delegate = object : NSObject(), NSURLSessionDownloadDelegateProtocol {
        @ObjCSignatureOverride
        override fun URLSession(
            session: NSURLSession, downloadTask: NSURLSessionDownloadTask,
            didWriteData: Long, totalBytesWritten: Long, totalBytesExpectedToWrite: Long,
        ) {
            request?.onProgress?.invoke(totalBytesWritten, totalBytesExpectedToWrite)
        }

        @ObjCSignatureOverride
        override fun URLSession(session: NSURLSession, downloadTask: NSURLSessionDownloadTask, didFinishDownloadingToURL: NSURL) {
            val req = request ?: return
            val status = (downloadTask.response as? NSHTTPURLResponse)?.statusCode?.toInt()
            if (status != null && status !in 200..299) { badStatus = status; return }
            val fm = NSFileManager.defaultManager
            fm.removeItemAtPath(req.dest, null)
            // Moved here, before the callback returns: the system deletes its temporary file right after.
            moved = fm.moveItemAtURL(didFinishDownloadingToURL, NSURL.fileURLWithPath(req.dest), null)
        }

        @ObjCSignatureOverride
        override fun URLSession(session: NSURLSession, task: NSURLSessionTask, didCompleteWithError: NSError?) {
            val req = request ?: return
            val err = didCompleteWithError
            val result = when {
                err == null && moved -> DownloadTransport.Result.Finished
                err == null -> DownloadTransport.Result.Failed(
                    badStatus?.let { "Máy chủ trả lỗi $it khi tải model. Thử lại sau." } ?: "Không lưu được file model tải về. Kiểm tra dung lượng trống rồi thử lại.",
                )
                else -> {
                    (err.userInfo[NSURLSessionDownloadTaskResumeData] as? NSData)?.let { req.saveResume(it.toByteArray()) }
                    if (err.code == NSURLErrorCancelled) DownloadTransport.Result.Cancelled
                    else DownloadTransport.Result.Failed("Tải model thất bại: ${err.localizedDescription}")
                }
            }
            complete(result)
        }
    }

    private fun complete(r: DownloadTransport.Result) {
        if (done) return
        done = true
        session?.finishTasksAndInvalidate()
        session = null
        task = null
        finish?.invoke(r)
        finish = null
    }

    override suspend fun download(request: DownloadTransport.DownloadRequest): DownloadTransport.Result =
        suspendCancellableCoroutine { cont ->
            this.request = request
            moved = false; badStatus = null; done = false
            finish = { cont.resume(it) }
            val cfg = NSURLSessionConfiguration.defaultSessionConfiguration()
            cfg.timeoutIntervalForRequest = 60.0
            val queue = NSOperationQueue().also { it.maxConcurrentOperationCount = 1 }
            val s = NSURLSession.sessionWithConfiguration(cfg, delegate, queue)
            session = s
            val resumeData = request.resume
            val t = if (resumeData != null) s.downloadTaskWithResumeData(resumeData.toNSData())
            else s.downloadTaskWithURL(NSURL.URLWithString(request.url)!!)
            task = t
            cont.invokeOnCancellation { cancel(keepResume = true) }
            t.resume()
        }

    override fun cancel(keepResume: Boolean) {
        val t = task ?: return
        val req = request
        if (keepResume) t.cancelByProducingResumeData { data -> if (data != null && req != null) req.saveResume(data.toByteArray()) }
        else t.cancel()
    }
}

package com.hoangnm27.englishdaily.ios

import com.hoangnm27.englishdaily.core.DownloadTransport
import kotlinx.coroutines.test.runTest
import platform.Foundation.NSFileManager
import platform.Foundation.NSTemporaryDirectory
import platform.Foundation.NSURL
import platform.Foundation.dataWithContentsOfFile
import platform.Foundation.NSData
import platform.Foundation.writeToFile
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * The real NSURLSession path on the simulator, with a file: URL standing in for the server: the finished file must be at
 * the destination when download returns (the system deletes its temporary file when the delegate callback returns), and
 * a missing source must come back as a failure, never as a finished download.
 */
@OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)
class UrlSessionTransportTest {
    private val tmp = NSTemporaryDirectory().trimEnd('/')
    private val fm = NSFileManager.defaultManager

    private fun request(src: String, dest: String, onProgress: (Long, Long) -> Unit = { _, _ -> }) = DownloadTransport.DownloadRequest(
        url = NSURL.fileURLWithPath(src).absoluteString!!, dest = dest, resume = null,
        onProgress = onProgress, saveResume = {},
    )

    @Test fun aFinishedDownloadIsAtTheDestinationWhenDownloadReturns() = runTest {
        val src = "$tmp/bikid-src-${kotlin.random.Random.nextInt()}.bin"
        val dest = "$tmp/bikid-dest-${kotlin.random.Random.nextInt()}.part"
        val bytes = ByteArray(300_000) { (it % 251).toByte() }
        assertTrue(bytes.toNSData().writeToFile(src, true))
        var last = 0L
        val r = UrlSessionTransport().download(request(src, dest) { w, _ -> last = w })
        assertEquals(DownloadTransport.Result.Finished, r)
        assertTrue(fm.fileExistsAtPath(dest), "the temporary file was moved before the callback returned")
        assertContentEquals(bytes, NSData.dataWithContentsOfFile(dest)!!.toByteArray())
        assertTrue(last in 0..bytes.size.toLong())
        fm.removeItemAtPath(src, null); fm.removeItemAtPath(dest, null)
    }

    @Test fun aMissingSourceFailsAndLeavesNothingAtTheDestination() = runTest {
        val dest = "$tmp/bikid-dest-${kotlin.random.Random.nextInt()}.part"
        val r = UrlSessionTransport().download(request("$tmp/bikid-no-such-file.bin", dest))
        assertTrue(r is DownloadTransport.Result.Failed, "$r")
        assertTrue(!fm.fileExistsAtPath(dest))
    }

    @Test fun aSecondDownloadWithTheSameTransportObjectWorks() = runTest {
        val src = "$tmp/bikid-src2-${kotlin.random.Random.nextInt()}.bin"
        val dest = "$tmp/bikid-dest2-${kotlin.random.Random.nextInt()}.part"
        assertTrue(ByteArray(10) { 7 }.toNSData().writeToFile(src, true))
        val t = UrlSessionTransport()
        repeat(2) {
            assertEquals(DownloadTransport.Result.Finished, t.download(request(src, dest)))
            assertTrue(fm.fileExistsAtPath(dest))
        }
        fm.removeItemAtPath(src, null); fm.removeItemAtPath(dest, null)
    }
}

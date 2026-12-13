package com.hoangnm27.englishdaily.ios

import com.hoangnm27.englishdaily.core.ModelPins
import com.hoangnm27.englishdaily.core.ModelVerifier
import com.hoangnm27.englishdaily.ios.bridge.IosBridges
import com.hoangnm27.englishdaily.ios.bridge.IosPhonemeBridge
import com.hoangnm27.englishdaily.pron.MemoryProbe
import com.hoangnm27.englishdaily.pron.ModelPronEngine
import com.hoangnm27.englishdaily.pron.PhonemeLogits
import com.hoangnm27.englishdaily.pron.PhonemeRuntime
import com.hoangnm27.englishdaily.pron.PhonemeSession
import com.hoangnm27.englishdaily.ui.platform.PronPort
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.convert
import kotlinx.cinterop.usePinned
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import platform.Foundation.NSData
import platform.Foundation.NSNotificationCenter
import platform.Foundation.NSOperationQueue
import platform.Foundation.dataWithBytes
import platform.UIKit.UIApplicationDidReceiveMemoryWarningNotification
import platform.posix.memcpy

/** The Swift ORT bridge seen as a [PhonemeRuntime]: Float32 samples go over as NSData and the logits come back as NSData. */
@OptIn(ExperimentalForeignApi::class)
class IosPhonemeRuntime(private val bridge: IosPhonemeBridge) : PhonemeRuntime {
    override fun open(modelPath: String): PhonemeSession {
        bridge.load(modelPath)?.let { error("ONNX Runtime: $it") }
        return object : PhonemeSession {
            override fun logits(samples: FloatArray): PhonemeLogits? {
                val r = bridge.run(samples.toNSData()) ?: return null
                return PhonemeLogits(r.frames, r.classes, r.data.toFloatArray())
            }

            override fun close() = bridge.close()
        }
    }
}

@OptIn(ExperimentalForeignApi::class)
private fun FloatArray.toNSData(): NSData =
    if (isEmpty()) NSData() else usePinned { NSData.dataWithBytes(it.addressOf(0), (size * 4).convert()) }

@OptIn(ExperimentalForeignApi::class)
private fun NSData.toFloatArray(): FloatArray {
    val n = length.toInt() / 4
    val out = FloatArray(n)
    if (n > 0) out.usePinned { memcpy(it.addressOf(0), bytes, (n * 4).convert()) }
    return out
}

/** Builds the iOS pronunciation engine from the Swift bridges. */
@OptIn(ExperimentalForeignApi::class)
object IosPron {
    /** The engine, or null when the build has no ONNX Runtime (no phoneme bridge): the lab then stays off. */
    fun create(bridges: IosBridges, scope: CoroutineScope): PronPort? {
        val bridge = bridges.phoneme ?: return null
        val pin = ModelPins.ios.first { it.key == "pron" }
        val modelPath = IosModelStore.modelPath(pin)
        val fault = bridges.fault
        // Debug fault `truncate` (AI_CHECK builds only): the model on disk is one byte short, so its marker no longer matches.
        if (fault == "truncate") IosModelStore.truncateForFault(modelPath)
        val verifier = ModelVerifier(IosModelStore.files, modelPath, pin.bytes, pin.sha256)
        val probe = bridges.memory
        val log = bridges.log ?: { _: String -> }
        val engine = ModelPronEngine(
            verifier = verifier,
            modelPath = modelPath,
            job = IosModelDownloader.create(pin, verifier, fault),
            runtime = IosPhonemeRuntime(bridge),
            memory = probe?.let { p -> MemoryProbe { p.availableBytes() } },
            vocabJson = { IosStorage.bundleText("pron/phoneme-vocab.json") },
            cmudict = { IosStorage.bundleText("pron/cmudict.txt").lineSequence() },
            log = { line -> println("BIKID $line"); log(line) },
        )
        // The system wants memory back: close the session now (reloading costs about 280 ms warm).
        NSNotificationCenter.defaultCenter.addObserverForName(UIApplicationDidReceiveMemoryWarningNotification, null, NSOperationQueue.mainQueue) { _ ->
            scope.launch { engine.onMemoryWarning() }
        }
        return engine
    }
}

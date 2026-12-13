package com.hoangnm27.englishdaily.ios.bridge

import platform.Foundation.NSData

/**
 * The pronunciation model on ONNX Runtime, implemented in Swift (`OrtPhonemeBridge.swift`, wrapped by
 * `PhonemeBridgeAdapter.swift`) and passed in through [IosBridges]. An ObjC protocol, so only primitives and Foundation
 * types appear in the signatures. Calls are made one at a time under the engine's model lock.
 */
interface IosPhonemeBridge {
    /** Loads the model file at [path], closing an earlier session first. Returns null on success, else the error text. */
    fun load(path: String): String?

    /** Runs the model on [samples] (Float32 mono 16 kHz, normalized, native byte order). Null on an error; see [lastError]. */
    fun run(samples: NSData): IosPhonemeLogits?

    /** Releases the session and every ORT object. Safe to call twice. */
    fun close()

    /** The text of the last ORT error, for the log. */
    fun lastError(): String
}

/** Frame logits of one run: [frames] x [classes] Float32 values in [data], row-major. Created by Swift. */
class IosPhonemeLogits(val frames: Int, val classes: Int, val data: NSData)

/** `os_proc_available_memory()`, implemented in Swift: the bytes the system would still let the app allocate. */
interface IosMemoryProbe {
    fun availableBytes(): Long
}

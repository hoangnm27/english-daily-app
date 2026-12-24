package com.hoangnm27.englishdaily.ios.bridge

/**
 * The Swift objects the iOS host passes to [com.hoangnm27.englishdaily.ios.MainViewController]. Each field is optional:
 * a build or device without the matching Swift object simply has no feature. Kotlin keeps this in a strong reference
 * (ObjC delegates are weak). A plain class with settable fields, so adding a bridge does not change the Swift initializer.
 */
class IosBridges {
    var tutor: IosTutorBridge? = null

    /** The pronunciation model on ONNX Runtime; null when the build has no ORT, and the lab then stays off. */
    var phoneme: IosPhonemeBridge? = null

    /** Available-memory reading for the pron lab's refusal rule; null reads as "unknown", which does not refuse. */
    var memory: IosMemoryProbe? = null

    /** A debug fault for the model download (`net-drop`, `disk-full`, `truncate`), set by Swift only in `AI_CHECK` builds. */
    var fault: String? = null

    /** Set by Swift only in `AI_CHECK` builds; lines go to `Documents/ai-check.log`. */
    var log: ((String) -> Unit)? = null
}

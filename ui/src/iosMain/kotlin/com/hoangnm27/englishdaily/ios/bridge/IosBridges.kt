package com.hoangnm27.englishdaily.ios.bridge

/**
 * The Swift objects the iOS host passes to [com.hoangnm27.englishdaily.ios.MainViewController]. Each field is optional:
 * a build or device without the matching Swift object simply has no feature. Kotlin keeps this in a strong reference
 * (ObjC delegates are weak). A plain class with settable fields, so adding a bridge does not change the Swift initializer.
 */
class IosBridges {
    var tutor: IosTutorBridge? = null

    /** Set by Swift only in `AI_CHECK` builds; lines go to `Documents/ai-check.log`. */
    var log: ((String) -> Unit)? = null
}

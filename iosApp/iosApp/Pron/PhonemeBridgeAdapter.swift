#if ORT_LINKED
import Foundation
import BikidUi

/// Hands `OrtPhonemeBridge` to the Kotlin pron engine through the `IosPhonemeBridge` protocol (see IosBridges).
final class PhonemeBridgeAdapter: NSObject, IosPhonemeBridge {
    private let core: OrtPhonemeBridge?

    override init() {
        core = OrtPhonemeBridge()
        super.init()
    }

    func load(path: String) -> String? {
        guard let core else { return "ONNX Runtime does not match the API version of this build" }
        return core.load(path: path)
    }

    func run(samples: Data) -> IosPhonemeLogits? {
        guard let r = core?.run(samples) else { return nil }
        return IosPhonemeLogits(frames: Int32(r.frames), classes: Int32(r.classes), data: r.logits)
    }

    func close() { core?.close() }

    func lastError() -> String { core?.lastError ?? "" }
}

/// `os_proc_available_memory()` for the Kotlin side's refusal rule (load refused under 1.2 GB available).
final class MemoryProbeAdapter: NSObject, IosMemoryProbe {
    func availableBytes() -> Int64 { OrtPhonemeBridge.availableMemory() }
}
#endif

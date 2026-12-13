#if ORT_LINKED
import Foundation
import os

/// The phoneme model on ONNX Runtime's C API, with no Kotlin types so the CI test target can compile it alone.
/// Settings are the measured ones (plan v3.23.0, Phase 0, iPad Air 5): arena off, telemetry off, 4 intra-op threads.
/// With the arena off the footprint after a release is stable (352-357 MB against 173 MB idle). Every handle ORT hands
/// out is released in [close]; the model's input and output names are read from the session, not hard-coded.
final class OrtPhonemeBridge {
    private let api: OrtApi
    private var env: OpaquePointer?
    private var opts: OpaquePointer?
    private var session: OpaquePointer?
    private var mem: OpaquePointer?
    private var inName: UnsafeMutablePointer<CChar>?
    private var outName: UnsafeMutablePointer<CChar>?
    private var alloc: UnsafeMutablePointer<OrtAllocator>?
    private let lock = NSLock()

    private(set) var lastError = ""

    /// nil when the ORT C API of the linked library is not the version this app was built against.
    init?() {
        guard let a = OrtGetApiBase().pointee.GetApi(UInt32(ORT_API_VERSION))?.pointee else { return nil }
        api = a
    }

    deinit { closeLocked() }

    static var runtimeVersion: String {
        OrtGetApiBase().pointee.GetVersionString().map { String(cString: $0) } ?? "?"
    }

    /// Bytes the system would still let this app allocate (the plan's refusal rule reads this).
    static func availableMemory() -> Int64 { Int64(os_proc_available_memory()) }

    private func ok(_ st: OpaquePointer?, _ what: String) -> Bool {
        guard let st else { return true }
        let msg = api.GetErrorMessage(st).map { String(cString: $0) } ?? "?"
        lastError = "\(what): \(msg)"
        api.ReleaseStatus(st)
        return false
    }

    /// Loads the model at `path`, closing any earlier session first. Returns nil on success, else the error text;
    /// on an error nothing stays allocated.
    func load(path: String, threads: Int32 = 4) -> String? {
        lock.lock(); defer { lock.unlock() }
        closeLocked()
        lastError = ""
        guard ok(api.CreateEnv(ORT_LOGGING_LEVEL_WARNING, "bikid", &env), "CreateEnv") else { return failLoad() }
        // The app promises that nothing leaves the device: switch off ONNX Runtime's telemetry events.
        _ = ok(api.DisableTelemetryEvents(env), "DisableTelemetryEvents")
        guard ok(api.CreateSessionOptions(&opts), "CreateSessionOptions") else { return failLoad() }
        _ = ok(api.SetIntraOpNumThreads(opts, threads), "SetIntraOpNumThreads")
        // The CPU arena keeps every block it ever grew to; with it off, freed tensors go back to malloc.
        _ = ok(api.DisableCpuMemArena(opts), "DisableCpuMemArena")
        _ = ok(api.AddSessionConfigEntry(opts, "session.use_env_allocators", "0"), "AddSessionConfigEntry use_env_allocators")
        guard ok(api.CreateSession(env, path, opts, &session), "CreateSession") else { return failLoad() }
        guard ok(api.GetAllocatorWithDefaultOptions(&alloc), "GetAllocator") else { return failLoad() }
        guard ok(api.SessionGetInputName(session, 0, alloc, &inName), "InputName"), inName != nil else { return failLoad() }
        guard ok(api.SessionGetOutputName(session, 0, alloc, &outName), "OutputName"), outName != nil else { return failLoad() }
        guard ok(api.CreateCpuMemoryInfo(OrtArenaAllocator, OrtMemTypeDefault, &mem), "CreateCpuMemoryInfo") else { return failLoad() }
        return nil
    }

    private func failLoad() -> String {
        let e = lastError
        closeLocked()
        lastError = e
        return e
    }

    var isLoaded: Bool { lock.lock(); defer { lock.unlock() }; return session != nil }

    /// Logits [frames x classes], row-major Float32, copied once into `Data`; nil on any error (see `lastError`).
    /// `samples` is Float32 mono 16 kHz, already normalized; ORT reads it in place and never writes it.
    func run(_ samples: Data) -> (logits: Data, frames: Int, classes: Int)? {
        lock.lock(); defer { lock.unlock() }
        guard let session, let mem, let inName, let outName else { lastError = "no session"; return nil }
        let count = samples.count / MemoryLayout<Float>.size
        if count == 0 { lastError = "no samples"; return nil }
        var shape: [Int64] = [1, Int64(count)]
        var result: (logits: Data, frames: Int, classes: Int)?
        samples.withUnsafeBytes { (buf: UnsafeRawBufferPointer) in
            var input: OpaquePointer?
            let base = UnsafeMutableRawPointer(mutating: buf.baseAddress)
            guard ok(api.CreateTensorWithDataAsOrtValue(mem, base, buf.count, &shape, 2, ONNX_TENSOR_ELEMENT_DATA_TYPE_FLOAT, &input), "CreateTensor") else { return }
            defer { api.ReleaseValue(input) }
            var inNames: [UnsafePointer<CChar>?] = [UnsafePointer(inName)]
            var outNames: [UnsafePointer<CChar>?] = [UnsafePointer(outName)]
            var inputs: [OpaquePointer?] = [input]
            var outputs: [OpaquePointer?] = [nil]
            guard ok(api.Run(session, nil, &inNames, &inputs, 1, &outNames, 1, &outputs), "Run") else { return }
            defer { api.ReleaseValue(outputs[0]) }
            var info: OpaquePointer?
            guard ok(api.GetTensorTypeAndShape(outputs[0], &info), "GetTensorTypeAndShape") else { return }
            defer { api.ReleaseTensorTypeAndShapeInfo(info) }
            var n = 0
            guard ok(api.GetDimensionsCount(info, &n), "GetDimensionsCount"), n == 3 else { if lastError.isEmpty { lastError = "output rank \(n), expected 3" }; return }
            var dims = [Int64](repeating: 0, count: n)
            guard ok(api.GetDimensions(info, &dims, n), "GetDimensions") else { return }
            var data: UnsafeMutableRawPointer?
            guard ok(api.GetTensorMutableData(outputs[0], &data), "GetTensorMutableData"), let data else { return }
            let frames = Int(dims[1]), classes = Int(dims[2])
            result = (Data(bytes: data, count: frames * classes * MemoryLayout<Float>.size), frames, classes)
        }
        return result
    }

    /// Releases everything ONNX Runtime allocated for this bridge. Safe to call twice.
    func close() {
        lock.lock(); defer { lock.unlock() }
        closeLocked()
    }

    private func closeLocked() {
        if let alloc {
            if let inName { _ = api.AllocatorFree(alloc, UnsafeMutableRawPointer(inName)) }
            if let outName { _ = api.AllocatorFree(alloc, UnsafeMutableRawPointer(outName)) }
        }
        inName = nil
        outName = nil
        if mem != nil { api.ReleaseMemoryInfo(mem); mem = nil }
        if session != nil { api.ReleaseSession(session); session = nil }
        if opts != nil { api.ReleaseSessionOptions(opts); opts = nil }
        if env != nil { api.ReleaseEnv(env); env = nil }
        alloc = nil
    }
}
#endif

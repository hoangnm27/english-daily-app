#if AI_CHECK && AI_CHECK_ORT
import Foundation
import CryptoKit
import Darwin

/// P0-SPIKE-b: the pronunciation model on the own-built ONNX Runtime. C-API flow adapted from the archive spike
/// (AiProbes.onnx), with every ORT object released and the input name read from the model.
final class OrtRunner {
    private let api: OrtApi
    private var env: OpaquePointer?
    private var opts: OpaquePointer?
    private var session: OpaquePointer?
    private var mem: OpaquePointer?
    private var inName: UnsafeMutablePointer<CChar>?
    private var outName: UnsafeMutablePointer<CChar>?
    private var alloc: UnsafeMutablePointer<OrtAllocator>?
    private(set) var inputName = ""
    private(set) var outputName = ""
    private(set) var lastError = ""

    static func cstr(_ p: UnsafePointer<CChar>?) -> String { p.map { String(cString: $0) } ?? "?" }
    static var versionString: String { cstr(OrtGetApiBase().pointee.GetVersionString()) }

    init?() {
        guard let a = OrtGetApiBase().pointee.GetApi(UInt32(ORT_API_VERSION))?.pointee else { return nil }
        api = a
    }

    private func ok(_ st: OpaquePointer?, _ what: String) -> Bool {
        guard let st else { return true }
        lastError = "\(what): " + OrtRunner.cstr(api.GetErrorMessage(st))
        AiLog.say("ORT error at \(lastError)")
        api.ReleaseStatus(st)
        return false
    }

    /// Loads the model. Returns false (and leaves nothing allocated) on any error.
    func load(path: String, threads: Int32 = 4, arenaOff: Bool = true) -> Bool {
        guard ok(api.CreateEnv(ORT_LOGGING_LEVEL_WARNING, "bikid", &env), "CreateEnv") else { close(); return false }
        // The app promises that nothing leaves the device: switch off ONNX Runtime's telemetry events.
        _ = ok(api.DisableTelemetryEvents(env), "DisableTelemetryEvents")
        guard ok(api.CreateSessionOptions(&opts), "CreateSessionOptions") else { close(); return false }
        _ = ok(api.SetIntraOpNumThreads(opts, threads), "SetIntraOpNumThreads")
        if arenaOff {
            // The CPU arena keeps every block it ever grew to; with it off, freed tensors go back to malloc.
            _ = ok(api.DisableCpuMemArena(opts), "DisableCpuMemArena")
            // This session must not borrow allocators from the env either (default is already 0).
            _ = ok(api.AddSessionConfigEntry(opts, "session.use_env_allocators", "0"), "AddSessionConfigEntry use_env_allocators")
        }
        guard ok(api.CreateSession(env, path, opts, &session), "CreateSession") else { close(); return false }
        guard ok(api.GetAllocatorWithDefaultOptions(&alloc), "GetAllocator") else { close(); return false }
        guard ok(api.SessionGetInputName(session, 0, alloc, &inName), "InputName"), let inName else { close(); return false }
        guard ok(api.SessionGetOutputName(session, 0, alloc, &outName), "OutputName"), let outName else { close(); return false }
        inputName = String(cString: inName)
        outputName = String(cString: outName)
        guard ok(api.CreateCpuMemoryInfo(OrtArenaAllocator, OrtMemTypeDefault, &mem), "CreateCpuMemoryInfo") else { close(); return false }
        return true
    }

    /// Logits [frames x classes], row-major, or nil on error.
    func run(_ samples: [Float]) -> (logits: [Float], frames: Int, classes: Int)? {
        guard let session, let mem, let inName, let outName else { return nil }
        var x = samples
        var shape: [Int64] = [1, Int64(x.count)]
        var result: (logits: [Float], frames: Int, classes: Int)?
        x.withUnsafeMutableBytes { buf in
            var input: OpaquePointer?
            guard ok(api.CreateTensorWithDataAsOrtValue(mem, buf.baseAddress, buf.count, &shape, 2, ONNX_TENSOR_ELEMENT_DATA_TYPE_FLOAT, &input), "CreateTensor") else { return }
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
            _ = ok(api.GetDimensionsCount(info, &n), "GetDimensionsCount")
            var dims = [Int64](repeating: 0, count: n)
            _ = ok(api.GetDimensions(info, &dims, n), "GetDimensions")
            var data: UnsafeMutableRawPointer?
            guard ok(api.GetTensorMutableData(outputs[0], &data), "GetTensorMutableData"), let data, n == 3 else { return }
            let frames = Int(dims[1]), classes = Int(dims[2])
            let p = data.assumingMemoryBound(to: Float.self)
            result = (Array(UnsafeBufferPointer(start: p, count: frames * classes)), frames, classes)
        }
        return result
    }

    /// Releases everything ONNX Runtime allocated for this runner. Safe to call twice.
    func close() {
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

    deinit { close() }
}

enum OrtProbe {
    static let modelSHA = "616794bd723a99e00ed9d1ce5360e7fad9bf66a539ff2d843d4a58c0e5125e70"
    static let modelURL = URL(string: "https://huggingface.co/asingingbird/buddy-pronunciation-onnx/resolve/bbc37113ff91fdda6b2b1a79f44fbb78bdc4c588/en/v1/model.int8.onnx")!
    static let modelBytes: Int64 = 357_382_272
    static var modelFile: URL { AiLog.docs.appendingPathComponent("ai-check-pron.onnx") }

    // MARK: model file

    static func sha256Hex(of url: URL) -> String? {
        guard let h = try? FileHandle(forReadingFrom: url) else { return nil }
        defer { try? h.close() }
        var hasher = SHA256()
        while true {
            let chunk: Data? = autoreleasepool { (try? h.read(upToCount: 4 * 1_048_576)) ?? nil }
            guard let chunk, !chunk.isEmpty else { break }
            hasher.update(data: chunk)
        }
        return hasher.finalize().map { String(format: "%02x", $0) }.joined()
    }

    static func verifyModel() -> Bool {
        let f = modelFile
        guard let size = (try? FileManager.default.attributesOfItem(atPath: f.path)[.size] as? Int64) ?? nil else {
            AiLog.say("ORT model file missing at Documents/ai-check-pron.onnx")
            return false
        }
        let t0 = Date()
        let hex = sha256Hex(of: f) ?? "?"
        let okSha = hex == modelSHA
        AiLog.say("ORT O7 model integrity: \(okSha ? "PASS" : "FAIL") size=\(size) (expect \(modelBytes)) sha256=\(hex) hashTime=\(AiLog.f2(Date().timeIntervalSince(t0)))s")
        return okSha
    }

    final class Downloader: NSObject, URLSessionDownloadDelegate {
        private var cont: CheckedContinuation<Bool, Never>?
        private var lastPct = -10
        private let t0 = Date()
        func start() async -> Bool {
            await withCheckedContinuation { c in
                cont = c
                let s = URLSession(configuration: .default, delegate: self, delegateQueue: nil)
                s.downloadTask(with: OrtProbe.modelURL).resume()
            }
        }
        func urlSession(_ session: URLSession, downloadTask: URLSessionDownloadTask, didWriteData bytesWritten: Int64, totalBytesWritten: Int64, totalBytesExpectedToWrite: Int64) {
            let total = totalBytesExpectedToWrite > 0 ? totalBytesExpectedToWrite : OrtProbe.modelBytes
            let pct = Int(totalBytesWritten * 100 / total)
            if pct >= lastPct + 10 {
                lastPct = pct
                AiLog.say("ORT download \(pct)% \(totalBytesWritten / 1_048_576)MB \(AiLog.f2(Date().timeIntervalSince(t0)))s")
            }
        }
        func urlSession(_ session: URLSession, downloadTask: URLSessionDownloadTask, didFinishDownloadingTo location: URL) {
            do {
                let dest = OrtProbe.modelFile
                try? FileManager.default.removeItem(at: dest)
                try FileManager.default.moveItem(at: location, to: dest)
                AiLog.say("ORT download done in \(AiLog.f2(Date().timeIntervalSince(t0)))s")
                finish(true)
            } catch {
                AiLog.say("ORT download move error \(error)")
                finish(false)
            }
        }
        func urlSession(_ session: URLSession, task: URLSessionTask, didCompleteWithError error: Error?) {
            if let error {
                AiLog.say("ORT download error \(error)")
                finish(false)
            }
        }
        private func finish(_ ok: Bool) {
            cont?.resume(returning: ok)
            cont = nil
        }
    }

    static func download() async {
        AiLog.say("ORT download start (foreground URLSession) " + AiLog.mem() + " freeDisk=\(AiLog.freeDiskMB())MB")
        let done = await Downloader().start()
        if done { _ = verifyModel() }
    }

    /// Copies a file chosen in the Files picker over the model file.
    static func importPicked(_ url: URL) {
        let scoped = url.startAccessingSecurityScopedResource()
        defer { if scoped { url.stopAccessingSecurityScopedResource() } }
        do {
            try? FileManager.default.removeItem(at: modelFile)
            try FileManager.default.copyItem(at: url, to: modelFile)
            AiLog.say("ORT picked file copied from \(url.lastPathComponent)")
            _ = verifyModel()
        } catch {
            AiLog.say("ORT picked file copy error \(error)")
        }
    }

    // MARK: fixtures and decode

    static func readWav(_ url: URL) -> [Int16]? {
        guard let d = try? Data(contentsOf: url), d.count > 44 else { return nil }
        let bytes = [UInt8](d)
        var i = 12
        while i + 8 <= bytes.count {
            let id = String(bytes: bytes[i..<i + 4], encoding: .ascii) ?? ""
            let size = Int(bytes[i + 4]) | Int(bytes[i + 5]) << 8 | Int(bytes[i + 6]) << 16 | Int(bytes[i + 7]) << 24
            if id == "data" {
                let end = min(bytes.count, i + 8 + size)
                var out = [Int16]()
                out.reserveCapacity((end - i - 8) / 2)
                var j = i + 8
                while j + 1 < end {
                    out.append(Int16(bitPattern: UInt16(bytes[j]) | UInt16(bytes[j + 1]) << 8))
                    j += 2
                }
                return out
            }
            i += 8 + size + (size & 1)
        }
        return nil
    }

    /// Same input rule as the Android app (PcmRecorder.normalize): /32768, zero mean, unit variance.
    static func normalize(_ pcm: [Int16]) -> [Float] {
        var x = pcm.map { Float($0) / 32768 }
        if x.isEmpty { return x }
        let mean = x.reduce(0, +) / Float(x.count)
        var v = 0.0
        for s in x { v += Double((s - mean) * (s - mean)) }
        let std = Float((v / Double(x.count)).squareRoot() + 1e-7)
        for i in x.indices { x[i] = (x[i] - mean) / std }
        return x
    }

    static func loadVocab() -> [Int: String]? {
        guard let u = Bundle.main.url(forResource: "phoneme-vocab", withExtension: "json"),
              let d = try? Data(contentsOf: u),
              let o = try? JSONSerialization.jsonObject(with: d) as? [String: Int] else { return nil }
        var inv = [Int: String]()
        for (k, v) in o { inv[v] = k }
        return inv
    }

    /// Greedy CTC: argmax per frame, collapse repeats, drop the blank (id 124 "[PAD]") and the word space (id 0).
    static func decode(_ logits: [Float], frames: Int, classes: Int, vocab: [Int: String]) -> [String] {
        var out = [String]()
        var prev = -1
        for t in 0..<frames {
            var best = 0
            var bv = -Float.infinity
            for c in 0..<classes {
                let v = logits[t * classes + c]
                if v > bv { bv = v; best = c }
            }
            if best != prev && best != 124 && best != 0 { out.append(vocab[best] ?? "?\(best)") }
            prev = best
        }
        return out
    }

    static func editDistance(_ a: [String], _ b: [String]) -> Int {
        if a.isEmpty { return b.count }
        if b.isEmpty { return a.count }
        var prev = Array(0...b.count)
        for i in 1...a.count {
            var cur = [i] + [Int](repeating: 0, count: b.count)
            for j in 1...b.count {
                cur[j] = min(prev[j] + 1, cur[j - 1] + 1, prev[j - 1] + (a[i - 1] == b[j - 1] ? 0 : 1))
            }
            prev = cur
        }
        return prev[b.count]
    }

    static func reference(_ name: String) -> (frames: Int, classes: Int, tokens: [String])? {
        guard let u = Bundle.main.url(forResource: "fixture-ref", withExtension: "json"),
              let d = try? Data(contentsOf: u),
              let o = try? JSONSerialization.jsonObject(with: d) as? [String: [String: Any]],
              let e = o[name], let shape = e["shape"] as? [Int], shape.count == 2, let toks = e["tokens"] as? [String] else { return nil }
        return (shape[0], shape[1], toks)
    }

    // MARK: the probe

    static func runAll() async {
        AiLog.header()
        AiLog.say("ORT start; runtime version=\(OrtRunner.versionString) (expect 1.32.0)")
        guard FileManager.default.fileExists(atPath: modelFile.path) else {
            AiLog.say("ORT RESULT FAIL model not on the device: tap Download pron model or Pick model from Files first")
            return
        }
        guard let vocab = loadVocab() else { AiLog.say("ORT RESULT FAIL phoneme-vocab.json not in the app bundle"); return }
        let fixtures = ["fixture-3s", "fixture-12s"]
        var pcms = [String: [Float]]()
        for f in fixtures {
            guard let u = Bundle.main.url(forResource: f, withExtension: "wav"), let pcm = readWav(u) else { AiLog.say("ORT RESULT FAIL \(f).wav not in the app bundle"); return }
            pcms[f] = normalize(pcm)
            AiLog.say("ORT fixture \(f) samples=\(pcm.count) (\(AiLog.f2(Double(pcm.count) / 16000))s)")
        }
        let idle = AiLog.availMB()
        let idleFoot = AiLog.footprintMB()
        var footReleased = [Int]()
        AiLog.say("ORT idle " + AiLog.mem() + " arena=off, env created and released per cycle")
        var loadMs = [Int]()
        var medRun = [String: Double]()
        var parityNotes = [String]()
        var availAfterLoad = 0, footAfterLoad = 0, availAfter12 = 0
        var shapeOK = true

        for cycle in 1...3 {
            guard let r = OrtRunner() else { AiLog.say("ORT RESULT FAIL no ORT API"); return }
            let t0 = Date()
            let loaded = r.load(path: modelFile.path, arenaOff: true)
            let ms = Int(Date().timeIntervalSince(t0) * 1000)
            loadMs.append(ms)
            AiLog.say("ORT cycle\(cycle) load=\(ms)ms ok=\(loaded) input=\(r.inputName) output=\(r.outputName) " + AiLog.mem())
            if !loaded { AiLog.say("ORT RESULT O2 FAIL load error: \(r.lastError)"); return }
            if cycle == 1 { availAfterLoad = AiLog.availMB(); footAfterLoad = AiLog.footprintMB() }
            let names = cycle == 1 ? fixtures : ["fixture-12s"]
            for f in names {
                guard let x = pcms[f] else { continue }
                var times = [Double]()
                for run in 1...3 {
                    let t1 = Date()
                    guard let o = r.run(x) else { AiLog.say("ORT RESULT FAIL run error \(r.lastError)"); r.close(); return }
                    let dt = Date().timeIntervalSince(t1)
                    times.append(dt)
                    let toks = decode(o.logits, frames: o.frames, classes: o.classes, vocab: vocab)
                    AiLog.say("ORT cycle\(cycle) \(f) run\(run) \(AiLog.f2(dt))s shape=[\(o.frames),\(o.classes)] " + AiLog.mem())
                    if run == 1 {
                        AiLog.say("ORT \(f) decode: " + toks.joined(separator: " "))
                        if cycle == 1, let ref = reference(f) {
                            let d = editDistance(toks, ref.tokens)
                            let sameShape = ref.frames == o.frames && ref.classes == o.classes
                            if !sameShape { shapeOK = false }
                            parityNotes.append("\(f): shape \(sameShape ? "equal" : "DIFF ref=[\(ref.frames),\(ref.classes)]") editDistance=\(d) of \(ref.tokens.count)")
                        }
                    }
                    if f == "fixture-12s" && cycle == 1 && run == 3 { availAfter12 = AiLog.availMB() }
                }
                if cycle == 1 { medRun[f] = AiLog.median(times) }
            }
            r.close()
            footReleased.append(AiLog.footprintMB())
            AiLog.say("ORT cycle\(cycle) released (session, options and env freed) " + AiLog.mem())
        }
        let endAvail = AiLog.availMB()
        // One malloc pressure relief after the last cycle, only to see how much of the rest is freed-but-held memory.
        let freedByRelief = malloc_zone_pressure_relief(nil, 0)
        let footRelief = AiLog.footprintMB()
        AiLog.say("ORT after malloc_zone_pressure_relief: freed=\(freedByRelief / 1_048_576)MB " + AiLog.mem())

        func pf(_ ok: Bool) -> String { ok ? "PASS" : "FAIL" }
        AiLog.say("ORT RESULT O1 runtime version: \(OrtRunner.versionString) (expect 1.32.0)")
        AiLog.say("ORT RESULT O2 load: \(pf(loadMs[0] < 5000 && loadMs.dropFirst().allSatisfy { $0 < 3000 })) cold=\(loadMs[0])ms warm=\(loadMs.dropFirst().map(String.init).joined(separator: ","))ms (cold <5000, warm <3000)")
        AiLog.say("ORT RESULT O3 run (arena off): \(pf((medRun["fixture-12s"] ?? 99) < 3 && (medRun["fixture-3s"] ?? 99) < 1)) median 12s=\(AiLog.f2(medRun["fixture-12s"] ?? 0))s (<3) 3s=\(AiLog.f2(medRun["fixture-3s"] ?? 0))s (<1)")
        AiLog.say("ORT RESULT O4 memory: \(pf(availAfterLoad >= 800 && availAfter12 >= 500 && footAfterLoad <= 1024)) availAfterLoad=\(availAfterLoad)MB (>=800) availAfter12s=\(availAfter12)MB (>=500) footprintAfterLoad=\(footAfterLoad)MB (<=1024)")
        AiLog.say("ORT RESULT O5 parity (apply: shape equal and edit distance <= 1): shapeOK=\(shapeOK) " + (parityNotes.isEmpty ? "no reference file in bundle" : parityNotes.joined(separator: "; ")))
        AiLog.say("ORT RESULT O6 leak (old avail rule): \(pf(abs(idle - endAvail) <= 100)) idle=\(idle)MB afterCycles=\(endAvail)MB (within 100)")
        let lastRel = footReleased.last ?? 0
        let spread = (footReleased.max() ?? 0) - (footReleased.min() ?? 0)
        let nearIdle = lastRel - idleFoot <= 150
        let stable = spread <= 30
        AiLog.say("ORT RESULT O6v footprint after release, arena off: \(pf(nearIdle || stable)) idleFoot=\(idleFoot)MB released=\(footReleased.map(String.init).joined(separator: ","))MB lastMinusIdle=\(lastRel - idleFoot)MB (<=150: \(nearIdle)) spread=\(spread)MB (<=30: \(stable)) afterPressureRelief=\(footRelief)MB (arena on, earlier build: idle 202, released 805,820,819)")
        AiLog.say("ORT done " + AiLog.mem())
    }
}
#endif

#if ORT_LINKED
import XCTest

/// The Swift ORT bridge on the CI simulator: fixture-3s.wav against the logged reference of the Android run
/// (fixture-ref.json): same output shape and a greedy CTC decode within one edit of the reference tokens.
/// The 357 MB model is not in the repo; CI downloads it (cached by sha256) and passes its path in BIKID_ORT_MODEL.
final class OrtPhonemeBridgeTests: XCTestCase {
    private func modelPath() throws -> String {
        guard let p = ProcessInfo.processInfo.environment["BIKID_ORT_MODEL"], FileManager.default.fileExists(atPath: p) else {
            throw XCTSkip("BIKID_ORT_MODEL is not set; CI sets it")
        }
        return p
    }

    private func resource(_ name: String, _ ext: String) throws -> URL {
        let b = Bundle(for: OrtPhonemeBridgeTests.self)
        return try XCTUnwrap(b.url(forResource: name, withExtension: ext), "\(name).\(ext) is not in the test bundle")
    }

    /// 16-bit PCM WAV data chunk as Int16 samples.
    private func wavSamples(_ url: URL) throws -> [Int16] {
        let bytes = [UInt8](try Data(contentsOf: url))
        var i = 12
        while i + 8 <= bytes.count {
            let id = String(bytes: bytes[i..<i + 4], encoding: .ascii) ?? ""
            let size = Int(bytes[i + 4]) | Int(bytes[i + 5]) << 8 | Int(bytes[i + 6]) << 16 | Int(bytes[i + 7]) << 24
            if id == "data" {
                let end = min(bytes.count, i + 8 + size)
                var out = [Int16]()
                var j = i + 8
                while j + 1 < end {
                    out.append(Int16(bitPattern: UInt16(bytes[j]) | UInt16(bytes[j + 1]) << 8))
                    j += 2
                }
                return out
            }
            i += 8 + size + (size & 1)
        }
        XCTFail("no data chunk in \(url.lastPathComponent)")
        return []
    }

    /// Same input rule as the Android app (PcmAudio.normalize): /32768, zero mean, unit variance.
    private func normalize(_ pcm: [Int16]) -> [Float] {
        var x = pcm.map { Float($0) / 32768 }
        let mean = x.reduce(0, +) / Float(x.count)
        var v = 0.0
        for s in x { v += Double((s - mean) * (s - mean)) }
        let std = Float((v / Double(x.count)).squareRoot() + 1e-7)
        for i in x.indices { x[i] = (x[i] - mean) / std }
        return x
    }

    private func vocab() throws -> [Int: String] {
        let d = try Data(contentsOf: resource("phoneme-vocab", "json"))
        let o = try XCTUnwrap(JSONSerialization.jsonObject(with: d) as? [String: Int])
        var inv = [Int: String]()
        for (k, v) in o { inv[v] = k }
        return inv
    }

    /// Greedy CTC: argmax per frame, collapse repeats, drop the blank (id 124, "[PAD]") and the word space (id 0).
    private func decode(_ logits: Data, frames: Int, classes: Int, vocab: [Int: String]) -> [String] {
        let f: [Float] = logits.withUnsafeBytes { Array($0.bindMemory(to: Float.self)) }
        var out = [String]()
        var prev = -1
        for t in 0..<frames {
            var best = 0
            var bv = -Float.infinity
            for c in 0..<classes where f[t * classes + c] > bv { bv = f[t * classes + c]; best = c }
            if best != prev && best != 124 && best != 0 { out.append(vocab[best] ?? "?\(best)") }
            prev = best
        }
        return out
    }

    private func editDistance(_ a: [String], _ b: [String]) -> Int {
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

    private func reference() throws -> (frames: Int, classes: Int, tokens: [String]) {
        let d = try Data(contentsOf: resource("fixture-ref", "json"))
        let o = try XCTUnwrap(JSONSerialization.jsonObject(with: d) as? [String: [String: Any]])
        let e = try XCTUnwrap(o["fixture-3s"])
        let shape = try XCTUnwrap(e["shape"] as? [Int])
        return (shape[0], shape[1], try XCTUnwrap(e["tokens"] as? [String]))
    }

    private func input() throws -> Data {
        let x = normalize(try wavSamples(try resource("fixture-3s", "wav")))
        return x.withUnsafeBufferPointer { Data(buffer: $0) }
    }

    func testRuntimeVersionIsThePinnedOne() throws {
        XCTAssertEqual(OrtPhonemeBridge.runtimeVersion, "1.32.0")
    }

    func testFixture3sHasTheReferenceShapeAndDecodesWithinOneEdit() throws {
        let model = try modelPath()
        let ref = try reference()
        let bridge = try XCTUnwrap(OrtPhonemeBridge(), "ORT API version mismatch")
        XCTAssertNil(bridge.load(path: model), bridge.lastError)
        defer { bridge.close() }
        let r = try XCTUnwrap(bridge.run(try input()), "run failed: \(bridge.lastError)")
        XCTAssertEqual(r.frames, ref.frames, "frames")
        XCTAssertEqual(r.classes, ref.classes, "classes")
        XCTAssertEqual(r.logits.count, r.frames * r.classes * 4)
        let toks = decode(r.logits, frames: r.frames, classes: r.classes, vocab: try vocab())
        let d = editDistance(toks, ref.tokens)
        print("BIKIDTEST fixture-3s decode=\(toks.joined(separator: " ")) editDistance=\(d) of \(ref.tokens.count)")
        XCTAssertLessThanOrEqual(d, 1, "decode differs from fixture-ref.json by \(d) tokens")
    }

    func testTheSessionIsReleasedAndASecondLoadWorks() throws {
        let model = try modelPath()
        let ref = try reference()
        let bridge = try XCTUnwrap(OrtPhonemeBridge())
        for round in 1...2 {
            XCTAssertNil(bridge.load(path: model), "load \(round): \(bridge.lastError)")
            XCTAssertTrue(bridge.isLoaded)
            let r = try XCTUnwrap(bridge.run(try input()), "run \(round): \(bridge.lastError)")
            XCTAssertEqual(r.frames, ref.frames, "round \(round)")
            bridge.close()
            XCTAssertFalse(bridge.isLoaded, "closed after round \(round)")
            XCTAssertNil(bridge.run(try input()), "a closed bridge must not run")
        }
        bridge.close() // twice is fine
    }

    func testAMissingModelIsAnErrorTextAndLeavesNothingLoaded() throws {
        let bridge = try XCTUnwrap(OrtPhonemeBridge())
        let err = bridge.load(path: "/no/such/model.onnx")
        XCTAssertNotNil(err)
        XCTAssertFalse(bridge.isLoaded)
    }

    func testAvailableMemoryIsReadable() {
        // os_proc_available_memory() answers 0 on the simulator (no memory limit to measure against); a device gives bytes.
        // The Kotlin engine reads 0 as "unknown", never as a refusal (ModelPronEngineTest).
        XCTAssertGreaterThanOrEqual(OrtPhonemeBridge.availableMemory(), 0)
    }
}
#endif

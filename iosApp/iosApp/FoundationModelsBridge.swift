import Foundation
import BikidUi
#if canImport(FoundationModels)
import FoundationModels
#endif

/// The Kotlin `IosTutorBridge` over Apple Foundation Models (plan v3.23.0, Design "Bridge shape" and "Tutor via
/// Foundation Models"). Swift owns the `@Generable` structs and returns one flat JSON object of string fields per
/// structured kind; Kotlin owns the prompts and everything the learner reads. The framework is weak-linked, so every
/// use sits behind `#available(iOS 26.0, *)` and the app still starts on iOS 17-25 (where the bridge reports
/// `deviceNotEligible`). Calls may come from any thread; `done` and `onPartial` may be called on any thread.
final class FoundationModelsBridge: NSObject, IosTutorBridge {
    private let engine: AnyObject?

    override init() {
        #if canImport(FoundationModels)
        if #available(iOS 26.0, *) { engine = FMEngine() } else { engine = nil }
        #else
        engine = nil
        #endif
        super.init()
    }

    func availability() -> String {
        #if canImport(FoundationModels)
        if #available(iOS 26.0, *) { return FMEngine.availability() }
        #endif
        return "deviceNotEligible"
    }

    func respond(kind: String, instructions: String, prompt: String, done: @escaping (String?, String?) -> Void) {
        #if canImport(FoundationModels)
        if #available(iOS 26.0, *), let e = engine as? FMEngine {
            e.respond(kind, instructions, prompt, done)
            return
        }
        #endif
        done(nil, "unsupported")
    }

    func respondStream(kind: String, instructions: String, prompt: String, onPartial: @escaping (String) -> Void, done: @escaping (String?, String?) -> Void) {
        #if canImport(FoundationModels)
        if #available(iOS 26.0, *), let e = engine as? FMEngine {
            e.respondStream(kind, instructions, prompt, onPartial, done)
            return
        }
        #endif
        done(nil, "unsupported")
    }

    // Kotlin/Native exports the last parameter of this selector as `instructions_` (measured in the CI build).
    func prewarm(kind: String, instructions_ instructions: String) {
        #if canImport(FoundationModels)
        if #available(iOS 26.0, *), let e = engine as? FMEngine { e.prewarm(kind, instructions) }
        #endif
    }
}

#if canImport(FoundationModels)
@available(iOS 26.0, *)
enum FMTypes {
    @Generable
    struct ChatTurn {
        @Guide(description: "One short natural English reply of 1-2 simple sentences, under 25 words, that reacts only to the learner's last message and ends with exactly one easy question. Ask only one question, never two. Never repeat or echo the learner's sentence. English only, A2 level.")
        var reply: String
    }

    @Generable
    struct Correction {
        @Guide(description: "The learner's own sentence or answer with every mistake fixed (tense, agreement, articles including an extra the, prepositions, word order, missing words): the same words and meaning, changed only where wrong. Never the question, never a new sentence. Copy it unchanged only if it has no mistake. English only, one sentence.")
        var better: String
    }

    @Generable
    struct EmailMeta {
        @Guide(description: "One short line in Vietnamese (with full diacritics): is the email polite and clear?")
        var tone: String
        @Guide(description: "In Vietnamese (with full diacritics): which important information the reader still needs is missing from the email, or exactly: Kh\u{00F4}ng thi\u{1EBF}u")
        var missing: String
    }
}

@available(iOS 26.0, *)
final class FMEngine {
    private struct BridgeError: Error { let what: String }

    private let lock = NSLock()
    private var warm: (kind: String, instructions: String, session: LanguageModelSession)?

    // MARK: availability

    static func availability() -> String {
        let model = SystemLanguageModel.default
        if case .unavailable(let reason) = model.availability, case .deviceNotEligible = reason { return "deviceNotEligible" }
        // The language check does not depend on the device language: the tutor needs English and Vietnamese.
        if !(model.supportsLocale(Locale(identifier: "en_US")) && model.supportsLocale(Locale(identifier: "vi_VN"))) { return "unsupportedLanguage" }
        switch model.availability {
        case .available:
            return "available"
        case .unavailable(let reason):
            switch reason {
            case .deviceNotEligible: return "deviceNotEligible"
            case .appleIntelligenceNotEnabled: return "appleIntelligenceNotEnabled"
            case .modelNotReady: return "modelNotReady"
            @unknown default: return "other:" + String(describing: reason)
            }
        @unknown default:
            return "other:unknown"
        }
    }

    // MARK: sessions

    func prewarm(_ kind: String, _ instructions: String) {
        let s = LanguageModelSession(instructions: instructions)
        s.prewarm()
        lock.lock(); warm = (kind, instructions, s); lock.unlock()
    }

    /// The warm session when it was prepared for this kind and these instructions (used once), else a fresh one.
    private func session(_ kind: String, _ instructions: String) -> LanguageModelSession {
        lock.lock(); defer { lock.unlock() }
        if let w = warm, w.kind == kind, w.instructions == instructions {
            warm = nil
            return w.session
        }
        return LanguageModelSession(instructions: instructions)
    }

    private func options(_ kind: String) -> GenerationOptions {
        switch kind {
        // The calls that must give the same answer for the same input (the corrections and the email rewrite) decode greedily:
        // the iPad run of build 71 corrected one sentence in 1 of 3 runs with the default sampling.
        case "email_rewrite": return GenerationOptions(sampling: .greedy, maximumResponseTokens: 800)
        case "persona_fix", "feedback": return GenerationOptions(sampling: .greedy, maximumResponseTokens: 500)
        case "persona_talk": return GenerationOptions(maximumResponseTokens: 300)
        default: return GenerationOptions(maximumResponseTokens: 500)
        }
    }

    // MARK: calls

    func respond(_ kind: String, _ instructions: String, _ prompt: String, _ done: @escaping (String?, String?) -> Void) {
        let s = session(kind, instructions)
        let o = options(kind)
        Task {
            do {
                let text = try await Self.run(kind, s, prompt, o)
                done(text, nil)
            } catch {
                done(nil, Self.code(error))
            }
        }
    }

    func respondStream(_ kind: String, _ instructions: String, _ prompt: String, _ onPartial: @escaping (String) -> Void, _ done: @escaping (String?, String?) -> Void) {
        let s = session(kind, instructions)
        let o = options(kind)
        Task {
            do {
                var last = ""
                var seen = ""
                func emit(_ text: String) {
                    last = text
                    if text != seen { seen = text; onPartial(text) }
                }
                switch kind {
                case "chat":
                    for try await snap in s.streamResponse(to: prompt, generating: FMTypes.ChatTurn.self, options: o) {
                        emit(Self.json(["reply": snap.content.reply]))
                    }
                case "feedback", "persona_fix":
                    for try await snap in s.streamResponse(to: prompt, generating: FMTypes.Correction.self, options: o) {
                        emit(Self.json(["better": snap.content.better]))
                    }
                case "email_meta":
                    for try await snap in s.streamResponse(to: prompt, generating: FMTypes.EmailMeta.self, options: o) {
                        emit(Self.json(["tone": snap.content.tone, "missing": snap.content.missing]))
                    }
                case "persona_talk", "email_rewrite":
                    for try await snap in s.streamResponse(to: prompt, options: o) { emit(snap.content) }
                default:
                    throw BridgeError(what: "kind")
                }
                done(last, nil)
            } catch {
                done(nil, Self.code(error))
            }
        }
    }

    private static func run(_ kind: String, _ s: LanguageModelSession, _ prompt: String, _ o: GenerationOptions) async throws -> String {
        switch kind {
        case "chat":
            let c = try await s.respond(to: prompt, generating: FMTypes.ChatTurn.self, options: o).content
            return json(["reply": c.reply])
        case "feedback", "persona_fix":
            let c = try await s.respond(to: prompt, generating: FMTypes.Correction.self, options: o).content
            return json(["better": c.better])
        case "email_meta":
            let c = try await s.respond(to: prompt, generating: FMTypes.EmailMeta.self, options: o).content
            return json(["tone": c.tone, "missing": c.missing])
        case "persona_talk", "email_rewrite":
            return try await s.respond(to: prompt, options: o).content
        default:
            throw BridgeError(what: "kind")
        }
    }

    // MARK: helpers

    /// One flat JSON object of string fields; a field the model has not produced yet is left out (a partial snapshot).
    /// The parameter is typed with optional values so the streaming and the final call share it.
    private static func json(_ fields: [String: String?]) -> String {
        var d = [String: String]()
        for (k, v) in fields { if let v = v { d[k] = v } }
        guard let data = try? JSONSerialization.data(withJSONObject: d, options: [.sortedKeys, .withoutEscapingSlashes]),
              let s = String(data: data, encoding: .utf8) else { return "{}" }
        return s
    }

    /// The error code the Kotlin side maps: context, guardrail, unsupported, refusal or other:<type name>.
    private static func code(_ error: Error) -> String {
        if let e = error as? LanguageModelSession.GenerationError {
            switch e {
            case .exceededContextWindowSize: return "context"
            case .guardrailViolation: return "guardrail"
            case .unsupportedLanguageOrLocale: return "unsupported"
            default: break
            }
        }
        if String(describing: error).lowercased().contains("refusal") { return "refusal" }
        return "other:" + String(describing: type(of: error))
    }
}
#endif

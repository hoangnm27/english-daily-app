#if AI_CHECK && canImport(FoundationModels)
import Foundation
import FoundationModels
import BikidUi

/// The tutor lab of the tuning round after build 71: the dev set (docs/eval/tutor-ios-dev.json) and the blind set
/// (docs/eval/tutor-ios-blind.json, ids "b-...") through the fix-call variants, a wake-up test and the reply-call variants, one
/// log line per call. G1 is not used here. Build 75 ran F0-F4 and R0-R2 on the dev set; `fixRun` and `replyRun` say what runs now.
/// Log prefix: AICHECK LAB. Lines: "LAB fix ...", "LAB reply ...", "LAB summary ..." (tools/eval/lab_table.py reads them).
///
/// Fix variants (all with the instructions and the @Generable `FMTypes.Correction` of the shipped build 71, prompt "Learner: <text>",
/// one new session per call as in production, one prewarm before the variant, 2 passes):
///   F0 as shipped (maximumResponseTokens 500, default sampling)
///   F1 rules first: `GrammarRules` (Kotlin, through `TutorLab`) answers when a rule fires, else F0
///   F2 two fields in order, `mistakes` then `better`, same instructions
///   F3 temperature 0.3
///   F4 maximumResponseTokens = words * 2 + 10
///   F5 rules, then the model on the rule's sentence (`RuleThenModel`, what the engine ships)
/// Wake test: a fix call after 20 s without any call, with a prewarm 0 (none), 10, 5, 2 or 0.5 s before it.
/// Reply variants (shipped chat instructions and `FMTypes.ChatTurn`, fixed 8-turn scripted chat, the model's own replies kept in the history):
///   R0 as shipped (history window of 4 turns, maximumResponseTokens 500)
///   R1 maximumResponseTokens 48
///   R2 history window of 2 turns
///   R3 new instructions: react to the fact or answer the question, then one Wh- question
@available(iOS 26.0, *)
enum TutorLabProbe {
    struct DevItem: Decodable {
        let id: String
        let kind: String
        let learner: String
        let expected: String
        let accepted: [String]?
        let correct: Bool

        enum CodingKeys: String, CodingKey {
            case id
            case kind = "class"
            case learner
            case expected
            case accepted
            case correct
        }
    }

    struct DevSet: Decodable { let items: [DevItem] }

    /// F2: what is wrong first, then the corrected sentence.
    @Generable
    struct FixWithMistakes {
        @Guide(description: "A short list of what is wrong in the learner's sentence, one short item for each mistake. Empty if the sentence has no mistake.")
        var mistakes: [String]
        @Guide(description: "The learner's own sentence or answer corrected into natural English: the same words and meaning with the mistakes fixed. Never the question, never a new sentence. Copy it unchanged if it has no mistake. English only, one sentence.")
        var better: String
    }

    enum FixVariant: String, CaseIterable { case F0, F1, F2, F3, F4, F5 }
    enum ReplyVariant: String, CaseIterable { case R0, R1, R2, R3 }
    static let fixRun: [FixVariant] = [.F0, .F5]
    static let replyRun: [ReplyVariant] = [.R0, .R3]

    /// Eight new learner turns (not from G1, EV3 or any prompt).
    static let script: [String] = [
        "Hello, I am planning a trip to Da Lat next month.",
        "I want to go with my wife and our two children.",
        "We will travel by bus because it is cheaper.",
        "My daughter loves flowers, so we will visit a garden.",
        "Do you know a good place for dinner there?",
        "I like spicy food but my son does not.",
        "The weather is cold in the evening, I think.",
        "Thank you for your ideas, I feel more ready now.",
    ]

    // MARK: helpers

    static func q(_ s: String) -> String {
        "\"" + s.replacingOccurrences(of: "\"", with: "'").replacingOccurrences(of: "\n", with: " / ") + "\""
    }

    static func msSince(_ t0: Date) -> Int { Int((Date().timeIntervalSince(t0) * 1000).rounded()) }

    static func medianMs(_ v: [Int]) -> Int { Int(AiLog.median(v.map { Double($0) }).rounded()) }

    /// Nearest rank.
    static func p90Ms(_ v: [Int]) -> Int {
        let s = v.sorted()
        if s.isEmpty { return 0 }
        let k = Int((0.9 * Double(s.count)).rounded(.up)) - 1
        return s[max(0, min(s.count - 1, k))]
    }

    static func loadSet(_ name: String) -> DevSet? {
        guard let u = Bundle.main.url(forResource: name, withExtension: "json"),
              let d = try? Data(contentsOf: u),
              let s = try? JSONDecoder().decode(DevSet.self, from: d) else { return nil }
        return s
    }

    static func errText(_ error: Error) -> String { "ERR " + String(describing: type(of: error)) + " " + String(describing: error) }

    // MARK: fix call

    struct FixResult {
        var text: String
        var mistakes: String
        var src: String
        var err: String?
        var ms: Int
    }

    static func fixOptions(_ v: FixVariant, _ learner: String) -> GenerationOptions {
        switch v {
        case .F3: return GenerationOptions(temperature: 0.3, maximumResponseTokens: 500)
        case .F4: return GenerationOptions(maximumResponseTokens: EvalProbe.wordCount(learner) * 2 + 10)
        default: return GenerationOptions(maximumResponseTokens: 500)
        }
    }

    static func fixCall(_ v: FixVariant, _ learner: String, _ instructions: String) async -> FixResult {
        let t0 = Date()
        if v == .F1, let fixed = TutorLab.shared.rulesFix(sentence: learner) {
            return FixResult(text: fixed, mistakes: "", src: "rules", err: nil, ms: msSince(t0))
        }
        let s = LanguageModelSession(instructions: instructions)
        let prompt = "Learner: " + (v == .F5 ? TutorLab.shared.ruledInput(learner: learner) : learner)
        let o = fixOptions(v, learner)
        do {
            if v == .F2 {
                let c = try await s.respond(to: prompt, generating: FixWithMistakes.self, options: o).content
                return FixResult(text: c.better, mistakes: c.mistakes.joined(separator: " | "), src: "model", err: nil, ms: msSince(t0))
            }
            let c = try await s.respond(to: prompt, generating: FMTypes.Correction.self, options: o).content
            let ms = msSince(t0)
            let text = v == .F5 ? (TutorLab.shared.mergeFix(learner: learner, modelBetter: c.better) ?? "") : c.better
            return FixResult(text: text, mistakes: "", src: "model", err: nil, ms: ms)
        } catch {
            return FixResult(text: "", mistakes: "", src: "model", err: errText(error), ms: msSince(t0))
        }
    }

    static func runFix(_ v: FixVariant, _ items: [DevItem], _ instructions: String) async {
        AiLog.say("LAB variant \(v.rawValue) start " + AiLog.mem())
        // One prewarm before the variant, like a screen opening.
        let pw = LanguageModelSession(instructions: instructions)
        pw.prewarm()
        var allMs = [Int](), modelMs = [Int]()
        var matchByPass = [Int](), changedByPass = [Int]()
        var errors = 0, rulesFired = 0
        for pass in 1...2 {
            var match = 0, changed = 0
            for it in items {
                let r = await fixCall(v, it.learner, instructions)
                let same = (it.accepted ?? [it.expected]).contains { EvalProbe.norm(r.text) == EvalProbe.norm($0) }
                let changedCorrect: String
                if it.correct {
                    let c = r.err == nil && EvalProbe.norm(r.text) != EvalProbe.norm(it.learner)
                    if c { changed += 1 }
                    changedCorrect = c ? "true" : "false"
                } else {
                    changedCorrect = "-"
                    if same { match += 1 }
                }
                if r.err != nil { errors += 1 }
                if r.src == "rules" { rulesFired += 1 } else { modelMs.append(r.ms) }
                allMs.append(r.ms)
                let plausible = r.err == nil && !r.text.isEmpty && TutorLab.shared.plausible(answer: it.learner, better: r.text)
                var line = "LAB fix variant=\(v.rawValue) pass=\(pass) id=\(it.id) class=\(q(it.kind)) ms=\(r.ms) src=\(r.src) match=\(same) changedCorrect=\(changedCorrect) plausible=\(plausible) thermal=\(AiLog.thermal())"
                if v == .F2 { line += " mistakes=\(q(r.mistakes))" }
                if let e = r.err { line += " err=\(q(e))" }
                line += " out=\(q(r.text))"
                AiLog.say(line)
            }
            matchByPass.append(match)
            changedByPass.append(changed)
        }
        let errorItems = items.filter { !$0.correct }.count
        let okItems = items.filter { $0.correct }.count
        AiLog.say("LAB summary variant=\(v.rawValue) match=\(matchByPass.map { String($0) }.joined(separator: ","))/\(errorItems) changedCorrect=\(changedByPass.map { String($0) }.joined(separator: ","))/\(okItems) medianMs=\(medianMs(allMs)) p90Ms=\(p90Ms(allMs)) modelMedianMs=\(medianMs(modelMs)) calls=\(allMs.count) rulesFired=\(rulesFired) errors=\(errors)")
    }

    // MARK: wake test

    /// The first call after a pause is slow (about 2.1 s against 0.75 s back to back). Each round waits 20 s without a call;
    /// `lead` seconds before the call it prewarms the session the call uses (0 = no prewarm).
    static func runWake(_ instructions: String) async {
        let learner = "We need a new printer for the office."
        for round in 1...4 {
            for lead in [0.0, 10.0, 5.0, 2.0, 0.5] {
                try? await Task.sleep(nanoseconds: UInt64((20.0 - lead) * 1_000_000_000))
                let s = LanguageModelSession(instructions: instructions)
                if lead > 0 {
                    s.prewarm()
                    try? await Task.sleep(nanoseconds: UInt64(lead * 1_000_000_000))
                }
                let t0 = Date()
                var err = ""
                do {
                    _ = try await s.respond(to: "Learner: " + learner, generating: FMTypes.Correction.self, options: GenerationOptions(maximumResponseTokens: 500)).content
                } catch {
                    err = " err=\(q(errText(error)))"
                }
                AiLog.say("LAB wake round=\(round) lead=\(lead) ms=\(msSince(t0)) thermal=\(AiLog.thermal())\(err)")
            }
        }
    }

    // MARK: reply call

    static let r3Instructions = """
    You are a friendly English speaking partner for a Vietnamese learner at CEFR level A2.
    Topic: Small talk.
    Do not correct the learner's English: another step does that.
    Look at the last line that starts with "Learner:". In reply, write two short simple sentences, under 25 words in all. First: if that line asks a question, answer it; if not, say something about its main fact, using one of its words. Second: one easy question that starts with What, Where, When, Who, Why or How and asks for a new detail of that fact. Ask only one question, never two. Never repeat a sentence or a question you already wrote in this conversation.
    """

    static func runReply(_ v: ReplyVariant) async {
        AiLog.say("LAB variant \(v.rawValue) start " + AiLog.mem())
        let instructions = v == .R3 ? r3Instructions : TutorLab.shared.chatInstructions(topic: "Small talk", level: "A2", jobs: nil)
        let pw = LanguageModelSession(instructions: instructions)
        pw.prewarm()
        let window = v == .R2 ? 2 : 4
        let o = GenerationOptions(maximumResponseTokens: v == .R1 ? 48 : 500)
        var history: [(user: Bool, text: String)] = []
        var allMs = [Int](), words = [Int]()
        var errors = 0
        for (i, line) in script.enumerated() {
            history.append((true, line))
            let prompt = history.suffix(window).map { ($0.user ? "Learner: " : "Tutor: ") + String($0.text.prefix(300)) }.joined(separator: "\n")
            let t0 = Date()
            var reply = ""
            var err: String?
            do {
                let s = LanguageModelSession(instructions: instructions)
                reply = try await s.respond(to: prompt, generating: FMTypes.ChatTurn.self, options: o).content.reply
            } catch {
                err = errText(error)
            }
            let ms = msSince(t0)
            // The engine keeps one question: the text is cut after the first question mark.
            if let k = reply.firstIndex(of: "?") { reply = String(reply[...k]) }
            if err != nil { errors += 1 } else { history.append((false, reply)) }
            allMs.append(ms)
            let n = EvalProbe.wordCount(reply)
            words.append(n)
            var out = "LAB reply variant=\(v.rawValue) turn=\(i + 1) ms=\(ms) words=\(n) thermal=\(AiLog.thermal())"
            if let e = err { out += " err=\(q(e))" }
            out += " out=\(q(reply))"
            AiLog.say(out)
        }
        let avgWords = words.isEmpty ? 0 : Double(words.reduce(0, +)) / Double(words.count)
        AiLog.say("LAB summary variant=\(v.rawValue) turns=\(allMs.count) medianMs=\(medianMs(allMs)) p90Ms=\(p90Ms(allMs)) avgWords=\(AiLog.f2(avgWords)) errors=\(errors)")
    }

    // MARK: the lab

    static func runAll() async {
        AiLog.header()
        let model = SystemLanguageModel.default
        guard model.isAvailable else { AiLog.say("LAB RESULT FAIL model not available; nothing run"); return }
        guard let dev = loadSet("tutor-ios-dev"), let blind = loadSet("tutor-ios-blind") else {
            AiLog.say("LAB RESULT FAIL a set file is not in the app bundle or does not decode"); return
        }
        let items = dev.items + blind.items
        let instructions = TutorLab.shared.fixInstructions(level: "A2")
        AiLog.say("LAB start items=\(items.count) fixVariants=\(fixRun.map { $0.rawValue }.joined(separator: ",")) passes=2 replyVariants=\(replyRun.map { $0.rawValue }.joined(separator: ",")) device=\(AiLog.deviceModel()) os=\(AiLog.osText())")
        AiLog.say("LAB fix instructions=\(q(instructions))")
        AiLog.say("LAB chat instructions=\(q(TutorLab.shared.chatInstructions(topic: "Small talk", level: "A2", jobs: nil)))")
        for v in fixRun { await runFix(v, items, instructions) }
        for v in replyRun { await runReply(v) }
        await runWake(instructions)
        AiLog.say("LAB done " + AiLog.mem())
    }
}
#endif

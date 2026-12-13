#if AI_CHECK && canImport(FoundationModels)
import Foundation
import FoundationModels

/// P0-SPIKE-a, second round: the same three tutor prompts as FmProbe, but through guided generation
/// (@Generable structs, respond(to:generating:) and streamResponse(to:generating:)) so the answer shape is
/// enforced by the framework instead of by "Better:" labels in free text. Log prefix: AICHECK FMS.
@available(iOS 26.0, *)
enum FmStructProbe {
    @Generable
    struct ChatTurn {
        @Guide(description: "The learner's last message corrected into natural English with the same meaning. Copy the message unchanged if it has no mistake. English only, one sentence.")
        var better: String
        @Guide(description: "One short natural English reply of 1-2 simple sentences, under 25 words, that reacts to what the learner said and ends with one easy question. English only, A2 level.")
        var reply: String
    }

    @Generable
    struct Feedback {
        @Guide(description: "A corrected, natural English version of the learner's answer. English only.")
        var better: String
        @Guide(description: "One short explanation in Vietnamese (with full diacritics) that names the exact wrong word or phrase in the learner's answer and says what it should be. Never say the answer is fine if the learner's answer differs from the corrected version.")
        var why: String
        @Guide(description: "One more natural way to say it, with a short note in Vietnamese (with full diacritics).")
        var tip: String
    }

    @Generable
    struct EmailFeedback {
        @Guide(description: "The learner's whole email rewritten as a full improved English email, keeping the same meaning. English only, plain text without markdown.")
        var better: String
        @Guide(description: "One short line in Vietnamese (with full diacritics): is the email polite and clear?")
        var tone: String
        @Guide(description: "In Vietnamese (with full diacritics): which important information the reader still needs is missing from the email, or exactly: Kh\u{00F4}ng thi\u{1EBF}u")
        var missing: String
        @Guide(description: "One useful English phrase for this kind of email, with a short note in Vietnamese (with full diacritics).")
        var tip: String
    }

    static let chatSystem: String = """
    You are a friendly English speaking partner for a Vietnamese learner at CEFR level \(FmProbe.level).
    Topic: Daily life.
    Check the learner's last message for mistakes: verb tense (yesterday -> past tense), he/she + -s, plurals, articles (a/an/the), word order, missing words.
    Fill every field of the answer. In better, write the corrected sentence; if there is no mistake at all, repeat the learner's sentence exactly.
    In reply, write 1-2 short simple sentences (under 25 words) that react to what they said and end with one easy question.
    Example: learner says "She work in a bank." -> better "She works in a bank." and reply "Cool! Does she like her job?"
    """

    static let feedbackSystem: String = """
    You are an English teacher for a Vietnamese learner (CEFR \(FmProbe.level)). Be brief and kind.
    Fill every field of the answer: better is a corrected, natural version of the learner's answer; why is one short reason written in Vietnamese that names the exact wrong word and the fix; tip is one more natural way to say it.
    Example of a good why: the learner wrote "he go", so name the wrong word "go" and say it must be "goes" after he/she/it.
    """

    static let emailSystem: String = """
    You are an English teacher for a Vietnamese office worker (CEFR \(FmProbe.level)). Be brief and kind.
    The learner wrote a work email. Fill every field of the answer: better is the whole email improved in English; tone says in one short Vietnamese line whether it is polite and clear; missing says in Vietnamese which important information the reader needs that is missing, or that nothing is missing; tip is one useful phrase for this email.
    """

    struct Probe { let name: String; let system: String; let user: String }

    static let probes: [Probe] = [
        Probe(name: "1-chat", system: chatSystem, user: "Learner: Yesterday I go to the market with my mother."),
        Probe(name: "2-feedback", system: feedbackSystem,
              user: "Question: Do you agree with the plan?\nLearner answered: I am agree with the plan because it save time.\nA model answer: I agree with the plan because it saves time."),
        Probe(name: "3-email", system: emailSystem,
              user: "Situation: Report a bug on the payment page to your manager\nLearner's email:\n" + FmProbe.email60),
    ]

    // MARK: field access

    /// Named fields of one finished or partial answer; a nil value is a field the model has not produced yet.
    typealias Fields = [(String, String?)]

    static func fields(_ c: ChatTurn) -> Fields { [("better", c.better), ("reply", c.reply)] }
    static func fields(_ c: Feedback) -> Fields { [("better", c.better), ("why", c.why), ("tip", c.tip)] }
    static func fields(_ c: EmailFeedback) -> Fields { [("better", c.better), ("tone", c.tone), ("missing", c.missing), ("tip", c.tip)] }
    static func fields(_ c: ChatTurn.PartiallyGenerated) -> Fields { [("better", c.better), ("reply", c.reply)] }
    static func fields(_ c: Feedback.PartiallyGenerated) -> Fields { [("better", c.better), ("why", c.why), ("tip", c.tip)] }
    static func fields(_ c: EmailFeedback.PartiallyGenerated) -> Fields { [("better", c.better), ("tone", c.tone), ("missing", c.missing), ("tip", c.tip)] }

    static func value(_ f: Fields, _ name: String) -> String { f.first { $0.0 == name }?.1 ?? "" }
    static func allFilled(_ f: Fields) -> Bool { !f.isEmpty && f.allSatisfy { !($0.1 ?? "").trimmingCharacters(in: .whitespacesAndNewlines).isEmpty } }
    static func flat(_ f: Fields) -> String { f.map { "\($0.0)=\"\($0.1 ?? "nil")\"" }.joined(separator: " | ").replacingOccurrences(of: "\n", with: " / ") }

    /// A Vietnamese letter: tone-bearing Latin-1 and Latin Extended-A letters, a/e/o/u variants, d-bar, and the whole Latin Extended Additional block.
    private static let viRegex = try! NSRegularExpression(pattern: "[\\u00C0-\\u00C3\\u00C8-\\u00CA\\u00CC\\u00CD\\u00D2-\\u00D5\\u00D9\\u00DA\\u00DD\\u00E0-\\u00E3\\u00E8-\\u00EA\\u00EC\\u00ED\\u00F2-\\u00F5\\u00F9\\u00FA\\u00FD\\u0102\\u0103\\u0110\\u0111\\u0128\\u0129\\u0168\\u0169\\u01A0\\u01A1\\u01AF\\u01B0\\u1EA0-\\u1EF9]")

    static func vietnamese(_ s: String) -> Bool {
        let n = s.precomposedStringWithCanonicalMapping
        return viRegex.firstMatch(in: n, range: NSRange(n.startIndex..., in: n)) != nil
    }

    private static let whyRegex = try! NSRegularExpression(pattern: "\\b(agree|saves|am)\\b", options: .caseInsensitive)

    static func whyNamesError(_ s: String) -> Bool {
        whyRegex.firstMatch(in: s, range: NSRange(s.startIndex..., in: s)) != nil
    }

    // MARK: runs

    struct Run { var fields: Fields; var first: Double?; var total: Double; var err: String? }

    static func respondRun<T: Generable>(_ p: Probe, _ type: T.Type, fields: (T) -> Fields) async -> Run {
        let session = LanguageModelSession(instructions: p.system)
        let t0 = Date()
        do {
            let r = try await session.respond(to: p.user, generating: type, options: GenerationOptions(maximumResponseTokens: 600))
            let total = Date().timeIntervalSince(t0)
            return Run(fields: fields(r.content), first: nil, total: total, err: nil)
        } catch {
            return Run(fields: [], first: nil, total: Date().timeIntervalSince(t0), err: "\(Swift.type(of: error)) \(String(describing: error))")
        }
    }

    static func streamRun<T: Generable>(_ p: Probe, _ type: T.Type, partial: (T.PartiallyGenerated) -> Fields) async -> Run {
        let session = LanguageModelSession(instructions: p.system)
        let t0 = Date()
        var first: Double?
        var last: Fields = []
        do {
            let stream = session.streamResponse(to: p.user, generating: type, options: GenerationOptions(maximumResponseTokens: 600))
            for try await snap in stream {
                let f = partial(snap.content)
                if first == nil && f.contains(where: { !($0.1 ?? "").isEmpty }) { first = Date().timeIntervalSince(t0) }
                last = f
            }
            return Run(fields: last, first: first, total: Date().timeIntervalSince(t0), err: nil)
        } catch {
            return Run(fields: last, first: first, total: Date().timeIntervalSince(t0), err: "\(Swift.type(of: error)) \(String(describing: error))")
        }
    }

    static func respond(_ p: Probe) async -> Run {
        switch p.name {
        case "1-chat": return await respondRun(p, ChatTurn.self) { fields($0) }
        case "2-feedback": return await respondRun(p, Feedback.self) { fields($0) }
        default: return await respondRun(p, EmailFeedback.self) { fields($0) }
        }
    }

    static func stream(_ p: Probe) async -> Run {
        switch p.name {
        case "1-chat": return await streamRun(p, ChatTurn.self) { fields($0) }
        case "2-feedback": return await streamRun(p, Feedback.self) { fields($0) }
        default: return await streamRun(p, EmailFeedback.self) { fields($0) }
        }
    }

    // MARK: the probe

    static func runAll() async {
        AiLog.header()
        AiLog.say("FMS start (structured: @Generable, respond(to:generating:), streamResponse(to:generating:))")
        let model = SystemLanguageModel.default
        guard model.isAvailable else {
            AiLog.say("FMS RESULT F1s FAIL model not available: \(model.availability)")
            return
        }
        let idleAvail = AiLog.availMB()
        let warnBefore = AiLog.memoryWarnings
        AiLog.say("FMS idle " + AiLog.mem())

        var errors = 0, nonEmpty = 0, chatWent = 0, whyVi = 0, tipFbVi = 0, toneVi = 0, missingVi = 0, tipEmVi = 0, whyHit = 0
        var streamNonEmpty = 0
        var medRespond = [String: Double](), medFirst = [String: Double](), medStreamTotal = [String: Double]()
        var coldTotal = 0.0

        for p in probes {
            var rTotals = [Double](), sFirsts = [Double](), sTotals = [Double]()
            for run in 1...3 {
                let r = await respond(p)
                rTotals.append(r.total)
                if p.name == "1-chat" && run == 1 { coldTotal = r.total }
                AiLog.say("FMS \(p.name) respond run\(run) total=\(AiLog.f2(r.total))s err=\(r.err ?? "none")")
                AiLog.say("FMS \(p.name) respond run\(run) fields: \(flat(r.fields))")
                AiLog.say("FMS \(p.name) respond run\(run) " + AiLog.mem())
                if r.err != nil { errors += 1; continue }
                let filled = allFilled(r.fields)
                if filled { nonEmpty += 1 }
                switch p.name {
                case "1-chat":
                    let w = value(r.fields, "better").lowercased().contains("went")
                    if w { chatWent += 1 }
                    AiLog.say("FMS 1-chat run\(run) filled=\(filled) betterHasWent=\(w)")
                case "2-feedback":
                    let why = value(r.fields, "why"), tip = value(r.fields, "tip")
                    let v1 = vietnamese(why), v2 = vietnamese(tip), hit = whyNamesError(why)
                    if v1 { whyVi += 1 }
                    if v2 { tipFbVi += 1 }
                    if hit { whyHit += 1 }
                    AiLog.say("FMS 2-feedback run\(run) filled=\(filled) whyVi=\(v1) tipVi=\(v2) whyNamesError=\(hit)")
                default:
                    let tone = value(r.fields, "tone"), missing = value(r.fields, "missing"), tip = value(r.fields, "tip")
                    let v1 = vietnamese(tone), v2 = vietnamese(missing), v3 = vietnamese(tip)
                    if v1 { toneVi += 1 }
                    if v2 { missingVi += 1 }
                    if v3 { tipEmVi += 1 }
                    AiLog.say("FMS 3-email run\(run) filled=\(filled) toneVi=\(v1) missingVi=\(v2) tipVi=\(v3)")
                }
            }
            for run in 1...3 {
                let s = await stream(p)
                if let f = s.first { sFirsts.append(f) }
                sTotals.append(s.total)
                AiLog.say("FMS \(p.name) stream run\(run) firstPartial=\(s.first.map { AiLog.f2($0) } ?? "-")s total=\(AiLog.f2(s.total))s err=\(s.err ?? "none")")
                AiLog.say("FMS \(p.name) stream run\(run) fields: \(flat(s.fields))")
                if s.err == nil && allFilled(s.fields) { streamNonEmpty += 1 }
                if s.err != nil { errors += 1 }
            }
            medRespond[p.name] = AiLog.median(rTotals)
            medFirst[p.name] = AiLog.median(sFirsts)
            medStreamTotal[p.name] = AiLog.median(sTotals)
            AiLog.say("FMS \(p.name) median respond total=\(AiLog.f2(medRespond[p.name] ?? 0))s; stream firstPartial=\(AiLog.f2(medFirst[p.name] ?? 0))s total=\(AiLog.f2(medStreamTotal[p.name] ?? 0))s")
        }

        let endAvail = AiLog.availMB()
        let warns = AiLog.memoryWarnings - warnBefore
        let thermal = AiLog.thermal()
        func pf(_ ok: Bool) -> String { ok ? "PASS" : "FAIL" }
        AiLog.say("FMS RESULT F2s errors: \(pf(errors == 0)) errors=\(errors) (respond and stream runs)")
        let f3 = (medRespond["1-chat"] ?? 99) < 6 && (medRespond["2-feedback"] ?? 99) < 6 && (medRespond["3-email"] ?? 99) < 10 && coldTotal < 10
        AiLog.say("FMS RESULT F3s speed: \(pf(f3)) respond total chat=\(AiLog.f2(medRespond["1-chat"] ?? 0)) feedback=\(AiLog.f2(medRespond["2-feedback"] ?? 0)) email=\(AiLog.f2(medRespond["3-email"] ?? 0)) cold chat=\(AiLog.f2(coldTotal)); stream first partial chat=\(AiLog.f2(medFirst["1-chat"] ?? 0)) feedback=\(AiLog.f2(medFirst["2-feedback"] ?? 0)) email=\(AiLog.f2(medFirst["3-email"] ?? 0))")
        AiLog.say("FMS RESULT F4s fields non-empty: \(pf(nonEmpty == 9)) respond \(nonEmpty)/9 (stream \(streamNonEmpty)/9)")
        AiLog.say("FMS RESULT F4s chat better contains went: \(pf(chatWent == 3)) \(chatWent)/3")
        AiLog.say("FMS RESULT F4s vietnamese: \(pf(whyVi == 3 && tipFbVi == 3 && toneVi == 3 && missingVi == 3 && tipEmVi == 3)) feedback why \(whyVi)/3 tip \(tipFbVi)/3, email tone \(toneVi)/3 missing \(missingVi)/3 tip \(tipEmVi)/3")
        AiLog.say("FMS RESULT F4s why names the error (agree|saves|am): \(pf(whyHit == 3)) \(whyHit)/3")
        let f6 = endAvail >= 800 && idleAvail - endAvail <= 300 && warns == 0 && (thermal == "nominal" || thermal == "fair")
        AiLog.say("FMS RESULT F6s memory/heat: \(pf(f6)) avail idle=\(idleAvail)MB end=\(endAvail)MB warnings=\(warns) thermal=\(thermal)")
        AiLog.say("FMS done " + AiLog.mem())
    }
}
#endif

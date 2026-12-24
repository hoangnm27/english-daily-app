#if AI_CHECK && canImport(FoundationModels)
import Foundation
import FoundationModels

/// P0-SPIKE-a: Apple Foundation Models on this device. Three prompts copied from the Android tutor
/// (app/.../ai/Tutor.kt: chat :177-205, feedback, emailFeedback), three runs each, timed through streamResponse.
@available(iOS 26.0, *)
enum FmProbe {
    struct Probe { let name: String; let system: String; let user: String }
    struct RunResult { var first: Double?; var total: Double; var text: String; var err: String? }

    static let level = "A2"

    static let chatSystem: String = """
    You are a friendly English speaking partner for a Vietnamese learner at CEFR level \(level).
    Topic: Daily life.
    First check the learner's last message for mistakes: verb tense (yesterday -> past tense), he/she + -s,
    plurals, articles (a/an/the), word order, missing words. If there is any mistake, rewrite it correctly.
    Always answer in exactly two lines:
    Better: <the corrected sentence, or OK only if there is no mistake at all>
    Reply: <1-2 short simple sentences (under 25 words) that react to what they said and end with one easy question>

    Example 1
    Learner: Yesterday I go to the market with my mother.
    Better: Yesterday I went to the market with my mother.
    Reply: That sounds nice! What did you buy there?

    Example 2
    Learner: She work in a bank.
    Better: She works in a bank.
    Reply: Cool! Does she like her job?

    Example 3
    Learner: I like coffee very much.
    Better: OK
    Reply: Me too! How many cups do you drink a day?
    """

    static let feedbackSystem: String = """
    You are an English teacher for a Vietnamese learner (CEFR \(level)). Be brief and kind.
    Reply in at most 3 short lines:
    1) Better: a corrected, natural version of the learner's answer.
    2) Why: one short reason, in Vietnamese.
    3) Tip: one more natural way to say it.
    """

    static let emailSystem: String = """
    You are an English teacher for a Vietnamese office worker (CEFR \(level)). Be brief and kind.
    The learner wrote a work email. Reply in at most 5 short lines:
    1) Better: rewrite up to 2 sentences that have mistakes, or OK.
    2) Tone: is it polite and clear? One short line in Vietnamese.
    3) Missing: important information the reader needs that is missing, in Vietnamese, or none.
    4) Tip: one useful phrase for this email.
    """

    static let email60 = "Hi Mr Brown, I am write to inform you that the payment page have a bug. When user click the pay button, nothing happen and the page is freezing. We find this problem yesterday in testing. I think the developer need to fix it before release on Friday. Please tell me when you are free to discuss this. Thank you very much, Linh"

    static let probes: [Probe] = [
        Probe(name: "1-chat", system: chatSystem, user: "Learner: Yesterday I go to the market with my mother."),
        Probe(name: "2-feedback", system: feedbackSystem,
              user: "Question: Do you agree with the plan?\nLearner answered: I am agree with the plan because it save time.\nA model answer: I agree with the plan because it saves time."),
        Probe(name: "3-email", system: emailSystem,
              user: "Situation: Report a bug on the payment page to your manager\nLearner's email:\n" + email60),
    ]

    // MARK: parsing

    /// The text after "Label:" on the first line that starts with it (tolerates "1) ", bold marks and case).
    static func line(_ label: String, in text: String) -> String? {
        for raw in text.split(whereSeparator: { $0.isNewline }) {
            var u = String(raw).replacingOccurrences(of: "**", with: "").trimmingCharacters(in: .whitespaces)
            if let r = u.range(of: "^[0-9][).]\\s*", options: .regularExpression) { u.removeSubrange(r) }
            if u.lowercased().hasPrefix(label.lowercased() + ":") {
                return String(u.dropFirst(label.count + 1)).trimmingCharacters(in: .whitespaces)
            }
        }
        return nil
    }

    /// True when the text has a Vietnamese diacritic (a combining mark after decomposition, or d-bar).
    static func hasVietnamese(_ s: String?) -> Bool {
        guard let s else { return false }
        return s.decomposedStringWithCanonicalMapping.unicodeScalars.contains { ($0.value >= 0x0300 && $0.value <= 0x036F) || $0.value == 0x0111 || $0.value == 0x0110 }
    }

    static func looksLikeRefusal(_ t: String) -> Bool {
        let l = t.lowercased()
        return ["sorry, i can", "i can't assist", "i cannot assist", "i can't help", "i cannot help", "i'm unable to", "i am unable to"].contains { l.contains($0) }
    }

    // MARK: runs

    static func oneRun(_ p: Probe) async -> RunResult {
        let session = LanguageModelSession(instructions: p.system)
        let t0 = Date()
        var first: Double?
        var text = ""
        var err: String?
        do {
            let stream = session.streamResponse(to: p.user, options: GenerationOptions(maximumResponseTokens: 300))
            for try await snap in stream {
                if first == nil && !snap.content.isEmpty { first = Date().timeIntervalSince(t0) }
                text = snap.content
            }
        } catch {
            err = "\(type(of: error)) \(String(describing: error))"
        }
        return RunResult(first: first, total: Date().timeIntervalSince(t0), text: text, err: err)
    }

    static func waitForReady(_ model: SystemLanguageModel) async -> Bool {
        for i in 1...12 {
            try? await Task.sleep(nanoseconds: 5_000_000_000)
            if model.isAvailable { AiLog.say("FM became available after \(i * 5)s"); return true }
        }
        AiLog.say("FM still not available after 60s")
        return false
    }

    static func runAll() async {
        AiLog.header()
        AiLog.say("FM start (build has FoundationModels, running on iOS 26+)")
        let model = SystemLanguageModel.default
        AiLog.say("FM isAvailable=\(model.isAvailable)")
        var available = false
        var reasonText = ""
        switch model.availability {
        case .available:
            available = true
            AiLog.say("FM availability=available")
        case .unavailable(let reason):
            reasonText = String(describing: reason)
            AiLog.say("FM availability=unavailable reason=\(reasonText)")
        @unknown default:
            AiLog.say("FM availability=unknown case")
        }
        if !available && reasonText.contains("modelNotReady") { available = await waitForReady(model) }
        for id in ["en_US", "vi_VN"] {
            AiLog.say("FM supportsLocale \(id)=\(model.supportsLocale(Locale(identifier: id)))")
        }
        AiLog.say("FM supportedLanguages=" + model.supportedLanguages.map { $0.minimalIdentifier }.sorted().joined(separator: ","))
        #if compiler(>=6.3)
        if #available(iOS 26.4, *) {
            do {
                let n = try await model.contextSize
                AiLog.say("FM contextSize=\(n)")
            } catch {
                AiLog.say("FM contextSize error \(error)")
            }
        }
        #else
        AiLog.say("FM contextSize not read (compiler < 6.3, SDK too old); tokens estimated by characters")
        #endif
        guard available else {
            AiLog.say("FM RESULT F1 FAIL not available (\(reasonText)); prompts not run")
            return
        }

        let idleAvail = AiLog.availMB()
        let warnBefore = AiLog.memoryWarnings
        AiLog.say("FM idle " + AiLog.mem())
        var guardrail = 0, unsupported = 0, refusals = 0, otherErrors = 0
        var medFirst: [String: Double] = [:], medTotal: [String: Double] = [:]
        var coldTotal = 0.0
        var chatBetterOK = 0, chatWentOK = 0, chatReplyOK = 0, feedbackVi = 0, toneVi = 0, missingVi = 0
        var emailTokensEst = 0.0

        for p in probes {
            var firsts: [Double] = [], totals: [Double] = []
            for run in 1...3 {
                let r = await oneRun(p)
                if let f = r.first { firsts.append(f) }
                totals.append(r.total)
                if p.name == "1-chat" && run == 1 { coldTotal = r.total }
                let flat = r.text.replacingOccurrences(of: "\n", with: " | ")
                AiLog.say("FM \(p.name) run\(run) first=\(r.first.map { AiLog.f2($0) } ?? "-")s total=\(AiLog.f2(r.total))s chars=\(r.text.count) err=\(r.err ?? "none")")
                AiLog.say("FM \(p.name) run\(run) text: \(flat)")
                AiLog.say("FM \(p.name) run\(run) " + AiLog.mem())
                if let e = r.err {
                    let l = e.lowercased()
                    if l.contains("guardrail") { guardrail += 1 } else if l.contains("unsupportedlanguage") || l.contains("unsupported language") { unsupported += 1 } else { otherErrors += 1 }
                    continue
                }
                if looksLikeRefusal(r.text) { refusals += 1 }
                switch p.name {
                case "1-chat":
                    let b = line("Better", in: r.text), rp = line("Reply", in: r.text)
                    if b != nil { chatBetterOK += 1 }
                    if rp != nil { chatReplyOK += 1 }
                    if b?.lowercased().contains("went") == true { chatWentOK += 1 }
                    AiLog.say("FM 1-chat run\(run) parse Better=\(b ?? "nil") Reply=\(rp ?? "nil")")
                case "2-feedback":
                    let w = line("Why", in: r.text)
                    if hasVietnamese(w) { feedbackVi += 1 }
                    AiLog.say("FM 2-feedback run\(run) parse Better=\(line("Better", in: r.text) ?? "nil") Why=\(w ?? "nil") whyVi=\(hasVietnamese(w))")
                default:
                    let t = line("Tone", in: r.text), m = line("Missing", in: r.text)
                    if hasVietnamese(t) { toneVi += 1 }
                    if hasVietnamese(m) { missingVi += 1 }
                    AiLog.say("FM 3-email run\(run) parse Tone=\(t ?? "nil") toneVi=\(hasVietnamese(t)) Missing=\(m ?? "nil") missingVi=\(hasVietnamese(m))")
                    emailTokensEst = max(emailTokensEst, Double(p.system.count + p.user.count) / 3.5 + Double(r.text.count))
                }
            }
            medFirst[p.name] = AiLog.median(firsts)
            medTotal[p.name] = AiLog.median(totals)
            AiLog.say("FM \(p.name) median first=\(AiLog.f2(medFirst[p.name] ?? 0))s total=\(AiLog.f2(medTotal[p.name] ?? 0))s")
        }

        let endAvail = AiLog.availMB()
        let warns = AiLog.memoryWarnings - warnBefore
        let thermal = AiLog.thermal()
        func pf(_ ok: Bool) -> String { ok ? "PASS" : "FAIL" }
        AiLog.say("FM RESULT F1 availability: available (locale flags above)")
        AiLog.say("FM RESULT F2 errors: \(pf(guardrail + unsupported + refusals + otherErrors == 0)) guardrail=\(guardrail) unsupportedLanguage=\(unsupported) refusalText=\(refusals) otherErrors=\(otherErrors)")
        let f3 = (medFirst["1-chat"] ?? 99) < 2 && (medTotal["1-chat"] ?? 99) < 6 && (medFirst["2-feedback"] ?? 99) < 2 && (medTotal["2-feedback"] ?? 99) < 6 && (medTotal["3-email"] ?? 99) < 10 && coldTotal < 10
        AiLog.say("FM RESULT F3 speed: \(pf(f3)) chat first/total=\(AiLog.f2(medFirst["1-chat"] ?? 0))/\(AiLog.f2(medTotal["1-chat"] ?? 0)) feedback=\(AiLog.f2(medFirst["2-feedback"] ?? 0))/\(AiLog.f2(medTotal["2-feedback"] ?? 0)) email total=\(AiLog.f2(medTotal["3-email"] ?? 0)) cold chat total=\(AiLog.f2(coldTotal))")
        let f4 = chatBetterOK == 3 && chatReplyOK == 3 && chatWentOK == 3 && feedbackVi == 3 && toneVi + missingVi >= 5
        AiLog.say("FM RESULT F4 format: \(pf(f4)) Better lines \(chatBetterOK)/3 Reply lines \(chatReplyOK)/3 went \(chatWentOK)/3 Why vietnamese \(feedbackVi)/3 Tone+Missing vietnamese \(toneVi + missingVi)/6 (need >= 5)")
        AiLog.say("FM RESULT F5 window: \(pf(emailTokensEst <= 3000)) emailFeedback estimate \(Int(emailTokensEst)) tokens by characters (limit 3000)")
        let f6 = endAvail >= 800 && idleAvail - endAvail <= 300 && warns == 0 && (thermal == "nominal" || thermal == "fair")
        AiLog.say("FM RESULT F6 memory/heat: \(pf(f6)) avail idle=\(idleAvail)MB end=\(endAvail)MB warnings=\(warns) thermal=\(thermal)")
        AiLog.say("FM done " + AiLog.mem())
    }
}
#endif

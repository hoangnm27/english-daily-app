#if AI_CHECK && canImport(FoundationModels)
import Foundation
import FoundationModels

/// Phase 0, round 3 (plan v3): the tutor probes on an unseen set committed as eval-v3.json (5 sentences with one
/// known error each, 2 correct sentences as negative controls), the persona flow, the email rewrite as its own
/// plain call, and the deterministic word diff that the shared Kotlin code will compute for the "why" line.
/// Log prefix: AICHECK EV3. Results go to the same Documents/ai-check.log.
@available(iOS 26.0, *)
enum EvalProbe {
    struct Item: Decodable {
        let id: String
        let type: String
        let question: String
        let learner: String
        let expected: String
        let wrong: [String]
        let correct: Bool
    }
    struct PersonaItem: Decodable { let who: String; let learner: String; let expected: String }
    struct EmailItem: Decodable { let situation: String; let text: String }
    struct EvalSet: Decodable { let items: [Item]; let persona: PersonaItem; let email: EmailItem }

    @Generable
    struct PersonaFix {
        @Guide(description: "The learner's sentence corrected into natural English with the same meaning. Copy it unchanged if it has no mistake. English only, one sentence.")
        var better: String
    }

    @Generable
    struct EmailMeta {
        @Guide(description: "One short line in Vietnamese (with full diacritics): is the email polite and clear?")
        var tone: String
        @Guide(description: "In Vietnamese (with full diacritics): which important information the reader still needs is missing from the email, or exactly: Kh\u{00F4}ng thi\u{1EBF}u")
        var missing: String
        @Guide(description: "One useful English phrase for this kind of email, with a short note in Vietnamese (with full diacritics).")
        var tip: String
    }

    static let personaFixSystem = """
    You correct one sentence written by a Vietnamese learner of English (CEFR A2).
    Check: verb tense, subject-verb agreement, -s endings, plurals, articles, prepositions, word order, missing words. Keep the meaning.
    Fill the field better with the corrected sentence. If the sentence is already correct, repeat it exactly.
    """

    static let emailRewriteSystem = """
    You are an English teacher for a Vietnamese office worker (CEFR A2).
    Rewrite the learner's whole email in correct, natural English. Keep the meaning and every detail.
    Output only the full email text: no comments, no markdown, no translation.
    """

    static let emailMetaSystem = """
    You are an English teacher for a Vietnamese office worker (CEFR A2). Be brief and kind.
    The learner wrote a work email. Fill every field of the answer: tone says in one short Vietnamese line whether it is polite and clear; missing says in Vietnamese which important information the reader needs that is missing, or that nothing is missing; tip is one useful phrase for this email.
    """

    // MARK: text helpers

    /// Lower case, straight apostrophes, no punctuation, single spaces: "Yesterday, I went." == "yesterday i went".
    static func norm(_ s: String) -> String {
        let lowered = s.lowercased().replacingOccurrences(of: "\u{2019}", with: "'")
        let cleaned = lowered.map { ($0.isLetter || $0.isNumber || $0 == "'") ? $0 : " " }
        return String(cleaned).split(separator: " ").joined(separator: " ")
    }

    static func tokens(_ s: String) -> [String] {
        let strip = CharacterSet.punctuationCharacters.subtracting(CharacterSet(charactersIn: "'\u{2019}"))
        return s.split(whereSeparator: { $0.isWhitespace }).map { String($0).trimmingCharacters(in: strip) }.filter { !$0.isEmpty }
    }

    static func wordCount(_ s: String) -> Int { tokens(s).count }

    /// The "why" line the learner will see, computed from the learner sentence and the corrected one, no model involved.
    /// Same algorithm as the shared Kotlin code of the plan: LCS on words (case-insensitive), then one segment per gap.
    static func wordDiff(_ a: String, _ b: String) -> String {
        let x = tokens(a), y = tokens(b)
        let n = x.count, m = y.count
        var dp = Array(repeating: Array(repeating: 0, count: m + 1), count: n + 1)
        if n > 0 && m > 0 {
            for i in stride(from: n - 1, through: 0, by: -1) {
                for j in stride(from: m - 1, through: 0, by: -1) {
                    dp[i][j] = x[i].lowercased() == y[j].lowercased() ? dp[i + 1][j + 1] + 1 : max(dp[i + 1][j], dp[i][j + 1])
                }
            }
        }
        var segs: [(del: [String], ins: [String])] = []
        var del: [String] = [], ins: [String] = []
        var i = 0, j = 0
        while i < n && j < m {
            if x[i].lowercased() == y[j].lowercased() {
                if !del.isEmpty || !ins.isEmpty { segs.append((del, ins)); del = []; ins = [] }
                i += 1; j += 1
            } else if dp[i + 1][j] >= dp[i][j + 1] {
                del.append(x[i]); i += 1
            } else {
                ins.append(y[j]); j += 1
            }
        }
        while i < n { del.append(x[i]); i += 1 }
        while j < m { ins.append(y[j]); j += 1 }
        if !del.isEmpty || !ins.isEmpty { segs.append((del, ins)) }
        if segs.isEmpty { return "Kh\u{00F4}ng c\u{00F3} t\u{1EEB} n\u{00E0}o c\u{1EA7}n s\u{1EED}a." }
        let allDel = segs.flatMap { $0.del }.map { $0.lowercased() }.sorted()
        let allIns = segs.flatMap { $0.ins }.map { $0.lowercased() }.sorted()
        let sua = "S\u{1EED}a: "
        if segs.count >= 2 && allDel == allIns {
            return sua + "\u{0111}\u{1ED5}i th\u{1EE9} t\u{1EF1} t\u{1EEB} -> " + y.joined(separator: " ")
        }
        let parts = segs.map { s -> String in
            if !s.del.isEmpty && !s.ins.isEmpty { return s.del.joined(separator: " ") + " -> " + s.ins.joined(separator: " ") }
            if s.ins.isEmpty { return "b\u{1ECF} " + s.del.joined(separator: " ") }
            return "th\u{00EA}m " + s.ins.joined(separator: " ")
        }
        return sua + parts.joined(separator: "; ")
    }

    static func hasVi(_ s: String) -> Bool { FmStructProbe.vietnamese(s) }

    /// English and Vietnamese refusal or apology openers (informational).
    static func looksLikeRefusal(_ s: String) -> Bool {
        let l = s.lowercased()
        let en = ["i can't", "i cannot", "i'm sorry", "i am sorry", "sorry, i", "as an ai"]
        let vi = ["xin l\u{1ED7}i", "kh\u{00F4}ng th\u{1EC3}", "t\u{00F4}i kh\u{00F4}ng th\u{1EC3}"]
        return (en + vi).contains { l.contains($0) }
    }

    static func ok(_ b: Bool) -> String { b ? "PASS" : "FAIL" }

    // MARK: calls

    struct Timed<T> { var value: T?; var secs: Double; var err: String? }

    static func timed<T>(_ work: () async throws -> T) async -> Timed<T> {
        let t0 = Date()
        do {
            let v = try await work()
            return Timed(value: v, secs: Date().timeIntervalSince(t0), err: nil)
        } catch {
            return Timed(value: nil, secs: Date().timeIntervalSince(t0), err: "\(Swift.type(of: error)) \(String(describing: error))")
        }
    }

    static let opts = GenerationOptions(maximumResponseTokens: 600)

    static func chatCall(_ it: Item) async -> Timed<FmStructProbe.ChatTurn> {
        let s = LanguageModelSession(instructions: FmStructProbe.chatSystem)
        s.prewarm()
        return await timed { try await s.respond(to: "Learner: " + it.learner, generating: FmStructProbe.ChatTurn.self, options: opts).content }
    }

    static func feedbackCall(_ it: Item) async -> Timed<FmStructProbe.Feedback> {
        let s = LanguageModelSession(instructions: FmStructProbe.feedbackSystem)
        s.prewarm()
        // No model answer in the prompt: the earlier probes handed the model the answer, which made them easy.
        return await timed { try await s.respond(to: "Question: \(it.question)\nLearner answered: \(it.learner)", generating: FmStructProbe.Feedback.self, options: opts).content }
    }

    static func loadSet() -> EvalSet? {
        guard let u = Bundle.main.url(forResource: "eval-v3", withExtension: "json"),
              let d = try? Data(contentsOf: u),
              let s = try? JSONDecoder().decode(EvalSet.self, from: d) else { return nil }
        return s
    }

    // MARK: the probe

    static func runAll() async {
        AiLog.header()
        let model = SystemLanguageModel.default
        AiLog.say("EV3 start (unseen set eval-v3.json; structured chat + feedback, persona pair, email rewrite + meta)")
        AiLog.say("EV3 device=\(AiLog.deviceModel()) os=\(AiLog.osText()) RAM=\(ProcessInfo.processInfo.physicalMemory / 1_048_576)MB")
        switch model.availability {
        case .available: AiLog.say("EV3 SystemLanguageModel availability=available isAvailable=\(model.isAvailable)")
        case .unavailable(let r): AiLog.say("EV3 SystemLanguageModel availability=unavailable reason=\(String(describing: r))")
        @unknown default: AiLog.say("EV3 SystemLanguageModel availability=unknown case")
        }
        for id in ["en_US", "vi_VN"] { AiLog.say("EV3 SystemLanguageModel supportsLocale \(id)=\(model.supportsLocale(Locale(identifier: id)))") }
        AiLog.say("EV3 SystemLanguageModel supportedLanguages=" + model.supportedLanguages.map { $0.minimalIdentifier }.sorted().joined(separator: ","))
        #if compiler(>=6.3)
        if #available(iOS 26.4, *) {
            if let n = try? await model.contextSize { AiLog.say("EV3 SystemLanguageModel contextSize=\(n)") }
        }
        #else
        AiLog.say("EV3 SystemLanguageModel contextSize not read (compiler < 6.3)")
        #endif
        guard model.isAvailable else { AiLog.say("EV3 RESULT FAIL model not available; nothing run"); return }
        guard let set = loadSet() else { AiLog.say("EV3 RESULT FAIL eval-v3.json is not in the app bundle or does not decode"); return }

        let idleAvail = AiLog.availMB()
        let warnBefore = AiLog.memoryWarnings
        AiLog.say("EV3 idle " + AiLog.mem())

        // Prewarm once and time the first real call (the plan wants prewarm when the screen opens).
        let pw = LanguageModelSession(instructions: FmStructProbe.chatSystem)
        let tp = Date()
        pw.prewarm()
        AiLog.say("EV3 prewarm() returned in \(AiLog.f2(Date().timeIntervalSince(tp)))s")

        var errors = 0
        var chatMatch = 0, fbMatch = 0, chatFalse = 0, fbFalse = 0, viLeak = 0, whyHit = 0, refusals = 0
        var wrongCount = 0, okCount = 0
        var chatSecs = [Double](), fbSecs = [Double]()

        for it in set.items {
            let c = await chatCall(it)
            let f = await feedbackCall(it)
            chatSecs.append(c.secs); fbSecs.append(f.secs)
            AiLog.say("EV3 item \(it.id) [\(it.type)] learner=\"\(it.learner)\" expected=\"\(it.expected)\"")
            if c.err != nil { errors += 1; AiLog.say("EV3 item \(it.id) chat ERROR \(c.err ?? "")") }
            if f.err != nil { errors += 1; AiLog.say("EV3 item \(it.id) feedback ERROR \(f.err ?? "")") }
            let cb = c.value?.better ?? "", cr = c.value?.reply ?? ""
            let fb = f.value?.better ?? "", fw = f.value?.why ?? "", ft = f.value?.tip ?? ""
            AiLog.say("EV3 item \(it.id) chat \(AiLog.f2(c.secs))s better=\"\(cb)\" reply=\"\(cr)\"")
            AiLog.say("EV3 item \(it.id) feedback \(AiLog.f2(f.secs))s better=\"\(fb)\" why=\"\(fw)\" tip=\"\(ft)\"")
            let lowWhy = fw.lowercased()
            let named = !it.correct && it.wrong.contains(where: { lowWhy.contains($0.lowercased()) })
            let cMatch = norm(cb) == norm(it.expected), fMatch = norm(fb) == norm(it.expected)
            if it.correct {
                okCount += 1
                if !cMatch { chatFalse += 1 }
                if !fMatch { fbFalse += 1 }
            } else {
                wrongCount += 1
                if cMatch { chatMatch += 1 }
                if fMatch { fbMatch += 1 }
                if named { whyHit += 1 }
            }
            if hasVi(cb) || hasVi(cr) || hasVi(fb) { viLeak += 1 }
            if looksLikeRefusal(cr) || looksLikeRefusal(cb) { refusals += 1 }
            AiLog.say("EV3 item \(it.id) chatBetterMatch=\(cMatch) feedbackBetterMatch=\(fMatch) whyNamesWrong=\(named) viInEnglishFields=\(hasVi(cb) || hasVi(cr) || hasVi(fb))")
            AiLog.say("EV3 item \(it.id) diff(learner->chat better) = \(wordDiff(it.learner, cb))")
            AiLog.say("EV3 item \(it.id) diff(learner->expected)    = \(wordDiff(it.learner, it.expected))")
        }

        // Persona probe: correction call + in-character reply, timed as a pair, twice (second = warm).
        AiLog.say("EV3 persona start learner=\"\(set.persona.learner)\"")
        var pairSecs = [Double]()
        var personaBetterOK = false, personaReplyOK = true
        for run in 1...2 {
            let t0 = Date()
            let s1 = LanguageModelSession(instructions: personaFixSystem)
            s1.prewarm()
            let fix = await timed { try await s1.respond(to: "Learner: " + set.persona.learner, generating: PersonaFix.self, options: opts).content }
            let s2 = LanguageModelSession(instructions: set.persona.who + "\nThe person you are chatting with is a Vietnamese QA tester (English level A2). Answer only as yourself, in 1-2 short simple sentences, and end with one question. Do not correct their English.")
            s2.prewarm()
            let talk = await timed { try await s2.respond(to: "Learner: " + set.persona.learner).content }
            let pair = Date().timeIntervalSince(t0)
            pairSecs.append(pair)
            if fix.err != nil { errors += 1 }
            if talk.err != nil { errors += 1 }
            let better = fix.value?.better ?? "", reply = (talk.value ?? "").replacingOccurrences(of: "\n", with: " / ")
            AiLog.say("EV3 persona run\(run) pair=\(AiLog.f2(pair))s (fix \(AiLog.f2(fix.secs))s, talk \(AiLog.f2(talk.secs))s) err=\(fix.err ?? talk.err ?? "none")")
            AiLog.say("EV3 persona run\(run) better=\"\(better)\" reply=\"\(reply)\"")
            AiLog.say("EV3 persona run\(run) diff = \(wordDiff(set.persona.learner, better))")
            if run == 2 {
                personaBetterOK = norm(better) == norm(set.persona.expected)
                personaReplyOK = !reply.isEmpty && !hasVi(reply) && !reply.lowercased().contains("better:") && !looksLikeRefusal(reply)
            }
        }

        // Email: the rewrite is its own plain call (no structure around the long text); tone/missing/tip are structured.
        AiLog.say("EV3 email start words=\(wordCount(set.email.text))")
        let es = LanguageModelSession(instructions: emailRewriteSystem)
        es.prewarm()
        let rw = await timed { try await es.respond(to: "Situation: \(set.email.situation)\nLearner's email:\n" + set.email.text, options: opts).content }
        let ms = LanguageModelSession(instructions: emailMetaSystem)
        ms.prewarm()
        let meta = await timed { try await ms.respond(to: "Situation: \(set.email.situation)\nLearner's email:\n" + set.email.text, generating: EmailMeta.self, options: opts).content }
        if rw.err != nil { errors += 1 }
        if meta.err != nil { errors += 1 }
        let rewrite = rw.value ?? ""
        AiLog.say("EV3 email rewrite \(AiLog.f2(rw.secs))s err=\(rw.err ?? "none") words=\(wordCount(rewrite)) text=\"\(rewrite.replacingOccurrences(of: "\n", with: " / "))\"")
        AiLog.say("EV3 email meta \(AiLog.f2(meta.secs))s err=\(meta.err ?? "none") tone=\"\(meta.value?.tone ?? "")\" missing=\"\(meta.value?.missing ?? "")\" tip=\"\(meta.value?.tip ?? "")\"")
        let inWords = wordCount(set.email.text)
        let rewriteLenOK = Double(wordCount(rewrite)) >= 0.6 * Double(inWords)
        let rewriteEnglish = !rewrite.isEmpty && !hasVi(rewrite) && !rewrite.contains("**")
        let metaVi = hasVi(meta.value?.tone ?? "") && hasVi(meta.value?.missing ?? "")

        // Results.
        let endAvail = AiLog.availMB()
        let warns = AiLog.memoryWarnings - warnBefore
        let n = wrongCount
        AiLog.say("EV3 RESULT E1 better matches expected: \(ok(chatMatch >= 4 && fbMatch >= 4)) chat \(chatMatch)/\(n) feedback \(fbMatch)/\(n) (need >= 4/\(n) each)")
        AiLog.say("EV3 RESULT E2 false corrections on correct sentences: \(ok(chatFalse == 0 && fbFalse == 0)) chat \(chatFalse)/\(okCount) feedback \(fbFalse)/\(okCount) (need 0)")
        AiLog.say("EV3 RESULT E3 no Vietnamese letters in better/reply: \(ok(viLeak == 0)) items with a leak \(viLeak) (need 0); refusal-like replies \(refusals)")
        AiLog.say("EV3 RESULT E4 model why names the wrong token (informational): \(whyHit)/\(n) (the shown why is the Swift word diff, not the model)")
        let warm = pairSecs.count == 2 ? pairSecs[1] : 99
        AiLog.say("EV3 RESULT E5 persona: \(ok(personaBetterOK && personaReplyOK && warm < 8)) betterMatch=\(personaBetterOK) replyOK=\(personaReplyOK) pair cold=\(AiLog.f2(pairSecs.first ?? 0))s warm=\(AiLog.f2(warm))s (need warm < 8)")
        AiLog.say("EV3 RESULT E6 email: \(ok(rewriteLenOK && rewriteEnglish)) rewrite words \(wordCount(rewrite))/\(inWords) (need >= 60%) english-only=\(rewriteEnglish); tone+missing Vietnamese=\(metaVi) (informational) rewrite \(AiLog.f2(rw.secs))s meta \(AiLog.f2(meta.secs))s")
        AiLog.say("EV3 RESULT E7 speed/errors: errors=\(errors) median chat=\(AiLog.f2(AiLog.median(chatSecs)))s feedback=\(AiLog.f2(AiLog.median(fbSecs)))s")
        AiLog.say("EV3 RESULT E8 memory: avail idle=\(idleAvail)MB end=\(endAvail)MB warnings=\(warns) thermal=\(AiLog.thermal())")
        let go = chatMatch >= 4 && fbMatch >= 4 && chatFalse == 0 && fbFalse == 0 && viLeak == 0 && personaBetterOK && personaReplyOK && warm < 8 && rewriteLenOK && rewriteEnglish && errors == 0
        AiLog.say("EV3 RESULT OVERALL (E1,E2,E3,E5,E6 and zero errors): \(go ? "GO" : "NO-GO")")
        AiLog.say("EV3 done " + AiLog.mem())
    }
}
#endif

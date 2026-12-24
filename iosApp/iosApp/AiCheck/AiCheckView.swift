#if AI_CHECK
import SwiftUI
import UniformTypeIdentifiers

/// Hidden measurement screen of the v3.23.0 Phase 0 (opened by the small "AI" chip in the bottom-left corner).
struct AiCheckView: View {
    @Environment(\.dismiss) private var dismiss
    @State private var lines: [String] = []
    @State private var busy = false
    @State private var showPicker = false
    @State private var copied = false

    var body: some View {
        VStack(alignment: .leading, spacing: 8) {
            HStack {
                Text("AI check (Phase 0, v3 eval)").font(.headline)
                Spacer()
                Button("Close") { dismiss() }
            }
            ScrollView(.horizontal, showsIndicators: false) {
            HStack {
                Button("Run tutor eval (v3)") { runTutor(mode: 2) }.buttonStyle(.borderedProminent).disabled(busy)
                Button("Tutor lab") { runTutor(mode: 3) }.buttonStyle(.borderedProminent).disabled(busy)
                Button("Run tutor probes") { runTutor(mode: 0) }.buttonStyle(.borderedProminent).disabled(busy)
                Button("Run tutor probes (structured)") { runTutor(mode: 1) }.buttonStyle(.borderedProminent).disabled(busy)
                #if AI_CHECK_ORT
                Button("Download pron model") { runTask { await OrtProbe.download() } }.buttonStyle(.bordered).disabled(busy)
                Button("Pick model from Files") { showPicker = true }.buttonStyle(.bordered).disabled(busy)
                Button("Run pron probe") { runTask { await OrtProbe.runAll() } }.buttonStyle(.borderedProminent).disabled(busy)
                #else
                Text("ONNX Runtime is not in this build").font(.footnote).foregroundColor(.secondary)
                #endif
            }
            }
            HStack {
                Button(copied ? "Copied" : "Copy log") {
                    UIPasteboard.general.string = lines.joined(separator: "\n")
                    copied = true
                }.buttonStyle(.bordered)
                Button("Clear screen") { lines.removeAll(); copied = false }.buttonStyle(.bordered)
                Text("Also saved to Documents/ai-check.log").font(.footnote).foregroundColor(.secondary)
                if busy { ProgressView() }
            }
            ScrollViewReader { proxy in
                ScrollView {
                    LazyVStack(alignment: .leading, spacing: 2) {
                        ForEach(lines.indices, id: \.self) { i in
                            Text(lines[i]).font(.system(size: 12, design: .monospaced)).frame(maxWidth: .infinity, alignment: .leading).textSelection(.enabled).id(i)
                        }
                    }
                }
                .onChange(of: lines.count) { proxy.scrollTo(lines.count - 1, anchor: .bottom) }
            }
        }
        .padding()
        .onAppear {
            AiLog.sink = { line in lines.append(line) }
            AiLog.start()
            AiLog.header()
        }
        #if AI_CHECK_ORT
        .fileImporter(isPresented: $showPicker, allowedContentTypes: [.data]) { result in
            if case .success(let url) = result { runTask { OrtProbe.importPicked(url) } }
        }
        #endif
    }

    private func runTask(_ work: @escaping () async -> Void) {
        busy = true
        Task {
            await work()
            await MainActor.run { busy = false }
        }
    }

    /// mode 0 = free text probes, 1 = structured probes (round 2), 2 = unseen eval set v3 (round 3), 3 = tutor lab (dev set, fix and reply variants).
    private func runTutor(mode: Int) {
        #if canImport(FoundationModels)
        if #available(iOS 26.0, *) {
            switch mode {
            case 3: runTask { await TutorLabProbe.runAll() }
            case 2: runTask { await EvalProbe.runAll() }
            case 1: runTask { await FmStructProbe.runAll() }
            default: runTask { await FmProbe.runAll() }
            }
        } else {
            AiLog.say("FM not run: this iOS is older than 26 (tutor entry would be hidden, reason deviceNotEligible)")
        }
        #else
        AiLog.say("FM not run: this build has no FoundationModels framework (built with an older Xcode SDK)")
        #endif
    }
}
#endif

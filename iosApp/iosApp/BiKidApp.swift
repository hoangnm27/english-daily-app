import SwiftUI
import BikidUi

struct ComposeView: UIViewControllerRepresentable {
    func makeUIViewController(context: Context) -> UIViewController {
        let bridges = IosBridges()
        bridges.tutor = FoundationModelsBridge()
        #if ORT_LINKED
        // The pronunciation lab: ONNX Runtime and the available-memory reading for its refusal rule.
        bridges.phoneme = PhonemeBridgeAdapter()
        bridges.memory = MemoryProbeAdapter()
        #endif
        #if AI_CHECK
        // Launch argument -BIKID_FAULT net-drop|disk-full|truncate for the model-download device checks (plan M2).
        bridges.fault = FaultArgument.current()
        #endif
        #if AI_CHECK
        // The Kotlin tutor reports "tutor kind=... ms=... err=..." lines here (with avail=<MB> thermal=<state> added, so memory is measured per call); they land in Documents/ai-check.log.
        bridges.log = { line in AiLog.say(AiLog.withMemory(line)) }
        #endif
        return IosRootKt.MainViewController(bridges: bridges)
    }
    func updateUIViewController(_ vc: UIViewController, context: Context) {}
}

@main
struct BiKidApp: App {
    #if AI_CHECK
    @State private var showAiCheck = false
    #else
    init() {
        // Left behind by the test builds: the 357 MB model copy of the AI check screen and its log. The app's own model is elsewhere.
        let docs = FileManager.default.urls(for: .documentDirectory, in: .userDomainMask)[0]
        for name in ["ai-check-pron.onnx", "ai-check.log"] {
            try? FileManager.default.removeItem(at: docs.appendingPathComponent(name))
        }
    }
    #endif

    var body: some Scene {
        WindowGroup {
            ZStack(alignment: .bottomLeading) {
                ComposeView().ignoresSafeArea()
                #if AI_CHECK
                // Phase 0 only: opens the hidden AI check screen. Removed with the AI_CHECK flag at release.
                Button { showAiCheck = true } label: {
                    Text("AI").font(.system(size: 11, weight: .bold)).foregroundColor(.white)
                        .frame(width: 34, height: 20)
                        .background(Color.black.opacity(0.7))
                        .clipShape(RoundedRectangle(cornerRadius: 5))
                }
                .padding(.leading, 6)
                .padding(.bottom, 2)
                .sheet(isPresented: $showAiCheck) { AiCheckView() }
                #endif
            }
            // No ignoresSafeArea here: the Compose view fills the screen on its own, and the AI chip stays inside the
            // safe area (on an iPhone the bottom corner is rounded and the chip would be clipped there).
        }
    }
}

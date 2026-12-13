import SwiftUI
import BikidUi

struct ComposeView: UIViewControllerRepresentable {
    func makeUIViewController(context: Context) -> UIViewController {
        let bridges = IosBridges()
        bridges.tutor = FoundationModelsBridge()
        #if AI_CHECK
        // The Kotlin tutor reports "tutor kind=... ms=... err=..." lines here; they land in Documents/ai-check.log.
        bridges.log = { line in AiLog.say(line) }
        #endif
        return IosRootKt.MainViewController(bridges: bridges)
    }
    func updateUIViewController(_ vc: UIViewController, context: Context) {}
}

@main
struct BiKidApp: App {
    #if AI_CHECK
    @State private var showAiCheck = false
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

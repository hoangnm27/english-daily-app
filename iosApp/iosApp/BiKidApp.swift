import SwiftUI
import BikidUi

struct ComposeView: UIViewControllerRepresentable {
    func makeUIViewController(context: Context) -> UIViewController { IosRootKt.MainViewController() }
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
                        .background(Color.black.opacity(0.4))
                        .clipShape(RoundedRectangle(cornerRadius: 5))
                }
                .padding(.leading, 6)
                .padding(.bottom, 2)
                .sheet(isPresented: $showAiCheck) { AiCheckView() }
                #endif
            }
            .ignoresSafeArea()
        }
    }
}

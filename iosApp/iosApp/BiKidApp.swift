import SwiftUI
import BikidUi

struct ComposeView: UIViewControllerRepresentable {
    func makeUIViewController(context: Context) -> UIViewController { IosRootKt.MainViewController() }
    func updateUIViewController(_ vc: UIViewController, context: Context) {}
}

@main
struct BiKidApp: App {
    var body: some Scene {
        WindowGroup { ComposeView().ignoresSafeArea() }
    }
}

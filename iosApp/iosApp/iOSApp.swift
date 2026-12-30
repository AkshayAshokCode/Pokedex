import Shared
import SwiftUI

@main
struct iOSApp: App {
    var body: some Scene {
        WindowGroup {
            ComposeView().ignoresSafeArea()
                // The home-screen widget opens pokedex://daily.
                .onOpenURL { url in
                    if url.host == "daily" { MainViewControllerKt.openDaily() }
                }
        }
    }
}

/// The whole UI is shared Compose code. See App.kt.
struct ComposeView: UIViewControllerRepresentable {
    func makeUIViewController(context: Context) -> UIViewController {
        MainViewControllerKt.MainViewController()
    }

    func updateUIViewController(_ uiViewController: UIViewController, context: Context) {}
}

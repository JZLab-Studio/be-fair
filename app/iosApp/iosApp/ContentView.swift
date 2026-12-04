import UIKit
import SwiftUI
import ComposeApp

struct ComposeView: UIViewControllerRepresentable {
    func makeUIViewController(context: Context) -> UIViewController {
        let info = Bundle.main.infoDictionary
        guard let apiBaseUrl = info?["API_BASE_URL"] as? String, !apiBaseUrl.isEmpty else {
            fatalError("API_BASE_URL is missing from Info.plist; check Debug/Release.xcconfig")
        }
        let isDebug = (info?["BeFairIsDebug"] as? String) == "YES"
        if !isDebug && (!apiBaseUrl.hasPrefix("https://") || apiBaseUrl.contains("prod.invalid")) {
            fatalError("Release build needs a real HTTPS API_BASE_URL in Release.xcconfig (got \(apiBaseUrl))")
        }
        return MainViewControllerKt.MainViewController(apiBaseUrl: apiBaseUrl, isDebug: isDebug)
    }

    func updateUIViewController(_ uiViewController: UIViewController, context: Context) {}
}

struct ContentView: View {
    var body: some View {
        ComposeView()
            .ignoresSafeArea()
    }
}

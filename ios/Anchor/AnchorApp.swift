import SwiftUI
import AnchorCore

@main
struct AnchorApp: App {
    @StateObject private var model = AnchorModel()

    var body: some Scene {
        WindowGroup {
            RootView()
                .environmentObject(model)
        }
    }
}

enum PhoneLocale {
    static var language: String { Locale.current.language.languageCode?.identifier ?? "" }
    static var script: String { Locale.current.language.script?.identifier ?? "" }
    static var region: String { Locale.current.region?.identifier ?? "" }
}

struct RootView: View {
    @EnvironmentObject private var model: AnchorModel
    @Environment(\.colorScheme) private var colorScheme
    @Environment(\.scenePhase) private var scenePhase

    var body: some View {
        Group {
            if model.persisted.onboardingComplete {
                HomeView()
            } else {
                OnboardingView()
            }
        }
        .environment(\.anchorPalette, AnchorPalette.forScheme(colorScheme))
        .tint(AnchorPalette.forScheme(colorScheme).pine)
        .onChange(of: scenePhase, perform: { phase in
            if phase == .active {
                model.refreshExtensionState()
            }
        })
    }
}

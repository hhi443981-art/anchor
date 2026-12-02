import SwiftUI
import UIKit
import AnchorCore

struct HomeView: View {
    @EnvironmentObject private var model: AnchorModel
    @Environment(\.anchorPalette) private var palette
    @State private var path = NavigationPath()

    private var copy: AnchorCopy { model.copy(language: PhoneLocale.language, script: PhoneLocale.script, region: PhoneLocale.region) }

    var body: some View {
        NavigationStack(path: $path) {
            PaperScreen {
                ScrollView {
                    VStack(alignment: .leading, spacing: 20) {
                        HStack {
                            Text(copy.appName)
                                .font(.system(.title, design: .serif))
                                .foregroundStyle(palette.ink)
                            Spacer()
                            QuietButton(title: copy.settings) { path.append(HomeRoute.settings) }
                        }
                        Text(copy.dayOf(model.dayNumberNow(), model.persisted.goalName))
                            .font(.system(.largeTitle, design: .serif))
                            .foregroundStyle(palette.ink)
                            .fixedSize(horizontal: false, vertical: true)
                        protectionCard
                        if model.persisted.protectionEnabled {
                            blockerNotes
                        }
                        sitesCard
                        SecondaryButton(title: copy.practiceThePause) { path.append(HomeRoute.pause) }
                    }
                    .padding(24)
                }
            }
            .navigationDestination(for: HomeRoute.self) { route in
                switch route {
                case .settings:
                    SettingsView()
                case .sites:
                    SitesView()
                case .pause:
                    PauseView()
                }
            }
            .navigationBarHidden(true)
        }
        .onAppear { model.refreshExtensionState() }
        .overlay {
            if model.showEndJourney {
                ConfirmCard(
                    title: copy.endJourneyTitle,
                    body: copy.endJourneyBody(model.persisted.goalName),
                    leading: copy.endJourneyKeep,
                    trailing: copy.endJourneyConfirm,
                    leadingAction: model.cancelEndJourney,
                    trailingAction: model.confirmEndJourney
                )
            }
        }
    }

    private var protectionCard: some View {
        Card {
            HStack(alignment: .center, spacing: 12) {
                VStack(alignment: .leading, spacing: 4) {
                    Text(copy.protection)
                        .font(.title3.weight(.medium))
                        .foregroundStyle(palette.ink)
                    MutedText(text: model.persisted.protectionEnabled ? copy.protectionOnBody : copy.protectionOffBody)
                }
                Toggle(copy.protection, isOn: Binding(
                    get: { model.persisted.protectionEnabled },
                    set: { want in
                        if want {
                            model.turnProtectionOn()
                        } else {
                            model.showEndJourney = true
                        }
                    }
                ))
                .labelsHidden()
                .tint(palette.pine)
            }
        }
    }

    @ViewBuilder
    private var blockerNotes: some View {
        if model.extensionStateKnown && !model.extensionEnabled {
            NoteCard(title: copy.blockerTitle, body: copy.blockerOffBanner, actionTitle: copy.openSettings, action: openSettings)
        } else if !model.extensionEnabled {
            NoteCard(title: copy.blockerTitle, body: copy.blockerBody, actionTitle: copy.openSettings, action: openSettings)
        }
        if !model.rulesShared {
            NoteCard(title: copy.blockerTitle, body: copy.appGroupMissing)
        }
    }

    private func openSettings() {
        guard let url = URL(string: UIApplication.openSettingsURLString) else { return }
        UIApplication.shared.open(url)
    }

    private var sitesCard: some View {
        Card {
            Text(model.persisted.sites.isEmpty ? copy.noSitesYet : copy.siteCount(model.persisted.sites.count))
                .font(.title3.weight(.medium))
                .foregroundStyle(palette.ink)
            MutedText(text: model.persisted.sites.isEmpty ? copy.addSitesPrompt : model.persisted.sites.prefix(3).joined(separator: ", "))
            QuietButton(title: copy.editSites) { path.append(HomeRoute.sites) }
        }
    }
}

enum HomeRoute: Hashable {
    case settings
    case sites
    case pause
}

struct NoteCard: View {
    let title: String
    let body: String
    var actionTitle: String? = nil
    var action: (() -> Void)? = nil
    @Environment(\.anchorPalette) private var palette

    var body: some View {
        VStack(alignment: .leading, spacing: 6) {
            Text(title)
                .font(.headline)
                .foregroundStyle(palette.pine)
            Text(body)
                .font(.body)
                .foregroundStyle(palette.ink)
                .fixedSize(horizontal: false, vertical: true)
            if let actionTitle, let action {
                QuietButton(title: actionTitle, action: action)
            }
        }
        .padding(16)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(palette.tint)
        .clipShape(RoundedRectangle(cornerRadius: 16, style: .continuous))
    }
}

struct ConfirmCard: View {
    let title: String
    let body: String
    let leading: String
    let trailing: String
    let leadingAction: () -> Void
    let trailingAction: () -> Void
    @Environment(\.anchorPalette) private var palette

    var body: some View {
        ZStack {
            palette.ink.opacity(0.35).ignoresSafeArea()
            VStack(alignment: .leading, spacing: 16) {
                Text(title)
                    .font(.system(.title2, design: .serif))
                    .foregroundStyle(palette.ink)
                    .fixedSize(horizontal: false, vertical: true)
                Text(body)
                    .font(.body)
                    .foregroundStyle(palette.ink)
                    .fixedSize(horizontal: false, vertical: true)
                EqualChoices(
                    leading: leading,
                    trailing: trailing,
                    leadingAction: leadingAction,
                    trailingAction: trailingAction
                )
            }
            .padding(20)
            .background(palette.surface)
            .clipShape(RoundedRectangle(cornerRadius: 22, style: .continuous))
            .padding(24)
        }
        .accessibilityAddTraits(.isModal)
    }
}

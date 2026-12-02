import SwiftUI
import AnchorCore

struct SitesView: View {
    @EnvironmentObject private var model: AnchorModel
    @Environment(\.anchorPalette) private var palette
    @Environment(\.dismiss) private var dismiss
    @State private var draft = ""
    @State private var editing: String?
    @State private var message = ""
    @State private var pendingRemoval: String?

    private var copy: AnchorCopy { model.copy(language: PhoneLocale.language, script: PhoneLocale.script, region: PhoneLocale.region) }

    var body: some View {
        PaperScreen {
            ScrollView {
                VStack(alignment: .leading, spacing: 16) {
                    HStack {
                        QuietButton(title: copy.back) { dismiss() }
                        Spacer()
                    }
                    Text(copy.sites)
                        .font(.system(.largeTitle, design: .serif))
                        .foregroundStyle(palette.ink)
                    MutedText(text: copy.sitesIntro)
                    if model.persisted.sites.isEmpty {
                        MutedText(text: copy.noSitesYetAdd)
                    }
                    ForEach(model.persisted.sites, id: \.self) { host in
                        HStack {
                            Text(host)
                                .font(.body)
                                .foregroundStyle(palette.ink)
                            Spacer()
                            QuietButton(title: copy.edit) {
                                editing = host
                                draft = host
                                message = ""
                            }
                            QuietButton(title: copy.remove) {
                                pendingRemoval = host
                            }
                        }
                        .padding(.vertical, 4)
                    }
                    AnchorField(
                        title: editing == nil ? copy.addASite : copy.editSite,
                        text: $draft,
                        prompt: copy.domainExample
                    )
                    MutedText(text: copy.domainHint)
                    if !message.isEmpty {
                        Text(message)
                            .font(.body)
                            .foregroundStyle(palette.pine)
                            .fixedSize(horizontal: false, vertical: true)
                    }
                    PrimaryButton(title: copy.save, enabled: !draft.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty) {
                        save()
                    }
                }
                .padding(24)
            }
        }
        .navigationBarHidden(true)
        .overlay {
            if let host = pendingRemoval {
                ConfirmCard(
                    title: copy.removeQuestion(host),
                    body: copy.stopWatching,
                    leading: copy.back,
                    trailing: copy.remove,
                    leadingAction: { pendingRemoval = nil },
                    trailingAction: {
                        model.deleteSite(host)
                        if editing == host {
                            editing = nil
                            draft = ""
                        }
                        pendingRemoval = nil
                    }
                )
            }
        }
    }

    private func save() {
        let result = editing == nil
            ? model.insertSite(draft)
            : model.updateSite(previous: editing ?? "", raw: draft)
        switch result {
        case .saved:
            draft = ""
            editing = nil
            message = ""
        case .duplicate:
            message = copy.duplicateSite
        case let .invalid(reason):
            message = copy.hostReject(reason)
        }
    }
}

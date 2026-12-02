import SwiftUI
import AnchorCore

struct SettingsView: View {
    @EnvironmentObject private var model: AnchorModel
    @Environment(\.anchorPalette) private var palette
    @Environment(\.dismiss) private var dismiss
    @State private var goal = ""

    private var copy: AnchorCopy { model.copy(language: PhoneLocale.language, script: PhoneLocale.script, region: PhoneLocale.region) }
    private var language: AppLanguage {
        model.resolvedLanguage(language: PhoneLocale.language, script: PhoneLocale.script, region: PhoneLocale.region)
    }

    var body: some View {
        PaperScreen {
            ScrollView {
                VStack(alignment: .leading, spacing: 22) {
                    HStack {
                        QuietButton(title: copy.back) { dismiss() }
                        Spacer()
                    }
                    Text(copy.settings)
                        .font(.system(.largeTitle, design: .serif))
                        .foregroundStyle(palette.ink)

                    section(copy.languageTitle, copy.languageBody) {
                        HStack(spacing: 12) {
                            languageButton(.english, title: copy.englishName)
                            languageButton(.traditionalChinese, title: copy.traditionalChineseName)
                        }
                    }

                    section(copy.goal, copy.goalRenameNote(model.persisted.goalName)) {
                        AnchorField(title: copy.goal, text: $goal, prompt: copy.goalPlaceholder)
                        PrimaryButton(title: copy.saveName, enabled: trimmedGoal(goal) != nil) {
                            model.renameGoal(goal)
                        }
                    }

                    section(copy.puzzle, copy.puzzleBody) {
                        Toggle(copy.puzzle, isOn: Binding(
                            get: { model.persisted.puzzleEnabled },
                            set: { model.setPuzzle($0) }
                        ))
                        .font(.body.weight(.medium))
                        .foregroundStyle(palette.ink)
                        .tint(palette.pine)
                    }

                    section(copy.dayCount, copy.dayCountBody) {
                        SecondaryButton(title: copy.startDay1FromToday) {
                            model.showResetDay = true
                        }
                    }

                    section(copy.limitsTitle, copy.limitsBody) {
                        EmptyView()
                    }

                    section(copy.privacyTitle, copy.privacyBody) {
                        EmptyView()
                    }

                    Text(copy.settingsDisclaimer)
                        .font(.footnote)
                        .foregroundStyle(palette.muted)
                        .fixedSize(horizontal: false, vertical: true)
                }
                .padding(24)
            }
        }
        .navigationBarHidden(true)
        .onAppear { goal = model.persisted.goalName }
        .overlay {
            if model.showResetDay {
                ConfirmCard(
                    title: copy.startDay1Question,
                    body: copy.resetBody(model.persisted.goalName),
                    leading: copy.keepMyDays,
                    trailing: copy.startDay1,
                    leadingAction: { model.showResetDay = false },
                    trailingAction: model.confirmResetDay
                )
            }
        }
    }

    private func section<Content: View>(_ title: String, _ body: String, @ViewBuilder content: () -> Content) -> some View {
        VStack(alignment: .leading, spacing: 10) {
            Text(title)
                .font(.title3.weight(.medium))
                .foregroundStyle(palette.ink)
            Text(body)
                .font(.body)
                .foregroundStyle(palette.muted)
                .fixedSize(horizontal: false, vertical: true)
            content()
        }
    }

    private func languageButton(_ choice: AppLanguage, title: String) -> some View {
        let selected = language == choice
        return Button {
            model.setLanguage(choice)
        } label: {
            Text(title)
                .font(.body.weight(.medium))
                .foregroundStyle(selected ? palette.onPine : palette.ink)
                .frame(maxWidth: .infinity)
                .frame(minHeight: 48)
                .background(selected ? palette.pine : palette.surface)
                .clipShape(RoundedRectangle(cornerRadius: 14, style: .continuous))
        }
        .buttonStyle(.plain)
    }
}

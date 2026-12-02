import SwiftUI
import AnchorCore

struct OnboardingView: View {
    @EnvironmentObject private var model: AnchorModel
    @Environment(\.anchorPalette) private var palette
    @State private var goal = ""

    private var copy: AnchorCopy { model.copy(language: PhoneLocale.language, script: PhoneLocale.script, region: PhoneLocale.region) }

    var body: some View {
        PaperScreen {
            ScrollView {
                VStack(alignment: .leading, spacing: 20) {
                    Text(copy.appName)
                        .font(.system(.largeTitle, design: .serif))
                        .foregroundStyle(palette.ink)
                    Text(copy.tagline)
                        .font(.title3)
                        .foregroundStyle(palette.ink)
                    Text(copy.onboardingBody)
                        .font(.body)
                        .foregroundStyle(palette.ink)
                        .fixedSize(horizontal: false, vertical: true)
                    AnchorField(title: copy.nameTheGoal, text: $goal, prompt: copy.goalPlaceholder)
                    MutedText(text: copy.shownAs(goal))
                    PrimaryButton(title: copy.beginDay1, enabled: trimmedGoal(goal) != nil) {
                        model.completeOnboarding(goal: goal)
                    }
                    Text(copy.onboardingDisclaimer)
                        .font(.footnote)
                        .foregroundStyle(palette.muted)
                        .fixedSize(horizontal: false, vertical: true)
                }
                .padding(24)
            }
        }
    }
}

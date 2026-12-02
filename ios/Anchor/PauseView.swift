import SwiftUI
import AnchorCore

struct PauseView: View {
    @EnvironmentObject private var model: AnchorModel
    @Environment(\.anchorPalette) private var palette
    @Environment(\.dismiss) private var dismiss
    @State private var index = 0
    @State private var rating = 0
    @State private var cycles = 0
    @State private var puzzle = PuzzleBoard(tiles: Array(1...9), next: 1)
    @State private var puzzleNote = ""
    @State private var moment = GiveUpMoment()
    @State private var puzzleEnabled = true
    @State private var prepared = false

    private var copy: AnchorCopy { model.copy(language: PhoneLocale.language, script: PhoneLocale.script, region: PhoneLocale.region) }
    private var steps: [Step] { interventionSteps(puzzleEnabled: puzzleEnabled) }
    private var step: Step { steps[min(index, steps.count - 1)] }
    private var day: Int { model.dayNumberNow() }
    private var goal: String { model.persisted.goalName }

    var body: some View {
        PaperScreen {
            VStack(alignment: .leading, spacing: 16) {
                QuietButton(title: copy.back, action: goBack)
                if moment.place == .question {
                    Text(copy.stepOf(index + 1, steps.count))
                        .font(.footnote)
                        .foregroundStyle(palette.muted)
                }
                ScrollView {
                    VStack(alignment: .leading, spacing: 16) {
                        MutedText(text: copy.practiceBanner)
                        stepBody
                    }
                }
                footer
            }
            .padding(24)
        }
        .navigationBarHidden(true)
        .onAppear {
            guard !prepared else { return }
            prepared = true
            puzzleEnabled = model.persisted.puzzleEnabled
            var generator = SystemRandomNumberGenerator()
            puzzle = newPuzzle(using: &generator)
        }
    }

    @ViewBuilder
    private var stepBody: some View {
        switch moment.place {
        case .outcome:
            if let choice = moment.choice {
                Text(copy.outcomeHeadline(choice))
                    .font(.system(.largeTitle, design: .serif))
                    .foregroundStyle(palette.ink)
                    .fixedSize(horizontal: false, vertical: true)
                Text(copy.stillDay(day, goal))
                    .font(.body)
                    .foregroundStyle(palette.ink)
                switch choice {
                case .yes:
                    Text(copy.siteStaysClosed)
                        .font(.body)
                        .foregroundStyle(palette.ink)
                case .no:
                    Text(copy.countUnchangedSiteClosed)
                        .font(.body)
                        .foregroundStyle(palette.ink)
                    MutedText(text: copy.turnProtectionOffHint)
                }
                MutedText(text: copy.practiceNotCounted)
            }
        case .confirm:
            Text(copy.keepClosed)
                .font(.system(.largeTitle, design: .serif))
                .foregroundStyle(palette.ink)
                .fixedSize(horizontal: false, vertical: true)
        case .question:
            questionBody
        }
    }

    @ViewBuilder
    private var questionBody: some View {
        switch step {
        case .pause:
            Text(copy.dayOf(day, goal))
                .font(.system(.largeTitle, design: .serif))
                .foregroundStyle(palette.ink)
                .fixedSize(horizontal: false, vertical: true)
            Text(copy.pauseHere)
                .font(.title3.weight(.medium))
                .foregroundStyle(palette.ink)
            MutedText(text: copy.pauseCatch(copy.listedSiteFallback))
        case .intensity:
            Text(copy.urgeQuestion)
                .font(.system(.title, design: .serif))
                .foregroundStyle(palette.ink)
            MutedText(text: copy.urgeScale)
            intensityGrid
        case .breathe:
            Text(copy.breatheSlowly)
                .font(.system(.title, design: .serif))
                .foregroundStyle(palette.ink)
            MutedText(text: copy.breatheGuide)
            BreathCircle(cycles: $cycles)
        case .notice:
            Text(copy.noticeSensations)
                .font(.system(.title, design: .serif))
                .foregroundStyle(palette.ink)
            Text(copy.noticeBody)
                .font(.body)
                .foregroundStyle(palette.ink)
                .fixedSize(horizontal: false, vertical: true)
        case .reminder:
            Text(copy.peak)
                .font(.system(.largeTitle, design: .serif))
                .foregroundStyle(palette.ink)
                .fixedSize(horizontal: false, vertical: true)
            Text(copy.fade)
                .font(.body)
                .foregroundStyle(palette.ink)
        case .actions:
            Text(copy.bodyTitle)
                .font(.system(.title, design: .serif))
                .foregroundStyle(palette.ink)
            Text("·  \(copy.actionPushups)")
            Text("·  \(copy.actionShower)")
            Text("·  \(copy.actionWalk)")
            MutedText(text: copy.actionEnough)
        case .puzzle:
            Text(copy.puzzleTitle)
                .font(.system(.title, design: .serif))
                .foregroundStyle(palette.ink)
            MutedText(text: copy.puzzleGuide)
            puzzleGrid
            if !puzzleNote.isEmpty {
                MutedText(text: puzzleNote)
            }
        case .choice:
            Text(copy.giveUp)
                .font(.system(.largeTitle, design: .serif))
                .foregroundStyle(palette.ink)
                .fixedSize(horizontal: false, vertical: true)
            MutedText(text: copy.giveUpMeaning)
        }
    }

    @ViewBuilder
    private var footer: some View {
        switch moment.place {
        case .outcome:
            if moment.choice == .no {
                PrimaryButton(title: copy.backToAnchor) { dismiss() }
            } else {
                PrimaryButton(title: copy.done) { dismiss() }
            }
        case .confirm:
            PrimaryButton(title: copy.letItPass) { reply(.letItPass) }
            SecondaryButton(title: copy.goBack) { reply(.goBack) }
        case .question where step == .choice:
            EqualChoices(leading: copy.no, trailing: copy.yes, leadingAction: { reply(.no) }, trailingAction: { reply(.yes) })
        case .question:
            if let hint = continueHint {
                Text(hint)
                    .font(.footnote)
                    .foregroundStyle(palette.muted)
                    .frame(maxWidth: .infinity)
            }
            PrimaryButton(title: copy.continueLabel, enabled: continueEnabled) {
                if index < steps.count - 1 { index += 1 }
            }
        }
    }

    private var continueEnabled: Bool {
        switch step {
        case .intensity: return (1...10).contains(rating)
        case .breathe: return BreathTiming.continueUnlocked(completedCycles: cycles)
        case .puzzle: return puzzle.solved
        default: return true
        }
    }

    private var continueHint: String? {
        if step == .intensity && !continueEnabled { return copy.chooseNumber }
        if step == .breathe && !continueEnabled { return copy.oneBreathFirst }
        if step == .puzzle && !continueEnabled { return copy.finishSequence }
        return nil
    }

    private func reply(_ answer: GiveUpReply) {
        let result = giveUpStep(moment: moment, reply: answer)
        moment = result.moment
    }

    private func goBack() {
        switch moment.place {
        case .outcome:
            moment = GiveUpMoment()
        case .confirm:
            reply(.goBack)
        case .question:
            if index > 0 { index -= 1 } else { dismiss() }
        }
    }

    private var intensityGrid: some View {
        VStack(spacing: 10) {
            ForEach(0..<2, id: \.self) { row in
                HStack(spacing: 10) {
                    ForEach(1...5, id: \.self) { column in
                        let number = row * 5 + column
                        Button {
                            rating = number
                        } label: {
                            Text("\(number)")
                                .font(.body.weight(.medium))
                                .foregroundStyle(rating == number ? palette.onPine : palette.ink)
                                .frame(maxWidth: .infinity)
                                .frame(minHeight: 52)
                                .background(rating == number ? palette.pine : palette.surface)
                                .clipShape(RoundedRectangle(cornerRadius: 14, style: .continuous))
                        }
                        .buttonStyle(.plain)
                        .accessibilityLabel(copy.urgeStrength(number))
                    }
                }
            }
        }
    }

    private var puzzleGrid: some View {
        let rows = stride(from: 0, to: puzzle.tiles.count, by: 3).map { start in
            Array(puzzle.tiles[start..<min(start + 3, puzzle.tiles.count)])
        }
        return VStack(spacing: 10) {
            ForEach(Array(rows.enumerated()), id: \.offset) { _, row in
                HStack(spacing: 10) {
                    ForEach(row, id: \.self) { value in
                        let done = value < puzzle.next
                        Button {
                            tap(value)
                        } label: {
                            Text("\(value)")
                                .font(.title2)
                                .foregroundStyle(done ? palette.onPine : palette.ink)
                                .frame(maxWidth: .infinity)
                                .frame(minHeight: 72)
                                .background(done ? palette.pine : palette.surface)
                                .clipShape(RoundedRectangle(cornerRadius: 16, style: .continuous))
                        }
                        .buttonStyle(.plain)
                        .accessibilityLabel(copy.numberLabel(value))
                    }
                }
            }
        }
    }

    private func tap(_ value: Int) {
        let before = puzzle.next
        puzzle = tapPuzzle(board: puzzle, value: value)
        if puzzle.solved {
            puzzleNote = copy.thatsIt
        } else if puzzle.next == 1 && before != 1 {
            puzzleNote = copy.beginAgainFrom1
        } else if puzzle.next != before {
            puzzleNote = ""
        }
    }
}

struct BreathCircle: View {
    @Binding var cycles: Int
    @Environment(\.anchorPalette) private var palette
    @EnvironmentObject private var model: AnchorModel
    @State private var breathingIn = true

    var body: some View {
        VStack(spacing: 12) {
            ZStack {
                Circle()
                    .fill(palette.tint)
                    .frame(width: breathingIn ? 180 : 136, height: breathingIn ? 180 : 136)
                Text(breathingIn ? inhale : exhale)
                    .font(.body.weight(.medium))
                    .foregroundStyle(palette.pine)
            }
            .animation(.easeInOut(duration: breathingIn ? 4 : 6), value: breathingIn)
            .frame(maxWidth: .infinity)
            .frame(height: 200)
        }
        .task {
            while !Task.isCancelled {
                breathingIn = true
                try? await Task.sleep(nanoseconds: UInt64(BreathTiming.inhaleMilliseconds) * 1_000_000)
                if Task.isCancelled { return }
                breathingIn = false
                try? await Task.sleep(nanoseconds: UInt64(BreathTiming.exhaleMilliseconds) * 1_000_000)
                if Task.isCancelled { return }
                cycles += 1
            }
        }
    }

    private var inhale: String {
        model.copy(language: PhoneLocale.language, script: PhoneLocale.script, region: PhoneLocale.region).breatheIn
    }

    private var exhale: String {
        model.copy(language: PhoneLocale.language, script: PhoneLocale.script, region: PhoneLocale.region).breatheOut
    }
}

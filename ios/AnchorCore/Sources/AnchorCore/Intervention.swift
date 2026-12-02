import Foundation

public enum Copy {
    public static let peak = "This will peak and pass in 5–20 minutes."
    public static let fade = "Most urges fade if they are not fed."
    public static let giveUp = "Are you ready to give up?"
    public static let keepClosed = "This feeling will peak and pass. Keep the site closed?"
    public static let letItPass = "Let it pass"
    public static let goBack = "Go back"

    public static func dayOf(_ day: Int, _ goal: String) -> String {
        "This is day \(day) of \(goal)."
    }
}

public enum Step: String, CaseIterable {
    case pause
    case intensity
    case breathe
    case notice
    case reminder
    case actions
    case puzzle
    case choice
}

public func interventionSteps(puzzleEnabled: Bool) -> [Step] {
    var steps: [Step] = [.pause, .intensity, .breathe, .notice, .reminder, .actions]
    if puzzleEnabled { steps.append(.puzzle) }
    steps.append(.choice)
    return steps
}

/// One breath in, then a longer breath out, before Continue appears.
/// The guide keeps going after that.
public enum BreathTiming {
    public static let inhaleMilliseconds = 4_000
    public static let exhaleMilliseconds = 6_000

    public static func continueUnlocked(completedCycles: Int) -> Bool {
        completedCycles >= 1
    }
}

public enum GiveUpChoice {
    case yes
    case no
}

public struct GiveUpOutcome: Equatable {
    public let dayCountChanges: Bool
    public let siteStaysBlocked: Bool
    public let headline: String
}

/// "Give up" means give up the urge and leave the site closed.
/// Neither answer changes the day count. The site stays blocked either way.
/// Yes is not the outcome. It asks once more, and only "Let it pass" reaches the Yes outcome.
public func giveUpOutcome(_ choice: GiveUpChoice) -> GiveUpOutcome {
    switch choice {
    case .yes:
        return GiveUpOutcome(dayCountChanges: false, siteStaysBlocked: true, headline: "You let it pass.")
    case .no:
        return GiveUpOutcome(dayCountChanges: false, siteStaysBlocked: true, headline: "Not yet. That is all right.")
    }
}

public enum GiveUpPlace: Equatable {
    case question
    case confirm
    case outcome
}

public struct GiveUpMoment: Equatable {
    public var place: GiveUpPlace
    public var choice: GiveUpChoice?

    public init(place: GiveUpPlace = .question, choice: GiveUpChoice? = nil) {
        self.place = place
        self.choice = choice
    }
}

public enum GiveUpReply {
    case yes
    case no
    case letItPass
    case goBack
}

public struct GiveUpStepResult: Equatable {
    public let moment: GiveUpMoment
    /// True only for "Let it pass". Yes, Go back, and No do not record it.
    public let recordLetPass: Bool
    public let dayCountChanges: Bool
    public let siteStaysBlocked: Bool
}

/// Yes keeps the site closed. It opens a confirmation, not a way through to the site.
public func giveUpStep(moment: GiveUpMoment, reply: GiveUpReply) -> GiveUpStepResult {
    let next: GiveUpMoment
    switch moment.place {
    case .question:
        switch reply {
        case .yes:
            next = GiveUpMoment(place: .confirm)
        case .no:
            next = GiveUpMoment(place: .outcome, choice: .no)
        case .letItPass, .goBack:
            next = moment
        }
    case .confirm:
        switch reply {
        case .letItPass:
            next = GiveUpMoment(place: .outcome, choice: .yes)
        case .goBack:
            next = GiveUpMoment(place: .question)
        case .yes, .no:
            next = moment
        }
    case .outcome:
        next = moment
    }
    let confirmed = moment.place == .confirm && reply == .letItPass
    return GiveUpStepResult(
        moment: next,
        recordLetPass: confirmed,
        dayCountChanges: false,
        siteStaysBlocked: true
    )
}

public struct PuzzleBoard: Equatable {
    public var tiles: [Int]
    public var next: Int

    public var solved: Bool { next > 9 }

    public init(tiles: [Int], next: Int) {
        self.tiles = tiles
        self.next = next
    }
}

public func newPuzzle<T: RandomNumberGenerator>(using generator: inout T) -> PuzzleBoard {
    var tiles = Array(1...9)
    tiles.shuffle(using: &generator)
    return PuzzleBoard(tiles: tiles, next: 1)
}

public func tapPuzzle(board: PuzzleBoard, value: Int) -> PuzzleBoard {
    if board.solved { return board }
    if value != board.next { return PuzzleBoard(tiles: board.tiles, next: 1) }
    return PuzzleBoard(tiles: board.tiles, next: value + 1)
}

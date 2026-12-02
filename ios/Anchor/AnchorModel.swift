import Foundation
import AnchorCore

struct PersistedAnchor: Codable, Equatable {
    var onboardingComplete: Bool
    var goalName: String
    var startEpochDay: Int64
    var seenEpochDay: Int64
    var puzzleEnabled: Bool
    var protectionEnabled: Bool
    var sites: [String]
    var languageTag: String

    static let fresh = PersistedAnchor(
        onboardingComplete: false,
        goalName: "",
        startEpochDay: 0,
        seenEpochDay: 0,
        puzzleEnabled: true,
        protectionEnabled: false,
        sites: [],
        languageTag: ""
    )
}

@MainActor
final class AnchorModel: ObservableObject {
    @Published private(set) var persisted: PersistedAnchor
    @Published var extensionEnabled = false
    @Published var extensionStateKnown = false
    @Published var rulesShared = true
    @Published var showEndJourney = false
    @Published var showResetDay = false

    private let fileURL: URL
    private let timeZone: TimeZone

    init() {
        timeZone = .current
        let base = FileManager.default.urls(for: .applicationSupportDirectory, in: .userDomainMask).first
            ?? URL(fileURLWithPath: NSTemporaryDirectory())
        fileURL = base.appendingPathComponent("anchor", isDirectory: true).appendingPathComponent("state.json")
        persisted = Self.load(fileURL) ?? .fresh
        noteToday()
        publishRules()
    }

    var dayRecord: DayRecord {
        DayRecord(startEpochDay: persisted.startEpochDay, seenEpochDay: persisted.seenEpochDay)
    }

    func today() -> Int64 {
        epochDay(for: Date(), timeZone: timeZone)
    }

    func copy(language: String, script: String, region: String) -> AnchorCopy {
        AnchorCopy(language: resolvedLanguage(language: language, script: script, region: region))
    }

    func resolvedLanguage(language: String, script: String, region: String) -> AppLanguage {
        AppLanguage.resolve(
            storedTag: persisted.languageTag,
            language: language,
            script: script,
            country: region
        )
    }

    func dayNumberNow() -> Int {
        dayNumber(
            startEpochDay: persisted.startEpochDay,
            todayEpochDay: today(),
            seenEpochDay: persisted.seenEpochDay
        )
    }

    func completeOnboarding(goal: String) {
        guard let name = trimmedGoal(goal) else { return }
        let day = today()
        persisted.onboardingComplete = true
        persisted.goalName = name
        persisted.startEpochDay = day
        persisted.seenEpochDay = day
        save()
    }

    func renameGoal(_ goal: String) {
        guard let name = trimmedGoal(goal) else { return }
        persisted.goalName = name
        save()
    }

    func setLanguage(_ language: AppLanguage) {
        persisted.languageTag = language.rawValue
        save()
    }

    func setPuzzle(_ enabled: Bool) {
        persisted.puzzleEnabled = enabled
        save()
    }

    func turnProtectionOn() {
        persisted.protectionEnabled = true
        save()
        refreshExtensionState()
    }

    func confirmEndJourney() {
        let decision = protectionOffDecision(record: dayRecord, today: today(), choice: .confirm)
        persisted.protectionEnabled = false
        persisted.startEpochDay = decision.day.startEpochDay
        persisted.seenEpochDay = decision.day.seenEpochDay
        showEndJourney = false
        save()
        refreshExtensionState()
    }

    func cancelEndJourney() {
        let decision = protectionOffDecision(record: dayRecord, today: today(), choice: .cancel)
        persisted.protectionEnabled = decision.protectionStaysOn
        persisted.startEpochDay = decision.day.startEpochDay
        persisted.seenEpochDay = decision.day.seenEpochDay
        showEndJourney = false
        save()
    }

    func confirmResetDay() {
        let next = applyDayTouch(record: dayRecord, today: today(), touch: .confirmReset)
        persisted.startEpochDay = next.startEpochDay
        persisted.seenEpochDay = next.seenEpochDay
        showResetDay = false
        save()
    }

    func insertSite(_ raw: String) -> SiteEdit {
        let result = addSite(raw: raw, to: persisted.sites)
        if case let .saved(sites) = result {
            persisted.sites = sites
            save()
        }
        return result
    }

    func updateSite(previous: String, raw: String) -> SiteEdit {
        let result = replaceSite(previous: previous, raw: raw, in: persisted.sites)
        if case let .saved(sites) = result {
            persisted.sites = sites
            save()
        }
        return result
    }

    func deleteSite(_ host: String) {
        persisted.sites = removeSite(host, from: persisted.sites)
        save()
    }

    /// Reads whether iOS currently has the content blocker enabled.
    /// This does not change the day, the list, or the protection switch.
    /// If iOS turned the blocker off, that is not the confirmed "start again" choice.
    func refreshExtensionState() {
        BlockerSync.refreshEnabled { [weak self] isEnabled in
            self?.extensionEnabled = isEnabled
            self?.extensionStateKnown = true
        }
    }

    private func noteToday() {
        let next = applyDayTouch(record: dayRecord, today: today(), touch: .observe)
        guard next != dayRecord else { return }
        persisted.startEpochDay = next.startEpochDay
        persisted.seenEpochDay = next.seenEpochDay
        writeFile()
    }

    private func save() {
        writeFile()
        publishRules()
    }

    private func publishRules() {
        rulesShared = BlockerSync.publish(
            protectionEnabled: persisted.protectionEnabled,
            sites: persisted.sites
        )
    }

    private func writeFile() {
        let directory = fileURL.deletingLastPathComponent()
        try? FileManager.default.createDirectory(at: directory, withIntermediateDirectories: true)
        excludeFromBackup(directory)
        guard let data = try? JSONEncoder().encode(persisted) else { return }
        try? data.write(to: fileURL, options: .atomic)
        excludeFromBackup(fileURL)
    }

    private func excludeFromBackup(_ url: URL) {
        var url = url
        var values = URLResourceValues()
        values.isExcludedFromBackup = true
        try? url.setResourceValues(values)
    }

    private static func load(_ url: URL) -> PersistedAnchor? {
        guard let data = try? Data(contentsOf: url) else { return nil }
        return try? JSONDecoder().decode(PersistedAnchor.self, from: data)
    }
}

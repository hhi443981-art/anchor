import Foundation

/// Turning protection off is a separate question from the pause.
/// On the pause, Yes lets the urge pass and does not move the day.
/// Here, going ahead turns protection off and starts day 1 from today.
/// Going back leaves protection on, leaves the day where it is, and listed sites stay blocked.
public enum ProtectionOffChoice {
    case cancel
    case confirm
}

public struct ProtectionOffDecision: Equatable {
    public let protectionStaysOn: Bool
    public let sitesStayBlocked: Bool
    public let day: DayRecord
}

public func protectionOffDecision(
    record: DayRecord,
    today: Int64,
    choice: ProtectionOffChoice
) -> ProtectionOffDecision {
    switch choice {
    case .cancel:
        return ProtectionOffDecision(protectionStaysOn: true, sitesStayBlocked: true, day: record)
    case .confirm:
        return ProtectionOffDecision(
            protectionStaysOn: false,
            sitesStayBlocked: false,
            day: applyDayTouch(record: record, today: today, touch: .confirmReset)
        )
    }
}

/// iOS turning the Safari content blocker off is not the in-app confirmation.
/// The day stays put, the list stays, and Anchor does not start day 1.
public struct ExtensionDisableDecision: Equatable {
    public let protectionEnabled: Bool
    public let day: DayRecord
    public let sitesRemainListed: Bool
    public let dayWasReset: Bool
}

public func iosDisabledContentBlocker(
    protectionEnabled: Bool,
    record: DayRecord,
    today: Int64
) -> ExtensionDisableDecision {
    let day = applyDayTouch(record: record, today: today, touch: .protectionOff)
    return ExtensionDisableDecision(
        protectionEnabled: protectionEnabled,
        day: day,
        sitesRemainListed: true,
        dayWasReset: day != record
    )
}

public enum AnchorIdentity {
    public static let applicationID = "com.developer.anchor"
    public static let contentBlockerID = "com.developer.anchor.ContentBlocker"
    public static let appGroupID = "group.com.developer.anchor"
    public static let blockerFileName = "blockerList.json"
    /// The deployment target set on the Xcode project.
    public static let iOSDeploymentTarget = "16.0"
}

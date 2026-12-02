import Foundation

/// Day 1 is the calendar day the goal begins, in the phone's time zone.
/// The next calendar day is day 2. The count does not decrease.
public struct DayRecord: Equatable {
    public var startEpochDay: Int64
    public var seenEpochDay: Int64

    public init(startEpochDay: Int64, seenEpochDay: Int64) {
        self.startEpochDay = startEpochDay
        self.seenEpochDay = seenEpochDay
    }
}

public enum DayTouch {
    /// A later calendar day was seen. A clock set backward does not erase it.
    case observe
    /// The pause Yes path. Does not move the day.
    case yes
    /// The pause No path. Does not move the day.
    case no
    /// An incidental stop, such as iOS turning the content blocker off.
    /// Does not move the day and is not the confirmed "start again" choice.
    case protectionOff
    /// The only touch that starts day 1 from today.
    case confirmReset
}

/// Day 1 is the calendar day the goal begins. The next local calendar day is day 2.
/// Once a later day has been counted, a clock set backward does not display day 1.
public func dayNumber(startEpochDay: Int64, todayEpochDay: Int64, seenEpochDay: Int64 = 0) -> Int {
    if startEpochDay <= 0 { return 1 }
    let countedThrough = max(todayEpochDay, seenEpochDay)
    let effective = max(countedThrough, startEpochDay)
    let delta = effective - startEpochDay
    if delta >= Int64(Int.max) { return Int.max }
    return Int(delta) + 1
}

/// Yes, No, and an incidental protection stop leave the stored start date alone.
/// [DayTouch.confirmReset] is the only touch that starts day 1 from today.
public func applyDayTouch(record: DayRecord, today: Int64, touch: DayTouch) -> DayRecord {
    switch touch {
    case .yes, .no, .protectionOff:
        return record
    case .confirmReset:
        return DayRecord(startEpochDay: today, seenEpochDay: today)
    case .observe:
        if record.startEpochDay <= 0 { return record }
        if today >= record.startEpochDay && today > record.seenEpochDay {
            return DayRecord(startEpochDay: record.startEpochDay, seenEpochDay: today)
        }
        return record
    }
}

public func epochDay(year: Int, month: Int, day: Int, timeZone: TimeZone) -> Int64 {
    var calendar = Calendar(identifier: .gregorian)
    calendar.timeZone = timeZone
    let date = calendar.date(from: DateComponents(timeZone: timeZone, year: year, month: month, day: day)) ?? Date(timeIntervalSince1970: 0)
    return epochDay(for: date, timeZone: timeZone)
}

/// The calendar day of `date` in `timeZone`. This is the phone's local day, not UTC.
public func epochDay(for date: Date, timeZone: TimeZone) -> Int64 {
    var calendar = Calendar(identifier: .gregorian)
    calendar.timeZone = timeZone
    let start = calendar.startOfDay(for: date)
    let epoch = calendar.date(from: DateComponents(timeZone: timeZone, year: 1970, month: 1, day: 1)) ?? Date(timeIntervalSince1970: 0)
    return Int64(calendar.dateComponents([.day], from: epoch, to: start).day ?? 0)
}

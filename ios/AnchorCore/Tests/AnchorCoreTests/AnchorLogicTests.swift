import XCTest
@testable import AnchorCore

final class AnchorLogicTests: XCTestCase {
    func testDayCountStartsAtOneAndDoesNotGoBackwards() {
        XCTAssertEqual(1, dayNumber(startEpochDay: 100, todayEpochDay: 100))
        XCTAssertEqual(2, dayNumber(startEpochDay: 100, todayEpochDay: 101))
        XCTAssertEqual(11, dayNumber(startEpochDay: 100, todayEpochDay: 110))
        XCTAssertEqual(1, dayNumber(startEpochDay: 100, todayEpochDay: 90))
        XCTAssertEqual(1, dayNumber(startEpochDay: 0, todayEpochDay: 10))
        XCTAssertEqual(11, dayNumber(startEpochDay: 100, todayEpochDay: 90, seenEpochDay: 110))
        XCTAssertEqual(11, dayNumber(startEpochDay: 100, todayEpochDay: 104, seenEpochDay: 110))
        XCTAssertEqual(12, dayNumber(startEpochDay: 100, todayEpochDay: 111, seenEpochDay: 110))
    }

    func testYesNoAndIncidentalProtectionOffLeaveTheStartDateAlone() {
        let counted = DayRecord(startEpochDay: 100, seenEpochDay: 110)
        for touch in [DayTouch.yes, .no, .protectionOff] {
            XCTAssertEqual(counted, applyDayTouch(record: counted, today: 111, touch: touch))
        }
        let observed = applyDayTouch(record: counted, today: 112, touch: .observe)
        XCTAssertEqual(100, observed.startEpochDay)
        XCTAssertEqual(112, observed.seenEpochDay)
        XCTAssertEqual(13, dayNumber(startEpochDay: observed.startEpochDay, todayEpochDay: 90, seenEpochDay: observed.seenEpochDay))
        let reset = applyDayTouch(record: counted, today: 120, touch: .confirmReset)
        XCTAssertEqual(DayRecord(startEpochDay: 120, seenEpochDay: 120), reset)
        XCTAssertEqual(1, dayNumber(startEpochDay: reset.startEpochDay, todayEpochDay: 120, seenEpochDay: reset.seenEpochDay))
        let held = applyDayTouch(record: counted, today: 90, touch: .observe)
        XCTAssertEqual(counted, held)
        XCTAssertEqual(11, dayNumber(startEpochDay: held.startEpochDay, todayEpochDay: 90, seenEpochDay: held.seenEpochDay))
    }

    func testPhoneTimeZoneChoosesTheCalendarDay() {
        var utc = Calendar(identifier: .gregorian)
        utc.timeZone = TimeZone(secondsFromGMT: 0)!
        let date = utc.date(from: DateComponents(year: 2026, month: 12, day: 2, hour: 18))!
        let taipei = epochDay(for: date, timeZone: TimeZone(identifier: "Asia/Taipei")!)
        let losAngeles = epochDay(for: date, timeZone: TimeZone(identifier: "America/Los_Angeles")!)
        XCTAssertEqual(taipei, losAngeles + 1)
        XCTAssertEqual(0, epochDay(year: 1970, month: 1, day: 1, timeZone: TimeZone(secondsFromGMT: 0)!))
        XCTAssertEqual(1, epochDay(year: 1970, month: 1, day: 2, timeZone: TimeZone(secondsFromGMT: 0)!))
    }

    func testHostRulesCoverSubdomainsAndPastedLinks() throws {
        let parsed = normalizeHost("https://www.Reddit.com/r/all")
        guard case let .ok(reddit) = parsed else {
            return XCTFail("expected a host")
        }
        XCTAssertEqual("reddit.com", reddit)
        guard case let .ok(example) = normalizeHost("example.com:8080/path") else {
            return XCTFail("expected a host")
        }
        XCTAssertEqual("example.com", example)
        guard case let .ok(munich) = normalizeHost("https://www.münchen.de/stadt") else {
            return XCTFail("expected a host")
        }
        XCTAssertEqual("xn--mnchen-3ya.de", munich)
        XCTAssertEqual(HostParse.rejected(.ipAddress), normalizeHost("8.8.8.8"))
        XCTAssertEqual(HostParse.rejected(.notADomain), normalizeHost("not a host"))
        XCTAssertEqual(HostParse.rejected(.notADomain), normalizeHost("abc-"))
        XCTAssertTrue(hostMatches(queryName: "www.reddit.com", rule: "reddit.com"))
        XCTAssertTrue(hostMatches(queryName: "old.reddit.com", rule: "reddit.com"))
        XCTAssertFalse(hostMatches(queryName: "notreddit.com", rule: "reddit.com"))
        XCTAssertFalse(hostMatches(queryName: "reddit.com.evil.com", rule: "reddit.com"))
        XCTAssertTrue(isNavigationHost(queryName: "m.reddit.com", rule: "reddit.com"))
        XCTAssertFalse(isNavigationHost(queryName: "preview.redd.it", rule: "reddit.com"))
    }

    func testNameOnlyRuleCoversEveryEndingAndNotADifferentName() {
        guard case let .ok(abc) = normalizeHost("ABC") else { return XCTFail("expected a name") }
        XCTAssertEqual("abc", abc)
        guard case let .ok(bare) = normalizeHost("abc") else { return XCTFail("expected a name") }
        XCTAssertEqual("abc", bare)
        guard case let .ok(www) = normalizeHost("www.abc") else { return XCTFail("expected a name") }
        XCTAssertEqual("abc", www)
        guard case let .ok(pasted) = normalizeHost("https://www.abc.ws/path") else { return XCTFail("expected a domain") }
        XCTAssertEqual("abc.ws", pasted)
        guard case let .ok(munich) = normalizeHost("münchen") else { return XCTFail("expected a name") }
        XCTAssertEqual("xn--mnchen-3ya", munich)

        for host in [
            "abc.com", "abc.ai", "abc.ws", "abc.co.uk", "www.abc.com", "m.abc.ws",
            "old.abc.ai", "a.b.abc.ws", "abc.example.com",
        ] {
            XCTAssertTrue(hostMatches(queryName: host, rule: "abc"), host)
            XCTAssertTrue(isNavigationHost(queryName: host, rule: "abc"), host)
        }
        for host in [
            "abcdef.com", "xyzabc.com", "abc-def.com", "something.abc", "notabc.ws",
            "www.abcdef.com", "abc",
        ] {
            XCTAssertFalse(hostMatches(queryName: host, rule: "abc"), host)
        }
        XCTAssertTrue(hostMatches(queryName: "www.\(munich).ws", rule: munich))
        XCTAssertFalse(hostMatches(queryName: "something.\(munich)", rule: munich))
        XCTAssertFalse(hostMatches(queryName: "reddit.ai", rule: "reddit.com"))
        XCTAssertFalse(hostMatches(queryName: "reddit.ws", rule: "reddit.com"))
        XCTAssertTrue(hostMatches(queryName: "old.reddit.com", rule: "reddit.com"))
        XCTAssertFalse(hostMatches(queryName: "abc.com", rule: "abc.ws"))
        XCTAssertTrue(hostMatches(queryName: "www.abc.ws", rule: "abc.ws"))
        guard case let .saved(added) = addSite(raw: "ABC", to: []) else { return XCTFail("expected a save") }
        XCTAssertEqual(["abc"], added)
    }

    func testSiteListKeepsOrderAndDropsBlanks() {
        XCTAssertEqual(["a.com", "b.com"], decodeSites(encodeSites(["a.com", "b.com"])))
        XCTAssertEqual(["a.com", "b.com"], decodeSites("a.com\n\n b.com \na.com"))
        guard case let .saved(added) = addSite(raw: "https://www.Example.com/a", to: []) else {
            return XCTFail("expected a save")
        }
        XCTAssertEqual(["example.com"], added)
        XCTAssertEqual(SiteEdit.duplicate, addSite(raw: "example.com", to: added))
        XCTAssertEqual(SiteEdit.invalid(.ipAddress), addSite(raw: "8.8.8.8", to: added))
        guard case let .saved(replaced) = replaceSite(previous: "example.com", raw: "news.example", in: added) else {
            return XCTFail("expected a replace")
        }
        XCTAssertEqual(["news.example"], replaced)
        XCTAssertEqual([], removeSite("news.example", from: replaced))
        XCTAssertEqual("quiet evenings", trimmedGoal("  quiet evenings  "))
        XCTAssertNil(trimmedGoal("   "))
        XCTAssertEqual(maxGoalLength, trimmedGoal(String(repeating: "a", count: 200))?.count)
    }

    func testInterventionOrderAndOutcomes() {
        XCTAssertEqual(
            [.pause, .intensity, .breathe, .notice, .reminder, .actions, .puzzle, .choice],
            interventionSteps(puzzleEnabled: true)
        )
        XCTAssertEqual(
            [.pause, .intensity, .breathe, .notice, .reminder, .actions, .choice],
            interventionSteps(puzzleEnabled: false)
        )
        for choice in [GiveUpChoice.yes, .no] {
            let outcome = giveUpOutcome(choice)
            XCTAssertFalse(outcome.dayCountChanges)
            XCTAssertTrue(outcome.siteStaysBlocked)
        }
        XCTAssertEqual("This will peak and pass in 5–20 minutes.", Copy.peak)
        XCTAssertEqual("Are you ready to give up?", Copy.giveUp)
        XCTAssertEqual("This feeling will peak and pass. Keep the site closed?", Copy.keepClosed)
        XCTAssertEqual("This is day 4 of quiet evenings.", Copy.dayOf(4, "quiet evenings"))
        XCTAssertGreaterThan(BreathTiming.exhaleMilliseconds, BreathTiming.inhaleMilliseconds)
        XCTAssertFalse(BreathTiming.continueUnlocked(completedCycles: 0))
        XCTAssertTrue(BreathTiming.continueUnlocked(completedCycles: 1))
    }

    func testYesThenLetItPassShowsTheExistingOutcomeWithoutMovingTheDay() {
        let start = DayRecord(startEpochDay: 100, seenEpochDay: 110)
        let asked = giveUpStep(moment: GiveUpMoment(), reply: .yes)
        XCTAssertEqual(.confirm, asked.moment.place)
        XCTAssertNil(asked.moment.choice)
        XCTAssertFalse(asked.recordLetPass)
        XCTAssertFalse(asked.dayCountChanges)
        XCTAssertTrue(asked.siteStaysBlocked)
        XCTAssertEqual(.question, giveUpStep(moment: GiveUpMoment(), reply: .letItPass).moment.place)
        XCTAssertFalse(giveUpStep(moment: GiveUpMoment(), reply: .letItPass).recordLetPass)

        let passed = giveUpStep(moment: asked.moment, reply: .letItPass)
        XCTAssertEqual(.outcome, passed.moment.place)
        XCTAssertEqual(.yes, passed.moment.choice)
        XCTAssertTrue(passed.recordLetPass)
        XCTAssertFalse(passed.dayCountChanges)
        XCTAssertTrue(passed.siteStaysBlocked)
        let outcome = giveUpOutcome(passed.moment.choice!)
        XCTAssertEqual("You let it pass.", outcome.headline)
        XCTAssertEqual(start, applyDayTouch(record: start, today: 111, touch: .yes))
    }

    func testYesThenGoBackReturnsToTheGiveUpQuestion() {
        let start = DayRecord(startEpochDay: 100, seenEpochDay: 110)
        let asked = giveUpStep(moment: GiveUpMoment(), reply: .yes)
        let back = giveUpStep(moment: asked.moment, reply: .goBack)
        XCTAssertEqual(GiveUpMoment(place: .question), back.moment)
        XCTAssertNil(back.moment.choice)
        XCTAssertFalse(back.recordLetPass)
        XCTAssertFalse(back.dayCountChanges)
        XCTAssertTrue(back.siteStaysBlocked)
        XCTAssertEqual(start, applyDayTouch(record: start, today: 111, touch: .yes))
        let again = giveUpStep(moment: back.moment, reply: .yes)
        XCTAssertEqual(.confirm, again.moment.place)
        XCTAssertFalse(again.recordLetPass)
    }

    func testNoStillEndsOnTheSameOutcomeWithoutMovingTheDay() {
        let start = DayRecord(startEpochDay: 100, seenEpochDay: 110)
        let no = giveUpStep(moment: GiveUpMoment(), reply: .no)
        XCTAssertEqual(GiveUpMoment(place: .outcome, choice: .no), no.moment)
        XCTAssertFalse(no.recordLetPass)
        XCTAssertFalse(no.dayCountChanges)
        XCTAssertTrue(no.siteStaysBlocked)
        XCTAssertEqual("Not yet. That is all right.", giveUpOutcome(.no).headline)
        XCTAssertEqual(start, applyDayTouch(record: start, today: 111, touch: .no))
        XCTAssertEqual(start, applyDayTouch(record: start, today: 111, touch: .protectionOff))
    }

    func testProtectionOffConfirmResetsTheDayAndCancelDoesNot() {
        let start = DayRecord(startEpochDay: 100, seenEpochDay: 110)
        let cancelled = protectionOffDecision(record: start, today: 120, choice: .cancel)
        XCTAssertTrue(cancelled.protectionStaysOn)
        XCTAssertTrue(cancelled.sitesStayBlocked)
        XCTAssertEqual(start, cancelled.day)

        let confirmed = protectionOffDecision(record: start, today: 120, choice: .confirm)
        XCTAssertFalse(confirmed.protectionStaysOn)
        XCTAssertFalse(confirmed.sitesStayBlocked)
        XCTAssertEqual(DayRecord(startEpochDay: 120, seenEpochDay: 120), confirmed.day)
        XCTAssertEqual(1, dayNumber(startEpochDay: confirmed.day.startEpochDay, todayEpochDay: 120, seenEpochDay: confirmed.day.seenEpochDay))

        let pauseYes = giveUpStep(moment: GiveUpMoment(), reply: .yes)
        XCTAssertNotEqual(.outcome, pauseYes.moment.place)
        XCTAssertFalse(pauseYes.dayCountChanges)
        XCTAssertTrue(pauseYes.siteStaysBlocked)
    }

    func testIOSDisablingTheContentBlockerDoesNotResetTheDay() {
        let start = DayRecord(startEpochDay: 100, seenEpochDay: 110)
        let decision = iosDisabledContentBlocker(protectionEnabled: true, record: start, today: 130)
        XCTAssertTrue(decision.protectionEnabled)
        XCTAssertEqual(start, decision.day)
        XCTAssertTrue(decision.sitesRemainListed)
        XCTAssertFalse(decision.dayWasReset)
        XCTAssertEqual(11, dayNumber(startEpochDay: decision.day.startEpochDay, todayEpochDay: 90, seenEpochDay: decision.day.seenEpochDay))
    }

    func testPuzzleRestartsOnAMissAndSolvesInOrder() {
        let board = PuzzleBoard(tiles: [2, 1, 3, 4, 5, 6, 7, 8, 9], next: 1)
        XCTAssertEqual(1, tapPuzzle(board: board, value: 2).next)
        XCTAssertEqual(2, tapPuzzle(board: board, value: 1).next)
        var generator = SplitMix64(seed: 1)
        var current = newPuzzle(using: &generator)
        for value in current.tiles.sorted() {
            current = tapPuzzle(board: current, value: value)
        }
        XCTAssertTrue(current.solved)
    }

    func testPunycodeKnownVectors() throws {
        XCTAssertEqual("xn--mnchen-3ya", try Punycode.encodeLabel("münchen"))
        XCTAssertEqual("xn--bcher-kva", try Punycode.encodeLabel("bücher"))
        XCTAssertEqual("xn--6qq79v", try Punycode.encodeLabel("你好"))
        XCTAssertEqual("münchen", Punycode.decodeLabel("xn--mnchen-3ya"))
        XCTAssertEqual("example", try Punycode.encodeLabel("example"))
    }
}

private struct SplitMix64: RandomNumberGenerator {
    var state: UInt64
    init(seed: UInt64) { state = seed }
    mutating func next() -> UInt64 {
        state &+= 0x9E3779B97F4A7C15
        var z = state
        z = (z ^ (z >> 30)) &* 0xBF58476D1CE4E5B9
        z = (z ^ (z >> 27)) &* 0x94D049BB133111EB
        return z ^ (z >> 31)
    }
}

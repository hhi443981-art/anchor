import XCTest
@testable import AnchorCore

final class LanguageTests: XCTestCase {
    func testSavedLanguageOverridesTheSystemLocale() {
        XCTAssertEqual(.english, AppLanguage.resolve(storedTag: "en", language: "zh", script: "Hant", country: "TW"))
        XCTAssertEqual(.traditionalChinese, AppLanguage.resolve(storedTag: "zh-Hant", language: "en", script: "", country: "US"))
        XCTAssertEqual(.traditionalChinese, AppLanguage.resolve(storedTag: "zh-TW", language: "en", script: "", country: "US"))
        XCTAssertEqual(.traditionalChinese, AppLanguage.resolve(storedTag: "zh-HK", language: "fr", script: "", country: "FR"))
        XCTAssertEqual(.english, AppLanguage.resolve(storedTag: "nope", language: "en", script: "", country: "US"))
        XCTAssertEqual(.english, AppLanguage.resolve(storedTag: "", language: "en", script: "", country: "US"))
    }

    func testAnUnsetChoiceFollowsTraditionalChineseAndOtherwiseEnglish() {
        XCTAssertEqual(.traditionalChinese, AppLanguage.resolve(storedTag: nil, language: "zh", script: "Hant", country: ""))
        XCTAssertEqual(.traditionalChinese, AppLanguage.resolve(storedTag: nil, language: "zh", script: "", country: "TW"))
        XCTAssertEqual(.traditionalChinese, AppLanguage.resolve(storedTag: nil, language: "zh", script: "", country: "HK"))
        XCTAssertEqual(.traditionalChinese, AppLanguage.resolve(storedTag: nil, language: "zh", script: "", country: "MO"))
        XCTAssertEqual(.english, AppLanguage.resolve(storedTag: nil, language: "zh", script: "Hans", country: "TW"))
        XCTAssertEqual(.english, AppLanguage.resolve(storedTag: nil, language: "zh", script: "Hans", country: "CN"))
        XCTAssertEqual(.english, AppLanguage.resolve(storedTag: nil, language: "zh", script: "", country: "CN"))
        XCTAssertEqual(.english, AppLanguage.resolve(storedTag: nil, language: "en", script: "", country: "US"))
        XCTAssertEqual(.english, AppLanguage.resolve(storedTag: nil, language: "fr", script: "", country: "FR"))
    }

    func testEnglishPauseCopyMatchesTheExistingWording() {
        let text = AnchorCopy(language: .english)
        XCTAssertEqual(Copy.peak, text.peak)
        XCTAssertEqual(Copy.fade, text.fade)
        XCTAssertEqual(Copy.giveUp, text.giveUp)
        XCTAssertEqual(Copy.keepClosed, text.keepClosed)
        XCTAssertEqual(Copy.letItPass, text.letItPass)
        XCTAssertEqual(Copy.goBack, text.goBack)
        XCTAssertEqual(Copy.dayOf(4, "quiet evenings"), text.dayOf(4, "quiet evenings"))
        XCTAssertEqual("You let it pass.", text.outcomeHeadline(.yes))
        XCTAssertEqual("Not yet. That is all right.", text.outcomeHeadline(.no))
        XCTAssertEqual("Enter a site name or a domain, like abc or example.com.", text.hostReject(.empty))
        XCTAssertEqual("That doesn't look like a site name.", text.hostReject(.notADomain))
        XCTAssertEqual("Anchor watches domain names, not IP addresses.", text.hostReject(.ipAddress))
        XCTAssertEqual("That name is too long.", text.hostReject(.needsDomain))
        XCTAssertTrue(text.sitesIntro.contains("abc.ws"))
        XCTAssertTrue(text.sitesIntro.contains("every ending"))
        XCTAssertTrue(text.domainHint.contains("not reddit.ws"))
        XCTAssertTrue(text.limitsBody.contains("abc.ws"))
        XCTAssertTrue(text.blockerBody.contains("abc.ws"))
    }

    func testTraditionalChineseTranslatesThePauseWithoutOpeningTheSite() {
        let text = AnchorCopy(language: .traditionalChinese)
        XCTAssertNotEqual(Copy.keepClosed, text.keepClosed)
        XCTAssertEqual("這個感覺會升到頂點，然後過去。要讓網站保持關閉嗎？", text.keepClosed)
        XCTAssertEqual("讓它過去", text.letItPass)
        XCTAssertEqual("返回", text.goBack)
        XCTAssertEqual("你準備好放下了嗎？", text.giveUp)
        XCTAssertEqual("是", text.yes)
        XCTAssertEqual("否", text.no)
        XCTAssertEqual("你讓它過去了。", text.outcomeHeadline(.yes))
        XCTAssertEqual("還沒有。這也沒關係。", text.outcomeHeadline(.no))
        XCTAssertTrue(text.keepClosed.contains("關閉"))
        XCTAssertTrue(text.giveUpMeaning.contains("關閉"))
        XCTAssertTrue(text.siteStaysClosed.contains("關閉"))
        XCTAssertEqual("這是「quiet evenings」的第 4 天。", text.dayOf(4, "quiet evenings"))
        XCTAssertEqual("English", text.englishName)
        XCTAssertEqual("繁體中文", text.traditionalChineseName)
        XCTAssertEqual("語言", text.languageTitle)
        XCTAssertFalse(text.dayOf(4, "quiet evenings").contains("这"))
        XCTAssertTrue(text.sitesIntro.contains("abc.ws"))
        XCTAssertTrue(text.sitesIntro.contains("每一種結尾"))
        XCTAssertTrue(text.domainHint.contains("不符合 reddit.ws"))
        XCTAssertEqual("請輸入網站名稱或網域，例如 abc 或 example.com。", text.hostReject(.empty))
        XCTAssertEqual("這個名稱太長了。", text.hostReject(.needsDomain))
    }

    func testJourneyRestartIsSeparateFromThePauseYes() {
        let english = AnchorCopy(language: .english)
        let chinese = AnchorCopy(language: .traditionalChinese)
        XCTAssertNotEqual(Copy.giveUp, english.endJourneyTitle)
        XCTAssertNotEqual("你準備好放下了嗎？", chinese.endJourneyTitle)
        XCTAssertNotEqual(english.yes, english.endJourneyConfirm)
        XCTAssertNotEqual(english.no, english.endJourneyKeep)
        XCTAssertNotEqual(chinese.yes, chinese.endJourneyConfirm)
        XCTAssertNotEqual(chinese.no, chinese.endJourneyKeep)
        XCTAssertNotEqual(Copy.letItPass, english.endJourneyConfirm)
        XCTAssertNotEqual("讓它過去", chinese.endJourneyConfirm)
        XCTAssertTrue(english.endJourneyBody("quiet evenings").contains("day 1"))
        XCTAssertTrue(english.endJourneyBody("quiet evenings").contains("does not change"))
        XCTAssertTrue(chinese.endJourneyBody("quiet evenings").contains("第 1 天"))
        XCTAssertTrue(chinese.endJourneyKeep.contains("保護"))
        XCTAssertTrue(english.limitsBody.contains("Safari"))
        XCTAssertTrue(english.limitsBody.contains("does not use a VPN"))
        XCTAssertTrue(english.limitsBody.contains("Chrome"))
        XCTAssertTrue(chinese.limitsBody.contains("不使用 VPN"))
        XCTAssertTrue(chinese.limitsBody.contains("天數不會重設"))
        XCTAssertTrue(english.privacyBody.contains("does not upload"))
        XCTAssertTrue(chinese.privacyBody.contains("不上傳"))
        XCTAssertTrue(english.limitsBody.contains("not an App Store submission"))
        XCTAssertTrue(english.limitsBody.contains("paid Apple Developer account"))
        XCTAssertTrue(chinese.limitsBody.contains("不是 App Store 上架"))
    }

    func testTraditionalCopyDoesNotUseSimplifiedChinese() {
        let simplified = Array("这设为开关护网时间还没问题应该与从对会来说发现经书长东车电门国学习体过后吗点让实进样种将并着块择")
        for line in AnchorCopy(language: .traditionalChinese).auditLines() {
            XCTAssertFalse(line.isEmpty)
            for character in simplified {
                XCTAssertFalse(line.contains(character), "\(character) in \(line)")
            }
        }
        for line in AnchorCopy(language: .english).auditLines() {
            XCTAssertFalse(line.isEmpty)
        }
    }
}

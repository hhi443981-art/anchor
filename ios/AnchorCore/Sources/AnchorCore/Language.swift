import Foundation

/// The languages Anchor can show. Simplified Chinese is not one of them.
public enum AppLanguage: String, CaseIterable {
    case english = "en"
    case traditionalChinese = "zh-Hant"

    public static func fromTag(_ tag: String?) -> AppLanguage? {
        switch tag?.trimmingCharacters(in: .whitespacesAndNewlines) {
        case AppLanguage.english.rawValue, "en-US", "en-GB":
            return .english
        case AppLanguage.traditionalChinese.rawValue, "zh-TW", "zh-HK", "zh-MO":
            return .traditionalChinese
        default:
            return nil
        }
    }

    /// An empty stored tag follows the phone when that locale is Traditional Chinese,
    /// and uses English otherwise, including Simplified Chinese.
    public static func fromLocale(language: String, script: String, country: String) -> AppLanguage {
        if !language.caseInsensitiveCompare("zh").isEqual { return .english }
        if script.caseInsensitiveCompare("Hant").isEqual { return .traditionalChinese }
        if script.caseInsensitiveCompare("Hans").isEqual { return .english }
        switch country.uppercased() {
        case "TW", "HK", "MO":
            return .traditionalChinese
        default:
            return .english
        }
    }

    public static func resolve(storedTag: String?, language: String, script: String, country: String) -> AppLanguage {
        fromTag(storedTag) ?? fromLocale(language: language, script: script, country: country)
    }
}

private extension ComparisonResult {
    var isEqual: Bool { self == .orderedSame }
}

public struct AnchorCopy {
    public let language: AppLanguage

    public init(language: AppLanguage) {
        self.language = language
    }

    private func t(_ en: String, _ zh: String) -> String {
        switch language {
        case .traditionalChinese: return zh
        case .english: return en
        }
    }

    public var appName: String { "Anchor" }
    public var englishName: String { "English" }
    public var traditionalChineseName: String { "繁體中文" }

    public var back: String { t("Back", "返回") }
    public var edit: String { t("Edit", "編輯") }
    public var remove: String { t("Remove", "移除") }
    public var settings: String { t("Settings", "設定") }
    public var save: String { t("Save", "儲存") }
    public var done: String { t("Done", "完成") }
    public var continueLabel: String { t("Continue", "繼續") }
    public var yes: String { t("Yes", "是") }
    public var no: String { t("No", "否") }

    public var peak: String { t(Copy.peak, "這會在 5–20 分鐘內升到頂點，然後過去。") }
    public var fade: String { t(Copy.fade, "多數衝動若不被餵養，就會淡去。") }
    public var giveUp: String { t(Copy.giveUp, "你準備好放下了嗎？") }
    public var keepClosed: String { t(Copy.keepClosed, "這個感覺會升到頂點，然後過去。要讓網站保持關閉嗎？") }
    public var letItPass: String { t(Copy.letItPass, "讓它過去") }
    public var goBack: String { t(Copy.goBack, "返回") }
    public var giveUpMeaning: String {
        t("Give up this urge, and leave the site closed.", "放下這個衝動，並讓網站保持關閉。")
    }

    public func dayOf(_ day: Int, _ goal: String) -> String {
        t(Copy.dayOf(day, goal), "這是「\(goal)」的第 \(day) 天。")
    }

    public func stillDay(_ day: Int, _ goal: String) -> String {
        t("This is still day \(day) of \(goal).", "這仍是「\(goal)」的第 \(day) 天。")
    }

    public func outcomeHeadline(_ choice: GiveUpChoice) -> String {
        switch language {
        case .english:
            return giveUpOutcome(choice).headline
        case .traditionalChinese:
            switch choice {
            case .yes: return "你讓它過去了。"
            case .no: return "還沒有。這也沒關係。"
            }
        }
    }

    public var siteStaysClosed: String { t("The site stays closed.", "網站保持關閉。") }
    public var countUnchangedSiteClosed: String {
        t("Your count does not change, and the site stays closed.", "你的天數不會改變，網站也保持關閉。")
    }
    public var turnProtectionOffHint: String {
        t(
            "If you still want to open it, turn protection off on the home screen. Anchor asks first. Going ahead starts this journey again at day 1.",
            "如果你仍想打開它，可以在主畫面關閉保護。Anchor 會先詢問。若你繼續，這段旅程會從第 1 天重新開始。"
        )
    }
    public var practiceNotCounted: String {
        t("This was practice, so nothing was counted.", "這是練習，所以沒有計入任何東西。")
    }
    public var practiceBanner: String {
        t("Practice. Nothing is blocked, and this is not counted.", "這是練習。沒有封鎖任何網站，也不會計入。")
    }
    public var listedSiteFallback: String { t("a site you listed", "你列出的一個網站") }
    public var pauseHere: String { t("Pause here.", "在這裡暫停。") }

    public func pauseCatch(_ site: String) -> String {
        t(
            "\(site) is a site you asked Anchor to catch. You do not have to decide anything yet.",
            "\(site) 是你請 Anchor 留意的網站。你還不需要做任何決定。"
        )
    }

    public func stepOf(_ current: Int, _ total: Int) -> String {
        t("\(current) of \(total)", "第 \(current) 步，共 \(total) 步")
    }

    public var urgeQuestion: String { t("How strong is the urge?", "這個衝動有多強？") }
    public var urgeScale: String { t("1 is barely there. 10 is as strong as it gets.", "1 是幾乎沒有。10 是它最強的時候。") }
    public var breatheSlowly: String { t("Breathe slowly.", "慢慢呼吸。") }
    public var breatheGuide: String {
        t("In through the nose. Out a little longer than the inhale.", "用鼻子吸氣。吐氣比吸氣稍長一些。")
    }
    public var breatheIn: String { t("Breathe in", "吸氣") }
    public var breatheOut: String { t("Breathe out", "吐氣") }
    public var noticeSensations: String { t("Notice the sensations.", "留意身體的感覺。") }
    public var noticeBody: String {
        t(
            "Heat, tightness, restlessness, a pull toward the screen. You can notice them without acting.",
            "熱、緊繃、坐立不安、想靠近螢幕的拉力。你可以留意它們，而不採取行動。"
        )
    }
    public var bodyTitle: String { t("Something you can do with your body", "你可以讓身體做的事") }
    public var actionPushups: String {
        t("50–100 push-ups, squats, or burpees, until you are exhausted", "50–100 下伏地挺身、深蹲或波比跳，做到你感到疲憊")
    }
    public var actionShower: String { t("A cold shower", "冷水澡") }
    public var actionWalk: String { t("A run or a brisk walk outside", "到戶外跑步或快步走") }
    public var actionEnough: String {
        t("Any one of these is enough. You can also stay seated and continue.", "做其中一項就夠了。你也可以坐著，然後繼續。")
    }
    public var puzzleTitle: String { t("A short puzzle", "一個小謎題") }
    public var puzzleGuide: String { t("Tap the numbers from 1 to 9. Then the choice.", "依序點 1 到 9。然後是選擇。") }
    public var beginAgainFrom1: String { t("Begin again from 1.", "從 1 重新開始。") }
    public var thatsIt: String { t("That's it.", "好了。") }
    public var chooseNumber: String { t("Choose a number.", "先選一個數字。") }
    public var oneBreathFirst: String { t("One slow breath first.", "先慢慢呼吸一次。") }
    public var finishSequence: String { t("Finish the sequence when you can.", "可以的話，完成這個順序。") }
    public var backToAnchor: String { t("Back to Anchor", "回到 Anchor") }

    public func urgeStrength(_ number: Int) -> String { t("Urge strength \(number) of 10", "衝動強度 \(number)，滿分 10") }
    public func numberLabel(_ value: Int) -> String { t("Number \(value)", "數字 \(value)") }

    public var protection: String { t("Protection", "保護") }
    public var protectionOnBody: String {
        t(
            "Listed sites stay blocked in Safari. A name covers every ending, and a domain covers that domain and its subdomains. The pause is here in Anchor.",
            "列出的網站在 Safari 保持封鎖。名稱涵蓋每一種結尾，網域則涵蓋該網域和它的子網域。暫停在 Anchor 裡進行。"
        )
    }
    public var protectionOffBody: String {
        t(
            "Protection is off. Listed sites can open in Safari. The day count stays as it is.",
            "保護已關閉。列出的網站可以在 Safari 打開。天數維持原樣。"
        )
    }
    public var blockerTitle: String { t("Safari content blocker", "Safari 內容阻擋器") }
    public var blockerBody: String {
        t(
            "Turn on Anchor in Settings → Safari → Extensions. This blocks listed sites in Safari only. It does not block them in Chrome, Opera, or other browsers, and it does not block them in other apps. A name such as abc covers every ending, including abc.ws. A domain covers that domain and its subdomains only. iOS does not let Anchor draw over Safari or read another browser’s address bar. Anchor does not use a VPN.",
            "請到「設定 → Safari → 延伸功能」開啟 Anchor。這只在 Safari 封鎖列出的網站，不會在 Chrome、Opera 或其他瀏覽器，也不會在其他 App。名稱 abc 會涵蓋每一種結尾，包括 abc.ws。完整網域只涵蓋該網域和它的子網域。iOS 不讓 Anchor 畫在 Safari 上面，也沒有辦法讀取其他瀏覽器的網址列。Anchor 不使用 VPN。"
        )
    }
    public var blockerOffBanner: String {
        t(
            "iOS has the Anchor content blocker turned off. The day is unchanged, and the sites stay on your list. Turn it on under Settings → Safari → Extensions. Until then, Safari does not block these sites.",
            "iOS 已關閉 Anchor 內容阻擋器。天數沒有改變，列出的網站仍在清單上。請到「設定 → Safari → 延伸功能」再開啟。在那之前，Safari 不會封鎖這些網站。"
        )
    }
    public var openSettings: String { t("Open Settings", "開啟設定") }
    public var appGroupMissing: String {
        t(
            "This build has not shared the block list with the Safari extension yet. Sign the app and the extension with the app group in Xcode, then run it again.",
            "這個版本還沒有把封鎖清單交給 Safari 延伸功能。請在 Xcode 用同一個 App Group 簽署 App 和延伸功能，然後再執行一次。"
        )
    }

    public var noSitesYet: String { t("No sites yet", "還沒有網站") }
    public func siteCount(_ count: Int) -> String {
        switch language {
        case .traditionalChinese: return "\(count) 個網站"
        case .english: return count == 1 ? "\(count) site" : "\(count) sites"
        }
    }
    public var addSitesPrompt: String { t("Add the sites that tend to pull you in.", "加入那些容易把你拉進去的網站。") }
    public var editSites: String { t("Edit sites", "編輯網站") }
    public var practiceThePause: String { t("Practice the pause", "練習這段暫停") }

    public var tagline: String { t("For the moment a site pulls at you.", "為了那個網站拉住你的時刻。") }
    public var onboardingBody: String {
        t(
            "Name what you are staying with. Today becomes day 1. When protection is on, Safari blocks a site on your list. The pause itself is here in Anchor.",
            "為你想守住的事取一個名字。今天成為第 1 天。保護開啟時，Safari 會封鎖清單上的網站。暫停本身在 Anchor 裡。"
        )
    }
    public var nameTheGoal: String { t("Name the goal", "為目標取名") }
    public var goalPlaceholder: String { t("quiet evenings", "安靜的晚上") }
    public var beginDay1: String { t("Begin day 1", "開始第 1 天") }
    public var onboardingDisclaimer: String {
        t(
            "Anchor is a personal support tool. It is not a medical device, and it is not treatment.",
            "Anchor 是一個個人支持工具。它不是醫療器材，也不是治療。"
        )
    }

    public func shownAs(_ goal: String) -> String {
        let name = goal.isEmpty ? goalPlaceholder : goal
        return t("Shown as “\(Copy.dayOf(1, name))”", "會顯示為：\(dayOf(1, name))")
    }

    public var goal: String { t("Goal", "目標") }
    public func goalRenameNote(_ goal: String) -> String {
        let name = goal.isEmpty ? "…" : goal
        return t(
            "The day count stays. This only changes the name in “\(Copy.dayOf(1, name))”",
            "天數維持不變。這只會改變句子裡的名稱：\(dayOf(1, name))"
        )
    }
    public var saveName: String { t("Save name", "儲存名稱") }
    public var puzzle: String { t("Puzzle", "謎題") }
    public var puzzleBody: String {
        t(
            "A short number puzzle sits between the suggestions and the choice. On by default.",
            "一個短的數字謎題放在建議和選擇之間。預設是開啟的。"
        )
    }
    public var sites: String { t("Sites", "網站") }
    public var limitsTitle: String { t("What iOS can do", "iOS 能做到的範圍") }
    public var limitsBody: String {
        t(
            "While protection is on, the Safari content blocker blocks the sites you listed. A name with no ending, such as abc, covers every ending and its subdomains, including an unknown ending such as abc.ws. A full domain covers that domain and its subdomains only. You turn that blocker on in Settings → Safari → Extensions. It does not block Chrome, Opera, or other browsers, and it does not block other apps. iOS does not allow a pause drawn over Safari, and Anchor does not use a VPN. If iOS itself turns the content blocker off, the day is not reset. Installing this project on an iPhone needs a paid Apple Developer account. This is not an App Store submission.",
            "保護開啟時，Safari 內容阻擋器會封鎖你列出的網站。沒有結尾的名稱，例如 abc，會涵蓋每一種結尾和子網域，包括 abc.ws 這類不常見的結尾。完整網域只涵蓋該網域和它的子網域。請在「設定 → Safari → 延伸功能」開啟它。這不會封鎖 Chrome、Opera 或其他瀏覽器，也不會封鎖其他 App。iOS 不允許把暫停畫在 Safari 上面，Anchor 也不使用 VPN。如果 iOS 自己關閉內容阻擋器，天數不會重設。把這個專案裝到 iPhone 需要付費的 Apple Developer 帳號。這不是 App Store 上架。"
        )
    }
    public var privacyTitle: String { t("On this iPhone", "在這支 iPhone 上") }
    public var privacyBody: String {
        t(
            "The list, the goal, the day count, the language, and these settings stay on this iPhone. Anchor does not upload them. There is no account, no ad, and no analytics. Uninstalling deletes them. They are marked to stay out of iCloud backup. Content blocker rules are generated on the device from the list and are not sent to a server.",
            "清單、目標、天數、語言和這些設定都只留在這支 iPhone。Anchor 不上傳它們。沒有帳號、沒有廣告、也沒有分析。解除安裝會刪除它們。這些資料會被標成不納入 iCloud 備份。內容阻擋規則在裝置上從清單產生，不會送到伺服器。"
        )
    }
    public var dayCount: String { t("Day count", "天數") }
    public var dayCountBody: String {
        t(
            "The count moves forward with the calendar. A pause does not change it. Turning protection off on the home screen asks first, and going ahead starts day 1 from today. Starting day 1 from today here is the same reset, and you confirm it. It does not turn protection off. If iOS turns the Safari content blocker off, the day stays where it is.",
            "天數跟著日曆往前走。一段暫停不會改變它。在主畫面關閉保護時會先詢問，若你繼續，就會從今天開始第 1 天。在這裡從今天開始第 1 天也是同樣的重設，而且你要先確認。它不會自己關閉保護。如果 iOS 自己關閉內容阻擋器，天數會留在原地。"
        )
    }
    public var endJourneyTitle: String { t("Start this journey again?", "要讓這段旅程重新開始嗎？") }
    public func endJourneyBody(_ goal: String) -> String {
        t(
            "Turning protection off lets this journey go and starts it again. Today becomes day 1 of \(goal). Listed sites can open again. If you keep protection on, the day does not change and listed sites stay blocked.",
            "關閉保護會讓這段旅程告一段落，並重新開始。今天會成為「\(goal)」的第 1 天。列出的網站可以再次打開。若保持保護開啟，天數不會改變，列出的網站也繼續被封鎖。"
        )
    }
    public var endJourneyConfirm: String { t("Begin again at day 1", "從第 1 天重新開始") }
    public var endJourneyKeep: String { t("Keep protection on", "保持保護開啟") }
    public var startDay1FromToday: String { t("Start day 1 from today", "從今天開始第 1 天") }
    public var settingsDisclaimer: String {
        t("Anchor is not a medical device, and it is not treatment.", "Anchor 不是醫療器材，也不是治療。")
    }
    public var startDay1Question: String { t("Start day 1 from today?", "要從今天開始第 1 天嗎？") }
    public func resetBody(_ goal: String) -> String {
        t(
            "Today becomes day 1 of \(goal). The days already counted stay in the past. This is not tied to a pause. Protection stays as it is.",
            "今天會成為「\(goal)」的第 1 天。已經數過的日子留在過去。這和一段暫停無關。保護維持原樣。"
        )
    }
    public var startDay1: String { t("Start day 1", "開始第 1 天") }
    public var keepMyDays: String { t("Keep my days", "保留我的天數") }
    public var languageTitle: String { t("Language", "語言") }
    public var languageBody: String {
        t(
            "Choose English or 繁體中文. Anchor saves the choice on this iPhone and uses it even when the system language is different.",
            "選擇 English 或繁體中文。Anchor 會把這個選擇存在這支 iPhone 上，即使系統語言不同也使用它。"
        )
    }

    public var sitesIntro: String {
        t(
            "A name or a domain, or a link you paste. A name such as abc blocks every ending, including abc.com, abc.ws, and www.abc.com. A domain such as reddit.com blocks that domain and its subdomains only.",
            "可以是名稱或網域，也可以貼上連結。名稱 abc 會封鎖每一種結尾，包括 abc.com、abc.ws 和 www.abc.com。網域 reddit.com 只封鎖該網域和它的子網域。"
        )
    }
    public var noSitesYetAdd: String {
        t("No sites yet. Add one you want Anchor to notice.", "還沒有網站。加入一個你想讓 Anchor 留意的。")
    }
    public func removeContentDescription(_ host: String) -> String { t("Remove \(host)", "移除 \(host)") }
    public var addASite: String { t("Add a site", "新增網站") }
    public var editSite: String { t("Edit site", "編輯網站") }
    public func removeQuestion(_ host: String) -> String { t("Remove \(host)?", "要移除 \(host) 嗎？") }
    public var stopWatching: String { t("Anchor will stop watching it.", "Anchor 會停止留意它。") }
    public var domain: String { t("Site", "網站") }
    public var domainExample: String { "abc" }
    public var domainHint: String {
        t(
            "abc matches abc.ws and www.abc.com. reddit.com matches www.reddit.com, not reddit.ws.",
            "abc 符合 abc.ws 和 www.abc.com。reddit.com 符合 www.reddit.com，不符合 reddit.ws。"
        )
    }
    public var duplicateSite: String { t("That's already on the list.", "清單裡已經有這個了。") }

    public func hostReject(_ reason: HostReject) -> String {
        switch reason {
        case .empty:
            return t("Enter a site name or a domain, like abc or example.com.", "請輸入網站名稱或網域，例如 abc 或 example.com。")
        case .notADomain:
            return t("That doesn't look like a site name.", "這看起來不像網站名稱。")
        case .ipAddress:
            return t("Anchor watches domain names, not IP addresses.", "Anchor 留意的是網域名稱，不是 IP 位址。")
        case .needsDomain:
            return t("That name is too long.", "這個名稱太長了。")
        }
    }

    public func auditLines() -> [String] {
        [
            appName, back, edit, remove, settings, yes, no, peak, fade, giveUp, keepClosed, letItPass, goBack,
            giveUpMeaning, dayOf(4, "quiet evenings"), stillDay(4, "quiet evenings"),
            outcomeHeadline(.yes), outcomeHeadline(.no),
            siteStaysClosed, countUnchangedSiteClosed, turnProtectionOffHint, practiceBanner,
            pauseCatch(listedSiteFallback), urgeQuestion, breatheSlowly, noticeBody, bodyTitle,
            actionPushups, puzzleGuide, beginAgainFrom1, thatsIt, backToAnchor,
            protectionOnBody, protectionOffBody, blockerTitle, blockerBody, blockerOffBanner,
            tagline, onboardingBody, shownAs(""), goalRenameNote(""), languageTitle, languageBody,
            settingsDisclaimer, onboardingDisclaimer, resetBody("quiet evenings"),
            endJourneyTitle, endJourneyBody("quiet evenings"), endJourneyConfirm, endJourneyKeep,
            sitesIntro, domain, domainHint, duplicateSite, hostReject(.empty), hostReject(.notADomain),
            hostReject(.ipAddress), hostReject(.needsDomain),
            startDay1FromToday, keepMyDays, dayCountBody, limitsBody, privacyBody,
        ]
    }
}

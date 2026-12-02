package com.developer.anchor.domain

class UiText(val language: AppLanguage) {
    private fun t(en: String, zh: String): String = when (language) {
        AppLanguage.TraditionalChinese -> zh
        AppLanguage.English -> en
    }

    val appName get() = "Anchor"
    val englishName get() = "English"
    val traditionalChineseName get() = "繁體中文"

    val back get() = t("Back", "返回")
    val settings get() = t("Settings", "設定")
    val on get() = t("On", "開")
    val off get() = t("Off", "關")
    val allow get() = t("Allow", "允許")
    val open get() = t("Open", "開啟")
    val save get() = t("Save", "儲存")
    val cancel get() = t("Cancel", "取消")
    val keep get() = t("Keep", "保留")
    val remove get() = t("Remove", "移除")
    val edit get() = t("Edit", "編輯")
    val done get() = t("Done", "完成")
    val continueLabel get() = t("Continue", "繼續")
    val yes get() = t("Yes", "是")
    val no get() = t("No", "否")

    val peak get() = t(Copy.PEAK, "這會在 5–20 分鐘內升到頂點，然後過去。")
    val fade get() = t(Copy.FADE, "多數衝動若不被餵養，就會淡去。")
    val giveUp get() = t(Copy.GIVE_UP, "你準備好放下了嗎？")
    val keepClosed get() = t(Copy.KEEP_CLOSED, "這個感覺會升到頂點，然後過去。要讓網站保持關閉嗎？")
    val letItPass get() = t(Copy.LET_IT_PASS, "讓它過去")
    val goBack get() = t(Copy.GO_BACK, "返回")
    val giveUpMeaning get() = t(
        "Give up this urge, and leave the site closed.",
        "放下這個衝動，並讓網站保持關閉。",
    )

    fun dayOf(day: Int, goal: String) = t(Copy.dayOf(day, goal), "這是「$goal」的第 $day 天。")

    fun stillDay(day: Int, goal: String) = t(
        "This is still day $day of $goal.",
        "這仍是「$goal」的第 $day 天。",
    )

    fun outcomeHeadline(choice: GiveUpChoice) = t(
        giveUpOutcome(choice).headline,
        when (choice) {
            GiveUpChoice.Yes -> "你讓它過去了。"
            GiveUpChoice.No -> "還沒有。這也沒關係。"
        },
    )

    val siteStaysClosed get() = t("The site stays closed.", "網站保持關閉。")
    val countUnchangedSiteClosed get() = t(
        "Your count does not change, and the site stays closed.",
        "你的天數不會改變，網站也保持關閉。",
    )
    val turnProtectionOffHint get() = t(
        "If you still want to open it, turn protection off on the home screen. Anchor asks first. Going ahead starts this journey again at day 1.",
        "如果你仍想打開它，可以在主畫面關閉保護。Anchor 會先詢問。若你繼續，這段旅程會從第 1 天重新開始。",
    )
    val practiceNotCounted get() = t(
        "This was practice, so nothing was counted.",
        "這是練習，所以沒有計入任何東西。",
    )
    val practiceBanner get() = t(
        "Practice. Nothing is blocked, and this is not counted.",
        "這是練習。沒有封鎖任何網站，也不會計入。",
    )
    val listedSiteFallback get() = t("a site you listed", "你列出的一個網站")
    val pauseHere get() = t("Pause here.", "在這裡暫停。")

    fun pauseCatch(site: String) = t(
        "$site is a site you asked Anchor to catch. You do not have to decide anything yet.",
        "$site 是你請 Anchor 留意的網站。你還不需要做任何決定。",
    )

    fun stepOf(current: Int, total: Int) = t("$current of $total", "第 $current 步，共 $total 步")

    val urgeQuestion get() = t("How strong is the urge?", "這個衝動有多強？")
    val urgeScale get() = t("1 is barely there. 10 is as strong as it gets.", "1 是幾乎沒有。10 是它最強的時候。")
    val breatheSlowly get() = t("Breathe slowly.", "慢慢呼吸。")
    val breatheGuide get() = t(
        "In through the nose. Out a little longer than the inhale.",
        "用鼻子吸氣。吐氣比吸氣稍長一些。",
    )
    val breatheIn get() = t("Breathe in", "吸氣")
    val breatheOut get() = t("Breathe out", "吐氣")
    val noticeSensations get() = t("Notice the sensations.", "留意身體的感覺。")
    val noticeBody get() = t(
        "Heat, tightness, restlessness, a pull toward the screen. You can notice them without acting.",
        "熱、緊繃、坐立不安、想靠近螢幕的拉力。你可以留意它們，而不採取行動。",
    )
    val bodyTitle get() = t("Something you can do with your body", "你可以讓身體做的事")
    val actionPushups get() = t(
        "50–100 push-ups, squats, or burpees, until you are exhausted",
        "50–100 下伏地挺身、深蹲或波比跳，做到你感到疲憊",
    )
    val actionShower get() = t("A cold shower", "冷水澡")
    val actionWalk get() = t("A run or a brisk walk outside", "到戶外跑步或快步走")
    val actionEnough get() = t(
        "Any one of these is enough. You can also stay seated and continue.",
        "做其中一項就夠了。你也可以坐著，然後繼續。",
    )
    val puzzleTitle get() = t("A short puzzle", "一個小謎題")
    val puzzleGuide get() = t("Tap the numbers from 1 to 9. Then the choice.", "依序點 1 到 9。然後是選擇。")
    val beginAgainFrom1 get() = t("Begin again from 1.", "從 1 重新開始。")
    val thatsIt get() = t("That's it.", "好了。")
    val chooseNumber get() = t("Choose a number.", "先選一個數字。")
    val oneBreathFirst get() = t("One slow breath first.", "先慢慢呼吸一次。")
    val finishSequence get() = t("Finish the sequence when you can.", "可以的話，完成這個順序。")
    val backToAnchor get() = t("Back to Anchor", "回到 Anchor")

    fun urgeStrength(number: Int) = t("Urge strength $number of 10", "衝動強度 $number，滿分 10")
    fun numberLabel(value: Int) = t("Number $value", "數字 $value")

    fun pauses(count: Int): String = when (language) {
        AppLanguage.TraditionalChinese -> "Anchor 曾與你暫停 $count 次。"
        AppLanguage.English -> if (count == 1) {
            "Anchor has paused with you once."
        } else {
            "Anchor has paused with you $count times."
        }
    }

    val protection get() = t("Protection", "保護")
    val protectionOnBody get() = t(
        "Anchor can step in. A listed name does not resolve under any ending, and a listed domain does not resolve for that domain or its subdomains.",
        "Anchor 可以介入。列出的名稱在任何結尾下都不會解析，列出的網域也不會在該網域或它的子網域下解析。",
    )
    val protectionOffBody get() = t(
        "Protection is off. Listed sites open as usual.",
        "保護已關閉。列出的網站會照常打開。",
    )
    val soPauseCanAppear get() = t("So the pause can appear", "讓暫停可以出現")
    val browserAccess get() = t("Browser access", "瀏覽器存取")
    val browserAccessHomeBody get() = t(
        "On Android 13 and newer, open Anchor's app info, use the menu, and allow restricted settings. Then turn Anchor on under Accessibility. Anchor reads only the address bar.",
        "在 Android 13 和更新的版本，打開 Anchor 的應用程式資訊，使用選單，並允許受限制的設定。然後在無障礙中開啟 Anchor。Anchor 只讀取網址列。",
    )
    val appInfo get() = t("App info", "應用程式資訊")
    val accessibility get() = t("Accessibility", "無障礙")
    val appearOverOtherApps get() = t("Appear over other apps", "顯示在其他應用程式上層")
    val appearOverBody get() = t(
        "This lets the pause open on top of the browser. Android allows that only after you grant it.",
        "這讓暫停可以開在瀏覽器上面。Android 只在你允許之後才會這樣做。",
    )
    val pauseWillNotAppearTitle get() = t("The pause will not appear", "暫停不會出現")
    val pauseWillNotAppearBody get() = t(
        "Show on top is off. Anchor can still block listed sites. The pause window needs permission to appear over other apps. You can allow that whenever you want.",
        "「顯示在其他應用程式上層」目前是關閉的。Anchor 仍可以封鎖列出的網站。暫停視窗需要出現在其他應用程式上層的權限。你可以在想允許的時候再開啟。",
    )
    val notifications get() = t("Notifications", "通知")
    val notificationsHomeBody get() = t(
        "If the pause screen cannot open, Anchor can still reach you with a notification.",
        "如果暫停畫面無法打開，Anchor 仍可以用通知找到你。",
    )
    val privateDnsOnTitle get() = t("Private DNS is on", "私人 DNS 已開啟")
    val privateDnsHomeBody get() = t(
        "Android may hide site names from the DNS filter. The browser pause still works. Set Private DNS to Off for the filter to see ordinary lookups.",
        "Android 可能讓 DNS 過濾看不到網站名稱。瀏覽器裡的暫停仍然有用。把私人 DNS 設為關閉，過濾才能看到一般的查詢。",
    )
    val privateDns get() = t("Private DNS", "私人 DNS")
    val noSitesYet get() = t("No sites yet", "還沒有網站")

    fun siteCount(count: Int) = when (language) {
        AppLanguage.TraditionalChinese -> "$count 個網站"
        AppLanguage.English -> if (count == 1) "$count site" else "$count sites"
    }

    val addSitesPrompt get() = t("Add the sites that tend to pull you in.", "加入那些容易把你拉進去的網站。")
    val editSites get() = t("Edit sites", "編輯網站")
    val practiceThePause get() = t("Practice the pause", "練習這段暫停")

    fun vpnNotice(code: String) = when (code) {
        VpnNotice.REVOKED -> t("The system turned the DNS filter off.", "系統已關閉 DNS 過濾。")
        VpnNotice.PERMISSION -> t("Anchor does not have VPN permission yet.", "Anchor 還沒有 VPN 權限。")
        else -> t(
            "The DNS filter didn't start. Another VPN may be on.",
            "DNS 過濾沒有啟動。可能有另一個 VPN 正在使用。",
        )
    }

    val tagline get() = t("For the moment a site pulls at you.", "為了那個網站拉住你的時刻。")
    val onboardingBody get() = t(
        "Name what you are staying with. Today becomes day 1. When you reach a site on your list, Anchor pauses with you.",
        "為你想守住的事取一個名字。今天成為第 1 天。當你前往清單上的網站時，Anchor 會與你一起暫停。",
    )
    val nameTheGoal get() = t("Name the goal", "為目標取名")
    val goalPlaceholder get() = t("quiet evenings", "安靜的晚上")
    val beginDay1 get() = t("Begin day 1", "開始第 1 天")
    val onboardingDisclaimer get() = t(
        "Anchor is a personal support tool. It is not a medical device, and it is not treatment.",
        "Anchor 是一個個人支持工具。它不是醫療器材，也不是治療。",
    )
    val anchorMarkDescription get() = "Anchor"

    fun shownAs(goal: String): String {
        val name = goal.ifBlank { goalPlaceholder }
        return t("Shown as “${Copy.dayOf(1, name)}”", "會顯示為：${dayOf(1, name)}")
    }

    val goal get() = t("Goal", "目標")

    fun goalRenameNote(goal: String): String {
        val name = goal.ifBlank { "…" }
        return t(
            "The day count stays. This only changes the name in “${Copy.dayOf(1, name)}”",
            "天數維持不變。這只會改變句子裡的名稱：${dayOf(1, name)}",
        )
    }

    val saveName get() = t("Save name", "儲存名稱")
    val puzzle get() = t("Puzzle", "謎題")
    val puzzleBody get() = t(
        "A short number puzzle sits between the suggestions and the choice. On by default.",
        "一個短的數字謎題放在建議和選擇之間。預設是開啟的。",
    )
    val sites get() = t("Sites", "網站")
    val noneYet get() = t("None yet", "還沒有")
    val permissions get() = t("Permissions", "權限")
    val permissionsBody get() = t(
        "Anchor stays on this phone. The address bar is read only to notice sites you listed.",
        "Anchor 留在這支手機上。讀取網址列只是為了留意你列出的網站。",
    )
    val browserAccessSettingsBody get() = t(
        "Restricted settings, then Accessibility",
        "先允許受限制的設定，再到無障礙",
    )
    val openAccessibility get() = t("Open Accessibility", "開啟無障礙設定")
    val appearOverApps get() = t("Appear over apps", "顯示在其他應用程式上層")
    val appearOverAppsBody get() = t(
        "Needed so the pause can cover the browser",
        "需要它，暫停才能蓋住瀏覽器",
    )
    val appearOverAppsOffBody get() = t(
        "This is off, so the pause will not appear. Listed sites can still be blocked.",
        "這是關閉的，所以暫停不會出現。列出的網站仍可以被封鎖。",
    )
    val notificationsSettingsBody get() = t(
        "A tap still opens the pause if the screen cannot",
        "如果畫面打不開，點一下通知仍會打開暫停",
    )
    val fullScreenNotification get() = t("Full-screen notification", "全螢幕通知")
    val fullScreenBody get() = t(
        "Optional backup on Android 14 and newer",
        "在 Android 14 和更新的版本，這是可選的備用方式",
    )
    val dnsFilter get() = t("DNS filter", "DNS 過濾")
    val dnsFilterBody get() = t(
        "Turn it on from the home screen. Private DNS must be Off, and a browser's own secure DNS can bypass it.",
        "從主畫面開啟。私人 DNS 必須關閉，瀏覽器自己的安全 DNS 仍可能繞過它。",
    )
    val appInfoAndBattery get() = t("App info and battery", "應用程式資訊與電池")
    val batteryBody get() = t(
        "If the phone stops Anchor, set Battery to Unrestricted.",
        "如果手機關閉了 Anchor，把電池設為無限制。",
    )
    val dayCount get() = t("Day count", "天數")
    val dayCountBody get() = t(
        "The count moves forward with the calendar. A pause does not change it. Turning protection off on the home screen asks first, and going ahead starts day 1 from today. Starting day 1 from today here is the same reset, and you confirm it.",
        "天數跟著日曆往前走。一段暫停不會改變它。在主畫面關閉保護時會先詢問，若你繼續，就會從今天開始第 1 天。在這裡從今天開始第 1 天也是同樣的重設，而且你要先確認。",
    )
    val endJourneyTitle get() = t("Start this journey again?", "要讓這段旅程重新開始嗎？")

    fun endJourneyBody(goal: String) = t(
        "Turning protection off lets this journey go and starts it again. Today becomes day 1 of $goal. Listed sites can open again. If you keep protection on, the day does not change and listed sites stay blocked.",
        "關閉保護會讓這段旅程告一段落，並重新開始。今天會成為「$goal」的第 1 天。列出的網站可以再次打開。若保持保護開啟，天數不會改變，列出的網站也繼續被封鎖。",
    )

    val endJourneyConfirm get() = t("Begin again at day 1", "從第 1 天重新開始")
    val endJourneyKeep get() = t("Keep protection on", "保持保護開啟")
    val startDay1FromToday get() = t("Start day 1 from today", "從今天開始第 1 天")
    val settingsDisclaimer get() = t(
        "Anchor is not a medical device, and it is not treatment.",
        "Anchor 不是醫療器材，也不是治療。",
    )
    val startDay1Question get() = t("Start day 1 from today?", "要從今天開始第 1 天嗎？")

    fun resetBody(goal: String) = t(
        "Today becomes day 1 of $goal. The days already counted stay in the past. This is not tied to a pause.",
        "今天會成為「$goal」的第 1 天。已經數過的日子留在過去。這和一段暫停無關。",
    )

    val startDay1 get() = t("Start day 1", "開始第 1 天")
    val keepMyDays get() = t("Keep my days", "保留我的天數")
    val languageTitle get() = t("Language", "語言")
    val languageBody get() = t(
        "Choose English or 繁體中文. Anchor saves the choice on this phone and uses it even when the system language is different.",
        "選擇 English 或繁體中文。Anchor 會把這個選擇存在這支手機上，即使系統語言不同也使用它。",
    )

    val updates get() = t("Updates", "更新")
    val updatesBody get() = t(
        "Anchor can look on its public releases for a newer version. Nothing is installed unless you choose it.",
        "Anchor 可以在公開的版本頁查看有沒有較新的版本。除非你選擇，否則不會安裝任何東西。",
    )
    val checkForUpdate get() = t("Check for an update", "檢查更新")
    val checkingForUpdate get() = t("Checking…", "正在檢查…")
    val upToDate get() = t("Anchor is up to date.", "Anchor 已是最新版本。")

    fun updateAvailable(version: String) = if (version.isBlank()) {
        t("A newer version is available.", "有較新的版本可用。")
    } else {
        t("A newer version is available ($version).", "有較新的版本可用（$version）。")
    }

    val downloadAndInstall get() = t("Download and install", "下載並安裝")
    val downloadingUpdate get() = t("Downloading…", "正在下載…")
    val installHandedOff get() = t(
        "Android is asking to install it. If you decline, nothing changes.",
        "Android 正在詢問是否安裝。如果你拒絕，不會有任何改變。",
    )
    val allowInstalls get() = t("Allow installs from Anchor", "允許從 Anchor 安裝")
    val allowInstallsBody get() = t(
        "Android needs permission to install this update. If you decline, Anchor stays as it is.",
        "Android 需要權限才能安裝這個更新。如果你拒絕，Anchor 會維持現狀。",
    )
    val installUpdate get() = t("Install", "安裝")
    val noReleaseYet get() = t(
        "No release to install yet. Anchor stays as it is.",
        "目前還沒有可安裝的版本。Anchor 維持現狀。",
    )
    val updateCheckFailed get() = t(
        "Couldn't check for an update. Anchor stays as it is.",
        "無法檢查更新。Anchor 維持現狀。",
    )
    val updateDownloadFailed get() = t(
        "Couldn't download the update. Anchor stays as it is.",
        "無法下載更新。Anchor 維持現狀。",
    )
    val updateNotInstallable get() = t(
        "That release can't replace this install. Anchor stays as it is.",
        "這個版本無法取代目前的安裝。Anchor 維持現狀。",
    )
    val updateInstallFailed get() = t(
        "Couldn't open the installer. Anchor stays as it is.",
        "無法打開安裝程式。Anchor 維持現狀。",
    )

    val sitesIntro get() = t(
        "A name or a domain, or a link you paste. A name such as abc blocks every ending, including abc.com, abc.ws, and www.abc.com. A domain such as reddit.com blocks that domain and its subdomains only.",
        "可以是名稱或網域，也可以貼上連結。名稱 abc 會封鎖每一種結尾，包括 abc.com、abc.ws 和 www.abc.com。網域 reddit.com 只封鎖該網域和它的子網域。",
    )
    val noSitesYetAdd get() = t(
        "No sites yet. Add one you want Anchor to notice.",
        "還沒有網站。加入一個你想讓 Anchor 留意的。",
    )

    fun removeContentDescription(host: String) = t("Remove $host", "移除 $host")
    val addASite get() = t("Add a site", "新增網站")
    val editSite get() = t("Edit site", "編輯網站")

    fun removeQuestion(host: String) = t("Remove $host?", "要移除 $host 嗎？")
    val stopWatching get() = t("Anchor will stop watching it.", "Anchor 會停止留意它。")
    val domain get() = t("Site", "網站")
    val domainExample get() = "abc"
    val domainHint get() = t(
        "abc matches abc.ws and www.abc.com. reddit.com matches www.reddit.com, not reddit.ws.",
        "abc 符合 abc.ws 和 www.abc.com。reddit.com 符合 www.reddit.com，不符合 reddit.ws。",
    )
    val duplicateSite get() = t("That's already on the list.", "清單裡已經有這個了。")

    fun hostReject(reason: HostReject) = when (reason) {
        HostReject.Empty -> t(
            "Enter a site name or a domain, like abc or example.com.",
            "請輸入網站名稱或網域，例如 abc 或 example.com。",
        )
        HostReject.NotADomain -> t("That doesn't look like a site name.", "這看起來不像網站名稱。")
        HostReject.IpAddress -> t(
            "Anchor watches domain names, not IP addresses.",
            "Anchor 留意的是網域名稱，不是 IP 位址。",
        )
        HostReject.NeedsDomain -> t("That name is too long.", "這個名稱太長了。")
    }

    val protectionChannel get() = t("Protection", "保護")
    val protectionChannelDesc get() = t(
        "Shows while Anchor is filtering sites you chose.",
        "在 Anchor 過濾你選的網站時顯示。",
    )
    val interventionChannel get() = t("Pause", "暫停")
    val interventionChannelDesc get() = t(
        "Appears when you reach a site on your list.",
        "當你前往清單上的網站時出現。",
    )
    val protectionNotificationTitle get() = t("Anchor is on", "Anchor 已開啟")
    val protectionNotificationText get() = t("Watching the sites you listed.", "正在留意你列出的網站。")
    val interventionNotificationTitle get() = "Anchor"

    fun interventionNotificationText(host: String) = t(
        "$host is on your list. Tap to pause with it.",
        "$host 在你的清單上。點一下，和它一起暫停。",
    )

    val turnOff get() = t("Turn off", "關閉")
    val restartNotificationTitle get() = t("Turn Anchor’s filter back on", "請把 Anchor 的過濾重新打開")
    val restartNotificationText get() = t(
        "Android didn’t start it after restart. Tap to open Anchor.",
        "Android 在重新啟動後沒有把它打開。點一下以開啟 Anchor。",
    )

    fun auditLines(): List<String> = listOf(
        appName, back, settings, yes, no, peak, fade, giveUp, keepClosed, letItPass, goBack,
        giveUpMeaning, dayOf(4, "quiet evenings"), stillDay(4, "quiet evenings"),
        outcomeHeadline(GiveUpChoice.Yes), outcomeHeadline(GiveUpChoice.No),
        siteStaysClosed, countUnchangedSiteClosed, turnProtectionOffHint, practiceBanner,
        pauseCatch(listedSiteFallback), urgeQuestion, breatheSlowly, noticeBody, bodyTitle,
        actionPushups, puzzleGuide, beginAgainFrom1, thatsIt, backToAnchor,
        pauses(1), pauses(3), protectionOnBody, protectionOffBody, browserAccessHomeBody,
        pauseWillNotAppearTitle, pauseWillNotAppearBody, appearOverAppsOffBody,
        vpnNotice(VpnNotice.REVOKED), vpnNotice(VpnNotice.PERMISSION), vpnNotice(VpnNotice.OTHER_VPN),
        tagline, onboardingBody, shownAs(""), goalRenameNote(""), languageTitle, languageBody,
        settingsDisclaimer, onboardingDisclaimer, resetBody("quiet evenings"),
        endJourneyTitle, endJourneyBody("quiet evenings"), endJourneyConfirm, endJourneyKeep,
        sitesIntro, domain, domainHint, duplicateSite, hostReject(HostReject.Empty), hostReject(HostReject.NotADomain),
        hostReject(HostReject.IpAddress), hostReject(HostReject.NeedsDomain),
        protectionNotificationTitle, protectionNotificationText,
        interventionNotificationText("example.com"), restartNotificationTitle, restartNotificationText,
        startDay1FromToday, keepMyDays, dayCountBody,
        updates, updatesBody, checkForUpdate, checkingForUpdate, upToDate, updateAvailable("1.0.1"),
        downloadAndInstall, downloadingUpdate, installHandedOff, allowInstalls, allowInstallsBody,
        installUpdate, noReleaseYet, updateCheckFailed, updateDownloadFailed, updateNotInstallable,
        updateInstallFailed,
    )
}

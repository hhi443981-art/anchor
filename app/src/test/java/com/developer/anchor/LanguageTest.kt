package com.developer.anchor

import com.developer.anchor.domain.AppLanguage
import com.developer.anchor.domain.Copy
import com.developer.anchor.domain.GiveUpChoice
import com.developer.anchor.domain.HostReject
import com.developer.anchor.domain.UiText
import com.developer.anchor.domain.VpnNotice
import com.developer.anchor.domain.giveUpOutcome
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LanguageTest {
    @Test
    fun savedLanguageOverridesTheSystemLocale() {
        assertEquals(AppLanguage.English, AppLanguage.resolve("en", "zh", "Hant", "TW"))
        assertEquals(AppLanguage.TraditionalChinese, AppLanguage.resolve("zh-Hant", "en", "", "US"))
        assertEquals(AppLanguage.TraditionalChinese, AppLanguage.resolve("zh-TW", "en", "", "US"))
        assertEquals(AppLanguage.TraditionalChinese, AppLanguage.resolve("zh-HK", "fr", "", "FR"))
        assertEquals(AppLanguage.English, AppLanguage.resolve("nope", "en", "", "US"))
        assertEquals(AppLanguage.English, AppLanguage.resolve("", "en", "", "US"))
    }

    @Test
    fun anUnsetChoiceFollowsTraditionalChineseAndOtherwiseEnglish() {
        assertEquals(AppLanguage.TraditionalChinese, AppLanguage.resolve(null, "zh", "Hant", ""))
        assertEquals(AppLanguage.TraditionalChinese, AppLanguage.resolve(null, "zh", "", "TW"))
        assertEquals(AppLanguage.TraditionalChinese, AppLanguage.resolve(null, "zh", "", "HK"))
        assertEquals(AppLanguage.TraditionalChinese, AppLanguage.resolve(null, "zh", "", "MO"))
        assertEquals(AppLanguage.English, AppLanguage.resolve(null, "zh", "Hans", "TW"))
        assertEquals(AppLanguage.English, AppLanguage.resolve(null, "zh", "Hans", "CN"))
        assertEquals(AppLanguage.English, AppLanguage.resolve(null, "zh", "", "CN"))
        assertEquals(AppLanguage.English, AppLanguage.resolve(null, "en", "", "US"))
        assertEquals(AppLanguage.English, AppLanguage.resolve(null, "fr", "", "FR"))
    }

    @Test
    fun englishPauseCopyMatchesTheExistingWording() {
        val text = UiText(AppLanguage.English)
        assertEquals(Copy.PEAK, text.peak)
        assertEquals(Copy.FADE, text.fade)
        assertEquals(Copy.GIVE_UP, text.giveUp)
        assertEquals(Copy.KEEP_CLOSED, text.keepClosed)
        assertEquals(Copy.LET_IT_PASS, text.letItPass)
        assertEquals(Copy.GO_BACK, text.goBack)
        assertEquals(Copy.dayOf(4, "quiet evenings"), text.dayOf(4, "quiet evenings"))
        assertEquals(giveUpOutcome(GiveUpChoice.Yes).headline, text.outcomeHeadline(GiveUpChoice.Yes))
        assertEquals(giveUpOutcome(GiveUpChoice.No).headline, text.outcomeHeadline(GiveUpChoice.No))
        assertEquals("You let it pass.", text.outcomeHeadline(GiveUpChoice.Yes))
        assertEquals("Not yet. That is all right.", text.outcomeHeadline(GiveUpChoice.No))
        assertEquals("Enter a site name or a domain, like abc or example.com.", text.hostReject(HostReject.Empty))
        assertEquals("That doesn't look like a site name.", text.hostReject(HostReject.NotADomain))
        assertEquals("Anchor watches domain names, not IP addresses.", text.hostReject(HostReject.IpAddress))
        assertEquals("That name is too long.", text.hostReject(HostReject.NeedsDomain))
        assertTrue(text.sitesIntro.contains("abc.ws"))
        assertTrue(text.sitesIntro.contains("every ending"))
        assertTrue(text.sitesIntro.contains("subdomains only"))
        assertTrue(text.domainHint.contains("abc.ws"))
        assertTrue(text.domainHint.contains("not reddit.ws"))
        assertEquals("The system turned the DNS filter off.", text.vpnNotice(VpnNotice.REVOKED))
        assertEquals("Anchor does not have VPN permission yet.", text.vpnNotice(VpnNotice.PERMISSION))
        assertEquals(
            "The DNS filter didn't start. Another VPN may be on.",
            text.vpnNotice(VpnNotice.OTHER_VPN),
        )
    }

    @Test
    fun traditionalChineseTranslatesThePauseWithoutOpeningTheSite() {
        val text = UiText(AppLanguage.TraditionalChinese)
        assertNotEquals(Copy.KEEP_CLOSED, text.keepClosed)
        assertNotEquals(Copy.GIVE_UP, text.giveUp)
        assertNotEquals(Copy.LET_IT_PASS, text.letItPass)
        assertNotEquals(Copy.GO_BACK, text.goBack)
        assertEquals("這個感覺會升到頂點，然後過去。要讓網站保持關閉嗎？", text.keepClosed)
        assertEquals("讓它過去", text.letItPass)
        assertEquals("返回", text.goBack)
        assertEquals("你準備好放下了嗎？", text.giveUp)
        assertEquals("是", text.yes)
        assertEquals("否", text.no)
        assertEquals("你讓它過去了。", text.outcomeHeadline(GiveUpChoice.Yes))
        assertEquals("還沒有。這也沒關係。", text.outcomeHeadline(GiveUpChoice.No))
        assertTrue(text.keepClosed.contains("關閉"))
        assertTrue(text.giveUpMeaning.contains("關閉"))
        assertTrue(text.siteStaysClosed.contains("關閉"))
        assertEquals("這是「quiet evenings」的第 4 天。", text.dayOf(4, "quiet evenings"))
        assertEquals("English", text.englishName)
        assertEquals("繁體中文", text.traditionalChineseName)
        assertEquals("語言", text.languageTitle)
        assertTrue(text.sitesIntro.contains("abc.ws"))
        assertTrue(text.sitesIntro.contains("每一種結尾"))
        assertTrue(text.domainHint.contains("不符合 reddit.ws"))
        assertEquals("請輸入網站名稱或網域，例如 abc 或 example.com。", text.hostReject(HostReject.Empty))
        assertEquals("這個名稱太長了。", text.hostReject(HostReject.NeedsDomain))
    }

    @Test
    fun bothLanguagesHaveWordsAndNameNobody() {
        for (language in AppLanguage.entries) {
            for (line in UiText(language).auditLines()) {
                assertTrue(line.isNotBlank())
            }
        }
    }

    @Test
    fun overlayWarningAndJourneyRestartAreTranslatedAndSeparateFromThePause() {
        val english = UiText(AppLanguage.English)
        val chinese = UiText(AppLanguage.TraditionalChinese)
        assertEquals("The pause will not appear", english.pauseWillNotAppearTitle)
        assertTrue(english.pauseWillNotAppearBody.contains("Show on top is off"))
        assertTrue(english.pauseWillNotAppearBody.contains("still block"))
        assertEquals("暫停不會出現", chinese.pauseWillNotAppearTitle)
        assertTrue(chinese.pauseWillNotAppearBody.contains("暫停"))
        assertTrue(chinese.appearOverAppsOffBody.contains("暫停不會出現"))
        assertNotEquals(english.pauseWillNotAppearBody, chinese.pauseWillNotAppearBody)

        assertNotEquals(Copy.GIVE_UP, english.endJourneyTitle)
        assertNotEquals("你準備好放下了嗎？", chinese.endJourneyTitle)
        assertNotEquals(english.yes, english.endJourneyConfirm)
        assertNotEquals(english.no, english.endJourneyKeep)
        assertNotEquals(chinese.yes, chinese.endJourneyConfirm)
        assertNotEquals(chinese.no, chinese.endJourneyKeep)
        assertTrue(english.endJourneyBody("quiet evenings").contains("day 1"))
        assertTrue(english.endJourneyBody("quiet evenings").contains("does not change"))
        assertTrue(chinese.endJourneyBody("quiet evenings").contains("第 1 天"))
        assertTrue(chinese.endJourneyKeep.contains("保護"))
        assertEquals(Copy.GIVE_UP, english.giveUp)
        assertEquals(Copy.KEEP_CLOSED, english.keepClosed)
        assertEquals("是", chinese.yes)
        assertEquals("否", chinese.no)

        assertEquals("Anchor is up to date.", english.upToDate)
        assertEquals("Anchor 已是最新版本。", chinese.upToDate)
        assertTrue(english.updateCheckFailed.contains("stays as it is"))
        assertTrue(chinese.noReleaseYet.contains("維持現狀"))
        assertNotEquals(english.updatesBody, chinese.updatesBody)
    }
}

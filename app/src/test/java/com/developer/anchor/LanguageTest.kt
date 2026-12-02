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
        assertEquals("Enter a domain, like example.com.", text.hostReject(HostReject.Empty))
        assertEquals("That doesn't look like a domain.", text.hostReject(HostReject.NotADomain))
        assertEquals("Anchor watches domain names, not IP addresses.", text.hostReject(HostReject.IpAddress))
        assertEquals("Enter a full domain, like example.com.", text.hostReject(HostReject.NeedsDomain))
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
    }

    @Test
    fun bothLanguagesHaveWordsAndNameNobody() {
        for (language in AppLanguage.entries) {
            for (line in UiText(language).auditLines()) {
                assertTrue(line.isNotBlank())
            }
        }
    }
}

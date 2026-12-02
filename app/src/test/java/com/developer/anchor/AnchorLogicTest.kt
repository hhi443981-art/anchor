package com.developer.anchor

import com.developer.anchor.domain.BROWSER_PACKAGES
import com.developer.anchor.domain.Copy
import com.developer.anchor.domain.DayRecord
import com.developer.anchor.domain.DayTouch
import com.developer.anchor.domain.GiveUpChoice
import com.developer.anchor.domain.GiveUpMoment
import com.developer.anchor.domain.GiveUpPlace
import com.developer.anchor.domain.GiveUpReply
import com.developer.anchor.domain.HostParse
import com.developer.anchor.domain.LeaveStep
import com.developer.anchor.domain.PuzzleBoard
import com.developer.anchor.domain.Step
import com.developer.anchor.domain.addressBarViewIds
import com.developer.anchor.domain.applyDayTouch
import com.developer.anchor.domain.dayNumber
import com.developer.anchor.domain.decodeSites
import com.developer.anchor.domain.encodeSites
import com.developer.anchor.domain.giveUpOutcome
import com.developer.anchor.domain.giveUpStep
import com.developer.anchor.domain.hostMatches
import com.developer.anchor.domain.interventionSteps
import com.developer.anchor.domain.isCloseTabControl
import com.developer.anchor.domain.isNavigationHost
import com.developer.anchor.domain.leaveFallback
import com.developer.anchor.domain.leaveSteps
import com.developer.anchor.domain.newPuzzle
import com.developer.anchor.domain.normalizeHost
import com.developer.anchor.domain.tapPuzzle
import com.developer.anchor.domain.textToHost
import com.developer.anchor.domain.InterventionGate
import com.developer.anchor.domain.ProtectionOffChoice
import com.developer.anchor.domain.overlayGuidance
import com.developer.anchor.domain.protectionOffDecision
import com.developer.anchor.vpn.DnsDecision
import com.developer.anchor.vpn.decideDns
import com.developer.anchor.vpn.anchorTunnelPlan
import com.developer.anchor.vpn.chooseUpstreamAnswer
import com.developer.anchor.vpn.dnsFlags
import com.developer.anchor.vpn.dnsId
import com.developer.anchor.vpn.dnsQuestionName
import com.developer.anchor.vpn.pickResolvedAnswer
import com.developer.anchor.vpn.udpAnswerNeedsTcp
import com.developer.anchor.vpn.usableDnsAnswer
import com.developer.anchor.vpn.internetChecksum
import com.developer.anchor.vpn.ipv4HeaderChecksumOk
import com.developer.anchor.vpn.ipv4UdpPacket
import com.developer.anchor.vpn.parseIpv4Udp
import com.developer.anchor.vpn.BootStart
import com.developer.anchor.vpn.TCP_ACK
import com.developer.anchor.vpn.TCP_PSH
import com.developer.anchor.vpn.TCP_SYN
import com.developer.anchor.vpn.TcpDnsResponder
import com.developer.anchor.vpn.bootStart
import com.developer.anchor.vpn.ipTcpPacket
import com.developer.anchor.vpn.ipv6UdpPacket
import com.developer.anchor.vpn.parseTcpSegment
import com.developer.anchor.vpn.shouldRestoreProtection
import com.developer.anchor.vpn.transportChecksum
import com.developer.anchor.vpn.udpChecksumOk
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.IDN
import kotlin.random.Random

class AnchorLogicTest {
    @Test
    fun dayCountStartsAtOneAndDoesNotGoBackwards() {
        assertEquals(1, dayNumber(100, 100))
        assertEquals(2, dayNumber(100, 101))
        assertEquals(11, dayNumber(100, 110))
        assertEquals(1, dayNumber(100, 90))
        assertEquals(1, dayNumber(0, 10))
        assertEquals(11, dayNumber(100, 90, seenEpochDay = 110))
        assertEquals(11, dayNumber(100, 104, seenEpochDay = 110))
        assertEquals(12, dayNumber(100, 111, seenEpochDay = 110))
    }

    @Test
    fun yesNoAndAnIncidentalStopLeaveTheStartDateAlone() {
        val counted = DayRecord(startEpochDay = 100, seenEpochDay = 110)
        listOf(DayTouch.Yes, DayTouch.No, DayTouch.ProtectionOff).forEach { touch ->
            assertEquals(counted, applyDayTouch(counted, today = 111, touch))
        }
        val observed = applyDayTouch(counted, today = 112, DayTouch.Observe)
        assertEquals(100, observed.startEpochDay)
        assertEquals(112, observed.seenEpochDay)
        assertEquals(13, dayNumber(observed.startEpochDay, 90, observed.seenEpochDay))
        val reset = applyDayTouch(counted, today = 120, DayTouch.ConfirmReset)
        assertEquals(DayRecord(120, 120), reset)
        assertEquals(1, dayNumber(reset.startEpochDay, 120, reset.seenEpochDay))
        val held = applyDayTouch(counted, today = 90, DayTouch.Observe)
        assertEquals(counted, held)
        assertEquals(11, dayNumber(held.startEpochDay, 90, held.seenEpochDay))
    }

    @Test
    fun cancellingProtectionOffLeavesProtectionOnAndTheDayUnchanged() {
        val start = DayRecord(startEpochDay = 100, seenEpochDay = 110)
        val decision = protectionOffDecision(start, today = 120, ProtectionOffChoice.Cancel)
        assertTrue(decision.protectionStaysOn)
        assertTrue(decision.sitesStayBlocked)
        assertEquals(start, decision.day)
        assertEquals(
            dayNumber(start.startEpochDay, 120, start.seenEpochDay),
            dayNumber(decision.day.startEpochDay, 120, decision.day.seenEpochDay),
        )
        assertEquals(21, dayNumber(decision.day.startEpochDay, 120, decision.day.seenEpochDay))
        assertEquals(start, applyDayTouch(start, today = 120, DayTouch.Yes))
        assertFalse(giveUpOutcome(GiveUpChoice.Yes).dayCountChanges)
        assertFalse(giveUpOutcome(GiveUpChoice.No).dayCountChanges)
    }

    @Test
    fun confirmingProtectionOffTurnsItOffAndRestartsDayOne() {
        val start = DayRecord(startEpochDay = 100, seenEpochDay = 110)
        val decision = protectionOffDecision(start, today = 120, ProtectionOffChoice.Confirm)
        assertFalse(decision.protectionStaysOn)
        assertFalse(decision.sitesStayBlocked)
        assertEquals(DayRecord(120, 120), decision.day)
        assertEquals(1, dayNumber(decision.day.startEpochDay, 120, decision.day.seenEpochDay))
        assertEquals(start, applyDayTouch(start, today = 120, DayTouch.Yes))
        assertEquals(start, applyDayTouch(start, today = 120, DayTouch.No))
        assertEquals(start, applyDayTouch(start, today = 120, DayTouch.ProtectionOff))
    }

    @Test
    fun missingOverlayPromptsOnceAndWarnsThatThePauseWillNotAppear() {
        val first = overlayGuidance(granted = false, promptedThisVisit = false)
        assertTrue(first.openSystemScreen)
        assertTrue(first.pauseWillNotAppear)
        val after = overlayGuidance(granted = false, promptedThisVisit = true)
        assertFalse(after.openSystemScreen)
        assertTrue(after.pauseWillNotAppear)
    }

    @Test
    fun grantedOverlayDoesNotPromptAndClearsTheWarning() {
        val fresh = overlayGuidance(granted = true, promptedThisVisit = false)
        assertFalse(fresh.openSystemScreen)
        assertFalse(fresh.pauseWillNotAppear)
        val later = overlayGuidance(granted = true, promptedThisVisit = true)
        assertFalse(later.openSystemScreen)
        assertFalse(later.pauseWillNotAppear)
    }

    @Test
    fun hostRulesCoverSubdomainsAndPastedLinks() {
        val parsed = normalizeHost("https://www.Reddit.com/r/all")
        assertTrue(parsed is HostParse.Ok)
        assertEquals("reddit.com", (parsed as HostParse.Ok).host)
        assertEquals("example.com", (normalizeHost("example.com:8080/path") as HostParse.Ok).host)
        assertEquals(
            IDN.toASCII("münchen.de"),
            (normalizeHost("https://www.münchen.de/stadt") as HostParse.Ok).host,
        )
        assertTrue(normalizeHost("8.8.8.8") is HostParse.Rejected)
        assertTrue(normalizeHost("not a host") is HostParse.Rejected)
        assertTrue(normalizeHost("abc-") is HostParse.Rejected)
        assertTrue(hostMatches("www.reddit.com", "reddit.com"))
        assertTrue(hostMatches("old.reddit.com", "reddit.com"))
        assertFalse(hostMatches("notreddit.com", "reddit.com"))
        assertFalse(hostMatches("reddit.com.evil.com", "reddit.com"))
        assertTrue(isNavigationHost("www.reddit.com", "reddit.com"))
        assertTrue(isNavigationHost("reddit.com", "reddit.com"))
        assertTrue(isNavigationHost("m.reddit.com", "reddit.com"))
        assertTrue(isNavigationHost("old.reddit.com", "reddit.com"))
        assertTrue(isNavigationHost("pixel.reddit.com", "reddit.com"))
        assertFalse(isNavigationHost("preview.redd.it", "reddit.com"))
        assertFalse(isNavigationHost("notreddit.com", "reddit.com"))
    }

    @Test
    fun nameOnlyRuleCoversEveryEndingAndNotADifferentName() {
        assertEquals("abc", (normalizeHost("ABC") as HostParse.Ok).host)
        assertEquals("abc", (normalizeHost("abc") as HostParse.Ok).host)
        assertEquals("abc", (normalizeHost("www.abc") as HostParse.Ok).host)
        assertEquals("abc", (normalizeHost("*.abc") as HostParse.Ok).host)
        assertEquals("abc.ws", (normalizeHost("https://www.abc.ws/path") as HostParse.Ok).host)
        assertEquals("reddit.com", (normalizeHost("https://reddit.com/r/all") as HostParse.Ok).host)
        val munich = (normalizeHost("münchen") as HostParse.Ok).host
        assertEquals(IDN.toASCII("münchen"), munich)

        listOf(
            "abc.com",
            "abc.ai",
            "abc.ws",
            "abc.co.uk",
            "www.abc.com",
            "m.abc.ws",
            "old.abc.ai",
            "a.b.abc.ws",
            "abc.example.com",
        ).forEach { host ->
            assertTrue(host, hostMatches(host, "abc"))
            assertTrue(host, isNavigationHost(host, "abc"))
        }
        listOf(
            "abcdef.com",
            "xyzabc.com",
            "abc-def.com",
            "something.abc",
            "notabc.ws",
            "www.abcdef.com",
            "abc",
        ).forEach { host ->
            assertFalse(host, hostMatches(host, "abc"))
        }
        assertTrue(hostMatches("www.$munich.ws", munich))
        assertFalse(hostMatches("something.$munich", munich))

        assertTrue(hostMatches("www.reddit.com", "reddit.com"))
        assertTrue(hostMatches("old.reddit.com", "reddit.com"))
        assertFalse(hostMatches("reddit.ai", "reddit.com"))
        assertFalse(hostMatches("reddit.ws", "reddit.com"))
        assertFalse(hostMatches("abc.com", "abc.ws"))
        assertTrue(hostMatches("www.abc.ws", "abc.ws"))
        assertEquals("abc.ws", textToHost("https://abc.ws/x"))
        assertEquals("m.abc.ws", textToHost("https://m.abc.ws/x"))
        assertTrue(hostMatches(textToHost("https://m.abc.ws/x")!!, "abc"))
        assertFalse(hostMatches(textToHost("https://abcdef.com/")!!, "abc"))
        assertFalse(hostMatches(textToHost("https://something.abc/")!!, "abc"))
        assertFalse(hostMatches(textToHost("https://abc-def.com/")!!, "abc"))
        assertNull(textToHost("abc"))
    }

    @Test
    fun nameOnlyRuleBlocksUnknownEndingsInDnsAndADomainRuleDoesNot() {
        listOf("abc.com", "abc.ai", "abc.ws", "www.abc.com", "m.abc.ws", "abc.co.uk").forEach { name ->
            val packet = packetFor(name)
            val decision = decideDns(packet, packet.size, listOf("abc"))
            assertTrue(name, decision is DnsDecision.Block)
            val block = decision as DnsDecision.Block
            assertTrue(block.announce)
            assertEquals(name, block.queryName)
        }
        listOf("abcdef.com", "xyzabc.com", "abc-def.com", "something.abc", "notabc.ws").forEach { name ->
            val packet = packetFor(name)
            assertTrue(name, decideDns(packet, packet.size, listOf("abc")) is DnsDecision.Resolve)
        }
        val otherEnding = packetFor("reddit.ai")
        assertTrue(decideDns(otherEnding, otherEnding.size, listOf("reddit.com")) is DnsDecision.Resolve)
        val sameDomain = packetFor("old.reddit.com")
        assertTrue(decideDns(sameDomain, sameDomain.size, listOf("reddit.com")) is DnsDecision.Block)
    }

    @Test
    fun addressBarTextBecomesAHost() {
        assertEquals("www.reddit.com", textToHost("https://www.reddit.com/r/x"))
        assertEquals("example.com", textToHost("example.com/path"))
        assertEquals("example.com", textToHost("  HTTPS://Example.COM "))
        assertNull(textToHost("cats"))
        assertNull(textToHost("chrome://newtab"))
        assertNull(textToHost("about:blank"))
        assertNull(textToHost("how to bake bread"))
    }

    @Test
    fun siteListKeepsOrderAndDropsBlanks() {
        assertEquals(listOf("a.com", "b.com"), decodeSites(encodeSites(listOf("a.com", "b.com"))))
        assertEquals(listOf("a.com", "b.com"), decodeSites("a.com\n\n b.com \na.com"))
    }

    @Test
    fun interventionOrderAndOutcomes() {
        assertEquals(
            listOf(
                Step.Pause,
                Step.Intensity,
                Step.Breathe,
                Step.Notice,
                Step.Reminder,
                Step.Actions,
                Step.Puzzle,
                Step.Choice,
            ),
            interventionSteps(puzzleEnabled = true),
        )
        assertEquals(
            listOf(
                Step.Pause,
                Step.Intensity,
                Step.Breathe,
                Step.Notice,
                Step.Reminder,
                Step.Actions,
                Step.Choice,
            ),
            interventionSteps(puzzleEnabled = false),
        )
        listOf(GiveUpChoice.Yes, GiveUpChoice.No).forEach { choice ->
            val outcome = giveUpOutcome(choice)
            assertFalse(outcome.dayCountChanges)
            assertTrue(outcome.siteStaysBlocked)
        }
        assertEquals("This will peak and pass in 5–20 minutes.", Copy.PEAK)
        assertEquals("Most urges fade if they are not fed.", Copy.FADE)
        assertEquals("Are you ready to give up?", Copy.GIVE_UP)
        assertEquals("This feeling will peak and pass. Keep the site closed?", Copy.KEEP_CLOSED)
        assertEquals("Let it pass", Copy.LET_IT_PASS)
        assertEquals("Go back", Copy.GO_BACK)
        assertEquals("This is day 4 of quiet evenings.", Copy.dayOf(4, "quiet evenings"))
    }

    @Test
    fun yesThenLetItPassShowsTheExistingOutcomeWithoutMovingTheDay() {
        val start = DayRecord(startEpochDay = 100, seenEpochDay = 110)
        val asked = giveUpStep(GiveUpMoment(), GiveUpReply.Yes)
        assertEquals(GiveUpPlace.Confirm, asked.moment.place)
        assertNull(asked.moment.choice)
        assertFalse(asked.recordLetPass)
        assertFalse(asked.dayCountChanges)
        assertTrue(asked.siteStaysBlocked)
        assertEquals(GiveUpPlace.Question, giveUpStep(GiveUpMoment(), GiveUpReply.LetItPass).moment.place)
        assertFalse(giveUpStep(GiveUpMoment(), GiveUpReply.LetItPass).recordLetPass)

        val passed = giveUpStep(asked.moment, GiveUpReply.LetItPass)
        assertEquals(GiveUpPlace.Outcome, passed.moment.place)
        assertEquals(GiveUpChoice.Yes, passed.moment.choice)
        assertTrue(passed.recordLetPass)
        assertFalse(passed.dayCountChanges)
        assertTrue(passed.siteStaysBlocked)
        val outcome = giveUpOutcome(requireNotNull(passed.moment.choice))
        assertEquals("You let it pass.", outcome.headline)
        assertFalse(outcome.dayCountChanges)
        assertTrue(outcome.siteStaysBlocked)
        assertEquals(start, applyDayTouch(start, today = 111, DayTouch.Yes))
        assertEquals(11, dayNumber(start.startEpochDay, start.seenEpochDay, start.seenEpochDay))
    }

    @Test
    fun yesThenGoBackReturnsToTheGiveUpQuestion() {
        val start = DayRecord(startEpochDay = 100, seenEpochDay = 110)
        val asked = giveUpStep(GiveUpMoment(), GiveUpReply.Yes)
        val back = giveUpStep(asked.moment, GiveUpReply.GoBack)
        assertEquals(GiveUpMoment(place = GiveUpPlace.Question), back.moment)
        assertNull(back.moment.choice)
        assertFalse(back.recordLetPass)
        assertFalse(back.dayCountChanges)
        assertTrue(back.siteStaysBlocked)
        assertEquals(start, applyDayTouch(start, today = 111, DayTouch.Yes))
        assertEquals(11, dayNumber(start.startEpochDay, start.seenEpochDay, start.seenEpochDay))

        val again = giveUpStep(back.moment, GiveUpReply.Yes)
        assertEquals(GiveUpPlace.Confirm, again.moment.place)
        assertFalse(again.recordLetPass)
    }

    @Test
    fun noStillEndsOnTheSameOutcomeWithoutMovingTheDay() {
        val start = DayRecord(startEpochDay = 100, seenEpochDay = 110)
        val no = giveUpStep(GiveUpMoment(), GiveUpReply.No)
        assertEquals(GiveUpMoment(place = GiveUpPlace.Outcome, choice = GiveUpChoice.No), no.moment)
        assertFalse(no.recordLetPass)
        assertFalse(no.dayCountChanges)
        assertTrue(no.siteStaysBlocked)
        val outcome = giveUpOutcome(GiveUpChoice.No)
        assertEquals("Not yet. That is all right.", outcome.headline)
        assertFalse(outcome.dayCountChanges)
        assertTrue(outcome.siteStaysBlocked)
        assertEquals(start, applyDayTouch(start, today = 111, DayTouch.No))
        assertEquals(start, applyDayTouch(start, today = 111, DayTouch.ProtectionOff))
        val reset = applyDayTouch(start, today = 120, DayTouch.ConfirmReset)
        assertEquals(DayRecord(120, 120), reset)
        assertEquals(11, dayNumber(start.startEpochDay, start.seenEpochDay, start.seenEpochDay))
    }

    @Test
    fun puzzleRestartsOnAMissAndSolvesInOrder() {
        val board = PuzzleBoard(tiles = listOf(2, 1, 3, 4, 5, 6, 7, 8, 9), next = 1)
        assertEquals(1, tapPuzzle(board, 2).next)
        val afterOne = tapPuzzle(board, 1)
        assertEquals(2, afterOne.next)
        var current = newPuzzle(Random(1))
        current.tiles.sorted().forEach { value ->
            current = tapPuzzle(current, value)
        }
        assertTrue(current.solved)
    }

    @Test
    fun gateDoesNotStackPausesAndDoesNotHideTheNextOne() {
        var now = 1_000L
        val gate = InterventionGate(nowMs = { now }, coalesceMs = 1_500)
        assertTrue(gate.shouldLaunch())
        assertFalse(gate.shouldLaunch())
        gate.markVisible()
        now = 200_000L
        assertFalse(gate.shouldLaunch())
        gate.onHidden()
        assertTrue(gate.shouldLaunch())
        gate.onHidden()
        assertTrue(gate.shouldLaunch())
    }

    @Test
    fun ipHeaderChecksumMatchesAKnownVector() {
        val header = ByteArray(20)
        header[0] = 0x45
        header[3] = 20
        header[9] = 17
        header[12] = 10
        header[15] = 1
        header[16] = 10
        header[19] = 2
        assertEquals(0xA6D7, internetChecksum(header, 0, 20))
    }

    @Test
    fun blockedNavigationReturnsNxdomainAndAllowedNamesAreForwarded() {
        val blocked = packetFor("www.example.com")
        val decision = decideDns(blocked, blocked.size, listOf("example.com"))
        assertTrue(decision is DnsDecision.Block)
        val block = decision as DnsDecision.Block
        assertTrue(block.announce)
        assertTrue(ipv4HeaderChecksumOk(block.packet))
        assertTrue(udpChecksumOk(block.packet))
        val parsed = parseIpv4Udp(block.packet, block.packet.size)!!
        assertEquals(53, parsed.srcPort)
        assertEquals(53000, parsed.dstPort)
        assertEquals(0x1234, dnsId(parsed.payload))
        assertEquals(3, dnsFlags(parsed.payload) and 0x000F)
        assertEquals("www.example.com", dnsQuestionName(parsed.payload))

        listOf("m.example.com", "old.example.com", "pixel.example.com").forEach { name ->
            val side = packetFor(name)
            val sideDecision = decideDns(side, side.size, listOf("example.com")) as DnsDecision.Block
            assertTrue(sideDecision.announce)
            assertEquals(name, sideDecision.queryName)
            assertEquals(3, dnsFlags(parseIpv4Udp(sideDecision.packet, sideDecision.packet.size)!!.payload) and 0x000F)
        }

        val allowed = packetFor("news.example")
        val forwarded = decideDns(allowed, allowed.size, listOf("example.com"))
        assertTrue(forwarded is DnsDecision.Resolve)
        assertFalse(hostMatches("notexample.com", "example.com"))
    }

    @Test
    fun chromeIsOneOfTheWatchedBrowsers() {
        assertTrue("com.android.chrome" in BROWSER_PACKAGES)
        assertTrue("org.mozilla.fennec_fdroid" in BROWSER_PACKAGES)
        assertTrue("com.brave.browser_nightly" in BROWSER_PACKAGES)
        assertTrue(addressBarViewIds("com.android.chrome").any { it.endsWith("url_bar") })
    }

    @Test
    fun ipv6UdpForAListedSubdomainAnnouncesNxdomain() {
        val client = ipv6(0x2001, 0xdb8, 0, 0, 0, 0, 0, 2)
        val server = ipv6(0xfd00, 1, 0x10, 0, 0, 0, 0, 1)
        val query = ipv6UdpPacket(
            src = client,
            dst = server,
            srcPort = 53000,
            dstPort = 53,
            payload = dnsQuery("old.reddit.com"),
        )
        val decision = decideDns(query, query.size, listOf("reddit.com"))
        assertTrue(decision is DnsDecision.Block)
        val block = decision as DnsDecision.Block
        assertTrue(block.announce)
        assertEquals("old.reddit.com", block.queryName)
        assertEquals(6, block.packet[0].toInt() ushr 4)
        val parsed = com.developer.anchor.vpn.parseIpv6Udp(block.packet, block.packet.size)!!
        assertEquals(53, parsed.srcPort)
        assertEquals(53000, parsed.dstPort)
        assertEquals(3, dnsFlags(parsed.payload) and 0x000F)
        assertEquals("old.reddit.com", dnsQuestionName(parsed.payload))
        assertTrue(checksumMatches(block.packet, protocol = 17))

        val allowed = ipv6UdpPacket(
            src = client,
            dst = server,
            srcPort = 53000,
            dstPort = 53,
            payload = dnsQuery("news.example"),
        )
        assertTrue(decideDns(allowed, allowed.size, listOf("reddit.com")) is DnsDecision.Resolve)
    }

    @Test
    fun tcpDnsForAListedSubdomainAnnouncesNxdomain() {
        val tcp = TcpDnsResponder(initialIsn = 1000)
        val rules = listOf("reddit.com")
        val syn = tcpPacket(seq = 500, ack = 0, flags = TCP_SYN, payload = ByteArray(0))
        val handshake = tcp.handle(syn, syn.size, rules)!!
        assertNull(handshake.announce)
        assertEquals(1, handshake.packets.size)
        val synAck = parseTcpSegment(handshake.packets[0], handshake.packets[0].size)!!
        assertEquals(TCP_SYN or TCP_ACK, synAck.flags and (TCP_SYN or TCP_ACK))
        assertEquals(501L, synAck.ack)
        assertTrue(ipv4HeaderChecksumOk(handshake.packets[0]))
        assertTrue(checksumMatches(handshake.packets[0], protocol = 6))

        val query = dnsQuery("m.reddit.com")
        val framed = byteArrayOf((query.size ushr 8).toByte(), (query.size and 0xFF).toByte()) + query
        val data = tcpPacket(seq = 501, ack = synAck.seq + 1, flags = TCP_ACK or TCP_PSH, payload = framed)
        val answer = tcp.handle(data, data.size, rules)!!
        assertEquals("m.reddit.com", answer.announce)
        assertNull(answer.forward)
        val response = answer.packets.last()
        val segment = parseTcpSegment(response, response.size)!!
        assertEquals(TCP_PSH or TCP_ACK, segment.flags and (TCP_PSH or TCP_ACK))
        assertTrue(segment.payload.size > 2)
        val dns = segment.payload.copyOfRange(2, segment.payload.size)
        assertEquals(3, dnsFlags(dns) and 0x000F)
        assertEquals("m.reddit.com", dnsQuestionName(dns))
        assertTrue(checksumMatches(response, protocol = 6))

        val other = dnsQuery("news.example")
        val otherFramed = byteArrayOf((other.size ushr 8).toByte(), (other.size and 0xFF).toByte()) + other
        val forwarder = TcpDnsResponder(initialIsn = 1000)
        forwarder.handle(syn, syn.size, rules)
        val forwardPacket = tcpPacket(seq = 501, ack = 1001, flags = TCP_ACK or TCP_PSH, payload = otherFramed)
        val forwarded = forwarder.handle(forwardPacket, forwardPacket.size, rules)!!
        assertNull(forwarded.announce)
        assertTrue(forwarded.forward != null)
        assertEquals("news.example", dnsQuestionName(forwarded.forward!!.query))
    }

    @Test
    fun leavePrefersClosingTheTab() {
        assertEquals(listOf(LeaveStep.CloseTab), leaveSteps(closeTabAvailable = true, addressBarWritable = true, listedHostShown = true))
        assertEquals(listOf(LeaveStep.ReplaceWithBlank), leaveSteps(false, addressBarWritable = true, listedHostShown = true))
        assertEquals(listOf(LeaveStep.Back), leaveSteps(false, false, listedHostShown = true))
        assertTrue(leaveSteps(true, true, listedHostShown = false).isEmpty())
        assertEquals(LeaveStep.ReplaceWithBlank, leaveFallback(LeaveStep.CloseTab, addressBarWritable = true))
        assertEquals(LeaveStep.Back, leaveFallback(LeaveStep.CloseTab, addressBarWritable = false))
        assertEquals(LeaveStep.Back, leaveFallback(LeaveStep.ReplaceWithBlank, addressBarWritable = true))
        assertNull(leaveFallback(LeaveStep.Back, addressBarWritable = true))
        assertTrue(isCloseTabControl("com.android.chrome:id/close_tab", null, null))
        assertTrue(isCloseTabControl(null, "Close tab", null))
        assertTrue(isCloseTabControl("com.android.chrome:id/tab_strip", "Close reddit", null))
        assertFalse(isCloseTabControl(null, "Close", null))
        assertFalse(isCloseTabControl("com.android.chrome:id/menu_button", "Close", null))
    }

    @Test
    fun tunnelRoutesTheDnsSentinelAndNotTheInterfaceAddress() {
        val plan = anchorTunnelPlan()
        assertEquals("10.1.10.1", plan.ipv4.dnsAddress)
        assertEquals("fd00:1:10::1", plan.ipv6.dnsAddress)
        assertFalse(plan.ipv4.interfaceAddress == plan.ipv4.dnsAddress)
        assertFalse(plan.ipv6.interfaceAddress == plan.ipv6.dnsAddress)
        assertEquals(32, plan.ipv4.interfacePrefixLength)
        assertEquals(32, plan.ipv4.routePrefixLength)
        assertEquals(128, plan.ipv6.interfacePrefixLength)
        assertEquals(128, plan.ipv6.routePrefixLength)
        assertTrue(plan.allowIPv4)
        assertTrue(plan.allowIPv6)
        assertEquals(listOf("1.1.1.1", "8.8.8.8"), plan.upstream.map { it.address })
        assertTrue(plan.upstream.all { it.timeoutMs in 1..3_000 })
        assertTrue(plan.upstream.sumOf { it.timeoutMs } <= 4_000)
        assertTrue(plan.dnsWorkers >= 8)
    }

    @Test
    fun badUpstreamAnswerFallsThroughAndARealAnswerIsKept() {
        val query = dnsQuery("news.example")
        val refused = dnsResponse("news.example", 0x1234, 0x8185)
        val servfail = dnsResponse("news.example", 0x1234, 0x8182)
        val wrongId = dnsResponse("news.example", 0x9999, 0x8180)
        val notAResponse = dnsResponse("news.example", 0x1234, 0x0100)
        val otherName = dnsResponse("other.example", 0x1234, 0x8180)
        val nxdomain = dnsResponse("news.example", 0x1234, 0x8183)
        val ok = dnsResponse("news.example", 0x1234, 0x8180)
        val truncated = dnsResponse("news.example", 0x1234, 0x8380)

        assertFalse(usableDnsAnswer(query, refused))
        assertFalse(usableDnsAnswer(query, servfail))
        assertFalse(usableDnsAnswer(query, wrongId))
        assertFalse(usableDnsAnswer(query, notAResponse))
        assertFalse(usableDnsAnswer(query, otherName))
        assertTrue(usableDnsAnswer(query, nxdomain))
        assertTrue(usableDnsAnswer(query, ok))
        assertTrue(usableDnsAnswer(query, truncated))
        assertTrue(udpAnswerNeedsTcp(truncated))
        assertFalse(udpAnswerNeedsTcp(ok))
        assertTrue(udpAnswerNeedsTcp(ByteArray(1401)))

        assertSameBytes(ok, chooseUpstreamAnswer(query, listOf(null, refused, ok)))
        assertSameBytes(nxdomain, chooseUpstreamAnswer(query, listOf(servfail, nxdomain, ok)))
        assertNull(chooseUpstreamAnswer(query, listOf(null, wrongId, notAResponse)))

        assertSameBytes(ok, pickResolvedAnswer(query, ok, null))
        assertSameBytes(ok, pickResolvedAnswer(query, truncated, ok))
        assertSameBytes(truncated, pickResolvedAnswer(query, truncated, null))
        assertSameBytes(ok, pickResolvedAnswer(query, null, ok))
        assertSameBytes(ok, pickResolvedAnswer(query, servfail, ok))
        assertNull(pickResolvedAnswer(query, null, servfail))
    }

    @Test
    fun bootAndRestoreDoNotPretendProtectionIsOn() {
        assertEquals(BootStart.Skip, bootStart(protectionEnabled = false, vpnPermissionGranted = true))
        assertEquals(BootStart.NeedsUser, bootStart(protectionEnabled = true, vpnPermissionGranted = false))
        assertEquals(BootStart.StartService, bootStart(protectionEnabled = true, vpnPermissionGranted = true))
        assertTrue(shouldRestoreProtection(protectionEnabled = true, running = false, starting = false, alreadyTried = false))
        assertFalse(shouldRestoreProtection(protectionEnabled = true, running = true, starting = false, alreadyTried = false))
        assertFalse(shouldRestoreProtection(protectionEnabled = true, running = false, starting = true, alreadyTried = false))
        assertFalse(shouldRestoreProtection(protectionEnabled = true, running = false, starting = false, alreadyTried = true))
        assertFalse(shouldRestoreProtection(protectionEnabled = false, running = false, starting = false, alreadyTried = false))
        assertTrue(com.developer.anchor.vpn.isBackgroundStartBlocked(IllegalStateException("blocked")))
    }

    private fun assertSameBytes(expected: ByteArray, actual: ByteArray?) {
        assertTrue(actual != null && expected.contentEquals(actual))
    }

    private fun dnsResponse(name: String, id: Int, flags: Int): ByteArray {
        val packet = dnsQuery(name)
        packet[0] = (id ushr 8).toByte()
        packet[1] = (id and 0xFF).toByte()
        packet[2] = (flags ushr 8).toByte()
        packet[3] = (flags and 0xFF).toByte()
        return packet
    }

    private fun tcpPacket(seq: Long, ack: Long, flags: Int, payload: ByteArray): ByteArray {
        return ipTcpPacket(
            src = byteArrayOf(10, 0, 0, 2),
            dst = byteArrayOf(10, 1, 10, 1),
            srcPort = 40000,
            dstPort = 53,
            seq = seq,
            ack = ack,
            flags = flags,
            payload = payload,
            identification = 9,
        )
    }

    private fun checksumMatches(packet: ByteArray, protocol: Int): Boolean {
        val version = packet[0].toInt() ushr 4
        val headerLen = if (version == 6) 40 else 20
        val sumAt = if (protocol == 17) 6 else 16
        val copy = packet.copyOf()
        copy[headerLen + sumAt] = 0
        copy[headerLen + sumAt + 1] = 0
        val src: ByteArray
        val dst: ByteArray
        if (version == 6) {
            src = packet.copyOfRange(8, 24)
            dst = packet.copyOfRange(24, 40)
        } else {
            src = packet.copyOfRange(12, 16)
            dst = packet.copyOfRange(16, 20)
        }
        val expected = transportChecksum(src, dst, protocol, copy, headerLen, packet.size - headerLen)
        val stored = ((packet[headerLen + sumAt].toInt() and 0xFF) shl 8) or
            (packet[headerLen + sumAt + 1].toInt() and 0xFF)
        return stored == expected
    }

    private fun ipv6(vararg groups: Int): ByteArray {
        val out = ByteArray(16)
        groups.forEachIndexed { index, value ->
            out[index * 2] = (value ushr 8).toByte()
            out[index * 2 + 1] = (value and 0xFF).toByte()
        }
        return out
    }

    private fun packetFor(name: String): ByteArray {
        return ipv4UdpPacket(
            src = byteArrayOf(10, 0, 0, 2),
            dst = byteArrayOf(10, 1, 10, 1),
            srcPort = 53000,
            dstPort = 53,
            payload = dnsQuery(name),
            identification = 7,
        )
    }

    private fun dnsQuery(name: String): ByteArray {
        val labels = name.split('.')
        val packet = ByteArray(12 + labels.sumOf { it.length + 1 } + 1 + 4)
        packet[0] = 0x12
        packet[1] = 0x34
        packet[2] = 0x01
        packet[5] = 1
        var index = 12
        for (label in labels) {
            packet[index++] = label.length.toByte()
            for (char in label) packet[index++] = char.code.toByte()
        }
        packet[index++] = 0
        packet[index++] = 0
        packet[index++] = 1
        packet[index++] = 0
        packet[index] = 1
        return packet
    }
}

import XCTest
@testable import AnchorCore

final class BlockerRulesTests: XCTestCase {
    func testProtectionOffAllowsTheListedSitesAgain() {
        XCTAssertEqual("[]", contentBlockerJSON(protectionOn: false, sites: ["reddit.com", "example.com"]))
        XCTAssertTrue(contentBlockerRules(protectionOn: false, sites: ["reddit.com"]).isEmpty)
        XCTAssertEqual("[]", contentBlockerJSON(protectionOn: true, sites: []))
    }

    func testRulesBlockTheDomainAndSubdomainsOnly() throws {
        let rules = contentBlockerRules(protectionOn: true, sites: ["reddit.com"])
        XCTAssertEqual(1, rules.count)
        XCTAssertEqual("block", rules[0].action)
        let filter = rules[0].urlFilter
        for url in [
            "https://reddit.com",
            "https://reddit.com/",
            "https://reddit.com/r/all",
            "https://www.reddit.com/r/all",
            "https://old.reddit.com/",
            "https://m.reddit.com/top",
            "http://pixel.reddit.com/path",
            "https://WWW.Reddit.com/r/x",
            "https://reddit.com:443/",
        ] {
            XCTAssertTrue(urlFilterMatches(filter, url: url), url)
        }
        for url in [
            "https://notreddit.com/",
            "https://reddit.com.evil.com/",
            "https://preview.redd.it/x",
            "https://example.com/",
            "https://evil.com/?q=reddit.com",
            "https://reddit.ai/",
            "https://reddit.ws/",
        ] {
            XCTAssertFalse(urlFilterMatches(filter, url: url), url)
        }
    }

    func testNameOnlyRuleBlocksEveryEndingIncludingUnknownOnes() {
        let rules = contentBlockerRules(protectionOn: true, sites: ["abc"])
        XCTAssertEqual(1, rules.count)
        XCTAssertEqual("^https?://([^/?#:]*\\.)?abc\\.[^/?#:]+([/?#:]|$)", rules[0].urlFilter)
        XCTAssertFalse(rules[0].urlFilter.contains("com|"))
        let filter = rules[0].urlFilter
        for url in [
            "https://abc.com",
            "https://abc.com/",
            "https://abc.ai/path",
            "https://abc.ws",
            "https://abc.co.uk/x",
            "https://www.abc.com/x",
            "https://m.abc.ws/top",
            "http://old.abc.example/a",
            "https://ABC.WS/x",
            "https://abc.com:443/",
            "https://a.b.abc.ws/z",
            "https://www.abc.co.uk/",
        ] {
            XCTAssertTrue(urlFilterMatches(filter, url: url), url)
        }
        for url in [
            "https://abcdef.com/",
            "https://xyzabc.com/",
            "https://abc-def.com/",
            "https://something.abc/",
            "https://something.abc",
            "https://notabc.ws/",
            "https://example.com/abc.ws",
            "https://evil.com/?q=abc.com",
            "https://www.abcdef.com/",
            "https://example.co.uk/",
        ] {
            XCTAssertFalse(urlFilterMatches(filter, url: url), url)
        }

        let domain = contentBlockerRules(protectionOn: true, sites: ["reddit.com"])[0].urlFilter
        XCTAssertFalse(urlFilterMatches(domain, url: "https://reddit.ai/"))
        XCTAssertFalse(urlFilterMatches(domain, url: "https://reddit.ws/"))
        XCTAssertTrue(urlFilterMatches(domain, url: "https://www.reddit.com/"))
    }

    func testPunycodeHostIsBlockedInAsciiAndUnicodeForm() {
        guard case let .ok(host) = normalizeHost("https://www.münchen.de/stadt") else {
            return XCTFail("expected a host")
        }
        let filters = urlFilters(forHost: host)
        XCTAssertTrue(filters.contains { urlFilterMatches($0, url: "https://xn--mnchen-3ya.de/stadt") })
        XCTAssertTrue(filters.contains { urlFilterMatches($0, url: "https://www.münchen.de/stadt") })
        XCTAssertTrue(filters.allSatisfy { urlFilterMatches($0, url: "https://not-münchen.de/") == false })
    }

    func testRulesAreLocalJSONAndDoNotNameAServer() throws {
        let json = contentBlockerJSON(protectionOn: true, sites: ["example.com", "reddit.com"])
        let data = Data(json.utf8)
        let parsed = try JSONSerialization.jsonObject(with: data) as? [[String: Any]]
        XCTAssertEqual(2, parsed?.count)
        let text = json.lowercased()
        XCTAssertFalse(text.contains("1.1.1.1"))
        XCTAssertFalse(text.contains("8.8.8.8"))
        XCTAssertFalse(text.contains("github"))
        XCTAssertFalse(text.contains("token"))
        XCTAssertFalse(text.contains("api."))
        XCTAssertTrue(text.contains("\"type\":\"block\""))
        XCTAssertEqual(AnchorIdentity.applicationID, "com.developer.anchor")
        XCTAssertEqual(AnchorIdentity.contentBlockerID, "com.developer.anchor.ContentBlocker")
        XCTAssertEqual(AnchorIdentity.appGroupID, "group.com.developer.anchor")
        XCTAssertEqual(AnchorIdentity.blockerFileName, "blockerList.json")
    }

    func testProjectUsesTheAnchorBundleIdentifier() throws {
        let ios = URL(fileURLWithPath: #filePath)
            .deletingLastPathComponent()
            .deletingLastPathComponent()
            .deletingLastPathComponent()
            .deletingLastPathComponent()
        let project = try String(contentsOf: ios.appendingPathComponent("Anchor.xcodeproj/project.pbxproj"), encoding: .utf8)
        XCTAssertTrue(project.contains("PRODUCT_BUNDLE_IDENTIFIER = com.developer.anchor;"))
        XCTAssertTrue(project.contains("PRODUCT_BUNDLE_IDENTIFIER = com.developer.anchor.ContentBlocker;"))
        XCTAssertTrue(project.contains("IPHONEOS_DEPLOYMENT_TARGET = 16.0;"))
        XCTAssertFalse(project.contains("com.example"))
        let appEntitlements = try String(contentsOf: ios.appendingPathComponent("Anchor/Anchor.entitlements"), encoding: .utf8)
        let extensionEntitlements = try String(contentsOf: ios.appendingPathComponent("AnchorContentBlocker/AnchorContentBlocker.entitlements"), encoding: .utf8)
        XCTAssertTrue(appEntitlements.contains("group.com.developer.anchor"))
        XCTAssertTrue(extensionEntitlements.contains("group.com.developer.anchor"))
        XCTAssertFalse(appEntitlements.contains("iCloud"))
        XCTAssertFalse(extensionEntitlements.contains("com.apple.developer.networking.networkextension"))

        let forbidden = ["URLSession", "VpnService", "NEPacketTunnel", "PacketTunnelProvider", "api_key", "apiKey", "BEGIN PRIVATE", "gmail.com", "keystore"]
        let roots = [
            ios.appendingPathComponent("Anchor"),
            ios.appendingPathComponent("AnchorContentBlocker"),
            ios.appendingPathComponent("AnchorCore/Sources"),
        ]
        for root in roots {
            let files = try FileManager.default.subpathsOfDirectory(atPath: root.path)
            for file in files where file.hasSuffix(".swift") {
                let text = try String(contentsOf: root.appendingPathComponent(file), encoding: .utf8)
                for word in forbidden {
                    XCTAssertFalse(text.contains(word), "\(file) contains \(word)")
                }
            }
        }
    }
}

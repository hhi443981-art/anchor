import Foundation

public struct ContentBlockerRule: Equatable {
    public let urlFilter: String
    public let action: String

    public init(urlFilter: String, action: String) {
        self.urlFilter = urlFilter
        self.action = action
    }
}

/// Safari content-blocker rules, built on the device from the local list.
/// Protection off yields an empty list so the listed sites can load again.
/// The rules are not fetched from a server.
public func contentBlockerRules(protectionOn: Bool, sites: [String]) -> [ContentBlockerRule] {
    guard protectionOn else { return [] }
    return sites.flatMap { host in
        urlFilters(forHost: host).map { ContentBlockerRule(urlFilter: $0, action: "block") }
    }
}

public func contentBlockerJSON(protectionOn: Bool, sites: [String]) -> String {
    let rules = contentBlockerRules(protectionOn: protectionOn, sites: sites)
    let objects: [[String: Any]] = rules.map { rule in
        [
            "action": ["type": rule.action],
            "trigger": [
                "url-filter": rule.urlFilter,
                "url-filter-is-case-sensitive": false,
            ],
        ]
    }
    guard let data = try? JSONSerialization.data(withJSONObject: objects, options: [.sortedKeys]),
          let text = String(data: data, encoding: .utf8) else {
        return "[]"
    }
    return text
}

/// A listed domain and its subdomains, or a name with no dot under every ending.
/// `notexample.com` does not match `example.com`. `abcdef.com` does not match `abc`.
public func urlFilters(forHost host: String) -> [String] {
    var filters = [urlFilter(forHost: host)]
    if let decoded = decodedUnicodeHost(host), decoded != host {
        filters.append(urlFilter(forHost: decoded))
    }
    return filters
}

public func urlFilter(forHost host: String) -> String {
    if !host.contains(".") {
        // One exact label, then any ending. Subdomains may sit in front.
        // No list of known TLDs: abc.ws and abc.co.uk are both endings.
        // something.abc has no ending after the name, so it does not match.
        let escaped = escapeRegex(host)
        return "^https?://([^/?#:]*\\.)?" + escaped + "\\.[^/?#:]+([/?#:]|$)"
    }
    let escaped = host.split(separator: ".").map { escapeRegex(String($0)) }.joined(separator: "\\.")
    return "^https?://([^/?#:]*\\.)?" + escaped + "([/?#:]|$)"
}

public func urlFilterMatches(_ filter: String, url: String) -> Bool {
    guard let regex = try? NSRegularExpression(pattern: filter, options: [.caseInsensitive]) else {
        return false
    }
    let range = NSRange(url.startIndex..., in: url)
    return regex.firstMatch(in: url, options: [], range: range) != nil
}

private func decodedUnicodeHost(_ host: String) -> String? {
    let labels = host.split(separator: ".").map(String.init)
    let decoded = labels.map { Punycode.decodeLabel($0) ?? $0 }
    if decoded.contains(where: { $0.unicodeScalars.contains { $0.value >= 128 } }) {
        return decoded.joined(separator: ".")
    }
    return nil
}

private func escapeRegex(_ label: String) -> String {
    var out = ""
    for character in label {
        if "\\.*+?^${}()[]|".contains(character) {
            out.append("\\")
        }
        out.append(character)
    }
    return out
}

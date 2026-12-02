import Foundation

public enum HostReject: Equatable {
    case empty
    case notADomain
    case ipAddress
    case needsDomain
}

public enum HostParse: Equatable {
    case ok(String)
    case rejected(HostReject)
}

private let ipv4 = try! NSRegularExpression(pattern: #"^(\d{1,3})\.(\d{1,3})\.(\d{1,3})\.(\d{1,3})$"#)
private let labelPattern = try! NSRegularExpression(pattern: #"^[a-z0-9]([a-z0-9-]{0,61}[a-z0-9])?$"#)

/// Turns whatever the user typed or pasted into a lowercase ASCII rule.
/// A leading www. is removed.
/// A name with no dot, such as abc, is kept as that name.
/// A domain, including one taken from a pasted link, is kept as that domain.
public func normalizeHost(_ input: String) -> HostParse {
    var raw = input.trimmingCharacters(in: .whitespacesAndNewlines)
    if raw.isEmpty { return .rejected(.empty) }
    if raw.hasPrefix("*.") { raw.removeFirst(2) }

    guard let extracted = extractHost(raw) else { return .rejected(.notADomain) }
    var host = extracted.trimmingCharacters(in: .whitespacesAndNewlines)
        .trimmingCharacters(in: CharacterSet(charactersIn: "."))
        .lowercased()
    if host.hasPrefix("www."), host.count > 4 {
        host.removeFirst(4)
    }
    if host.isEmpty { return .rejected(.notADomain) }
    if host.contains(":") || matches(ipv4, host) {
        return .rejected(.ipAddress)
    }
    // STD3: an ASCII space or other symbol is not a domain, even when there is no dot.
    if host.unicodeScalars.contains(where: { scalar in
        guard scalar.value < 128 else { return false }
        let value = scalar.value
        let digit = value >= 48 && value <= 57
        let letter = value >= 97 && value <= 122
        return !(digit || letter || value == 45 || value == 46)
    }) {
        return .rejected(.notADomain)
    }

    let ascii: String
    do {
        ascii = try Punycode.encodeDomain(host).lowercased()
    } catch {
        return .rejected(.notADomain)
    }
    if ascii.count > 253 {
        return .rejected(.needsDomain)
    }
    let labels = ascii.split(separator: ".", omittingEmptySubsequences: false).map(String.init)
    if labels.contains(where: { $0.isEmpty || !matches(labelPattern, $0) }) {
        return .rejected(.notADomain)
    }
    return .ok(ascii)
}

public func hostMatches(queryName: String, rule: String) -> Bool {
    let query = queryName.trimmingCharacters(in: CharacterSet(charactersIn: ".")).lowercased()
    let blocked = rule.trimmingCharacters(in: CharacterSet(charactersIn: ".")).lowercased()
    if query.isEmpty || blocked.isEmpty { return false }
    if !blocked.contains(".") {
        return nameCovers(query: query, name: blocked)
    }
    return query == blocked || query.hasSuffix("." + blocked)
}

/// A name with no dot covers that exact label under any ending, plus subdomains.
/// There is no list of known endings, so abc.ws and abc.co.uk both count.
/// abcdef.com, xyzabc.com, and abc-def.com do not.
/// something.abc does not: the name is only the final label.
private func nameCovers(query: String, name: String) -> Bool {
    if name.isEmpty || name.contains(".") { return false }
    let labels = query.split(separator: ".").map(String.init)
    if labels.count < 2 { return false }
    return labels.dropLast().contains(name)
}

public func isNavigationHost(queryName: String, rule: String) -> Bool {
    hostMatches(queryName: queryName, rule: rule)
}

public func encodeSites(_ sites: [String]) -> String {
    sites.joined(separator: "\n")
}

public func decodeSites(_ raw: String) -> [String] {
    var seen = [String]()
    var known = Set<String>()
    for line in raw.split(separator: "\n", omittingEmptySubsequences: false) {
        let trimmed = line.trimmingCharacters(in: .whitespacesAndNewlines)
        if trimmed.isEmpty || known.contains(trimmed) { continue }
        known.insert(trimmed)
        seen.append(trimmed)
    }
    return seen
}

public enum SiteEdit: Equatable {
    case saved([String])
    case duplicate
    case invalid(HostReject)
}

public let maxGoalLength = 80

public func trimmedGoal(_ raw: String) -> String? {
    let name = String(raw.trimmingCharacters(in: .whitespacesAndNewlines).prefix(maxGoalLength))
    return name.isEmpty ? nil : name
}

public func addSite(raw: String, to sites: [String]) -> SiteEdit {
    switch normalizeHost(raw) {
    case let .rejected(reason):
        return .invalid(reason)
    case let .ok(host):
        if sites.contains(where: { $0.caseInsensitiveCompare(host) == .orderedSame }) {
            return .duplicate
        }
        return .saved(sites + [host])
    }
}

public func replaceSite(previous: String, raw: String, in sites: [String]) -> SiteEdit {
    switch normalizeHost(raw) {
    case let .rejected(reason):
        return .invalid(reason)
    case let .ok(host):
        let clash = sites.contains { existing in
            existing.caseInsensitiveCompare(host) == .orderedSame &&
                existing.caseInsensitiveCompare(previous) != .orderedSame
        }
        if clash { return .duplicate }
        var seen = Set<String>()
        var updated = [String]()
        for existing in sites {
            let next = existing.caseInsensitiveCompare(previous) == .orderedSame ? host : existing
            if seen.insert(next.lowercased()).inserted {
                updated.append(next)
            }
        }
        return .saved(updated)
    }
}

public func removeSite(_ host: String, from sites: [String]) -> [String] {
    sites.filter { $0.caseInsensitiveCompare(host) != .orderedSame }
}

private func extractHost(_ raw: String) -> String? {
    let looksLikeURI = raw.contains("://") || raw.contains("/") || raw.contains("?") || raw.contains("#")
    if !looksLikeURI {
        let beforePort = raw.split(separator: ":", maxSplits: 1, omittingEmptySubsequences: false).first.map(String.init) ?? raw
        let trimmed = beforePort.trimmingCharacters(in: .whitespacesAndNewlines)
        return trimmed.isEmpty ? nil : trimmed
    }
    let withScheme = raw.contains("://") ? raw : "https://" + raw
    return authorityHost(withScheme)
}

private func authorityHost(_ withScheme: String) -> String? {
    guard let range = withScheme.range(of: "://") else { return nil }
    var authority = String(withScheme[range.upperBound...])
    if let cut = authority.firstIndex(where: { $0 == "/" || $0 == "?" || $0 == "#" }) {
        authority = String(authority[..<cut])
    }
    if let at = authority.lastIndex(of: "@") {
        authority = String(authority[authority.index(after: at)...])
    }
    if let colon = authority.firstIndex(of: ":"), !authority.hasPrefix("[") {
        authority = String(authority[..<colon])
    }
    let trimmed = authority.trimmingCharacters(in: .whitespacesAndNewlines)
    return trimmed.isEmpty ? nil : trimmed
}

private func matches(_ expression: NSRegularExpression, _ text: String) -> Bool {
    let range = NSRange(text.startIndex..., in: text)
    return expression.firstMatch(in: text, options: [], range: range) != nil
}

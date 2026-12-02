import Foundation

enum IDNAError: Error {
    case invalid
}

/// Punycode (RFC 3492) for one domain label. ASCII labels are returned unchanged.
enum Punycode {
    private static let base = 36
    private static let tmin = 1
    private static let tmax = 26
    private static let skew = 38
    private static let damp = 700
    private static let initialBias = 72
    private static let initialN = 128
    private static let delimiter: UnicodeScalar = "-"

    static func encodeDomain(_ host: String) throws -> String {
        let labels = host.split(separator: ".", omittingEmptySubsequences: false).map(String.init)
        if labels.contains(where: \.isEmpty) { throw IDNAError.invalid }
        return try labels.map { try encodeLabel($0) }.joined(separator: ".")
    }

    static func encodeLabel(_ label: String) throws -> String {
        let scalars = Array(label.unicodeScalars)
        if scalars.allSatisfy({ $0.value < 128 }) {
            return label
        }
        var output = ""
        var basicCount = 0
        for scalar in scalars where scalar.value < 128 {
            output.unicodeScalars.append(scalar)
            basicCount += 1
        }
        if basicCount > 0 {
            output.unicodeScalars.append(delimiter)
        }

        var n = initialN
        var delta = 0
        var bias = initialBias
        var handled = basicCount
        while handled < scalars.count {
            var next = Int.max
            for scalar in scalars where Int(scalar.value) >= n {
                next = min(next, Int(scalar.value))
            }
            if next == Int.max { throw IDNAError.invalid }
            let span = next - n
            if handled + 1 > 0, span > (Int.max - delta) / (handled + 1) {
                throw IDNAError.invalid
            }
            delta += span * (handled + 1)
            n = next
            for scalar in scalars {
                let code = Int(scalar.value)
                if code < n {
                    if delta == Int.max { throw IDNAError.invalid }
                    delta += 1
                } else if code == n {
                    var q = delta
                    var k = base
                    while true {
                        let t: Int
                        if k <= bias {
                            t = tmin
                        } else if k >= bias + tmax {
                            t = tmax
                        } else {
                            t = k - bias
                        }
                        if q < t { break }
                        output.unicodeScalars.append(digit(t + (q - t) % (base - t)))
                        q = (q - t) / (base - t)
                        k += base
                    }
                    output.unicodeScalars.append(digit(q))
                    bias = adapt(delta: delta, numPoints: handled + 1, firstTime: handled == basicCount)
                    delta = 0
                    handled += 1
                }
            }
            delta += 1
            n += 1
        }
        return "xn--" + output
    }

    static func decodeLabel(_ label: String) -> String? {
        let lower = label.lowercased()
        guard lower.hasPrefix("xn--") else { return label }
        let body = String(lower.dropFirst(4))
        let scalars = Array(body.unicodeScalars)
        guard let delimiterIndex = scalars.lastIndex(where: { $0 == delimiter }) else {
            return decodePunycodeBody(scalars, basic: [])
        }
        let basic = Array(scalars[..<delimiterIndex])
        if basic.contains(where: { $0.value >= 128 }) { return nil }
        let encoded = Array(scalars[scalars.index(after: delimiterIndex)...])
        return decodePunycodeBody(encoded, basic: basic)
    }

    private static func decodePunycodeBody(_ encoded: [UnicodeScalar], basic: [UnicodeScalar]) -> String? {
        var output = basic.map(\.value)
        var n = initialN
        var i = 0
        var bias = initialBias
        var index = 0
        while index < encoded.count {
            let oldI = i
            var w = 1
            var k = base
            while true {
                if index >= encoded.count { return nil }
                guard let digit = digitValue(encoded[index]) else { return nil }
                index += 1
                if digit > (Int.max - i) / w { return nil }
                i += digit * w
                let t: Int
                if k <= bias {
                    t = tmin
                } else if k >= bias + tmax {
                    t = tmax
                } else {
                    t = k - bias
                }
                if digit < t { break }
                if w > Int.max / (base - t) { return nil }
                w *= base - t
                k += base
            }
            let points = output.count + 1
            bias = adapt(delta: i - oldI, numPoints: points, firstTime: oldI == 0)
            n += i / points
            i %= points
            if n > 0x10FFFF { return nil }
            output.insert(UInt32(n), at: i)
            i += 1
        }
        return String(String.UnicodeScalarView(output.compactMap(UnicodeScalar.init)))
    }

    private static func adapt(delta: Int, numPoints: Int, firstTime: Bool) -> Int {
        var delta = firstTime ? delta / damp : delta / 2
        delta += delta / numPoints
        var k = 0
        while delta > ((base - tmin) * tmax) / 2 {
            delta /= base - tmin
            k += base
        }
        return k + (((base - tmin + 1) * delta) / (delta + skew))
    }

    private static func digit(_ value: Int) -> UnicodeScalar {
        if value < 26 {
            return UnicodeScalar(value + 97)!
        }
        return UnicodeScalar(value - 26 + 48)!
    }

    private static func digitValue(_ scalar: UnicodeScalar) -> Int? {
        if scalar.value >= 48 && scalar.value <= 57 { return Int(scalar.value) - 22 }
        if scalar.value >= 65 && scalar.value <= 90 { return Int(scalar.value) - 65 }
        if scalar.value >= 97 && scalar.value <= 122 { return Int(scalar.value) - 97 }
        return nil
    }
}

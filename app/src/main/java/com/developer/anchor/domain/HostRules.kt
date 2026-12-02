package com.developer.anchor.domain

import java.net.IDN
import java.net.URI

enum class HostReject {
    Empty,
    NotADomain,
    IpAddress,
    NeedsDomain,
}

sealed class HostParse {
    data class Ok(val host: String) : HostParse()
    data class Rejected(val reason: HostReject) : HostParse()
}

private val ipv4 = Regex("""^(\d{1,3})\.(\d{1,3})\.(\d{1,3})\.(\d{1,3})$""")
private val label = Regex("""^[a-z0-9]([a-z0-9-]{0,61}[a-z0-9])?$""")

/**
 * Turns whatever the user typed or pasted into a lowercase rule.
 * A leading www. is removed.
 * A name with no dot, such as abc, is kept as that name.
 * A domain, including one taken from a pasted link, is kept as that domain.
 */
fun normalizeHost(input: String): HostParse {
    var raw = input.trim()
    if (raw.isEmpty()) {
        return HostParse.Rejected(HostReject.Empty)
    }
    if (raw.startsWith("*.")) raw = raw.removePrefix("*.")

    val hostFromInput = extractHost(raw) ?: return HostParse.Rejected(HostReject.NotADomain)
    var host = hostFromInput.trim().trim('.').lowercase()
    if (host.startsWith("www.") && host.length > 4) {
        host = host.removePrefix("www.")
    }
    if (host.isEmpty()) return HostParse.Rejected(HostReject.NotADomain)
    if (host.contains(':') || ipv4.matches(host)) {
        return HostParse.Rejected(HostReject.IpAddress)
    }

    val ascii = try {
        IDN.toASCII(host, IDN.USE_STD3_ASCII_RULES).lowercase()
    } catch (_: IllegalArgumentException) {
        return HostParse.Rejected(HostReject.NotADomain)
    }
    if (ascii.length > 253) {
        return HostParse.Rejected(HostReject.NeedsDomain)
    }
    val labels = ascii.split('.')
    if (labels.any { it.isEmpty() || !label.matches(it) }) {
        return HostParse.Rejected(HostReject.NotADomain)
    }
    return HostParse.Ok(ascii)
}

fun hostMatches(queryName: String, rule: String): Boolean {
    val query = queryName.trim('.').lowercase()
    val blocked = rule.trim('.').lowercase()
    if (query.isEmpty() || blocked.isEmpty()) return false
    if (!blocked.contains('.')) {
        return nameCovers(query, blocked)
    }
    return query == blocked || query.endsWith(".$blocked")
}

/**
 * A name with no dot covers that exact label under any ending, plus subdomains.
 * There is no list of known endings, so abc.ws and abc.co.uk both count.
 * abcdef.com, xyzabc.com, and abc-def.com do not.
 * something.abc does not: the name is only the final label.
 */
private fun nameCovers(query: String, name: String): Boolean {
    if (name.isEmpty() || name.contains('.')) return false
    val labels = query.split('.')
    if (labels.size < 2) return false
    return labels.dropLast(1).any { it == name }
}

/**
 * A lookup that should open the pause.
 * A domain rule counts that domain and every subdomain, including www, m, and old.
 * A name with no dot counts that name under any ending, and subdomains of it.
 * A different name, such as preview.redd.it for a reddit.com rule, does not.
 * something.abc does not count for a name rule of abc.
 */
fun isNavigationHost(queryName: String, rule: String): Boolean = hostMatches(queryName, rule)

fun encodeSites(sites: List<String>): String = sites.joinToString("\n")

fun decodeSites(raw: String): List<String> {
    val seen = LinkedHashSet<String>()
    raw.lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.forEach { seen.add(it) }
    return seen.toList()
}

private fun extractHost(raw: String): String? {
    val looksLikeUri = raw.contains("://") || raw.contains('/') || raw.contains('?') || raw.contains('#')
    if (!looksLikeUri) {
        return raw.substringBefore(':').trim()
    }
    val withScheme = if (raw.contains("://")) raw else "https://$raw"
    val parsed = try {
        URI(withScheme).host
    } catch (_: Exception) {
        null
    }
    if (!parsed.isNullOrBlank()) return parsed
    // java.net.URI drops non-ASCII hosts, so pull the authority out directly.
    val authority = withScheme.substringAfter("://")
        .substringBefore('/')
        .substringBefore('?')
        .substringBefore('#')
        .substringAfter('@')
        .substringBefore(':')
    return authority.trim().ifBlank { null }
}

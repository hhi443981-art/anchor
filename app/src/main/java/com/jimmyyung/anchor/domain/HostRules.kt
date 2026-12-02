package com.jimmyyung.anchor.domain

import java.net.IDN
import java.net.URI

sealed class HostParse {
    data class Ok(val host: String) : HostParse()
    data class Rejected(val reason: String) : HostParse()
}

private val ipv4 = Regex("""^(\d{1,3})\.(\d{1,3})\.(\d{1,3})\.(\d{1,3})$""")
private val label = Regex("""^[a-z0-9]([a-z0-9-]{0,61}[a-z0-9])?$""")

/**
 * Turns whatever the user typed or pasted into a lowercase domain.
 * A leading www. is removed so the rule also covers the bare domain and its subdomains.
 */
fun normalizeHost(input: String): HostParse {
    var raw = input.trim()
    if (raw.isEmpty()) {
        return HostParse.Rejected("Enter a domain, like example.com.")
    }
    if (raw.startsWith("*.")) raw = raw.removePrefix("*.")

    val hostFromInput = extractHost(raw) ?: return HostParse.Rejected("That doesn't look like a domain.")
    var host = hostFromInput.trim().trim('.').lowercase()
    if (host.startsWith("www.") && host.length > 4) {
        host = host.removePrefix("www.")
    }
    if (host.isEmpty()) return HostParse.Rejected("That doesn't look like a domain.")
    if (host.contains(':') || ipv4.matches(host)) {
        return HostParse.Rejected("Anchor watches domain names, not IP addresses.")
    }

    val ascii = try {
        IDN.toASCII(host, IDN.USE_STD3_ASCII_RULES).lowercase()
    } catch (_: IllegalArgumentException) {
        return HostParse.Rejected("That doesn't look like a domain.")
    }
    if (ascii.length > 253 || !ascii.contains('.')) {
        return HostParse.Rejected("Enter a full domain, like example.com.")
    }
    val labels = ascii.split('.')
    if (labels.any { it.isEmpty() || !label.matches(it) }) {
        return HostParse.Rejected("That doesn't look like a domain.")
    }
    return HostParse.Ok(ascii)
}

fun hostMatches(queryName: String, rule: String): Boolean {
    val query = queryName.trim('.').lowercase()
    val blocked = rule.trim('.').lowercase()
    if (query.isEmpty() || blocked.isEmpty()) return false
    return query == blocked || query.endsWith(".$blocked")
}

/**
 * A lookup that should open the pause.
 * The listed domain and every subdomain of it count, including www, m, and old.
 * A different name, such as preview.redd.it for a reddit.com rule, does not.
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

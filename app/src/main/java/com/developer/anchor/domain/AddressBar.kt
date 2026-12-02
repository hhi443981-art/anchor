package com.developer.anchor.domain

import java.net.URI

private val ignoredSchemes = listOf(
    "chrome:",
    "about:",
    "edge:",
    "brave:",
    "opera:",
    "file:",
    "view-source:",
    "javascript:",
    "data:",
    "blob:",
)

/**
 * Reads a host out of browser address-bar text.
 * Search phrases and browser-internal pages are ignored.
 */
fun textToHost(text: String?): String? {
    if (text.isNullOrBlank()) return null
    val trimmed = text.trim()
    if (trimmed.length > 300) return null
    val lower = trimmed.lowercase()
    if (ignoredSchemes.any { lower.startsWith(it) }) return null
    val hasSpace = trimmed.any { it.isWhitespace() }
    if (hasSpace && !lower.contains("://")) return null

    val host = try {
        val withScheme = if (lower.contains("://")) trimmed else "https://$trimmed"
        URI(withScheme).host
    } catch (_: Exception) {
        null
    } ?: return null

    val cleaned = host.trim().trim('.').lowercase()
    if (cleaned.isEmpty() || !cleaned.contains('.') || cleaned.contains("..")) return null
    return cleaned
}

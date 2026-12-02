package com.developer.anchor.domain

import java.net.URI
import java.security.MessageDigest

const val ANCHOR_APPLICATION_ID = "com.developer.anchor"

/** Public releases only. No token is sent. */
const val RELEASES_API = "https://api.github.com/repos/hhi443981-art/anchor/releases/latest"

enum class UpdateStatus {
    Idle,
    Checking,
    UpToDate,
    UpdateAvailable,
    Downloading,
    ReadyToInstall,
    NeedsInstallPermission,
    HandedToInstaller,
    NoRelease,
    CheckFailed,
    DownloadFailed,
    NotInstallable,
    InstallFailed,
}

data class RemoteApk(
    val versionName: String,
    val versionCode: Long?,
    val url: String,
)

data class UpdateDecision(
    val status: UpdateStatus,
    val downloadUrl: String? = null,
    val remoteVersionName: String? = null,
    val remoteVersionCode: Long? = null,
) {
    val versionLabel: String?
        get() {
            val name = remoteVersionName ?: return null
            val code = remoteVersionCode
            return if (code != null) "$name ($code)" else name
        }
}

sealed class ReleaseFetch {
    data class Found(val body: String) : ReleaseFetch()
    data object None : ReleaseFetch()
    data object Failed : ReleaseFetch()
}

enum class DownloadHop {
    Start,
    Cdn,
    Rejected,
}

enum class InstallGate {
    Ok,
    NotThisApp,
    NotNewer,
    SignatureMismatch,
    Unreadable,
}

fun compareVersionNames(left: String, right: String): Int {
    val a = versionParts(left)
    val b = versionParts(right)
    val count = maxOf(a.size, b.size)
    for (index in 0 until count) {
        val cmp = a.getOrElse(index) { 0 }.compareTo(b.getOrElse(index) { 0 })
        if (cmp != 0) return cmp
    }
    return 0
}

fun versionNameFromTag(tag: String): String? {
    val match = Regex("""^v?(\d+(?:\.\d+)*)$""", RegexOption.IGNORE_CASE).matchEntire(tag.trim())
        ?: return null
    return match.groupValues[1]
}

fun versionFromAssetName(name: String): Pair<String, Long>? {
    val match = Regex(
        """^anchor-(\d+(?:\.\d+)*)-(\d+)\.apk$""",
        RegexOption.IGNORE_CASE,
    ).matchEntire(name.trim()) ?: return null
    val code = match.groupValues[2].toLongOrNull() ?: return null
    if (code <= 0L) return null
    return match.groupValues[1] to code
}

/**
 * Accept only an APK on this repository's release download path.
 * Other hosts, other repositories, and non-APK files are ignored.
 */
fun officialApkUrl(raw: String): String? {
    if (raw.isBlank() || raw.length > 500) return null
    val uri = try {
        URI(raw)
    } catch (_: Exception) {
        return null
    }
    if (!uri.scheme.equals("https", ignoreCase = true)) return null
    if (uri.userInfo != null || uri.query != null || uri.fragment != null) return null
    if (!uri.host.equals("github.com", ignoreCase = true)) return null
    val path = uri.path ?: return null
    val prefix = "/hhi443981-art/anchor/releases/download/"
    if (!path.startsWith(prefix)) return null
    val rest = path.removePrefix(prefix)
    if (rest.contains('\\')) return null
    val parts = rest.split('/')
    if (parts.size != 2) return null
    if (!segmentOk(parts[0]) || !segmentOk(parts[1])) return null
    if (!parts[1].endsWith(".apk", ignoreCase = true)) return null
    return raw
}

fun downloadHop(raw: String): DownloadHop {
    if (officialApkUrl(raw) != null) return DownloadHop.Start
    val uri = try {
        URI(raw)
    } catch (_: Exception) {
        return DownloadHop.Rejected
    }
    if (!uri.scheme.equals("https", ignoreCase = true)) return DownloadHop.Rejected
    if (uri.userInfo != null) return DownloadHop.Rejected
    val host = uri.host?.lowercase() ?: return DownloadHop.Rejected
    return if (
        host == "release-assets.githubusercontent.com" ||
        host == "objects.githubusercontent.com"
    ) {
        DownloadHop.Cdn
    } else {
        DownloadHop.Rejected
    }
}

fun apiRedirectAllowed(raw: String): Boolean {
    val uri = try {
        URI(raw)
    } catch (_: Exception) {
        return false
    }
    if (!uri.scheme.equals("https", ignoreCase = true)) return false
    if (uri.userInfo != null) return false
    if (!uri.host.equals("api.github.com", ignoreCase = true)) return false
    val path = uri.path ?: return false
    return path == "/repos/hhi443981-art/anchor/releases/latest" ||
        path == "/repos/hhi443981-art/anchor/releases/latest/"
}

fun remoteApks(json: String): List<RemoteApk> {
    val root = parseJson(json) as? Map<*, *> ?: throw JsonParseException()
    val tagName = (root["tag_name"] as? String)?.let(::versionNameFromTag)
    val assets = root["assets"] as? List<*> ?: return emptyList()
    val found = ArrayList<RemoteApk>()
    for (item in assets) {
        val asset = item as? Map<*, *> ?: continue
        val name = asset["name"] as? String ?: continue
        val rawUrl = asset["browser_download_url"] as? String ?: continue
        val url = officialApkUrl(rawUrl) ?: continue
        val named = versionFromAssetName(name)
        val versionName = named?.first ?: tagName ?: continue
        found += RemoteApk(versionName = versionName, versionCode = named?.second, url = url)
    }
    return found
}

fun decideUpdate(installedName: String, installedCode: Long, release: RemoteApk): UpdateDecision {
    val nameCmp = compareVersionNames(release.versionName, installedName)
    val code = release.versionCode
    if (code != null) {
        if (code > installedCode) return available(release)
        if (nameCmp > 0) return UpdateDecision(UpdateStatus.NotInstallable)
        return UpdateDecision(UpdateStatus.UpToDate)
    }
    return if (nameCmp > 0) available(release) else UpdateDecision(UpdateStatus.UpToDate)
}

fun decideFromApks(installedName: String, installedCode: Long, apks: List<RemoteApk>): UpdateDecision {
    if (apks.isEmpty()) return UpdateDecision(UpdateStatus.NoRelease)
    val decisions = apks.map { decideUpdate(installedName, installedCode, it) }
    val available = decisions.filter { it.status == UpdateStatus.UpdateAvailable }
    if (available.isNotEmpty()) {
        return available.maxWith(
            Comparator { left, right ->
                val byCode = (left.remoteVersionCode ?: -1L).compareTo(right.remoteVersionCode ?: -1L)
                if (byCode != 0) {
                    byCode
                } else {
                    compareVersionNames(left.remoteVersionName.orEmpty(), right.remoteVersionName.orEmpty())
                }
            },
        )
    }
    if (decisions.any { it.status == UpdateStatus.UpToDate }) {
        return UpdateDecision(UpdateStatus.UpToDate)
    }
    return UpdateDecision(UpdateStatus.NotInstallable)
}

fun interpretReleaseBody(body: String, installedName: String, installedCode: Long): UpdateDecision {
    val apks = try {
        remoteApks(body)
    } catch (_: Exception) {
        return UpdateDecision(UpdateStatus.CheckFailed)
    }
    return decideFromApks(installedName, installedCode, apks)
}

fun interpretFetch(fetch: ReleaseFetch, installedName: String, installedCode: Long): UpdateDecision {
    return when (fetch) {
        ReleaseFetch.Failed -> UpdateDecision(UpdateStatus.CheckFailed)
        ReleaseFetch.None -> UpdateDecision(UpdateStatus.NoRelease)
        is ReleaseFetch.Found -> interpretReleaseBody(fetch.body, installedName, installedCode)
    }
}

fun installGate(
    archivePackage: String?,
    archiveVersionCode: Long?,
    archiveSignatures: List<String>,
    installedPackage: String,
    installedVersionCode: Long,
    installedSignatures: List<String>,
): InstallGate {
    if (archivePackage.isNullOrBlank() || archiveVersionCode == null || archiveVersionCode <= 0L) {
        return InstallGate.Unreadable
    }
    if (archivePackage != installedPackage || archivePackage != ANCHOR_APPLICATION_ID) {
        return InstallGate.NotThisApp
    }
    if (archiveVersionCode <= installedVersionCode) return InstallGate.NotNewer
    // A readable mismatch is rejected here. If the certificates cannot be read,
    // Android still refuses a different signature when it installs the file.
    if (archiveSignatures.isNotEmpty() &&
        installedSignatures.isNotEmpty() &&
        archiveSignatures.toSet() != installedSignatures.toSet()
    ) {
        return InstallGate.SignatureMismatch
    }
    return InstallGate.Ok
}

fun sha256Hex(bytes: ByteArray): String {
    val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
    return digest.joinToString("") { byte -> "%02x".format(byte) }
}

private fun available(release: RemoteApk) = UpdateDecision(
    status = UpdateStatus.UpdateAvailable,
    downloadUrl = release.url,
    remoteVersionName = release.versionName,
    remoteVersionCode = release.versionCode,
)

private fun versionParts(name: String): List<Int> {
    val cleaned = name.trim().removePrefix("v").removePrefix("V")
    if (cleaned.isEmpty()) return emptyList()
    return cleaned.split('.').map { token -> token.takeWhile { it.isDigit() }.toIntOrNull() ?: 0 }
}

private fun segmentOk(segment: String): Boolean {
    if (segment.isBlank()) return false
    if (segment == "." || segment == "..") return false
    return !segment.contains('\u0000')
}

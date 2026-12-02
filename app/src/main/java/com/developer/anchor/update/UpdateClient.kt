package com.developer.anchor.update

import android.app.Activity
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.developer.anchor.domain.DownloadHop
import com.developer.anchor.domain.InstallGate
import com.developer.anchor.domain.RELEASES_API
import com.developer.anchor.domain.ReleaseFetch
import com.developer.anchor.domain.UpdateStatus
import com.developer.anchor.domain.apiRedirectAllowed
import com.developer.anchor.domain.downloadHop
import com.developer.anchor.domain.installGate
import com.developer.anchor.domain.interpretFetch
import com.developer.anchor.domain.officialApkUrl
import com.developer.anchor.domain.sha256Hex
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URI

data class UpdateUi(
    val status: UpdateStatus = UpdateStatus.Idle,
    val versionLabel: String? = null,
    val downloadUrl: String? = null,
    val apkPath: String? = null,
)

/**
 * Reads the public GitHub releases API for this repository and, only after
 * the user asks, downloads an APK whose address is that repository's own
 * release. No token is used. A failed check leaves the installed app alone.
 */
class UpdateClient(context: Context) {
    private val context = context.applicationContext

    suspend fun check(): UpdateUi = withContext(Dispatchers.IO) {
        try {
            val (name, code) = installedVersion()
            val decision = interpretFetch(fetchLatest(), name, code)
            UpdateUi(
                status = decision.status,
                versionLabel = decision.versionLabel,
                downloadUrl = decision.downloadUrl,
            )
        } catch (_: Exception) {
            UpdateUi(status = UpdateStatus.CheckFailed)
        }
    }

    suspend fun download(offer: UpdateUi): UpdateUi = withContext(Dispatchers.IO) {
        val url = offer.downloadUrl
        if (url == null || officialApkUrl(url) == null) {
            return@withContext UpdateUi(status = UpdateStatus.NotInstallable)
        }
        val file = File(updatesDir(), APK_NAME)
        try {
            updatesDir().listFiles()?.forEach { it.delete() }
            if (!downloadApk(url, file)) {
                file.delete()
                return@withContext offer.copy(status = UpdateStatus.DownloadFailed, apkPath = null)
            }
            when (gateFor(file)) {
                InstallGate.Ok -> {
                    val needsPermission = !context.packageManager.canRequestPackageInstalls()
                    offer.copy(
                        status = if (needsPermission) {
                            UpdateStatus.NeedsInstallPermission
                        } else {
                            UpdateStatus.ReadyToInstall
                        },
                        apkPath = file.absolutePath,
                    )
                }
                InstallGate.NotNewer -> {
                    file.delete()
                    UpdateUi(status = UpdateStatus.UpToDate)
                }
                else -> {
                    file.delete()
                    UpdateUi(status = UpdateStatus.NotInstallable)
                }
            }
        } catch (_: Exception) {
            file.delete()
            offer.copy(status = UpdateStatus.DownloadFailed, apkPath = null)
        }
    }

    fun launchInstaller(activity: Activity, ui: UpdateUi): UpdateUi {
        val path = ui.apkPath ?: return ui.copy(status = UpdateStatus.InstallFailed, apkPath = null)
        val file = File(path)
        if (!file.isFile) return ui.copy(status = UpdateStatus.InstallFailed, apkPath = null)
        if (!activity.packageManager.canRequestPackageInstalls()) {
            return ui.copy(status = UpdateStatus.NeedsInstallPermission)
        }
        return try {
            val uri = FileProvider.getUriForFile(activity, "${activity.packageName}.files", file)
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, APK_MIME)
                clipData = ClipData.newRawUri("Anchor", uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            activity.startActivity(intent)
            ui.copy(status = UpdateStatus.HandedToInstaller)
        } catch (_: Exception) {
            ui.copy(status = UpdateStatus.InstallFailed)
        }
    }

    fun openUnknownSources(activity: Activity) {
        val intent = Intent(
            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
            Uri.parse("package:${activity.packageName}"),
        )
        try {
            activity.startActivity(intent)
        } catch (_: Exception) {
            try {
                activity.startActivity(Intent(Settings.ACTION_SECURITY_SETTINGS))
            } catch (_: Exception) {
                // The screen still explains that declining leaves Anchor as it is.
            }
        }
    }

    private fun installedVersion(): Pair<String, Long> {
        val info = context.packageManager.getPackageInfo(context.packageName, 0)
        return (info.versionName ?: "") to versionCodeOf(info)
    }

    private fun gateFor(file: File): InstallGate {
        val flags = signingFlags()
        val archive = context.packageManager.getPackageArchiveInfo(file.absolutePath, flags)
        val installed = context.packageManager.getPackageInfo(context.packageName, flags)
        val archiveFacts = archive?.let(::facts)
        val installedFacts = facts(installed)
        return installGate(
            archivePackage = archiveFacts?.first,
            archiveVersionCode = archiveFacts?.second,
            archiveSignatures = archiveFacts?.third.orEmpty(),
            installedPackage = installedFacts.first,
            installedVersionCode = installedFacts.second,
            installedSignatures = installedFacts.third,
        )
    }

    private fun facts(info: PackageInfo): Triple<String, Long, List<String>> {
        return Triple(info.packageName ?: "", versionCodeOf(info), signerHashes(info))
    }

    private fun versionCodeOf(info: PackageInfo): Long {
        return if (Build.VERSION.SDK_INT >= 28) {
            info.longVersionCode
        } else {
            @Suppress("DEPRECATION")
            info.versionCode.toLong()
        }
    }

    private fun signerHashes(info: PackageInfo): List<String> {
        val signatures = if (Build.VERSION.SDK_INT >= 28) {
            val signing = info.signingInfo ?: return emptyList()
            if (signing.hasMultipleSigners()) {
                signing.apkContentsSigners?.toList().orEmpty()
            } else {
                val current = signing.signingCertificateHistory?.lastOrNull()
                if (current == null) emptyList() else listOf(current)
            }
        } else {
            @Suppress("DEPRECATION")
            info.signatures?.toList().orEmpty()
        }
        return signatures.map { sha256Hex(it.toByteArray()) }
    }

    private fun signingFlags(): Int {
        return if (Build.VERSION.SDK_INT >= 28) {
            PackageManager.GET_SIGNING_CERTIFICATES
        } else {
            @Suppress("DEPRECATION")
            PackageManager.GET_SIGNATURES
        }
    }

    private fun updatesDir(): File = File(context.cacheDir, "updates").apply { mkdirs() }

    private fun fetchLatest(): ReleaseFetch {
        var url = RELEASES_API
        repeat(API_REDIRECTS) {
            val connection = open(url)
            connection.setRequestProperty("Accept", "application/vnd.github+json")
            try {
                when (val code = connection.responseCode) {
                    404 -> return ReleaseFetch.None
                    200 -> {
                        val body = connection.inputStream.bufferedReader().use { it.readText() }
                        if (body.length > MAX_RELEASE_JSON) return ReleaseFetch.Failed
                        return ReleaseFetch.Found(body)
                    }
                    in 300..399 -> {
                        val location = connection.getHeaderField("Location") ?: return ReleaseFetch.Failed
                        val next = resolve(url, location)
                        if (!apiRedirectAllowed(next)) return ReleaseFetch.Failed
                        url = next
                    }
                    else -> return ReleaseFetch.Failed
                }
            } catch (_: Exception) {
                return ReleaseFetch.Failed
            } finally {
                connection.disconnect()
            }
        }
        return ReleaseFetch.Failed
    }

    private fun downloadApk(startUrl: String, destination: File): Boolean {
        if (downloadHop(startUrl) != DownloadHop.Start) return false
        var url = startUrl
        repeat(APK_REDIRECTS) { hop ->
            if (downloadHop(url) == DownloadHop.Rejected) return false
            if (hop == 0 && downloadHop(url) != DownloadHop.Start) return false
            val connection = open(url)
            connection.readTimeout = APK_READ_TIMEOUT_MS
            try {
                val code = connection.responseCode
                if (code in 300..399) {
                    val location = connection.getHeaderField("Location") ?: return false
                    url = resolve(url, location)
                    return@repeat
                }
                if (code != 200) return false
                if (connection.contentLengthLong > MAX_APK_BYTES) return false
                destination.parentFile?.mkdirs()
                connection.inputStream.use { input ->
                    FileOutputStream(destination).use { output ->
                        val buffer = ByteArray(8192)
                        var total = 0L
                        var checkedHeader = false
                        while (true) {
                            val read = input.read(buffer)
                            if (read < 0) break
                            if (!checkedHeader) {
                                if (read < 2 || buffer[0] != ZIP_P || buffer[1] != ZIP_K) return false
                                checkedHeader = true
                            }
                            total += read
                            if (total > MAX_APK_BYTES) return false
                            output.write(buffer, 0, read)
                        }
                        if (total < 4L) return false
                    }
                }
                return true
            } catch (_: Exception) {
                return false
            } finally {
                connection.disconnect()
            }
        }
        return false
    }

    private fun open(url: String): HttpURLConnection {
        val connection = (URI(url).toURL().openConnection() as HttpURLConnection)
        connection.instanceFollowRedirects = false
        connection.connectTimeout = CONNECT_TIMEOUT_MS
        connection.readTimeout = API_READ_TIMEOUT_MS
        connection.setRequestProperty("User-Agent", "Anchor")
        return connection
    }

    private fun resolve(base: String, location: String): String {
        return try {
            URI(base).resolve(location).toASCIIString()
        } catch (_: Exception) {
            ""
        }
    }

    private companion object {
        const val APK_NAME = "anchor-update.apk"
        const val APK_MIME = "application/vnd.android.package-archive"
        const val MAX_RELEASE_JSON = 1_000_000
        const val MAX_APK_BYTES = 80L * 1024L * 1024L
        const val API_REDIRECTS = 3
        const val APK_REDIRECTS = 5
        const val CONNECT_TIMEOUT_MS = 15_000
        const val API_READ_TIMEOUT_MS = 20_000
        const val APK_READ_TIMEOUT_MS = 60_000
        val ZIP_P = 'P'.code.toByte()
        val ZIP_K = 'K'.code.toByte()
    }
}

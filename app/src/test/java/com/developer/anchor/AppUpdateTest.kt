package com.developer.anchor

import com.developer.anchor.domain.ANCHOR_APPLICATION_ID
import com.developer.anchor.domain.DownloadHop
import com.developer.anchor.domain.InstallGate
import com.developer.anchor.domain.RELEASES_API
import com.developer.anchor.domain.ReleaseFetch
import com.developer.anchor.domain.UpdateStatus
import com.developer.anchor.domain.apiRedirectAllowed
import com.developer.anchor.domain.compareVersionNames
import com.developer.anchor.domain.downloadHop
import com.developer.anchor.domain.installGate
import com.developer.anchor.domain.interpretFetch
import com.developer.anchor.domain.officialApkUrl
import java.net.URI
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppUpdateTest {
    @Test
    fun versionNamesCompareNumerically() {
        assertTrue(compareVersionNames("1.0.1", "1.0.0") > 0)
        assertTrue(compareVersionNames("1.0.10", "1.0.9") > 0)
        assertTrue(compareVersionNames("1.2.0", "1.1.9") > 0)
        assertEquals(0, compareVersionNames("v1.0.0", "1.0.0"))
        assertTrue(compareVersionNames("1.0.0", "1.0.1") < 0)
    }

    @Test
    fun alreadyUpToDateWhenTheReleaseIsNotNewer() {
        val decision = interpretFetch(
            ReleaseFetch.Found(releaseJson(tag = "v1.0.0", asset = "anchor-1.0.0-1.apk")),
            installedName = "1.0.0",
            installedCode = 1,
        )
        assertEquals(UpdateStatus.UpToDate, decision.status)
        assertNull(decision.downloadUrl)
    }

    @Test
    fun newerReleaseWithAnOfficialApkIsOffered() {
        val decision = interpretFetch(
            ReleaseFetch.Found(releaseJson(tag = "v1.0.1", asset = "anchor-1.0.1-2.apk")),
            installedName = "1.0.0",
            installedCode = 1,
        )
        assertEquals(UpdateStatus.UpdateAvailable, decision.status)
        assertEquals("1.0.1", decision.remoteVersionName)
        assertEquals(2L, decision.remoteVersionCode)
        assertEquals(
            "https://github.com/hhi443981-art/anchor/releases/download/v1.0.1/anchor-1.0.1-2.apk",
            decision.downloadUrl,
        )
    }

    @Test
    fun aHigherNameWithTheSameVersionCodeIsNotInstallable() {
        val decision = interpretFetch(
            ReleaseFetch.Found(releaseJson(tag = "v1.0.1", asset = "anchor-1.0.1-1.apk")),
            installedName = "1.0.0",
            installedCode = 1,
        )
        assertEquals(UpdateStatus.NotInstallable, decision.status)
        assertNull(decision.downloadUrl)
    }

    @Test
    fun aHigherVersionCodeIsNewerEvenWhenTheNameMatches() {
        val decision = interpretFetch(
            ReleaseFetch.Found(releaseJson(tag = "v1.0.0", asset = "anchor-1.0.0-2.apk")),
            installedName = "1.0.0",
            installedCode = 1,
        )
        assertEquals(UpdateStatus.UpdateAvailable, decision.status)
        assertEquals(2L, decision.remoteVersionCode)
    }

    @Test
    fun anUnnumberedApkUsesTheTagAndCanStillBeNewer() {
        val decision = interpretFetch(
            ReleaseFetch.Found(releaseJson(tag = "v1.1.0", asset = "app.apk")),
            installedName = "1.0.0",
            installedCode = 1,
        )
        assertEquals(UpdateStatus.UpdateAvailable, decision.status)
        assertNull(decision.remoteVersionCode)
        assertTrue(decision.downloadUrl!!.endsWith("/app.apk"))
    }

    @Test
    fun noReleaseAndAFailedCheckLeaveTheInstallAlone() {
        assertEquals(
            UpdateStatus.NoRelease,
            interpretFetch(ReleaseFetch.None, "1.0.0", 1).status,
        )
        assertEquals(
            UpdateStatus.CheckFailed,
            interpretFetch(ReleaseFetch.Failed, "1.0.0", 1).status,
        )
        assertEquals(
            UpdateStatus.NoRelease,
            interpretFetch(ReleaseFetch.Found("""{"tag_name":"v9.0.0","assets":[]}"""), "1.0.0", 1).status,
        )
        assertEquals(
            UpdateStatus.CheckFailed,
            interpretFetch(ReleaseFetch.Found("not json"), "1.0.0", 1).status,
        )
    }

    @Test
    fun onlyThisRepositoriesReleaseApkIsAccepted() {
        val official = "https://github.com/hhi443981-art/anchor/releases/download/v1.0.1/anchor-1.0.1-2.apk"
        assertEquals(official, officialApkUrl(official))
        assertEquals(DownloadHop.Start, downloadHop(official))
        assertNull(officialApkUrl("http://github.com/hhi443981-art/anchor/releases/download/v1.0.1/anchor-1.0.1-2.apk"))
        assertNull(officialApkUrl("https://github.com/other/anchor/releases/download/v1.0.1/anchor-1.0.1-2.apk"))
        assertNull(officialApkUrl("https://example.com/anchor-1.0.1-2.apk"))
        assertNull(officialApkUrl("https://github.com/hhi443981-art/anchor/releases/download/v1.0.1/../../other.apk"))
        assertNull(officialApkUrl("https://github.com/hhi443981-art/anchor/releases/download/v1.0.1/notes.txt"))
        assertNull(officialApkUrl("https://api.github.com/repos/hhi443981-art/anchor/releases/assets/1"))
        val evil = interpretFetch(
            ReleaseFetch.Found(
                releaseJson(
                    tag = "v9.0.0",
                    asset = "anchor-9.0.0-9.apk",
                    url = "https://example.com/anchor-9.0.0-9.apk",
                ),
            ),
            installedName = "1.0.0",
            installedCode = 1,
        )
        assertEquals(UpdateStatus.NoRelease, evil.status)
        assertNull(evil.downloadUrl)
    }

    @Test
    fun downloadRedirectsStayOnGitHubAndTheApiStaysOnThisRepo() {
        assertEquals(
            DownloadHop.Cdn,
            downloadHop("https://release-assets.githubusercontent.com/github-production-release-asset/1"),
        )
        assertEquals(
            DownloadHop.Cdn,
            downloadHop("https://objects.githubusercontent.com/github-production-release-asset-2e65be/1"),
        )
        assertEquals(DownloadHop.Rejected, downloadHop("https://evil.example/file.apk"))
        assertEquals(DownloadHop.Rejected, downloadHop("http://objects.githubusercontent.com/file"))
        assertTrue(apiRedirectAllowed(RELEASES_API))
        assertTrue(!apiRedirectAllowed("https://example.com/repos/hhi443981-art/anchor/releases/latest"))
        val api = URI(RELEASES_API)
        assertEquals("https", api.scheme)
        assertEquals("api.github.com", api.host)
        assertEquals("/repos/hhi443981-art/anchor/releases/latest", api.path)
        assertNull(api.userInfo)
    }

    @Test
    fun anArchiveCanReplaceOnlyANewerBuildOfThisAppWithTheSameSignature() {
        val signature = listOf("abc")
        assertEquals(
            InstallGate.Ok,
            installGate("com.developer.anchor", 2, signature, ANCHOR_APPLICATION_ID, 1, signature),
        )
        assertEquals(
            InstallGate.NotNewer,
            installGate("com.developer.anchor", 1, signature, ANCHOR_APPLICATION_ID, 1, signature),
        )
        assertEquals(
            InstallGate.NotThisApp,
            installGate("com.example.other", 3, signature, ANCHOR_APPLICATION_ID, 1, signature),
        )
        assertEquals(
            InstallGate.SignatureMismatch,
            installGate("com.developer.anchor", 3, listOf("other"), ANCHOR_APPLICATION_ID, 1, signature),
        )
        assertEquals(
            InstallGate.Unreadable,
            installGate(null, null, emptyList(), ANCHOR_APPLICATION_ID, 1, signature),
        )
        assertEquals(
            InstallGate.Ok,
            installGate("com.developer.anchor", 2, emptyList(), ANCHOR_APPLICATION_ID, 1, signature),
        )
    }

    private fun releaseJson(
        tag: String,
        asset: String,
        url: String = "https://github.com/hhi443981-art/anchor/releases/download/$tag/$asset",
    ): String {
        return """
            {
              "tag_name": "$tag",
              "assets": [
                {"name": "$asset", "browser_download_url": "$url", "size": 12}
              ]
            }
        """.trimIndent()
    }
}

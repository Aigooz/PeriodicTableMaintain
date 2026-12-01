package io.github.periodictable.maintain.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateContractTest {
    private val sha256 = "A".repeat(64)

    @Test
    fun parseReleaseReadsRequiredGitHubFields() {
        val release = GitHubReleaseParser.parseRelease(releaseJson())

        assertEquals("v1.1.0", release.tagName)
        assertEquals("https://github.com/Aigooz/PeriodicTableMaintain/releases/tag/v1.1.0", release.pageUrl)
        assertEquals(2, release.assets.size)
        assertEquals("update.json", release.assets.first().name)
        assertEquals(
            "https://api.github.com/repos/Aigooz/PeriodicTableMaintain/releases/assets/1",
            release.assets.first().apiDownloadUrl,
        )
    }

    @Test
    fun resolveReleaseReturnsUpdateForNewerVerifiedVersion() {
        val result = GitHubReleaseParser.resolveRelease(
            release = GitHubReleaseParser.parseRelease(releaseJson()),
            manifestJson = manifestJson(),
            currentVersionCode = 1,
            applicationId = "io.github.periodictable.maintain.debug",
            apkAssetName = "periodic-table-maintain-debug.apk",
        )

        assertTrue(result is ReleaseLookupResult.UpdateAvailable)
        result as ReleaseLookupResult.UpdateAvailable
        assertEquals(2, result.manifest.versionCode)
        assertEquals(12345, result.asset.byteSize)
    }

    @Test
    fun sameVersionIsReportedAsUpToDate() {
        val result = GitHubReleaseParser.resolveRelease(
            release = GitHubReleaseParser.parseRelease(releaseJson()),
            manifestJson = manifestJson(),
            currentVersionCode = 2,
            applicationId = "io.github.periodictable.maintain.debug",
            apkAssetName = "periodic-table-maintain-debug.apk",
        )

        assertTrue(result is ReleaseLookupResult.UpToDate)
    }

    @Test
    fun prereleaseIsRejected() {
        val error = assertThrows(UpdateException::class.java) {
            GitHubReleaseParser.parseRelease(releaseJson(prerelease = true))
        }

        assertTrue(error.message.orEmpty().contains("预发布"))
    }

    @Test
    fun wrongApplicationIdIsRejected() {
        val error = assertThrows(UpdateException::class.java) {
            GitHubReleaseParser.resolveRelease(
                release = GitHubReleaseParser.parseRelease(releaseJson()),
                manifestJson = manifestJson(applicationId = "com.example.wrong"),
                currentVersionCode = 1,
                applicationId = "io.github.periodictable.maintain.debug",
                apkAssetName = "periodic-table-maintain-debug.apk",
            )
        }

        assertTrue(error.message.orEmpty().contains("applicationId"))
    }

    @Test
    fun gitHubAssetSizeMustMatchManifest() {
        val error = assertThrows(UpdateException::class.java) {
            GitHubReleaseParser.resolveRelease(
                release = GitHubReleaseParser.parseRelease(releaseJson(apkAssetSize = 12346)),
                manifestJson = manifestJson(),
                currentVersionCode = 1,
                applicationId = "io.github.periodictable.maintain.debug",
                apkAssetName = "periodic-table-maintain-debug.apk",
            )
        }

        assertTrue(error.message.orEmpty().contains("大小"))
    }

    @Test
    fun malformedSha256IsRejected() {
        val error = assertThrows(UpdateException::class.java) {
            GitHubReleaseParser.resolveRelease(
                release = GitHubReleaseParser.parseRelease(releaseJson()),
                manifestJson = manifestJson(sha256 = "not-a-sha"),
                currentVersionCode = 1,
                applicationId = "io.github.periodictable.maintain.debug",
                apkAssetName = "periodic-table-maintain-debug.apk",
            )
        }

        assertTrue(error.message.orEmpty().contains("SHA-256"))
    }

    @Test
    fun nonGitHubAssetHostIsRejected() {
        val error = assertThrows(UpdateException::class.java) {
            GitHubReleaseParser.parseRelease(
                releaseJson(
                    manifestUrl = "https://attacker.example/update.json",
                ),
            )
        }

        assertTrue(error.message.orEmpty().contains("主机"))
    }

    @Test
    fun gitHubReleaseAssetRedirectHostIsAllowed() {
        GitHubUpdateUrls.validate(
            "https://release-assets.githubusercontent.com/github-production-release-asset/example",
            "测试重定向",
        )
    }

    @Test
    fun redirectToUntrustedHostIsRejected() {
        val error = assertThrows(UpdateException::class.java) {
            GitHubUpdateUrls.resolveRedirect(
                currentUrl = "https://github.com/example",
                location = "https://attacker.example/update.apk",
            )
        }

        assertTrue(error.message.orEmpty().contains("主机"))
    }

    @Test
    fun redirectToHttpIsRejected() {
        val error = assertThrows(UpdateException::class.java) {
            GitHubUpdateUrls.resolveRedirect(
                currentUrl = "https://github.com/example",
                location = "http://release-assets.githubusercontent.com/example",
            )
        }

        assertTrue(error.message.orEmpty().contains("HTTPS"))
    }

    @Test
    fun redirectToUnexpectedPortIsRejected() {
        val error = assertThrows(UpdateException::class.java) {
            GitHubUpdateUrls.resolveRedirect(
                currentUrl = "https://github.com/example",
                location = "https://github.com:8443/example",
            )
        }

        assertTrue(error.message.orEmpty().contains("端口"))
    }

    @Test
    fun httpReleasePageIsRejected() {
        val error = assertThrows(UpdateException::class.java) {
            GitHubReleaseParser.parseRelease(
                releaseJson(
                    pageUrl = "http://github.com/Aigooz/PeriodicTableMaintain/releases/tag/v1.1.0",
                ),
            )
        }

        assertTrue(error.message.orEmpty().contains("HTTPS"))
    }

    @Test
    fun formatBytesUsesBinaryUnits() {
        assertEquals("512 B", formatBytes(512))
        assertEquals("1.00 KiB", formatBytes(1024))
        assertEquals("1.00 MiB", formatBytes(1024L * 1024L))
    }

    private fun releaseJson(
        prerelease: Boolean = false,
        apkAssetSize: Long = 12345,
        manifestUrl: String =
            "https://github.com/Aigooz/PeriodicTableMaintain/releases/download/v1.1.0/update.json",
        pageUrl: String =
            "https://github.com/Aigooz/PeriodicTableMaintain/releases/tag/v1.1.0",
    ): String =
        """
        {
          "tag_name": "v1.1.0",
          "html_url": "$pageUrl",
          "published_at": "2026-12-01T00:00:00Z",
          "body": "测试版本",
          "draft": false,
          "prerelease": $prerelease,
          "assets": [
            {
              "name": "update.json",
              "url": "https://api.github.com/repos/Aigooz/PeriodicTableMaintain/releases/assets/1",
              "browser_download_url": "$manifestUrl",
              "size": 512
            },
            {
              "name": "periodic-table-maintain-debug.apk",
              "url": "https://api.github.com/repos/Aigooz/PeriodicTableMaintain/releases/assets/2",
              "browser_download_url": "https://github.com/Aigooz/PeriodicTableMaintain/releases/download/v1.1.0/periodic-table-maintain-debug.apk",
              "size": $apkAssetSize
            }
          ]
        }
        """.trimIndent()

    private fun manifestJson(
        applicationId: String = "io.github.periodictable.maintain.debug",
        sha256: String = this.sha256,
    ): String =
        """
        {
          "schemaVersion": 1,
          "versionCode": 2,
          "versionName": "1.1.0-debug",
          "applicationId": "$applicationId",
          "apkAssetName": "periodic-table-maintain-debug.apk",
          "sha256": "$sha256",
          "apkByteSize": 12345,
          "releaseNotes": "加入软件内更新"
        }
        """.trimIndent()
}

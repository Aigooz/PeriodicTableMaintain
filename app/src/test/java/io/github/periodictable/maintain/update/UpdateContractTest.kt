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
            manifestJson = manifestJson(
                versionCode = 5,
                versionName = "2.1.0-debug",
            ),
            currentVersionCode = 1,
            applicationId = "io.github.periodictable.maintain.debug",
            apkAssetName = "periodic-table-maintain-debug.apk",
        )

        assertTrue(result is ReleaseLookupResult.UpdateAvailable)
        result as ReleaseLookupResult.UpdateAvailable
        assertEquals(5, result.manifest.versionCode)
        assertEquals(12345, result.asset.byteSize)
    }

    @Test
    fun versionCodeFourDiscoversVersionCodeFiveRelease() {
        val result = GitHubReleaseParser.resolveRelease(
            release = GitHubReleaseParser.parseRelease(releaseJson()),
            manifestJson = manifestJson(
                versionCode = 5,
                versionName = "2.1.0-debug",
            ),
            currentVersionCode = 4,
            applicationId = "io.github.periodictable.maintain.debug",
            apkAssetName = "periodic-table-maintain-debug.apk",
        )

        assertTrue(result is ReleaseLookupResult.UpdateAvailable)
        assertEquals(5, (result as ReleaseLookupResult.UpdateAvailable).manifest.versionCode)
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

        assertTrue(error.message.orEmpty().contains("应用标识"))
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

        assertTrue(error.message.orEmpty().contains("安全摘要"))
    }

    @Test
    fun unsupportedUpdateManifestSchemaIsRejectedWithActionableMessage() {
        val error = assertThrows(UpdateSchemaException::class.java) {
            GitHubReleaseParser.parseUpdateManifest(manifestJson(schemaVersion = 2))
        }

        assertTrue(error.message.orEmpty().contains("架构版本"))
        assertTrue(error.message.orEmpty().contains("发布页"))
    }

    @Test
    fun missingUpdateManifestSchemaDefaultsToSchemaOne() {
        val manifest = GitHubReleaseParser.parseUpdateManifest(
            manifestJson(includeSchemaVersion = false),
        )

        assertEquals(CURRENT_UPDATE_SCHEMA_VERSION, manifest.schemaVersion)
    }

    @Test
    fun exactUpdateManifestSchemaIsAccepted() {
        val manifest = GitHubReleaseParser.parseUpdateManifest(manifestJson())

        assertEquals(CURRENT_UPDATE_SCHEMA_VERSION, manifest.schemaVersion)
        assertEquals(2, manifest.versionCode)
        assertEquals(12345, manifest.apkByteSize)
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
    fun nonGitHubReleasePageIsRejected() {
        val error = assertThrows(UpdateException::class.java) {
            GitHubReleaseParser.parseRelease(
                releaseJson(pageUrl = "https://attacker.example/releases/tag/v1.1.0"),
            )
        }

        assertTrue(error.message.orEmpty().contains("主机"))
    }

    @Test
    fun configuredMirrorAssetHostIsAcceptedOnlyWhenExplicitlyTrusted() {
        val release = GitHubReleaseParser.parseRelease(
            json = releaseJson(
                manifestUrl = "https://mirror.example/update.json",
                apkUrl = "https://mirror.example/periodic-table.apk",
            ),
            trustedMirrorHost = "mirror.example",
        )

        assertEquals(
            "https://mirror.example/periodic-table.apk",
            release.assets.single { it.name == "periodic-table-maintain-debug.apk" }.downloadUrl,
        )

        val error = assertThrows(UpdateException::class.java) {
            GitHubReleaseParser.parseRelease(
                releaseJson(
                    manifestUrl = "https://mirror.example/update.json",
                    apkUrl = "https://mirror.example/periodic-table.apk",
                ),
            )
        }
        assertTrue(error.message.orEmpty().contains("主机"))
    }

    @Test
    fun metadataSourcePlanUsesMirrorFirstThenTrustedGitHubFallback() {
        assertEquals(
            listOf(
                "https://mirror.example/releases/latest",
                "https://api.github.com/repos/Aigooz/PeriodicTableMaintain/releases/latest",
            ),
            GitHubUpdateUrls.updateMetadataSourcePlan(
                primaryUrl =
                    "https://api.github.com/repos/Aigooz/PeriodicTableMaintain/releases/latest",
                mirrorUrl = "https://mirror.example/releases/latest",
                trustedMirrorHost = "mirror.example",
            ),
        )
    }

    @Test
    fun metadataPlanRejectsMirrorWithoutExplicitTrustedHost() {
        val error = assertThrows(UpdateException::class.java) {
            GitHubUpdateUrls.updateMetadataSourcePlan(
                primaryUrl =
                    "https://api.github.com/repos/Aigooz/PeriodicTableMaintain/releases/latest",
                mirrorUrl = "https://mirror.example/releases/latest",
                trustedMirrorHost = "",
            )
        }

        assertTrue(error.message.orEmpty().contains("镜像"))
    }

    @Test
    fun assetDownloadPlanFallsBackFromGitHubBrowserToApiOrigin() {
        val asset = GitHubReleaseParser.parseRelease(releaseJson())
            .assets
            .single { it.name == "periodic-table-maintain-debug.apk" }

        assertEquals(
            listOf(
                "https://github.com/Aigooz/PeriodicTableMaintain/releases/download/" +
                    "v1.1.0/periodic-table-maintain-debug.apk",
                "https://api.github.com/repos/Aigooz/PeriodicTableMaintain/releases/assets/2",
            ),
            GitHubUpdateUrls.assetDownloadUrlPlan(asset),
        )
    }

    @Test
    fun manifestMirrorsAreParsedInSingularThenPluralOrder() {
        val manifest = GitHubReleaseParser.parseUpdateManifest(
            manifestJson(
                downloadMirrorUrl = "https://fast.mirror.example/periodic-table.apk",
                downloadMirrorUrls = listOf(
                    "https://backup.mirror.example/periodic-table.apk",
                    "https://fast.mirror.example/periodic-table.apk",
                ),
            ),
        )

        assertEquals(
            listOf(
                "https://fast.mirror.example/periodic-table.apk",
                "https://backup.mirror.example/periodic-table.apk",
            ),
            manifest.downloadMirrorUrls,
        )
    }

    @Test
    fun downloadPlanTriesMirrorsBeforeCanonicalGitHubAndApiFallback() {
        val manifest = GitHubReleaseParser.parseUpdateManifest(
            manifestJson(
                downloadMirrorUrls = listOf(
                    "https://fast.mirror.example/periodic-table.apk",
                    "https://backup.mirror.example/periodic-table.apk",
                ),
            ),
        )
        val asset = GitHubReleaseParser.parseRelease(releaseJson())
            .assets
            .single { it.name == "periodic-table-maintain-debug.apk" }

        assertEquals(
            listOf(
                "https://fast.mirror.example/periodic-table.apk",
                "https://backup.mirror.example/periodic-table.apk",
                "https://github.com/Aigooz/PeriodicTableMaintain/releases/download/" +
                    "v1.1.0/periodic-table-maintain-debug.apk",
                "https://api.github.com/repos/Aigooz/PeriodicTableMaintain/releases/assets/2",
            ),
            GitHubUpdateUrls.assetDownloadUrlPlan(
                asset = asset,
                downloadMirrorUrls = manifest.downloadMirrorUrls,
            ),
        )
    }

    @Test
    fun httpMirrorIsRejected() {
        val error = assertThrows(UpdateException::class.java) {
            GitHubReleaseParser.parseUpdateManifest(
                manifestJson(
                    downloadMirrorUrl = "http://fast.mirror.example/periodic-table.apk",
                ),
            )
        }

        assertTrue(error.message.orEmpty().contains("HTTPS"))
    }

    @Test
    fun ipAddressMirrorIsRejected() {
        val error = assertThrows(UpdateException::class.java) {
            GitHubReleaseParser.parseUpdateManifest(
                manifestJson(
                    downloadMirrorUrl = "https://192.0.2.10/periodic-table.apk",
                ),
            )
        }

        assertTrue(error.message.orEmpty().contains("公开 DNS"))
    }

    @Test
    fun mirrorWithCredentialsOrQueryIsRejected() {
        val credentialError = assertThrows(UpdateException::class.java) {
            GitHubReleaseParser.parseUpdateManifest(
                manifestJson(
                    downloadMirrorUrl =
                        "https://token@fast.mirror.example/periodic-table.apk",
                ),
            )
        }
        assertTrue(credentialError.message.orEmpty().contains("用户信息"))

        val queryError = assertThrows(UpdateException::class.java) {
            GitHubReleaseParser.parseUpdateManifest(
                manifestJson(
                    downloadMirrorUrl =
                        "https://fast.mirror.example/periodic-table.apk?token=temporary",
                ),
            )
        }
        assertTrue(queryError.message.orEmpty().contains("查询参数"))
    }

    @Test
    fun mirrorMustMatchConfiguredTrustedHost() {
        val error = assertThrows(UpdateException::class.java) {
            GitHubReleaseParser.parseUpdateManifest(
                json = manifestJson(
                    downloadMirrorUrl = "https://unexpected.mirror.example/periodic-table.apk",
                ),
                trustedMirrorHost = "trusted.mirror.example",
            )
        }

        assertTrue(error.message.orEmpty().contains("不一致"))
    }

    @Test
    fun mirrorUrlArrayMustContainOnlyStrings() {
        val error = assertThrows(UpdateException::class.java) {
            GitHubReleaseParser.parseUpdateManifest(
                manifestJson(downloadMirrorUrlsJson = "[42]"),
            )
        }

        assertTrue(error.message.orEmpty().contains("必须是字符串"))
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
    fun redirectToConfiguredTrustedMirrorIsAllowed() {
        assertEquals(
            "https://mirror.example/update.json",
            GitHubUpdateUrls.resolveRedirect(
                currentUrl = "https://api.github.com/repos/example/releases/latest",
                location = "https://mirror.example/update.json",
                trustedMirrorHost = "mirror.example",
            ),
        )
    }

    @Test
    fun redirectToManifestMirrorHostIsAllowedByDownloadPlan() {
        assertEquals(
            "https://fast.mirror.example/periodic-table.apk",
            GitHubUpdateUrls.resolveRedirect(
                currentUrl = "https://fast.mirror.example/download/latest",
                location = "https://fast.mirror.example/periodic-table.apk",
                additionalTrustedHosts = setOf("fast.mirror.example"),
            ),
        )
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
        apkUrl: String =
            "https://github.com/Aigooz/PeriodicTableMaintain/releases/download/v1.1.0/periodic-table-maintain-debug.apk",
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
              "browser_download_url": "$apkUrl",
              "size": $apkAssetSize
            }
          ]
        }
        """.trimIndent()

    private fun manifestJson(
        applicationId: String = "io.github.periodictable.maintain.debug",
        sha256: String = this.sha256,
        versionCode: Int = 2,
        versionName: String = "1.1.0-debug",
        schemaVersion: Int = CURRENT_UPDATE_SCHEMA_VERSION,
        includeSchemaVersion: Boolean = true,
        downloadMirrorUrl: String? = null,
        downloadMirrorUrls: List<String> = emptyList(),
        downloadMirrorUrlsJson: String? = null,
    ): String {
        val schemaVersionLine = if (includeSchemaVersion) {
            "\"schemaVersion\": $schemaVersion,"
        } else {
            ""
        }
        val mirrorLines = buildString {
            downloadMirrorUrl?.let {
                appendLine("\"downloadMirrorUrl\": \"$it\",")
            }
            val mirrorArray = downloadMirrorUrlsJson
                ?: downloadMirrorUrls.takeIf { it.isNotEmpty() }
                    ?.joinToString(prefix = "[", postfix = "]") { "\"$it\"" }
            mirrorArray?.let {
                appendLine("\"downloadMirrorUrls\": $it,")
            }
        }
        return """
        {
          $schemaVersionLine
          "versionCode": $versionCode,
          "versionName": "$versionName",
          "applicationId": "$applicationId",
          "apkAssetName": "periodic-table-maintain-debug.apk",
          "sha256": "$sha256",
          "apkByteSize": 12345,
          $mirrorLines
          "releaseNotes": "加入软件内更新"
        }
        """.trimIndent()
    }
}

package com.alamin.smartmediapicker

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class UpdateVerifierTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private val validShaA = "a".repeat(64)
    private val validShaB = "b".repeat(64)

    @Test
    fun newerCompatibleRelease_viaMetadataVersionCode() {
        val releaseJson = """
            {
              "tag_name": "v1.4.2",
              "name": "Smart File Manager 1.4.2",
              "body": "Bug fixes and faster updates.",
              "html_url": "https://github.com/hossenmdalamin/Smart-File-manager-/releases/tag/v1.4.2",
              "published_at": "2026-12-27T10:00:00Z",
              "draft": false,
              "prerelease": false,
              "assets": [
                {
                  "name": "update-metadata.json",
                  "state": "uploaded",
                  "size": 300,
                  "browser_download_url": "https://github.com/hossenmdalamin/Smart-File-manager-/releases/download/v1.4.2/update-metadata.json"
                },
                {
                  "name": "Smart-File-Manager-v1.4.2-armeabi-v7a.apk",
                  "state": "uploaded",
                  "size": 10000000,
                  "digest": "sha256:$validShaB",
                  "browser_download_url": "https://github.com/hossenmdalamin/Smart-File-manager-/releases/download/v1.4.2/Smart-File-Manager-v1.4.2-armeabi-v7a.apk"
                },
                {
                  "name": "Smart-File-Manager-v1.4.2-arm64-v8a.apk",
                  "state": "uploaded",
                  "size": 12000000,
                  "digest": "sha256:$validShaA",
                  "browser_download_url": "https://github.com/hossenmdalamin/Smart-File-manager-/releases/download/v1.4.2/Smart-File-Manager-v1.4.2-arm64-v8a.apk"
                }
              ]
            }
        """.trimIndent()

        val metadataJson = """
            {
              "schemaVersion": 1,
              "packageName": "com.alamin.smartmediapicker",
              "versionCode": 6,
              "versionName": "1.4.2",
              "assets": [
                {
                  "name": "Smart-File-Manager-v1.4.2-arm64-v8a.apk",
                  "abi": "arm64-v8a",
                  "sha256": "$validShaA"
                }
              ]
            }
        """.trimIndent()

        val info = UpdateVerifier.evaluateReleaseJson(
            jsonText = releaseJson,
            installedVersionCode = 5L,
            installedVersionName = "1.4.1",
            supportedAbis = listOf("arm64-v8a", "armeabi-v7a"),
            fetchTrustedText = { metadataJson },
        )

        assertEquals(UpdateStatus.UPDATE_AVAILABLE, info.status)
        assertTrue(info.canDownload)
        assertEquals(6L, info.versionCode)
        assertEquals("Smart-File-Manager-v1.4.2-arm64-v8a.apk", info.assetName)
        assertEquals("arm64-v8a", info.selectedAbi)
        assertEquals(validShaA, info.sha256)
        assertEquals(ChecksumSource.GITHUB_DIGEST, info.checksumSource)
    }

    @Test
    fun versionCode_takesPrecedenceOverVersionName() {
        // Same versionName but higher versionCode -> update available
        assertEquals(
            UpdateStatus.UPDATE_AVAILABLE,
            UpdateVerifier.compareVersions(
                latestVersionCode = 6L,
                installedVersionCode = 5L,
                latestTag = "v1.4.1",
                installedVersionName = "1.4.1",
            )
        )
        // Lower versionCode even with higher versionName -> installed is newer
        assertEquals(
            UpdateStatus.INSTALLED_NEWER,
            UpdateVerifier.compareVersions(
                latestVersionCode = 4L,
                installedVersionCode = 5L,
                latestTag = "v9.9.9",
                installedVersionName = "1.4.1",
            )
        )
        // Equal versionCode -> up to date
        assertEquals(
            UpdateStatus.UP_TO_DATE,
            UpdateVerifier.compareVersions(
                latestVersionCode = 5L,
                installedVersionCode = 5L,
                latestTag = "v1.4.2",
                installedVersionName = "1.4.1",
            )
        )
    }

    @Test
    fun alreadyCurrentAndNewerInstalled_semverFallback() {
        assertEquals(
            UpdateStatus.UP_TO_DATE,
            UpdateVerifier.compareVersions(null, 5L, "v1.4.1", "1.4.1")
        )
        assertEquals(
            UpdateStatus.INSTALLED_NEWER,
            UpdateVerifier.compareVersions(null, 5L, "v1.4.0", "1.4.1")
        )
        // Numeric (not lexicographic): 1.10.0 > 1.9.0
        assertEquals(
            UpdateStatus.UPDATE_AVAILABLE,
            UpdateVerifier.compareVersions(null, 5L, "v1.10.0", "1.9.0")
        )
        // Unparseable tag must NOT falsely report an update available
        assertEquals(
            UpdateStatus.UNKNOWN,
            UpdateVerifier.compareVersions(null, 5L, "latest-release", "1.4.1")
        )
    }

    @Test
    fun bodyVersionCodeMarker_parsedCorrectly() {
        assertEquals(7L, UpdateVerifier.parseVersionCodeFromBody("Release notes\nversionCode: 7\nMore info"))
        assertEquals(12L, UpdateVerifier.parseVersionCodeFromBody("<!-- version_code=12 -->"))
        assertNull(UpdateVerifier.parseVersionCodeFromBody("No marker here, just code 42 in text"))
    }

    @Test
    fun noCompatibleApk_rejectedClearly() {
        val releaseJson = """
            {
              "tag_name": "v1.5.0",
              "name": "v1.5.0",
              "body": "versionCode: 8",
              "assets": [
                {
                  "name": "Smart-File-Manager-v1.5.0-arm64-v8a.apk",
                  "state": "uploaded",
                  "size": 10000000,
                  "digest": "sha256:$validShaA",
                  "browser_download_url": "https://github.com/hossenmdalamin/Smart-File-manager-/releases/download/v1.5.0/Smart-File-Manager-v1.5.0-arm64-v8a.apk"
                }
              ]
            }
        """.trimIndent()

        val info = UpdateVerifier.evaluateReleaseJson(
            jsonText = releaseJson,
            installedVersionCode = 5L,
            installedVersionName = "1.4.1",
            supportedAbis = listOf("x86_64", "x86"),
            fetchTrustedText = { throw AssertionError("Should not fetch") },
        )

        assertEquals(UpdateStatus.NO_COMPATIBLE_APK, info.status)
        assertFalse(info.canDownload)
        assertNull(info.assetName)
        assertTrue(info.statusReason!!.contains("architecture"))
    }

    @Test
    fun universalApk_usedWhenExactAbiMissing() {
        val score = UpdateVerifier.abiScore("Smart-File-Manager-v1.5.0-universal.apk", null, listOf("x86_64"))
        val mismatch = UpdateVerifier.abiScore("Smart-File-Manager-v1.5.0-arm64-v8a.apk", null, listOf("x86_64"))
        assertEquals(50, score)
        assertEquals(-1, mismatch)
    }

    @Test
    fun missingChecksum_blocksDownload() {
        val releaseJson = """
            {
              "tag_name": "v1.5.0",
              "name": "v1.5.0",
              "body": "versionCode: 8",
              "assets": [
                {
                  "name": "Smart-File-Manager-v1.5.0-arm64-v8a.apk",
                  "state": "uploaded",
                  "size": 10000000,
                  "browser_download_url": "https://github.com/hossenmdalamin/Smart-File-manager-/releases/download/v1.5.0/Smart-File-Manager-v1.5.0-arm64-v8a.apk"
                }
              ]
            }
        """.trimIndent()

        val info = UpdateVerifier.evaluateReleaseJson(
            jsonText = releaseJson,
            installedVersionCode = 5L,
            installedVersionName = "1.4.1",
            supportedAbis = listOf("arm64-v8a"),
            fetchTrustedText = { "" },
        )

        assertEquals(UpdateStatus.CHECKSUM_MISSING, info.status)
        assertEquals(ChecksumSource.NONE, info.checksumSource)
        assertFalse(info.canDownload)
    }

    @Test
    fun sha256AssetFallback_supportedAndParsed() {
        val releaseJson = """
            {
              "tag_name": "v1.5.0",
              "name": "v1.5.0",
              "body": "versionCode: 8",
              "assets": [
                {
                  "name": "Smart-File-Manager-v1.5.0-arm64-v8a.apk",
                  "state": "uploaded",
                  "size": 10000000,
                  "browser_download_url": "https://github.com/hossenmdalamin/Smart-File-manager-/releases/download/v1.5.0/Smart-File-Manager-v1.5.0-arm64-v8a.apk"
                },
                {
                  "name": "Smart-File-Manager-v1.5.0-arm64-v8a.apk.sha256",
                  "state": "uploaded",
                  "size": 100,
                  "browser_download_url": "https://github.com/hossenmdalamin/Smart-File-manager-/releases/download/v1.5.0/Smart-File-Manager-v1.5.0-arm64-v8a.apk.sha256"
                }
              ]
            }
        """.trimIndent()

        val info = UpdateVerifier.evaluateReleaseJson(
            jsonText = releaseJson,
            installedVersionCode = 5L,
            installedVersionName = "1.4.1",
            supportedAbis = listOf("arm64-v8a"),
            fetchTrustedText = { "$validShaA  Smart-File-Manager-v1.5.0-arm64-v8a.apk\n" },
        )

        assertEquals(UpdateStatus.UPDATE_AVAILABLE, info.status)
        assertEquals(ChecksumSource.SHA256_ASSET, info.checksumSource)
        assertEquals(validShaA, info.sha256)
        assertTrue(info.canDownload)

        assertEquals(
            validShaB,
            UpdateVerifier.parseSha256AssetText(
                "SHA256 (foo.apk) = $validShaB\n",
                "foo.apk",
            )
        )
        assertEquals(
            validShaA,
            UpdateVerifier.parseSha256AssetText(
                "$validShaB  other.apk\n$validShaA  target.apk\n",
                "target.apk",
            )
        )
    }

    @Test
    fun conflictingChecksums_blocked() {
        val releaseJson = """
            {
              "tag_name": "v1.5.0",
              "name": "v1.5.0",
              "assets": [
                {
                  "name": "update-metadata.json",
                  "state": "uploaded",
                  "size": 250,
                  "browser_download_url": "https://github.com/hossenmdalamin/Smart-File-manager-/releases/download/v1.5.0/update-metadata.json"
                },
                {
                  "name": "Smart-File-Manager-v1.5.0-arm64-v8a.apk",
                  "state": "uploaded",
                  "size": 10000000,
                  "digest": "sha256:$validShaA",
                  "browser_download_url": "https://github.com/hossenmdalamin/Smart-File-manager-/releases/download/v1.5.0/Smart-File-Manager-v1.5.0-arm64-v8a.apk"
                }
              ]
            }
        """.trimIndent()
        val metadataJson = """
            {
              "schemaVersion": 1,
              "packageName": "com.alamin.smartmediapicker",
              "versionCode": 8,
              "versionName": "1.5.0",
              "assets": [
                {
                  "name": "Smart-File-Manager-v1.5.0-arm64-v8a.apk",
                  "abi": "arm64-v8a",
                  "sha256": "$validShaB"
                }
              ]
            }
        """.trimIndent()

        val info = UpdateVerifier.evaluateReleaseJson(
            jsonText = releaseJson,
            installedVersionCode = 5L,
            installedVersionName = "1.4.1",
            supportedAbis = listOf("arm64-v8a"),
            fetchTrustedText = { metadataJson },
        )

        assertEquals(UpdateStatus.CHECKSUM_MISSING, info.status)
        assertFalse(info.canDownload)
        assertTrue(info.statusReason!!.contains("Conflicting"))
    }

    @Test(expected = IOException::class)
    fun draftOrPrerelease_rejected() {
        val json = """{"tag_name":"v2.0.0-beta","prerelease":true,"draft":false,"assets":[]}"""
        UpdateVerifier.evaluateReleaseJson(json, 5L, "1.4.1", listOf("arm64-v8a")) { "" }
    }

    @Test(expected = IOException::class)
    fun malformedJson_rejectedCleanly() {
        UpdateVerifier.evaluateReleaseJson("{not valid json", 5L, "1.4.1", listOf("arm64-v8a")) { "" }
    }

    @Test
    fun trustedHttpsHostValidation() {
        assertTrue(UpdateVerifier.isTrustedHttpsUrl("https://api.github.com/repos/a/b/releases/latest", githubApiOrWebOnly = true))
        assertTrue(UpdateVerifier.isTrustedHttpsUrl("https://github.com/a/b/releases/download/v1/app.apk", githubApiOrWebOnly = true))
        assertTrue(UpdateVerifier.isTrustedHttpsUrl("https://objects.githubusercontent.com/abc", githubApiOrWebOnly = false))
        assertFalse(UpdateVerifier.isTrustedHttpsUrl("http://github.com/a/b.apk", githubApiOrWebOnly = true))
        assertFalse(UpdateVerifier.isTrustedHttpsUrl("https://evil.example.com/app.apk", githubApiOrWebOnly = true))
        assertFalse(UpdateVerifier.isTrustedHttpsUrl("https://github.com.evil.com/app.apk", githubApiOrWebOnly = true))
        assertFalse(UpdateVerifier.isTrustedHttpsUrl("https://user@github.com/app.apk", githubApiOrWebOnly = true))
    }

    @Test
    fun releaseNotesSanitizedAndTruncated() {
        val dirty = "Hello\u0000\u0007\r\nWorld\t<b>bold</b>"
        assertEquals("Hello\nWorld\t<b>bold</b>", UpdateVerifier.sanitizeReleaseNotes(dirty))

        val huge = "x".repeat(15_000)
        val truncated = UpdateVerifier.sanitizeReleaseNotes(huge, maxChars = 100)
        assertTrue(truncated.length < 200)
        assertTrue(truncated.contains("truncated"))
    }

    @Test
    fun validateApkZip_acceptsValidAndRejectsCorruptOrWrongAbi() {
        val validApk = File(tempFolder.root, "valid.apk")
        ZipOutputStream(FileOutputStream(validApk)).use { zos ->
            zos.putNextEntry(ZipEntry("AndroidManifest.xml"))
            zos.write(byteArrayOf(1, 2, 3, 4))
            zos.closeEntry()
            zos.putNextEntry(ZipEntry("lib/arm64-v8a/libsample.so"))
            zos.write(byteArrayOf(5, 6, 7))
            zos.closeEntry()
        }
        assertTrue(UpdateVerifier.validateApkZip(validApk, listOf("arm64-v8a")).isValid)
        val wrongAbi = UpdateVerifier.validateApkZip(validApk, listOf("x86_64"))
        assertFalse(wrongAbi.isValid)
        assertNotNull(wrongAbi.error)

        val corrupt = File(tempFolder.root, "corrupt.apk")
        corrupt.writeText("not a zip file at all")
        assertFalse(UpdateVerifier.validateApkZip(corrupt, listOf("arm64-v8a")).isValid)
    }
}

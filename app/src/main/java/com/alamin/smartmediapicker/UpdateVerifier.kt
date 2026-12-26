package com.alamin.smartmediapicker

import org.json.JSONException
import org.json.JSONObject
import java.io.File
import java.io.FileInputStream
import java.io.IOException
import java.net.URI
import java.util.Locale
import java.util.zip.ZipFile

enum class UpdateStatus {
    UPDATE_AVAILABLE,
    UP_TO_DATE,
    INSTALLED_NEWER,
    UNKNOWN,
    NO_COMPATIBLE_APK,
    CHECKSUM_MISSING,
}

enum class ChecksumSource(val label: String) {
    GITHUB_DIGEST("GitHub SHA-256 digest"),
    SHA256_ASSET("Release .sha256 file"),
    METADATA_JSON("update-metadata.json"),
    NONE("Missing"),
}

data class UpdateMetadataAsset(
    val name: String,
    val abi: String?,
    val sha256: String?,
)

data class UpdateMetadata(
    val schemaVersion: Int,
    val packageName: String,
    val versionCode: Long,
    val versionName: String,
    val assets: Map<String, UpdateMetadataAsset>,
)

data class GithubReleaseInfo(
    val tagName: String,
    val releaseName: String,
    val releaseNotes: String,
    val releaseUrl: String,
    val publishedAt: String,
    val versionCode: Long?,
    val versionCodeSource: String?,
    val assetName: String?,
    val downloadUrl: String?,
    val assetSize: Long,
    val selectedAbi: String?,
    val sha256: String?,
    val checksumSource: ChecksumSource,
    val status: UpdateStatus,
    val statusReason: String?,
) {
    val canDownload: Boolean
        get() = status == UpdateStatus.UPDATE_AVAILABLE &&
            !downloadUrl.isNullOrBlank() &&
            !sha256.isNullOrBlank() &&
            assetSize > 0L
}

data class ApkZipCheckResult(
    val isValid: Boolean,
    val error: String? = null,
    val nativeAbis: Set<String> = emptySet(),
)

data class AppUpdateUiState(
    val installedVersion: String = "1.4.1",
    val installedVersionCode: Long = 5L,
    val latestRelease: GithubReleaseInfo? = null,
    val isChecking: Boolean = false,
    val isDownloading: Boolean = false,
    val isInstalling: Boolean = false,
    val downloadProgress: Float? = null,
    val downloadedBytes: Long = 0L,
    val downloadTotalBytes: Long = 0L,
    val downloadedUpdateReady: Boolean = false,
    val needsUnknownSourcePermission: Boolean = false,
    val statusMessage: String? = null,
) {
    val updateAvailable: Boolean
        get() = latestRelease?.status == UpdateStatus.UPDATE_AVAILABLE
}

data class AppUpdateCallbacks(
    val onCheckForUpdates: () -> Unit,
    val onDownloadUpdate: () -> Unit,
    val onCancelDownload: () -> Unit,
    val onInstallUpdate: () -> Unit,
    val onOpenUnknownSourcesSettings: () -> Unit,
)

object UpdateVerifier {
    const val EXPECTED_PACKAGE_NAME = "com.alamin.smartmediapicker"
    const val METADATA_ASSET_NAME = "update-metadata.json"
    const val MAX_RELEASE_NOTES_CHARS = 12_000
    const val MAX_APK_BYTES = 250L * 1024L * 1024L

    private val HEX_SHA256 = Regex("^[a-f0-9]{64}$")
    private val BODY_VERSION_CODE = Regex(
        """(?im)^\s*(?:<!--\s*)?version[\s_-]?code\s*[:=]\s*(\d{1,12})(?:\s*-->)?\s*$"""
    )

    fun isTrustedHttpsUrl(rawUrl: String, githubApiOrWebOnly: Boolean = false): Boolean {
        val uri = try {
            URI(rawUrl)
        } catch (_: Exception) {
            return false
        }
        if (!uri.scheme.equals("https", ignoreCase = true)) return false
        val host = uri.host?.lowercase(Locale.ROOT) ?: return false
        if (uri.userInfo != null) return false

        if (githubApiOrWebOnly) {
            return host == "api.github.com" || host == "github.com"
        }
        return host == "api.github.com" ||
            host == "github.com" ||
            host == "objects.githubusercontent.com" ||
            host == "release-assets.githubusercontent.com" ||
            host.endsWith(".githubusercontent.com")
    }

    fun normalizeSha256(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        val cleaned = raw.trim()
            .removePrefix("sha256:")
            .removePrefix("SHA256:")
            .trim()
            .lowercase(Locale.ROOT)
        return cleaned.takeIf { HEX_SHA256.matches(it) }
    }

    /** Parses `<hex>`, `<hex>  <filename>`, or `SHA256 (<filename>) = <hex>` checksum files. */
    fun parseSha256AssetText(text: String, expectedAssetName: String): String? {
        val targetLower = expectedAssetName.trim().lowercase(Locale.ROOT)
        val nonEmptyLines = text.lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() && !it.startsWith("#") }
            .toList()
        if (nonEmptyLines.isEmpty()) return null

        // Single bare hash line
        if (nonEmptyLines.size == 1) {
            normalizeSha256(nonEmptyLines.first())?.let { return it }
        }

        // Standard GNU format: `<hash>  <filename>` or `<hash> *<filename>`
        val gnuPattern = Regex("""^([A-Fa-f0-9]{64})\s+\*?(.+)$""")
        // BSD format: `SHA256 (<filename>) = <hash>`
        val bsdPattern = Regex("""^SHA256\s*\((.+)\)\s*=\s*([A-Fa-f0-9]{64})$""", RegexOption.IGNORE_CASE)

        var fallbackSingleHash: String? = null
        var validLineCount = 0

        for (line in nonEmptyLines) {
            gnuPattern.matchEntire(line)?.let { match ->
                val hash = match.groupValues[1].lowercase(Locale.ROOT)
                val fileName = match.groupValues[2].trim().substringAfterLast('/').lowercase(Locale.ROOT)
                validLineCount++
                if (validLineCount == 1) fallbackSingleHash = hash
                if (fileName == targetLower) return hash
            }
            bsdPattern.matchEntire(line)?.let { match ->
                val fileName = match.groupValues[1].trim().substringAfterLast('/').lowercase(Locale.ROOT)
                val hash = match.groupValues[2].lowercase(Locale.ROOT)
                validLineCount++
                if (validLineCount == 1) fallbackSingleHash = hash
                if (fileName == targetLower) return hash
            }
        }

        // Accept single-entry checksum file only if it clearly contains one hash and no conflicting filename.
        return if (validLineCount == 1 && nonEmptyLines.size == 1) fallbackSingleHash else null
    }

    fun parseReleaseMetadataJson(jsonText: String, expectedPackageName: String = EXPECTED_PACKAGE_NAME): UpdateMetadata {
        val obj = try {
            JSONObject(jsonText)
        } catch (_: JSONException) {
            throw IOException("Release metadata file ($METADATA_ASSET_NAME) is malformed JSON.")
        }
        val schemaVersion = obj.optInt("schemaVersion", 0)
        if (schemaVersion != 1) {
            throw IOException("Unsupported update metadata schemaVersion: $schemaVersion.")
        }
        val pkg = obj.optString("packageName", "").trim()
        if (pkg != expectedPackageName) {
            throw IOException("Update metadata packageName mismatch (expected $expectedPackageName, got $pkg).")
        }
        val versionCode = obj.optLong("versionCode", -1L)
        if (versionCode <= 0L) {
            throw IOException("Update metadata must specify a positive numeric versionCode.")
        }
        val versionName = obj.optString("versionName", "").trim()
        val assetsMap = linkedMapOf<String, UpdateMetadataAsset>()
        val assetsArr = obj.optJSONArray("assets")
        if (assetsArr != null) {
            for (i in 0 until assetsArr.length()) {
                val a = assetsArr.optJSONObject(i) ?: continue
                val name = a.optString("name", "").trim()
                if (name.isEmpty()) continue
                val abi = a.optString("abi", "").trim().lowercase(Locale.ROOT).takeIf { it.isNotEmpty() }
                val rawSha = a.opt("sha256") as? String
                val sha = rawSha?.let {
                    normalizeSha256(it) ?: throw IOException("Invalid SHA-256 hash in $METADATA_ASSET_NAME for $name.")
                }
                assetsMap[name.lowercase(Locale.ROOT)] = UpdateMetadataAsset(name, abi, sha)
            }
        }
        return UpdateMetadata(
            schemaVersion = schemaVersion,
            packageName = pkg,
            versionCode = versionCode,
            versionName = versionName,
            assets = assetsMap,
        )
    }

    fun parseVersionCodeFromBody(body: String): Long? {
        val match = BODY_VERSION_CODE.find(body) ?: return null
        return match.groupValues[1].toLongOrNull()?.takeIf { it > 0L }
    }

    /**
     * Compares release vs installed version.
     * Always prefers numeric Android versionCode when available.
     * Falls back to dotted numeric version parts (never lexicographic string compare).
     */
    fun compareVersions(
        latestVersionCode: Long?,
        installedVersionCode: Long,
        latestTag: String,
        installedVersionName: String,
    ): UpdateStatus {
        if (latestVersionCode != null && latestVersionCode > 0L && installedVersionCode > 0L) {
            return when {
                latestVersionCode > installedVersionCode -> UpdateStatus.UPDATE_AVAILABLE
                latestVersionCode == installedVersionCode -> UpdateStatus.UP_TO_DATE
                else -> UpdateStatus.INSTALLED_NEWER
            }
        }

        val latestParts = parseNumericVersion(latestTag)
        val installedParts = parseNumericVersion(installedVersionName)
        if (latestParts.isEmpty() || installedParts.isEmpty()) {
            return UpdateStatus.UNKNOWN
        }
        for (i in 0 until maxOf(latestParts.size, installedParts.size)) {
            val l = latestParts.getOrElse(i) { 0L }
            val c = installedParts.getOrElse(i) { 0L }
            if (l != c) {
                return if (l > c) UpdateStatus.UPDATE_AVAILABLE else UpdateStatus.INSTALLED_NEWER
            }
        }
        return UpdateStatus.UP_TO_DATE
    }

    fun parseNumericVersion(value: String): List<Long> {
        val cleaned = value.trim().removePrefix("v").removePrefix("V")
        val match = Regex("""^(\d+(?:\.\d+){0,3})""").find(cleaned) ?: return emptyList()
        return match.groupValues[1].split('.').mapNotNull { it.toLongOrNull() }
    }

    fun normalizeAbi(raw: String?): String? {
        val s = raw?.trim()?.lowercase(Locale.ROOT) ?: return null
        return when {
            s == "universal" || s == "all" || s == "fat" -> "universal"
            s == "arm64-v8a" || s == "arm64_v8a" || s == "arm64" || s == "aarch64" -> "arm64-v8a"
            s == "armeabi-v7a" || s == "armeabi_v7a" || s == "arm-v7a" || s == "armv7" || s == "arm32" || s == "armeabi" -> "armeabi-v7a"
            s == "x86_64" || s == "x86-64" || s == "x64" -> "x86_64"
            s == "x86" || s == "i686" || s == "ia32" -> "x86"
            else -> null
        }
    }

    fun detectAbiFromAssetName(assetName: String): String? {
        val lower = assetName.lowercase(Locale.ROOT)
        return when {
            lower.contains("universal") || lower.contains("-fat") -> "universal"
            lower.contains("arm64-v8a") || lower.contains("arm64_v8a") || lower.contains("arm64") || lower.contains("aarch64") -> "arm64-v8a"
            lower.contains("armeabi-v7a") || lower.contains("armeabi_v7a") || lower.contains("arm-v7a") || lower.contains("armv7") || lower.contains("arm32") || lower.contains("armeabi") -> "armeabi-v7a"
            lower.contains("x86_64") || lower.contains("x86-64") || lower.contains("x64") -> "x86_64"
            Regex("""(^|[^a-z0-9])x86([^a-z0-9_]|$)""").containsMatchIn(lower) -> "x86"
            else -> null
        }
    }

    /**
     * Higher is better; negative means explicitly incompatible with this device.
     * - Exact device ABI match: 100 - priorityIndex
     * - Explicit universal APK: 50
     * - Unlabeled APK (no ABI token): 10 (verified again via ZIP `lib/` inspection after download)
     * - Explicit mismatching ABI: -1
     */
    fun abiScore(assetName: String, declaredAbi: String?, supportedAbis: List<String>): Int {
        val effectiveAbi = normalizeAbi(declaredAbi) ?: detectAbiFromAssetName(assetName)
        if (effectiveAbi == null) return 10
        if (effectiveAbi == "universal") return 50
        val idx = supportedAbis.indexOfFirst { it.equals(effectiveAbi, ignoreCase = true) }
        return if (idx >= 0) 100 - idx else -1
    }

    fun sanitizeReleaseNotes(raw: String, maxChars: Int = MAX_RELEASE_NOTES_CHARS): String {
        if (raw.isBlank()) return ""
        val normalized = raw
            .replace("\r\n", "\n")
            .replace('\r', '\n')
            .filter { ch -> ch == '\n' || ch == '\t' || (ch >= ' ' && ch != '\u007F') }
            .trim()
        return if (normalized.length > maxChars) {
            normalized.take(maxChars).trimEnd() + "\n\n… (release notes truncated for display)"
        } else {
            normalized
        }
    }

    /** Validates ZIP magic bytes, required AndroidManifest.xml, and native `lib/` ABI compatibility. */
    fun validateApkZip(file: File, supportedAbis: List<String>): ApkZipCheckResult {
        if (!file.isFile || file.length() < 22L) {
            return ApkZipCheckResult(false, "Downloaded file is empty or incomplete.")
        }
        val magic = ByteArray(4)
        val readCount = runCatching {
            FileInputStream(file).use { it.read(magic) }
        }.getOrDefault(0)
        if (readCount < 4 || magic[0] != 'P'.code.toByte() || magic[1] != 'K'.code.toByte() ||
            magic[2] != 0x03.toByte() || magic[3] != 0x04.toByte()
        ) {
            return ApkZipCheckResult(false, "Downloaded file is not a valid APK archive.")
        }

        return try {
            ZipFile(file).use { zip ->
                if (zip.getEntry("AndroidManifest.xml") == null) {
                    return ApkZipCheckResult(false, "APK archive is missing AndroidManifest.xml.")
                }
                val nativeAbis = linkedSetOf<String>()
                val entries = zip.entries()
                while (entries.hasMoreElements()) {
                    val entryName = entries.nextElement().name
                    if (entryName.startsWith("lib/") && !entryName.endsWith("/")) {
                        val parts = entryName.split('/')
                        if (parts.size >= 3 && parts[1].isNotBlank()) {
                            nativeAbis += parts[1]
                        }
                    }
                }
                if (nativeAbis.isNotEmpty() && supportedAbis.isNotEmpty()) {
                    val hasMatch = nativeAbis.any { abi ->
                        supportedAbis.any { it.equals(abi, ignoreCase = true) }
                    }
                    if (!hasMatch) {
                        return ApkZipCheckResult(
                            isValid = false,
                            error = "APK native libraries (${nativeAbis.joinToString()}) do not match this device (${supportedAbis.joinToString()}).",
                            nativeAbis = nativeAbis,
                        )
                    }
                }
                ApkZipCheckResult(isValid = true, nativeAbis = nativeAbis)
            }
        } catch (_: Exception) {
            ApkZipCheckResult(false, "Downloaded APK archive is corrupted or unreadable.")
        }
    }

    /**
     * Pure release evaluation function — takes a fetcher for optional trusted assets
     * (`update-metadata.json` and `.sha256` checksum files) so all edge cases are unit-testable.
     */
    fun evaluateReleaseJson(
        jsonText: String,
        installedVersionCode: Long,
        installedVersionName: String,
        supportedAbis: List<String>,
        expectedPackageName: String = EXPECTED_PACKAGE_NAME,
        fetchTrustedText: (String) -> String,
    ): GithubReleaseInfo {
        val release = try {
            JSONObject(jsonText)
        } catch (_: JSONException) {
            throw IOException("GitHub returned malformed release metadata.")
        }

        if (release.optBoolean("draft", false) || release.optBoolean("prerelease", false)) {
            throw IOException("GitHub did not return a stable public release.")
        }

        val tagName = release.optString("tag_name", "").trim().ifBlank { "unknown" }
        val releaseName = release.optString("name", "").trim().ifBlank { tagName }
        val rawBody = release.optString("body", "")
        val safeNotes = sanitizeReleaseNotes(rawBody)
        val releaseUrl = release.optString("html_url", "").takeIf { isTrustedHttpsUrl(it, githubApiOrWebOnly = true) }.orEmpty()
        val publishedAt = release.optString("published_at", "").take(10)

        val assetsArray = release.optJSONArray("assets")
        val allAssets = buildList {
            if (assetsArray != null) {
                for (i in 0 until assetsArray.length()) {
                    val item = assetsArray.optJSONObject(i) ?: continue
                    val state = item.optString("state", "uploaded")
                    if (state.equals("uploaded", ignoreCase = true)) {
                        add(item)
                    }
                }
            }
        }

        // 1. Optional structured metadata asset (preferred source for versionCode + ABI + SHA-256)
        val metadataAsset = allAssets.firstOrNull {
            it.optString("name").equals(METADATA_ASSET_NAME, ignoreCase = true)
        }
        val metadata: UpdateMetadata? = metadataAsset?.let { asset ->
            val metaUrl = asset.optString("browser_download_url", "")
            if (!isTrustedHttpsUrl(metaUrl, githubApiOrWebOnly = true)) {
                throw IOException("Release metadata asset does not use a trusted GitHub HTTPS URL.")
            }
            parseReleaseMetadataJson(fetchTrustedText(metaUrl), expectedPackageName)
        }

        val bodyVersionCode = if (metadata == null) parseVersionCodeFromBody(rawBody) else null
        val releaseVersionCode = metadata?.versionCode ?: bodyVersionCode
        val versionCodeSource = when {
            metadata != null -> METADATA_ASSET_NAME
            bodyVersionCode != null -> "release notes"
            else -> null
        }

        val versionStatus = compareVersions(
            latestVersionCode = releaseVersionCode,
            installedVersionCode = installedVersionCode,
            latestTag = tagName,
            installedVersionName = installedVersionName,
        )

        // 2. Select best compatible APK asset
        val apkCandidates = allAssets.filter { it.optString("name").endsWith(".apk", ignoreCase = true) }
        val scored = apkCandidates.map { asset ->
            val name = asset.optString("name")
            val metaAbi = metadata?.assets?.get(name.lowercase(Locale.ROOT))?.abi
            val score = abiScore(name, metaAbi, supportedAbis)
            val resolvedAbi = normalizeAbi(metaAbi) ?: detectAbiFromAssetName(name)
            Triple(asset, score, resolvedAbi)
        }
        val compatible = scored.filter { it.second >= 0 }.maxByOrNull { it.second }

        if (compatible == null) {
            val reason = if (apkCandidates.isEmpty()) {
                "The latest GitHub Release does not contain any APK file."
            } else {
                "No APK in this release matches this device's architecture (${supportedAbis.joinToString()})."
            }
            return GithubReleaseInfo(
                tagName = tagName,
                releaseName = releaseName,
                releaseNotes = safeNotes,
                releaseUrl = releaseUrl,
                publishedAt = publishedAt,
                versionCode = releaseVersionCode,
                versionCodeSource = versionCodeSource,
                assetName = null,
                downloadUrl = null,
                assetSize = 0L,
                selectedAbi = null,
                sha256 = null,
                checksumSource = ChecksumSource.NONE,
                status = if (versionStatus == UpdateStatus.UPDATE_AVAILABLE || apkCandidates.isEmpty()) {
                    UpdateStatus.NO_COMPATIBLE_APK
                } else {
                    versionStatus
                },
                statusReason = reason,
            )
        }

        val selectedAsset = compatible.first
        val assetName = selectedAsset.optString("name")
        val assetSize = selectedAsset.optLong("size", 0L)
        val selectedAbi = compatible.third
        val downloadUrl = selectedAsset.optString("browser_download_url", "")
        if (!isTrustedHttpsUrl(downloadUrl, githubApiOrWebOnly = true)) {
            throw IOException("The release APK does not have a trusted GitHub HTTPS download URL.")
        }

        // 3. Resolve & cross-check SHA-256 checksum
        val githubDigest = (selectedAsset.opt("digest") as? String)
            ?.takeIf { it.startsWith("sha256:", ignoreCase = true) }
            ?.let { normalizeSha256(it) }
        val metadataSha = metadata?.assets?.get(assetName.lowercase(Locale.ROOT))?.sha256

        var checksumAssetSha: String? = null
        val checksumAsset = findMatchingChecksumAsset(allAssets, assetName)
        if (githubDigest == null && checksumAsset != null) {
            val shaUrl = checksumAsset.optString("browser_download_url", "")
            if (isTrustedHttpsUrl(shaUrl, githubApiOrWebOnly = true)) {
                val shaText = runCatching { fetchTrustedText(shaUrl) }.getOrNull()
                if (shaText != null) {
                    checksumAssetSha = parseSha256AssetText(shaText, assetName)
                }
            }
        }

        // Reject conflicting checksums if multiple trustworthy sources disagree
        val availableHashes = buildList {
            if (githubDigest != null) add(ChecksumSource.GITHUB_DIGEST to githubDigest)
            if (metadataSha != null) add(ChecksumSource.METADATA_JSON to metadataSha)
            if (checksumAssetSha != null) add(ChecksumSource.SHA256_ASSET to checksumAssetSha)
        }
        val distinctHashes = availableHashes.map { it.second }.distinct()
        if (distinctHashes.size > 1) {
            return GithubReleaseInfo(
                tagName = tagName,
                releaseName = releaseName,
                releaseNotes = safeNotes,
                releaseUrl = releaseUrl,
                publishedAt = publishedAt,
                versionCode = releaseVersionCode,
                versionCodeSource = versionCodeSource,
                assetName = assetName,
                downloadUrl = null,
                assetSize = assetSize,
                selectedAbi = selectedAbi,
                sha256 = null,
                checksumSource = ChecksumSource.NONE,
                status = UpdateStatus.CHECKSUM_MISSING,
                statusReason = "Conflicting SHA-256 checksums were reported for $assetName. Update blocked for safety.",
            )
        }

        val resolvedHashPair = availableHashes.firstOrNull()
        val finalSha = resolvedHashPair?.second
        val finalSource = resolvedHashPair?.first ?: ChecksumSource.NONE

        val (finalStatus, reason) = when {
            versionStatus != UpdateStatus.UPDATE_AVAILABLE -> {
                versionStatus to when (versionStatus) {
                    UpdateStatus.UP_TO_DATE -> "You're using the latest published version."
                    UpdateStatus.INSTALLED_NEWER -> "This installed build is newer than the latest published release."
                    else -> "Could not reliably compare the release version with the installed version."
                }
            }
            finalSha == null -> {
                UpdateStatus.CHECKSUM_MISSING to
                    "No trustworthy SHA-256 checksum was provided for $assetName (missing GitHub digest and .sha256 file). Download blocked for safety."
            }
            assetSize <= 0L || assetSize > MAX_APK_BYTES -> {
                UpdateStatus.NO_COMPATIBLE_APK to "The APK size reported by GitHub is invalid or exceeds the ${MAX_APK_BYTES / (1024 * 1024)} MB safety limit."
            }
            else -> {
                UpdateStatus.UPDATE_AVAILABLE to "A compatible, checksum-verified update is available."
            }
        }

        return GithubReleaseInfo(
            tagName = tagName,
            releaseName = releaseName,
            releaseNotes = safeNotes,
            releaseUrl = releaseUrl,
            publishedAt = publishedAt,
            versionCode = releaseVersionCode,
            versionCodeSource = versionCodeSource,
            assetName = assetName,
            downloadUrl = downloadUrl,
            assetSize = assetSize,
            selectedAbi = selectedAbi,
            sha256 = finalSha,
            checksumSource = finalSource,
            status = finalStatus,
            statusReason = reason,
        )
    }

    private fun findMatchingChecksumAsset(assets: List<JSONObject>, apkName: String): JSONObject? {
        val lowerApk = apkName.lowercase(Locale.ROOT)
        val exactNames = listOf(
            "$lowerApk.sha256",
            "$lowerApk.sha256.txt",
            "$lowerApk.sha256sum",
        )
        for (candidateName in exactNames) {
            assets.firstOrNull { it.optString("name").lowercase(Locale.ROOT) == candidateName }?.let { return it }
        }
        val listNames = listOf("sha256sums.txt", "sha256sums", "checksums.sha256", "checksums.txt")
        for (listName in listNames) {
            assets.firstOrNull { it.optString("name").lowercase(Locale.ROOT) == listName }?.let { return it }
        }
        return null
    }
}

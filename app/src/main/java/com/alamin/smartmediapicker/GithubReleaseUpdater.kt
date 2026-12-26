package com.alamin.smartmediapicker

import android.content.Context
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.pm.PackageInfoCompat
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.Locale
import kotlin.coroutines.coroutineContext

data class ApkArchiveCheckResult(
    val isCompatible: Boolean,
    val archivePackageName: String?,
    val archiveVersionCode: Long,
    val archiveVersionName: String?,
    val error: String? = null,
)

object GithubReleaseUpdater {
    private const val LATEST_RELEASE_API =
        "https://api.github.com/repos/hossenmdalamin/Smart-File-manager-/releases/latest"
    private const val MAX_RELEASE_JSON_BYTES = 2L * 1024L * 1024L
    private const val MAX_TEXT_ASSET_BYTES = 128L * 1024L
    private const val MAX_REDIRECTS = 5

    suspend fun fetchLatestRelease(
        installedVersionCode: Long,
        installedVersionName: String,
    ): GithubReleaseInfo = withContext(Dispatchers.IO) {
        val jsonText = readTrustedHttpsText(
            urlString = LATEST_RELEASE_API,
            accept = "application/vnd.github+json",
            maxBytes = MAX_RELEASE_JSON_BYTES,
        )
        UpdateVerifier.evaluateReleaseJson(
            jsonText = jsonText,
            installedVersionCode = installedVersionCode,
            installedVersionName = installedVersionName,
            supportedAbis = Build.SUPPORTED_ABIS.toList(),
            expectedPackageName = UpdateVerifier.EXPECTED_PACKAGE_NAME,
            fetchTrustedText = { assetUrl ->
                readTrustedHttpsText(
                    urlString = assetUrl,
                    accept = "application/octet-stream, text/plain, application/json",
                    maxBytes = MAX_TEXT_ASSET_BYTES,
                )
            },
        )
    }

    suspend fun downloadAndVerify(
        context: Context,
        release: GithubReleaseInfo,
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit = { _, _ -> },
    ): File = withContext(Dispatchers.IO) {
        val downloadUrl = release.downloadUrl
            ?: throw IOException("No compatible APK download URL is available.")
        val expectedDigest = release.sha256
            ?: throw IOException("No trustworthy SHA-256 checksum is available, so this APK cannot be installed.")
        if (release.assetSize <= 0L || release.assetSize > UpdateVerifier.MAX_APK_BYTES) {
            throw IOException("The APK size reported by GitHub is invalid or exceeds the download limit.")
        }
        if (!UpdateVerifier.isTrustedHttpsUrl(downloadUrl, githubApiOrWebOnly = true)) {
            throw IOException("The release APK URL is not a trusted GitHub HTTPS address.")
        }

        val directory = File(context.cacheDir, "updates")
        if (!directory.exists() && !directory.mkdirs()) {
            throw IOException("Could not prepare the private update download folder.")
        }

        val safeTag = release.tagName.replace(Regex("[^A-Za-z0-9._-]"), "_")
        val apkFile = File(directory, "smart-file-manager-$safeTag.apk")
        val temporaryFile = File(directory, "smart-file-manager-$safeTag.apk.part")
        temporaryFile.delete()

        val connection = openTrustedHttpsConnection(
            initialUrl = downloadUrl,
            accept = "application/octet-stream",
            connectTimeoutMs = 20_000,
            readTimeoutMs = 30_000,
        )

        try {
            val responseCode = connection.responseCode
            if (responseCode !in 200..299) {
                throw mapHttpError(connection, responseCode, contextLabel = "APK download")
            }

            val digest = MessageDigest.getInstance("SHA-256")
            var downloadedBytes = 0L
            onProgress(0L, release.assetSize)

            connection.inputStream.buffered().use { input ->
                temporaryFile.outputStream().buffered().use { output ->
                    val buffer = ByteArray(16 * 1024)
                    var lastReportedBytes = 0L
                    while (true) {
                        coroutineContext.ensureActive()
                        val count = input.read(buffer)
                        if (count < 0) break
                        downloadedBytes += count
                        if (downloadedBytes > UpdateVerifier.MAX_APK_BYTES || downloadedBytes > release.assetSize) {
                            throw IOException("Downloaded APK is larger than the size reported by GitHub.")
                        }
                        digest.update(buffer, 0, count)
                        output.write(buffer, 0, count)
                        if (downloadedBytes - lastReportedBytes >= 64 * 1024 || downloadedBytes == release.assetSize) {
                            lastReportedBytes = downloadedBytes
                            onProgress(downloadedBytes, release.assetSize)
                        }
                    }
                    output.flush()
                }
            }

            coroutineContext.ensureActive()

            if (downloadedBytes != release.assetSize) {
                throw IOException("Download was incomplete ($downloadedBytes of ${release.assetSize} bytes).")
            }
            val actualDigest = digest.digest().joinToString("") { "%02x".format(it) }
            if (!actualDigest.equals(expectedDigest, ignoreCase = true)) {
                throw IOException("APK SHA-256 checksum mismatch. The corrupted or altered file was discarded.")
            }

            val zipCheck = UpdateVerifier.validateApkZip(temporaryFile, Build.SUPPORTED_ABIS.toList())
            if (!zipCheck.isValid) {
                throw IOException(zipCheck.error ?: "Downloaded file is not a valid compatible APK.")
            }

            // Remove stale cached APKs inside our own private updates/ directory
            directory.listFiles()?.forEach { file ->
                if (file.isFile && file.name != temporaryFile.name && file.name.endsWith(".apk")) {
                    runCatching { file.delete() }
                }
            }
            if (apkFile.exists() && !apkFile.delete()) {
                throw IOException("Could not replace the previous downloaded update.")
            }
            if (!temporaryFile.renameTo(apkFile)) {
                throw IOException("Could not finalize the verified APK download.")
            }
            apkFile
        } catch (cancelled: CancellationException) {
            temporaryFile.delete()
            throw cancelled
        } catch (error: Exception) {
            temporaryFile.delete()
            throw error
        } finally {
            connection.disconnect()
        }
    }

    /** Re-verifies cached APK existence, size, SHA-256, and ZIP structure before opening installer. */
    suspend fun reverifyCachedApk(
        apkFile: File,
        expectedSha256: String,
        expectedSize: Long,
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            check(apkFile.isFile) { "The downloaded update file is no longer available. Please download it again." }
            check(expectedSize <= 0L || apkFile.length() == expectedSize) {
                "Cached APK size does not match release metadata. Please download it again."
            }
            val digest = MessageDigest.getInstance("SHA-256")
            FileInputStream(apkFile).buffered().use { input ->
                val buffer = ByteArray(16 * 1024)
                while (true) {
                    val count = input.read(buffer)
                    if (count < 0) break
                    digest.update(buffer, 0, count)
                }
            }
            val actual = digest.digest().joinToString("") { "%02x".format(it) }
            check(actual.equals(expectedSha256, ignoreCase = true)) {
                "Cached APK integrity check failed (SHA-256 mismatch). Please download it again."
            }
            val zipCheck = UpdateVerifier.validateApkZip(apkFile, Build.SUPPORTED_ABIS.toList())
            check(zipCheck.isValid) { zipCheck.error ?: "Cached file is not a valid APK." }
        }
    }

    /**
     * Checks the downloaded APK archive via Android PackageManager before hand-off.
     * Note: Android's system PackageInstaller still performs the final authoritative check.
     */
    fun inspectApkArchive(
        context: Context,
        apkFile: File,
        installedVersionCode: Long,
    ): ApkArchiveCheckResult {
        val pm = context.packageManager
        val archiveInfo = getArchivePackageInfo(pm, apkFile.absolutePath)
            ?: return ApkArchiveCheckResult(
                isCompatible = false,
                archivePackageName = null,
                archiveVersionCode = 0L,
                archiveVersionName = null,
                error = "Android could not parse the downloaded APK package.",
            )

        val pkgName = archiveInfo.packageName
        val archiveCode = PackageInfoCompat.getLongVersionCode(archiveInfo)
        val archiveName = archiveInfo.versionName

        if (pkgName != context.packageName) {
            return ApkArchiveCheckResult(
                isCompatible = false,
                archivePackageName = pkgName,
                archiveVersionCode = archiveCode,
                archiveVersionName = archiveName,
                error = "Package name mismatch: expected ${context.packageName}, found $pkgName.",
            )
        }
        if (archiveCode <= installedVersionCode) {
            return ApkArchiveCheckResult(
                isCompatible = false,
                archivePackageName = pkgName,
                archiveVersionCode = archiveCode,
                archiveVersionName = archiveName,
                error = "Downloaded APK versionCode ($archiveCode) is not newer than installed ($installedVersionCode).",
            )
        }

        // Pre-flight signing certificate comparison when both installed and archive certs are readable.
        val installedInfo = getInstalledPackageInfoWithCerts(pm, context.packageName)
        val installedCerts = extractCertSha256Set(installedInfo)
        val archiveCerts = extractCertSha256Set(archiveInfo)
        if (installedCerts.isNotEmpty() && archiveCerts.isNotEmpty()) {
            val sharesCert = installedCerts.any { it in archiveCerts }
            if (!sharesCert) {
                val instShort = installedCerts.first().take(12)
                val archShort = archiveCerts.first().take(12)
                return ApkArchiveCheckResult(
                    isCompatible = false,
                    archivePackageName = pkgName,
                    archiveVersionCode = archiveCode,
                    archiveVersionName = archiveName,
                    error = "Signing certificate mismatch (installed: $instShort…, downloaded: $archShort…). " +
                        "Android cannot update the installed app unless the APK is signed by the same key.",
                )
            }
        }

        return ApkArchiveCheckResult(
            isCompatible = true,
            archivePackageName = pkgName,
            archiveVersionCode = archiveCode,
            archiveVersionName = archiveName,
        )
    }

    @Suppress("DEPRECATION")
    private fun getArchivePackageInfo(pm: PackageManager, path: String): PackageInfo? {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val flags = PackageManager.GET_SIGNING_CERTIFICATES.toLong() or
                    PackageManager.GET_SIGNATURES.toLong()
                pm.getPackageArchiveInfo(path, PackageManager.PackageInfoFlags.of(flags))
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                pm.getPackageArchiveInfo(
                    path,
                    PackageManager.GET_SIGNING_CERTIFICATES or PackageManager.GET_SIGNATURES,
                )
            } else {
                pm.getPackageArchiveInfo(path, PackageManager.GET_SIGNATURES)
            }
        } catch (_: Exception) {
            null
        }
    }

    @Suppress("DEPRECATION")
    private fun getInstalledPackageInfoWithCerts(pm: PackageManager, packageName: String): PackageInfo? {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val flags = PackageManager.GET_SIGNING_CERTIFICATES.toLong() or
                    PackageManager.GET_SIGNATURES.toLong()
                pm.getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(flags))
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                pm.getPackageInfo(
                    packageName,
                    PackageManager.GET_SIGNING_CERTIFICATES or PackageManager.GET_SIGNATURES,
                )
            } else {
                pm.getPackageInfo(packageName, PackageManager.GET_SIGNATURES)
            }
        } catch (_: Exception) {
            null
        }
    }

    @Suppress("DEPRECATION")
    private fun extractCertSha256Set(info: PackageInfo?): Set<String> {
        if (info == null) return emptySet()
        val hashes = linkedSetOf<String>()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val signingInfo = info.signingInfo
            if (signingInfo != null) {
                val sigs = if (signingInfo.hasMultipleSigners()) {
                    signingInfo.apkContentsSigners
                } else {
                    signingInfo.signingCertificateHistory
                }
                sigs?.forEach { sig ->
                    hashes += sha256Hex(sig.toByteArray())
                }
            }
        }
        if (hashes.isEmpty()) {
            info.signatures?.forEach { sig ->
                hashes += sha256Hex(sig.toByteArray())
            }
        }
        return hashes
    }

    private fun sha256Hex(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        return digest.joinToString("") { "%02x".format(it) }
    }

    private fun readTrustedHttpsText(urlString: String, accept: String, maxBytes: Long): String {
        val connection = openTrustedHttpsConnection(
            initialUrl = urlString,
            accept = accept,
            connectTimeoutMs = 15_000,
            readTimeoutMs = 20_000,
        )
        try {
            val responseCode = connection.responseCode
            if (responseCode !in 200..299) {
                throw mapHttpError(connection, responseCode, contextLabel = "GitHub Releases check")
            }
            val output = ByteArrayOutputStream()
            connection.inputStream.use { input ->
                val buffer = ByteArray(8 * 1024)
                var total = 0L
                while (true) {
                    val count = input.read(buffer)
                    if (count < 0) break
                    total += count
                    if (total > maxBytes) throw IOException("GitHub returned an unexpectedly large response.")
                    output.write(buffer, 0, count)
                }
            }
            return output.toString(Charsets.UTF_8.name())
        } finally {
            connection.disconnect()
        }
    }

    private fun openTrustedHttpsConnection(
        initialUrl: String,
        accept: String,
        connectTimeoutMs: Int,
        readTimeoutMs: Int,
    ): HttpURLConnection {
        var currentUrl = initialUrl
        var redirects = 0
        while (true) {
            if (!UpdateVerifier.isTrustedHttpsUrl(currentUrl, githubApiOrWebOnly = false)) {
                throw IOException("Blocked untrusted or non-HTTPS update URL.")
            }
            val conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = false
                connectTimeout = connectTimeoutMs
                readTimeout = readTimeoutMs
                requestMethod = "GET"
                setRequestProperty("User-Agent", "Smart-File-Manager-Android")
                setRequestProperty("Accept", accept)
                if (currentUrl.startsWith("https://api.github.com/")) {
                    setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
                }
            }
            val code = conn.responseCode
            if (code in 301..303 || code == 307 || code == 308) {
                val location = conn.getHeaderField("Location")
                conn.disconnect()
                if (location.isNullOrBlank()) {
                    throw IOException("GitHub returned a redirect without a target URL.")
                }
                redirects++
                if (redirects > MAX_REDIRECTS) {
                    throw IOException("Too many redirects while contacting GitHub.")
                }
                currentUrl = URL(URL(currentUrl), location).toString()
                continue
            }
            return conn
        }
    }

    private fun mapHttpError(conn: HttpURLConnection, code: Int, contextLabel: String): IOException {
        val remaining = conn.getHeaderField("X-RateLimit-Remaining")
        val retryAfter = conn.getHeaderField("Retry-After")
        return when {
            code == 404 && contextLabel.contains("Releases") ->
                IOException("No published stable release was found on GitHub yet.")
            code == 429 || (code == 403 && remaining == "0") -> {
                val waitHint = retryAfter?.let { " Retry after $it seconds." } ?: " Please try again later."
                IOException("GitHub API rate limit reached.$waitHint")
            }
            code >= 500 -> IOException("GitHub is temporarily unavailable (HTTP $code). Please try again later.")
            else -> IOException("$contextLabel failed (HTTP $code).")
        }
    }
}

package com.alamin.smartmediapicker

import android.content.Context
import android.os.Build
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.Locale

data class GithubReleaseInfo(
    val tagName: String,
    val releaseName: String,
    val releaseNotes: String,
    val releaseUrl: String,
    val assetName: String,
    val downloadUrl: String,
    val assetSize: Long,
    val sha256: String?,
)

object GithubReleaseUpdater {
    private const val LATEST_RELEASE_API =
        "https://api.github.com/repos/hossenmdalamin/Smart-File-manager-/releases/latest"
    private const val MAX_RELEASE_JSON_BYTES = 2L * 1024L * 1024L
    private const val MAX_APK_BYTES = 250L * 1024L * 1024L

    suspend fun fetchLatestRelease(): GithubReleaseInfo = withContext(Dispatchers.IO) {
        val jsonText = readHttpsText(
            LATEST_RELEASE_API,
            accept = "application/vnd.github+json",
            maxBytes = MAX_RELEASE_JSON_BYTES,
        )
        val release = JSONObject(jsonText)
        if (release.optBoolean("draft", false) || release.optBoolean("prerelease", false)) {
            throw IOException("GitHub did not return a stable public release.")
        }

        val assets = release.optJSONArray("assets")
            ?: throw IOException("The latest GitHub Release has no APK assets.")
        val candidates = (0 until assets.length()).mapNotNull { index ->
            assets.optJSONObject(index)?.takeIf {
                it.optString("name").endsWith(".apk", ignoreCase = true)
            }
        }
        if (candidates.isEmpty()) throw IOException("No APK file was found in the latest GitHub Release.")

        val supportedAbis = Build.SUPPORTED_ABIS
        val selectedAsset = candidates
            .map { it to abiScore(it.optString("name"), supportedAbis) }
            .filter { it.second >= 0 }
            .maxByOrNull { it.second }
            ?.first
            ?: throw IOException(
                "No APK in the latest release matches this device (${supportedAbis.joinToString()})."
            )

        val downloadUrl = selectedAsset.optString("browser_download_url")
        if (!downloadUrl.startsWith("https://github.com/")) {
            throw IOException("The release APK does not have a trusted GitHub HTTPS download URL.")
        }

        val digest = selectedAsset.opt("digest")
            .let { it as? String }
            ?.takeIf { it.startsWith("sha256:", ignoreCase = true) }
            ?.substringAfter(':')
            ?.lowercase(Locale.ROOT)
            ?.takeIf { it.matches(Regex("[a-f0-9]{64}")) }

        GithubReleaseInfo(
            tagName = release.optString("tag_name", "").ifBlank { "unknown" },
            releaseName = release.optString("name", "").ifBlank { release.optString("tag_name", "Release") },
            releaseNotes = release.optString("body", ""),
            releaseUrl = release.optString("html_url", ""),
            assetName = selectedAsset.optString("name"),
            downloadUrl = downloadUrl,
            assetSize = selectedAsset.optLong("size", 0L),
            sha256 = digest,
        )
    }

    suspend fun downloadAndVerify(context: Context, release: GithubReleaseInfo): File =
        withContext(Dispatchers.IO) {
            val expectedDigest = release.sha256
                ?: throw IOException("GitHub did not provide a SHA-256 checksum for this APK, so it cannot be safely installed.")
            if (release.assetSize <= 0L || release.assetSize > MAX_APK_BYTES) {
                throw IOException("The APK size reported by GitHub is invalid or exceeds the download limit.")
            }

            val directory = File(context.cacheDir, "updates")
            if (!directory.exists() && !directory.mkdirs()) {
                throw IOException("Could not prepare the update download folder.")
            }

            val safeTag = release.tagName.replace(Regex("[^A-Za-z0-9._-]"), "_")
            val apkFile = File(directory, "smart-file-manager-$safeTag.apk")
            val temporaryFile = File(directory, "smart-file-manager-$safeTag.apk.part")
            temporaryFile.delete()

            val connection = (URL(release.downloadUrl).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = true
                connectTimeout = 20_000
                readTimeout = 30_000
                requestMethod = "GET"
                setRequestProperty("User-Agent", "Smart-File-Manager-Android")
                setRequestProperty("Accept", "application/octet-stream")
            }

            try {
                val responseCode = connection.responseCode
                if (responseCode !in 200..299) {
                    throw IOException("GitHub APK download failed (HTTP $responseCode).")
                }
                if (connection.url.protocol != "https") {
                    throw IOException("The APK download was redirected to a non-secure connection.")
                }

                val digest = MessageDigest.getInstance("SHA-256")
                var downloadedBytes = 0L
                connection.inputStream.buffered().use { input ->
                    temporaryFile.outputStream().buffered().use { output ->
                        val buffer = ByteArray(16 * 1024)
                        while (true) {
                            val count = input.read(buffer)
                            if (count < 0) break
                            downloadedBytes += count
                            if (downloadedBytes > MAX_APK_BYTES || downloadedBytes > release.assetSize) {
                                throw IOException("The downloaded APK is larger than the size reported by GitHub.")
                            }
                            digest.update(buffer, 0, count)
                            output.write(buffer, 0, count)
                        }
                        output.flush()
                    }
                }

                if (downloadedBytes != release.assetSize) {
                    throw IOException("The downloaded APK size does not match the GitHub release asset.")
                }
                val actualDigest = digest.digest().joinToString("") { "%02x".format(it) }
                if (!actualDigest.equals(expectedDigest, ignoreCase = true)) {
                    throw IOException("APK SHA-256 verification failed. The file was not installed.")
                }

                if (apkFile.exists() && !apkFile.delete()) {
                    throw IOException("Could not replace the previous downloaded update.")
                }
                if (!temporaryFile.renameTo(apkFile)) {
                    throw IOException("Could not finalize the verified APK download.")
                }
                apkFile
            } catch (error: Exception) {
                temporaryFile.delete()
                throw error
            } finally {
                connection.disconnect()
            }
        }

    fun isNewerVersion(latestTag: String, installedVersion: String): Boolean {
        val latest = versionParts(latestTag)
        val installed = versionParts(installedVersion)
        if (latest.isEmpty() || installed.isEmpty()) {
            return latestTag.trimStart('v', 'V') != installedVersion.trimStart('v', 'V')
        }

        for (index in 0 until maxOf(latest.size, installed.size)) {
            val latestPart = latest.getOrElse(index) { 0L }
            val installedPart = installed.getOrElse(index) { 0L }
            if (latestPart != installedPart) return latestPart > installedPart
        }
        return false
    }

    private fun versionParts(value: String): List<Long> {
        val numericVersion = Regex("""\d+(?:\.\d+){0,3}""").find(value)?.value ?: return emptyList()
        return numericVersion.split('.').mapNotNull { it.toLongOrNull() }
    }

    private fun abiScore(assetName: String, supportedAbis: Array<String>): Int {
        val lowerName = assetName.lowercase(Locale.ROOT)
        val assetAbi = when {
            lowerName.contains("universal") -> null
            lowerName.contains("arm64-v8a") || lowerName.contains("arm64") || lowerName.contains("aarch64") -> "arm64-v8a"
            lowerName.contains("armeabi-v7a") || lowerName.contains("armv7") -> "armeabi-v7a"
            lowerName.contains("x86_64") || lowerName.contains("x64") -> "x86_64"
            lowerName.contains("x86") -> "x86"
            else -> null
        } ?: return 0

        val index = supportedAbis.indexOf(assetAbi)
        return if (index >= 0) 100 - index else -1
    }

    private fun readHttpsText(url: String, accept: String, maxBytes: Long): String {
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            instanceFollowRedirects = true
            connectTimeout = 15_000
            readTimeout = 20_000
            requestMethod = "GET"
            setRequestProperty("User-Agent", "Smart-File-Manager-Android")
            setRequestProperty("Accept", accept)
        }
        try {
            val responseCode = connection.responseCode
            if (responseCode !in 200..299) {
                throw IOException("Could not check GitHub Releases (HTTP $responseCode).")
            }
            val output = ByteArrayOutputStream()
            connection.inputStream.use { input ->
                val buffer = ByteArray(8 * 1024)
                var total = 0L
                while (true) {
                    val count = input.read(buffer)
                    if (count < 0) break
                    total += count
                    if (total > maxBytes) throw IOException("GitHub returned an unexpectedly large release response.")
                    output.write(buffer, 0, count)
                }
            }
            return output.toString(Charsets.UTF_8.name())
        } finally {
            connection.disconnect()
        }
    }
}

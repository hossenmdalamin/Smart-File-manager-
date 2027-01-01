package com.alamin.smartmediapicker

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.os.Build
import android.util.Size
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.RandomAccessFile
import java.security.MessageDigest
import java.util.Calendar
import java.util.Locale
import kotlin.coroutines.coroutineContext

data class DuplicateGroup(
    val sha256: String,
    val sizeBytes: Long,
    val files: List<FileEntry>,
) {
    val wastedBytes: Long get() = sizeBytes * (files.size - 1).coerceAtLeast(0)
}

data class SimilarImageGroup(
    val files: List<FileEntry>,
    val maxHashDistance: Int,
) {
    val id: String get() = files.firstOrNull()?.absolutePath.orEmpty()
}

data class BlurryPhotoItem(
    val file: FileEntry,
    val sharpnessScore: Double,
    val width: Int,
    val height: Int,
    val reason: String,
)

data class EmptyFolderItem(
    val path: String,
    val name: String,
    val relativePath: String,
)

data class CleanScanResult(
    val duplicateGroups: List<DuplicateGroup> = emptyList(),
    val similarImageGroups: List<SimilarImageGroup> = emptyList(),
    val largeFiles: List<FileEntry> = emptyList(),
    val oldScreenshots: List<FileEntry> = emptyList(),
    val sentMedia: List<FileEntry> = emptyList(),
    val blurryPhotos: List<BlurryPhotoItem> = emptyList(),
    val emptyFolders: List<EmptyFolderItem> = emptyList(),
    val oldApks: List<FileEntry> = emptyList(),
    val scannedAtMs: Long = 0L,
) {
    val duplicateWastedBytes: Long get() = duplicateGroups.sumOf { it.wastedBytes }
    val duplicateCopyCount: Int get() = duplicateGroups.sumOf { (it.files.size - 1).coerceAtLeast(0) }
    val largeFilesBytes: Long get() = largeFiles.sumOf { it.sizeBytes }
    val oldScreenshotsBytes: Long get() = oldScreenshots.sumOf { it.sizeBytes }
    val sentMediaBytes: Long get() = sentMedia.sumOf { it.sizeBytes }
    val blurryPhotosBytes: Long get() = blurryPhotos.sumOf { it.file.sizeBytes }
    val oldApksBytes: Long get() = oldApks.sumOf { it.sizeBytes }
    val totalSuggestionsBytes: Long
        get() = duplicateWastedBytes + oldScreenshotsBytes + sentMediaBytes + blurryPhotosBytes + oldApksBytes

    fun prunePaths(removedPaths: Set<String>): CleanScanResult {
        if (removedPaths.isEmpty()) return this
        val updatedDups = duplicateGroups.mapNotNull { grp ->
            val kept = grp.files.filterNot { it.absolutePath in removedPaths }
            if (kept.size >= 2) grp.copy(files = kept) else null
        }
        return copy(
            duplicateGroups = updatedDups,
            similarImageGroups = similarImageGroups.mapNotNull { group ->
                val kept = group.files.filterNot { it.absolutePath in removedPaths }
                if (kept.size >= 2) group.copy(files = kept) else null
            },
            largeFiles = largeFiles.filterNot { it.absolutePath in removedPaths },
            oldScreenshots = oldScreenshots.filterNot { it.absolutePath in removedPaths },
            sentMedia = sentMedia.filterNot { it.absolutePath in removedPaths },
            blurryPhotos = blurryPhotos.filterNot { it.file.absolutePath in removedPaths },
            oldApks = oldApks.filterNot { it.absolutePath in removedPaths },
        )
    }
}

data class CleanUiState(
    val result: CleanScanResult? = null,
    val isScanning: Boolean = false,
    val statusText: String = "",
)

data class CleanCallbacks(
    val onRunScan: (largeMb: Int, screenshotDays: Int) -> Unit,
    val onDeleteEmptyFolder: (EmptyFolderItem) -> Unit,
)

data class TimelineSection(
    val label: String,
    val items: List<FileEntry>,
)

internal data class CleanQuickFindings(
    val largeFiles: List<FileEntry>,
    val oldScreenshots: List<FileEntry>,
    val sentMedia: List<FileEntry>,
    val oldApks: List<FileEntry>,
)

object CleanAnalyzer {

    private val TEXT_EXTENSIONS = setOf(
        "txt", "log", "md", "json", "csv", "xml", "html", "htm", "css", "js", "ts",
        "kt", "kts", "java", "py", "sh", "ini", "cfg", "conf", "yml", "yaml", "toml",
        "sql", "properties", "gradle", "env", "rtf",
    )

    private val SKIP_EMPTY_DIRS = setOf(
        ".SmartFileManagerTrash", "Android", "LOST.DIR",
    )

    fun isTextViewable(extension: String, mimeType: String): Boolean {
        val ext = extension.trim().lowercase(Locale.ROOT)
        val mime = mimeType.trim().lowercase(Locale.ROOT)
        return ext in TEXT_EXTENSIONS ||
            mime.startsWith("text/") ||
            mime == "application/json" ||
            mime == "application/xml"
    }

    fun isPdfFile(extension: String, mimeType: String): Boolean {
        return extension.equals("pdf", ignoreCase = true) ||
            mimeType.equals("application/pdf", ignoreCase = true)
    }

    fun isAudioFile(file: FileEntry): Boolean = file.category == FileCategory.AUDIO

    /** Groups files into Today / Yesterday / This Week / Earlier This Month / Older buckets. */
    fun groupRecentTimeline(files: List<FileEntry>, nowSec: Long = System.currentTimeMillis() / 1000L): List<TimelineSection> {
        if (files.isEmpty()) return emptyList()
        val cal = Calendar.getInstance().apply {
            timeInMillis = nowSec * 1000L
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val todayStart = cal.timeInMillis / 1000L
        val yesterdayStart = todayStart - 86_400L
        val weekStart = todayStart - 6L * 86_400L
        val monthStart = todayStart - 29L * 86_400L

        val today = mutableListOf<FileEntry>()
        val yesterday = mutableListOf<FileEntry>()
        val thisWeek = mutableListOf<FileEntry>()
        val thisMonth = mutableListOf<FileEntry>()
        val older = mutableListOf<FileEntry>()

        for (file in files.sortedByDescending { it.dateModifiedSec }) {
            val ts = file.dateModifiedSec
            when {
                ts >= todayStart -> today += file
                ts >= yesterdayStart -> yesterday += file
                ts >= weekStart -> thisWeek += file
                ts >= monthStart -> thisMonth += file
                else -> older += file
            }
        }

        return buildList {
            if (today.isNotEmpty()) add(TimelineSection("Today", today))
            if (yesterday.isNotEmpty()) add(TimelineSection("Yesterday", yesterday))
            if (thisWeek.isNotEmpty()) add(TimelineSection("This Week", thisWeek))
            if (thisMonth.isNotEmpty()) add(TimelineSection("Last 30 Days", thisMonth))
            if (older.isNotEmpty()) add(TimelineSection("Older", older))
        }
    }

    /** Pure variance-of-Laplacian blur metric on ARGB pixel array. Lower value = blurrier image. */
    fun computeLaplacianVariance(pixels: IntArray, width: Int, height: Int): Double {
        if (width < 3 || height < 3 || pixels.size < width * height) return 999.0
        val gray = DoubleArray(width * height)
        for (i in 0 until width * height) {
            val c = pixels[i]
            val r = (c shr 16) and 0xFF
            val g = (c shr 8) and 0xFF
            val b = c and 0xFF
            gray[i] = 0.299 * r + 0.587 * g + 0.114 * b
        }
        var count = 0
        var sum = 0.0
        var sumSq = 0.0
        for (y in 1 until height - 1) {
            val row = y * width
            for (x in 1 until width - 1) {
                val idx = row + x
                val lap = (4.0 * gray[idx]) -
                    gray[idx - 1] - gray[idx + 1] -
                    gray[idx - width] - gray[idx + width]
                sum += lap
                sumSq += lap * lap
                count++
            }
        }
        if (count == 0) return 999.0
        val mean = sum / count
        return (sumSq / count) - (mean * mean)
    }

    fun findLargeFiles(files: List<FileEntry>, minMb: Int): List<FileEntry> {
        val threshold = minMb.coerceAtLeast(1) * 1024L * 1024L
        return files.filter { it.sizeBytes >= threshold }.sortedByDescending { it.sizeBytes }
    }

    fun findOldScreenshots(
        files: List<FileEntry>,
        minAgeDays: Int,
        nowSec: Long = System.currentTimeMillis() / 1000L,
    ): List<FileEntry> {
        val cutoff = nowSec - minAgeDays.coerceAtLeast(1) * 86_400L
        return files.filter { file ->
            if (!file.isImage) return@filter false
            val isShot = file.relativePath.contains("screenshot", ignoreCase = true) ||
                file.name.contains("screenshot", ignoreCase = true)
            isShot && file.dateModifiedSec in 1L..cutoff
        }.sortedBy { it.dateModifiedSec }
    }

    fun findSentMedia(files: List<FileEntry>): List<FileEntry> =
        files.filter { it.isSentOrForwarded }.sortedByDescending { it.sizeBytes }

    fun findOldApks(files: List<FileEntry>): List<FileEntry> =
        files.filter { it.category == FileCategory.APKS }.sortedByDescending { it.sizeBytes }

    /** Builds Smart Clean's four metadata-only suggestion lists on a CPU dispatcher in one pass. */
    internal suspend fun findQuickFindings(
        files: List<FileEntry>,
        largeThresholdMb: Int,
        screenshotAgeDays: Int,
        nowSec: Long = System.currentTimeMillis() / 1000L,
    ): CleanQuickFindings = withContext(Dispatchers.Default) {
        val largeThreshold = largeThresholdMb.coerceAtLeast(1) * 1024L * 1024L
        val screenshotCutoff = nowSec - screenshotAgeDays.coerceAtLeast(1) * 86_400L
        val large = ArrayList<FileEntry>()
        val screenshots = ArrayList<FileEntry>()
        val sent = ArrayList<FileEntry>()
        val apks = ArrayList<FileEntry>()

        for (file in files) {
            if (file.sizeBytes >= largeThreshold) large += file
            if (file.isImage && file.dateModifiedSec in 1L..screenshotCutoff &&
                (file.relativePath.contains("screenshot", ignoreCase = true) ||
                    file.name.contains("screenshot", ignoreCase = true))
            ) {
                screenshots += file
            }
            if (file.isSentOrForwarded) sent += file
            if (file.category == FileCategory.APKS) apks += file
        }

        CleanQuickFindings(
            largeFiles = large.sortedByDescending { it.sizeBytes },
            oldScreenshots = screenshots.sortedBy { it.dateModifiedSec },
            sentMedia = sent.sortedByDescending { it.sizeBytes },
            oldApks = apks.sortedByDescending { it.sizeBytes },
        )
    }

    /** Samples same-size candidates cheaply, then confirms possible duplicates with full SHA-256. */
    suspend fun findDuplicateGroups(
        files: List<FileEntry>,
        minSizeBytes: Long = 1024L,
        maxHashCandidates: Int = 600,
    ): List<DuplicateGroup> = withContext(Dispatchers.IO) {
        val bySize = HashMap<Long, MutableList<FileEntry>>()
        for (file in files) {
            if (file.sizeBytes < minSizeBytes) continue
            bySize.getOrPut(file.sizeBytes) { mutableListOf() }.add(file)
        }
        val candidateLists = bySize.values.filter { it.size >= 2 }.sortedByDescending { it.first().sizeBytes }
        val byFingerprint = LinkedHashMap<String, MutableList<FileEntry>>()
        var sampledCount = 0

        for (sameSizeList in candidateLists) {
            for (file in sameSizeList) {
                coroutineContext.ensureActive()
                if (sampledCount >= maxHashCandidates) break
                val f = File(file.absolutePath)
                if (!f.isFile || !f.canRead()) continue
                val fingerprint = quickFingerprintOfFile(f) ?: continue
                sampledCount++
                byFingerprint.getOrPut("${file.sizeBytes}:$fingerprint") { mutableListOf() }.add(file)
            }
            if (sampledCount >= maxHashCandidates) break
        }

        val byHash = LinkedHashMap<String, MutableList<FileEntry>>()
        var hashedCount = 0
        for (possibleDuplicates in byFingerprint.values) {
            if (possibleDuplicates.size < 2) continue
            for (file in possibleDuplicates) {
                coroutineContext.ensureActive()
                if (hashedCount >= maxHashCandidates) break
                val hash = sha256OfFile(File(file.absolutePath)) ?: continue
                hashedCount++
                byHash.getOrPut(hash) { mutableListOf() }.add(file)
            }
            if (hashedCount >= maxHashCandidates) break
        }

        byHash.entries
            .filter { it.value.size >= 2 }
            .map { (hash, list) ->
                // Sort oldest first so index 0 is treated as "Original" and others as copies
                val ordered = list.sortedBy { it.dateModifiedSec }
                DuplicateGroup(sha256 = hash, sizeBytes = ordered.first().sizeBytes, files = ordered)
            }
            .sortedByDescending { it.wastedBytes }
    }

    /** Finds likely visual copies with different encodings or file sizes using thumbnail hashes. */
    suspend fun findSimilarImageGroups(
        context: Context,
        files: List<FileEntry>,
        exactGroups: List<DuplicateGroup> = emptyList(),
        maxImages: Int = 700,
        maxDistance: Int = 6,
    ): List<SimilarImageGroup> = withContext(Dispatchers.IO) {
        val exactCopyPaths = exactGroups.flatMapTo(HashSet()) { group ->
            group.files.drop(1).map { it.absolutePath }
        }
        val allCandidates = files.asSequence()
            .filter { it.isImage && !it.isStickerOrGif && !it.isStatusMedia }
            .filterNot { it.absolutePath in exactCopyPaths }
            .sortedByDescending { it.dateModifiedSec }
            .toList()

        val sampleCount = maxImages.coerceAtLeast(1)
        val candidates = if (allCandidates.size <= sampleCount) {
            allCandidates
        } else {
            List(sampleCount) { index ->
                val sourceIndex = index.toLong() * (allCandidates.lastIndex) / (sampleCount - 1).coerceAtLeast(1)
                allCandidates[sourceIndex.toInt()]
            }
        }
        val semaphore = Semaphore(4)
        val hashed = coroutineScope {
            candidates.map { file ->
                async(Dispatchers.IO) {
                    semaphore.withPermit { file to differenceHash(context, file) }
                }
            }.awaitAll().mapNotNull { (file, hash) -> hash?.let { file to it } }
        }

        val clusters = mutableListOf<MutableList<Pair<FileEntry, Long>>>()
        for (candidate in hashed) {
            coroutineContext.ensureActive()
            var bestCluster: MutableList<Pair<FileEntry, Long>>? = null
            var bestDistance = maxDistance + 1
            for (cluster in clusters) {
                val distance = java.lang.Long.bitCount(cluster.first().second xor candidate.second)
                if (distance < bestDistance) {
                    bestDistance = distance
                    bestCluster = cluster
                }
            }
            if (bestCluster != null && bestDistance <= maxDistance) {
                bestCluster += candidate
            } else {
                clusters += mutableListOf(candidate)
            }
        }

        clusters.asSequence()
            .filter { it.size >= 2 }
            .map { cluster ->
                val representative = cluster.first().second
                SimilarImageGroup(
                    files = cluster.map { it.first }.sortedByDescending { it.dateModifiedSec },
                    maxHashDistance = cluster.maxOf { java.lang.Long.bitCount(representative xor it.second) },
                )
            }
            .sortedWith(compareByDescending<SimilarImageGroup> { it.files.size }.thenBy { it.maxHashDistance })
            .toList()
    }

    private suspend fun differenceHash(context: Context, file: FileEntry): Long? = withContext(Dispatchers.IO) {
        runCatching {
            val bitmap = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                context.contentResolver.loadThumbnail(file.uri, Size(128, 128), null)
            } else {
                val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                context.contentResolver.openInputStream(file.uri)?.use { BitmapFactory.decodeStream(it, null, options) }
                if (options.outWidth <= 0 || options.outHeight <= 0) return@runCatching null
                var sample = 1
                while (maxOf(options.outWidth, options.outHeight) / sample > 256) sample *= 2
                val decode = BitmapFactory.Options().apply { inSampleSize = sample }
                context.contentResolver.openInputStream(file.uri)?.use { BitmapFactory.decodeStream(it, null, decode) }
            } ?: return@runCatching null

            try {
                val scaled = Bitmap.createScaledBitmap(bitmap, 9, 8, true)
                try {
                    val pixels = IntArray(72)
                    scaled.getPixels(pixels, 0, 9, 0, 0, 9, 8)
                    var hash = 0L
                    for (y in 0 until 8) {
                        val row = y * 9
                        for (x in 0 until 8) {
                            val left = pixels[row + x]
                            val right = pixels[row + x + 1]
                            val leftLuma = android.graphics.Color.red(left) * 299 + android.graphics.Color.green(left) * 587 + android.graphics.Color.blue(left) * 114
                            val rightLuma = android.graphics.Color.red(right) * 299 + android.graphics.Color.green(right) * 587 + android.graphics.Color.blue(right) * 114
                            hash = (hash shl 1) or if (leftLuma > rightLuma) 1L else 0L
                        }
                    }
                    hash
                } finally {
                    if (scaled !== bitmap) scaled.recycle()
                }
            } finally {
                bitmap.recycle()
            }
        }.getOrNull()
    }

    suspend fun findBlurryPhotos(
        context: Context,
        files: List<FileEntry>,
        maxPhotosToScan: Int = 180,
        blurVarianceThreshold: Double = 65.0,
    ): List<BlurryPhotoItem> = withContext(Dispatchers.Default) {
        val candidates = files
            .filter { it.isImage && !it.isStickerOrGif && !it.isStatusMedia }
            .sortedByDescending { it.dateModifiedSec }
            .take(maxPhotosToScan)
        val results = mutableListOf<BlurryPhotoItem>()

        for (file in candidates) {
            coroutineContext.ensureActive()
            val sample = withContext(Dispatchers.IO) {
                runCatching {
                    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    val absFile = File(file.absolutePath)
                    val dims: Pair<Int, Int>
                    if (absFile.isFile && absFile.canRead()) {
                        BitmapFactory.decodeFile(absFile.absolutePath, bounds)
                        dims = bounds.outWidth to bounds.outHeight
                    } else {
                        context.contentResolver.openInputStream(file.uri)?.use {
                            BitmapFactory.decodeStream(it, null, bounds)
                        }
                        dims = bounds.outWidth to bounds.outHeight
                    }
                    val thumb: Bitmap? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        context.contentResolver.loadThumbnail(file.uri, Size(160, 160), null)
                    } else {
                        val opts = BitmapFactory.Options().apply {
                            inSampleSize = maxOf(1, maxOf(dims.first, dims.second) / 160)
                        }
                        context.contentResolver.openInputStream(file.uri)?.use {
                            BitmapFactory.decodeStream(it, null, opts)
                        }
                    }
                    dims to thumb
                }.getOrNull()
            } ?: continue

            val (w, h) = sample.first
            val bmp = sample.second ?: continue
            val isLowRes = (w in 1..319) || (h in 1..319)
            val variance = try {
                val scaled = if (bmp.width > 128 || bmp.height > 128) {
                    Bitmap.createScaledBitmap(bmp, 128, 128, true)
                } else bmp
                try {
                    val sw = scaled.width
                    val sh = scaled.height
                    val pixels = IntArray(sw * sh)
                    scaled.getPixels(pixels, 0, sw, 0, 0, sw, sh)
                    computeLaplacianVariance(pixels, sw, sh)
                } finally {
                    if (scaled !== bmp) scaled.recycle()
                }
            } finally {
                bmp.recycle()
            }
            if (isLowRes || variance < blurVarianceThreshold) {
                val reason = if (isLowRes && variance < blurVarianceThreshold) {
                    "Low-res (${w}×${h}) & Blurry"
                } else if (isLowRes) {
                    "Low resolution (${w}×${h})"
                } else {
                    "Low sharpness (score ${variance.toInt()})"
                }
                results += BlurryPhotoItem(
                    file = file,
                    sharpnessScore = variance,
                    width = w,
                    height = h,
                    reason = reason,
                )
            }
        }
        results.sortedBy { it.sharpnessScore }
    }

    suspend fun findEmptyFolders(
        rootDir: File,
        showHidden: Boolean,
        maxVisited: Int = 2500,
    ): List<EmptyFolderItem> = withContext(Dispatchers.IO) {
        val rootPrefix = rootDir.absolutePath.trimEnd('/') + "/"
        val results = mutableListOf<EmptyFolderItem>()
        var visited = 0

        fun walk(dir: File, depth: Int) {
            if (depth > 8 || visited >= maxVisited) return
            val children = runCatching { dir.listFiles() }.getOrNull() ?: return
            visited++
            if (depth > 0 && children.isEmpty()) {
                val rel = dir.absolutePath.removePrefix(rootPrefix)
                results += EmptyFolderItem(path = dir.absolutePath, name = dir.name, relativePath = rel)
                return
            }
            for (child in children) {
                if (visited >= maxVisited) break
                if (!child.isDirectory) continue
                if (child.name in SKIP_EMPTY_DIRS) continue
                if (!showHidden && child.name.startsWith(".")) continue
                walk(child, depth + 1)
            }
        }

        walk(rootDir, 0)
        results.sortedBy { it.relativePath.lowercase(Locale.ROOT) }
    }

    /** Safely removes a directory ONLY if it is genuinely empty. */
    suspend fun deleteEmptyFolder(path: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val dir = File(path)
            check(dir.exists() && dir.isDirectory) { "Folder does not exist." }
            val contents = dir.listFiles() ?: throw IllegalStateException("Cannot inspect folder contents.")
            check(contents.isEmpty()) { "Folder is no longer empty; skipped for safety." }
            check(dir.delete()) { "Could not remove empty folder. Check All Files Access." }
        }
    }

    suspend fun runFullScan(
        context: Context,
        files: List<FileEntry>,
        hasAllFilesAccess: Boolean,
        largeThresholdMb: Int,
        screenshotAgeDays: Int,
        showHidden: Boolean,
        onStatus: (String) -> Unit,
    ): CleanScanResult {
        onStatus("Scanning large files, screenshots, sent media & APKs…")
        val quick = findQuickFindings(files, largeThresholdMb, screenshotAgeDays)

        onStatus("Checking duplicate files (SHA-256)…")
        val dups = findDuplicateGroups(files)

        onStatus("Comparing image thumbnails for similar photos…")
        val similarImages = findSimilarImageGroups(context, files, dups)

        onStatus("Analyzing blurry & low-resolution photos…")
        val blurry = findBlurryPhotos(context, files)

        val empties = if (hasAllFilesAccess) {
            onStatus("Searching for empty folders…")
            findEmptyFolders(MediaRepository.storageRoot, showHidden)
        } else {
            emptyList()
        }

        return CleanScanResult(
            duplicateGroups = dups,
            similarImageGroups = similarImages,
            largeFiles = quick.largeFiles,
            oldScreenshots = quick.oldScreenshots,
            sentMedia = quick.sentMedia,
            blurryPhotos = blurry,
            emptyFolders = empties,
            oldApks = quick.oldApks,
            scannedAtMs = System.currentTimeMillis(),
        )
    }

    private fun sha256OfFile(file: File): String? = runCatching {
        val digest = MessageDigest.getInstance("SHA-256")
        val buf = ByteArray(16 * 1024)
        FileInputStream(file).use { input ->
            var read = input.read(buf)
            while (read != -1) {
                digest.update(buf, 0, read)
                read = input.read(buf)
            }
        }
        digest.digest().joinToString("") { "%02x".format(it) }
    }.getOrNull()

    /** Reads at most three 4 KiB regions; full SHA-256 remains authoritative. */
    private fun quickFingerprintOfFile(file: File): String? = runCatching {
        val length = file.length()
        val sampleSize = 4 * 1024
        val lastStart = (length - sampleSize).coerceAtLeast(0L)
        val middleStart = ((length - sampleSize).coerceAtLeast(0L) / 2L)
        val positions = linkedSetOf(0L, middleStart, lastStart)
        val digest = MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(sampleSize)
        RandomAccessFile(file, "r").use { input ->
            for (position in positions) {
                input.seek(position)
                var remaining = minOf(sampleSize.toLong(), (length - position).coerceAtLeast(0L)).toInt()
                while (remaining > 0) {
                    val read = input.read(buffer, 0, minOf(buffer.size, remaining))
                    if (read <= 0) break
                    digest.update(buffer, 0, read)
                    remaining -= read
                }
            }
        }
        digest.digest().joinToString("") { "%02x".format(it) }
    }.getOrNull()
}

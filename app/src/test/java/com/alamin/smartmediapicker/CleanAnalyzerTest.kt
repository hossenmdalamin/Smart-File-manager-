package com.alamin.smartmediapicker

import android.net.TestUri
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class CleanAnalyzerTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private fun entry(
        name: String,
        relativePath: String = "Download",
        absolutePath: String = "/storage/emulated/0/$relativePath/$name",
        sizeBytes: Long = 2048L,
        dateModifiedSec: Long = 1_700_000_000L,
        category: FileCategory = FileCategory.IMAGES,
        mimeType: String = "image/jpeg",
    ): FileEntry = FileEntry(
        id = absolutePath.hashCode().toLong(),
        uri = TestUri.dummy(),
        name = name,
        extension = name.substringAfterLast('.', "").lowercase(),
        folderId = relativePath,
        folderName = relativePath.substringAfterLast('/'),
        relativePath = relativePath,
        absolutePath = absolutePath,
        mimeType = mimeType,
        category = category,
        durationMs = 0L,
        dateModifiedSec = dateModifiedSec,
        sizeBytes = sizeBytes,
        formattedDate = "2026-12-26",
        formattedSize = "$sizeBytes B",
        formattedDuration = "",
        searchIndex = name.lowercase(),
    )

    @Test
    fun laplacianVariance_flatImageNearZero_checkerboardMuchHigher() {
        val w = 16
        val h = 16
        val flat = IntArray(w * h) { 0xFF808080.toInt() }
        val checker = IntArray(w * h) { idx ->
            val x = idx % w
            val y = idx / w
            if ((x + y) % 2 == 0) 0xFF000000.toInt() else 0xFFFFFFFF.toInt()
        }

        val flatScore = CleanAnalyzer.computeLaplacianVariance(flat, w, h)
        val sharpScore = CleanAnalyzer.computeLaplacianVariance(checker, w, h)

        assertTrue("Flat image should have ~0 variance, got $flatScore", flatScore < 1.0)
        assertTrue("Checkerboard should have high sharpness, got $sharpScore", sharpScore > 1000.0)
    }

    @Test
    fun findDuplicateGroups_detectsMatchingBytes_andIgnoresSameSizeDifferentContent() = runBlocking {
        val contentSame = ByteArray(2048) { (it % 29).toByte() }
        val contentDiff = ByteArray(2048) { ((it * 7) % 29).toByte() }

        val orig = tempFolder.newFile("orig.bin").apply { writeBytes(contentSame) }
        val copy = tempFolder.newFile("copy.bin").apply { writeBytes(contentSame) }
        val diff = tempFolder.newFile("diff.bin").apply { writeBytes(contentDiff) }

        val files = listOf(
            entry("copy.bin", absolutePath = copy.absolutePath, sizeBytes = copy.length(), dateModifiedSec = 2000L, category = FileCategory.OTHER, mimeType = "application/octet-stream"),
            entry("orig.bin", absolutePath = orig.absolutePath, sizeBytes = orig.length(), dateModifiedSec = 1000L, category = FileCategory.OTHER, mimeType = "application/octet-stream"),
            entry("diff.bin", absolutePath = diff.absolutePath, sizeBytes = diff.length(), dateModifiedSec = 1500L, category = FileCategory.OTHER, mimeType = "application/octet-stream"),
        )

        val groups = CleanAnalyzer.findDuplicateGroups(files)
        assertEquals(1, groups.size)
        val grp = groups.first()
        assertEquals(2, grp.files.size)
        assertEquals("orig.bin", grp.files.first().name)
        assertEquals("copy.bin", grp.files.last().name)
        assertEquals(2048L, grp.wastedBytes)
    }

    @Test
    fun findDuplicateGroups_fullHashRejectsFilesWithMatchingSamples() = runBlocking {
        val originalBytes = ByteArray(100_000) { (it % 251).toByte() }
        val changedBytes = originalBytes.copyOf().apply { this[20_000] = (this[20_000] + 1).toByte() }
        val original = tempFolder.newFile("sample-original.bin").apply { writeBytes(originalBytes) }
        val changed = tempFolder.newFile("sample-changed.bin").apply { writeBytes(changedBytes) }
        val files = listOf(
            entry("sample-original.bin", absolutePath = original.absolutePath, sizeBytes = original.length(), category = FileCategory.OTHER),
            entry("sample-changed.bin", absolutePath = changed.absolutePath, sizeBytes = changed.length(), category = FileCategory.OTHER),
        )

        assertTrue(CleanAnalyzer.findDuplicateGroups(files).isEmpty())
    }

    @Test
    fun findLargeFiles_filtersAndSortsDescending() {
        val files = listOf(
            entry("small.mp4", sizeBytes = 5L * 1024 * 1024, category = FileCategory.VIDEOS, mimeType = "video/mp4"),
            entry("mid.mp4", sizeBytes = 25L * 1024 * 1024, category = FileCategory.VIDEOS, mimeType = "video/mp4"),
            entry("big.mp4", sizeBytes = 120L * 1024 * 1024, category = FileCategory.VIDEOS, mimeType = "video/mp4"),
        )
        val large = CleanAnalyzer.findLargeFiles(files, minMb = 20)
        assertEquals(listOf("big.mp4", "mid.mp4"), large.map { it.name })
    }

    @Test
    fun findQuickFindings_handlesLargeLibrary_andKeepsSuggestionOrdering() = runBlocking {
        val now = 1_766_000_000L
        val files = (0 until 12_000).map { index ->
            entry(
                name = if (index % 2 == 0) "Screenshot_$index.jpg" else "photo_$index.jpg",
                absolutePath = "/storage/emulated/0/Pictures/perf/photo_$index.jpg",
                sizeBytes = if (index % 4 == 0) 25L * 1024 * 1024 else 5L * 1024 * 1024,
                dateModifiedSec = now - 45L * 86_400L + index,
            )
        }

        val findings = CleanAnalyzer.findQuickFindings(
            files = files,
            largeThresholdMb = 20,
            screenshotAgeDays = 30,
            nowSec = now,
        )

        assertEquals(3_000, findings.largeFiles.size)
        assertEquals(6_000, findings.oldScreenshots.size)
        assertTrue(findings.largeFiles.zipWithNext().all { (a, b) -> a.sizeBytes >= b.sizeBytes })
        assertTrue(findings.oldScreenshots.zipWithNext().all { (a, b) -> a.dateModifiedSec <= b.dateModifiedSec })
    }

    @Test
    fun findOldScreenshots_onlyOldImagesInScreenshotsOrNamedScreenshot() {
        val now = 1_766_000_000L
        val oldTs = now - 45L * 86_400L
        val recentTs = now - 5L * 86_400L

        val files = listOf(
            entry("shot_old.png", relativePath = "DCIM/Screenshots", dateModifiedSec = oldTs),
            entry("Screenshot_2025.jpg", relativePath = "Pictures", dateModifiedSec = oldTs),
            entry("shot_new.png", relativePath = "DCIM/Screenshots", dateModifiedSec = recentTs),
            entry("camera_old.jpg", relativePath = "DCIM/Camera", dateModifiedSec = oldTs),
            entry("Screenshot_rec.mp4", relativePath = "DCIM/Screenshots", dateModifiedSec = oldTs, category = FileCategory.VIDEOS, mimeType = "video/mp4"),
        )
        val result = CleanAnalyzer.findOldScreenshots(files, minAgeDays = 30, nowSec = now)
        assertEquals(setOf("shot_old.png", "Screenshot_2025.jpg"), result.map { it.name }.toSet())
    }

    @Test
    fun findSentMedia_andOldApks() {
        val files = listOf(
            entry("wa_sent.jpg", relativePath = "Android/media/com.whatsapp/WhatsApp/Media/WhatsApp Images/Sent", sizeBytes = 4096L),
            entry("wa_in.jpg", relativePath = "Android/media/com.whatsapp/WhatsApp/Media/WhatsApp Images", sizeBytes = 8192L),
            entry("app.apk", relativePath = "Download", sizeBytes = 10_000L, category = FileCategory.APKS, mimeType = "application/vnd.android.package-archive"),
        )
        assertEquals(listOf("wa_sent.jpg"), CleanAnalyzer.findSentMedia(files).map { it.name })
        assertEquals(listOf("app.apk"), CleanAnalyzer.findOldApks(files).map { it.name })
    }

    @Test
    fun findEmptyFolders_andDeleteEmptyFolderRefusesNonEmpty() = runBlocking {
        val root = tempFolder.newFolder("storage")
        val emptyDir = File(root, "EmptyDir").apply { mkdirs() }
        val nonEmptyDir = File(root, "NonEmpty").apply { mkdirs() }
        File(nonEmptyDir, "keep.txt").writeText("data")
        val hiddenEmpty = File(root, ".hiddenEmpty").apply { mkdirs() }

        val visibleOnly = CleanAnalyzer.findEmptyFolders(root, showHidden = false)
        assertEquals(listOf("EmptyDir"), visibleOnly.map { it.relativePath })

        val withHidden = CleanAnalyzer.findEmptyFolders(root, showHidden = true)
        assertTrue(withHidden.any { it.name == ".hiddenEmpty" })

        val nonEmptyResult = CleanAnalyzer.deleteEmptyFolder(nonEmptyDir.absolutePath)
        assertTrue(nonEmptyResult.isFailure)
        assertTrue(nonEmptyDir.exists())

        val emptyResult = CleanAnalyzer.deleteEmptyFolder(emptyDir.absolutePath)
        assertTrue(emptyResult.isSuccess)
        assertFalse(emptyDir.exists())
        assertTrue(hiddenEmpty.exists())
    }

    @Test
    fun groupRecentTimeline_placesItemsInExpectedBuckets() {
        val cal = java.util.Calendar.getInstance().apply {
            set(2026, java.util.Calendar.DECEMBER, 26, 15, 0, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }
        val now = cal.timeInMillis / 1000L
        val files = listOf(
            entry("today.jpg", dateModifiedSec = now - 600L),
            entry("yesterday.jpg", dateModifiedSec = now - 86_400L),
            entry("week.jpg", dateModifiedSec = now - 4L * 86_400L),
            entry("month.jpg", dateModifiedSec = now - 15L * 86_400L),
            entry("old.jpg", dateModifiedSec = now - 90L * 86_400L),
        )
        val sections = CleanAnalyzer.groupRecentTimeline(files, nowSec = now)
        assertEquals(
            listOf("Today", "Yesterday", "This Week", "Last 30 Days", "Older"),
            sections.map { it.label },
        )
        assertEquals("today.jpg", sections[0].items.first().name)
        assertEquals("old.jpg", sections[4].items.first().name)
    }

    @Test
    fun prunePaths_dropsTrashedItemsAndSingleRemainingDuplicate() {
        val a = entry("a.jpg", absolutePath = "/tmp/a.jpg", sizeBytes = 100L)
        val b = entry("b.jpg", absolutePath = "/tmp/b.jpg", sizeBytes = 100L)
        val c = entry("c.apk", absolutePath = "/tmp/c.apk", sizeBytes = 500L, category = FileCategory.APKS)
        val res = CleanScanResult(
            duplicateGroups = listOf(DuplicateGroup("hash1", 100L, listOf(a, b))),
            oldApks = listOf(c),
        )
        val pruned = res.prunePaths(setOf("/tmp/b.jpg", "/tmp/c.apk"))
        assertTrue(pruned.duplicateGroups.isEmpty())
        assertTrue(pruned.oldApks.isEmpty())
    }

    @Test
    fun fileTypeHelpers_textAndPdfDetection() {
        assertTrue(CleanAnalyzer.isTextViewable("kt", "application/octet-stream"))
        assertTrue(CleanAnalyzer.isTextViewable("unknown", "text/plain"))
        assertFalse(CleanAnalyzer.isTextViewable("jpg", "image/jpeg"))
        assertTrue(CleanAnalyzer.isPdfFile("pdf", "application/octet-stream"))
        assertTrue(CleanAnalyzer.isPdfFile("doc", "application/pdf"))
        assertFalse(CleanAnalyzer.isPdfFile("txt", "text/plain"))
    }
}

package com.alamin.smartmediapicker

import android.net.TestUri
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

class MediaRepositoryTest {

    private fun entry(name: String, relativePath: String): FileEntry = FileEntry(
        id = name.hashCode().toLong(),
        uri = TestUri.dummy(),
        name = name,
        extension = name.substringAfterLast('.', ""),
        folderId = relativePath,
        folderName = relativePath.substringAfterLast('/'),
        relativePath = relativePath,
        absolutePath = "/storage/emulated/0/$relativePath/$name",
        mimeType = "image/jpeg",
        category = FileCategory.IMAGES,
        durationMs = 0L,
        dateModifiedSec = 1_700_000_000L,
        sizeBytes = 1024L,
        formattedDate = "",
        formattedSize = "",
        formattedDuration = "",
        searchIndex = name.lowercase(),
    )

    @Test
    fun sortAndFilterFiles_hidesDotSegmentsWithoutSplittingEveryPath() = runBlocking {
        val files = listOf(
            entry("visible.jpg", "Pictures/Trips"),
            entry("secret.jpg", "Pictures/.private"),
            entry(".hidden.jpg", "Pictures/Trips"),
        )

        val visible = MediaRepository.sortAndFilterFiles(
            files = files,
            query = "",
            categoryFilter = FileCategory.ALL,
            folderRelativePath = null,
            minSizeBytes = 0L,
            sortOrder = FileSortOrder.NAME_ASC,
            showHidden = false,
        )
        val all = MediaRepository.sortAndFilterFiles(
            files = files,
            query = "",
            categoryFilter = FileCategory.ALL,
            folderRelativePath = null,
            minSizeBytes = 0L,
            sortOrder = FileSortOrder.NAME_ASC,
            showHidden = true,
        )

        assertEquals(listOf("visible.jpg"), visible.map { it.name })
        assertEquals(3, all.size)
    }
}

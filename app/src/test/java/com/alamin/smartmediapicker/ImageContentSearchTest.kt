package com.alamin.smartmediapicker

import android.net.TestUri
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ImageContentSearchTest {

    private fun entry(name: String, absolutePath: String): FileEntry = FileEntry(
        id = absolutePath.hashCode().toLong(),
        uri = TestUri.dummy(),
        name = name,
        extension = "jpg",
        folderId = "Download",
        folderName = "Download",
        relativePath = "Download",
        absolutePath = absolutePath,
        mimeType = "image/jpeg",
        category = FileCategory.IMAGES,
        durationMs = 0L,
        dateModifiedSec = 0L,
        sizeBytes = 0L,
        formattedDate = "",
        formattedSize = "",
        formattedDuration = "",
        searchIndex = name.lowercase(),
    )

    @Test
    fun searchTokens_splits_on_spaces_and_lowercases() {
        assertEquals(listOf("dhaka", "ঢাকা"), searchTokens("Dhaka ঢাকা"))
    }

    @Test
    fun searchTokens_ignores_blank_tokens() {
        assertEquals(emptyList<String>(), searchTokens("   "))
        assertEquals(listOf("a", "b"), searchTokens("a  b "))
    }

    @Test
    fun ocrSampleSize_boundsLargeImageDecode_andKeepsSmallImagesFullSize() {
        assertEquals(1, ocrSampleSize(2400, 1800))
        assertEquals(2, ocrSampleSize(4000, 3000))
        assertEquals(8, ocrSampleSize(12000, 9000))
        assertEquals(1, ocrSampleSize(0, 9000))
    }

    @Test
    fun findImagesByTokens_matches_image_whose_ocr_text_contains_any_token() {
        val a = entry("a.jpg", "/a.jpg")
        val b = entry("b.jpg", "/b.jpg")
        val images = listOf(a, b)
        val ocrTexts = mapOf("/a.jpg" to "Dhaka is big", "/b.jpg" to "nothing here")
        val tokens = searchTokens("dhaka xyz")
        val result = findImagesByTokens(images, tokens, ocrTexts)
        assertEquals(listOf(a), result)
    }

    @Test
    fun findImagesByTokens_returns_empty_when_no_token_matches() {
        val a = entry("a.jpg", "/a.jpg")
        val b = entry("b.jpg", "/b.jpg")
        val images = listOf(a, b)
        val ocrTexts = mapOf("/a.jpg" to "Dhaka is big", "/b.jpg" to "nothing here")
        val tokens = searchTokens("xyz")
        val result = findImagesByTokens(images, tokens, ocrTexts)
        assertTrue(result.isEmpty())
    }

    @Test
    fun findImagesByTokens_ignores_images_without_ocr_text() {
        val a = entry("a.jpg", "/a.jpg")
        val b = entry("b.jpg", "/b.jpg")
        val images = listOf(a, b)
        val ocrTexts = mapOf("/a.jpg" to "Dhaka is big")
        val tokens = searchTokens("dhaka")
        val result = findImagesByTokens(images, tokens, ocrTexts)
        assertEquals(listOf(a), result)
    }
}

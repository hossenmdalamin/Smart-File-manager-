package com.alamin.smartmediapicker

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.googlecode.tesseract.android.TessBaseAPI
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

// ---------------------------------------------------------------------------
// Pure matching helpers (unit-testable without Android OCR).
// ---------------------------------------------------------------------------

/**
 * Splits a search query into lowercase tokens.
 * Example: "Dhaka ঢাকা" -> ["dhaka", "ঢাকা"]
 */
fun searchTokens(query: String): List<String> =
    query.trim().lowercase().split(' ').filter { it.isNotEmpty() }

/**
 * Returns the images (from [images]) whose OCR text contains at least one of the [tokens].
 * An image matches when any token is found in its OCR text (case-insensitive for Latin scripts).
 */
fun findImagesByTokens(
    images: List<FileEntry>,
    tokens: List<String>,
    ocrTexts: Map<String, String>,
): List<FileEntry> {
    if (tokens.isEmpty()) return emptyList()
    return images.filter { file ->
        val text = ocrTexts[file.absolutePath] ?: return@filter false
        tokens.any { token -> text.contains(token, ignoreCase = true) }
    }
}

// ---------------------------------------------------------------------------
// OCR engine abstraction.
// ---------------------------------------------------------------------------

interface OcrEngine {
    /** Runs OCR on the given bitmap and returns the recognized text lines. */
    fun recognize(bitmap: Bitmap): List<String>
}

/**
 * Real OCR engine backed by Tesseract (supports English "eng" and Bangla "ben").
 * Trained data files are copied from app assets (files under the tessdata asset folder).
 * into the app's private storage on first use.
 */
class TesseractOcrEngine(private val context: Context) : OcrEngine {

    private val tessDataPath: String
    private var tess: TessBaseAPI? = null

    init {
        val filesDir = context.filesDir
        val tessDir = File(filesDir, "tessdata")
        if (!tessDir.isDirectory) {
            tessDir.mkdirs()
            copyTessDataFromAssets(context, tessDir)
        }
        tessDataPath = filesDir.absolutePath
    }

    override fun recognize(bitmap: Bitmap): List<String> {
        val tessApi = getTess()
        tessApi.setImage(bitmap)
        val text = tessApi.getUTF8Text()
        return text.lines().filter { it.isNotBlank() }
    }

    private fun getTess(): TessBaseAPI {
        if (tess == null) {
            val api = TessBaseAPI()
            if (!api.init(tessDataPath, "eng+ben")) {
                throw IllegalStateException("Tesseract initialization failed")
            }
            tess = api
        }
        return tess!!
    }

    private fun copyTessDataFromAssets(context: Context, tessDir: File) {
        val assets = context.assets
        val names = assets.list("tessdata") ?: return
        for (name in names) {
            if (!name.endsWith(".traineddata")) continue
            val target = File(tessDir, name)
            if (target.exists()) continue
            val assetName = "tessdata/$name"
            assets.open(assetName).use { input ->
                target.outputStream().use { output -> input.copyTo(output) }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Search facade: holds the OCR index for the current image set.
// ---------------------------------------------------------------------------

class ImageContentSearch {

    private var index: ImageContentIndex? = null

    fun reset() {
        index = null
    }

    fun isIndexed(): Boolean = index != null

    /**
     * Builds the OCR index for the given images (if not already built).
     * Must be called from a coroutine.
     */
    suspend fun ensureIndexed(images: List<FileEntry>, context: Context) {
        if (index != null) return
        val idx = ImageContentIndex(images)
        idx.index(context)
        index = idx
    }

    /** Returns the images whose OCR text contains at least one of [tokens]. */
    fun findByTokens(tokens: List<String>): List<FileEntry> {
        val idx = index ?: return emptyList()
        return idx.findByTokens(tokens)
    }
}

// ---------------------------------------------------------------------------
// Image content index.
// ---------------------------------------------------------------------------

/**
 * Indexes the OCR text of the given images and can answer:
 * "which images contain any of the given search tokens in their OCR text?"
 */
class ImageContentIndex(private val images: List<FileEntry>) {

    private val ocrTexts = mutableMapOf<String, String>()

    /**
     * Runs OCR on every image (off the main thread) and stores the resulting text.
     * Images that cannot be decoded or produce no text are skipped.
     */
    suspend fun index(context: Context) {
        val engine = TesseractOcrEngine(context)
        for (file in images) {
            val bitmap = BitmapFactory.decodeFile(file.absolutePath) ?: continue
            val lines = withContext(Dispatchers.IO) { engine.recognize(bitmap) }
            if (lines.isNotEmpty()) {
                ocrTexts[file.absolutePath] = lines.joinToString(" ")
            }
        }
    }

    /** Returns the images whose OCR text contains at least one of [tokens]. */
    fun findByTokens(tokens: List<String>): List<FileEntry> =
        findImagesByTokens(images, tokens, ocrTexts)
}

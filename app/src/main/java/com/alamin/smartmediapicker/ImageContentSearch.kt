package com.alamin.smartmediapicker

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.googlecode.tesseract.android.TessBaseAPI
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.coroutines.coroutineContext

// ---------------------------------------------------------------------------
// Pure matching helpers (unit-testable without Android OCR).
// ---------------------------------------------------------------------------

/**
 * Splits a search query into lowercase tokens.
 * Example: "Dhaka ঢাকা" -> ["dhaka", "ঢাকা"]
 */
fun searchTokens(query: String): List<String> =
    query.trim().lowercase().split(' ').filter { it.isNotEmpty() }

/** Keeps OCR image memory bounded while retaining enough pixels for small printed text. */
internal fun ocrSampleSize(width: Int, height: Int, maxLongSide: Int = 2400): Int {
    if (width <= 0 || height <= 0 || maxLongSide <= 0) return 1
    val longest = maxOf(width, height)
    var sample = 1
    while (longest / sample > maxLongSide && sample <= (1 shl 29)) sample *= 2
    return sample
}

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

    /** Releases native resources owned by this engine, if any. */
    fun close() = Unit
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
        }
        copyTessDataFromAssets(context, tessDir)
        tessDataPath = filesDir.absolutePath
    }

    override fun recognize(bitmap: Bitmap): List<String> {
        val tessApi = getTess()
        tessApi.setImage(bitmap)
        val text = tessApi.getUTF8Text()
        return text.lines().filter { it.isNotBlank() }
    }

    override fun close() {
        runCatching { tess?.recycle() }
        tess = null
    }

    private fun getTess(): TessBaseAPI {
        if (tess == null) {
            val api = TessBaseAPI()
            if (!api.init(tessDataPath, "eng+ben")) {
                runCatching { api.recycle() }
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

    @Volatile
    private var index: ImageContentIndex? = null

    fun reset() {
        index = null
    }

    fun isIndexed(): Boolean = index?.isComplete == true

    /**
     * Builds the OCR index for the given images (if not already built).
     * Must be called from a coroutine.
     */
    suspend fun ensureIndexed(files: List<FileEntry>, context: Context) {
        val idx = index ?: synchronized(this) {
            index ?: ImageContentIndex(files).also { index = it }
        }
        if (!idx.isComplete) idx.index(context)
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
class ImageContentIndex(private val files: List<FileEntry>) {

    private val ocrTexts = mutableMapOf<String, String>()
    private val indexedPaths = HashSet<String>()
    private val indexMutex = Mutex()
    private var imageFiles: List<FileEntry> = emptyList()
    private var didPrepareImages = false

    @Volatile
    var isComplete: Boolean = false
        private set

    /**
     * Runs OCR on every image (off the main thread) and stores the resulting text.
     * Images that cannot be decoded or produce no text are skipped.
     */
    suspend fun index(context: Context) = withContext(Dispatchers.IO) {
        indexMutex.withLock {
            if (isComplete) return@withLock
            if (!didPrepareImages) {
                imageFiles = files.filter { it.isImage }
                didPrepareImages = true
            }
            if (imageFiles.isEmpty()) {
                isComplete = true
                return@withLock
            }
            val engine = TesseractOcrEngine(context)
            try {
                for (file in imageFiles) {
                    coroutineContext.ensureActive()
                    val path = file.absolutePath
                    if (path in indexedPaths) continue
                    val bitmap = decodeForOcr(context, file)
                    if (bitmap == null) {
                        coroutineContext.ensureActive()
                        indexedPaths += path
                        continue
                    }
                    try {
                        coroutineContext.ensureActive()
                        val lines = engine.recognize(bitmap)
                        coroutineContext.ensureActive()
                        if (lines.isNotEmpty()) {
                            ocrTexts[path] = lines.joinToString(" ")
                        }
                        indexedPaths += path
                    } finally {
                        bitmap.recycle()
                    }
                }
                isComplete = true
            } finally {
                engine.close()
            }
        }
    }

    private fun decodeForOcr(context: Context, file: FileEntry): Bitmap? {
        fun decode(options: BitmapFactory.Options): Bitmap? {
            val fromUri = runCatching {
                context.contentResolver.openInputStream(file.uri)?.use { input ->
                    BitmapFactory.decodeStream(input, null, options)
                }
            }.getOrNull()
            if (fromUri != null) return fromUri
            val pathFile = File(file.absolutePath)
            if (!pathFile.isFile || !pathFile.canRead()) return null
            return runCatching { BitmapFactory.decodeFile(pathFile.absolutePath, options) }.getOrNull()
        }

        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        decode(bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        val options = BitmapFactory.Options().apply {
            inSampleSize = ocrSampleSize(bounds.outWidth, bounds.outHeight)
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        return decode(options)
    }

    /** Returns the images whose OCR text contains at least one of [tokens]. */
    fun findByTokens(tokens: List<String>): List<FileEntry> =
        findImagesByTokens(imageFiles, tokens, ocrTexts)
}

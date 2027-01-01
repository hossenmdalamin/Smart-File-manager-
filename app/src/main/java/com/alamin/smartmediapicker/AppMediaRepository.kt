package com.alamin.smartmediapicker

import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.os.storage.StorageManager
import android.provider.DocumentsContract
import android.util.LruCache
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlin.coroutines.coroutineContext
import java.io.File
import java.util.Calendar
import java.util.Locale

private data class KnownAppRule(
    val id: String,
    val displayName: String,
    val packageName: String?,
    val accentHex: Long,
    val folderKeywords: List<String>,
)

object AppMediaRepository {

    private val KNOWN_APPS = listOf(
        KnownAppRule("whatsapp", "WhatsApp", "com.whatsapp", 0xFF16A34AL, listOf("com.whatsapp/whatsapp", "whatsapp")),
        KnownAppRule("wa_business", "WA Business", "com.whatsapp.w4b", 0xFF15803DL, listOf("com.whatsapp.w4b", "whatsapp business")),
        KnownAppRule("telegram", "Telegram", "org.telegram.messenger", 0xFF0284C7L, listOf("org.telegram", "telegram")),
        KnownAppRule("facebook", "Facebook", "com.facebook.katana", 0xFF1D4ED8L, listOf("facebook", "fb_temp")),
        KnownAppRule("messenger", "Messenger", "com.facebook.orca", 0xFF6366F1L, listOf("messenger")),
        KnownAppRule("instagram", "Instagram", "com.instagram.android", 0xFFE11D48L, listOf("instagram")),
        KnownAppRule("tiktok", "TikTok", "com.zhiliaoapp.musically", 0xFF0F172AL, listOf("tiktok", "musically")),
        KnownAppRule("snapchat", "Snapchat", "com.snapchat.android", 0xFFCA8A04L, listOf("snapchat")),
        KnownAppRule("capcut", "CapCut", "com.lemon.lvoverseas", 0xFF334155L, listOf("capcut", "lvoverseas")),
        KnownAppRule("imo", "imo", "com.imo.android.imoim", 0xFF0EA5E9L, listOf("imo")),
        KnownAppRule("viber", "Viber", "com.viber.voip", 0xFF7C3AEDL, listOf("viber")),
        KnownAppRule("twitter", "X / Twitter", "com.twitter.android", 0xFF1E293BL, listOf("twitter")),
        KnownAppRule("pinterest", "Pinterest", "com.pinterest", 0xFFDC2626L, listOf("pinterest")),
        KnownAppRule("shareit", "SHAREit", "com.lenovo.anyshare.gps", 0xFF2563EBL, listOf("shareit")),
        KnownAppRule("bluetooth", "Bluetooth", null, 0xFF0284C7L, listOf("bluetooth")),
        KnownAppRule("screenshots", "Screenshots", null, 0xFFD97706L, listOf("screenshots", "screenshot")),
        KnownAppRule("screenrec", "Screen Recorder", null, 0xFFEA580CL, listOf("screenrecord", "screen recorder", "screenrecorder")),
        KnownAppRule("downloads", "Downloads", null, 0xFF059669L, listOf("download")),
    )

    private val APP_ROOT_CONTAINERS = setOf(
        "dcim", "pictures", "movies", "download", "downloads", "documents", "music", "recordings", "audiobooks"
    )

    /** Returns a best-effort app association based on the file's folder path. */
    fun inferRelatedApp(context: Context, relativePath: String): String? {
        val path = relativePath.replace('\\', '/').trim('/').lowercase(Locale.ROOT)
        if (path.startsWith("android/media/")) {
            val packageName = path.removePrefix("android/media/").substringBefore('/')
            if (packageName.isNotBlank()) {
                return KNOWN_APPS.firstOrNull { it.packageName == packageName }?.displayName
                    ?: resolveAppLabel(context.packageManager, packageName)
            }
        }
        return KNOWN_APPS.firstOrNull { rule ->
            rule.id != "downloads" && rule.folderKeywords.any { keyword ->
                path == keyword || path.startsWith("$keyword/") || path.contains("/$keyword/") || path.endsWith("/$keyword")
            }
        }?.displayName
    }

    fun looksLikeTemporaryPath(relativePath: String): Boolean {
        val temporaryNames = setOf("cache", "caches", "temp", "tmp", "thumbnails", "thumbs")
        return relativePath.replace('\\', '/').split('/').any { segment ->
            segment.lowercase(Locale.ROOT) in temporaryNames
        }
    }

    /** Scans dot folders and .nomedia trees on demand; ordinary media indexing stays fast. */
    suspend fun scanHiddenMedia(
        context: Context,
        maxDirectories: Int = 12_000,
        maxMediaFiles: Int = 12_000,
        maxDepth: Int = 18,
    ): List<FileEntry> = withContext(Dispatchers.IO) {
        val root = MediaRepository.storageRoot
        val rootPath = root.absolutePath.trimEnd('/')
        val rootPrefix = "$rootPath/"
        val scanContext = coroutineContext
        val result = LinkedHashMap<String, FileEntry>()
        val visited = HashSet<String>()
        val cal = Calendar.getInstance()
        var visitedDirectories = 0

        fun walk(directory: File, inheritedHidden: Boolean, depth: Int) {
            scanContext.ensureActive()
            if (depth > maxDepth || visitedDirectories >= maxDirectories || result.size >= maxMediaFiles) return
            if (!visited.add(directory.absolutePath)) return
            visitedDirectories++
            val children = runCatching { directory.listFiles() }.getOrNull() ?: return
            val hasNoMediaMarker = children.any { it.isFile && it.name.equals(".nomedia", ignoreCase = true) }
            val directoryHidden = inheritedHidden ||
                (directory != root && directory.name.startsWith('.')) || hasNoMediaMarker

            for (child in children) {
                scanContext.ensureActive()
                if (result.size >= maxMediaFiles || visitedDirectories >= maxDirectories) return
                if (child.name == ".SmartFileManagerTrash") continue
                val relative = child.absolutePath.removePrefix(rootPrefix).replace('\\', '/')
                if (relative == "Android/data" || relative.startsWith("Android/data/") ||
                    relative == "Android/obb" || relative.startsWith("Android/obb/")) continue

                if (child.isDirectory) {
                    walk(child, directoryHidden, depth + 1)
                } else if (child.isFile && (directoryHidden || child.name.startsWith('.')) && child.length() > 0L) {
                    val extension = child.name.substringAfterLast('.', "").lowercase(Locale.ROOT)
                    val category = MediaRepository.classifyFilePublic(extension, "", 0)
                    if (category != FileCategory.IMAGES && category != FileCategory.VIDEOS && category != FileCategory.AUDIO) continue
                    val relativePath = relative.substringBeforeLast('/', "")
                    val uri = runCatching {
                        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", child)
                    }.getOrElse { Uri.fromFile(child) }
                    result[child.absolutePath] = MediaRepository.buildFileEntryFromRaw(
                        id = -1L,
                        uri = uri,
                        name = child.name,
                        ext = extension,
                        folderName = relativePath.substringAfterLast('/').ifBlank { "Internal Storage" },
                        relativePath = relativePath,
                        absolutePath = child.absolutePath,
                        mimeType = MediaRepository.guessMimePublic(extension, category),
                        category = category,
                        durationMs = 0L,
                        dateModifiedSec = child.lastModified() / 1000L,
                        sizeBytes = child.length(),
                        cal = cal,
                    )
                }
            }
        }

        walk(root, inheritedHidden = false, depth = 0)
        result.values.sortedByDescending { it.dateModifiedSec }
    }

    fun makeHiddenMediaGroup(files: List<FileEntry>): AppMediaGroup? {
        if (files.isEmpty()) return null
        val ordered = files.sortedByDescending { it.dateModifiedSec }
        val paths = ordered.asSequence().map { it.relativePath }.filter(String::isNotBlank).distinct().sorted().toList()
        val totalBytes = ordered.sumOf { it.sizeBytes }
        return AppMediaGroup(
            id = "hidden_media",
            appName = "Hidden / .nomedia Media",
            packageName = null,
            totalCount = ordered.size,
            imageCount = ordered.count { it.category == FileCategory.IMAGES },
            videoCount = ordered.count { it.category == FileCategory.VIDEOS },
            audioCount = ordered.count { it.category == FileCategory.AUDIO },
            docCount = 0,
            sentCount = ordered.count { it.isSentOrForwarded },
            statusCount = ordered.count { it.isStatusMedia },
            totalSizeBytes = totalBytes,
            formattedSize = formatFileSize(totalBytes),
            paths = paths,
            files = ordered,
            accentHex = 0xFF7C3AEDL,
        )
    }

    private val appIconCacheSizeKb = minOf(
        (Runtime.getRuntime().maxMemory() / 1024L / 16L).toInt(),
        2 * 1024,
    ).coerceAtLeast(512)
    private val appIconCache = object : LruCache<String, Bitmap>(appIconCacheSizeKb) {
        override fun sizeOf(key: String, value: Bitmap): Int = maxOf(1, value.byteCount / 1024)
    }
    private val appIconMissCache = LruCache<String, Boolean>(256)
    private val appLabelCache = LruCache<String, String>(256)

    /** Builds App Media groups from both indexed MediaStore files and direct Android/media scanning. */
    suspend fun buildAppMediaGroups(
        context: Context,
        indexedFiles: List<FileEntry>,
        hasAllFilesAccess: Boolean,
        showStatuses: Boolean,
    ): List<AppMediaGroup> = withContext(Dispatchers.IO) {
        val byPath = HashMap<String, FileEntry>(indexedFiles.size.coerceAtLeast(128))
        for (f in indexedFiles) {
            byPath[f.absolutePath] = f
        }

        // Supplement with direct scan of Android/media/ (catches WhatsApp Sent, .Statuses, Voice Notes, Stickers!)
        if (hasAllFilesAccess) {
            val cal = Calendar.getInstance()
            val androidMediaDir = File(MediaRepository.storageRoot, "Android/media")
            if (androidMediaDir.exists() && androidMediaDir.isDirectory) {
                androidMediaDir.listFiles()?.forEach { pkgDir ->
                    if (pkgDir.isDirectory) {
                        scanDirBounded(
                            context = context,
                            dir = pkgDir,
                            includeHiddenStatuses = showStatuses,
                            maxFiles = 4000,
                            cal = cal,
                            outMap = byPath,
                        )
                    }
                }
            }
            // Also check legacy /WhatsApp/Media/.Statuses
            if (showStatuses) {
                listOf(
                    File(MediaRepository.storageRoot, "WhatsApp/Media/.Statuses"),
                    File(MediaRepository.storageRoot, "Android/media/com.whatsapp/WhatsApp/Media/.Statuses"),
                    File(MediaRepository.storageRoot, "Android/media/com.whatsapp.w4b/WhatsApp Business/Media/.Statuses"),
                ).forEach { statusDir ->
                    if (statusDir.exists() && statusDir.isDirectory) {
                        scanDirBounded(context, statusDir, includeHiddenStatuses = true, maxFiles = 500, cal = cal, outMap = byPath)
                    }
                }
            }
        }

        val pm = context.packageManager
        val groupsMap = linkedMapOf<String, MutableList<FileEntry>>()
        val groupMeta = mutableMapOf<String, Triple<String, String?, Long>>() // name, pkg, accent

        for (file in byPath.values) {
            if (!showStatuses && file.isStatusMedia) continue
            val rel = file.relativePath
            if (rel.isBlank()) continue
            val relLower = rel.lowercase(Locale.ROOT)

            // 1. Check Android/media/<package>/...
            if (relLower.startsWith("android/media/")) {
                val rest = rel.removePrefix("Android/media/").removePrefix("android/media/")
                val pkg = rest.substringBefore('/')
                if (pkg.isNotBlank()) {
                    val known = KNOWN_APPS.firstOrNull { it.packageName == pkg }
                    val groupId = known?.id ?: "pkg_$pkg"
                    val label = known?.displayName ?: resolveAppLabel(pm, pkg)
                    val accent = known?.accentHex ?: 0xFF2563EBL
                    groupsMap.getOrPut(groupId) { mutableListOf() }.add(file)
                    groupMeta.putIfAbsent(groupId, Triple(label, pkg, accent))
                    continue
                }
            }

            // 2. Match well-known app folders (WhatsApp, Telegram, Facebook, Messenger, Instagram, TikTok, etc.)
            var matchedKnown: KnownAppRule? = null
            for (rule in KNOWN_APPS) {
                if (rule.id == "downloads" && !relLower.startsWith("download")) continue
                val hit = rule.folderKeywords.any { kw ->
                    // Special guard so WA Business doesn't fall into regular WhatsApp
                    if (rule.id == "whatsapp" && (relLower.contains("w4b") || relLower.contains("whatsapp business"))) {
                        false
                    } else {
                        relLower == kw || relLower.startsWith("$kw/") || relLower.contains("/$kw/") || relLower.endsWith("/$kw")
                    }
                }
                if (hit) {
                    matchedKnown = rule
                    break
                }
            }
            if (matchedKnown != null) {
                groupsMap.getOrPut(matchedKnown.id) { mutableListOf() }.add(file)
                groupMeta.putIfAbsent(matchedKnown.id, Triple(matchedKnown.displayName, matchedKnown.packageName, matchedKnown.accentHex))
                continue
            }

            // 3. Auto-discover any other app subfolder inside DCIM/, Pictures/, Movies/, Download/, Documents/, Music/, Recordings/
            val segs = rel.split('/')
            if (segs.size >= 2 && segs[0].lowercase(Locale.ROOT) in APP_ROOT_CONTAINERS) {
                val appFolderName = segs[1]
                if (!appFolderName.startsWith(".") && appFolderName.lowercase(Locale.ROOT) !in setOf("camera", "thumbnails")) {
                    val key = "auto_${appFolderName.lowercase(Locale.ROOT)}"
                    groupsMap.getOrPut(key) { mutableListOf() }.add(file)
                    groupMeta.putIfAbsent(key, Triple(appFolderName, null, 0xFF475569L))
                }
            }
        }

        groupsMap.entries.mapNotNull { (id, files) ->
            if (files.isEmpty()) return@mapNotNull null
            val meta = groupMeta[id] ?: Triple(id, null, 0xFF2563EBL)
            val sortedFiles = files.sortedByDescending { it.dateModifiedSec }
            var img = 0; var vid = 0; var aud = 0; var doc = 0; var sent = 0; var stat = 0; var bytes = 0L
            val pathSet = LinkedHashSet<String>()
            for (f in sortedFiles) {
                when (f.category) {
                    FileCategory.IMAGES -> img++
                    FileCategory.VIDEOS -> vid++
                    FileCategory.AUDIO -> aud++
                    FileCategory.DOCUMENTS -> doc++
                    else -> {}
                }
                if (f.isSentOrForwarded) sent++
                if (f.isStatusMedia) stat++
                bytes += f.sizeBytes
                if (f.relativePath.isNotBlank()) pathSet += f.relativePath
            }
            AppMediaGroup(
                id = id,
                appName = meta.first,
                packageName = meta.second,
                totalCount = sortedFiles.size,
                imageCount = img,
                videoCount = vid,
                audioCount = aud,
                docCount = doc,
                sentCount = sent,
                statusCount = stat,
                totalSizeBytes = bytes,
                formattedSize = formatFileSize(bytes),
                paths = pathSet.toList().sorted(),
                files = sortedFiles,
                accentHex = meta.third,
            )
        }.sortedWith(
            compareByDescending<AppMediaGroup> { it.packageName != null }
                .thenByDescending { it.totalSizeBytes }
        )
    }

    fun filterAppFiles(files: List<FileEntry>, subFilter: AppMediaSubFilter): List<FileEntry> =
        when (subFilter) {
            AppMediaSubFilter.ALL -> files
            AppMediaSubFilter.IMAGES -> files.filter { it.isImage && !it.isStickerOrGif }
            AppMediaSubFilter.VIDEOS -> files.filter { it.isVideo }
            AppMediaSubFilter.AUDIO -> files.filter { it.category == FileCategory.AUDIO }
            AppMediaSubFilter.DOCUMENTS -> files.filter { it.category == FileCategory.DOCUMENTS || it.category == FileCategory.ARCHIVES || it.category == FileCategory.APKS }
            AppMediaSubFilter.SENT -> files.filter { it.isSentOrForwarded }
            AppMediaSubFilter.STATUSES -> files.filter { it.isStatusMedia }
            AppMediaSubFilter.STICKERS_GIFS -> files.filter { it.isStickerOrGif }
        }

    suspend fun loadAppIcon(context: Context, packageName: String?): Bitmap? {
        if (packageName.isNullOrBlank()) return null
        if (appIconMissCache.get(packageName) != null) return null
        appIconCache.get(packageName)?.let { return it }
        return withContext(Dispatchers.IO) {
            if (appIconMissCache.get(packageName) != null) return@withContext null
            appIconCache.get(packageName)?.let { return@withContext it }
            val bmp = runCatching {
                val drawable = context.packageManager.getApplicationIcon(packageName)
                drawableToBitmap(drawable, 96)
            }.getOrNull()
            if (bmp != null) {
                appIconMissCache.remove(packageName)
                appIconCache.put(packageName, bmp)
            } else {
                appIconMissCache.put(packageName, true)
            }
            bmp
        }
    }

    private fun resolveAppLabel(pm: PackageManager, pkg: String): String {
        appLabelCache.get(pkg)?.let { return it }
        val resolved = runCatching {
            val info = pm.getApplicationInfo(pkg, 0)
            pm.getApplicationLabel(info).toString()
        }.getOrElse {
            pkg.substringAfterLast('.').replaceFirstChar { it.uppercase() }
        }
        appLabelCache.put(pkg, resolved)
        return resolved
    }

    private fun drawableToBitmap(drawable: Drawable, sizePx: Int): Bitmap {
        if (drawable is BitmapDrawable && drawable.bitmap != null) {
            return Bitmap.createScaledBitmap(drawable.bitmap, sizePx, sizePx, true)
        }
        val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        drawable.setBounds(0, 0, canvas.width, canvas.height)
        drawable.draw(canvas)
        return bmp
    }

    private fun scanDirBounded(
        context: Context,
        dir: File,
        includeHiddenStatuses: Boolean,
        maxFiles: Int,
        cal: Calendar,
        outMap: MutableMap<String, FileEntry>,
    ) {
        val rootPrefix = "${MediaRepository.storageRootPath}/"
        var scanned = 0
        fun walk(current: File, depth: Int) {
            if (depth > 6 || scanned >= maxFiles) return
            val children = runCatching { current.listFiles() }.getOrNull() ?: return
            for (child in children) {
                if (scanned >= maxFiles) return
                val name = child.name
                if (name == ".nomedia") continue
                if (name.startsWith(".")) {
                    if (!(includeHiddenStatuses && name.equals(".Statuses", ignoreCase = true))) {
                        continue
                    }
                }
                if (child.isDirectory) {
                    walk(child, depth + 1)
                } else if (child.isFile && child.length() > 0L) {
                    scanned++
                    if (outMap.containsKey(child.absolutePath)) continue
                    val relPath = if (child.absolutePath.startsWith(rootPrefix)) {
                        child.absolutePath.removePrefix(rootPrefix).substringBeforeLast('/', "")
                    } else {
                        ""
                    }
                    val ext = name.substringAfterLast('.', "").lowercase(Locale.ROOT)
                    val category = MediaRepository.classifyFilePublic(ext, "", 0)
                    val uri = runCatching {
                        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", child)
                    }.getOrElse { Uri.fromFile(child) }
                    val entry = MediaRepository.buildFileEntryFromRaw(
                        id = -1L,
                        uri = uri,
                        name = name,
                        ext = ext,
                        folderName = relPath.substringAfterLast('/', "Other"),
                        relativePath = relPath,
                        absolutePath = child.absolutePath,
                        mimeType = MediaRepository.guessMimePublic(ext, category),
                        category = category,
                        durationMs = 0L,
                        dateModifiedSec = child.lastModified() / 1000L,
                        sizeBytes = child.length(),
                        cal = cal,
                    )
                    outMap[child.absolutePath] = entry
                }
            }
        }
        walk(dir, 0)
    }

    /** Detects Internal Storage plus any mounted SD card or USB OTG volume. */
    suspend fun detectStorageVolumes(context: Context): List<StorageVolumeInfo> = withContext(Dispatchers.IO) {
        val result = mutableListOf<StorageVolumeInfo>()
        val seenRoots = mutableSetOf<String>()

        fun addRoot(id: String, label: String, path: String, removable: Boolean) {
            val clean = path.trimEnd('/')
            if (!seenRoots.add(clean)) return
            val stat = runCatching { StatFs(clean) }.getOrNull() ?: return
            val total = stat.totalBytes
            val free = stat.availableBytes
            if (total <= 0L) return
            result += StorageVolumeInfo(
                id = id,
                label = label,
                rootPath = clean,
                totalBytes = total,
                usedBytes = (total - free).coerceAtLeast(0L),
                freeBytes = free,
                isRemovable = removable,
            )
        }

        addRoot("internal", "Internal Storage", MediaRepository.storageRootPath, removable = false)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            val sm = context.getSystemService(Context.STORAGE_SERVICE) as? StorageManager
            sm?.storageVolumes?.forEachIndexed { idx, vol ->
                if (!vol.isPrimary && vol.state == Environment.MEDIA_MOUNTED) {
                    val rootDir = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        vol.directory
                    } else {
                        null
                    }
                    if (rootDir != null) {
                        addRoot(
                            id = "ext_$idx",
                            label = vol.getDescription(context).ifBlank { if (vol.isRemovable) "SD Card / USB" else "External Storage" },
                            path = rootDir.absolutePath,
                            removable = vol.isRemovable,
                        )
                    }
                }
            }
        }

        // Fallback via getExternalFilesDirs for older Android
        context.getExternalFilesDirs(null).forEachIndexed { idx, dir ->
            if (idx > 0 && dir != null) {
                val root = dir.absolutePath.substringBefore("/Android/data", "")
                if (root.isNotBlank()) {
                    addRoot("sd_$idx", "SD Card / External", root, removable = true)
                }
            }
        }

        result
    }

    /** Lists children inside a SAF-granted directory URI without needing DocumentFile dependency. */
    suspend fun listSafChildren(
        context: Context,
        treeUri: Uri,
        parentDocId: String?,
    ): List<SafEntry> = withContext(Dispatchers.IO) {
        val results = mutableListOf<SafEntry>()
        val targetDocId = parentDocId ?: runCatching { DocumentsContract.getTreeDocumentId(treeUri) }.getOrNull()
            ?: return@withContext emptyList()
        val childrenUri = runCatching {
            DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, targetDocId)
        }.getOrNull() ?: return@withContext emptyList()

        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE,
            DocumentsContract.Document.COLUMN_SIZE,
            DocumentsContract.Document.COLUMN_LAST_MODIFIED,
        )

        runCatching {
            context.contentResolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
                val idIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                val nameIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                val mimeIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)
                val sizeIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_SIZE)
                val modIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_LAST_MODIFIED)

                while (cursor.moveToNext()) {
                    val docId = if (idIdx >= 0) cursor.getString(idIdx).orEmpty() else continue
                    val name = if (nameIdx >= 0) cursor.getString(nameIdx).orEmpty() else docId
                    val mime = if (mimeIdx >= 0) cursor.getString(mimeIdx).orEmpty() else "*/*"
                    val size = if (sizeIdx >= 0) cursor.getLong(sizeIdx) else 0L
                    val mod = if (modIdx >= 0) cursor.getLong(modIdx) else 0L
                    val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
                    results += SafEntry(
                        documentId = docId,
                        uri = docUri,
                        name = name,
                        mimeType = mime,
                        isDirectory = mime == DocumentsContract.Document.MIME_TYPE_DIR,
                        sizeBytes = size,
                        lastModifiedMs = mod,
                    )
                }
            }
        }
        results.sortedWith(compareBy<SafEntry> { !it.isDirectory }.thenBy { it.name.lowercase(Locale.ROOT) })
    }
}

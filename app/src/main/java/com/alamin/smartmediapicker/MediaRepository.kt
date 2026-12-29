package com.alamin.smartmediapicker

import android.content.ContentUris
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.provider.MediaStore
import android.util.LruCache
import android.util.Size
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Calendar
import java.util.Locale

data class RepositoryLoadResult(
    val files: List<FileEntry>,
    val folders: List<FolderEntry>,
    val storageStats: StorageStats,
)

data class DirectoryListing(
    val subFolders: List<FolderEntry>,
    val files: List<FileEntry>,
)

object MediaRepository {

    private val MONTH_NAMES = arrayOf(
        "Jan", "Feb", "Mar", "Apr", "May", "Jun",
        "Jul", "Aug", "Sep", "Oct", "Nov", "Dec",
    )
    private val MONTH_LOWER = Array(12) { MONTH_NAMES[it].lowercase(Locale.ENGLISH) }

    private val IMAGE_EXT = setOf("jpg", "jpeg", "png", "webp", "gif", "bmp", "heic", "heif", "avif")
    private val VIDEO_EXT = setOf("mp4", "mkv", "webm", "mov", "avi", "3gp", "m4v", "ts")
    private val AUDIO_EXT = setOf("mp3", "wav", "m4a", "aac", "ogg", "opus", "flac", "amr")
    private val DOC_EXT = setOf("pdf", "doc", "docx", "xls", "xlsx", "ppt", "pptx", "txt", "csv", "json", "md", "rtf", "xml", "html")
    private val ARCHIVE_EXT = setOf("zip", "rar", "7z", "tar", "gz", "bz2", "xz")

    val storageRoot: File
        get() = Environment.getExternalStorageDirectory()

    val storageRootPath: String
        get() = storageRoot.absolutePath.trimEnd('/')

    private fun hasHiddenPathSegment(relativePath: String): Boolean {
        var segmentStart = 0
        for (index in 0..relativePath.length) {
            if (index == relativePath.length || relativePath[index] == '/') {
                if (index > segmentStart && relativePath[segmentStart] == '.') return true
                segmentStart = index + 1
            }
        }
        return false
    }

    suspend fun loadAll(
        context: Context,
        allowedCategories: Set<FileCategory>,
        hasAllFilesAccess: Boolean,
    ): RepositoryLoadResult = withContext(Dispatchers.IO) {
        val cal = Calendar.getInstance()
        val rootPrefix = "$storageRootPath/"
        val allIndexed = ArrayList<FileEntry>(1024)
        val seenPaths = HashSet<String>(1024)

        val onlyMediaRequested = allowedCategories.isNotEmpty() &&
            allowedCategories.all { it == FileCategory.IMAGES || it == FileCategory.VIDEOS }

        if (onlyMediaRequested) {
            if (FileCategory.IMAGES in allowedCategories) {
                queryMediaTable(context, isVideo = false, rootPrefix = rootPrefix, cal = cal, out = allIndexed, seenPaths = seenPaths)
            }
            if (FileCategory.VIDEOS in allowedCategories) {
                queryMediaTable(context, isVideo = true, rootPrefix = rootPrefix, cal = cal, out = allIndexed, seenPaths = seenPaths)
            }
        } else {
            // Query MediaStore.Files for fast indexed discovery of all file types
            queryFilesTable(
                context = context,
                rootPrefix = rootPrefix,
                cal = cal,
                allowedCategories = allowedCategories,
                out = allIndexed,
                seenPaths = seenPaths,
            )
        }

        // Fast sort newest-first once on IO
        allIndexed.sortByDescending { it.dateModifiedSec }

        // Group into All Folders (flat view)
        val folderGroups = linkedMapOf<String, MutableList<FileEntry>>()
        for (entry in allIndexed) {
            val key = entry.relativePath.ifBlank { "Root" }
            folderGroups.getOrPut(key) { mutableListOf() }.add(entry)
        }

        val folders = folderGroups.entries.map { (relKey, list) ->
            val first = list.first()
            var photos = 0
            var videos = 0
            var totalBytes = 0L
            var coverUri: Uri? = null
            var coverVideo = false
            var latestTs = 0L
            for (f in list) {
                if (f.isImage) photos++ else if (f.isVideo) videos++
                totalBytes += f.sizeBytes
                if (f.dateModifiedSec > latestTs) latestTs = f.dateModifiedSec
                if (coverUri == null && f.isMedia) {
                    coverUri = f.uri
                    coverVideo = f.isVideo
                }
            }
            val relPath = if (relKey == "Root") "" else relKey
            val absPath = if (relPath.isEmpty()) storageRootPath else "$storageRootPath/$relPath"
            val name = if (relPath.isEmpty()) "Internal Storage" else relPath.substringAfterLast('/')
            FolderEntry(
                id = relPath.ifEmpty { "__root__" },
                name = name,
                relativePath = relPath,
                absolutePath = absPath,
                itemCount = list.size,
                subFolderCount = 0,
                photoCount = photos,
                videoCount = videos,
                totalSizeBytes = totalBytes,
                formattedSize = formatFileSize(totalBytes),
                coverUri = coverUri,
                coverIsVideo = coverVideo,
                latestDateSec = latestTs,
                formattedDate = first.formattedDate,
            )
        }

        // Compute storage breakdown
        var imgBytes = 0L; var imgCnt = 0
        var vidBytes = 0L; var vidCnt = 0
        var audBytes = 0L; var audCnt = 0
        var docBytes = 0L; var docCnt = 0
        var arcBytes = 0L; var arcCnt = 0
        var apkBytes = 0L; var apkCnt = 0

        for (f in allIndexed) {
            when (f.category) {
                FileCategory.IMAGES -> { imgBytes += f.sizeBytes; imgCnt++ }
                FileCategory.VIDEOS -> { vidBytes += f.sizeBytes; vidCnt++ }
                FileCategory.AUDIO -> { audBytes += f.sizeBytes; audCnt++ }
                FileCategory.DOCUMENTS -> { docBytes += f.sizeBytes; docCnt++ }
                FileCategory.ARCHIVES -> { arcBytes += f.sizeBytes; arcCnt++ }
                FileCategory.APKS -> { apkBytes += f.sizeBytes; apkCnt++ }
                FileCategory.ALL, FileCategory.OTHER -> {}
            }
        }

        val statFs = runCatching { StatFs(storageRootPath) }.getOrNull()
        val totalStorage = statFs?.totalBytes ?: 0L
        val freeStorage = statFs?.availableBytes ?: 0L
        val usedStorage = (totalStorage - freeStorage).coerceAtLeast(0L)

        RepositoryLoadResult(
            files = allIndexed,
            folders = folders,
            storageStats = StorageStats(
                totalBytes = totalStorage,
                usedBytes = usedStorage,
                freeBytes = freeStorage,
                imagesBytes = imgBytes,
                imagesCount = imgCnt,
                videosBytes = vidBytes,
                videosCount = vidCnt,
                audioBytes = audBytes,
                audioCount = audCnt,
                docsBytes = docBytes,
                docsCount = docCnt,
                archivesBytes = arcBytes,
                archivesCount = arcCnt,
                apksBytes = apkBytes,
                apksCount = apkCnt,
            ),
        )
    }

    @Suppress("DEPRECATION")
    private fun queryFilesTable(
        context: Context,
        rootPrefix: String,
        cal: Calendar,
        allowedCategories: Set<FileCategory>,
        out: MutableList<FileEntry>,
        seenPaths: MutableSet<String>,
    ) {
        val collection = MediaStore.Files.getContentUri("external")
        val cols = mutableListOf(
            MediaStore.Files.FileColumns._ID,
            MediaStore.Files.FileColumns.DISPLAY_NAME,
            MediaStore.Files.FileColumns.DATA,
            MediaStore.Files.FileColumns.MIME_TYPE,
            MediaStore.Files.FileColumns.DATE_ADDED,
            MediaStore.Files.FileColumns.DATE_MODIFIED,
            MediaStore.Files.FileColumns.SIZE,
            MediaStore.Files.FileColumns.MEDIA_TYPE,
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            cols += MediaStore.MediaColumns.RELATIVE_PATH
            cols += MediaStore.Video.VideoColumns.DURATION
        }

        val sortOrder = "${MediaStore.Files.FileColumns.DATE_MODIFIED} DESC"
        try {
            context.contentResolver.query(
                collection,
                cols.toTypedArray(),
                null,
                null,
                sortOrder
            )?.use { cursor ->
                val idIdx = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns._ID)
                val nameIdx = cursor.getColumnIndex(MediaStore.Files.FileColumns.DISPLAY_NAME)
                val dataIdx = cursor.getColumnIndex(MediaStore.Files.FileColumns.DATA)
                val mimeIdx = cursor.getColumnIndex(MediaStore.Files.FileColumns.MIME_TYPE)
                val dateAddIdx = cursor.getColumnIndex(MediaStore.Files.FileColumns.DATE_ADDED)
                val dateModIdx = cursor.getColumnIndex(MediaStore.Files.FileColumns.DATE_MODIFIED)
                val sizeIdx = cursor.getColumnIndex(MediaStore.Files.FileColumns.SIZE)
                val mediaTypeIdx = cursor.getColumnIndex(MediaStore.Files.FileColumns.MEDIA_TYPE)
                val relPathIdx = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    cursor.getColumnIndex(MediaStore.MediaColumns.RELATIVE_PATH)
                } else {
                    -1
                }
                val durIdx = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    cursor.getColumnIndex(MediaStore.Video.VideoColumns.DURATION)
                } else {
                    -1
                }

                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idIdx)
                    val absPath = if (dataIdx >= 0) cursor.getString(dataIdx).orEmpty() else ""
                    val rawName = if (nameIdx >= 0) cursor.getString(nameIdx).orEmpty() else ""
                    val name = rawName.ifBlank { absPath.substringAfterLast('/', "") }.ifBlank { "file_$id" }
                    val size = if (sizeIdx >= 0) cursor.getLong(sizeIdx) else 0L
                    val mime = if (mimeIdx >= 0) cursor.getString(mimeIdx).orEmpty() else ""
                    val mediaType = if (mediaTypeIdx >= 0) cursor.getInt(mediaTypeIdx) else 0

                    // Skip pure directory rows
                    if (mime == "inode/directory") continue
                    if (size <= 0L && mediaType == MediaStore.Files.FileColumns.MEDIA_TYPE_NONE && !name.contains('.')) {
                        continue
                    }

                    val ext = name.substringAfterLast('.', "").lowercase(Locale.ROOT)
                    val category = classifyFile(ext, mime, mediaType)
                    if (allowedCategories.isNotEmpty() && category !in allowedCategories) continue

                    val relFromData = if (absPath.startsWith(rootPrefix)) {
                        val sub = absPath.removePrefix(rootPrefix)
                        val slash = sub.lastIndexOf('/')
                        if (slash > 0) sub.substring(0, slash) else ""
                    } else {
                        null
                    }
                    val relFromCol = if (relPathIdx >= 0) {
                        cursor.getString(relPathIdx).orEmpty().trim('/')
                    } else {
                        ""
                    }
                    val relativePath = relFromData ?: relFromCol
                    val folderName = relativePath.substringAfterLast('/', "").ifBlank { "Internal Storage" }

                    if (absPath.isNotEmpty() && !seenPaths.add(absPath)) continue

                    val contentUri = when (category) {
                        FileCategory.IMAGES -> ContentUris.withAppendedId(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, id)
                        FileCategory.VIDEOS -> ContentUris.withAppendedId(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, id)
                        FileCategory.AUDIO -> ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, id)
                        else -> ContentUris.withAppendedId(collection, id)
                    }

                    val dateAdded = if (dateAddIdx >= 0) cursor.getLong(dateAddIdx) else 0L
                    val dateMod = if (dateModIdx >= 0) cursor.getLong(dateModIdx) else 0L
                    val ts = maxOf(dateMod, dateAdded)
                    val duration = if (durIdx >= 0) cursor.getLong(durIdx) else 0L

                    val entry = buildFileEntry(
                        id = id,
                        uri = contentUri,
                        name = name,
                        ext = ext,
                        folderName = folderName,
                        relativePath = relativePath,
                        absolutePath = absPath.ifBlank { if (relativePath.isEmpty()) "$storageRootPath/$name" else "$storageRootPath/$relativePath/$name" },
                        mimeType = mime.ifBlank { guessMime(ext, category) },
                        category = category,
                        durationMs = duration,
                        dateModifiedSec = ts,
                        sizeBytes = size,
                        cal = cal,
                    )
                    out += entry
                }
            }
        } catch (_: SecurityException) {
        } catch (_: Exception) {
        }
    }

    @Suppress("DEPRECATION")
    private fun queryMediaTable(
        context: Context,
        isVideo: Boolean,
        rootPrefix: String,
        cal: Calendar,
        out: MutableList<FileEntry>,
        seenPaths: MutableSet<String>,
    ) {
        val collection = if (isVideo) {
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        } else {
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI
        }
        val cols = mutableListOf(
            MediaStore.MediaColumns._ID,
            MediaStore.MediaColumns.DISPLAY_NAME,
            MediaStore.MediaColumns.DATA,
            MediaStore.MediaColumns.BUCKET_DISPLAY_NAME,
            MediaStore.MediaColumns.MIME_TYPE,
            MediaStore.MediaColumns.DATE_ADDED,
            MediaStore.MediaColumns.DATE_MODIFIED,
            MediaStore.MediaColumns.SIZE,
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            cols += MediaStore.MediaColumns.RELATIVE_PATH
        }
        if (isVideo) {
            cols += MediaStore.Video.VideoColumns.DURATION
        }

        try {
            context.contentResolver.query(
                collection,
                cols.toTypedArray(),
                null,
                null,
                "${MediaStore.MediaColumns.DATE_MODIFIED} DESC",
            )?.use { cursor ->
                val idIdx = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns._ID)
                val nameIdx = cursor.getColumnIndex(MediaStore.MediaColumns.DISPLAY_NAME)
                val dataIdx = cursor.getColumnIndex(MediaStore.MediaColumns.DATA)
                val bucketIdx = cursor.getColumnIndex(MediaStore.MediaColumns.BUCKET_DISPLAY_NAME)
                val mimeIdx = cursor.getColumnIndex(MediaStore.MediaColumns.MIME_TYPE)
                val dateAddIdx = cursor.getColumnIndex(MediaStore.MediaColumns.DATE_ADDED)
                val dateModIdx = cursor.getColumnIndex(MediaStore.MediaColumns.DATE_MODIFIED)
                val sizeIdx = cursor.getColumnIndex(MediaStore.MediaColumns.SIZE)
                val relPathIdx = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    cursor.getColumnIndex(MediaStore.MediaColumns.RELATIVE_PATH)
                } else {
                    -1
                }
                val durIdx = if (isVideo) cursor.getColumnIndex(MediaStore.Video.VideoColumns.DURATION) else -1

                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idIdx)
                    val absPath = if (dataIdx >= 0) cursor.getString(dataIdx).orEmpty() else ""
                    if (absPath.isNotEmpty() && !seenPaths.add(absPath)) continue

                    val name = (if (nameIdx >= 0) cursor.getString(nameIdx).orEmpty() else "")
                        .ifBlank { if (isVideo) "Video_$id" else "Photo_$id" }
                    val relFromData = if (absPath.startsWith(rootPrefix)) {
                        val sub = absPath.removePrefix(rootPrefix)
                        val slash = sub.lastIndexOf('/')
                        if (slash > 0) sub.substring(0, slash) else ""
                    } else {
                        null
                    }
                    val relCol = if (relPathIdx >= 0) cursor.getString(relPathIdx).orEmpty().trim('/') else ""
                    val relativePath = relFromData ?: relCol
                    val folderName = relativePath.substringAfterLast('/', "").ifBlank {
                        (if (bucketIdx >= 0) cursor.getString(bucketIdx) else null) ?: "Other"
                    }
                    val ext = name.substringAfterLast('.', "").lowercase(Locale.ROOT)
                    val category = if (isVideo) FileCategory.VIDEOS else FileCategory.IMAGES
                    val mime = (if (mimeIdx >= 0) cursor.getString(mimeIdx) else null) ?: guessMime(ext, category)
                    val ts = maxOf(
                        if (dateModIdx >= 0) cursor.getLong(dateModIdx) else 0L,
                        if (dateAddIdx >= 0) cursor.getLong(dateAddIdx) else 0L,
                    )
                    val size = if (sizeIdx >= 0) cursor.getLong(sizeIdx) else 0L
                    val duration = if (durIdx >= 0) cursor.getLong(durIdx) else 0L
                    val uri = ContentUris.withAppendedId(collection, id)

                    out += buildFileEntry(
                        id = id,
                        uri = uri,
                        name = name,
                        ext = ext,
                        folderName = folderName,
                        relativePath = relativePath,
                        absolutePath = absPath.ifBlank { "$storageRootPath/$relativePath/$name" },
                        mimeType = mime,
                        category = category,
                        durationMs = duration,
                        dateModifiedSec = ts,
                        sizeBytes = size,
                        cal = cal,
                    )
                }
            }
        } catch (_: SecurityException) {
        } catch (_: Exception) {
        }
    }

    /** Lists one directory level for File System tree mode (uses real FS when allowed, or virtual tree from MediaStore). */
    suspend fun loadDirectoryListing(
        context: Context,
        currentRelPath: String,
        allIndexedFiles: List<FileEntry>,
        hasAllFilesAccess: Boolean,
        showHidden: Boolean,
        allowedCategories: Set<FileCategory>,
    ): DirectoryListing = withContext(Dispatchers.IO) {
        val cleanRel = currentRelPath.trim('/')
        val cal = Calendar.getInstance()

        if (hasAllFilesAccess) {
            val targetDir = if (cleanRel.isEmpty()) storageRoot else File(storageRoot, cleanRel)
            val children = runCatching { targetDir.listFiles() }.getOrNull()
            if (children != null) {
                // Only retain lookups for this directory's direct children. Building maps for
                // the entire MediaStore result on every navigation caused large allocation spikes.
                val directFilePaths = children.asSequence()
                    .filter { it.isFile }
                    .mapTo(HashSet()) { it.absolutePath }
                val childFolderPaths = children.asSequence()
                    .filter { it.isDirectory }
                    .mapTo(HashSet()) { child ->
                        if (cleanRel.isEmpty()) child.name else "$cleanRel/${child.name}"
                    }
                val indexedByAbs = HashMap<String, FileEntry>(directFilePaths.size)
                val coverByPath = HashMap<String, FileEntry>(childFolderPaths.size)
                if (directFilePaths.isNotEmpty() || childFolderPaths.isNotEmpty()) {
                    for (file in allIndexedFiles) {
                        if (file.absolutePath in directFilePaths) {
                            indexedByAbs[file.absolutePath] = file
                        }
                        if (file.isMedia && file.relativePath in childFolderPaths) {
                            coverByPath.putIfAbsent(file.relativePath, file)
                        }
                    }
                }
                val subFolders = mutableListOf<FolderEntry>()
                val directFiles = mutableListOf<FileEntry>()

                for (child in children) {
                    val name = child.name
                    if (!showHidden && name.startsWith(".")) continue
                    val childRel = if (cleanRel.isEmpty()) name else "$cleanRel/$name"

                    if (child.isDirectory) {
                        val modSec = child.lastModified() / 1000L
                        val subChildren = runCatching { child.list() }.getOrNull()
                        val directCount = if (subChildren == null) 0 else if (showHidden) subChildren.size else subChildren.count { !it.startsWith(".") }
                        val cover = coverByPath[childRel]
                        subFolders += FolderEntry(
                            id = childRel,
                            name = name,
                            relativePath = childRel,
                            absolutePath = child.absolutePath,
                            itemCount = directCount,
                            subFolderCount = 0,
                            photoCount = 0,
                            videoCount = 0,
                            totalSizeBytes = 0L,
                            formattedSize = if (directCount == 1) "1 item" else "$directCount items",
                            coverUri = cover?.uri,
                            coverIsVideo = cover?.isVideo == true,
                            latestDateSec = modSec,
                            formattedDate = formatCalDate(modSec, cal),
                        )
                    } else if (child.isFile) {
                        val existing = indexedByAbs[child.absolutePath]
                        if (existing != null) {
                            if (allowedCategories.isEmpty() || existing.category in allowedCategories) {
                                directFiles += existing
                            }
                        } else {
                            val ext = name.substringAfterLast('.', "").lowercase(Locale.ROOT)
                            val cat = classifyFile(ext, "", 0)
                            if (allowedCategories.isEmpty() || cat in allowedCategories) {
                                val fileUri = runCatching {
                                    FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", child)
                                }.getOrElse { Uri.fromFile(child) }
                                directFiles += buildFileEntry(
                                    id = -1L,
                                    uri = fileUri,
                                    name = name,
                                    ext = ext,
                                    folderName = cleanRel.substringAfterLast('/', "").ifBlank { "Internal Storage" },
                                    relativePath = cleanRel,
                                    absolutePath = child.absolutePath,
                                    mimeType = guessMime(ext, cat),
                                    category = cat,
                                    durationMs = 0L,
                                    dateModifiedSec = child.lastModified() / 1000L,
                                    sizeBytes = child.length(),
                                    cal = cal,
                                )
                            }
                        }
                    }
                }
                return@withContext DirectoryListing(subFolders, directFiles)
            }
        }

        // Virtual tree fallback from indexed files (works smoothly even without MANAGE_EXTERNAL_STORAGE)
        val prefix = if (cleanRel.isEmpty()) "" else "$cleanRel/"
        val childFolderItems = linkedMapOf<String, MutableList<FileEntry>>()
        val directFiles = mutableListOf<FileEntry>()

        for (file in allIndexedFiles) {
            if (!showHidden && (file.name.startsWith(".") || hasHiddenPathSegment(file.relativePath))) {
                continue
            }
            if (file.relativePath == cleanRel) {
                directFiles += file
            } else if (cleanRel.isEmpty() && file.relativePath.isNotEmpty()) {
                val topSeg = file.relativePath.substringBefore('/')
                childFolderItems.getOrPut(topSeg) { mutableListOf() }.add(file)
            } else if (prefix.isNotEmpty() && file.relativePath.startsWith(prefix)) {
                val rest = file.relativePath.removePrefix(prefix)
                val nextSeg = rest.substringBefore('/')
                if (nextSeg.isNotEmpty()) {
                    childFolderItems.getOrPut(nextSeg) { mutableListOf() }.add(file)
                }
            }
        }

        val subFolders = childFolderItems.entries.map { (seg, list) ->
            val subRel = if (cleanRel.isEmpty()) seg else "$cleanRel/$seg"
            var totalBytes = 0L
            var latestTs = 0L
            var photos = 0
            var videos = 0
            var cover: FileEntry? = null
            for (item in list) {
                totalBytes += item.sizeBytes
                if (item.dateModifiedSec > latestTs) latestTs = item.dateModifiedSec
                if (item.isImage) photos++ else if (item.isVideo) videos++
                if (cover == null && item.isMedia) cover = item
            }
            FolderEntry(
                id = subRel,
                name = seg,
                relativePath = subRel,
                absolutePath = "$storageRootPath/$subRel",
                itemCount = list.size,
                subFolderCount = 0,
                photoCount = photos,
                videoCount = videos,
                totalSizeBytes = totalBytes,
                formattedSize = formatFileSize(totalBytes),
                coverUri = cover?.uri,
                coverIsVideo = cover?.isVideo == true,
                latestDateSec = latestTs,
                formattedDate = formatCalDate(latestTs, cal),
            )
        }

        DirectoryListing(subFolders, directFiles)
    }

    fun createFolder(currentRelPath: String, newFolderName: String): Result<File> {
        val trimmed = newFolderName.trim()
        if (trimmed.isEmpty() || trimmed.contains('/') || trimmed.contains('\\')) {
            return Result.failure(IllegalArgumentException("Enter a valid folder name"))
        }
        val parent = if (currentRelPath.isBlank()) storageRoot else File(storageRoot, currentRelPath.trim('/'))
        val target = File(parent, trimmed)
        if (target.exists()) {
            return Result.failure(IllegalStateException("A folder with this name already exists"))
        }
        return if (target.mkdirs()) {
            Result.success(target)
        } else {
            Result.failure(IllegalStateException("Could not create folder. Enable All Files Access first."))
        }
    }

    suspend fun sortAndFilterFolders(
        folders: List<FolderEntry>,
        query: String,
        sortOrder: FolderSortOrder,
        showHidden: Boolean,
    ): List<FolderEntry> = withContext(Dispatchers.Default) {
        val tokens = query.trim().lowercase(Locale.ROOT).split(' ').filter { it.isNotEmpty() }
        val filtered = folders.filter { folder ->
            if (!showHidden && (folder.name.startsWith(".") || hasHiddenPathSegment(folder.relativePath))) {
                return@filter false
            }
            if (tokens.isEmpty()) return@filter true
            val hay = "${folder.name.lowercase(Locale.ROOT)} ${folder.relativePath.lowercase(Locale.ROOT)}"
            tokens.all { hay.contains(it) }
        }
        sortFolders(filtered, sortOrder)
    }

    fun sortFolders(folders: List<FolderEntry>, sortOrder: FolderSortOrder): List<FolderEntry> =
        when (sortOrder) {
            FolderSortOrder.PATH_ASC -> folders.sortedBy { it.relativePath.lowercase(Locale.ROOT) }
            FolderSortOrder.PATH_DESC -> folders.sortedByDescending { it.relativePath.lowercase(Locale.ROOT) }
            FolderSortOrder.NAME_ASC -> folders.sortedBy { it.name.lowercase(Locale.ROOT) }
            FolderSortOrder.NAME_DESC -> folders.sortedByDescending { it.name.lowercase(Locale.ROOT) }
            FolderSortOrder.COUNT_DESC -> folders.sortedByDescending { it.itemCount }
            FolderSortOrder.COUNT_ASC -> folders.sortedBy { it.itemCount }
            FolderSortOrder.SIZE_DESC -> folders.sortedByDescending { it.totalSizeBytes }
            FolderSortOrder.SIZE_ASC -> folders.sortedBy { it.totalSizeBytes }
            FolderSortOrder.NEWEST -> folders.sortedByDescending { it.latestDateSec }
            FolderSortOrder.OLDEST -> folders.sortedBy { it.latestDateSec }
        }

    suspend fun sortAndFilterFiles(
        files: List<FileEntry>,
        query: String,
        categoryFilter: FileCategory,
        folderRelativePath: String?,
        minSizeBytes: Long,
        sortOrder: FileSortOrder,
        showHidden: Boolean,
        dateFilter: DateFilter = DateFilter.ANY,
        onlyStarred: Boolean = false,
        starredPaths: Set<String> = emptySet(),
        colorLabelFilter: ColorLabel = ColorLabel.NONE,
        colorLabels: Map<String, ColorLabel> = emptyMap(),
    ): List<FileEntry> = withContext(Dispatchers.Default) {
        val tokens = query.trim().lowercase(Locale.ROOT).split(' ').filter { it.isNotEmpty() }
        val nowSec = System.currentTimeMillis() / 1000L
        val minDateSec = when (dateFilter) {
            DateFilter.ANY -> 0L
            DateFilter.TODAY -> nowSec - 86_400L
            DateFilter.LAST_7_DAYS -> nowSec - 7L * 86_400L
            DateFilter.LAST_30_DAYS -> nowSec - 30L * 86_400L
        }
        val filtered = ArrayList<FileEntry>(minOf(files.size, 256))
        for (file in files) {
            if (!showHidden && (file.name.startsWith(".") || hasHiddenPathSegment(file.relativePath))) {
                continue
            }
            if (folderRelativePath != null && file.relativePath != folderRelativePath) continue
            if (categoryFilter != FileCategory.ALL && file.category != categoryFilter) continue
            if (minSizeBytes > 0L && file.sizeBytes < minSizeBytes) continue
            if (minDateSec > 0L && file.dateModifiedSec < minDateSec) continue
            if (onlyStarred && file.absolutePath !in starredPaths) continue
            if (colorLabelFilter != ColorLabel.NONE && colorLabels[file.absolutePath] != colorLabelFilter) continue
            if (tokens.isNotEmpty()) {
                var ok = true
                for (t in tokens) {
                    if (!file.searchIndex.contains(t)) {
                        ok = false
                        break
                    }
                }
                if (!ok) continue
            }
            filtered += file
        }
        sortFiles(filtered, sortOrder)
    }

    fun sortFiles(files: List<FileEntry>, sortOrder: FileSortOrder): List<FileEntry> =
        when (sortOrder) {
            FileSortOrder.NEWEST -> files.sortedByDescending { it.dateModifiedSec }
            FileSortOrder.OLDEST -> files.sortedBy { it.dateModifiedSec }
            FileSortOrder.NAME_ASC -> files.sortedBy { it.name.lowercase(Locale.ROOT) }
            FileSortOrder.NAME_DESC -> files.sortedByDescending { it.name.lowercase(Locale.ROOT) }
            FileSortOrder.SIZE_DESC -> files.sortedByDescending { it.sizeBytes }
            FileSortOrder.SIZE_ASC -> files.sortedBy { it.sizeBytes }
            FileSortOrder.TYPE_ASC -> files.sortedWith(
                compareBy<FileEntry> { it.extension.ifBlank { it.category.label } }
                    .thenBy { it.name.lowercase(Locale.ROOT) }
            )
        }

    private fun buildFileEntry(
        id: Long,
        uri: Uri,
        name: String,
        ext: String,
        folderName: String,
        relativePath: String,
        absolutePath: String,
        mimeType: String,
        category: FileCategory,
        durationMs: Long,
        dateModifiedSec: Long,
        sizeBytes: Long,
        cal: Calendar,
    ): FileEntry {
        val formattedDate: String
        val dateSearch: String
        if (dateModifiedSec > 0L) {
            cal.timeInMillis = dateModifiedSec * 1000L
            val yr = cal.get(Calendar.YEAR)
            val mo = cal.get(Calendar.MONTH).coerceIn(0, 11)
            val dy = cal.get(Calendar.DAY_OF_MONTH)
            formattedDate = "$dy ${MONTH_NAMES[mo]} $yr"
            val mm = if (mo + 1 < 10) "0${mo + 1}" else "${mo + 1}"
            val dd = if (dy < 10) "0$dy" else "$dy"
            dateSearch = "$yr-$mm-$dd ${MONTH_LOWER[mo]}"
        } else {
            formattedDate = ""
            dateSearch = ""
        }

        val searchIndex = buildString {
            append(name.lowercase(Locale.ROOT)).append(' ')
            append(relativePath.lowercase(Locale.ROOT)).append(' ')
            append(ext).append(' ')
            append(category.label.lowercase(Locale.ROOT)).append(' ')
            append(dateSearch)
        }

        return FileEntry(
            id = id,
            uri = uri,
            name = name,
            extension = ext,
            folderId = relativePath.ifEmpty { "__root__" },
            folderName = folderName,
            relativePath = relativePath,
            absolutePath = absolutePath,
            mimeType = mimeType,
            category = category,
            durationMs = durationMs,
            dateModifiedSec = dateModifiedSec,
            sizeBytes = sizeBytes,
            formattedDate = formattedDate,
            formattedSize = formatFileSize(sizeBytes),
            formattedDuration = if (durationMs > 0L) formatDuration(durationMs) else "",
            searchIndex = searchIndex,
        )
    }

    private fun formatCalDate(sec: Long, cal: Calendar): String {
        if (sec <= 0L) return ""
        cal.timeInMillis = sec * 1000L
        val yr = cal.get(Calendar.YEAR)
        val mo = cal.get(Calendar.MONTH).coerceIn(0, 11)
        val dy = cal.get(Calendar.DAY_OF_MONTH)
        return "$dy ${MONTH_NAMES[mo]} $yr"
    }

    private fun classifyFile(ext: String, mime: String, mediaType: Int): FileCategory {
        val m = mime.lowercase(Locale.ROOT)
        return when {
            mediaType == MediaStore.Files.FileColumns.MEDIA_TYPE_IMAGE ||
                m.startsWith("image/") || ext in IMAGE_EXT -> FileCategory.IMAGES
            mediaType == MediaStore.Files.FileColumns.MEDIA_TYPE_VIDEO ||
                m.startsWith("video/") || ext in VIDEO_EXT -> FileCategory.VIDEOS
            mediaType == MediaStore.Files.FileColumns.MEDIA_TYPE_AUDIO ||
                m.startsWith("audio/") || ext in AUDIO_EXT -> FileCategory.AUDIO
            ext == "apk" || m == "application/vnd.android.package-archive" -> FileCategory.APKS
            ext in ARCHIVE_EXT || m.contains("zip") || m.contains("rar") || m.contains("7z") -> FileCategory.ARCHIVES
            ext in DOC_EXT || m.startsWith("text/") || m.contains("pdf") || m.contains("document") || m.contains("spreadsheet") -> FileCategory.DOCUMENTS
            else -> FileCategory.OTHER
        }
    }

    fun buildFileEntryFromRaw(
        id: Long,
        uri: Uri,
        name: String,
        ext: String,
        folderName: String,
        relativePath: String,
        absolutePath: String,
        mimeType: String,
        category: FileCategory,
        durationMs: Long,
        dateModifiedSec: Long,
        sizeBytes: Long,
        cal: Calendar,
    ): FileEntry = buildFileEntry(id, uri, name, ext, folderName, relativePath, absolutePath, mimeType, category, durationMs, dateModifiedSec, sizeBytes, cal)

    fun classifyFilePublic(ext: String, mime: String, mediaType: Int): FileCategory = classifyFile(ext, mime, mediaType)

    fun guessMimePublic(ext: String, cat: FileCategory): String = guessMime(ext, cat)

    private fun guessMime(ext: String, cat: FileCategory): String = when {
        ext == "pdf" -> "application/pdf"
        ext == "apk" -> "application/vnd.android.package-archive"
        ext == "zip" -> "application/zip"
        ext == "txt" || ext == "log" || ext == "md" -> "text/plain"
        cat == FileCategory.IMAGES -> "image/*"
        cat == FileCategory.VIDEOS -> "video/*"
        cat == FileCategory.AUDIO -> "audio/*"
        else -> "*/*"
    }
}

object ThumbnailCache {
    private val maxMemoryKb = (Runtime.getRuntime().maxMemory() / 1024L).toInt()
    private val cacheSizeKb = minOf(maxMemoryKb / 8, 28 * 1024).coerceAtLeast(4 * 1024)

    @OptIn(ExperimentalCoroutinesApi::class)
    private val thumbDispatcher = Dispatchers.IO.limitedParallelism(4)

    private val cache = object : LruCache<String, Bitmap>(cacheSizeKb) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount / 1024
    }

    fun get(key: String): Bitmap? = cache.get(key)

    fun evictAll() {
        cache.evictAll()
    }

    suspend fun load(
        context: Context,
        key: String,
        uri: Uri,
        isVideo: Boolean,
        sizePx: Int = 220,
    ): Bitmap? {
        cache.get(key)?.let { return it }
        return withContext(thumbDispatcher) {
            cache.get(key)?.let { return@withContext it }
            val bitmap = try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    context.contentResolver.loadThumbnail(uri, Size(sizePx, sizePx), null)
                } else if (isVideo) {
                    val retriever = MediaMetadataRetriever()
                    try {
                        retriever.setDataSource(context, uri)
                        retriever.getFrameAtTime(0L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                    } finally {
                        runCatching { retriever.release() }
                    }
                } else {
                    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    context.contentResolver.openInputStream(uri)?.use {
                        BitmapFactory.decodeStream(it, null, bounds)
                    }
                    var sample = 1
                    val longest = maxOf(bounds.outWidth, bounds.outHeight)
                    while (longest / sample > sizePx) sample *= 2
                    val opts = BitmapFactory.Options().apply {
                        inSampleSize = sample
                        inPreferredConfig = Bitmap.Config.RGB_565
                    }
                    context.contentResolver.openInputStream(uri)?.use {
                        BitmapFactory.decodeStream(it, null, opts)
                    }
                }
            } catch (_: Exception) {
                null
            }
            if (bitmap != null) {
                cache.put(key, bitmap)
            }
            bitmap
        }
    }

    suspend fun loadLocalImage(path: String, sizePx: Int = 220): Bitmap? {
        val cacheKey = "local_$path"
        cache.get(cacheKey)?.let { return it }
        return withContext(thumbDispatcher) {
            val file = File(path)
            if (!file.exists()) return@withContext null
            val bitmap = try {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(path, bounds)
                var sample = 1
                val longest = maxOf(bounds.outWidth, bounds.outHeight)
                while (longest / sample > sizePx) sample *= 2
                val opts = BitmapFactory.Options().apply { inSampleSize = sample }
                BitmapFactory.decodeFile(path, opts)
            } catch (_: Exception) {
                null
            }
            if (bitmap != null) cache.put(cacheKey, bitmap)
            bitmap
        }
    }
}

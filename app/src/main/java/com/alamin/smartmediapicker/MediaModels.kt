package com.alamin.smartmediapicker

import android.net.Uri

enum class FileCategory(val label: String) {
    ALL("All"),
    IMAGES("Images"),
    VIDEOS("Videos"),
    AUDIO("Audio"),
    DOCUMENTS("Docs"),
    ARCHIVES("Archives"),
    APKS("APKs"),
    OTHER("Other"),
}

data class FileEntry(
    val id: Long,
    val uri: Uri,
    val name: String,
    val extension: String,
    val folderId: String,
    val folderName: String,
    val relativePath: String,      // e.g. "DCIM/Camera"
    val absolutePath: String,      // e.g. "/storage/emulated/0/DCIM/Camera/img.jpg"
    val mimeType: String,
    val category: FileCategory,
    val durationMs: Long,
    val dateModifiedSec: Long,
    val sizeBytes: Long,
    val formattedDate: String,
    val formattedSize: String,
    val formattedDuration: String,
    val searchIndex: String,
) {
    val isImage: Boolean get() = category == FileCategory.IMAGES
    val isVideo: Boolean get() = category == FileCategory.VIDEOS
    val isMedia: Boolean get() = isImage || isVideo
    val isZip: Boolean get() = extension == "zip"
    val isSentOrForwarded: Boolean get() = relativePath.contains("/Sent", ignoreCase = true) || relativePath.endsWith("Sent", ignoreCase = true)
    val isStatusMedia: Boolean get() = relativePath.contains(".Statuses", ignoreCase = true)
    val isStickerOrGif: Boolean get() = relativePath.contains("Stickers", ignoreCase = true) ||
        relativePath.contains("Animated Gifs", ignoreCase = true) ||
        extension == "gif" || extension == "webp"
    val key: String get() = if (id >= 0L) "ms_${category.name}_$id" else "fs_$absolutePath"
}

data class FolderEntry(
    val id: String,
    val name: String,
    val relativePath: String,
    val absolutePath: String,
    val itemCount: Int,
    val subFolderCount: Int,
    val photoCount: Int,
    val videoCount: Int,
    val totalSizeBytes: Long,
    val formattedSize: String,
    val coverUri: Uri?,
    val coverIsVideo: Boolean,
    val latestDateSec: Long,
    val formattedDate: String,
)

data class StorageStats(
    val totalBytes: Long = 0L,
    val usedBytes: Long = 0L,
    val freeBytes: Long = 0L,
    val imagesBytes: Long = 0L,
    val imagesCount: Int = 0,
    val videosBytes: Long = 0L,
    val videosCount: Int = 0,
    val audioBytes: Long = 0L,
    val audioCount: Int = 0,
    val docsBytes: Long = 0L,
    val docsCount: Int = 0,
    val archivesBytes: Long = 0L,
    val archivesCount: Int = 0,
    val apksBytes: Long = 0L,
    val apksCount: Int = 0,
)

data class StorageVolumeInfo(
    val id: String,
    val label: String,
    val rootPath: String,
    val totalBytes: Long,
    val usedBytes: Long,
    val freeBytes: Long,
    val isRemovable: Boolean,
)

enum class AppNavTab(val label: String) {
    HOME("Home"),
    APPS("Apps"),
    CLEAN("Clean"),
    FOLDERS("Folders"),
    FILES("Files"),
}

enum class AppOverlayScreen {
    NONE,
    TRASH,
    SAFE_FOLDER,
    SETTINGS,
    SAF_BROWSER,
}

enum class AppMediaSubFilter(val label: String) {
    ALL("All"),
    IMAGES("Images"),
    VIDEOS("Videos"),
    AUDIO("Audio"),
    DOCUMENTS("Docs"),
    SENT("Sent"),
    STATUSES("Statuses"),
    STICKERS_GIFS("Stickers/GIF"),
}

data class AppMediaGroup(
    val id: String,
    val appName: String,
    val packageName: String?,
    val totalCount: Int,
    val imageCount: Int,
    val videoCount: Int,
    val audioCount: Int,
    val docCount: Int,
    val sentCount: Int,
    val statusCount: Int,
    val totalSizeBytes: Long,
    val formattedSize: String,
    val paths: List<String>,
    val files: List<FileEntry>,
    val accentHex: Long,
)

enum class DateFilter(val label: String) {
    ANY("Any Time"),
    TODAY("Today"),
    LAST_7_DAYS("7 Days"),
    LAST_30_DAYS("30 Days"),
}

enum class ColorLabel(val label: String, val hex: Long) {
    NONE("None", 0x00000000L),
    WORK("Work", 0xFF2563EBL),
    IMPORTANT("Important", 0xFFE11D48L),
    CLIENT("Client", 0xFFD97706L),
    PERSONAL("Personal", 0xFF059669L),
    ARCHIVE("Archive", 0xFF7C3AEDL),
}

data class TrashEntry(
    val trashId: String,
    val storedPath: String,
    val originalPath: String,
    val originalName: String,
    val sizeBytes: Long,
    val deletedAtMs: Long,
    val expiresAtMs: Long,
    val isDirectory: Boolean,
    val mimeType: String,
) {
    val daysRemaining: Int
        get() {
            val remMs = (expiresAtMs - System.currentTimeMillis()).coerceAtLeast(0L)
            return ((remMs + 86_400_000L - 1L) / 86_400_000L).toInt().coerceIn(0, 30)
        }
}

data class ZipEntryInfo(
    val name: String,
    val isDirectory: Boolean,
    val sizeBytes: Long,
    val compressedBytes: Long,
)

data class SafeVaultEntry(
    val id: String,
    val storedPath: String,
    val originalName: String,
    val originalPath: String,
    val mimeType: String,
    val sizeBytes: Long,
    val addedAtMs: Long,
)

data class SafEntry(
    val documentId: String,
    val uri: Uri,
    val name: String,
    val mimeType: String,
    val isDirectory: Boolean,
    val sizeBytes: Long,
    val lastModifiedMs: Long,
)

enum class FolderBrowseMode(val label: String) {
    ALL_FOLDERS("All Folders"),
    FILE_SYSTEM("File System"),
}

enum class ItemLayoutMode(val label: String) {
    GRID("Grid"),
    LIST("List"),
}

enum class MediaItemSize(
    val label: String,
    val gridMinWidthDp: Int,
    val listThumbnailDp: Int,
    val listVerticalPaddingDp: Int,
) {
    SMALL("Small", 76, 40, 6),
    MEDIUM("Medium", 96, 48, 9),
    LARGE("Large", 122, 62, 12),
}

fun folderLayoutPreferenceKey(path: String): String {
    val segments = mutableListOf<String>()
    path.replace('\\', '/').split('/').forEach { segment ->
        when (segment) {
            "", "." -> Unit
            ".." -> if (segments.isNotEmpty()) segments.removeAt(segments.lastIndex)
            else -> segments += segment
        }
    }
    return segments.joinToString(separator = "/", prefix = "/")
}

fun resolveFolderLayoutMode(
    path: String,
    pathModes: Map<String, ItemLayoutMode>,
    fallback: ItemLayoutMode,
): ItemLayoutMode {
    var key = folderLayoutPreferenceKey(path)
    while (true) {
        pathModes[key]?.let { return it }
        if (key == "/") return fallback
        val parent = key.substringBeforeLast('/', "")
        key = if (parent.isBlank()) "/" else parent
    }
}

enum class FolderSortOrder(val label: String) {
    PATH_ASC("Path (A–Z)"),
    PATH_DESC("Path (Z–A)"),
    NAME_ASC("Name (A–Z)"),
    NAME_DESC("Name (Z–A)"),
    COUNT_DESC("Most Items"),
    COUNT_ASC("Fewest Items"),
    SIZE_DESC("Largest Size"),
    SIZE_ASC("Smallest Size"),
    NEWEST("Newest Modified"),
    OLDEST("Oldest Modified"),
}

enum class FileSortOrder(val label: String) {
    NEWEST("Newest First"),
    OLDEST("Oldest First"),
    NAME_ASC("Name (A–Z)"),
    NAME_DESC("Name (Z–A)"),
    SIZE_DESC("Largest First"),
    SIZE_ASC("Smallest First"),
    TYPE_ASC("File Type (A–Z)"),
}

enum class AppThemeMode(val label: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    DARK("Dark"),
}

enum class FolderIconStyle {
    THUMBNAIL,
    PRESET,
    CUSTOM_IMAGE,
}

enum class FolderPresetIcon(val label: String) {
    FOLDER("Folder"),
    CAMERA("Camera"),
    VIDEO("Video"),
    STAR("Favorites"),
    HEART("Memories"),
    WORK("Work"),
    DOWNLOAD("Downloads"),
    DOCUMENT("Documents"),
    SHOPPING("Products"),
    LOCK("Private"),
}

enum class FolderColor(val hex: Long, val label: String) {
    BLUE(0xFF2563EBL, "Blue"),
    AMBER(0xFFD97706L, "Amber"),
    TEAL(0xFF0F766EL, "Teal"),
    INDIGO(0xFF4F46E5L, "Indigo"),
    EMERALD(0xFF059669L, "Emerald"),
    ROSE(0xFFE11D48L, "Rose"),
    PURPLE(0xFF7C3AEDL, "Purple"),
    SLATE(0xFF475569L, "Slate"),
}

data class FolderCustomization(
    val style: FolderIconStyle = FolderIconStyle.THUMBNAIL,
    val presetIcon: FolderPresetIcon = FolderPresetIcon.FOLDER,
    val colorHex: Long = FolderColor.BLUE.hex,
    val customImagePath: String? = null,
)

enum class WatermarkMode(val label: String) {
    TEXT("Text"),
    LOGO("Logo"),
    BOTH("Text + Logo"),
}

enum class WatermarkPosition(val label: String, val shortLabel: String) {
    TOP_LEFT("Top Left", "↖"),
    TOP_RIGHT("Top Right", "↗"),
    CENTER("Center", "●"),
    BOTTOM_LEFT("Bottom Left", "↙"),
    BOTTOM_RIGHT("Bottom Right", "↘"),
}

enum class WatermarkStyle(val label: String) {
    CLEAN_WHITE("White Shadow"),
    DARK_BADGE("Dark Badge"),
    LIGHT_BADGE("Light Badge"),
}

data class WatermarkConfig(
    val enabled: Boolean = false,
    val mode: WatermarkMode = WatermarkMode.TEXT,
    val text: String = "© My Name",
    val logoPath: String? = null,
    val position: WatermarkPosition = WatermarkPosition.BOTTOM_RIGHT,
    val style: WatermarkStyle = WatermarkStyle.DARK_BADGE,
    val sizePercent: Float = 0.45f,
    val opacityPercent: Float = 0.78f,
)

data class PickerRequest(
    val isPickerMode: Boolean,
    val allowMultiple: Boolean,
    val allowedCategories: Set<FileCategory>,
)

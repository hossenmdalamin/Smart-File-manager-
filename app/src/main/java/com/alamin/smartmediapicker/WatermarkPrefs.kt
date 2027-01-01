package com.alamin.smartmediapicker

import android.content.Context
import android.net.Uri
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream

object WatermarkPrefs {
    private const val PREFS_NAME = "smart_media_picker_watermark"
    private const val KEY_ENABLED = "wm_enabled"
    private const val KEY_MODE = "wm_mode"
    private const val KEY_TEXT = "wm_text"
    private const val KEY_LOGO_PATH = "wm_logo_path"
    private const val KEY_POSITION = "wm_position"
    private const val KEY_STYLE = "wm_style"
    private const val KEY_SIZE = "wm_size"
    private const val KEY_OPACITY = "wm_opacity"
    private const val LOGO_FILE_NAME = "watermark_logo.png"

    fun load(context: Context): WatermarkConfig {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val logoPath = prefs.getString(KEY_LOGO_PATH, null)?.takeIf { File(it).exists() }
        val savedText = prefs.getString(KEY_TEXT, "© My Name") ?: "© My Name"
        val normalizedText = if (savedText == "© আপনার নাম") "© My Name" else savedText
        return WatermarkConfig(
            enabled = prefs.getBoolean(KEY_ENABLED, false),
            mode = runCatching {
                WatermarkMode.valueOf(prefs.getString(KEY_MODE, WatermarkMode.TEXT.name)!!)
            }.getOrDefault(WatermarkMode.TEXT),
            text = normalizedText,
            logoPath = logoPath,
            position = runCatching {
                WatermarkPosition.valueOf(
                    prefs.getString(KEY_POSITION, WatermarkPosition.BOTTOM_RIGHT.name)!!
                )
            }.getOrDefault(WatermarkPosition.BOTTOM_RIGHT),
            style = runCatching {
                WatermarkStyle.valueOf(
                    prefs.getString(KEY_STYLE, WatermarkStyle.DARK_BADGE.name)!!
                )
            }.getOrDefault(WatermarkStyle.DARK_BADGE),
            sizePercent = prefs.getFloat(KEY_SIZE, 0.45f).coerceIn(0f, 1f),
            opacityPercent = prefs.getFloat(KEY_OPACITY, 0.78f).coerceIn(0.2f, 1f),
        )
    }

    fun save(context: Context, config: WatermarkConfig) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_ENABLED, config.enabled)
            .putString(KEY_MODE, config.mode.name)
            .putString(KEY_TEXT, config.text)
            .putString(KEY_LOGO_PATH, config.logoPath)
            .putString(KEY_POSITION, config.position.name)
            .putString(KEY_STYLE, config.style.name)
            .putFloat(KEY_SIZE, config.sizePercent)
            .putFloat(KEY_OPACITY, config.opacityPercent)
            .apply()
    }

    fun saveLogoFromUri(context: Context, uri: Uri): String? {
        return copyImageToInternalFile(context, uri, LOGO_FILE_NAME)
    }

    fun clearLogo(context: Context) {
        val file = File(context.filesDir, LOGO_FILE_NAME)
        if (file.exists()) file.delete()
    }
}

object AppPrefs {
    private const val PREFS_NAME = "smart_media_picker_ui"
    private const val KEY_THEME_MODE = "theme_mode"
    private const val KEY_START_TAB = "default_start_tab"
    private const val KEY_FOLDER_BROWSE_MODE = "folder_browse_mode"
    private const val KEY_FOLDER_LAYOUT = "folder_layout_mode"
    private const val KEY_FILE_LAYOUT = "file_layout_mode"
    private const val KEY_MEDIA_ITEM_SIZE = "media_item_size"
    private const val KEY_PATH_LAYOUT_MODES_JSON = "path_layout_modes_json"
    private const val KEY_FOLDER_SORT = "folder_sort_order"
    private const val KEY_FILE_SORT = "file_sort_order"
    private const val KEY_SHOW_HIDDEN = "show_hidden_files"
    private const val KEY_SHOW_EXTENSIONS = "show_file_extensions"
    private const val KEY_SHOW_STATUSES = "show_whatsapp_statuses"
    private const val KEY_CONFIRM_TRASH = "confirm_before_trash"
    private const val KEY_LARGE_FILE_MB = "large_file_threshold_mb"
    private const val KEY_BIOMETRIC_ENABLED = "safe_folder_biometric"
    private const val KEY_PINNED_PATHS = "pinned_folder_paths"
    private const val KEY_STARRED_PATHS = "starred_file_paths"
    private const val KEY_COLOR_LABELS_JSON = "file_color_labels_json"
    private const val KEY_SAVED_SEARCHES_JSON = "saved_searches_json"
    private const val KEY_SAF_URIS_JSON = "saf_tree_uris_json"
    private const val KEY_FOLDER_ICONS_JSON = "folder_icons_json"

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun loadThemeMode(context: Context): AppThemeMode =
        runCatching { AppThemeMode.valueOf(prefs(context).getString(KEY_THEME_MODE, AppThemeMode.SYSTEM.name)!!) }
            .getOrDefault(AppThemeMode.SYSTEM)

    fun saveThemeMode(context: Context, mode: AppThemeMode) {
        prefs(context).edit().putString(KEY_THEME_MODE, mode.name).apply()
    }

    fun loadDefaultStartTab(context: Context): AppNavTab =
        runCatching { AppNavTab.valueOf(prefs(context).getString(KEY_START_TAB, AppNavTab.HOME.name)!!) }
            .getOrDefault(AppNavTab.HOME)

    fun saveDefaultStartTab(context: Context, tab: AppNavTab) {
        prefs(context).edit().putString(KEY_START_TAB, tab.name).apply()
    }

    fun loadFolderBrowseMode(context: Context): FolderBrowseMode =
        runCatching { FolderBrowseMode.valueOf(prefs(context).getString(KEY_FOLDER_BROWSE_MODE, FolderBrowseMode.ALL_FOLDERS.name)!!) }
            .getOrDefault(FolderBrowseMode.ALL_FOLDERS)

    fun saveFolderBrowseMode(context: Context, mode: FolderBrowseMode) {
        prefs(context).edit().putString(KEY_FOLDER_BROWSE_MODE, mode.name).apply()
    }

    fun loadFolderLayout(context: Context): ItemLayoutMode =
        runCatching { ItemLayoutMode.valueOf(prefs(context).getString(KEY_FOLDER_LAYOUT, ItemLayoutMode.GRID.name)!!) }
            .getOrDefault(ItemLayoutMode.GRID)

    fun saveFolderLayout(context: Context, mode: ItemLayoutMode) {
        prefs(context).edit().putString(KEY_FOLDER_LAYOUT, mode.name).apply()
    }

    fun loadFileLayout(context: Context): ItemLayoutMode =
        runCatching { ItemLayoutMode.valueOf(prefs(context).getString(KEY_FILE_LAYOUT, ItemLayoutMode.GRID.name)!!) }
            .getOrDefault(ItemLayoutMode.GRID)

    fun saveFileLayout(context: Context, mode: ItemLayoutMode) {
        prefs(context).edit().putString(KEY_FILE_LAYOUT, mode.name).apply()
    }

    fun loadMediaItemSize(context: Context): MediaItemSize = runCatching {
        MediaItemSize.valueOf(prefs(context).getString(KEY_MEDIA_ITEM_SIZE, MediaItemSize.MEDIUM.name)!!)
    }.getOrDefault(MediaItemSize.MEDIUM)

    fun saveMediaItemSize(context: Context, size: MediaItemSize) {
        prefs(context).edit().putString(KEY_MEDIA_ITEM_SIZE, size.name).apply()
    }

    fun loadPathLayoutModes(context: Context): Map<String, ItemLayoutMode> = runCatching {
        val raw = prefs(context).getString(KEY_PATH_LAYOUT_MODES_JSON, null) ?: return emptyMap()
        val root = JSONObject(raw)
        val result = LinkedHashMap<String, ItemLayoutMode>()
        val keys = root.keys()
        while (keys.hasNext()) {
            val key = keys.next()
            val mode = runCatching { ItemLayoutMode.valueOf(root.optString(key)) }.getOrNull() ?: continue
            result[folderLayoutPreferenceKey(key)] = mode
        }
        result
    }.getOrDefault(emptyMap())

    fun savePathLayoutModes(context: Context, pathModes: Map<String, ItemLayoutMode>) {
        val root = JSONObject()
        pathModes.forEach { (path, mode) -> root.put(folderLayoutPreferenceKey(path), mode.name) }
        prefs(context).edit().putString(KEY_PATH_LAYOUT_MODES_JSON, root.toString()).apply()
    }

    fun loadFolderSort(context: Context): FolderSortOrder =
        runCatching { FolderSortOrder.valueOf(prefs(context).getString(KEY_FOLDER_SORT, FolderSortOrder.PATH_ASC.name)!!) }
            .getOrDefault(FolderSortOrder.PATH_ASC)

    fun saveFolderSort(context: Context, order: FolderSortOrder) {
        prefs(context).edit().putString(KEY_FOLDER_SORT, order.name).apply()
    }

    fun loadFileSort(context: Context): FileSortOrder =
        runCatching { FileSortOrder.valueOf(prefs(context).getString(KEY_FILE_SORT, FileSortOrder.NEWEST.name)!!) }
            .getOrDefault(FileSortOrder.NEWEST)

    fun saveFileSort(context: Context, order: FileSortOrder) {
        prefs(context).edit().putString(KEY_FILE_SORT, order.name).apply()
    }

    fun loadShowHidden(context: Context): Boolean = prefs(context).getBoolean(KEY_SHOW_HIDDEN, false)
    fun saveShowHidden(context: Context, show: Boolean) { prefs(context).edit().putBoolean(KEY_SHOW_HIDDEN, show).apply() }

    fun loadShowExtensions(context: Context): Boolean = prefs(context).getBoolean(KEY_SHOW_EXTENSIONS, true)
    fun saveShowExtensions(context: Context, show: Boolean) { prefs(context).edit().putBoolean(KEY_SHOW_EXTENSIONS, show).apply() }

    fun loadShowStatuses(context: Context): Boolean = prefs(context).getBoolean(KEY_SHOW_STATUSES, true)
    fun saveShowStatuses(context: Context, show: Boolean) { prefs(context).edit().putBoolean(KEY_SHOW_STATUSES, show).apply() }

    fun loadConfirmBeforeTrash(context: Context): Boolean = prefs(context).getBoolean(KEY_CONFIRM_TRASH, true)
    fun saveConfirmBeforeTrash(context: Context, confirm: Boolean) { prefs(context).edit().putBoolean(KEY_CONFIRM_TRASH, confirm).apply() }

    fun loadLargeFileThresholdMb(context: Context): Int = prefs(context).getInt(KEY_LARGE_FILE_MB, 20)
    fun saveLargeFileThresholdMb(context: Context, mb: Int) { prefs(context).edit().putInt(KEY_LARGE_FILE_MB, mb).apply() }

    fun loadBiometricEnabled(context: Context): Boolean = prefs(context).getBoolean(KEY_BIOMETRIC_ENABLED, false)
    fun saveBiometricEnabled(context: Context, enabled: Boolean) { prefs(context).edit().putBoolean(KEY_BIOMETRIC_ENABLED, enabled).apply() }

    fun loadPinnedPaths(context: Context): Set<String> = loadStringSet(context, KEY_PINNED_PATHS)
    fun savePinnedPaths(context: Context, paths: Set<String>) = saveStringSet(context, KEY_PINNED_PATHS, paths)

    fun loadStarredPaths(context: Context): Set<String> = loadStringSet(context, KEY_STARRED_PATHS)
    fun saveStarredPaths(context: Context, paths: Set<String>) = saveStringSet(context, KEY_STARRED_PATHS, paths)

    fun loadSafTreeUris(context: Context): Set<String> = loadStringSet(context, KEY_SAF_URIS_JSON)
    fun saveSafTreeUris(context: Context, uris: Set<String>) = saveStringSet(context, KEY_SAF_URIS_JSON, uris)

    fun loadSavedSearches(context: Context): List<String> {
        val raw = prefs(context).getString(KEY_SAVED_SEARCHES_JSON, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val v = arr.optString(i, "").trim()
                    if (v.isNotEmpty()) add(v)
                }
            }
        }.getOrDefault(emptyList())
    }

    fun saveSavedSearches(context: Context, items: List<String>) {
        val arr = JSONArray()
        items.distinct().take(15).forEach { arr.put(it) }
        prefs(context).edit().putString(KEY_SAVED_SEARCHES_JSON, arr.toString()).apply()
    }

    fun loadColorLabels(context: Context): Map<String, ColorLabel> {
        val raw = prefs(context).getString(KEY_COLOR_LABELS_JSON, null) ?: return emptyMap()
        return runCatching {
            val root = JSONObject(raw)
            val result = mutableMapOf<String, ColorLabel>()
            val keys = root.keys()
            while (keys.hasNext()) {
                val path = keys.next()
                val label = runCatching { ColorLabel.valueOf(root.optString(path, "NONE")) }.getOrDefault(ColorLabel.NONE)
                if (label != ColorLabel.NONE) result[path] = label
            }
            result
        }.getOrDefault(emptyMap())
    }

    fun saveColorLabels(context: Context, labels: Map<String, ColorLabel>) {
        val root = JSONObject()
        for ((path, label) in labels) {
            if (label != ColorLabel.NONE) root.put(path, label.name)
        }
        prefs(context).edit().putString(KEY_COLOR_LABELS_JSON, root.toString()).apply()
    }

    fun loadFolderCustomizations(context: Context): Map<String, FolderCustomization> {
        val raw = prefs(context).getString(KEY_FOLDER_ICONS_JSON, null) ?: return emptyMap()
        return try {
            val root = JSONObject(raw)
            val result = mutableMapOf<String, FolderCustomization>()
            val keys = root.keys()
            while (keys.hasNext()) {
                val folderKey = keys.next()
                val obj = root.optJSONObject(folderKey) ?: continue
                val style = runCatching {
                    FolderIconStyle.valueOf(obj.optString("style", FolderIconStyle.THUMBNAIL.name))
                }.getOrDefault(FolderIconStyle.THUMBNAIL)
                val preset = runCatching {
                    FolderPresetIcon.valueOf(obj.optString("preset", FolderPresetIcon.FOLDER.name))
                }.getOrDefault(FolderPresetIcon.FOLDER)
                val colorHex = obj.optLong("color", FolderColor.BLUE.hex)
                val customPath = obj.optString("path", "").takeIf { it.isNotBlank() && File(it).exists() }
                if (style != FolderIconStyle.THUMBNAIL) {
                    result[folderKey] = FolderCustomization(
                        style = style,
                        presetIcon = preset,
                        colorHex = colorHex,
                        customImagePath = customPath,
                    )
                }
            }
            result
        } catch (_: Exception) {
            emptyMap()
        }
    }

    fun saveFolderCustomizations(context: Context, map: Map<String, FolderCustomization>) {
        val root = JSONObject()
        for ((folderKey, item) in map) {
            if (item.style == FolderIconStyle.THUMBNAIL) continue
            val obj = JSONObject()
            obj.put("style", item.style.name)
            obj.put("preset", item.presetIcon.name)
            obj.put("color", item.colorHex)
            if (!item.customImagePath.isNullOrBlank()) {
                obj.put("path", item.customImagePath)
            }
            root.put(folderKey, obj)
        }
        prefs(context).edit().putString(KEY_FOLDER_ICONS_JSON, root.toString()).apply()
    }

    fun saveFolderCustomImage(context: Context, folderKey: String, uri: Uri): String? {
        val safeId = folderKey.filter { it.isLetterOrDigit() || it == '_' || it == '-' }.take(40).ifBlank { "folder" }
        return copyImageToInternalFile(context, uri, "folder_icon_$safeId.jpg")
    }

    fun deleteFolderCustomImage(path: String?) {
        if (path.isNullOrBlank()) return
        runCatching {
            val file = File(path)
            if (file.exists()) file.delete()
        }
    }

    /** Computes size of ONLY our app's temporary cacheDir (never touches user files). */
    fun measureAppCacheBytes(context: Context): Long {
        fun dirSize(dir: File?): Long {
            if (dir == null || !dir.exists()) return 0L
            var sum = 0L
            dir.listFiles()?.forEach { f ->
                sum += if (f.isDirectory) dirSize(f) else f.length()
            }
            return sum
        }
        return dirSize(context.cacheDir)
    }

    /** Clears ONLY our app's temp cacheDir & in-memory thumbnail cache (never touches user storage). */
    fun clearAppCache(context: Context): Long {
        val before = measureAppCacheBytes(context)
        fun deleteChildren(dir: File?) {
            dir?.listFiles()?.forEach { f ->
                if (f.isDirectory) {
                    deleteChildren(f)
                    runCatching { f.delete() }
                } else {
                    runCatching { f.delete() }
                }
            }
        }
        deleteChildren(context.cacheDir)
        ThumbnailCache.evictAll()
        return before
    }

    private fun loadStringSet(context: Context, key: String): Set<String> {
        val raw = prefs(context).getString(key, null) ?: return emptySet()
        return runCatching {
            val arr = JSONArray(raw)
            buildSet {
                for (i in 0 until arr.length()) {
                    val p = arr.optString(i, "")
                    if (p.isNotBlank()) add(p)
                }
            }
        }.getOrDefault(emptySet())
    }

    private fun saveStringSet(context: Context, key: String, items: Set<String>) {
        val arr = JSONArray()
        items.forEach { arr.put(it) }
        prefs(context).edit().putString(key, arr.toString()).apply()
    }
}

private fun copyImageToInternalFile(context: Context, uri: Uri, fileName: String): String? {
    return try {
        val dir = File(context.filesDir, "custom_icons").apply { mkdirs() }
        val outFile = File(dir, fileName)
        context.contentResolver.openInputStream(uri)?.use { input ->
            FileOutputStream(outFile).use { output ->
                input.copyTo(output)
            }
        } ?: return null
        if (outFile.length() > 0L) outFile.absolutePath else null
    } catch (_: Exception) {
        null
    }
}

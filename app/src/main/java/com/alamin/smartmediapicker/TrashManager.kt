package com.alamin.smartmediapicker

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

object TrashManager {
    private const val PREFS_NAME = "smart_file_manager_trash"
    private const val KEY_ENTRIES = "trash_entries_json"
    private const val TRASH_DIR_NAME = ".SmartFileManagerTrash"
    private const val RETENTION_MS = 30L * 24L * 60L * 60L * 1000L

    private fun trashRootDir(): File {
        val dir = File(MediaRepository.storageRoot, TRASH_DIR_NAME)
        if (!dir.exists()) {
            dir.mkdirs()
            // Keep gallery scanners out of our Trash bin
            runCatching { File(dir, ".nomedia").createNewFile() }
        }
        return dir
    }

    fun loadEntries(context: Context): List<TrashEntry> {
        val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_ENTRIES, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val stored = obj.optString("storedPath", "")
                    if (stored.isBlank() || !File(stored).exists()) continue
                    add(
                        TrashEntry(
                            trashId = obj.optString("trashId", UUID.randomUUID().toString()),
                            storedPath = stored,
                            originalPath = obj.optString("originalPath", ""),
                            originalName = obj.optString("originalName", "item"),
                            sizeBytes = obj.optLong("sizeBytes", 0L),
                            deletedAtMs = obj.optLong("deletedAtMs", 0L),
                            expiresAtMs = obj.optLong("expiresAtMs", 0L),
                            isDirectory = obj.optBoolean("isDirectory", false),
                            mimeType = obj.optString("mimeType", "*/*"),
                        )
                    )
                }
            }.sortedByDescending { it.deletedAtMs }
        }.getOrDefault(emptyList())
    }

    private fun saveEntries(context: Context, entries: List<TrashEntry>) {
        val arr = JSONArray()
        for (e in entries) {
            val obj = JSONObject()
            obj.put("trashId", e.trashId)
            obj.put("storedPath", e.storedPath)
            obj.put("originalPath", e.originalPath)
            obj.put("originalName", e.originalName)
            obj.put("sizeBytes", e.sizeBytes)
            obj.put("deletedAtMs", e.deletedAtMs)
            obj.put("expiresAtMs", e.expiresAtMs)
            obj.put("isDirectory", e.isDirectory)
            obj.put("mimeType", e.mimeType)
            arr.put(obj)
        }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putString(KEY_ENTRIES, arr.toString()).apply()
    }

    /** Automatically removes items inside our own Trash bin whose 30-day retention has expired. */
    suspend fun purgeExpired(context: Context): Int = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val current = loadEntries(context)
        val keep = mutableListOf<TrashEntry>()
        var purged = 0
        for (entry in current) {
            if (entry.expiresAtMs > 0L && now >= entry.expiresAtMs) {
                val f = File(entry.storedPath)
                if (f.exists()) {
                    if (f.isDirectory) f.deleteRecursively() else f.delete()
                }
                purged++
            } else {
                keep += entry
            }
        }
        if (purged > 0 || keep.size != current.size) {
            saveEntries(context, keep)
        }
        purged
    }

    suspend fun moveToTrash(context: Context, items: List<FileEntry>): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val dir = trashRootDir()
            val now = System.currentTimeMillis()
            val existing = loadEntries(context).toMutableList()
            val scanned = mutableListOf<String>()
            var movedCount = 0

            for (item in items) {
                val src = File(item.absolutePath)
                if (!src.exists()) continue
                val id = UUID.randomUUID().toString()
                val stored = File(dir, "${id}_${src.name}")
                val renamed = src.renameTo(stored)
                if (!renamed) {
                    if (src.isDirectory) {
                        FileOpsManager.copyDirRecursive(src, stored)
                        src.deleteRecursively()
                    } else {
                        FileOpsManager.copySingleFile(src, stored)
                        src.delete()
                    }
                }
                existing += TrashEntry(
                    trashId = id,
                    storedPath = stored.absolutePath,
                    originalPath = item.absolutePath,
                    originalName = item.name,
                    sizeBytes = item.sizeBytes,
                    deletedAtMs = now,
                    expiresAtMs = now + RETENTION_MS,
                    isDirectory = src.isDirectory,
                    mimeType = item.mimeType,
                )
                scanned += item.absolutePath
                movedCount++
            }
            saveEntries(context, existing)
            if (scanned.isNotEmpty()) FileOpsManager.scanPaths(context, scanned)
            check(movedCount > 0) { "Could not move item(s) to Trash. Grant All Files Access." }
            movedCount
        }
    }

    suspend fun restoreEntry(context: Context, entry: TrashEntry): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val storedFile = File(entry.storedPath)
            check(storedFile.exists()) { "Trashed file is missing" }
            val origFile = File(entry.originalPath)
            val parent = origFile.parentFile ?: MediaRepository.storageRoot
            if (!parent.exists()) parent.mkdirs()
            val target = FileOpsManager.uniqueDestinationFile(parent, entry.originalName)
            val renamed = storedFile.renameTo(target)
            if (!renamed) {
                if (storedFile.isDirectory) {
                    FileOpsManager.copyDirRecursive(storedFile, target)
                    storedFile.deleteRecursively()
                } else {
                    FileOpsManager.copySingleFile(storedFile, target)
                    storedFile.delete()
                }
            }
            val updated = loadEntries(context).filterNot { it.trashId == entry.trashId }
            saveEntries(context, updated)
            FileOpsManager.scanPaths(context, listOf(target.absolutePath))
            target
        }
    }

    suspend fun deleteForever(context: Context, entry: TrashEntry): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val storedFile = File(entry.storedPath)
            if (storedFile.exists()) {
                if (storedFile.isDirectory) storedFile.deleteRecursively() else storedFile.delete()
            }
            val updated = loadEntries(context).filterNot { it.trashId == entry.trashId }
            saveEntries(context, updated)
        }
    }

    suspend fun emptyTrash(context: Context): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val all = loadEntries(context)
            var count = 0
            for (entry in all) {
                val f = File(entry.storedPath)
                if (f.exists()) {
                    if (f.isDirectory) f.deleteRecursively() else f.delete()
                    count++
                }
            }
            saveEntries(context, emptyList())
            count
        }
    }
}

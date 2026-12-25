package com.alamin.smartmediapicker

import android.content.Context
import android.media.MediaScannerConnection
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.security.MessageDigest

data class FileChecksums(
    val md5: String,
    val sha256: String,
)

object FileOpsManager {

    suspend fun createTextFile(
        context: Context,
        currentRelPath: String,
        fileName: String,
        initialContent: String = "",
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val clean = fileName.trim()
            require(clean.isNotEmpty() && !clean.contains('/') && !clean.contains('\\')) {
                "Enter a valid file name"
            }
            val finalName = if (clean.contains('.')) clean else "$clean.txt"
            val parent = if (currentRelPath.isBlank()) MediaRepository.storageRoot else File(MediaRepository.storageRoot, currentRelPath.trim('/'))
            if (!parent.exists()) parent.mkdirs()
            val target = File(parent, finalName)
            check(!target.exists()) { "A file with this name already exists" }
            target.writeText(initialContent)
            scanPaths(context, listOf(target.absolutePath))
            target
        }
    }

    suspend fun renameFile(
        context: Context,
        absolutePath: String,
        newName: String,
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val clean = newName.trim()
            require(clean.isNotEmpty() && !clean.contains('/') && !clean.contains('\\')) {
                "Enter a valid name"
            }
            val source = File(absolutePath)
            check(source.exists()) { "File not found on storage" }
            val dest = File(source.parentFile ?: MediaRepository.storageRoot, clean)
            check(!dest.exists() || dest.absolutePath == source.absolutePath) {
                "An item with that name already exists"
            }
            check(source.renameTo(dest)) {
                "Rename failed. Make sure All Files Access is granted."
            }
            scanPaths(context, listOf(source.absolutePath, dest.absolutePath))
            dest
        }
    }

    suspend fun batchRename(
        context: Context,
        entries: List<FileEntry>,
        prefix: String,
        startNumber: Int = 1,
        keepExtension: Boolean = true,
    ): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanPrefix = prefix.trim().replace('/', '_').replace('\\', '_')
            require(cleanPrefix.isNotEmpty()) { "Enter a name prefix" }
            val padWidth = maxOf(2, (startNumber + entries.size).toString().length)
            var count = 0
            val toScan = mutableListOf<String>()
            entries.forEachIndexed { idx, entry ->
                val src = File(entry.absolutePath)
                if (!src.exists()) return@forEachIndexed
                val num = (startNumber + idx).toString().padStart(padWidth, '0')
                val extSuffix = if (keepExtension && entry.extension.isNotBlank()) ".${entry.extension}" else ""
                var candidate = File(src.parentFile ?: MediaRepository.storageRoot, "${cleanPrefix}_$num$extSuffix")
                var dup = 1
                while (candidate.exists() && candidate.absolutePath != src.absolutePath) {
                    candidate = File(src.parentFile ?: MediaRepository.storageRoot, "${cleanPrefix}_${num}_$dup$extSuffix")
                    dup++
                }
                if (src.renameTo(candidate)) {
                    count++
                    toScan += src.absolutePath
                    toScan += candidate.absolutePath
                }
            }
            if (toScan.isNotEmpty()) scanPaths(context, toScan)
            check(count > 0) { "No files could be renamed. Check All Files Access." }
            count
        }
    }

    suspend fun copyEntries(
        context: Context,
        paths: List<String>,
        destDirAbsPath: String,
    ): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val destDir = File(destDirAbsPath)
            check(destDir.exists() && destDir.isDirectory) { "Destination folder does not exist" }
            val toScan = mutableListOf<String>()
            var count = 0
            for (path in paths) {
                val src = File(path)
                if (!src.exists()) continue
                val target = uniqueDestinationFile(destDir, src.name)
                if (src.isDirectory) {
                    copyDirRecursive(src, target)
                } else {
                    copySingleFile(src, target)
                }
                count++
                toScan += target.absolutePath
            }
            if (toScan.isNotEmpty()) scanPaths(context, toScan)
            check(count > 0) { "Could not copy selected items." }
            count
        }
    }

    suspend fun moveEntries(
        context: Context,
        paths: List<String>,
        destDirAbsPath: String,
    ): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val destDir = File(destDirAbsPath)
            check(destDir.exists() && destDir.isDirectory) { "Destination folder does not exist" }
            val toScan = mutableListOf<String>()
            var count = 0
            for (path in paths) {
                val src = File(path)
                if (!src.exists()) continue
                if (src.parentFile?.absolutePath == destDir.absolutePath) continue
                if (src.isDirectory && destDir.absolutePath.startsWith(src.absolutePath + File.separator)) continue

                val target = uniqueDestinationFile(destDir, src.name)
                val moved = src.renameTo(target)
                if (!moved) {
                    if (src.isDirectory) {
                        copyDirRecursive(src, target)
                        src.deleteRecursively()
                    } else {
                        copySingleFile(src, target)
                        src.delete()
                    }
                }
                count++
                toScan += src.absolutePath
                toScan += target.absolutePath
            }
            if (toScan.isNotEmpty()) scanPaths(context, toScan)
            check(count > 0) { "Nothing moved (items may already be in this folder)." }
            count
        }
    }

    suspend fun computeChecksums(absolutePath: String): FileChecksums? = withContext(Dispatchers.IO) {
        val file = File(absolutePath)
        if (!file.exists() || !file.isFile) return@withContext null
        runCatching {
            val md5 = MessageDigest.getInstance("MD5")
            val sha = MessageDigest.getInstance("SHA-256")
            val buffer = ByteArray(16 * 1024)
            FileInputStream(file).use { input ->
                var read = input.read(buffer)
                while (read != -1) {
                    md5.update(buffer, 0, read)
                    sha.update(buffer, 0, read)
                    read = input.read(buffer)
                }
            }
            FileChecksums(
                md5 = md5.digest().joinToString("") { "%02x".format(it) },
                sha256 = sha.digest().joinToString("") { "%02x".format(it) },
            )
        }.getOrNull()
    }

    fun uniqueDestinationFile(dir: File, originalName: String): File {
        var candidate = File(dir, originalName)
        if (!candidate.exists()) return candidate
        val dot = originalName.lastIndexOf('.')
        val base = if (dot > 0) originalName.substring(0, dot) else originalName
        val ext = if (dot > 0) originalName.substring(dot) else ""
        var i = 1
        while (candidate.exists()) {
            candidate = File(dir, "$base ($i)$ext")
            i++
        }
        return candidate
    }

    fun copySingleFile(src: File, dest: File) {
        FileInputStream(src).use { input ->
            FileOutputStream(dest).use { output ->
                input.copyTo(output, bufferSize = 16 * 1024)
            }
        }
    }

    fun copyDirRecursive(src: File, dest: File) {
        dest.mkdirs()
        src.listFiles()?.forEach { child ->
            val target = File(dest, child.name)
            if (child.isDirectory) copyDirRecursive(child, target) else copySingleFile(child, target)
        }
    }

    fun scanPaths(context: Context, paths: List<String>) {
        if (paths.isEmpty()) return
        runCatching {
            MediaScannerConnection.scanFile(context, paths.toTypedArray(), null, null)
        }
    }
}

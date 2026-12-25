package com.alamin.smartmediapicker

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

object ZipManager {

    suspend fun listEntries(zipAbsPath: String): Result<List<ZipEntryInfo>> = withContext(Dispatchers.IO) {
        runCatching {
            val list = mutableListOf<ZipEntryInfo>()
            ZipFile(File(zipAbsPath)).use { zip ->
                val entries = zip.entries()
                while (entries.hasMoreElements()) {
                    val e = entries.nextElement()
                    list += ZipEntryInfo(
                        name = e.name,
                        isDirectory = e.isDirectory,
                        sizeBytes = e.size.coerceAtLeast(0L),
                        compressedBytes = e.compressedSize.coerceAtLeast(0L),
                    )
                }
            }
            list.sortedWith(compareBy<ZipEntryInfo> { !it.isDirectory }.thenBy { it.name.lowercase() })
        }
    }

    suspend fun compress(
        context: Context,
        sourcePaths: List<String>,
        destDirAbsPath: String,
        zipName: String,
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanName = zipName.trim().removeSuffix(".zip").replace('/', '_').replace('\\', '_')
            require(cleanName.isNotEmpty()) { "Enter a valid archive name" }
            val destDir = File(destDirAbsPath)
            if (!destDir.exists()) destDir.mkdirs()
            val outZip = FileOpsManager.uniqueDestinationFile(destDir, "$cleanName.zip")
            val buffer = ByteArray(16 * 1024)

            ZipOutputStream(BufferedOutputStream(FileOutputStream(outZip))).use { zos ->
                fun addFile(file: File, entryPath: String) {
                    if (file.isDirectory) {
                        val dirName = if (entryPath.endsWith("/")) entryPath else "$entryPath/"
                        zos.putNextEntry(ZipEntry(dirName))
                        zos.closeEntry()
                        file.listFiles()?.forEach { child ->
                            addFile(child, "$dirName${child.name}")
                        }
                    } else if (file.isFile) {
                        zos.putNextEntry(ZipEntry(entryPath))
                        BufferedInputStream(FileInputStream(file)).use { bis ->
                            var read = bis.read(buffer)
                            while (read != -1) {
                                zos.write(buffer, 0, read)
                                read = bis.read(buffer)
                            }
                        }
                        zos.closeEntry()
                    }
                }

                for (p in sourcePaths) {
                    val src = File(p)
                    if (!src.exists()) continue
                    addFile(src, src.name)
                }
            }
            FileOpsManager.scanPaths(context, listOf(outZip.absolutePath))
            outZip
        }
    }

    /** Extracts a ZIP archive into a new sibling folder with Zip-Slip path traversal protection. */
    suspend fun extract(
        context: Context,
        zipAbsPath: String,
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val zipFile = File(zipAbsPath)
            check(zipFile.exists()) { "ZIP file not found" }
            val parent = zipFile.parentFile ?: MediaRepository.storageRoot
            val folderBase = zipFile.nameWithoutExtension.ifBlank { "Extracted" }
            val outDir = FileOpsManager.uniqueDestinationFile(parent, folderBase)
            outDir.mkdirs()
            val canonicalRoot = outDir.canonicalPath + File.separator
            val buffer = ByteArray(16 * 1024)

            ZipInputStream(BufferedInputStream(FileInputStream(zipFile))).use { zis ->
                var entry = zis.nextEntry
                while (entry != null) {
                    val outFile = File(outDir, entry.name)
                    val canonicalOut = outFile.canonicalPath
                    if (!canonicalOut.startsWith(canonicalRoot) && canonicalOut != outDir.canonicalPath) {
                        throw SecurityException("Unsafe path inside archive: ${entry.name}")
                    }
                    if (entry.isDirectory) {
                        outFile.mkdirs()
                    } else {
                        outFile.parentFile?.mkdirs()
                        FileOutputStream(outFile).use { fos ->
                            var read = zis.read(buffer)
                            while (read != -1) {
                                fos.write(buffer, 0, read)
                                read = zis.read(buffer)
                            }
                        }
                    }
                    zis.closeEntry()
                    entry = zis.nextEntry
                }
            }
            FileOpsManager.scanPaths(context, listOf(outDir.absolutePath))
            outDir
        }
    }
}

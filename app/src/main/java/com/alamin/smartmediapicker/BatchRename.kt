package com.alamin.smartmediapicker

import java.io.File

enum class BatchRenameMode {
    TEXT,
    NUMBERS,
    LETTERS,
}

enum class BatchRenamePlacement {
    PREFIX,
    SUFFIX,
}

data class BatchRenameSpec(
    val mode: BatchRenameMode,
    val value: String = "",
    val placement: BatchRenamePlacement = BatchRenamePlacement.PREFIX,
    val startNumber: Int = 1,
    val keepExtension: Boolean = true,
)

data class BatchRenamePreview(
    val sourcePath: String,
    val targetPath: String,
    val sourceName: String,
    val targetName: String,
    val conflictReason: String? = null,
)

object BatchRenamePlanner {
    fun preview(entries: List<FileEntry>, spec: BatchRenameSpec): List<BatchRenamePreview> {
        val cleanValue = spec.value.trim()
        val baseItems = entries.mapIndexed { index, entry ->
            val source = File(entry.absolutePath)
            val dot = entry.name.lastIndexOf('.')
            val hasExtension = dot > 0 && dot < entry.name.lastIndex
            val stem = if (hasExtension) entry.name.substring(0, dot) else entry.name
            val extension = if (hasExtension) entry.name.substring(dot + 1) else ""
            val token = when (spec.mode) {
                BatchRenameMode.TEXT -> cleanValue
                BatchRenameMode.NUMBERS -> {
                    val number = spec.startNumber.coerceAtLeast(0).toLong() + index
                    val width = maxOf(2, (spec.startNumber.coerceAtLeast(0).toLong() + entries.size - 1).toString().length)
                    number.toString().padStart(width, '0')
                }
                BatchRenameMode.LETTERS -> alphabeticSequence(index)
            }.replace('/', '_').replace('\\', '_').replace(Regex("[\\u0000-\\u001f]"), "_")

            val newStem = when {
                token.isBlank() -> stem
                spec.placement == BatchRenamePlacement.PREFIX -> "${token}_$stem"
                else -> "${stem}_$token"
            }
            val newName = if (spec.keepExtension && extension.isNotEmpty()) "$newStem.$extension" else newStem
            val target = File(source.parentFile ?: MediaRepository.storageRoot, newName)
            BatchRenamePreview(
                sourcePath = source.absolutePath,
                targetPath = target.absolutePath,
                sourceName = entry.name,
                targetName = newName,
            )
        }

        val movingSources = baseItems.filter { it.sourcePath != it.targetPath }.mapTo(HashSet()) { it.sourcePath }
        val targetCounts = baseItems.groupingBy { it.targetPath }.eachCount()
        return baseItems.map { item ->
            val conflict = when {
                targetCounts.getOrDefault(item.targetPath, 0) > 1 -> "Several files would get this name."
                item.targetPath != item.sourcePath && File(item.targetPath).exists() && item.targetPath !in movingSources ->
                    "A file with this name already exists."
                else -> null
            }
            item.copy(conflictReason = conflict)
        }
    }

    fun alphabeticSequence(index: Int): String {
        var value = index.toLong() + 1L
        val result = StringBuilder()
        while (value > 0L) {
            val remainder = ((value - 1L) % 26L).toInt()
            result.append(('A'.code + remainder).toChar())
            value = (value - 1L) / 26L
        }
        return result.reverse().toString()
    }
}

package com.alamin.smartmediapicker

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun RenameDialog(
    initialName: String,
    title: String = "Rename",
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = AppTheme.colors
    var text by remember(initialName) { mutableStateOf(initialName) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, fontWeight = FontWeight.Bold) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it.take(120) },
                singleLine = true,
                label = { Text("New name") },
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(text) },
                enabled = text.trim().isNotEmpty(),
                colors = ButtonDefaults.buttonColors(containerColor = colors.primary),
            ) { Text("Rename") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
fun BatchRenameDialog(
    entries: List<FileEntry>,
    onConfirm: (BatchRenameSpec) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = AppTheme.colors
    var mode by remember { mutableStateOf(BatchRenameMode.NUMBERS) }
    var placement by remember { mutableStateOf(BatchRenamePlacement.PREFIX) }
    var text by remember { mutableStateOf("") }
    var startNumText by remember { mutableStateOf("1") }
    var keepExt by remember { mutableStateOf(true) }
    val startNum = startNumText.toIntOrNull()?.coerceAtLeast(0) ?: 1
    val spec = BatchRenameSpec(mode, text, placement, startNum, keepExt)
    val preview by produceState(emptyList<BatchRenamePreview>(), entries, spec) {
        value = withContext(Dispatchers.IO) { BatchRenamePlanner.preview(entries, spec) }
    }
    val previewReady = preview.size == entries.size
    val firstConflict = preview.firstOrNull { it.conflictReason != null }
    val canRename = previewReady && (mode != BatchRenameMode.TEXT || text.isNotBlank()) &&
        firstConflict == null && preview.any { it.sourcePath != it.targetPath }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Batch Rename (${entries.size} files)", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.heightIn(max = 440.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(9.dp),
            ) {
                Text("Naming style", fontSize = 12.sp, color = colors.textSecondary, fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    BatchRenameMode.entries.forEach { choice ->
                        val selected = mode == choice
                        val label = when (choice) {
                            BatchRenameMode.TEXT -> "Text"
                            BatchRenameMode.NUMBERS -> "Numbers"
                            BatchRenameMode.LETTERS -> "A–Z"
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (selected) colors.primarySoft else colors.surfaceMuted)
                                .border(1.dp, if (selected) colors.primary else colors.border, RoundedCornerShape(10.dp))
                                .clickable { mode = choice }
                                .padding(horizontal = 6.dp, vertical = 8.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(label, fontSize = 12.sp, color = if (selected) colors.primarySoftText else colors.textSecondary, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium)
                        }
                    }
                }

                if (mode == BatchRenameMode.TEXT) {
                    OutlinedTextField(
                        value = text,
                        onValueChange = { text = it.take(40) },
                        label = { Text("Text to add") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                } else if (mode == BatchRenameMode.NUMBERS) {
                    OutlinedTextField(
                        value = startNumText,
                        onValueChange = { startNumText = it.filter(Char::isDigit).take(9) },
                        label = { Text("Start number") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                } else {
                    Text("Files are labeled A, B, C … Z, AA, AB …", fontSize = 12.sp, color = colors.textSecondary)
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    BatchRenamePlacement.entries.forEach { choice ->
                        val selected = placement == choice
                        val label = if (choice == BatchRenamePlacement.PREFIX) "Add as prefix" else "Add as suffix"
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (selected) colors.primarySoft else colors.surfaceMuted)
                                .border(1.dp, if (selected) colors.primary else colors.border, RoundedCornerShape(10.dp))
                                .clickable { placement = choice }
                                .padding(horizontal = 6.dp, vertical = 8.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(label, fontSize = 11.sp, color = if (selected) colors.primarySoftText else colors.textSecondary, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium)
                        }
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = keepExt, onCheckedChange = { keepExt = it })
                    Text("Keep each file’s extension", fontSize = 13.sp)
                }

                Text("Preview", fontSize = 12.sp, color = colors.textSecondary, fontWeight = FontWeight.SemiBold)
                if (!previewReady) {
                    Text("Preparing names…", fontSize = 12.sp, color = colors.textMuted)
                } else if (mode == BatchRenameMode.TEXT && text.isBlank()) {
                    Text("Enter text to preview the new names.", fontSize = 12.sp, color = colors.textMuted)
                } else {
                    preview.take(4).forEach { item ->
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                "${item.sourceName}  →  ${item.targetName}",
                                fontSize = 11.sp,
                                color = if (item.conflictReason == null) colors.textPrimary else Color(0xFFDC2626),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            item.conflictReason?.let { Text(it, fontSize = 10.5.sp, color = Color(0xFFDC2626)) }
                        }
                    }
                    if (preview.size > 4) Text("And ${preview.size - 4} more…", fontSize = 11.sp, color = colors.textMuted)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(spec) },
                enabled = canRename,
                colors = ButtonDefaults.buttonColors(containerColor = colors.primary),
            ) { Text("Rename All") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
fun CreateTextFileDialog(
    currentRelPath: String,
    onConfirm: (String, String) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = AppTheme.colors
    var name by remember { mutableStateOf("notes.txt") }
    var content by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Create Text File", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Inside: /${currentRelPath.ifBlank { "Internal Storage" }}", fontSize = 12.sp, color = colors.textSecondary)
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(80) },
                    label = { Text("File name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = content,
                    onValueChange = { content = it },
                    label = { Text("Content (optional)") },
                    minLines = 3,
                    maxLines = 5,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(name, content) },
                enabled = name.trim().isNotEmpty(),
                colors = ButtonDefaults.buttonColors(containerColor = colors.primary),
            ) { Text("Create") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
fun CompressZipDialog(
    itemCount: Int,
    defaultName: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = AppTheme.colors
    var zipName by remember(defaultName) { mutableStateOf(defaultName) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Compress to ZIP ($itemCount items)", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("A new .zip archive will be created in the selected folder.", fontSize = 12.5.sp, color = colors.textSecondary)
                OutlinedTextField(
                    value = zipName,
                    onValueChange = { zipName = it.take(64) },
                    label = { Text("Archive name") },
                    suffix = { Text(".zip") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(zipName) },
                enabled = zipName.trim().isNotEmpty(),
                colors = ButtonDefaults.buttonColors(containerColor = colors.primary),
            ) { Text("Create ZIP") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
fun ZipPreviewDialog(
    zipFile: FileEntry,
    onExtract: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = AppTheme.colors
    val entriesResult by produceState<Result<List<ZipEntryInfo>>?>(null, zipFile.absolutePath) {
        value = ZipManager.listEntries(zipFile.absolutePath)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(zipFile.name, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        },
        text = {
            when (val res = entriesResult) {
                null -> Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = colors.primary)
                }
                else -> res.fold(
                    onSuccess = { list ->
                        Column {
                            Text("${list.size} entries inside archive", fontSize = 12.sp, color = colors.textSecondary)
                            Spacer(Modifier.height(8.dp))
                            LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 280.dp)) {
                                items(list.take(200)) { e ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Icon(
                                            imageVector = if (e.isDirectory) AppIcons.Folder else AppIcons.Document,
                                            contentDescription = null,
                                            tint = if (e.isDirectory) colors.primary else colors.textSecondary,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text(e.name, fontSize = 12.5.sp, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        if (!e.isDirectory) {
                                            Text(formatFileSize(e.sizeBytes), fontSize = 11.sp, color = colors.textMuted)
                                        }
                                    }
                                }
                            }
                        }
                    },
                    onFailure = {
                        Text("Could not inspect ZIP: ${it.message}", fontSize = 13.sp, color = colors.danger)
                    },
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onExtract,
                colors = ButtonDefaults.buttonColors(containerColor = colors.primary),
            ) { Text("Extract Here") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Close") } },
    )
}

@Composable
fun FolderDestinationPickerDialog(
    title: String,
    confirmLabel: String,
    initialRelPath: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = AppTheme.colors
    var currentRel by remember { mutableStateOf(initialRelPath) }
    val subDirs by produceState<List<File>>(emptyList(), currentRel) {
        val dir = if (currentRel.isBlank()) MediaRepository.storageRoot else File(MediaRepository.storageRoot, currentRel)
        value = runCatching {
            dir.listFiles()?.filter { it.isDirectory && !it.name.startsWith(".") }
                ?.sortedBy { it.name.lowercase() }
                .orEmpty()
        }.getOrDefault(emptyList())
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, fontWeight = FontWeight.Bold) },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(colors.surfaceMuted)
                        .padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (currentRel.isNotBlank()) {
                        Icon(
                            AppIcons.ArrowBack,
                            contentDescription = "Up",
                            tint = colors.primary,
                            modifier = Modifier.size(18.dp).clickable {
                                currentRel = if (currentRel.contains('/')) currentRel.substringBeforeLast('/') else ""
                            },
                        )
                        Spacer(Modifier.width(8.dp))
                    }
                    Text(
                        text = "/${currentRel.ifBlank { "Internal Storage" }}",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.height(8.dp))
                LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 260.dp)) {
                    if (subDirs.isEmpty()) {
                        item {
                            Text("No sub-folders here", fontSize = 12.5.sp, color = colors.textMuted, modifier = Modifier.padding(12.dp))
                        }
                    } else {
                        items(subDirs, key = { it.absolutePath }) { d ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        currentRel = if (currentRel.isEmpty()) d.name else "$currentRel/${d.name}"
                                    }
                                    .padding(horizontal = 8.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(AppIcons.Folder, contentDescription = null, tint = colors.primary, modifier = Modifier.size(20.dp))
                                Spacer(Modifier.width(10.dp))
                                Text(d.name, fontSize = 13.5.sp, color = colors.textPrimary, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Icon(AppIcons.ChevronRight, contentDescription = null, tint = colors.textMuted, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val abs = if (currentRel.isBlank()) MediaRepository.storageRootPath else "${MediaRepository.storageRootPath}/$currentRel"
                    onConfirm(abs)
                },
                colors = ButtonDefaults.buttonColors(containerColor = colors.primary),
            ) { Text(confirmLabel) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
fun ColorLabelPickerDialog(
    current: ColorLabel,
    onSelect: (ColorLabel) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Assign Color Label", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ColorLabel.entries.forEach { label ->
                    val selected = label == current
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (selected) AppTheme.colors.primarySoft else AppTheme.colors.surfaceMuted)
                            .clickable { onSelect(label) }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(16.dp)
                                .clip(CircleShape)
                                .background(if (label == ColorLabel.NONE) Color.Transparent else Color(label.hex))
                                .border(1.dp, AppTheme.colors.border, CircleShape),
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(label.label, fontSize = 14.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } },
    )
}

@Composable
fun ConfirmTrashDialog(
    count: Int,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = AppTheme.colors
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Move to Trash?", fontWeight = FontWeight.Bold) },
        text = {
            Text(
                text = "Move $count item(s) to Trash? They stay safely restorable for 30 days before auto-deletion.",
                fontSize = 13.5.sp,
            )
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(containerColor = colors.danger),
            ) { Text("Move to Trash", color = Color.White) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
fun EnhancedFileDetailsDialog(
    item: FileEntry,
    onDismiss: () -> Unit,
) {
    val colors = AppTheme.colors
    val context = androidx.compose.ui.platform.LocalContext.current
    val relatedApp = remember(item.relativePath) { AppMediaRepository.inferRelatedApp(context, item.relativePath) }
    val looksTemporary = remember(item.relativePath) { AppMediaRepository.looksLikeTemporaryPath(item.relativePath) }
    var loadHash by remember { mutableStateOf(false) }
    val checksums by produceState<FileChecksums?>(null, loadHash, item.absolutePath) {
        if (loadHash) value = FileOpsManager.computeChecksums(item.absolutePath)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("File Properties", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                PropRow("Name", item.name)
                PropRow("Category", item.category.label)
                PropRow("Path", item.absolutePath)
                relatedApp?.let { PropRow("Likely related app", it) }
                if (looksTemporary) PropRow("Folder type", "Temporary or cache folder")
                if (relatedApp != null || looksTemporary) {
                    Text(
                        "This is estimated from the folder path. Android does not record which app created every shared file.",
                        fontSize = 10.5.sp,
                        color = colors.textMuted,
                    )
                }
                PropRow("MIME Type", item.mimeType)
                PropRow("Size", "${item.formattedSize} (${item.sizeBytes} bytes)")
                if (item.formattedDate.isNotBlank()) PropRow("Modified", item.formattedDate)
                if (item.isVideo && item.formattedDuration.isNotEmpty()) PropRow("Duration", item.formattedDuration)
                Spacer(Modifier.height(4.dp))
                if (!loadHash) {
                    OutlinedButton(onClick = { loadHash = true }, shape = RoundedCornerShape(10.dp)) {
                        Text("Calculate MD5 & SHA-256", fontSize = 12.sp)
                    }
                } else if (checksums == null) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(8.dp))
                        Text("Computing checksums…", fontSize = 12.sp, color = colors.textSecondary)
                    }
                } else {
                    PropRow("MD5", checksums!!.md5)
                    PropRow("SHA-256", checksums!!.sha256)
                }
            }
        },
        confirmButton = {
            Button(onClick = onDismiss, colors = ButtonDefaults.buttonColors(containerColor = colors.primary)) {
                Text("Close")
            }
        },
    )
}

@Composable
private fun PropRow(label: String, value: String) {
    val colors = AppTheme.colors
    Column {
        Text(label, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = colors.textSecondary)
        Text(value, fontSize = 12.5.sp, color = colors.textPrimary)
    }
}

package com.alamin.smartmediapicker

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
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

private enum class CleanSection {
    OVERVIEW,
    DUPLICATES,
    SIMILAR_IMAGES,
    LARGE,
    SCREENSHOTS,
    SENT,
    BLURRY,
    EMPTY_FOLDERS,
    APKS,
}

@Composable
fun CleanScreen(
    scanResult: CleanScanResult?,
    isScanning: Boolean,
    scanStatus: String,
    appGroups: List<AppMediaGroup>,
    largeThresholdMb: Int,
    hasAllFilesAccess: Boolean,
    onRunScan: (largeMb: Int, screenshotDays: Int) -> Unit,
    onMoveToTrash: (List<FileEntry>) -> Unit,
    onDeleteEmptyFolder: (EmptyFolderItem) -> Unit,
    onOpenFile: (FileEntry) -> Unit,
    onGrantAllFilesAccess: () -> Unit,
) {
    val colors = AppTheme.colors
    var section by remember { mutableStateOf(CleanSection.OVERVIEW) }
    var largeMb by remember(largeThresholdMb) { mutableStateOf(largeThresholdMb) }
    var shotDays by remember { mutableStateOf(30) }
    var confirmEmptyFolder by remember { mutableStateOf<EmptyFolderItem?>(null) }

    if (section != CleanSection.OVERVIEW && scanResult != null) {
        BackHandler { section = CleanSection.OVERVIEW }
        Column(Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier.fillMaxWidth().background(colors.surface).padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = { section = CleanSection.OVERVIEW }, modifier = Modifier.size(40.dp)) {
                    Icon(AppIcons.ArrowBack, "Back", tint = colors.textPrimary)
                }
                Text(
                    when (section) {
                        CleanSection.DUPLICATES -> "Duplicate Files (${scanResult.duplicateCopyCount} copies)"
                        CleanSection.SIMILAR_IMAGES -> "Similar Images (${scanResult.similarImageGroups.size} groups)"
                        CleanSection.LARGE -> "Large Files (${scanResult.largeFiles.size})"
                        CleanSection.SCREENSHOTS -> "Old Screenshots (${scanResult.oldScreenshots.size})"
                        CleanSection.SENT -> "Sent Media (${scanResult.sentMedia.size})"
                        CleanSection.BLURRY -> "Blurry / Low-res (${scanResult.blurryPhotos.size})"
                        CleanSection.EMPTY_FOLDERS -> "Empty Folders (${scanResult.emptyFolders.size})"
                        CleanSection.APKS -> "APK Installers (${scanResult.oldApks.size})"
                        CleanSection.OVERVIEW -> "Clean"
                    },
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.textPrimary,
                    modifier = Modifier.weight(1f),
                )
            }

            when (section) {
                CleanSection.DUPLICATES -> {
                    val allCopies = scanResult.duplicateGroups.flatMap { it.files.drop(1) }
                    LazyColumn(contentPadding = PaddingValues(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (allCopies.isNotEmpty()) {
                            item {
                                Button(
                                    onClick = { onMoveToTrash(allCopies) },
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = colors.danger),
                                ) {
                                    Text("Move ${allCopies.size} Copies to Trash (${formatFileSize(scanResult.duplicateWastedBytes)})", color = Color.White, fontSize = 12.5.sp)
                                }
                            }
                        } else {
                            item {
                                Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                                    Text("All duplicate copies cleaned!", color = colors.textSecondary, fontSize = 13.5.sp)
                                }
                            }
                        }
                        items(scanResult.duplicateGroups, key = { it.sha256 }) { grp ->
                            Column(
                                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(colors.surface).border(1.dp, colors.border, RoundedCornerShape(14.dp)).padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    "${grp.files.size} identical copies • ${formatFileSize(grp.sizeBytes)} each (save ${formatFileSize(grp.wastedBytes)})",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.primary,
                                )
                                grp.files.forEachIndexed { idx, file ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth().clickable { onOpenFile(file) }.padding(vertical = 3.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Box(
                                            modifier = Modifier.clip(RoundedCornerShape(6.dp)).background(if (idx == 0) colors.activeGreenSoft else colors.warningBg).padding(horizontal = 6.dp, vertical = 2.dp),
                                        ) {
                                            Text(if (idx == 0) "KEEP" else "COPY", fontSize = 9.5.sp, fontWeight = FontWeight.Bold, color = if (idx == 0) colors.activeGreen else colors.warningText)
                                        }
                                        Spacer(Modifier.width(8.dp))
                                        Column(Modifier.weight(1f)) {
                                            Text(file.name, fontSize = 12.5.sp, color = colors.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text(file.relativePath.ifBlank { "Root" }, fontSize = 10.5.sp, color = colors.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        }
                                        if (idx > 0) {
                                            IconButton(onClick = { onMoveToTrash(listOf(file)) }, modifier = Modifier.size(34.dp)) {
                                                Icon(AppIcons.Trash, "Trash copy", tint = colors.danger, modifier = Modifier.size(16.dp))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                CleanSection.SIMILAR_IMAGES -> {
                    LazyColumn(contentPadding = PaddingValues(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        item {
                            Text(
                                "These photos look alike but may differ in crop, quality, or content. Review each group before making changes.",
                                fontSize = 12.sp,
                                color = colors.textSecondary,
                            )
                        }
                        items(scanResult.similarImageGroups, key = { it.id }) { group ->
                            Column(
                                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(colors.surface).border(1.dp, colors.border, RoundedCornerShape(14.dp)).padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(7.dp),
                            ) {
                                Text("Possible match • ${group.files.size} images", fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = colors.primary)
                                group.files.forEach { file ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(9.dp)).clickable { onOpenFile(file) }.padding(vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Icon(AppIcons.ImageIcon, null, tint = colors.primary, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(8.dp))
                                        Column(Modifier.weight(1f)) {
                                            Text(file.name, fontSize = 12.5.sp, color = colors.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text("${file.relativePath.ifBlank { "Root" }} • ${file.formattedSize}", fontSize = 10.5.sp, color = colors.textMuted, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                        }
                                        Icon(AppIcons.ChevronRight, null, tint = colors.textMuted, modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                        }
                    }
                }
                CleanSection.BLURRY -> {
                    CleanFileList(
                        items = scanResult.blurryPhotos.map { it.file to it.reason },
                        onOpenFile = onOpenFile,
                        onTrashFile = { onMoveToTrash(listOf(it)) },
                        onTrashAll = { if (scanResult.blurryPhotos.isNotEmpty()) onMoveToTrash(scanResult.blurryPhotos.map { it.file }) },
                    )
                }
                CleanSection.LARGE -> {
                    CleanFileList(
                        items = scanResult.largeFiles.map { it to "${it.formattedSize} • ${it.relativePath}" },
                        onOpenFile = onOpenFile,
                        onTrashFile = { onMoveToTrash(listOf(it)) },
                        onTrashAll = null,
                    )
                }
                CleanSection.SCREENSHOTS -> {
                    CleanFileList(
                        items = scanResult.oldScreenshots.map { it to "${it.formattedDate} • ${it.formattedSize}" },
                        onOpenFile = onOpenFile,
                        onTrashFile = { onMoveToTrash(listOf(it)) },
                        onTrashAll = { if (scanResult.oldScreenshots.isNotEmpty()) onMoveToTrash(scanResult.oldScreenshots) },
                    )
                }
                CleanSection.SENT -> {
                    CleanFileList(
                        items = scanResult.sentMedia.map { it to "${it.formattedSize} • ${it.relativePath}" },
                        onOpenFile = onOpenFile,
                        onTrashFile = { onMoveToTrash(listOf(it)) },
                        onTrashAll = { if (scanResult.sentMedia.isNotEmpty()) onMoveToTrash(scanResult.sentMedia) },
                    )
                }
                CleanSection.APKS -> {
                    CleanFileList(
                        items = scanResult.oldApks.map { it to "${it.formattedSize} • ${it.relativePath}" },
                        onOpenFile = onOpenFile,
                        onTrashFile = { onMoveToTrash(listOf(it)) },
                        onTrashAll = { if (scanResult.oldApks.isNotEmpty()) onMoveToTrash(scanResult.oldApks) },
                    )
                }
                CleanSection.EMPTY_FOLDERS -> {
                    LazyColumn(contentPadding = PaddingValues(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(scanResult.emptyFolders, key = { it.path }) { ef ->
                            Row(
                                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(colors.surface).border(1.dp, colors.border, RoundedCornerShape(12.dp)).padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(AppIcons.Folder, null, tint = colors.textMuted, modifier = Modifier.size(20.dp))
                                Spacer(Modifier.width(10.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(ef.name, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, color = colors.textPrimary)
                                    Text(ef.relativePath, fontSize = 11.sp, color = colors.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                TextButton(onClick = { confirmEmptyFolder = ef }) {
                                    Text("Remove", color = colors.danger, fontSize = 12.sp)
                                }
                            }
                        }
                    }
                }
                CleanSection.OVERVIEW -> {}
            }
        }
    } else {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Analyzer Hero Card
            item(key = "clean_hero") {
                Column(
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(colors.surface).border(1.dp, colors.border, RoundedCornerShape(18.dp)).padding(16.dp),
                ) {
                    Text("Smart Storage Analyzer", fontSize = 16.5.sp, fontWeight = FontWeight.Bold, color = colors.textPrimary)
                    Spacer(Modifier.height(3.dp))
                    Text(
                        if (scanResult != null) "Potential savings: ${formatFileSize(scanResult.totalSuggestionsBytes)} • Similar photos are grouped for review; nothing is deleted automatically."
                        else "Scan offline for exact duplicates, similar photos, blurry images, large files & more.",
                        fontSize = 12.sp,
                        color = colors.textSecondary,
                        lineHeight = 16.sp,
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(20, 50, 100, 500).forEach { mb ->
                            CleanChip("Large: ${mb}MB+", largeMb == mb) { largeMb = mb }
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(30, 60, 90).forEach { days ->
                            CleanChip("Screenshots: ${days}d+", shotDays == days) { shotDays = days }
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Button(
                        onClick = { onRunScan(largeMb, shotDays) },
                        enabled = !isScanning,
                        modifier = Modifier.fillMaxWidth().height(46.dp),
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        if (isScanning) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = Color.White)
                            Spacer(Modifier.width(8.dp))
                            Text(scanStatus.ifBlank { "Scanning…" }, fontSize = 12.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        } else {
                            Text(if (scanResult == null) "Run Smart Scan" else "Re-scan Storage", fontWeight = FontWeight.SemiBold)
                        }
                    }
                    if (!hasAllFilesAccess) {
                        Spacer(Modifier.height(6.dp))
                        TextButton(onClick = onGrantAllFilesAccess, contentPadding = PaddingValues(0.dp)) {
                            Text("Enable All Files Access to detect empty folders & WhatsApp Sent media →", fontSize = 11.5.sp, color = colors.accentAmber)
                        }
                    }
                }
            }

            if (scanResult != null) {
                item(key = "clean_cards") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        CleanSuggestionCard("Duplicate Files", "${scanResult.duplicateGroups.size} groups • ${scanResult.duplicateCopyCount} copies", formatFileSize(scanResult.duplicateWastedBytes), Color(0xFFE11D48), enabled = scanResult.duplicateGroups.isNotEmpty()) { section = CleanSection.DUPLICATES }
                        CleanSuggestionCard("Similar Images", "${scanResult.similarImageGroups.sumOf { it.files.size }} possible matches across ${scanResult.similarImageGroups.size} groups", "Review", Color(0xFF7C3AED), enabled = scanResult.similarImageGroups.isNotEmpty()) { section = CleanSection.SIMILAR_IMAGES }
                        CleanSuggestionCard("Large Files (${largeMb}MB+)", "${scanResult.largeFiles.size} files", formatFileSize(scanResult.largeFilesBytes), Color(0xFFD97706), enabled = scanResult.largeFiles.isNotEmpty()) { section = CleanSection.LARGE }
                        CleanSuggestionCard("Old Screenshots (${shotDays}d+)", "${scanResult.oldScreenshots.size} photos", formatFileSize(scanResult.oldScreenshotsBytes), Color(0xFF2563EB), enabled = scanResult.oldScreenshots.isNotEmpty()) { section = CleanSection.SCREENSHOTS }
                        CleanSuggestionCard("Sent & Forwarded Media", "${scanResult.sentMedia.size} items", formatFileSize(scanResult.sentMediaBytes), Color(0xFF059669), enabled = scanResult.sentMedia.isNotEmpty()) { section = CleanSection.SENT }
                        CleanSuggestionCard("Blurry / Low-res Photos", "${scanResult.blurryPhotos.size} photos (offline scan)", formatFileSize(scanResult.blurryPhotosBytes), Color(0xFF7C3AED), enabled = scanResult.blurryPhotos.isNotEmpty()) { section = CleanSection.BLURRY }
                        CleanSuggestionCard("Old APK Files", "${scanResult.oldApks.size} installers", formatFileSize(scanResult.oldApksBytes), Color(0xFF0284C7), enabled = scanResult.oldApks.isNotEmpty()) { section = CleanSection.APKS }
                        CleanSuggestionCard("Empty Folders", "${scanResult.emptyFolders.size} folders", "Safe remove", Color(0xFF475569), enabled = scanResult.emptyFolders.isNotEmpty()) { section = CleanSection.EMPTY_FOLDERS }
                    }
                }
            }

            // App-wise Storage Insights
            if (appGroups.any { it.id != "hidden_media" }) {
                item(key = "insights_header") {
                    Text("App Storage Insights", fontSize = 14.5.sp, fontWeight = FontWeight.Bold, color = colors.textPrimary, modifier = Modifier.padding(top = 4.dp))
                }
                val topApps = appGroups.filterNot { it.id == "hidden_media" }.sortedByDescending { it.totalSizeBytes }.take(8)
                val maxBytes = topApps.firstOrNull()?.totalSizeBytes?.coerceAtLeast(1L) ?: 1L
                item(key = "insights_card") {
                    Column(
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(colors.surface).border(1.dp, colors.border, RoundedCornerShape(16.dp)).padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        topApps.forEach { grp ->
                            val frac = (grp.totalSizeBytes.toFloat() / maxBytes.toFloat()).coerceIn(0.03f, 1f)
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("${grp.appName} (${grp.totalCount})", fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, color = colors.textPrimary)
                                    Text(grp.formattedSize, fontSize = 12.sp, color = colors.textSecondary)
                                }
                                Row(Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(999.dp)).background(colors.surfaceMuted)) {
                                    Box(Modifier.fillMaxHeight().weight(frac).background(Color(grp.accentHex)))
                                    if (frac < 1f) Spacer(Modifier.weight(1f - frac))
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    confirmEmptyFolder?.let { ef ->
        AlertDialog(
            onDismissRequest = { confirmEmptyFolder = null },
            title = { Text("Remove Empty Folder?", fontWeight = FontWeight.Bold) },
            text = { Text("Remove \"${ef.relativePath}\"? Only deleted if still completely empty.") },
            confirmButton = {
                Button(
                    onClick = {
                        confirmEmptyFolder = null
                        onDeleteEmptyFolder(ef)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = colors.danger),
                ) { Text("Remove", color = Color.White) }
            },
            dismissButton = { TextButton(onClick = { confirmEmptyFolder = null }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun CleanFileList(
    items: List<Pair<FileEntry, String>>,
    onOpenFile: (FileEntry) -> Unit,
    onTrashFile: (FileEntry) -> Unit,
    onTrashAll: (() -> Unit)?,
) {
    val colors = AppTheme.colors
    LazyColumn(contentPadding = PaddingValues(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (onTrashAll != null && items.isNotEmpty()) {
            item {
                Button(
                    onClick = onTrashAll,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = colors.danger),
                ) { Text("Move All (${items.size}) to 30-day Trash", color = Color.White, fontSize = 12.5.sp) }
            }
        }
        items(items, key = { it.first.key }) { (file, subtitle) ->
            Row(
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(colors.surface).border(1.dp, colors.border, RoundedCornerShape(12.dp)).clickable { onOpenFile(file) }.padding(11.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(AppIcons.forFileCategory(file.category), null, tint = fileCategoryColor(file.category), modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(file.name, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = colors.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(subtitle, fontSize = 11.sp, color = colors.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                IconButton(onClick = { onTrashFile(file) }, modifier = Modifier.size(36.dp)) {
                    Icon(AppIcons.Trash, "Move to Trash", tint = colors.danger, modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

@Composable
private fun CleanSuggestionCard(
    title: String,
    subtitle: String,
    badge: String,
    accent: Color,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val colors = AppTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(colors.surface).border(1.dp, colors.border, RoundedCornerShape(14.dp)).clickable(enabled = enabled, onClick = onClick).padding(13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(10.dp).clip(RoundedCornerShape(5.dp)).background(if (enabled) accent else colors.textMuted.copy(alpha = 0.4f)))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, color = if (enabled) colors.textPrimary else colors.textMuted)
            Text(subtitle, fontSize = 11.5.sp, color = colors.textSecondary)
        }
        Text(badge, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = if (enabled) accent else colors.textMuted)
        if (enabled) {
            Spacer(Modifier.width(4.dp))
            Icon(AppIcons.ChevronRight, null, tint = colors.textMuted, modifier = Modifier.size(16.dp))
        }
    }
}

@Composable
private fun CleanChip(label: String, selected: Boolean, onClick: () -> Unit) {
    val colors = AppTheme.colors
    Box(
        modifier = Modifier.clip(RoundedCornerShape(999.dp)).background(if (selected) colors.primarySoft else colors.surfaceMuted).border(1.dp, if (selected) colors.primary else colors.border, RoundedCornerShape(999.dp)).clickable(onClick = onClick).padding(horizontal = 10.dp, vertical = 5.dp),
    ) {
        Text(label, fontSize = 11.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium, color = if (selected) colors.primarySoftText else colors.textSecondary)
    }
}

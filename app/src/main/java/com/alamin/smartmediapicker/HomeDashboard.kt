package com.alamin.smartmediapicker

import android.graphics.Bitmap
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun HomeDashboard(
    stats: StorageStats,
    volumes: List<StorageVolumeInfo>,
    appGroups: List<AppMediaGroup>,
    totalFileCount: Int,
    starredCount: Int,
    trashCount: Int,
    safeVaultCount: Int,
    largeFileThresholdMb: Int,
    hasAllFilesAccess: Boolean,
    needsAllFilesPrompt: Boolean,
    watermarkConfig: WatermarkConfig,
    pinnedFolders: List<FolderEntry>,
    folderCustomizations: Map<String, FolderCustomization>,
    onGrantAllFilesAccess: () -> Unit,
    onToggleWatermark: (Boolean) -> Unit,
    onOpenWatermarkSheet: () -> Unit,
    onOpenAppMediaAll: () -> Unit,
    onOpenAppGroup: (AppMediaGroup) -> Unit,
    onOpenCategory: (FileCategory) -> Unit,
    onOpenStarred: () -> Unit,
    onOpenSafeFolder: () -> Unit,
    onOpenTrash: () -> Unit,
    onOpenLargeFiles: () -> Unit,
    onOpenRecentFiles: () -> Unit,
    onOpenClean: () -> Unit = {},
    onOpenFileSystemRoot: () -> Unit,
    onOpenAllFolders: () -> Unit,
    onOpenPinnedFolder: (FolderEntry) -> Unit,
    onUnpinFolder: (String) -> Unit,
) {
    val colors = AppTheme.colors
    val visibleAppGroups = appGroups.filterNot { it.id == "hidden_media" }
    val total = stats.totalBytes.coerceAtLeast(1L)
    val usedPct = ((stats.usedBytes.toDouble() / total.toDouble()) * 100.0).toInt().coerceIn(0, 100)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 10.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // --- Storage Overview Card ---
        item(key = "storage_card") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(colors.surface)
                    .border(1.dp, colors.border, RoundedCornerShape(18.dp))
                    .padding(16.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Internal Storage",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.textPrimary,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = if (stats.totalBytes > 0L) {
                                "${formatFileSize(stats.usedBytes)} used of ${formatFileSize(stats.totalBytes)} • ${formatFileSize(stats.freeBytes)} free"
                            } else {
                                "$totalFileCount indexed items"
                            },
                            fontSize = 12.sp,
                            color = colors.textSecondary,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(colors.primarySoft)
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                    ) {
                        Text("$usedPct%", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = colors.primarySoftText)
                    }
                }

                Spacer(Modifier.height(12.dp))

                val imgFrac = (stats.imagesBytes.toFloat() / total.toFloat()).coerceIn(0f, 1f)
                val vidFrac = (stats.videosBytes.toFloat() / total.toFloat()).coerceIn(0f, 1f)
                val audFrac = (stats.audioBytes.toFloat() / total.toFloat()).coerceIn(0f, 1f)
                val docFrac = ((stats.docsBytes + stats.archivesBytes + stats.apksBytes).toFloat() / total.toFloat()).coerceIn(0f, 1f)
                val knownSum = (imgFrac + vidFrac + audFrac + docFrac).coerceAtMost(1f)
                val totalUsedFrac = (stats.usedBytes.toFloat() / total.toFloat()).coerceIn(knownSum, 1f)
                val otherUsedFrac = (totalUsedFrac - knownSum).coerceAtLeast(0f)

                Row(
                    modifier = Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(999.dp)).background(colors.surfaceMuted),
                ) {
                    if (imgFrac > 0.005f) Box(Modifier.fillMaxHeight().weight(imgFrac).background(Color(0xFF2563EB)))
                    if (vidFrac > 0.005f) Box(Modifier.fillMaxHeight().weight(vidFrac).background(Color(0xFFD97706)))
                    if (audFrac > 0.005f) Box(Modifier.fillMaxHeight().weight(audFrac).background(Color(0xFF7C3AED)))
                    if (docFrac > 0.005f) Box(Modifier.fillMaxHeight().weight(docFrac).background(Color(0xFF059669)))
                    if (otherUsedFrac > 0.005f) Box(Modifier.fillMaxHeight().weight(otherUsedFrac).background(colors.textMuted.copy(alpha = 0.45f)))
                    val freeFrac = (1f - totalUsedFrac).coerceAtLeast(0f)
                    if (freeFrac > 0.005f) Spacer(Modifier.weight(freeFrac))
                }

                Spacer(Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        modifier = Modifier.weight(1f).horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        LegendDot("Images", Color(0xFF2563EB))
                        LegendDot("Videos", Color(0xFFD97706))
                        LegendDot("Audio", Color(0xFF7C3AED))
                        LegendDot("Docs", Color(0xFF059669))
                    }
                    TextButton(
                        onClick = onOpenFileSystemRoot,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                    ) {
                        Text("Browse Tree", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = colors.primary)
                    }
                }
            }
        }

        // --- Removable Storage Devices (SD Card / USB OTG) ---
        val removableVolumes = volumes.filter { it.isRemovable }
        if (removableVolumes.isNotEmpty()) {
            item(key = "removable_vols") {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    removableVolumes.forEach { vol ->
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .background(colors.surface)
                                .border(1.dp, colors.border, RoundedCornerShape(14.dp))
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(AppIcons.SdCard, contentDescription = null, tint = colors.primary, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(8.dp))
                            Column {
                                Text(vol.label, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, color = colors.textPrimary)
                                Text("${formatFileSize(vol.freeBytes)} free of ${formatFileSize(vol.totalBytes)}", fontSize = 11.sp, color = colors.textSecondary)
                            }
                        }
                    }
                }
            }
        }

        // --- All Files Access Card ---
        if (needsAllFilesPrompt && !hasAllFilesAccess) {
            item(key = "all_files_banner") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(colors.warningBg)
                        .border(1.dp, colors.accentAmber.copy(alpha = 0.35f), RoundedCornerShape(16.dp))
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Unlock Full File Manager", fontSize = 13.5.sp, fontWeight = FontWeight.Bold, color = colors.warningText)
                        Spacer(Modifier.height(2.dp))
                        Text(
                            "Allow All Files Access for WhatsApp/Telegram folders, PDF/ZIP/APK ops, Rename/Copy/Move & Trash.",
                            fontSize = 11.5.sp,
                            color = colors.warningText,
                            lineHeight = 16.sp,
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Button(
                        onClick = onGrantAllFilesAccess,
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = colors.accentAmber),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    ) {
                        Text("Allow", fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = Color.White)
                    }
                }
            }
        }

        // --- Auto-Watermark Card ---
        item(key = "watermark_card") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(if (watermarkConfig.enabled) colors.activeGreenSoft else colors.surface)
                    .border(1.dp, if (watermarkConfig.enabled) colors.activeGreenBorder else colors.border, RoundedCornerShape(16.dp))
                    .clickable(onClick = onOpenWatermarkSheet)
                    .padding(horizontal = 14.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier.size(38.dp).clip(RoundedCornerShape(11.dp)).background(
                        if (watermarkConfig.enabled) colors.activeGreen.copy(alpha = 0.16f) else colors.surfaceMuted
                    ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(AppIcons.WatermarkStamp, contentDescription = null, tint = if (watermarkConfig.enabled) colors.activeGreen else colors.textSecondary, modifier = Modifier.size(20.dp))
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(if (watermarkConfig.enabled) "Auto-Watermark is ON" else "Auto-Watermark is OFF", fontSize = 13.5.sp, fontWeight = FontWeight.Bold, color = colors.textPrimary)
                    Text(
                        text = if (watermarkConfig.enabled) {
                            "${watermarkConfig.mode.label} • ${watermarkConfig.position.label}"
                        } else {
                            "Tap to customize text, logo & corner"
                        },
                        fontSize = 11.5.sp,
                        color = colors.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Switch(
                    checked = watermarkConfig.enabled,
                    onCheckedChange = onToggleWatermark,
                    modifier = Modifier.scale(0.84f),
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = colors.activeGreen,
                        uncheckedThumbColor = Color.White,
                        uncheckedTrackColor = Color(0xFF94A3B8),
                    ),
                )
            }
        }

        // --- App Media Strip ---
        if (visibleAppGroups.isNotEmpty()) {
            item(key = "app_media_header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("App Media", fontSize = 14.5.sp, fontWeight = FontWeight.Bold, color = colors.textPrimary)
                    TextButton(onClick = onOpenAppMediaAll, contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)) {
                        Text("See All (${visibleAppGroups.size})", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = colors.primary)
                    }
                }
            }
            item(key = "app_media_strip") {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    visibleAppGroups.take(10).forEach { group ->
                        AppQuickCard(group = group, onClick = { onOpenAppGroup(group) })
                    }
                }
            }
        }

        // --- Collections (Google Files style) ---
        item(key = "collections_header") {
            Text("Collections", fontSize = 14.5.sp, fontWeight = FontWeight.Bold, color = colors.textPrimary, modifier = Modifier.padding(top = 2.dp))
        }
        item(key = "collections_grid") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CategoryTile("Starred", starredCount, "Favorites", AppIcons.Star, Color(0xFFD97706), Modifier.weight(1f), onOpenStarred)
                    CategoryTile("Safe Folder", safeVaultCount, "PIN / Biometric", AppIcons.Lock, Color(0xFF4F46E5), Modifier.weight(1f), onOpenSafeFolder)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CategoryTile("Trash", trashCount, "30-day restore", AppIcons.Trash, Color(0xFFDC2626), Modifier.weight(1f), onOpenTrash)
                    CategoryTile("Large Files", -1, "${largeFileThresholdMb}MB+ finder", AppIcons.FilesIcon, Color(0xFFE11D48), Modifier.weight(1f), onOpenLargeFiles)
                }
            }
        }

        // --- Categories Grid ---
        item(key = "categories_header") {
            Text("Categories", fontSize = 14.5.sp, fontWeight = FontWeight.Bold, color = colors.textPrimary, modifier = Modifier.padding(top = 2.dp))
        }
        item(key = "categories_grid") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CategoryTile("Images", stats.imagesCount, formatFileSize(stats.imagesBytes), AppIcons.ImageIcon, Color(0xFF2563EB), Modifier.weight(1f)) { onOpenCategory(FileCategory.IMAGES) }
                    CategoryTile("Videos", stats.videosCount, formatFileSize(stats.videosBytes), AppIcons.VideoIcon, Color(0xFFD97706), Modifier.weight(1f)) { onOpenCategory(FileCategory.VIDEOS) }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CategoryTile("Audio", stats.audioCount, formatFileSize(stats.audioBytes), AppIcons.AudioNote, Color(0xFF7C3AED), Modifier.weight(1f)) { onOpenCategory(FileCategory.AUDIO) }
                    CategoryTile("Documents", stats.docsCount, formatFileSize(stats.docsBytes), AppIcons.Document, Color(0xFF059669), Modifier.weight(1f)) { onOpenCategory(FileCategory.DOCUMENTS) }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CategoryTile("Archives", stats.archivesCount, formatFileSize(stats.archivesBytes), AppIcons.ArchiveBox, Color(0xFF0284C7), Modifier.weight(1f)) { onOpenCategory(FileCategory.ARCHIVES) }
                    CategoryTile("APKs", stats.apksCount, formatFileSize(stats.apksBytes), AppIcons.PackageApk, Color(0xFFE11D48), Modifier.weight(1f)) { onOpenCategory(FileCategory.APKS) }
                }
            }
        }

        // --- Quick Explorer Shortcuts ---
        item(key = "smart_tools") {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SmartActionChip("All Folders", AppIcons.Folder, colors.primary, onOpenAllFolders)
                SmartActionChip("Clean Storage", AppIcons.Sparkles, Color(0xFF7C3AED), onOpenClean)
                SmartActionChip("File System Tree", AppIcons.ListView, colors.accentAmber, onOpenFileSystemRoot)
                SmartActionChip("Recent Files", AppIcons.Refresh, Color(0xFF059669), onOpenRecentFiles)
            }
        }

        // --- Pinned Folders ---
        if (pinnedFolders.isNotEmpty()) {
            item(key = "pinned_header") {
                Text("Pinned Folders", fontSize = 14.5.sp, fontWeight = FontWeight.Bold, color = colors.textPrimary, modifier = Modifier.padding(top = 2.dp))
            }
            items(pinnedFolders.size, key = { "pin_${pinnedFolders[it].id}" }) { idx ->
                val folder = pinnedFolders[idx]
                val custom = folderCustomizations[folder.id] ?: FolderCustomization()
                val context = LocalContext.current
                val thumbKey = "folder_${folder.id}_${folder.coverUri}"
                val coverThumb by produceState<Bitmap?>(initialValue = ThumbnailCache.get(thumbKey), thumbKey, custom.style) {
                    if (value == null && custom.style == FolderIconStyle.THUMBNAIL && folder.coverUri != null) {
                        value = ThumbnailCache.load(context, thumbKey, folder.coverUri, folder.coverIsVideo, 160)
                    }
                }
                val customThumb by produceState<Bitmap?>(null, custom.customImagePath, custom.style) {
                    value = if (custom.style == FolderIconStyle.CUSTOM_IMAGE && !custom.customImagePath.isNullOrBlank()) {
                        ThumbnailCache.loadLocalImage(custom.customImagePath, 160)
                    } else null
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(colors.surface)
                        .border(1.dp, colors.border, RoundedCornerShape(14.dp))
                        .clickable { onOpenPinnedFolder(folder) }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    FolderBadgePreview(customization = custom, coverBitmap = coverThumb, customBitmap = customThumb, sizeDp = 42)
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(folder.name, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, color = colors.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("${folder.relativePath.ifBlank { "Internal Storage" }} • ${folder.itemCount} items", fontSize = 11.5.sp, color = colors.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    TextButton(onClick = { onUnpinFolder(folder.id) }) {
                        Text("Unpin", fontSize = 11.5.sp, color = colors.textMuted)
                    }
                }
            }
        }
    }
}

@Composable
private fun AppQuickCard(group: AppMediaGroup, onClick: () -> Unit) {
    val colors = AppTheme.colors
    val context = LocalContext.current
    val icon by produceState<Bitmap?>(null, group.packageName) {
        value = AppMediaRepository.loadAppIcon(context, group.packageName)
    }
    val accent = Color(group.accentHex)

    Column(
        modifier = Modifier
            .width(88.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(colors.surface)
            .border(1.dp, colors.border, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp, horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier.size(38.dp).clip(RoundedCornerShape(11.dp)).background(accent.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center,
        ) {
            if (icon != null) {
                Image(bitmap = icon!!.asImageBitmap(), contentDescription = group.appName, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(11.dp)))
            } else {
                Text(group.appName.take(2).uppercase(), color = accent, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(group.appName, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = colors.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text("${group.totalCount}", fontSize = 10.sp, color = colors.textMuted)
    }
}

@Composable
private fun LegendDot(label: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(8.dp).clip(CircleShape).background(color))
        Spacer(Modifier.width(4.dp))
        Text(label, fontSize = 11.sp, color = AppTheme.colors.textSecondary)
    }
}

@Composable
private fun CategoryTile(
    title: String,
    count: Int,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val colors = AppTheme.colors
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(colors.surface)
            .border(1.dp, colors.border, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier.size(38.dp).clip(RoundedCornerShape(11.dp)).background(accent.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(19.dp))
        }
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = colors.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                text = if (count >= 0) "$count • $subtitle" else subtitle,
                fontSize = 11.sp,
                color = colors.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun SmartActionChip(label: String, icon: ImageVector, accent: Color, onClick: () -> Unit) {
    val colors = AppTheme.colors
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(colors.surface)
            .border(1.dp, colors.border, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(6.dp))
        Text(label, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, color = colors.textPrimary)
    }
}

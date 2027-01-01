package com.alamin.smartmediapicker

import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

@Composable
fun AppMediaScreen(
    groups: List<AppMediaGroup>,
    isLoading: Boolean,
    isScanningHiddenMedia: Boolean,
    searchQuery: String,
    selectedApp: AppMediaGroup?,
    hasAllFilesAccess: Boolean,
    safUris: Set<String>,
    selectedKeys: List<String>,
    fileLayoutMode: ItemLayoutMode,
    mediaItemSize: MediaItemSize,
    fileSortOrder: FileSortOrder,
    watermarkEnabled: Boolean,
    starredPaths: Set<String>,
    colorLabels: Map<String, ColorLabel>,
    showExtensions: Boolean,
    isPickerMode: Boolean = false,
    onSelectApp: (AppMediaGroup?) -> Unit,
    onAddSafFolder: () -> Unit,
    onScanHiddenMedia: () -> Unit,
    onOpenTeleDrive: () -> Unit,
    onOpenSafTree: (Uri) -> Unit,
    onGrantAllFilesAccess: () -> Unit,
    onFileClick: (FileEntry) -> Unit,
    onFileLongClick: (FileEntry) -> Unit,
    onToggleCheck: (FileEntry) -> Unit,
    onShowDetails: (FileEntry) -> Unit,
    onToggleFileLayout: () -> Unit,
    onMediaItemSizeChange: (MediaItemSize) -> Unit,
    onToggleWatermark: () -> Unit,
    onOpenWatermarkSettings: () -> Unit,
    onFileSortChange: (FileSortOrder) -> Unit,
    onMessage: (String) -> Unit = {},
) {
    val colors = AppTheme.colors
    var subFilter by remember(selectedApp?.id) { mutableStateOf(AppMediaSubFilter.ALL) }
    var showSortMenu by remember { mutableStateOf(false) }
    var showInstalledApks by remember { mutableStateOf(false) }

    if (selectedApp == null) {
        Column(modifier = Modifier.fillMaxSize()) {
            if (!isPickerMode) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(colors.surface)
                        .padding(horizontal = 14.dp, vertical = 6.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(colors.surfaceMuted)
                            .padding(3.dp),
                    ) {
                        val tabs = listOf(false to "Media Folders", true to "Installed APKs")
                        tabs.forEach { (isApkTab, label) ->
                            val selected = showInstalledApks == isApkTab
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(9.dp))
                                    .background(if (selected) colors.surface else Color.Transparent)
                                    .clickable { showInstalledApks = isApkTab }
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = label,
                                    fontSize = 12.5.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (selected) colors.primary else colors.textSecondary,
                                )
                            }
                        }
                    }
                }
            }

            if (showInstalledApks && !isPickerMode) {
                androidx.activity.compose.BackHandler { showInstalledApks = false }
                InstalledAppsScreen(
                    searchQuery = searchQuery,
                    onMessage = onMessage,
                )
                return
            }

            val visibleGroups = remember(groups, searchQuery) {
                val q = searchQuery.trim().lowercase()
                if (q.isEmpty()) groups
                else groups.filter { g ->
                    g.appName.lowercase().contains(q) || (g.packageName?.lowercase()?.contains(q) == true)
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 8.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
            item(key = "app_header_note") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(colors.surface)
                        .border(1.dp, colors.border, RoundedCornerShape(14.dp))
                        .padding(12.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(AppIcons.AppsGrid, contentDescription = null, tint = colors.primary, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "App Media Hub (${visibleGroups.size} collections)",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.textPrimary,
                            modifier = Modifier.weight(1f),
                        )
                        OutlinedButton(
                            onClick = onAddSafFolder,
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        ) {
                            Text("+ Cloud / Folder", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = if (hasAllFilesAccess) {
                            "Auto-detects WhatsApp, WA Business, Telegram, Facebook, Messenger, Instagram, TikTok & Android/media folders. Note: Android 11–16 blocks Android/data/ directly."
                        } else {
                            "Enable All Files Access on Home to unlock WhatsApp Sent, Voice Notes, Stickers & Statuses inside Android/media/."
                        },
                        fontSize = 11.5.sp,
                        color = colors.textSecondary,
                        lineHeight = 16.sp,
                    )
                    Text(
                        "Cloud sources appear here when their installed app provides folders to Android's picker.",
                        fontSize = 10.5.sp,
                        color = colors.textMuted,
                    )
                    if (!hasAllFilesAccess) {
                        TextButton(
                            onClick = onGrantAllFilesAccess,
                            contentPadding = PaddingValues(horizontal = 0.dp, vertical = 2.dp),
                        ) {
                            Text("Grant All Files Access →", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = colors.primary)
                        }
                    }
                    if (!isPickerMode) {
                        TextButton(
                            onClick = onOpenTeleDrive,
                            contentPadding = PaddingValues(horizontal = 0.dp, vertical = 2.dp),
                        ) {
                            Text("Open TeleDrive to set up folder backups →", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = colors.primary)
                        }
                        TextButton(
                            onClick = if (hasAllFilesAccess) onScanHiddenMedia else onGrantAllFilesAccess,
                            enabled = !isScanningHiddenMedia,
                            contentPadding = PaddingValues(horizontal = 0.dp, vertical = 2.dp),
                        ) {
                            if (isScanningHiddenMedia) {
                                CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp, color = colors.primary)
                                Spacer(Modifier.width(7.dp))
                            }
                            Text(
                                text = when {
                                    isScanningHiddenMedia -> "Scanning hidden media…"
                                    hasAllFilesAccess -> "Scan dot folders and .nomedia media →"
                                    else -> "Allow access to scan hidden media →"
                                },
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = colors.primary,
                            )
                        }
                    }
                }
            }

            if (safUris.isNotEmpty()) {
                item(key = "saf_links") {
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        safUris.forEach { raw ->
                            val uri = Uri.parse(raw)
                            val label = uri.lastPathSegment?.substringAfterLast(':')?.substringAfterLast('/') ?: "Custom Folder"
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(colors.primarySoft)
                                    .clickable { onOpenSafTree(uri) }
                                    .padding(horizontal = 10.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(AppIcons.Folder, contentDescription = null, tint = colors.primary, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(5.dp))
                                Text("SAF: $label", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = colors.primarySoftText)
                            }
                        }
                    }
                }
            }

            if (isLoading && visibleGroups.isEmpty()) {
                item(key = "apps_loading") {
                    Box(Modifier.fillMaxWidth().padding(48.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = colors.primary)
                    }
                }
            } else if (visibleGroups.isEmpty()) {
                item(key = "apps_empty") {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Icon(AppIcons.AppsGrid, contentDescription = null, tint = colors.textMuted, modifier = Modifier.size(40.dp))
                        Spacer(Modifier.height(10.dp))
                        Text("No app media folders found", fontWeight = FontWeight.Bold, color = colors.textPrimary)
                        Text("Install apps or tap + SAF Folder to add one", fontSize = 12.5.sp, color = colors.textSecondary, textAlign = TextAlign.Center)
                    }
                }
            } else {
                items(visibleGroups, key = { it.id }) { group ->
                    AppMediaGroupCard(group = group, onClick = { onSelectApp(group) })
                }
            }
        }
        }
    } else {
        // Inside selected app
        var filteredFiles by remember(selectedApp.id) { mutableStateOf(selectedApp.files) }
        LaunchedEffect(selectedApp.files, subFilter, searchQuery, fileSortOrder) {
            if (searchQuery.isNotBlank()) delay(70L)
            filteredFiles = withContext(Dispatchers.Default) {
                val sub = AppMediaRepository.filterAppFiles(selectedApp.files, subFilter)
                val tokens = searchQuery.trim().lowercase().split(' ').filter { it.isNotEmpty() }
                val searched = if (tokens.isEmpty()) sub else sub.filter { file ->
                    tokens.all { file.searchIndex.contains(it) }
                }
                MediaRepository.sortFiles(searched, fileSortOrder)
            }
        }
        val selectionOrder = remember(selectedKeys) {
            selectedKeys.withIndex().associate { it.value to it.index }
        }

        Column(modifier = Modifier.fillMaxSize()) {
            // App breadcrumb + controls
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.surface)
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onSelectApp(null) }
                            .padding(end = 8.dp, top = 4.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(AppIcons.ArrowBack, contentDescription = "All Apps", tint = colors.primary, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Apps", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = colors.primary)
                    }
                    Text(
                        text = "/ ${selectedApp.appName} (${filteredFiles.size})",
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    QuickWmChipCompact(
                        enabled = watermarkEnabled,
                        onToggle = onToggleWatermark,
                        onLongPress = onOpenWatermarkSettings,
                    )
                    Spacer(Modifier.width(6.dp))
                    MediaItemSizeControl(mediaItemSize, onMediaItemSizeChange)
                    Spacer(Modifier.width(6.dp))
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(colors.surfaceMuted)
                            .clickable(onClick = onToggleFileLayout),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = if (fileLayoutMode == ItemLayoutMode.GRID) AppIcons.ListView else AppIcons.GridView,
                            contentDescription = "Toggle layout",
                            tint = colors.textPrimary,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }

                // Sub-filter chips (Images, Videos, Audio, Docs, Sent, Statuses, Stickers/GIF)
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AppMediaSubFilter.entries.forEach { sf ->
                        val count = when (sf) {
                            AppMediaSubFilter.ALL -> selectedApp.totalCount
                            AppMediaSubFilter.IMAGES -> selectedApp.imageCount
                            AppMediaSubFilter.VIDEOS -> selectedApp.videoCount
                            AppMediaSubFilter.AUDIO -> selectedApp.audioCount
                            AppMediaSubFilter.DOCUMENTS -> selectedApp.docCount
                            AppMediaSubFilter.SENT -> selectedApp.sentCount
                            AppMediaSubFilter.STATUSES -> selectedApp.statusCount
                            AppMediaSubFilter.STICKERS_GIFS -> -1
                        }
                        if (count == 0 && sf != AppMediaSubFilter.ALL) return@forEach
                        val selected = subFilter == sf
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(if (selected) colors.primarySoft else colors.surfaceMuted)
                                .border(
                                    1.dp,
                                    if (selected) colors.primary else colors.border,
                                    RoundedCornerShape(999.dp),
                                )
                                .clickable { subFilter = sf }
                                .padding(horizontal = 11.dp, vertical = 6.dp),
                        ) {
                            val label = if (count > 0 && sf != AppMediaSubFilter.ALL) "${sf.label} ($count)" else sf.label
                            Text(
                                text = label,
                                fontSize = 11.5.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = if (selected) colors.primarySoftText else colors.textSecondary,
                            )
                        }
                    }

                    // Sort pill
                    Box {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(colors.surfaceMuted)
                                .border(1.dp, colors.border, RoundedCornerShape(999.dp))
                                .clickable { showSortMenu = true }
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(AppIcons.Sort, contentDescription = null, tint = colors.accentAmber, modifier = Modifier.size(13.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(fileSortOrder.label, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = colors.textPrimary)
                        }
                        androidx.compose.material3.DropdownMenu(
                            expanded = showSortMenu,
                            onDismissRequest = { showSortMenu = false },
                        ) {
                            FileSortOrder.entries.forEach { order ->
                                androidx.compose.material3.DropdownMenuItem(
                                    text = { Text(order.label, fontWeight = if (order == fileSortOrder) FontWeight.Bold else FontWeight.Normal) },
                                    onClick = {
                                        onFileSortChange(order)
                                        showSortMenu = false
                                    },
                                )
                            }
                        }
                    }
                }
            }

            // Files grid/list
            if (filteredFiles.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("No files in this section", color = colors.textSecondary)
                }
            } else if (fileLayoutMode == ItemLayoutMode.LIST) {
                LazyColumn(
                    contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 8.dp, bottom = if (selectedKeys.isNotEmpty()) 96.dp else 16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(filteredFiles, key = { it.key }) { item ->
                        val idx = selectionOrder[item.key] ?: -1
                        SharedFileListRow(
                            item = item,
                            selectionNumber = if (idx >= 0) idx + 1 else null,
                            showWatermarkBadge = idx >= 0 && watermarkEnabled && item.isImage,
                            isStarred = item.absolutePath in starredPaths,
                            colorLabel = colorLabels[item.absolutePath] ?: ColorLabel.NONE,
                            showExtensions = showExtensions,
                            onClick = { onFileClick(item) },
                            onLongClick = { onFileLongClick(item) },
                            onToggleCheck = { onToggleCheck(item) },
                            onShowDetails = { onShowDetails(item) },
                            itemSize = mediaItemSize,
                        )
                    }
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(mediaItemSize.gridMinWidthDp.dp),
                    contentPadding = PaddingValues(start = 10.dp, end = 10.dp, top = 10.dp, bottom = if (selectedKeys.isNotEmpty()) 96.dp else 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(filteredFiles, key = { it.key }) { item ->
                        val idx = selectionOrder[item.key] ?: -1
                        SharedFileGridTile(
                            item = item,
                            selectionNumber = if (idx >= 0) idx + 1 else null,
                            showWatermarkBadge = idx >= 0 && watermarkEnabled && item.isImage,
                            isStarred = item.absolutePath in starredPaths,
                            colorLabel = colorLabels[item.absolutePath] ?: ColorLabel.NONE,
                            showExtensions = showExtensions,
                            onClick = { onFileClick(item) },
                            onLongClick = { onFileLongClick(item) },
                            onToggleCheck = { onToggleCheck(item) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AppMediaGroupCard(
    group: AppMediaGroup,
    onClick: () -> Unit,
) {
    val colors = AppTheme.colors
    val context = LocalContext.current
    val appIcon by produceState<Bitmap?>(null, group.packageName) {
        value = AppMediaRepository.loadAppIcon(context, group.packageName)
    }
    val accent = Color(group.accentHex)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(colors.surface)
            .border(1.dp, colors.border, RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(RoundedCornerShape(13.dp))
                .background(accent.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center,
        ) {
            if (appIcon != null) {
                Image(
                    bitmap = appIcon!!.asImageBitmap(),
                    contentDescription = group.appName,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(13.dp)),
                )
            } else {
                Text(
                    text = group.appName.take(2).uppercase(),
                    color = accent,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }

        Spacer(Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = group.appName,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(colors.surfaceMuted)
                        .padding(horizontal = 8.dp, vertical = 2.dp),
                ) {
                    Text(
                        text = group.formattedSize,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.textSecondary,
                    )
                }
            }
            Spacer(Modifier.height(3.dp))
            val statsLine = buildList {
                add("${group.totalCount} files")
                if (group.imageCount > 0) add("${group.imageCount} img")
                if (group.videoCount > 0) add("${group.videoCount} vid")
                if (group.audioCount > 0) add("${group.audioCount} aud")
                if (group.sentCount > 0) add("${group.sentCount} sent")
                if (group.statusCount > 0) add("${group.statusCount} status")
            }.joinToString(" • ")
            Text(
                text = statsLine,
                fontSize = 11.5.sp,
                color = colors.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        Icon(AppIcons.ChevronRight, contentDescription = null, tint = colors.textMuted, modifier = Modifier.size(18.dp))
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun QuickWmChipCompact(
    enabled: Boolean,
    onToggle: () -> Unit,
    onLongPress: () -> Unit,
) {
    val colors = AppTheme.colors
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(if (enabled) colors.activeGreenSoft else colors.surfaceMuted)
            .border(1.dp, if (enabled) colors.activeGreenBorder else colors.border, RoundedCornerShape(999.dp))
            .combinedClickable(onClick = onToggle, onLongClick = onLongPress)
            .padding(horizontal = 9.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(AppIcons.WatermarkStamp, contentDescription = null, tint = if (enabled) colors.activeGreen else colors.textMuted, modifier = Modifier.size(13.dp))
        Spacer(Modifier.width(3.dp))
        Text(
            text = if (enabled) "WM" else "OFF",
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = if (enabled) colors.activeGreen else colors.textSecondary,
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SharedFileGridTile(
    item: FileEntry,
    selectionNumber: Int?,
    showWatermarkBadge: Boolean,
    isStarred: Boolean,
    colorLabel: ColorLabel,
    showExtensions: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onToggleCheck: () -> Unit,
) {
    val colors = AppTheme.colors
    val context = LocalContext.current
    val thumb by produceState<Bitmap?>(initialValue = ThumbnailCache.get(item.key), item.key) {
        if (value == null && item.isMedia) {
            value = ThumbnailCache.load(context, item.key, item.uri, item.isVideo, 220)
        }
    }
    val isSelected = selectionNumber != null
    val catColor = fileCategoryColor(item.category)
    val displayName = if (showExtensions || item.extension.isBlank()) item.name else item.name.substringBeforeLast('.')

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(1f)
            .clip(RoundedCornerShape(12.dp))
            .background(if (item.isMedia) colors.tilePlaceholder else colors.surface)
            .border(
                width = if (isSelected) 2.5.dp else if (item.isMedia) 0.dp else 1.dp,
                color = if (isSelected) colors.primary else if (item.isMedia) Color.Transparent else colors.border,
                shape = RoundedCornerShape(12.dp),
            )
            .combinedClickable(onClick = onClick, onLongClick = onLongClick),
    ) {
        if (thumb != null) {
            Image(
                bitmap = thumb!!.asImageBitmap(),
                contentDescription = item.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else if (!item.isMedia) {
            Column(
                modifier = Modifier.fillMaxSize().padding(8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Box(
                    modifier = Modifier.size(38.dp).clip(RoundedCornerShape(10.dp)).background(catColor.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(AppIcons.forFileCategory(item.category), contentDescription = null, tint = catColor, modifier = Modifier.size(20.dp))
                }
                Spacer(Modifier.height(6.dp))
                Text(displayName, fontSize = 10.5.sp, color = colors.textPrimary, maxLines = 2, lineHeight = 13.sp, textAlign = TextAlign.Center, overflow = TextOverflow.Ellipsis)
            }
        }

        if (isSelected) Box(Modifier.fillMaxSize().background(colors.primary.copy(alpha = 0.22f)))

        // Top-left star / color tag dot
        if (isStarred || colorLabel != ColorLabel.NONE) {
            Row(
                modifier = Modifier.align(Alignment.TopStart).padding(5.dp),
                horizontalArrangement = Arrangement.spacedBy(3.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (isStarred) {
                    Box(
                        modifier = Modifier.size(20.dp).clip(CircleShape).background(Color(0xB80F172A)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(AppIcons.Star, contentDescription = "Starred", tint = Color(0xFFFBBF24), modifier = Modifier.size(12.dp))
                    }
                }
                if (colorLabel != ColorLabel.NONE) {
                    Box(
                        modifier = Modifier.size(11.dp).clip(CircleShape).background(Color(colorLabel.hex)).border(1.dp, Color.White, CircleShape),
                    )
                }
            }
        }

        // Top-right check
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(5.dp)
                .size(22.dp)
                .clip(CircleShape)
                .background(if (isSelected) colors.primary else Color(0x660F172A))
                .border(1.5.dp, Color.White, CircleShape)
                .clickable(onClick = onToggleCheck),
            contentAlignment = Alignment.Center,
        ) {
            if (isSelected) Text(selectionNumber.toString(), color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }

        if (item.isVideo && item.formattedDuration.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(5.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color(0xCC0F172A))
                    .padding(horizontal = 6.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(AppIcons.Play, contentDescription = null, tint = Color.White, modifier = Modifier.size(10.dp))
                Spacer(Modifier.width(3.dp))
                Text(item.formattedDuration, color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Medium)
            }
        }

        if (showWatermarkBadge) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(5.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(colors.activeGreen)
                    .padding(horizontal = 5.dp, vertical = 2.dp),
            ) {
                Text("WM", color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SharedFileListRow(
    item: FileEntry,
    selectionNumber: Int?,
    showWatermarkBadge: Boolean,
    isStarred: Boolean,
    colorLabel: ColorLabel,
    showExtensions: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onToggleCheck: () -> Unit,
    onShowDetails: () -> Unit,
    itemSize: MediaItemSize = MediaItemSize.MEDIUM,
) {
    val colors = AppTheme.colors
    val context = LocalContext.current
    val thumb by produceState<Bitmap?>(initialValue = ThumbnailCache.get(item.key), item.key) {
        if (value == null && item.isMedia) {
            value = ThumbnailCache.load(context, item.key, item.uri, item.isVideo, 180)
        }
    }
    val isSelected = selectionNumber != null
    val catColor = fileCategoryColor(item.category)
    val displayName = if (showExtensions || item.extension.isBlank()) item.name else item.name.substringBeforeLast('.')
    val thumbnailSize = itemSize.listThumbnailDp.dp

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(if (isSelected) colors.primarySoft.copy(alpha = 0.45f) else colors.surface)
            .border(
                width = if (isSelected) 1.5.dp else 1.dp,
                color = if (isSelected) colors.primary else colors.border,
                shape = RoundedCornerShape(14.dp),
            )
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(horizontal = 10.dp, vertical = itemSize.listVerticalPaddingDp.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(thumbnailSize)
                .clip(RoundedCornerShape(10.dp))
                .background(if (thumb != null) colors.tilePlaceholder else catColor.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center,
        ) {
            if (thumb != null) {
                Image(bitmap = thumb!!.asImageBitmap(), contentDescription = item.name, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            } else {
                Icon(AppIcons.forFileCategory(item.category), contentDescription = null, tint = catColor, modifier = Modifier.size(22.dp))
            }
            if (item.isVideo) {
                Box(Modifier.size(20.dp).clip(CircleShape).background(Color(0xB30F172A)), contentAlignment = Alignment.Center) {
                    Icon(AppIcons.Play, contentDescription = null, tint = Color.White, modifier = Modifier.size(11.dp))
                }
            }
        }

        Spacer(Modifier.width(11.dp))

        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (colorLabel != ColorLabel.NONE) {
                    Box(Modifier.size(8.dp).clip(CircleShape).background(Color(colorLabel.hex)))
                    Spacer(Modifier.width(5.dp))
                }
                Text(
                    text = displayName,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (isStarred) {
                    Spacer(Modifier.width(4.dp))
                    Icon(AppIcons.Star, contentDescription = "Starred", tint = Color(0xFFD97706), modifier = Modifier.size(13.dp))
                }
                if (showWatermarkBadge) {
                    Spacer(Modifier.width(5.dp))
                    Box(Modifier.clip(RoundedCornerShape(4.dp)).background(colors.activeGreen).padding(horizontal = 4.dp, vertical = 1.dp)) {
                        Text("WM", color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
            Spacer(Modifier.height(2.dp))
            val meta = buildString {
                append(item.relativePath.ifBlank { item.folderName })
                append(" • ${item.formattedSize}")
                if (item.isVideo && item.formattedDuration.isNotEmpty()) append(" • ${item.formattedDuration}")
                if (item.formattedDate.isNotEmpty()) append(" • ${item.formattedDate}")
            }
            Text(meta, fontSize = 11.5.sp, color = colors.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }

        Box(
            modifier = Modifier.size(34.dp).clip(CircleShape).clickable(onClick = onShowDetails),
            contentAlignment = Alignment.Center,
        ) {
            Icon(AppIcons.MoreVert, contentDescription = "Options", tint = colors.textMuted, modifier = Modifier.size(18.dp))
        }

        Box(
            modifier = Modifier
                .size(26.dp)
                .clip(CircleShape)
                .background(if (isSelected) colors.primary else colors.surfaceMuted)
                .border(1.5.dp, if (isSelected) colors.primary else colors.border, CircleShape)
                .clickable(onClick = onToggleCheck),
            contentAlignment = Alignment.Center,
        ) {
            if (isSelected) Text(selectionNumber.toString(), color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }
    }
}

fun fileCategoryColor(cat: FileCategory): Color = when (cat) {
    FileCategory.IMAGES -> Color(0xFF2563EB)
    FileCategory.VIDEOS -> Color(0xFFD97706)
    FileCategory.AUDIO -> Color(0xFF7C3AED)
    FileCategory.DOCUMENTS -> Color(0xFF059669)
    FileCategory.ARCHIVES -> Color(0xFF0284C7)
    FileCategory.APKS -> Color(0xFFE11D48)
    FileCategory.ALL, FileCategory.OTHER -> Color(0xFF475569)
}

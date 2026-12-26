package com.alamin.smartmediapicker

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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun SettingsScreen(
    themeMode: AppThemeMode,
    defaultStartTab: AppNavTab,
    folderBrowseMode: FolderBrowseMode,
    folderSortOrder: FolderSortOrder,
    fileSortOrder: FileSortOrder,
    showHiddenFiles: Boolean,
    showFileExtensions: Boolean,
    showWhatsAppStatuses: Boolean,
    confirmBeforeTrash: Boolean,
    largeFileThresholdMb: Int,
    watermarkEnabled: Boolean,
    biometricEnabled: Boolean,
    biometricAvailable: Boolean,
    hasAllFilesAccess: Boolean,
    hasMediaPermission: Boolean,
    trashCount: Int,
    safUris: Set<String>,
    updateState: AppUpdateUiState,
    updateCallbacks: AppUpdateCallbacks,
    onBack: () -> Unit,
    onThemeModeChange: (AppThemeMode) -> Unit,
    onStartTabChange: (AppNavTab) -> Unit,
    onFolderBrowseModeChange: (FolderBrowseMode) -> Unit,
    onFolderSortChange: (FolderSortOrder) -> Unit,
    onFileSortChange: (FileSortOrder) -> Unit,
    onShowHiddenChange: (Boolean) -> Unit,
    onShowExtensionsChange: (Boolean) -> Unit,
    onShowStatusesChange: (Boolean) -> Unit,
    onConfirmTrashChange: (Boolean) -> Unit,
    onLargeThresholdChange: (Int) -> Unit,
    onToggleWatermark: (Boolean) -> Unit,
    onOpenWatermarkSheet: () -> Unit,
    onToggleBiometric: (Boolean) -> Unit,
    onOpenSafeFolder: () -> Unit,
    onResetPin: () -> Unit,
    onOpenTrash: () -> Unit,
    onRequestAllFilesAccess: () -> Unit,
    onRequestMediaPermission: () -> Unit,
    onAddSafFolder: () -> Unit,
    onRemoveSafUri: (String) -> Unit,
    onCacheCleared: (Long) -> Unit,
) {
    val colors = AppTheme.colors
    val context = LocalContext.current
    var cacheSizeBytes by remember { mutableStateOf(AppPrefs.measureAppCacheBytes(context)) }
    var confirmResetPin by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(colors.surface)
                .border(0.5.dp, colors.border)
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
                Icon(AppIcons.ArrowBack, contentDescription = "Back", tint = colors.textPrimary)
            }
            Column {
                Text("Settings", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = colors.textPrimary)
                Text("Google Files-style controls & preferences", fontSize = 11.5.sp, color = colors.textSecondary)
            }
        }

        LazyColumn(
            contentPadding = PaddingValues(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Appearance
            item {
                SettingsGroup("Appearance") {
                    Text("Theme Mode", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = colors.textPrimary)
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AppThemeMode.entries.forEach { m ->
                            ChoiceChip(m.label, themeMode == m) { onThemeModeChange(m) }
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Text("Default Start Tab", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = colors.textPrimary)
                    Spacer(Modifier.height(6.dp))
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AppNavTab.entries.forEach { t ->
                            ChoiceChip(t.label, defaultStartTab == t) { onStartTabChange(t) }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    SettingsSwitchRow(
                        title = "Show file extensions",
                        subtitle = "Display .jpg, .mp4, .pdf, .zip suffixes",
                        checked = showFileExtensions,
                        onCheckedChange = onShowExtensionsChange,
                    )
                }
            }

            // Browsing & Sorting
            item {
                SettingsGroup("Browsing & Sorting") {
                    Text("Default Folder View", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = colors.textPrimary)
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FolderBrowseMode.entries.forEach { m ->
                            ChoiceChip(m.label, folderBrowseMode == m) { onFolderBrowseModeChange(m) }
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Text("Default Folder Sort (${folderSortOrder.label})", fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, color = colors.textPrimary)
                    Spacer(Modifier.height(6.dp))
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FolderSortOrder.entries.forEach { o ->
                            ChoiceChip(o.label, folderSortOrder == o) { onFolderSortChange(o) }
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Text("Default File Sort (${fileSortOrder.label})", fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, color = colors.textPrimary)
                    Spacer(Modifier.height(6.dp))
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FileSortOrder.entries.forEach { o ->
                            ChoiceChip(o.label, fileSortOrder == o) { onFileSortChange(o) }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    SettingsSwitchRow(
                        title = "Show hidden files",
                        subtitle = "Display dotfiles and folders starting with '.'",
                        checked = showHiddenFiles,
                        onCheckedChange = onShowHiddenChange,
                    )
                    SettingsSwitchRow(
                        title = "Show WhatsApp .Statuses",
                        subtitle = "Include viewed status photos & videos in App Media",
                        checked = showWhatsAppStatuses,
                        onCheckedChange = onShowStatusesChange,
                    )
                }
            }

            // Auto-Watermark
            item {
                SettingsGroup("Auto-Watermark") {
                    SettingsSwitchRow(
                        title = "Auto-Watermark images on share/pick",
                        subtitle = "Original files stay untouched; applies only to sent copies",
                        checked = watermarkEnabled,
                        onCheckedChange = onToggleWatermark,
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(colors.surfaceMuted)
                            .clickable(onClick = onOpenWatermarkSheet)
                            .padding(horizontal = 12.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(AppIcons.Sliders, contentDescription = null, tint = colors.primary, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(10.dp))
                        Text("Customize text, logo, position & style", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = colors.textPrimary, modifier = Modifier.weight(1f))
                        Icon(AppIcons.ChevronRight, contentDescription = null, tint = colors.textMuted, modifier = Modifier.size(16.dp))
                    }
                }
            }

            // Trash & Clean Safety
            item {
                SettingsGroup("Trash & Clean Safety") {
                    SettingsSwitchRow(
                        title = "Confirm before moving to Trash",
                        subtitle = "Ask every time before temporary deletion",
                        checked = confirmBeforeTrash,
                        onCheckedChange = onConfirmTrashChange,
                    )
                    Spacer(Modifier.height(8.dp))
                    Text("Large Files threshold", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = colors.textPrimary)
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(10, 20, 50, 100).forEach { mb ->
                            ChoiceChip("${mb}MB+", largeFileThresholdMb == mb) { onLargeThresholdChange(mb) }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(colors.surfaceMuted)
                            .clickable(onClick = onOpenTrash)
                            .padding(horizontal = 12.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(AppIcons.Trash, contentDescription = null, tint = colors.danger, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Open Trash ($trashCount items)", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = colors.textPrimary)
                            Text("Items auto-delete permanently after 30 days", fontSize = 11.sp, color = colors.textSecondary)
                        }
                        Icon(AppIcons.ChevronRight, contentDescription = null, tint = colors.textMuted, modifier = Modifier.size(16.dp))
                    }
                }
            }

            // Safe Folder & Security
            item {
                SettingsGroup("Safe Folder & Security") {
                    SettingsSwitchRow(
                        title = "Fingerprint / Biometric unlock",
                        subtitle = if (biometricAvailable) "Use biometrics together with your PIN" else "No biometric enrolled on this device",
                        checked = biometricEnabled && biometricAvailable,
                        onCheckedChange = { if (biometricAvailable) onToggleBiometric(it) },
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = onOpenSafeFolder,
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = colors.primary),
                            modifier = Modifier.weight(1f),
                        ) { Text("Open Vault", fontSize = 13.sp) }
                        if (SafeFolderManager.hasPin(context)) {
                            TextButton(onClick = { confirmResetPin = true }) {
                                Text("Reset PIN", color = colors.danger, fontSize = 13.sp)
                            }
                        }
                    }
                }
            }

            // Storage, Permissions & Cache
            item {
                SettingsGroup("Storage & Permissions") {
                    PermissionRow("All Files Access", hasAllFilesAccess, onRequestAllFilesAccess)
                    Spacer(Modifier.height(8.dp))
                    PermissionRow("Media Permissions", hasMediaPermission, onRequestMediaPermission)
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text("Custom SAF Folders (${safUris.size})", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = colors.textPrimary)
                        TextButton(onClick = onAddSafFolder) { Text("+ Add Folder", fontSize = 12.5.sp) }
                    }
                    safUris.forEach { raw ->
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(AppIcons.Folder, contentDescription = null, tint = colors.primary, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(raw.substringAfterLast('/').take(40), fontSize = 12.sp, color = colors.textSecondary, modifier = Modifier.weight(1f))
                            TextButton(onClick = { onRemoveSafUri(raw) }) {
                                Text("Remove", color = colors.danger, fontSize = 11.5.sp)
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(colors.surfaceMuted)
                            .clickable {
                                val freed = AppPrefs.clearAppCache(context)
                                cacheSizeBytes = AppPrefs.measureAppCacheBytes(context)
                                onCacheCleared(freed)
                            }
                            .padding(horizontal = 12.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(AppIcons.Refresh, contentDescription = null, tint = colors.primary, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Clear App Cache", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = colors.textPrimary)
                            Text("Currently ${formatFileSize(cacheSizeBytes)} • Only clears app temp/thumbnails", fontSize = 11.sp, color = colors.textSecondary)
                        }
                    }
                }
            }

            // App Updates
            item {
                AppUpdatesSection(updateState = updateState, callbacks = updateCallbacks)
            }

            // About
            item {
                SettingsGroup("About") {
                    Text("Smart File Manager v${updateState.installedVersion}", fontSize = 13.5.sp, fontWeight = FontWeight.Bold, color = colors.textPrimary)
                    Spacer(Modifier.height(2.dp))
                    Text("Offline-first • Internet access is used only for app updates • No ads or trackers. App Media, Clean Storage Analyzer, Built-in Viewers (Images/Video/Audio/PDF/Text), Recent Timeline, Installed APK Backup/Share, Safe Folder, 30-day Trash, Separate Folder/File Sorting, ZIP Tools & Auto-Watermark.", fontSize = 12.sp, color = colors.textSecondary, lineHeight = 17.sp)
                }
            }
        }
    }

    if (confirmResetPin) {
        AlertDialog(
            onDismissRequest = { confirmResetPin = false },
            title = { Text("Reset Safe Folder PIN?", fontWeight = FontWeight.Bold) },
            text = { Text("This clears the current PIN so you can set a new one. Your vaulted files remain intact.") },
            confirmButton = {
                Button(
                    onClick = {
                        confirmResetPin = false
                        onResetPin()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = colors.danger),
                ) { Text("Reset PIN", color = Color.White) }
            },
            dismissButton = { TextButton(onClick = { confirmResetPin = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun AppUpdatesSection(
    updateState: AppUpdateUiState,
    callbacks: AppUpdateCallbacks,
) {
    val colors = AppTheme.colors
    val latestRelease = updateState.latestRelease
    val updateAvailable = updateState.updateAvailable
    var expandReleaseNotes by remember(latestRelease?.tagName) { mutableStateOf(false) }

    SettingsGroup("App Updates") {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    "Installed: v${updateState.installedVersion} (code ${updateState.installedVersionCode})",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.textPrimary,
                )
                Text(
                    "Source: GitHub Releases (HTTPS)",
                    fontSize = 11.sp,
                    color = colors.textMuted,
                )
            }
            if (latestRelease != null) {
                val (badgeText, badgeBg, badgeFg) = when (latestRelease.status) {
                    UpdateStatus.UPDATE_AVAILABLE -> Triple("Update Available", colors.activeGreenSoft, colors.activeGreen)
                    UpdateStatus.UP_TO_DATE -> Triple("Up to Date", colors.primarySoft, colors.primarySoftText)
                    UpdateStatus.INSTALLED_NEWER -> Triple("Newer Installed", colors.primarySoft, colors.primarySoftText)
                    UpdateStatus.NO_COMPATIBLE_APK -> Triple("Incompatible", colors.warningBg, colors.warningText)
                    UpdateStatus.CHECKSUM_MISSING -> Triple("No Checksum", colors.warningBg, colors.warningText)
                    UpdateStatus.UNKNOWN -> Triple("Unknown", colors.surfaceMuted, colors.textSecondary)
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(badgeBg)
                        .padding(horizontal = 9.dp, vertical = 4.dp),
                ) {
                    Text(badgeText, fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = badgeFg)
                }
            }
        }

        Spacer(Modifier.height(10.dp))
        Button(
            onClick = callbacks.onCheckForUpdates,
            enabled = !updateState.isChecking && !updateState.isDownloading && !updateState.isInstalling,
            modifier = Modifier.fillMaxWidth().height(46.dp),
            shape = RoundedCornerShape(10.dp),
        ) {
            if (updateState.isChecking) {
                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = Color.White)
                Spacer(Modifier.width(8.dp))
                Text("Checking GitHub Releases…", fontSize = 12.5.sp)
            } else {
                Text(
                    if (latestRelease == null) "Check for Updates" else "Check Again",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }

        if (latestRelease != null) {
            Spacer(Modifier.height(12.dp))
            val codeInfo = latestRelease.versionCode?.let { " (code $it)" }.orEmpty()
            Text(
                "${latestRelease.releaseName} • ${latestRelease.tagName}$codeInfo",
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = colors.textPrimary,
            )
            if (latestRelease.publishedAt.isNotBlank()) {
                Text("Published: ${latestRelease.publishedAt}", fontSize = 11.sp, color = colors.textMuted)
            }
            if (!latestRelease.assetName.isNullOrBlank()) {
                Spacer(Modifier.height(4.dp))
                val abiTag = latestRelease.selectedAbi ?: "universal / unlabeled"
                Text(
                    "APK: ${latestRelease.assetName} (${formatFileSize(latestRelease.assetSize)}, ABI: $abiTag)",
                    fontSize = 11.5.sp,
                    color = colors.textSecondary,
                )
                Text(
                    "Checksum: ${latestRelease.checksumSource.label}" +
                        if (latestRelease.sha256 != null) " (${latestRelease.sha256.take(12)}…)" else "",
                    fontSize = 11.5.sp,
                    color = if (latestRelease.sha256 != null) colors.activeGreen else colors.danger,
                )
            }

            Spacer(Modifier.height(10.dp))
            Text("What's New in ${latestRelease.tagName}", fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = colors.textPrimary)
            Spacer(Modifier.height(4.dp))
            val notesText = latestRelease.releaseNotes.ifBlank { "No release notes were added for this version." }
            val isLongNotes = notesText.length > 400
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = if (expandReleaseNotes) 380.dp else 150.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(colors.surfaceMuted)
                    .border(1.dp, colors.border, RoundedCornerShape(10.dp))
                    .verticalScroll(rememberScrollState())
                    .padding(10.dp),
            ) {
                Text(text = notesText, fontSize = 11.5.sp, color = colors.textSecondary, lineHeight = 16.sp)
            }
            if (isLongNotes) {
                TextButton(
                    onClick = { expandReleaseNotes = !expandReleaseNotes },
                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp),
                ) {
                    Text(if (expandReleaseNotes) "Show Less" else "Show More", fontSize = 11.5.sp)
                }
            }

            if (updateState.isDownloading) {
                Spacer(Modifier.height(10.dp))
                val progress = updateState.downloadProgress
                if (progress != null) {
                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(999.dp)),
                        color = colors.primary,
                        trackColor = colors.surfaceMuted,
                    )
                    Spacer(Modifier.height(4.dp))
                    val pct = (progress * 100).toInt().coerceIn(0, 100)
                    Text(
                        "Downloading: $pct% (${formatFileSize(updateState.downloadedBytes)} / ${formatFileSize(updateState.downloadTotalBytes)})",
                        fontSize = 11.5.sp,
                        color = colors.textSecondary,
                    )
                } else {
                    LinearProgressIndicator(
                        modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(999.dp)),
                        color = colors.primary,
                        trackColor = colors.surfaceMuted,
                    )
                }
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = callbacks.onCancelDownload,
                    modifier = Modifier.fillMaxWidth().height(44.dp),
                    shape = RoundedCornerShape(10.dp),
                ) {
                    Text("Cancel Download", color = colors.danger, fontSize = 12.5.sp)
                }
            } else if (updateAvailable) {
                Spacer(Modifier.height(10.dp))
                if (updateState.downloadedUpdateReady) {
                    if (updateState.needsUnknownSourcePermission) {
                        OutlinedButton(
                            onClick = callbacks.onOpenUnknownSourcesSettings,
                            enabled = !updateState.isInstalling,
                            modifier = Modifier.fillMaxWidth().height(44.dp),
                            shape = RoundedCornerShape(10.dp),
                        ) {
                            Text("Allow Unknown App Installs", fontSize = 12.5.sp)
                        }
                        Spacer(Modifier.height(8.dp))
                    }
                    Button(
                        onClick = callbacks.onInstallUpdate,
                        enabled = !updateState.isInstalling,
                        modifier = Modifier.fillMaxWidth().height(46.dp),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = colors.activeGreen),
                    ) {
                        if (updateState.isInstalling) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = Color.White)
                            Spacer(Modifier.width(8.dp))
                            Text("Preparing Installer…", fontSize = 12.5.sp, color = Color.White)
                        } else {
                            Text("Install Update", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
                        }
                    }
                } else {
                    Button(
                        onClick = callbacks.onDownloadUpdate,
                        enabled = latestRelease.canDownload && !updateState.isChecking,
                        modifier = Modifier.fillMaxWidth().height(46.dp),
                        shape = RoundedCornerShape(10.dp),
                    ) {
                        Text("Download & Verify APK", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }

        val statusMsg = updateState.statusMessage
        if (!statusMsg.isNullOrBlank()) {
            Spacer(Modifier.height(8.dp))
            val isErrorLike = statusMsg.contains("fail", ignoreCase = true) ||
                statusMsg.contains("mismatch", ignoreCase = true) ||
                statusMsg.contains("blocked", ignoreCase = true) ||
                statusMsg.contains("incompatible", ignoreCase = true) ||
                statusMsg.contains("could not", ignoreCase = true) ||
                statusMsg.contains("error", ignoreCase = true) ||
                statusMsg.contains("rate limit", ignoreCase = true)
            Text(
                statusMsg,
                fontSize = 11.5.sp,
                color = if (isErrorLike) colors.danger else colors.textSecondary,
                lineHeight = 15.sp,
            )
        }
        Spacer(Modifier.height(8.dp))
        Text(
            "Internet is used only when you check for updates or download an APK. Android's package installer performs the final package and signature compatibility check.",
            fontSize = 11.sp,
            color = colors.textMuted,
            lineHeight = 15.sp,
        )
    }
}

@Composable
private fun SettingsGroup(title: String, content: @Composable () -> Unit) {
    val colors = AppTheme.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(colors.surface)
            .border(1.dp, colors.border, RoundedCornerShape(16.dp))
            .padding(14.dp),
    ) {
        Text(title, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = colors.primary)
        Spacer(Modifier.height(10.dp))
        content()
    }
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val colors = AppTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = colors.textPrimary)
            Text(subtitle, fontSize = 11.5.sp, color = colors.textSecondary, lineHeight = 15.sp)
        }
        Spacer(Modifier.width(10.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = colors.primary,
            ),
        )
    }
}

@Composable
private fun PermissionRow(label: String, granted: Boolean, onRequest: () -> Unit) {
    val colors = AppTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(label, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = colors.textPrimary)
            Text(
                text = if (granted) "Granted" else "Not granted",
                fontSize = 11.5.sp,
                color = if (granted) colors.activeGreen else colors.accentAmber,
            )
        }
        if (!granted) {
            Button(
                onClick = onRequest,
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(containerColor = colors.accentAmber),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
            ) { Text("Allow", fontSize = 12.sp, color = Color.White) }
        }
    }
}

@Composable
private fun ChoiceChip(label: String, selected: Boolean, onClick: () -> Unit) {
    val colors = AppTheme.colors
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(if (selected) colors.primarySoft else colors.surfaceMuted)
            .border(1.dp, if (selected) colors.primary else colors.border, RoundedCornerShape(999.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp),
    ) {
        Text(
            text = label,
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) colors.primarySoftText else colors.textSecondary,
        )
    }
}

package com.alamin.smartmediapicker

import android.Manifest
import android.content.ClipData
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.core.view.WindowCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import java.io.File

class MainActivity : FragmentActivity() {
    private var allFiles by mutableStateOf<List<FileEntry>>(emptyList())
    private var allFolders by mutableStateOf<List<FolderEntry>>(emptyList())
    private var appMediaGroups by mutableStateOf<List<AppMediaGroup>>(emptyList())
    private var storageVolumes by mutableStateOf<List<StorageVolumeInfo>>(emptyList())
    private var storageStats by mutableStateOf(StorageStats())
    private var trashEntries by mutableStateOf<List<TrashEntry>>(emptyList())
    private var vaultEntries by mutableStateOf<List<SafeVaultEntry>>(emptyList())

    private var isLoading by mutableStateOf(false)
    private var hasPermission by mutableStateOf(false)
    private var isPartialAccess by mutableStateOf(false)
    private var hasAllFilesAccess by mutableStateOf(false)

    private var themeMode by mutableStateOf(AppThemeMode.SYSTEM)
    private var defaultStartTab by mutableStateOf(AppNavTab.HOME)
    private var folderBrowseMode by mutableStateOf(FolderBrowseMode.ALL_FOLDERS)
    private var folderLayoutMode by mutableStateOf(ItemLayoutMode.GRID)
    private var fileLayoutMode by mutableStateOf(ItemLayoutMode.GRID)
    private var folderSortOrder by mutableStateOf(FolderSortOrder.PATH_ASC)
    private var fileSortOrder by mutableStateOf(FileSortOrder.NEWEST)
    private var showHiddenFiles by mutableStateOf(false)
    private var showFileExtensions by mutableStateOf(true)
    private var showWhatsAppStatuses by mutableStateOf(true)
    private var confirmBeforeTrash by mutableStateOf(true)
    private var largeFileThresholdMb by mutableStateOf(20)
    private var biometricEnabled by mutableStateOf(false)

    private var pinnedPaths by mutableStateOf<Set<String>>(emptySet())
    private var starredPaths by mutableStateOf<Set<String>>(emptySet())
    private var colorLabels by mutableStateOf<Map<String, ColorLabel>>(emptyMap())
    private var savedSearches by mutableStateOf<List<String>>(emptyList())
    private var safTreeUris by mutableStateOf<Set<String>>(emptySet())
    private var folderCustomizations by mutableStateOf<Map<String, FolderCustomization>>(emptyMap())
    private var editingFolder by mutableStateOf<FolderEntry?>(null)
    private var pendingFolderCustomImageTarget by mutableStateOf<String?>(null)

    private var watermarkConfig by mutableStateOf(WatermarkConfig())
    private var processingMessage by mutableStateOf<String?>(null)
    private var statusError by mutableStateOf<String?>(null)

    private var installedAppVersion by mutableStateOf("1.4.1")
    private var latestReleaseInfo by mutableStateOf<GithubReleaseInfo?>(null)
    private var isCheckingForUpdates by mutableStateOf(false)
    private var isDownloadingUpdate by mutableStateOf(false)
    private var updateMessage by mutableStateOf<String?>(null)
    private var downloadedUpdateApkPath by mutableStateOf<String?>(null)

    private lateinit var pickerRequest: PickerRequest

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { _ -> refreshPermissionAndLoad() }

    private val logoPickerLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val savedPath = WatermarkPrefs.saveLogoFromUri(this, uri)
            if (savedPath != null) {
                updateWatermarkConfig(
                    watermarkConfig.copy(
                        logoPath = savedPath,
                        mode = if (watermarkConfig.mode == WatermarkMode.TEXT) WatermarkMode.BOTH else watermarkConfig.mode,
                    )
                )
            } else {
                statusError = "Could not read logo image. Please choose a PNG or JPG file."
            }
        }
    }

    private val folderImagePickerLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        val folderKey = pendingFolderCustomImageTarget
        pendingFolderCustomImageTarget = null
        if (uri != null && folderKey != null) {
            val savedPath = AppPrefs.saveFolderCustomImage(this, folderKey, uri)
            if (savedPath != null) {
                val prev = folderCustomizations[folderKey] ?: FolderCustomization()
                applyFolderCustomization(folderKey, prev.copy(style = FolderIconStyle.CUSTOM_IMAGE, customImagePath = savedPath))
            } else {
                statusError = "Could not load the selected folder image."
            }
        }
    }

    private val safTreeLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            runCatching {
                val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                contentResolver.takePersistableUriPermission(uri, flags)
            }.onFailure {
                runCatching {
                    contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
            }
            val next = safTreeUris + uri.toString()
            safTreeUris = next
            AppPrefs.saveSafTreeUris(this, next)
            toast("Folder added to App Media")
        }
    }

    private val vaultFilePickerLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val name = queryDisplayName(uri) ?: "vault_file_${System.currentTimeMillis()}"
            val mime = contentResolver.getType(uri) ?: "*/*"
            val fake = FileEntry(
                id = -1L, uri = uri, name = name,
                extension = name.substringAfterLast('.', ""),
                folderId = "", folderName = "", relativePath = "", absolutePath = "",
                mimeType = mime, category = FileCategory.OTHER, durationMs = 0L,
                dateModifiedSec = 0L, sizeBytes = 0L, formattedDate = "",
                formattedSize = "", formattedDuration = "", searchIndex = "",
            )
            lifecycleScope.launch {
                SafeFolderManager.addCopyToVault(this@MainActivity, fake)
                    .onSuccess {
                        vaultEntries = SafeFolderManager.loadEntries(this@MainActivity)
                        toast("Private copy added to Safe Folder")
                    }
                    .onFailure { statusError = it.message ?: "Could not add file to Safe Folder." }
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        pickerRequest = parsePickerRequest(intent)
        loadAllPreferences()
        installedAppVersion = runCatching {
            packageManager.getPackageInfo(packageName, 0).versionName ?: installedAppVersion
        }.getOrDefault(installedAppVersion)
        updatePermissionState()

        // Auto-purge items inside our Trash bin that expired (>30 days old)
        lifecycleScope.launch {
            val purged = TrashManager.purgeExpired(this@MainActivity)
            trashEntries = TrashManager.loadEntries(this@MainActivity)
            vaultEntries = SafeFolderManager.loadEntries(this@MainActivity)
            if (purged > 0) {
                toast("$purged expired Trash item(s) cleaned up")
            }
        }

        setContent {
            val systemDark = isSystemInDarkTheme()
            val isDark = when (themeMode) {
                AppThemeMode.SYSTEM -> systemDark
                AppThemeMode.LIGHT -> false
                AppThemeMode.DARK -> true
            }

            SmartMediaPickerTheme(themeMode = themeMode) {
                val colors = AppTheme.colors
                @Suppress("DEPRECATION")
                SideEffect {
                    window.statusBarColor = colors.surface.toArgb()
                    window.navigationBarColor = colors.surface.toArgb()
                    val controller = WindowCompat.getInsetsController(window, window.decorView)
                    controller.isAppearanceLightStatusBars = !isDark
                    controller.isAppearanceLightNavigationBars = !isDark
                }

                MediaPickerScreen(
                    request = pickerRequest,
                    allFiles = allFiles,
                    allFolders = allFolders,
                    appMediaGroups = appMediaGroups,
                    storageVolumes = storageVolumes,
                    storageStats = storageStats,
                    trashEntries = trashEntries,
                    vaultEntries = vaultEntries,
                    isLoading = isLoading,
                    hasPermission = hasPermission,
                    isPartialAccess = isPartialAccess,
                    hasAllFilesAccess = hasAllFilesAccess,
                    needsAllFilesPrompt = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R,
                    themeMode = themeMode,
                    defaultStartTab = defaultStartTab,
                    isDarkTheme = isDark,
                    folderBrowseMode = folderBrowseMode,
                    folderLayoutMode = folderLayoutMode,
                    fileLayoutMode = fileLayoutMode,
                    folderSortOrder = folderSortOrder,
                    fileSortOrder = fileSortOrder,
                    showHiddenFiles = showHiddenFiles,
                    showFileExtensions = showFileExtensions,
                    showWhatsAppStatuses = showWhatsAppStatuses,
                    confirmBeforeTrash = confirmBeforeTrash,
                    largeFileThresholdMb = largeFileThresholdMb,
                    biometricEnabled = biometricEnabled,
                    biometricAvailable = SafeFolderManager.isBiometricAvailable(this@MainActivity),
                    pinnedPaths = pinnedPaths,
                    starredPaths = starredPaths,
                    colorLabels = colorLabels,
                    savedSearches = savedSearches,
                    safTreeUris = safTreeUris,
                    folderCustomizations = folderCustomizations,
                    watermarkConfig = watermarkConfig,
                    processingMessage = processingMessage,
                    statusError = statusError,
                    editingFolder = editingFolder,
                    installedVersion = installedAppVersion,
                    latestReleaseInfo = latestReleaseInfo,
                    updateAvailable = latestReleaseInfo?.let {
                        GithubReleaseUpdater.isNewerVersion(it.tagName, installedAppVersion)
                    } == true,
                    isCheckingForUpdates = isCheckingForUpdates,
                    isDownloadingUpdate = isDownloadingUpdate,
                    downloadedUpdateReady = downloadedUpdateApkPath?.let { File(it).isFile } == true,
                    updateMessage = updateMessage,
                    onCheckForUpdates = { checkForAppUpdates() },
                    onDownloadUpdate = { downloadAppUpdate() },
                    onInstallUpdate = { installDownloadedUpdate() },
                    onStartEditFolder = { editingFolder = it },
                    onDismissEditFolder = { editingFolder = null },
                    onApplyFolderCustomization = { k, c -> applyFolderCustomization(k, c) },
                    onPickFolderCustomImage = { k ->
                        pendingFolderCustomImageTarget = k
                        folderImagePickerLauncher.launch(arrayOf("image/*"))
                    },
                    onResetFolderCustomization = { k -> resetFolderCustomization(k) },
                    onThemeModeChange = { themeMode = it; AppPrefs.saveThemeMode(this, it) },
                    onStartTabChange = { defaultStartTab = it; AppPrefs.saveDefaultStartTab(this, it) },
                    onFolderBrowseModeChange = { folderBrowseMode = it; AppPrefs.saveFolderBrowseMode(this, it) },
                    onFolderLayoutChange = { folderLayoutMode = it; AppPrefs.saveFolderLayout(this, it) },
                    onFileLayoutChange = { fileLayoutMode = it; AppPrefs.saveFileLayout(this, it) },
                    onFolderSortChange = { folderSortOrder = it; AppPrefs.saveFolderSort(this, it) },
                    onFileSortChange = { fileSortOrder = it; AppPrefs.saveFileSort(this, it) },
                    onShowHiddenChange = { showHiddenFiles = it; AppPrefs.saveShowHidden(this, it) },
                    onShowExtensionsChange = { showFileExtensions = it; AppPrefs.saveShowExtensions(this, it) },
                    onShowStatusesChange = {
                        showWhatsAppStatuses = it
                        AppPrefs.saveShowStatuses(this, it)
                        reloadAll()
                    },
                    onConfirmTrashChange = { confirmBeforeTrash = it; AppPrefs.saveConfirmBeforeTrash(this, it) },
                    onLargeThresholdChange = { largeFileThresholdMb = it; AppPrefs.saveLargeFileThresholdMb(this, it) },
                    onBiometricToggle = { biometricEnabled = it; AppPrefs.saveBiometricEnabled(this, it) },
                    onTogglePinFolder = { togglePinFolder(it) },
                    onToggleStar = { toggleStar(it) },
                    onSetColorLabel = { path, label -> setColorLabel(path, label) },
                    onSaveSearch = { q -> addSavedSearch(q) },
                    onRemoveSavedSearch = { q -> removeSavedSearch(q) },
                    onAddSafFolder = { safTreeLauncher.launch(null) },
                    onRemoveSafUri = { raw ->
                        val next = safTreeUris - raw
                        safTreeUris = next
                        AppPrefs.saveSafTreeUris(this, next)
                    },
                    onCreateNewFolder = { rel, name ->
                        MediaRepository.createFolder(rel, name)
                            .onSuccess { toast("Folder created"); reloadAll() }
                            .onFailure { statusError = it.message ?: "Could not create folder." }
                    },
                    onCreateTextFile = { rel, name, content ->
                        lifecycleScope.launch {
                            FileOpsManager.createTextFile(this@MainActivity, rel, name, content)
                                .onSuccess { toast("Created ${it.name}"); reloadAll() }
                                .onFailure { statusError = it.message ?: "Could not create file." }
                        }
                    },
                    onRenameFile = { entry, newName ->
                        lifecycleScope.launch {
                            FileOpsManager.renameFile(this@MainActivity, entry.absolutePath, newName)
                                .onSuccess { toast("Renamed to ${it.name}"); reloadAll() }
                                .onFailure { statusError = it.message ?: "Could not rename file." }
                        }
                    },
                    onBatchRename = { entries, prefix, start, keepExt ->
                        lifecycleScope.launch {
                            processingMessage = "Renaming ${entries.size} files…"
                            FileOpsManager.batchRename(this@MainActivity, entries, prefix, start, keepExt)
                                .onSuccess { toast("Renamed $it files"); reloadAll() }
                                .onFailure { statusError = it.message ?: "Batch rename failed." }
                            processingMessage = null
                        }
                    },
                    onCopyFiles = { entries, destDir ->
                        lifecycleScope.launch {
                            processingMessage = "Copying ${entries.size} item(s)…"
                            FileOpsManager.copyEntries(this@MainActivity, entries.map { it.absolutePath }, destDir)
                                .onSuccess { toast("Copied $it item(s)"); reloadAll() }
                                .onFailure { statusError = it.message ?: "Copy failed." }
                            processingMessage = null
                        }
                    },
                    onMoveFiles = { entries, destDir ->
                        lifecycleScope.launch {
                            processingMessage = "Moving ${entries.size} item(s)…"
                            FileOpsManager.moveEntries(this@MainActivity, entries.map { it.absolutePath }, destDir)
                                .onSuccess { toast("Moved $it item(s)"); reloadAll() }
                                .onFailure { statusError = it.message ?: "Move failed." }
                            processingMessage = null
                        }
                    },
                    onCompressZip = { entries, destDir, zipName ->
                        lifecycleScope.launch {
                            processingMessage = "Creating $zipName.zip…"
                            ZipManager.compress(this@MainActivity, entries.map { it.absolutePath }, destDir, zipName)
                                .onSuccess { toast("Created ${it.name}"); reloadAll() }
                                .onFailure { statusError = it.message ?: "Compression failed." }
                            processingMessage = null
                        }
                    },
                    onExtractZip = { zipEntry ->
                        lifecycleScope.launch {
                            processingMessage = "Extracting ${zipEntry.name}…"
                            ZipManager.extract(this@MainActivity, zipEntry.absolutePath)
                                .onSuccess { toast("Extracted to ${it.name}"); reloadAll() }
                                .onFailure { statusError = it.message ?: "Extraction failed." }
                            processingMessage = null
                        }
                    },
                    onMoveToTrash = { items ->
                        lifecycleScope.launch {
                            processingMessage = "Moving to Trash…"
                            TrashManager.moveToTrash(this@MainActivity, items)
                                .onSuccess {
                                    trashEntries = TrashManager.loadEntries(this@MainActivity)
                                    toast("$it item(s) moved to Trash (30-day restore)")
                                    reloadAll()
                                }
                                .onFailure { statusError = it.message ?: "Could not move to Trash." }
                            processingMessage = null
                        }
                    },
                    onRestoreTrash = { entry ->
                        lifecycleScope.launch {
                            TrashManager.restoreEntry(this@MainActivity, entry)
                                .onSuccess {
                                    trashEntries = TrashManager.loadEntries(this@MainActivity)
                                    toast("Restored ${it.name}")
                                    reloadAll()
                                }
                                .onFailure { statusError = it.message ?: "Restore failed." }
                        }
                    },
                    onDeleteTrashForever = { entry ->
                        lifecycleScope.launch {
                            TrashManager.deleteForever(this@MainActivity, entry)
                                .onSuccess {
                                    trashEntries = TrashManager.loadEntries(this@MainActivity)
                                    toast("Permanently removed")
                                }
                                .onFailure { statusError = it.message ?: "Delete failed." }
                        }
                    },
                    onEmptyTrash = {
                        lifecycleScope.launch {
                            TrashManager.emptyTrash(this@MainActivity)
                                .onSuccess {
                                    trashEntries = emptyList()
                                    toast("Trash emptied ($it item(s))")
                                }
                                .onFailure { statusError = it.message ?: "Could not empty Trash." }
                        }
                    },
                    onTriggerBiometric = { onSuccess ->
                        SafeFolderManager.showBiometricPrompt(
                            activity = this@MainActivity,
                            onSuccess = onSuccess,
                            onError = { msg -> toast(msg) },
                        )
                    },
                    onAddFileToVault = { item ->
                        if (item != null) {
                            lifecycleScope.launch {
                                SafeFolderManager.addCopyToVault(this@MainActivity, item)
                                    .onSuccess {
                                        vaultEntries = SafeFolderManager.loadEntries(this@MainActivity)
                                        toast("Private copy added to Safe Folder")
                                    }
                                    .onFailure { statusError = it.message ?: "Could not copy to vault." }
                            }
                        } else {
                            vaultFilePickerLauncher.launch(arrayOf("*/*"))
                        }
                    },
                    onOpenVaultEntry = { entry ->
                        runCatching {
                            val uri = SafeFolderManager.uriForVaultEntry(this@MainActivity, entry)
                            val intent = Intent(Intent.ACTION_VIEW).setDataAndType(uri, entry.mimeType).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            startActivity(Intent.createChooser(intent, "Open with"))
                        }.onFailure { toast("No app to open ${entry.originalName}") }
                    },
                    onExportVaultEntry = { entry ->
                        lifecycleScope.launch {
                            SafeFolderManager.exportFromVault(this@MainActivity, entry)
                                .onSuccess { toast("Exported copy to ${it.parentFile?.name}"); reloadAll() }
                                .onFailure { statusError = it.message ?: "Export failed." }
                        }
                    },
                    onRemoveVaultEntry = { entry ->
                        lifecycleScope.launch {
                            SafeFolderManager.removeFromVault(this@MainActivity, entry)
                                .onSuccess {
                                    vaultEntries = SafeFolderManager.loadEntries(this@MainActivity)
                                    toast("Removed from Safe Folder")
                                }
                        }
                    },
                    onResetVaultPin = {
                        SafeFolderManager.clearPin(this@MainActivity)
                        biometricEnabled = false
                        toast("Safe Folder PIN reset")
                    },
                    onOpenSafEntry = { saf ->
                        runCatching {
                            val i = Intent(Intent.ACTION_VIEW).setDataAndType(saf.uri, saf.mimeType).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            startActivity(Intent.createChooser(i, "Open with"))
                        }.onFailure { toast("No app to open ${saf.name}") }
                    },
                    onCacheCleared = { freed -> toast("Cleared ${formatFileSize(freed)} app cache") },
                    onRefreshAll = { reloadAll() },
                    onDismissError = { statusError = null },
                    onRequestPermission = { requestMediaPermissions() },
                    onRequestAllFilesAccess = { openAllFilesAccessSettings() },
                    onOpenSettings = { openAppSettings() },
                    onWatermarkConfigChange = { updateWatermarkConfig(it) },
                    onPickLogo = { logoPickerLauncher.launch(arrayOf("image/*")) },
                    onRemoveLogo = {
                        WatermarkPrefs.clearLogo(this)
                        updateWatermarkConfig(watermarkConfig.copy(logoPath = null))
                    },
                    onOpenFileExternally = { openFileExternally(it) },
                    onSendMedia = { items, applyWm -> sendOrReturnMedia(items, applyWm) },
                    onClosePicker = {
                        setResult(RESULT_CANCELED)
                        finish()
                    },
                )
            }
        }

        if (hasPermission || hasAllFilesAccess) reloadAll() else requestMediaPermissions()
    }

    override fun onResume() {
        super.onResume()
        val prevHas = hasPermission
        val prevPartial = isPartialAccess
        val prevAll = hasAllFilesAccess
        updatePermissionState()
        if ((hasPermission || hasAllFilesAccess) &&
            (!prevHas || prevPartial != isPartialAccess || prevAll != hasAllFilesAccess || allFiles.isEmpty())
        ) {
            reloadAll()
        }
    }

    private fun checkForAppUpdates() {
        if (isCheckingForUpdates || isDownloadingUpdate) return
        lifecycleScope.launch {
            isCheckingForUpdates = true
            updateMessage = null
            downloadedUpdateApkPath = null
            try {
                val release = GithubReleaseUpdater.fetchLatestRelease()
                latestReleaseInfo = release
                updateMessage = when {
                    GithubReleaseUpdater.isNewerVersion(release.tagName, installedAppVersion) ->
                        "A new version is available to download."
                    GithubReleaseUpdater.isNewerVersion(installedAppVersion, release.tagName) ->
                        "This installed build is newer than the latest published GitHub release."
                    else -> "You're using the latest published version."
                }
            } catch (error: Exception) {
                latestReleaseInfo = null
                updateMessage = error.message?.takeIf { it.isNotBlank() }
                    ?: "Could not check GitHub Releases. Please try again."
            } finally {
                isCheckingForUpdates = false
            }
        }
    }

    private fun downloadAppUpdate() {
        val release = latestReleaseInfo ?: run {
            updateMessage = "Check for updates before downloading."
            return
        }
        if (!GithubReleaseUpdater.isNewerVersion(release.tagName, installedAppVersion)) return
        if (isDownloadingUpdate) return

        lifecycleScope.launch {
            isDownloadingUpdate = true
            updateMessage = "Downloading the APK and verifying its SHA-256 checksum…"
            try {
                val apkFile = GithubReleaseUpdater.downloadAndVerify(this@MainActivity, release)
                downloadedUpdateApkPath = apkFile.absolutePath
                updateMessage = "APK downloaded and SHA-256 verified. Android installation approval is required."
                installDownloadedUpdate()
            } catch (error: Exception) {
                updateMessage = error.message?.takeIf { it.isNotBlank() }
                    ?: "The update could not be downloaded or verified."
            } finally {
                isDownloadingUpdate = false
            }
        }
    }

    private fun installDownloadedUpdate() {
        val apkFile = downloadedUpdateApkPath?.let { File(it) }
        if (apkFile == null || !apkFile.isFile) {
            downloadedUpdateApkPath = null
            updateMessage = "The downloaded update is no longer available. Please download it again."
            return
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !packageManager.canRequestPackageInstalls()) {
            runCatching {
                startActivity(
                    Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES)
                        .setData(Uri.parse("package:$packageName"))
                )
                updateMessage = "Allow installs from Smart File Manager in Android settings, return here, then tap Install Update."
            }.onFailure {
                updateMessage = "Android did not open the install permission settings: ${it.message ?: "Unknown error"}"
            }
            return
        }

        runCatching {
            val apkUri = FileProvider.getUriForFile(this, "$packageName.fileprovider", apkFile)
            val installerIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(apkUri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            startActivity(installerIntent)
            updateMessage = "Android's package installer is open. Review and confirm the update there."
        }.onFailure {
            updateMessage = it.message?.takeIf { message -> message.isNotBlank() }
                ?: "Could not open Android's package installer."
        }
    }

    private fun loadAllPreferences() {
        watermarkConfig = WatermarkPrefs.load(this)
        themeMode = AppPrefs.loadThemeMode(this)
        defaultStartTab = AppPrefs.loadDefaultStartTab(this)
        folderBrowseMode = AppPrefs.loadFolderBrowseMode(this)
        folderLayoutMode = AppPrefs.loadFolderLayout(this)
        fileLayoutMode = AppPrefs.loadFileLayout(this)
        folderSortOrder = AppPrefs.loadFolderSort(this)
        fileSortOrder = AppPrefs.loadFileSort(this)
        showHiddenFiles = AppPrefs.loadShowHidden(this)
        showFileExtensions = AppPrefs.loadShowExtensions(this)
        showWhatsAppStatuses = AppPrefs.loadShowStatuses(this)
        confirmBeforeTrash = AppPrefs.loadConfirmBeforeTrash(this)
        largeFileThresholdMb = AppPrefs.loadLargeFileThresholdMb(this)
        biometricEnabled = AppPrefs.loadBiometricEnabled(this)
        pinnedPaths = AppPrefs.loadPinnedPaths(this)
        starredPaths = AppPrefs.loadStarredPaths(this)
        colorLabels = AppPrefs.loadColorLabels(this)
        savedSearches = AppPrefs.loadSavedSearches(this)
        safTreeUris = AppPrefs.loadSafTreeUris(this)
        folderCustomizations = AppPrefs.loadFolderCustomizations(this)
    }

    private fun togglePinFolder(folderKey: String) {
        val next = if (folderKey in pinnedPaths) pinnedPaths - folderKey else pinnedPaths + folderKey
        pinnedPaths = next
        AppPrefs.savePinnedPaths(this, next)
    }

    private fun toggleStar(path: String) {
        val next = if (path in starredPaths) starredPaths - path else starredPaths + path
        starredPaths = next
        AppPrefs.saveStarredPaths(this, next)
        toast(if (path in next) "Added to Starred" else "Removed from Starred")
    }

    private fun setColorLabel(path: String, label: ColorLabel) {
        val next = colorLabels.toMutableMap()
        if (label == ColorLabel.NONE) next.remove(path) else next[path] = label
        colorLabels = next
        AppPrefs.saveColorLabels(this, next)
    }

    private fun addSavedSearch(query: String) {
        val clean = query.trim()
        if (clean.isEmpty()) return
        val next = (listOf(clean) + savedSearches.filterNot { it.equals(clean, ignoreCase = true) }).take(15)
        savedSearches = next
        AppPrefs.saveSavedSearches(this, next)
        toast("Search saved")
    }

    private fun removeSavedSearch(query: String) {
        val next = savedSearches.filterNot { it == query }
        savedSearches = next
        AppPrefs.saveSavedSearches(this, next)
    }

    private fun applyFolderCustomization(folderKey: String, custom: FolderCustomization) {
        val next = folderCustomizations.toMutableMap()
        if (custom.style == FolderIconStyle.THUMBNAIL) {
            AppPrefs.deleteFolderCustomImage(next[folderKey]?.customImagePath)
            next.remove(folderKey)
        } else {
            next[folderKey] = custom
        }
        folderCustomizations = next
        AppPrefs.saveFolderCustomizations(this, next)
    }

    private fun resetFolderCustomization(folderKey: String) {
        val next = folderCustomizations.toMutableMap()
        AppPrefs.deleteFolderCustomImage(next[folderKey]?.customImagePath)
        next.remove(folderKey)
        folderCustomizations = next
        AppPrefs.saveFolderCustomizations(this, next)
    }

    private fun parsePickerRequest(intent: Intent?): PickerRequest {
        val action = intent?.action.orEmpty()
        val isPicker = action == Intent.ACTION_GET_CONTENT || action == Intent.ACTION_PICK
        if (!isPicker) return PickerRequest(isPickerMode = false, allowMultiple = true, allowedCategories = emptySet())

        val allowMultiple = intent?.getBooleanExtra(Intent.EXTRA_ALLOW_MULTIPLE, false) == true
        val extraMimes = intent?.getStringArrayExtra(Intent.EXTRA_MIME_TYPES).orEmpty()
        val rawType = intent?.type.orEmpty().lowercase()
        val allowed = mutableSetOf<FileCategory>()
        val mimeList = if (extraMimes.isNotEmpty()) extraMimes.toList() else listOf(rawType)
        for (m in mimeList) {
            val lower = m.lowercase()
            when {
                lower == "*/*" || lower.isBlank() -> { allowed.clear(); break }
                lower.startsWith("image/") || lower.contains("vnd.android.cursor.dir/image") -> allowed += FileCategory.IMAGES
                lower.startsWith("video/") || lower.contains("vnd.android.cursor.dir/video") -> allowed += FileCategory.VIDEOS
                lower.startsWith("audio/") -> allowed += FileCategory.AUDIO
                lower.contains("pdf") || lower.startsWith("text/") || lower.contains("document") -> allowed += FileCategory.DOCUMENTS
                lower.contains("zip") -> allowed += FileCategory.ARCHIVES
                lower.contains("android.package-archive") -> allowed += FileCategory.APKS
            }
        }
        return PickerRequest(isPickerMode = true, allowMultiple = allowMultiple, allowedCategories = allowed)
    }

    private fun updatePermissionState() {
        hasAllFilesAccess = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Environment.isExternalStorageManager()
        } else {
            granted(Manifest.permission.READ_EXTERNAL_STORAGE)
        }
        when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE -> {
                val fullMedia = granted(Manifest.permission.READ_MEDIA_IMAGES) ||
                    granted(Manifest.permission.READ_MEDIA_VIDEO) ||
                    granted(Manifest.permission.READ_MEDIA_AUDIO)
                val partial = granted(Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED)
                hasPermission = hasAllFilesAccess || fullMedia || partial
                isPartialAccess = !hasAllFilesAccess && partial && !fullMedia
            }
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> {
                hasPermission = hasAllFilesAccess ||
                    granted(Manifest.permission.READ_MEDIA_IMAGES) ||
                    granted(Manifest.permission.READ_MEDIA_VIDEO) ||
                    granted(Manifest.permission.READ_MEDIA_AUDIO)
                isPartialAccess = false
            }
            else -> {
                hasPermission = granted(Manifest.permission.READ_EXTERNAL_STORAGE)
                isPartialAccess = false
            }
        }
    }

    private fun granted(permission: String): Boolean =
        ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED

    private fun requestMediaPermissions() {
        val perms = when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE -> arrayOf(
                Manifest.permission.READ_MEDIA_IMAGES,
                Manifest.permission.READ_MEDIA_VIDEO,
                Manifest.permission.READ_MEDIA_AUDIO,
                Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED,
            )
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> arrayOf(
                Manifest.permission.READ_MEDIA_IMAGES,
                Manifest.permission.READ_MEDIA_VIDEO,
                Manifest.permission.READ_MEDIA_AUDIO,
            )
            else -> arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
        }
        permissionLauncher.launch(perms)
    }

    private fun refreshPermissionAndLoad() {
        updatePermissionState()
        if (hasPermission || hasAllFilesAccess) reloadAll()
    }

    private fun reloadAll() {
        if (isLoading) return
        isLoading = true
        lifecycleScope.launch {
            val result = MediaRepository.loadAll(
                context = this@MainActivity,
                allowedCategories = pickerRequest.allowedCategories,
                hasAllFilesAccess = hasAllFilesAccess,
            )
            allFiles = result.files
            allFolders = result.folders
            storageStats = result.storageStats
            storageVolumes = AppMediaRepository.detectStorageVolumes(this@MainActivity)
            appMediaGroups = AppMediaRepository.buildAppMediaGroups(
                context = this@MainActivity,
                indexedFiles = result.files,
                hasAllFilesAccess = hasAllFilesAccess,
                showStatuses = showWhatsAppStatuses,
            )
            isLoading = false
        }
    }

    private fun updateWatermarkConfig(newConfig: WatermarkConfig) {
        watermarkConfig = newConfig
        WatermarkPrefs.save(this, newConfig)
    }

    private fun resolveShareableUri(entry: FileEntry): Uri {
        if (entry.uri.scheme == "content") return entry.uri
        val file = File(entry.absolutePath)
        return if (file.exists()) {
            runCatching { FileProvider.getUriForFile(this, "$packageName.fileprovider", file) }.getOrDefault(entry.uri)
        } else entry.uri
    }

    private fun openFileExternally(entry: FileEntry) {
        runCatching {
            val uri = resolveShareableUri(entry)
            val intent = Intent(Intent.ACTION_VIEW).setDataAndType(uri, entry.mimeType.ifBlank { "*/*" }).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            startActivity(Intent.createChooser(intent, "Open with"))
        }.onFailure { statusError = "No app installed to open ${entry.name}." }
    }

    private fun sendOrReturnMedia(items: List<FileEntry>, applyWatermark: Boolean) {
        if (items.isEmpty()) return
        lifecycleScope.launch {
            try {
                val photoTargets = if (applyWatermark) items.count { it.isImage } else 0
                var processedPhotos = 0
                val outputUris = ArrayList<Uri>(items.size)
                val outputMimes = ArrayList<String>(items.size)
                for (item in items) {
                    val srcUri = resolveShareableUri(item)
                    if (item.isImage && applyWatermark) {
                        processedPhotos++
                        processingMessage = if (photoTargets > 1) "Applying watermark ($processedPhotos/$photoTargets)…" else "Applying watermark…"
                        outputUris += WatermarkEngine.createWatermarkedUri(this@MainActivity, srcUri, watermarkConfig)
                        outputMimes += "image/jpeg"
                    } else {
                        outputUris += srcUri
                        outputMimes += item.mimeType.ifBlank { "*/*" }
                    }
                }
                processingMessage = null
                val combinedMime = when {
                    outputMimes.all { it.startsWith("image/") } -> if (outputMimes.size == 1) outputMimes.first() else "image/*"
                    outputMimes.all { it.startsWith("video/") } -> if (outputMimes.size == 1) outputMimes.first() else "video/*"
                    outputMimes.all { it.startsWith("audio/") } -> if (outputMimes.size == 1) outputMimes.first() else "audio/*"
                    outputMimes.size == 1 -> outputMimes.first()
                    else -> "*/*"
                }
                val clip = ClipData.newRawUri("files", outputUris.first())
                for (i in 1 until outputUris.size) clip.addItem(ClipData.Item(outputUris[i]))
                if (pickerRequest.isPickerMode) {
                    val result = Intent().apply {
                        if (outputUris.size == 1) setDataAndType(outputUris.first(), combinedMime)
                        else { data = outputUris.first(); type = combinedMime }
                        clipData = clip
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    setResult(RESULT_OK, result)
                    finish()
                } else {
                    val shareIntent = if (outputUris.size == 1) {
                        Intent(Intent.ACTION_SEND).apply {
                            type = combinedMime
                            putExtra(Intent.EXTRA_STREAM, outputUris.first())
                            clipData = clip
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                    } else {
                        Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                            type = combinedMime
                            putParcelableArrayListExtra(Intent.EXTRA_STREAM, outputUris)
                            clipData = clip
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                    }
                    startActivity(Intent.createChooser(shareIntent, "Share via"))
                }
            } catch (e: Exception) {
                processingMessage = null
                statusError = e.message?.takeIf { it.isNotBlank() } ?: "Could not prepare file(s)."
            }
        }
    }

    private fun queryDisplayName(uri: Uri): String? = runCatching {
        contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
    }.getOrNull()

    private fun openAllFilesAccessSettings() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            runCatching {
                startActivity(Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION).setData(Uri.fromParts("package", packageName, null)))
            }.onFailure {
                runCatching { startActivity(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION)) }
            }
        } else openAppSettings()
    }

    private fun openAppSettings() {
        startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).setData(Uri.fromParts("package", packageName, null)))
    }

    private fun toast(msg: String) {
        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
    }
}

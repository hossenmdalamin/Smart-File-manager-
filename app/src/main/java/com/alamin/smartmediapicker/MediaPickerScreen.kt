package com.alamin.smartmediapicker

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.withContext
import java.util.Locale

private enum class DestPickerPurpose { COPY, MOVE, ZIP }

@Composable
fun MediaPickerScreen(
    request: PickerRequest,
    data: MediaPickerData,
    prefs: MediaPickerPrefsState,
    status: MediaPickerStatusState,
    actions: MediaPickerActions,
    updateState: AppUpdateUiState,
    updateCallbacks: AppUpdateCallbacks,
    cleanState: CleanUiState,
    cleanCallbacks: CleanCallbacks,
) {
    val allFiles = data.allFiles
    val allFolders = data.allFolders
    val appMediaGroups = data.appMediaGroups
    val isScanningHiddenMedia = data.isScanningHiddenMedia
    val storageVolumes = data.storageVolumes
    val storageStats = data.storageStats
    val trashEntries = data.trashEntries
    val vaultEntries = data.vaultEntries
    val isLoading = data.isLoading
    val hasPermission = data.hasPermission
    val isPartialAccess = data.isPartialAccess
    val hasAllFilesAccess = data.hasAllFilesAccess
    val needsAllFilesPrompt = data.needsAllFilesPrompt

    val themeMode = prefs.themeMode
    val defaultStartTab = prefs.defaultStartTab
    val isDarkTheme = prefs.isDarkTheme
    val folderBrowseMode = prefs.folderBrowseMode
    val folderLayoutMode = prefs.folderLayoutMode
    val fileLayoutMode = prefs.fileLayoutMode
    val pathLayoutModes = prefs.pathLayoutModes
    val mediaItemSize = prefs.mediaItemSize
    val folderSortOrder = prefs.folderSortOrder
    val fileSortOrder = prefs.fileSortOrder
    val showHiddenFiles = prefs.showHiddenFiles
    val showFileExtensions = prefs.showFileExtensions
    val showWhatsAppStatuses = prefs.showWhatsAppStatuses
    val confirmBeforeTrash = prefs.confirmBeforeTrash
    val largeFileThresholdMb = prefs.largeFileThresholdMb
    val biometricEnabled = prefs.biometricEnabled
    val biometricAvailable = prefs.biometricAvailable
    val pinnedPaths = prefs.pinnedPaths
    val starredPaths = prefs.starredPaths
    val colorLabels = prefs.colorLabels
    val savedSearches = prefs.savedSearches
    val safTreeUris = prefs.safTreeUris
    val folderCustomizations = prefs.folderCustomizations
    val watermarkConfig = prefs.watermarkConfig

    val processingMessage = status.processingMessage
    val statusError = status.statusError
    val editingFolder = status.editingFolder

    val onStartEditFolder = actions.onStartEditFolder
    val onDismissEditFolder = actions.onDismissEditFolder
    val onApplyFolderCustomization = actions.onApplyFolderCustomization
    val onPickFolderCustomImage = actions.onPickFolderCustomImage
    val onResetFolderCustomization = actions.onResetFolderCustomization
    val onThemeModeChange = actions.onThemeModeChange
    val onStartTabChange = actions.onStartTabChange
    val onFolderBrowseModeChange = actions.onFolderBrowseModeChange
    val onFolderLayoutChange = actions.onFolderLayoutChange
    val onFileLayoutChange = actions.onFileLayoutChange
    val onPathLayoutChange = actions.onPathLayoutChange
    val onMediaItemSizeChange = actions.onMediaItemSizeChange
    val onFolderSortChange = actions.onFolderSortChange
    val onFileSortChange = actions.onFileSortChange
    val onShowHiddenChange = actions.onShowHiddenChange
    val onShowExtensionsChange = actions.onShowExtensionsChange
    val onShowStatusesChange = actions.onShowStatusesChange
    val onConfirmTrashChange = actions.onConfirmTrashChange
    val onLargeThresholdChange = actions.onLargeThresholdChange
    val onBiometricToggle = actions.onBiometricToggle
    val onTogglePinFolder = actions.onTogglePinFolder
    val onToggleStar = actions.onToggleStar
    val onSetColorLabel = actions.onSetColorLabel
    val onSaveSearch = actions.onSaveSearch
    val onRemoveSavedSearch = actions.onRemoveSavedSearch
    val onAddSafFolder = actions.onAddSafFolder
    val onScanHiddenMedia = actions.onScanHiddenMedia
    val onOpenTeleDrive = actions.onOpenTeleDrive
    val onBackupToTeleDrive = actions.onBackupToTeleDrive
    val onRemoveSafUri = actions.onRemoveSafUri
    val onCreateNewFolder = actions.onCreateNewFolder
    val onCreateTextFile = actions.onCreateTextFile
    val onRenameFile = actions.onRenameFile
    val onBatchRename = actions.onBatchRename
    val onCopyFiles = actions.onCopyFiles
    val onMoveFiles = actions.onMoveFiles
    val onCompressZip = actions.onCompressZip
    val onExtractZip = actions.onExtractZip
    val onMoveToTrash = actions.onMoveToTrash
    val onRestoreTrash = actions.onRestoreTrash
    val onDeleteTrashForever = actions.onDeleteTrashForever
    val onEmptyTrash = actions.onEmptyTrash
    val onTriggerBiometric = actions.onTriggerBiometric
    val onAddFileToVault = actions.onAddFileToVault
    val onOpenVaultEntry = actions.onOpenVaultEntry
    val onExportVaultEntry = actions.onExportVaultEntry
    val onRemoveVaultEntry = actions.onRemoveVaultEntry
    val onResetVaultPin = actions.onResetVaultPin
    val onOpenSafEntry = actions.onOpenSafEntry
    val onCacheCleared = actions.onCacheCleared
    val onRefreshAll = actions.onRefreshAll
    val onDismissError = actions.onDismissError
    val onRequestPermission = actions.onRequestPermission
    val onRequestAllFilesAccess = actions.onRequestAllFilesAccess
    val onOpenSettings = actions.onOpenSettings
    val onWatermarkConfigChange = actions.onWatermarkConfigChange
    val onPickLogo = actions.onPickLogo
    val onRemoveLogo = actions.onRemoveLogo
    val onOpenFileExternally = actions.onOpenFileExternally
    val onSendMedia = actions.onSendMedia
    val onClosePicker = actions.onClosePicker
    val onToast = actions.onToast
    val colors = AppTheme.colors
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current

    var activeTab by remember { mutableStateOf(if (request.isPickerMode) AppNavTab.FOLDERS else defaultStartTab) }
    var overlayScreen by remember { mutableStateOf(AppOverlayScreen.NONE) }
    var activeSafTreeUri by remember { mutableStateOf<Uri?>(null) }

    var searchQuery by remember { mutableStateOf("") }
    var activeCategoryFilter by remember {
        mutableStateOf(
            if (request.isPickerMode && request.allowedCategories.size == 1) request.allowedCategories.first()
            else FileCategory.ALL
        )
    }
    var dateFilter by remember { mutableStateOf(DateFilter.ANY) }
    var labelFilter by remember { mutableStateOf(ColorLabel.NONE) }
    var onlyLargeFiles by remember { mutableStateOf(false) }
    var onlyStarred by remember { mutableStateOf(false) }
    var timelineViewEnabled by remember { mutableStateOf(false) }

    // Image content (OCR) search: the OCR index is built on demand
    // when a search query is active.
    val contentSearch = remember(allFiles) { ImageContentSearch() }
    var contentMatchedPhotos by remember { mutableStateOf<List<FileEntry>>(emptyList()) }
    var contentSearchLoading by remember { mutableStateOf(false) }
    LaunchedEffect(allFiles, contentSearch) {
        snapshotFlow { searchQuery }.collectLatest { query ->
            delay(300L)
            if (query.isBlank()) {
                contentMatchedPhotos = emptyList()
                contentSearchLoading = false
                return@collectLatest
            }
            val tokens = searchTokens(query)
            contentSearchLoading = true
            try {
                contentSearch.ensureIndexed(allFiles, context)
                contentMatchedPhotos = withContext(Dispatchers.Default) {
                    contentSearch.findByTokens(tokens)
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                // OCR unavailable (e.g. Tesseract init failed); skip content suggestions.
                contentMatchedPhotos = emptyList()
            } finally {
                contentSearchLoading = false
            }
        }
    }

    var selectedAppGroup by remember { mutableStateOf<AppMediaGroup?>(null) }
    var selectedFlatFolder by remember { mutableStateOf<FolderEntry?>(null) }
    var currentFsPath by remember { mutableStateOf("") }
    val currentFileLayoutPath = if (folderBrowseMode == FolderBrowseMode.FILE_SYSTEM) {
        currentFsPath
    } else {
        selectedFlatFolder?.relativePath.orEmpty()
    }
    val currentPathLayoutMode = remember(currentFileLayoutPath, pathLayoutModes, fileLayoutMode) {
        resolveFolderLayoutMode(currentFileLayoutPath, pathLayoutModes, fileLayoutMode)
    }
    var fsListing by remember { mutableStateOf(DirectoryListing(emptyList(), emptyList())) }

    // Menus, Sheets, Dialogs
    var showThemeMenu by remember { mutableStateOf(false) }
    var showFolderSortMenu by remember { mutableStateOf(false) }
    var showFileSortMenu by remember { mutableStateOf(false) }
    var showMoreSelMenu by remember { mutableStateOf(false) }
    var showWatermarkSheet by remember { mutableStateOf(false) }
    var showNewFolderDialog by remember { mutableStateOf(false) }
    var newFolderNameInput by remember { mutableStateOf("") }
    var showNewTextDialog by remember { mutableStateOf(false) }

    var previewFile by remember { mutableStateOf<FileEntry?>(null) }
    var detailsFile by remember { mutableStateOf<FileEntry?>(null) }
    var renameTarget by remember { mutableStateOf<FileEntry?>(null) }
    var showBatchRenameDialog by remember { mutableStateOf(false) }
    var labelTargetFile by remember { mutableStateOf<FileEntry?>(null) }
    var zipPreviewTarget by remember { mutableStateOf<FileEntry?>(null) }
    var destPickerState by remember { mutableStateOf<Pair<DestPickerPurpose, List<FileEntry>>?>(null) }
    var pendingZipTarget by remember { mutableStateOf<Pair<String, List<FileEntry>>?>(null) }
    var pendingTrashItems by remember { mutableStateOf<List<FileEntry>?>(null) }

    var selectedKeys by remember { mutableStateOf<List<String>>(emptyList()) }
    val allowMultiSelect = !request.isPickerMode || request.allowMultiple

    val selectedFiles = remember(selectedKeys, allFiles, fsListing.files, appMediaGroups) {
        if (selectedKeys.isEmpty()) {
            emptyList()
        } else {
            val wanted = selectedKeys.toHashSet()
            val selectedByKey = HashMap<String, FileEntry>(wanted.size)
            fun consider(file: FileEntry) {
                if (file.key in wanted) selectedByKey.putIfAbsent(file.key, file)
            }
            for (file in allFiles) {
                consider(file)
                if (selectedByKey.size == wanted.size) break
            }
            for (file in fsListing.files) {
                if (file.key in wanted) selectedByKey[file.key] = file
            }
            if (selectedByKey.size < wanted.size) {
                for (group in appMediaGroups) {
                    for (file in group.files) {
                        consider(file)
                        if (selectedByKey.size == wanted.size) break
                    }
                    if (selectedByKey.size == wanted.size) break
                }
            }
            selectedKeys.mapNotNull { selectedByKey[it] }
        }
    }
    val samplePhoto = remember(allFiles) { allFiles.firstOrNull { it.isImage } }

    // Keep selectedAppGroup synced after refresh
    val liveSelectedAppGroup = remember(selectedAppGroup?.id, appMediaGroups) {
        selectedAppGroup?.let { cur -> appMediaGroups.firstOrNull { it.id == cur.id } ?: cur }
    }

    // Filtered All Folders (separate Folder Sort)
    var sortedFlatFolders by remember { mutableStateOf<List<FolderEntry>>(emptyList()) }
    LaunchedEffect(allFolders, searchQuery, folderSortOrder, showHiddenFiles) {
        if (searchQuery.isNotBlank()) delay(70L)
        sortedFlatFolders = MediaRepository.sortAndFilterFolders(
            folders = allFolders,
            query = searchQuery,
            sortOrder = folderSortOrder,
            showHidden = showHiddenFiles,
        )
    }

    // Filtered Files (separate File Sort + Date + Starred + ColorLabel + Large)
    var sortedFilteredFiles by remember { mutableStateOf<List<FileEntry>>(emptyList()) }
    LaunchedEffect(
        allFiles, searchQuery, activeCategoryFilter, selectedFlatFolder?.relativePath,
        onlyLargeFiles, largeFileThresholdMb, fileSortOrder, showHiddenFiles,
        dateFilter, onlyStarred, starredPaths, labelFilter, colorLabels,
    ) {
        if (searchQuery.isNotBlank()) delay(70L)
        sortedFilteredFiles = MediaRepository.sortAndFilterFiles(
            files = allFiles,
            query = searchQuery,
            categoryFilter = activeCategoryFilter,
            folderRelativePath = if (activeTab == AppNavTab.FOLDERS && folderBrowseMode == FolderBrowseMode.ALL_FOLDERS) {
                selectedFlatFolder?.relativePath
            } else null,
            minSizeBytes = if (onlyLargeFiles) largeFileThresholdMb * 1024L * 1024L else 0L,
            sortOrder = fileSortOrder,
            showHidden = showHiddenFiles,
            dateFilter = dateFilter,
            onlyStarred = onlyStarred,
            starredPaths = starredPaths,
            colorLabelFilter = labelFilter,
            colorLabels = colorLabels,
        )
    }

    // File System directory listing
    LaunchedEffect(
        activeTab, folderBrowseMode, currentFsPath, allFiles,
        hasAllFilesAccess, showHiddenFiles, request.allowedCategories,
    ) {
        if (activeTab == AppNavTab.FOLDERS && folderBrowseMode == FolderBrowseMode.FILE_SYSTEM) {
            fsListing = MediaRepository.loadDirectoryListing(
                context = context,
                currentRelPath = currentFsPath,
                allIndexedFiles = allFiles,
                hasAllFilesAccess = hasAllFilesAccess,
                showHidden = showHiddenFiles,
                allowedCategories = request.allowedCategories,
            )
        }
    }

    var fsSortedSubFolders by remember { mutableStateOf<List<FolderEntry>>(emptyList()) }
    LaunchedEffect(fsListing.subFolders, searchQuery, folderSortOrder) {
        if (searchQuery.isNotBlank()) delay(70L)
        fsSortedSubFolders = withContext(Dispatchers.Default) {
            val tokens = searchQuery.trim().lowercase(Locale.ROOT).split(' ').filter { it.isNotEmpty() }
            val filtered = if (tokens.isEmpty()) fsListing.subFolders else fsListing.subFolders.filter { folder ->
                val hay = "${folder.name.lowercase(Locale.ROOT)} ${folder.relativePath.lowercase(Locale.ROOT)}"
                tokens.all { hay.contains(it) }
            }
            MediaRepository.sortFolders(filtered, folderSortOrder)
        }
    }

    var fsSortedFiles by remember { mutableStateOf<List<FileEntry>>(emptyList()) }
    LaunchedEffect(fsListing.files, searchQuery, fileSortOrder) {
        if (searchQuery.isNotBlank()) delay(70L)
        fsSortedFiles = withContext(Dispatchers.Default) {
            val tokens = searchQuery.trim().lowercase(Locale.ROOT).split(' ').filter { it.isNotEmpty() }
            val filtered = if (tokens.isEmpty()) fsListing.files else fsListing.files.filter { file ->
                tokens.all { file.searchIndex.contains(it) }
            }
            MediaRepository.sortFiles(filtered, fileSortOrder)
        }
    }

    val pinnedFoldersList = remember(allFolders, pinnedPaths) {
        if (pinnedPaths.isEmpty()) emptyList() else allFolders.filter { it.id in pinnedPaths }
    }

    // Render full-screen overlay screens (Trash / Safe Folder / Settings / SAF Browser)
    when (overlayScreen) {
        AppOverlayScreen.TRASH -> {
            BackHandler { overlayScreen = AppOverlayScreen.NONE }
            TrashScreen(
                entries = trashEntries,
                onBack = { overlayScreen = AppOverlayScreen.NONE },
                onRestore = onRestoreTrash,
                onDeleteForever = onDeleteTrashForever,
                onEmptyTrash = onEmptyTrash,
            )
            return
        }
        AppOverlayScreen.SAFE_FOLDER -> {
            BackHandler { overlayScreen = AppOverlayScreen.NONE }
            SafeFolderScreen(
                vaultEntries = vaultEntries,
                biometricEnabled = biometricEnabled,
                biometricAvailable = biometricAvailable,
                onBack = { overlayScreen = AppOverlayScreen.NONE },
                onTriggerBiometric = onTriggerBiometric,
                onAddFileToVault = { onAddFileToVault(null) },
                onOpenVaultEntry = onOpenVaultEntry,
                onExportVaultEntry = onExportVaultEntry,
                onRemoveVaultEntry = onRemoveVaultEntry,
                onPinUpdated = {},
            )
            return
        }
        AppOverlayScreen.SETTINGS -> {
            BackHandler { overlayScreen = AppOverlayScreen.NONE }
            SettingsScreen(
                themeMode = themeMode,
                defaultStartTab = defaultStartTab,
                folderBrowseMode = folderBrowseMode,
                folderSortOrder = folderSortOrder,
                fileSortOrder = fileSortOrder,
                showHiddenFiles = showHiddenFiles,
                showFileExtensions = showFileExtensions,
                showWhatsAppStatuses = showWhatsAppStatuses,
                confirmBeforeTrash = confirmBeforeTrash,
                largeFileThresholdMb = largeFileThresholdMb,
                watermarkEnabled = watermarkConfig.enabled,
                biometricEnabled = biometricEnabled,
                biometricAvailable = biometricAvailable,
                hasAllFilesAccess = hasAllFilesAccess,
                hasMediaPermission = hasPermission,
                trashCount = trashEntries.size,
                safUris = safTreeUris,
                updateState = updateState,
                updateCallbacks = updateCallbacks,
                onBack = { overlayScreen = AppOverlayScreen.NONE },
                onThemeModeChange = onThemeModeChange,
                onStartTabChange = onStartTabChange,
                onFolderBrowseModeChange = onFolderBrowseModeChange,
                onFolderSortChange = onFolderSortChange,
                onFileSortChange = onFileSortChange,
                onShowHiddenChange = onShowHiddenChange,
                onShowExtensionsChange = onShowExtensionsChange,
                onShowStatusesChange = onShowStatusesChange,
                onConfirmTrashChange = onConfirmTrashChange,
                onLargeThresholdChange = onLargeThresholdChange,
                onToggleWatermark = { onWatermarkConfigChange(watermarkConfig.copy(enabled = it)) },
                onOpenWatermarkSheet = { showWatermarkSheet = true },
                onToggleBiometric = onBiometricToggle,
                onOpenSafeFolder = { overlayScreen = AppOverlayScreen.SAFE_FOLDER },
                onResetPin = onResetVaultPin,
                onOpenTrash = { overlayScreen = AppOverlayScreen.TRASH },
                onRequestAllFilesAccess = onRequestAllFilesAccess,
                onRequestMediaPermission = onRequestPermission,
                onAddSafFolder = onAddSafFolder,
                onRemoveSafUri = onRemoveSafUri,
                onCacheCleared = onCacheCleared,
            )
            if (showWatermarkSheet) {
                WatermarkSettingsSheet(
                    config = watermarkConfig,
                    samplePhoto = samplePhoto,
                    onConfigChange = onWatermarkConfigChange,
                    onPickLogo = onPickLogo,
                    onRemoveLogo = onRemoveLogo,
                    onDismiss = { showWatermarkSheet = false },
                )
            }
            return
        }
        AppOverlayScreen.SAF_BROWSER -> {
            val uri = activeSafTreeUri
            if (uri != null) {
                BackHandler { overlayScreen = AppOverlayScreen.NONE }
                SafFolderBrowserScreen(
                    treeUri = uri,
                    onBack = { overlayScreen = AppOverlayScreen.NONE },
                    onOpenSafEntry = onOpenSafEntry,
                )
                return
            } else {
                overlayScreen = AppOverlayScreen.NONE
            }
        }
        AppOverlayScreen.NONE -> {}
    }

    // Back handling inside main tabs
    val canHandleBack = selectedKeys.isNotEmpty() ||
        (activeTab == AppNavTab.APPS && selectedAppGroup != null) ||
        (activeTab == AppNavTab.FOLDERS && folderBrowseMode == FolderBrowseMode.ALL_FOLDERS && selectedFlatFolder != null) ||
        (activeTab == AppNavTab.FOLDERS && folderBrowseMode == FolderBrowseMode.FILE_SYSTEM && currentFsPath.isNotEmpty()) ||
        (!request.isPickerMode && activeTab != AppNavTab.HOME)

    BackHandler(enabled = canHandleBack) {
        when {
            selectedKeys.isNotEmpty() -> selectedKeys = emptyList()
            activeTab == AppNavTab.APPS && selectedAppGroup != null -> selectedAppGroup = null
            activeTab == AppNavTab.FOLDERS && folderBrowseMode == FolderBrowseMode.ALL_FOLDERS && selectedFlatFolder != null -> selectedFlatFolder = null
            activeTab == AppNavTab.FOLDERS && folderBrowseMode == FolderBrowseMode.FILE_SYSTEM && currentFsPath.isNotEmpty() -> {
                currentFsPath = if (currentFsPath.contains('/')) currentFsPath.substringBeforeLast('/') else ""
            }
            !request.isPickerMode && activeTab != AppNavTab.HOME -> activeTab = AppNavTab.HOME
        }
    }

    fun toggleSelection(item: FileEntry) {
        selectedKeys = if (item.key in selectedKeys) selectedKeys - item.key
        else if (!allowMultiSelect) listOf(item.key)
        else selectedKeys + item.key
    }

    fun handleFileClick(item: FileEntry) {
        if (selectedKeys.isNotEmpty() && allowMultiSelect) toggleSelection(item)
        else if (item.isZip) zipPreviewTarget = item
        else previewFile = item
    }

    fun requestTrash(items: List<FileEntry>) {
        if (items.isEmpty()) return
        if (confirmBeforeTrash) {
            pendingTrashItems = items
        } else {
            onMoveToTrash(items)
            selectedKeys = emptyList()
        }
    }

    Box(
        modifier = Modifier.fillMaxSize().background(colors.background).statusBarsPadding(),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            MediaTopHeader(
                isPickerMode = request.isPickerMode,
                versionName = updateState.installedVersion,
                watermarkEnabled = watermarkConfig.enabled,
                fileCount = allFiles.size,
                isDarkTheme = isDarkTheme,
                themeMode = themeMode,
                showThemeMenu = showThemeMenu,
                onToggleThemeMenu = { showThemeMenu = it },
                onThemeModeChange = onThemeModeChange,
                onClosePicker = onClosePicker,
                onRefreshAll = onRefreshAll,
                onOpenSettings = { overlayScreen = AppOverlayScreen.SETTINGS },
            )

            MediaSearchBar(
                searchQuery = searchQuery,
                savedSearches = if (activeTab == AppNavTab.FILES) savedSearches else emptyList(),
                onQueryChange = { q ->
                    searchQuery = q
                    if (q.isNotBlank() && activeTab == AppNavTab.HOME) activeTab = AppNavTab.FILES
                },
                onSearchDone = { focusManager.clearFocus() },
                onSaveSearch = { onSaveSearch(searchQuery) },
                onRemoveSavedSearch = onRemoveSavedSearch,
            )

            if (activeTab == AppNavTab.FOLDERS) {
                FoldersToolbar(
                    folderBrowseMode = folderBrowseMode,
                    hasAllFilesAccess = hasAllFilesAccess,
                    selectedFlatFolder = selectedFlatFolder,
                    folderLayoutMode = folderLayoutMode,
                    fileLayoutMode = currentPathLayoutMode,
                    mediaItemSize = mediaItemSize,
                    fileLayoutPath = currentFileLayoutPath,
                    folderSortOrder = folderSortOrder,
                    fileSortOrder = fileSortOrder,
                    showFolderSortMenu = showFolderSortMenu,
                    showFileSortMenu = showFileSortMenu,
                    showHiddenFiles = showHiddenFiles,
                    watermarkEnabled = watermarkConfig.enabled,
                    currentFsPath = currentFsPath,
                    fsSubFolderCount = fsSortedSubFolders.size,
                    fsFileCount = fsSortedFiles.size,
                    onFolderBrowseModeChange = { onFolderBrowseModeChange(it); selectedFlatFolder = null },
                    onClearSelectedFlatFolder = { selectedFlatFolder = null },
                    onNewTextFile = { showNewTextDialog = true },
                    onNewFolder = { newFolderNameInput = ""; showNewFolderDialog = true },
                    onFolderLayoutChange = onFolderLayoutChange,
                    onPathLayoutChange = onPathLayoutChange,
                    onMediaItemSizeChange = onMediaItemSizeChange,
                    onToggleFolderSortMenu = { showFolderSortMenu = it },
                    onToggleFileSortMenu = { showFileSortMenu = it },
                    onFolderSortChange = { onFolderSortChange(it); showFolderSortMenu = false },
                    onFileSortChange = { onFileSortChange(it); showFileSortMenu = false },
                    onToggleHidden = { onShowHiddenChange(!showHiddenFiles) },
                    onToggleWatermark = { onWatermarkConfigChange(watermarkConfig.copy(enabled = !watermarkConfig.enabled)) },
                    onOpenWatermarkSheet = { showWatermarkSheet = true },
                    onNavigateFsPath = { currentFsPath = it },
                )
            } else if (activeTab == AppNavTab.FILES) {
                FilesToolbar(
                    allowedCategories = request.allowedCategories,
                    activeCategoryFilter = activeCategoryFilter,
                    onlyLargeFiles = onlyLargeFiles,
                    onlyStarred = onlyStarred,
                    largeFileThresholdMb = largeFileThresholdMb,
                    watermarkEnabled = watermarkConfig.enabled,
                    fileSortOrder = fileSortOrder,
                    showFileSortMenu = showFileSortMenu,
                    dateFilter = dateFilter,
                    labelFilter = labelFilter,
                    itemCount = sortedFilteredFiles.size,
                    timelineViewEnabled = timelineViewEnabled,
                    allowMultiSelect = allowMultiSelect,
                    allSelected = sortedFilteredFiles.isNotEmpty() && selectedKeys.size >= sortedFilteredFiles.size,
                    fileLayoutMode = fileLayoutMode,
                    mediaItemSize = mediaItemSize,
                    onSelectCategory = { cat -> onlyLargeFiles = false; onlyStarred = false; activeCategoryFilter = cat },
                    onToggleStarred = { onlyStarred = !onlyStarred },
                    onToggleLarge = { onlyLargeFiles = !onlyLargeFiles },
                    onToggleWatermark = { onWatermarkConfigChange(watermarkConfig.copy(enabled = !watermarkConfig.enabled)) },
                    onOpenWatermarkSheet = { showWatermarkSheet = true },
                    onToggleFileSortMenu = { showFileSortMenu = it },
                    onFileSortChange = { onFileSortChange(it); showFileSortMenu = false },
                    onSelectDateFilter = { df -> dateFilter = if (dateFilter == df) DateFilter.ANY else df },
                    onSelectLabelFilter = { lbl -> labelFilter = if (labelFilter == lbl) ColorLabel.NONE else lbl },
                    onToggleTimeline = { timelineViewEnabled = !timelineViewEnabled },
                    onToggleSelectAll = {
                        selectedKeys = if (selectedKeys.size >= sortedFilteredFiles.size) emptyList() else sortedFilteredFiles.map { it.key }
                    },
                    onToggleLayout = {
                        onFileLayoutChange(if (fileLayoutMode == ItemLayoutMode.GRID) ItemLayoutMode.LIST else ItemLayoutMode.GRID)
                    },
                    onMediaItemSizeChange = onMediaItemSizeChange,
                )
            }

            // --- Partial Permission Banner ---
            if (isPartialAccess && hasPermission && !hasAllFilesAccess) {
                Row(modifier = Modifier.fillMaxWidth().background(colors.warningBg).padding(horizontal = 14.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Limited access active. Allow All Files Access for full browsing.", fontSize = 11.5.sp, color = colors.warningText, modifier = Modifier.weight(1f))
                    TextButton(onClick = onRequestAllFilesAccess, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)) {
                        Text("Allow", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = colors.warningText)
                    }
                }
            }

            // --- Main Workspace ---
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                when {
                    !hasPermission && !hasAllFilesAccess -> PermissionPlaceholder(onRequestPermission, onOpenSettings)
                    isLoading && allFiles.isEmpty() -> {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                CircularProgressIndicator(color = colors.primary)
                                Spacer(Modifier.height(10.dp))
                                Text("Indexing device & app media…", color = colors.textSecondary, fontSize = 13.5.sp)
                            }
                        }
                    }
                    activeTab == AppNavTab.HOME -> {
                        HomeDashboard(
                            stats = storageStats,
                            volumes = storageVolumes,
                            appGroups = appMediaGroups,
                            totalFileCount = allFiles.size,
                            starredCount = starredPaths.size,
                            trashCount = trashEntries.size,
                            safeVaultCount = vaultEntries.size,
                            largeFileThresholdMb = largeFileThresholdMb,
                            hasAllFilesAccess = hasAllFilesAccess,
                            needsAllFilesPrompt = needsAllFilesPrompt,
                            watermarkConfig = watermarkConfig,
                            pinnedFolders = pinnedFoldersList,
                            folderCustomizations = folderCustomizations,
                            onGrantAllFilesAccess = onRequestAllFilesAccess,
                            onToggleWatermark = { onWatermarkConfigChange(watermarkConfig.copy(enabled = it)) },
                            onOpenWatermarkSheet = { showWatermarkSheet = true },
                            onOpenAppMediaAll = { selectedAppGroup = null; activeTab = AppNavTab.APPS },
                            onOpenAppGroup = { g -> selectedAppGroup = g; activeTab = AppNavTab.APPS },
                            onOpenCategory = { cat -> onlyLargeFiles = false; onlyStarred = false; activeCategoryFilter = cat; activeTab = AppNavTab.FILES },
                            onOpenStarred = { onlyStarred = true; onlyLargeFiles = false; activeCategoryFilter = FileCategory.ALL; activeTab = AppNavTab.FILES },
                            onOpenSafeFolder = { overlayScreen = AppOverlayScreen.SAFE_FOLDER },
                            onOpenTrash = { overlayScreen = AppOverlayScreen.TRASH },
                            onOpenLargeFiles = { activeCategoryFilter = FileCategory.ALL; onlyLargeFiles = true; onlyStarred = false; onFileSortChange(FileSortOrder.SIZE_DESC); activeTab = AppNavTab.FILES },
                            onOpenRecentFiles = { activeCategoryFilter = FileCategory.ALL; onlyLargeFiles = false; onlyStarred = false; timelineViewEnabled = true; onFileSortChange(FileSortOrder.NEWEST); activeTab = AppNavTab.FILES },
                            onOpenClean = { activeTab = AppNavTab.CLEAN },
                            onOpenFileSystemRoot = { currentFsPath = ""; onFolderBrowseModeChange(FolderBrowseMode.FILE_SYSTEM); activeTab = AppNavTab.FOLDERS },
                            onOpenAllFolders = { selectedFlatFolder = null; onFolderBrowseModeChange(FolderBrowseMode.ALL_FOLDERS); activeTab = AppNavTab.FOLDERS },
                            onOpenPinnedFolder = { f -> onFolderBrowseModeChange(FolderBrowseMode.FILE_SYSTEM); currentFsPath = f.relativePath; activeTab = AppNavTab.FOLDERS },
                            onUnpinFolder = onTogglePinFolder,
                        )
                    }
                    activeTab == AppNavTab.APPS -> {
                        AppMediaScreen(
                            groups = appMediaGroups,
                            isLoading = isLoading,
                            isScanningHiddenMedia = isScanningHiddenMedia,
                            searchQuery = searchQuery,
                            selectedApp = liveSelectedAppGroup,
                            hasAllFilesAccess = hasAllFilesAccess,
                            safUris = safTreeUris,
                            selectedKeys = selectedKeys,
                            fileLayoutMode = fileLayoutMode,
                            mediaItemSize = mediaItemSize,
                            fileSortOrder = fileSortOrder,
                            watermarkEnabled = watermarkConfig.enabled,
                            starredPaths = starredPaths,
                            colorLabels = colorLabels,
                            showExtensions = showFileExtensions,
                            isPickerMode = request.isPickerMode,
                            onSelectApp = { selectedAppGroup = it },
                            onAddSafFolder = onAddSafFolder,
                            onScanHiddenMedia = onScanHiddenMedia,
                            onOpenTeleDrive = onOpenTeleDrive,
                            onOpenSafTree = { uri -> activeSafTreeUri = uri; overlayScreen = AppOverlayScreen.SAF_BROWSER },
                            onGrantAllFilesAccess = onRequestAllFilesAccess,
                            onFileClick = ::handleFileClick,
                            onFileLongClick = { if (allowMultiSelect) toggleSelection(it) else previewFile = it },
                            onToggleCheck = ::toggleSelection,
                            onShowDetails = { previewFile = it },
                            onToggleFileLayout = { onFileLayoutChange(if (fileLayoutMode == ItemLayoutMode.GRID) ItemLayoutMode.LIST else ItemLayoutMode.GRID) },
                            onMediaItemSizeChange = onMediaItemSizeChange,
                            onToggleWatermark = { onWatermarkConfigChange(watermarkConfig.copy(enabled = !watermarkConfig.enabled)) },
                            onOpenWatermarkSettings = { showWatermarkSheet = true },
                            onFileSortChange = onFileSortChange,
                            onMessage = onToast,
                        )
                    }
                    activeTab == AppNavTab.CLEAN -> {
                        CleanScreen(
                            scanResult = cleanState.result,
                            isScanning = cleanState.isScanning,
                            scanStatus = cleanState.statusText,
                            appGroups = appMediaGroups,
                            largeThresholdMb = largeFileThresholdMb,
                            hasAllFilesAccess = hasAllFilesAccess,
                            onRunScan = cleanCallbacks.onRunScan,
                            onMoveToTrash = { items -> requestTrash(items) },
                            onDeleteEmptyFolder = cleanCallbacks.onDeleteEmptyFolder,
                            onOpenFile = ::handleFileClick,
                            onGrantAllFilesAccess = onRequestAllFilesAccess,
                        )
                    }
                    activeTab == AppNavTab.FOLDERS && folderBrowseMode == FolderBrowseMode.ALL_FOLDERS -> {
                        if (selectedFlatFolder == null) {
                            FolderCollectionContent(
                                folders = sortedFlatFolders,
                                layoutMode = folderLayoutMode,
                                mediaItemSize = mediaItemSize,
                                folderCustomizations = folderCustomizations,
                                pinnedPaths = pinnedPaths,
                                bottomPaddingDp = if (selectedFiles.isNotEmpty()) 96 else 16,
                                onOpenFolder = { selectedFlatFolder = it },
                                onEditFolder = onStartEditFolder,
                                onTogglePin = { onTogglePinFolder(it.id) },
                            )
                        } else {
                            FileCollectionContent(
                                files = sortedFilteredFiles,
                                layoutMode = currentPathLayoutMode,
                                mediaItemSize = mediaItemSize,
                                selectedKeys = selectedKeys,
                                watermarkEnabled = watermarkConfig.enabled,
                                starredPaths = starredPaths,
                                colorLabels = colorLabels,
                                showExtensions = showFileExtensions,
                                bottomPaddingDp = if (selectedFiles.isNotEmpty()) 96 else 16,
                                onFileClick = ::handleFileClick,
                                onFileLongClick = { if (allowMultiSelect) toggleSelection(it) else previewFile = it },
                                onToggleCheck = ::toggleSelection,
                                onShowDetails = { previewFile = it },
                            )
                        }
                    }
                    activeTab == AppNavTab.FOLDERS && folderBrowseMode == FolderBrowseMode.FILE_SYSTEM -> {
                        FileSystemContent(
                            subFolders = fsSortedSubFolders,
                            files = fsSortedFiles,
                            layoutMode = currentPathLayoutMode,
                            mediaItemSize = mediaItemSize,
                            selectedKeys = selectedKeys,
                            watermarkEnabled = watermarkConfig.enabled,
                            starredPaths = starredPaths,
                            colorLabels = colorLabels,
                            showExtensions = showFileExtensions,
                            folderCustomizations = folderCustomizations,
                            pinnedPaths = pinnedPaths,
                            bottomPaddingDp = if (selectedFiles.isNotEmpty()) 96 else 16,
                            onOpenSubFolder = { currentFsPath = it.relativePath },
                            onEditFolder = onStartEditFolder,
                            onTogglePin = { onTogglePinFolder(it.id) },
                            onFileClick = ::handleFileClick,
                            onFileLongClick = { if (allowMultiSelect) toggleSelection(it) else previewFile = it },
                            onToggleCheck = ::toggleSelection,
                            onShowDetails = { previewFile = it },
                        )
                    }
                    else -> {
                        if (!request.isPickerMode && contentSearchLoading) {
                            Text(
                                text = "Searching photos for text…",
                                fontSize = 12.sp,
                                color = colors.textSecondary,
                                modifier = Modifier.padding(start = 14.dp, top = 8.dp),
                            )
                        }
                        if (!request.isPickerMode && contentMatchedPhotos.isNotEmpty()) {
                            Column {
                                Text(
                                    text = "Photos matching \"${searchQuery}\"",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.textSecondary,
                                    modifier = Modifier.padding(start = 14.dp, top = 8.dp),
                                )
                                FileCollectionContent(
                                    files = contentMatchedPhotos,
                                    layoutMode = fileLayoutMode,
                                    mediaItemSize = mediaItemSize,
                                    selectedKeys = selectedKeys,
                                    watermarkEnabled = watermarkConfig.enabled,
                                    starredPaths = starredPaths,
                                    colorLabels = colorLabels,
                                    showExtensions = showFileExtensions,
                                    bottomPaddingDp = if (selectedFiles.isNotEmpty()) 96 else 16,
                                    onFileClick = ::handleFileClick,
                                    onFileLongClick = { if (allowMultiSelect) toggleSelection(it) else previewFile = it },
                                    onToggleCheck = ::toggleSelection,
                                    onShowDetails = { previewFile = it },
                                )
                            }
                        }
                        if (timelineViewEnabled) {
                            TimelineFileCollectionContent(
                                files = sortedFilteredFiles,
                                selectedKeys = selectedKeys,
                                mediaItemSize = mediaItemSize,
                                watermarkEnabled = watermarkConfig.enabled,
                                starredPaths = starredPaths,
                                colorLabels = colorLabels,
                                showExtensions = showFileExtensions,
                                bottomPaddingDp = if (selectedFiles.isNotEmpty()) 96 else 16,
                                onFileClick = ::handleFileClick,
                                onFileLongClick = { if (allowMultiSelect) toggleSelection(it) else previewFile = it },
                                onToggleCheck = ::toggleSelection,
                                onShowDetails = { previewFile = it },
                            )
                        } else {
                            FileCollectionContent(
                                files = sortedFilteredFiles,
                                layoutMode = fileLayoutMode,
                                mediaItemSize = mediaItemSize,
                                selectedKeys = selectedKeys,
                                watermarkEnabled = watermarkConfig.enabled,
                                starredPaths = starredPaths,
                                colorLabels = colorLabels,
                                showExtensions = showFileExtensions,
                                bottomPaddingDp = if (selectedFiles.isNotEmpty()) 96 else 16,
                                onFileClick = ::handleFileClick,
                                onFileLongClick = { if (allowMultiSelect) toggleSelection(it) else previewFile = it },
                                onToggleCheck = ::toggleSelection,
                                onShowDetails = { previewFile = it },
                            )
                        }
                    }
                }
            }

            // --- Bottom Navigation (4 destinations) ---
            MediaBottomNavBar(
                activeTab = activeTab,
                onSelectTab = { activeTab = it },
            )
        }

        // --- Floating Multi-Select File Operations Bar ---
        MultiSelectActionBar(
            visible = selectedFiles.isNotEmpty(),
            selectedCount = selectedFiles.size,
            isPickerMode = request.isPickerMode,
            showMoreMenu = showMoreSelMenu,
            onToggleMoreMenu = { showMoreSelMenu = it },
            onCopy = { destPickerState = DestPickerPurpose.COPY to selectedFiles },
            onMove = { destPickerState = DestPickerPurpose.MOVE to selectedFiles },
            onTrash = { requestTrash(selectedFiles) },
            onRename = {
                showMoreSelMenu = false
                if (selectedFiles.size == 1) renameTarget = selectedFiles.first() else showBatchRenameDialog = true
            },
            onCompress = { showMoreSelMenu = false; destPickerState = DestPickerPurpose.ZIP to selectedFiles },
            onClear = { showMoreSelMenu = false; selectedKeys = emptyList() },
            onShare = { onSendMedia(selectedFiles, watermarkConfig.enabled) },
            onBackupToTeleDrive = {
                showMoreSelMenu = false
                onBackupToTeleDrive(selectedFiles, watermarkConfig.enabled)
            },
            modifier = Modifier.align(Alignment.BottomCenter),
        )

        // --- Processing Overlay ---
        ProcessingOverlay(message = processingMessage)
    }

    // --- Dialogs & Bottom Sheets ---
    if (showWatermarkSheet) {
        WatermarkSettingsSheet(watermarkConfig, samplePhoto, onWatermarkConfigChange, onPickLogo, onRemoveLogo) { showWatermarkSheet = false }
    }

    editingFolder?.let { folder ->
        FolderIconSheet(
            folder = folder,
            currentCustomization = folderCustomizations[folder.id] ?: FolderCustomization(),
            onApply = { onApplyFolderCustomization(folder.id, it); onDismissEditFolder() },
            onPickCustomImage = { onPickFolderCustomImage(folder.id) },
            onReset = { onResetFolderCustomization(folder.id); onDismissEditFolder() },
            onDismiss = onDismissEditFolder,
        )
    }

    if (showNewFolderDialog) {
        AlertDialog(
            onDismissRequest = { showNewFolderDialog = false },
            title = { Text("Create New Folder", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Inside: /${currentFsPath.ifBlank { "Internal Storage" }}", fontSize = 12.sp, color = colors.textSecondary)
                    OutlinedTextField(newFolderNameInput, { newFolderNameInput = it.take(64) }, label = { Text("Folder name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                Button(onClick = { onCreateNewFolder(currentFsPath, newFolderNameInput); showNewFolderDialog = false }, colors = ButtonDefaults.buttonColors(containerColor = colors.primary)) { Text("Create") }
            },
            dismissButton = { TextButton(onClick = { showNewFolderDialog = false }) { Text("Cancel") } },
        )
    }

    if (showNewTextDialog) {
        CreateTextFileDialog(
            currentRelPath = currentFsPath,
            onConfirm = { name, body -> onCreateTextFile(currentFsPath, name, body); showNewTextDialog = false },
            onDismiss = { showNewTextDialog = false },
        )
    }

    renameTarget?.let { target ->
        RenameDialog(
            initialName = target.name,
            onConfirm = { newName -> renameTarget = null; selectedKeys = emptyList(); onRenameFile(target, newName) },
            onDismiss = { renameTarget = null },
        )
    }

    if (showBatchRenameDialog && selectedFiles.isNotEmpty()) {
        BatchRenameDialog(
            entries = selectedFiles,
            onConfirm = { spec ->
                showBatchRenameDialog = false
                val batch = selectedFiles
                selectedKeys = emptyList()
                onBatchRename(batch, spec)
            },
            onDismiss = { showBatchRenameDialog = false },
        )
    }

    destPickerState?.let { (purpose, targets) ->
        val title = when (purpose) {
            DestPickerPurpose.COPY -> "Copy ${targets.size} item(s) to…"
            DestPickerPurpose.MOVE -> "Move ${targets.size} item(s) to…"
            DestPickerPurpose.ZIP -> "Save ZIP archive in…"
        }
        val btn = when (purpose) {
            DestPickerPurpose.COPY -> "Copy Here"
            DestPickerPurpose.MOVE -> "Move Here"
            DestPickerPurpose.ZIP -> "Choose Folder"
        }
        FolderDestinationPickerDialog(
            title = title,
            confirmLabel = btn,
            initialRelPath = currentFsPath,
            onConfirm = { destAbs ->
                destPickerState = null
                when (purpose) {
                    DestPickerPurpose.COPY -> { onCopyFiles(targets, destAbs); selectedKeys = emptyList() }
                    DestPickerPurpose.MOVE -> { onMoveFiles(targets, destAbs); selectedKeys = emptyList() }
                    DestPickerPurpose.ZIP -> pendingZipTarget = destAbs to targets
                }
            },
            onDismiss = { destPickerState = null },
        )
    }

    pendingZipTarget?.let { (destAbs, targets) ->
        val defName = if (targets.size == 1) targets.first().name.substringBeforeLast('.') else "Archive_${System.currentTimeMillis() % 10000}"
        CompressZipDialog(
            itemCount = targets.size,
            defaultName = defName,
            onConfirm = { name -> pendingZipTarget = null; selectedKeys = emptyList(); onCompressZip(targets, destAbs, name) },
            onDismiss = { pendingZipTarget = null },
        )
    }

    zipPreviewTarget?.let { z ->
        ZipPreviewDialog(
            zipFile = z,
            onExtract = { zipPreviewTarget = null; onExtractZip(z) },
            onDismiss = { zipPreviewTarget = null },
        )
    }

    labelTargetFile?.let { item ->
        ColorLabelPickerDialog(
            current = colorLabels[item.absolutePath] ?: ColorLabel.NONE,
            onSelect = { lbl -> onSetColorLabel(item.absolutePath, lbl); labelTargetFile = null },
            onDismiss = { labelTargetFile = null },
        )
    }

    pendingTrashItems?.let { items ->
        ConfirmTrashDialog(
            count = items.size,
            onConfirm = { pendingTrashItems = null; selectedKeys = emptyList(); onMoveToTrash(items) },
            onDismiss = { pendingTrashItems = null },
        )
    }

    detailsFile?.let { item ->
        EnhancedFileDetailsDialog(item = item, onDismiss = { detailsFile = null })
    }

    previewFile?.let { item ->
        val siblingImages = remember(item.key, activeTab, folderBrowseMode, sortedFilteredFiles, fsSortedFiles, liveSelectedAppGroup) {
            if (!item.isImage) emptyList()
            else when {
                activeTab == AppNavTab.APPS && liveSelectedAppGroup != null -> liveSelectedAppGroup.files.filter { it.isImage }
                activeTab == AppNavTab.FOLDERS && folderBrowseMode == FolderBrowseMode.FILE_SYSTEM -> fsSortedFiles.filter { it.isImage }
                activeTab == AppNavTab.CLEAN -> listOf(item)
                else -> sortedFilteredFiles.filter { it.isImage }
            }.ifEmpty { listOf(item) }
        }
        FilePreviewDialog(
            item = item,
            siblingImages = siblingImages,
            starredPaths = starredPaths,
            colorLabels = colorLabels,
            watermarkConfig = watermarkConfig,
            isPickerMode = request.isPickerMode,
            onOpenWatermarkSettings = { previewFile = null; showWatermarkSheet = true },
            onShowDetails = { target -> detailsFile = target },
            onToggleStar = { target -> onToggleStar(target.absolutePath) },
            onAssignLabel = { target -> labelTargetFile = target },
            onRename = { target -> previewFile = null; renameTarget = target },
            onCopy = { target -> previewFile = null; destPickerState = DestPickerPurpose.COPY to listOf(target) },
            onMove = { target -> previewFile = null; destPickerState = DestPickerPurpose.MOVE to listOf(target) },
            onAddToSafeFolder = { target -> previewFile = null; onAddFileToVault(target) },
            onZipPreview = { target -> previewFile = null; zipPreviewTarget = target },
            onTrash = { target -> previewFile = null; requestTrash(listOf(target)) },
            onOpenExternally = { target -> previewFile = null; onOpenFileExternally(target) },
            onSend = { target, applyWm -> previewFile = null; onSendMedia(listOf(target), applyWm) },
            onSelectForBatch = if (allowMultiSelect) { { target -> toggleSelection(target); previewFile = null } } else null,
            onDismiss = { previewFile = null },
        )
    }

    statusError?.let { msg ->
        AlertDialog(
            onDismissRequest = onDismissError,
            title = { Text("Action Failed", fontWeight = FontWeight.Bold) },
            text = { Text(msg, fontSize = 14.sp) },
            confirmButton = { Button(onClick = onDismissError, colors = ButtonDefaults.buttonColors(containerColor = colors.primary)) { Text("OK") } },
        )
    }
}

@Composable
private fun MediaBottomNavBar(
    activeTab: AppNavTab,
    onSelectTab: (AppNavTab) -> Unit,
) {
    val colors = AppTheme.colors
    Surface(color = colors.surface, shadowElevation = 6.dp, modifier = Modifier.fillMaxWidth().border(0.5.dp, colors.border)) {
        Row(
            modifier = Modifier.fillMaxWidth().navigationBarsPadding().height(60.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BottomNavItem("Home", AppIcons.Home, activeTab == AppNavTab.HOME) { onSelectTab(AppNavTab.HOME) }
            BottomNavItem("Apps", AppIcons.AppsGrid, activeTab == AppNavTab.APPS) { onSelectTab(AppNavTab.APPS) }
            BottomNavItem("Clean", AppIcons.Sparkles, activeTab == AppNavTab.CLEAN) { onSelectTab(AppNavTab.CLEAN) }
            BottomNavItem("Folders", AppIcons.Folder, activeTab == AppNavTab.FOLDERS) { onSelectTab(AppNavTab.FOLDERS) }
            BottomNavItem("Files", AppIcons.FilesIcon, activeTab == AppNavTab.FILES) { onSelectTab(AppNavTab.FILES) }
        }
    }
}

@Composable
private fun MultiSelectActionBar(
    visible: Boolean,
    selectedCount: Int,
    isPickerMode: Boolean,
    showMoreMenu: Boolean,
    onToggleMoreMenu: (Boolean) -> Unit,
    onCopy: () -> Unit,
    onMove: () -> Unit,
    onTrash: () -> Unit,
    onRename: () -> Unit,
    onCompress: () -> Unit,
    onClear: () -> Unit,
    onShare: () -> Unit,
    onBackupToTeleDrive: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = AppTheme.colors
    AnimatedVisibility(
        visible = visible,
        enter = slideInVertically { it } + fadeIn(),
        exit = slideOutVertically { it } + fadeOut(),
        modifier = modifier.navigationBarsPadding().padding(bottom = 66.dp, start = 10.dp, end = 10.dp),
    ) {
        Surface(
            shadowElevation = 10.dp,
            color = colors.surface,
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier.fillMaxWidth().border(1.dp, colors.border, RoundedCornerShape(18.dp)),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.padding(end = 6.dp)) {
                    Text("$selectedCount", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = colors.primary)
                    Text("sel", fontSize = 10.sp, color = colors.textMuted)
                }
                IconButton(onClick = onCopy, modifier = Modifier.size(38.dp)) {
                    Icon(AppIcons.Copy, "Copy", tint = colors.textPrimary, modifier = Modifier.size(19.dp))
                }
                IconButton(onClick = onMove, modifier = Modifier.size(38.dp)) {
                    Icon(AppIcons.Move, "Move", tint = colors.textPrimary, modifier = Modifier.size(19.dp))
                }
                IconButton(onClick = onTrash, modifier = Modifier.size(38.dp)) {
                    Icon(AppIcons.Trash, "Trash", tint = colors.danger, modifier = Modifier.size(19.dp))
                }
                Box {
                    IconButton(onClick = { onToggleMoreMenu(true) }, modifier = Modifier.size(38.dp)) {
                        Icon(AppIcons.MoreVert, "More", tint = colors.textPrimary, modifier = Modifier.size(19.dp))
                    }
                    DropdownMenu(expanded = showMoreMenu, onDismissRequest = { onToggleMoreMenu(false) }) {
                        DropdownMenuItem(
                            text = { Text(if (selectedCount == 1) "Rename" else "Batch Rename") },
                            onClick = onRename,
                        )
                        DropdownMenuItem(text = { Text("Compress to ZIP") }, onClick = onCompress)
                        if (!isPickerMode) {
                            DropdownMenuItem(text = { Text("Back up with TeleDrive") }, onClick = onBackupToTeleDrive)
                        }
                        DropdownMenuItem(text = { Text("Clear Selection") }, onClick = onClear)
                    }
                }
                Spacer(Modifier.weight(1f))
                Button(
                    onClick = onShare,
                    shape = RoundedCornerShape(11.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = colors.primary),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                ) {
                    Icon(AppIcons.Share, null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(5.dp))
                    Text(if (isPickerMode) "Send" else "Share", fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
private fun ProcessingOverlay(message: String?) {
    val colors = AppTheme.colors
    if (message != null) {
        Box(Modifier.fillMaxSize().background(Color(0x990B1120)).clickable(enabled = false) {}, contentAlignment = Alignment.Center) {
            Surface(color = colors.surface, shape = RoundedCornerShape(20.dp), shadowElevation = 8.dp) {
                Column(Modifier.padding(horizontal = 28.dp, vertical = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator(color = colors.primary)
                    Spacer(Modifier.height(14.dp))
                    Text(message, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = colors.textPrimary, textAlign = TextAlign.Center)
                }
            }
        }
    }
}

@Composable
private fun BottomNavItem(label: String, icon: ImageVector, selected: Boolean, onClick: () -> Unit) {
    val colors = AppTheme.colors
    Column(
        modifier = Modifier.clip(RoundedCornerShape(12.dp)).clickable(onClick = onClick).padding(horizontal = 6.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier.clip(RoundedCornerShape(999.dp)).background(if (selected) colors.primarySoft else Color.Transparent).padding(horizontal = 10.dp, vertical = 3.dp),
        ) {
            Icon(icon, contentDescription = label, tint = if (selected) colors.primary else colors.textMuted, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.height(2.dp))
        Text(label, fontSize = 10.5.sp, maxLines = 1, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium, color = if (selected) colors.primary else colors.textMuted)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SavedSearchChip(text: String, onClick: () -> Unit, onLongClick: () -> Unit) {
    val colors = AppTheme.colors
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(colors.primarySoft.copy(alpha = 0.7f))
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(AppIcons.Bookmark, null, tint = colors.primary, modifier = Modifier.size(12.dp))
        Spacer(Modifier.width(4.dp))
        Text(text, fontSize = 11.sp, fontWeight = FontWeight.Medium, color = colors.primarySoftText)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun QuickWatermarkPill(enabled: Boolean, onToggle: () -> Unit, onCustomize: () -> Unit) {
    val colors = AppTheme.colors
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(if (enabled) colors.activeGreenSoft else colors.surfaceMuted)
            .border(1.dp, if (enabled) colors.activeGreenBorder else colors.border, RoundedCornerShape(999.dp))
            .combinedClickable(onClick = onToggle, onLongClick = onCustomize)
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(AppIcons.WatermarkStamp, null, tint = if (enabled) colors.activeGreen else colors.textMuted, modifier = Modifier.size(13.dp))
        Spacer(Modifier.width(4.dp))
        Text(if (enabled) "WM: ON" else "WM: OFF", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = if (enabled) (if (colors.isDark) colors.activeGreen else Color(0xFF065F46)) else colors.textSecondary)
    }
}

@Composable
private fun SortPillButton(prefix: String, value: String, accent: Color, onClick: () -> Unit) {
    val colors = AppTheme.colors
    Row(
        modifier = Modifier.clip(RoundedCornerShape(999.dp)).background(colors.surfaceMuted).border(1.dp, colors.border, RoundedCornerShape(999.dp)).clickable(onClick = onClick).padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(AppIcons.Sort, null, tint = accent, modifier = Modifier.size(13.dp))
        Spacer(Modifier.width(4.dp))
        Text("$prefix: $value", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = colors.textPrimary, maxLines = 1)
    }
}

@Composable
private fun FilterChipPill(label: String, selected: Boolean, onClick: () -> Unit) {
    val colors = AppTheme.colors
    Box(
        modifier = Modifier.clip(RoundedCornerShape(999.dp)).background(if (selected) colors.primarySoft else colors.surfaceMuted).border(1.dp, if (selected) colors.primary else colors.border, RoundedCornerShape(999.dp)).clickable(onClick = onClick).padding(horizontal = 11.dp, vertical = 5.dp),
    ) {
        Text(label, fontSize = 11.5.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium, color = if (selected) colors.primarySoftText else colors.textSecondary)
    }
}

@Composable
private fun FolderSortDropdown(expanded: Boolean, current: FolderSortOrder, onSelect: (FolderSortOrder) -> Unit, onDismiss: () -> Unit) {
    val colors = AppTheme.colors
    DropdownMenu(expanded, onDismiss) {
        FolderSortOrder.entries.forEach { order ->
            DropdownMenuItem(
                text = { Text(order.label, fontWeight = if (order == current) FontWeight.Bold else FontWeight.Normal, color = if (order == current) colors.primary else colors.textPrimary) },
                leadingIcon = { if (order == current) Icon(AppIcons.Check, null, tint = colors.primary, modifier = Modifier.size(16.dp)) },
                onClick = { onSelect(order) },
            )
        }
    }
}

@Composable
private fun FileSortDropdown(expanded: Boolean, current: FileSortOrder, onSelect: (FileSortOrder) -> Unit, onDismiss: () -> Unit) {
    val colors = AppTheme.colors
    DropdownMenu(expanded, onDismiss) {
        FileSortOrder.entries.forEach { order ->
            DropdownMenuItem(
                text = { Text(order.label, fontWeight = if (order == current) FontWeight.Bold else FontWeight.Normal, color = if (order == current) colors.primary else colors.textPrimary) },
                leadingIcon = { if (order == current) Icon(AppIcons.Check, null, tint = colors.primary, modifier = Modifier.size(16.dp)) },
                onClick = { onSelect(order) },
            )
        }
    }
}

@Composable
private fun FileSystemBreadcrumbBar(currentRelPath: String, subFolderCount: Int, fileCount: Int, onNavigateTo: (String) -> Unit) {
    val colors = AppTheme.colors
    val segments = remember(currentRelPath) { if (currentRelPath.isBlank()) emptyList() else currentRelPath.split('/').filter { it.isNotEmpty() } }
    Row(
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(colors.surfaceMuted).padding(horizontal = 10.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(Modifier.weight(1f).horizontalScroll(rememberScrollState()), verticalAlignment = Alignment.CenterVertically) {
            Text("Internal Storage", fontSize = 12.sp, fontWeight = if (segments.isEmpty()) FontWeight.Bold else FontWeight.SemiBold, color = if (segments.isEmpty()) colors.textPrimary else colors.primary, modifier = Modifier.clickable { onNavigateTo("") })
            var running = ""
            segments.forEachIndexed { idx, seg ->
                running = if (running.isEmpty()) seg else "$running/$seg"
                val target = running
                Icon(AppIcons.ChevronRight, null, tint = colors.textMuted, modifier = Modifier.size(14.dp))
                Text(seg, fontSize = 12.sp, fontWeight = if (idx == segments.lastIndex) FontWeight.Bold else FontWeight.SemiBold, color = if (idx == segments.lastIndex) colors.textPrimary else colors.primary, modifier = Modifier.clickable { onNavigateTo(target) })
            }
        }
        Spacer(Modifier.width(8.dp))
        Text("${subFolderCount}F • ${fileCount}f", fontSize = 11.sp, color = colors.textMuted)
    }
}

@Composable
private fun FolderCollectionContent(
    folders: List<FolderEntry>,
    layoutMode: ItemLayoutMode,
    mediaItemSize: MediaItemSize,
    folderCustomizations: Map<String, FolderCustomization>,
    pinnedPaths: Set<String>,
    bottomPaddingDp: Int,
    onOpenFolder: (FolderEntry) -> Unit,
    onEditFolder: (FolderEntry) -> Unit,
    onTogglePin: (FolderEntry) -> Unit,
) {
    if (folders.isEmpty()) { EmptyState("No folders found", "No matching folders on this device"); return }
    if (layoutMode == ItemLayoutMode.LIST) {
        LazyColumn(contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 8.dp, bottom = bottomPaddingDp.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(folders, key = { it.id }) { f ->
                FolderListRow(f, true, f.id in pinnedPaths, folderCustomizations[f.id] ?: FolderCustomization(), { onOpenFolder(f) }, { onEditFolder(f) }, { onTogglePin(f) }, mediaItemSize)
            }
        }
    } else {
        LazyVerticalGrid(columns = GridCells.Adaptive(mediaItemSize.gridMinWidthDp.dp), contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 10.dp, bottom = bottomPaddingDp.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(folders, key = { it.id }) { f ->
                FolderGridCard(f, true, f.id in pinnedPaths, folderCustomizations[f.id] ?: FolderCustomization(), { onOpenFolder(f) }, { onEditFolder(f) }, { onTogglePin(f) })
            }
        }
    }
}

@Composable
private fun FileCollectionContent(
    files: List<FileEntry>,
    layoutMode: ItemLayoutMode,
    mediaItemSize: MediaItemSize,
    selectedKeys: List<String>,
    watermarkEnabled: Boolean,
    starredPaths: Set<String>,
    colorLabels: Map<String, ColorLabel>,
    showExtensions: Boolean,
    bottomPaddingDp: Int,
    onFileClick: (FileEntry) -> Unit,
    onFileLongClick: (FileEntry) -> Unit,
    onToggleCheck: (FileEntry) -> Unit,
    onShowDetails: (FileEntry) -> Unit,
) {
    if (files.isEmpty()) { EmptyState("No files found", "Try another filter or grant All Files Access"); return }
    val selectionOrder = remember(selectedKeys) {
        selectedKeys.withIndex().associate { it.value to it.index }
    }
    if (layoutMode == ItemLayoutMode.LIST) {
        LazyColumn(contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 8.dp, bottom = bottomPaddingDp.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(files, key = { it.key }) { item ->
                val idx = selectionOrder[item.key] ?: -1
                SharedFileListRow(item, if (idx >= 0) idx + 1 else null, idx >= 0 && watermarkEnabled && item.isImage, item.absolutePath in starredPaths, colorLabels[item.absolutePath] ?: ColorLabel.NONE, showExtensions, { onFileClick(item) }, { onFileLongClick(item) }, { onToggleCheck(item) }, { onShowDetails(item) }, mediaItemSize)
            }
        }
    } else {
        LazyVerticalGrid(columns = GridCells.Adaptive(mediaItemSize.gridMinWidthDp.dp), contentPadding = PaddingValues(start = 10.dp, end = 10.dp, top = 10.dp, bottom = bottomPaddingDp.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(files, key = { it.key }) { item ->
                val idx = selectionOrder[item.key] ?: -1
                SharedFileGridTile(item, if (idx >= 0) idx + 1 else null, idx >= 0 && watermarkEnabled && item.isImage, item.absolutePath in starredPaths, colorLabels[item.absolutePath] ?: ColorLabel.NONE, showExtensions, { onFileClick(item) }, { onFileLongClick(item) }, { onToggleCheck(item) })
            }
        }
    }
}

@Composable
private fun FileSystemContent(
    subFolders: List<FolderEntry>,
    files: List<FileEntry>,
    layoutMode: ItemLayoutMode,
    mediaItemSize: MediaItemSize,
    selectedKeys: List<String>,
    watermarkEnabled: Boolean,
    starredPaths: Set<String>,
    colorLabels: Map<String, ColorLabel>,
    showExtensions: Boolean,
    folderCustomizations: Map<String, FolderCustomization>,
    pinnedPaths: Set<String>,
    bottomPaddingDp: Int,
    onOpenSubFolder: (FolderEntry) -> Unit,
    onEditFolder: (FolderEntry) -> Unit,
    onTogglePin: (FolderEntry) -> Unit,
    onFileClick: (FileEntry) -> Unit,
    onFileLongClick: (FileEntry) -> Unit,
    onToggleCheck: (FileEntry) -> Unit,
    onShowDetails: (FileEntry) -> Unit,
) {
    val colors = AppTheme.colors
    val selectionOrder = remember(selectedKeys) {
        selectedKeys.withIndex().associate { it.value to it.index }
    }
    if (subFolders.isEmpty() && files.isEmpty()) { EmptyState("Empty folder", "No sub-folders or files here"); return }
    if (layoutMode == ItemLayoutMode.LIST) {
        LazyColumn(contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 8.dp, bottom = bottomPaddingDp.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (subFolders.isNotEmpty()) {
                item(key = "hdr_sub") { Text("Folders (${subFolders.size})", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = colors.textSecondary) }
                items(subFolders, key = { "sub_${it.id}" }) { f ->
                    FolderListRow(f, false, f.id in pinnedPaths, folderCustomizations[f.id] ?: FolderCustomization(), { onOpenSubFolder(f) }, { onEditFolder(f) }, { onTogglePin(f) }, mediaItemSize)
                }
            }
            if (files.isNotEmpty()) {
                item(key = "hdr_f") { Text("Files (${files.size})", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = colors.textSecondary, modifier = Modifier.padding(top = if (subFolders.isNotEmpty()) 6.dp else 0.dp)) }
                items(files, key = { it.key }) { item ->
                    val idx = selectionOrder[item.key] ?: -1
                    SharedFileListRow(item, if (idx >= 0) idx + 1 else null, idx >= 0 && watermarkEnabled && item.isImage, item.absolutePath in starredPaths, colorLabels[item.absolutePath] ?: ColorLabel.NONE, showExtensions, { onFileClick(item) }, { onFileLongClick(item) }, { onToggleCheck(item) }, { onShowDetails(item) }, mediaItemSize)
                }
            }
        }
    } else {
        LazyVerticalGrid(columns = GridCells.Adaptive(mediaItemSize.gridMinWidthDp.dp), contentPadding = PaddingValues(start = 10.dp, end = 10.dp, top = 8.dp, bottom = bottomPaddingDp.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (subFolders.isNotEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }, key = "hdr_subg") { Text("Folders (${subFolders.size})", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = colors.textSecondary) }
                items(subFolders, key = { "subg_${it.id}" }) { f ->
                    FolderGridCard(f, false, f.id in pinnedPaths, folderCustomizations[f.id] ?: FolderCustomization(), { onOpenSubFolder(f) }, { onEditFolder(f) }, { onTogglePin(f) })
                }
            }
            if (files.isNotEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }, key = "hdr_fg") { Text("Files (${files.size})", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = colors.textSecondary, modifier = Modifier.padding(top = if (subFolders.isNotEmpty()) 6.dp else 0.dp)) }
                items(files, key = { it.key }) { item ->
                    val idx = selectionOrder[item.key] ?: -1
                    SharedFileGridTile(item, if (idx >= 0) idx + 1 else null, idx >= 0 && watermarkEnabled && item.isImage, item.absolutePath in starredPaths, colorLabels[item.absolutePath] ?: ColorLabel.NONE, showExtensions, { onFileClick(item) }, { onFileLongClick(item) }, { onToggleCheck(item) })
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FolderGridCard(
    folder: FolderEntry,
    showPath: Boolean,
    isPinned: Boolean,
    customization: FolderCustomization,
    onClick: () -> Unit,
    onEditIcon: () -> Unit,
    onTogglePin: () -> Unit,
) {
    val colors = AppTheme.colors
    val context = LocalContext.current
    val thumbKey = "folder_${folder.id}_${folder.coverUri}"
    val coverThumb by produceState<Bitmap?>(initialValue = ThumbnailCache.get(thumbKey), thumbKey) {
        if (value == null && customization.style == FolderIconStyle.THUMBNAIL && folder.coverUri != null) {
            value = ThumbnailCache.load(context, thumbKey, folder.coverUri, folder.coverIsVideo, 220)
        }
    }
    val customThumb by produceState<Bitmap?>(null, customization.customImagePath) {
        value = if (customization.style == FolderIconStyle.CUSTOM_IMAGE && !customization.customImagePath.isNullOrBlank()) {
            ThumbnailCache.loadLocalImage(customization.customImagePath, 220)
        } else null
    }
    val accent = Color(customization.colorHex)

    Column(
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(colors.surface).border(1.dp, colors.border, RoundedCornerShape(16.dp)).combinedClickable(onClick = onClick, onLongClick = onEditIcon),
    ) {
        Box(
            modifier = Modifier.fillMaxWidth().aspectRatio(1.38f).background(if (customization.style == FolderIconStyle.PRESET) accent.copy(alpha = 0.14f) else colors.surfaceMuted),
            contentAlignment = Alignment.Center,
        ) {
            when (customization.style) {
                FolderIconStyle.PRESET -> Icon(AppIcons.forFolderPreset(customization.presetIcon), folder.name, tint = accent, modifier = Modifier.size(48.dp))
                FolderIconStyle.CUSTOM_IMAGE -> if (customThumb != null) Image(customThumb!!.asImageBitmap(), folder.name, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize()) else Icon(AppIcons.Folder, null, tint = colors.primary, modifier = Modifier.size(44.dp))
                FolderIconStyle.THUMBNAIL -> if (coverThumb != null) Image(coverThumb!!.asImageBitmap(), folder.name, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize()) else Icon(AppIcons.Folder, null, tint = colors.primary, modifier = Modifier.size(44.dp))
            }
            Row(Modifier.align(Alignment.TopStart).padding(6.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Box(Modifier.size(28.dp).clip(CircleShape).background(Color(0xB80F172A)).clickable(onClick = onEditIcon), contentAlignment = Alignment.Center) {
                    Icon(AppIcons.Edit, "Edit", tint = Color.White, modifier = Modifier.size(13.dp))
                }
                Box(Modifier.size(28.dp).clip(CircleShape).background(if (isPinned) colors.accentAmber else Color(0xB80F172A)).clickable(onClick = onTogglePin), contentAlignment = Alignment.Center) {
                    Icon(AppIcons.Star, "Pin", tint = Color.White, modifier = Modifier.size(13.dp))
                }
            }
            Box(Modifier.align(Alignment.TopEnd).padding(6.dp).clip(RoundedCornerShape(999.dp)).background(Color(0xB80F172A)).padding(horizontal = 8.dp, vertical = 3.dp)) {
                Text("${folder.itemCount}", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
            }
        }
        Column(Modifier.padding(horizontal = 11.dp, vertical = 9.dp)) {
            Text(folder.name, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, color = colors.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (showPath && folder.relativePath.isNotBlank()) {
                Text(folder.relativePath, fontSize = 10.5.sp, color = colors.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Text(folder.formattedSize.ifBlank { "${folder.itemCount} items" }, fontSize = 11.sp, color = colors.textSecondary, maxLines = 1)
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FolderListRow(
    folder: FolderEntry,
    showPath: Boolean,
    isPinned: Boolean,
    customization: FolderCustomization,
    onClick: () -> Unit,
    onEditIcon: () -> Unit,
    onTogglePin: () -> Unit,
    mediaItemSize: MediaItemSize = MediaItemSize.MEDIUM,
) {
    val colors = AppTheme.colors
    val context = LocalContext.current
    val thumbKey = "folder_${folder.id}_${folder.coverUri}"
    val coverThumb by produceState<Bitmap?>(initialValue = ThumbnailCache.get(thumbKey), thumbKey) {
        if (value == null && customization.style == FolderIconStyle.THUMBNAIL && folder.coverUri != null) {
            value = ThumbnailCache.load(context, thumbKey, folder.coverUri, folder.coverIsVideo, 180)
        }
    }
    val customThumb by produceState<Bitmap?>(null, customization.customImagePath) {
        value = if (customization.style == FolderIconStyle.CUSTOM_IMAGE && !customization.customImagePath.isNullOrBlank()) {
            ThumbnailCache.loadLocalImage(customization.customImagePath, 180)
        } else null
    }
    Row(
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(colors.surface).border(1.dp, colors.border, RoundedCornerShape(14.dp)).combinedClickable(onClick = onClick, onLongClick = onEditIcon).padding(horizontal = 12.dp, vertical = mediaItemSize.listVerticalPaddingDp.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        FolderBadgePreview(customization, coverThumb, customThumb, mediaItemSize.listThumbnailDp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(folder.name, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = colors.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (showPath && folder.relativePath.isNotBlank()) Text(folder.relativePath, fontSize = 11.sp, color = colors.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("${folder.itemCount} items • ${folder.formattedSize}" + if (folder.formattedDate.isNotBlank()) " • ${folder.formattedDate}" else "", fontSize = 11.5.sp, color = colors.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        IconButton(onClick = onTogglePin, modifier = Modifier.size(36.dp)) {
            Icon(AppIcons.Star, "Pin", tint = if (isPinned) colors.accentAmber else colors.textMuted, modifier = Modifier.size(18.dp))
        }
        IconButton(onClick = onEditIcon, modifier = Modifier.size(36.dp)) {
            Icon(AppIcons.Edit, "Customize", tint = colors.textSecondary, modifier = Modifier.size(17.dp))
        }
    }
}

@Composable
private fun FilePreviewDialog(
    item: FileEntry,
    siblingImages: List<FileEntry>,
    starredPaths: Set<String>,
    colorLabels: Map<String, ColorLabel>,
    watermarkConfig: WatermarkConfig,
    isPickerMode: Boolean,
    onOpenWatermarkSettings: () -> Unit,
    onShowDetails: (FileEntry) -> Unit,
    onToggleStar: (FileEntry) -> Unit,
    onAssignLabel: (FileEntry) -> Unit,
    onRename: (FileEntry) -> Unit,
    onCopy: (FileEntry) -> Unit,
    onMove: (FileEntry) -> Unit,
    onAddToSafeFolder: (FileEntry) -> Unit,
    onZipPreview: (FileEntry) -> Unit,
    onTrash: (FileEntry) -> Unit,
    onOpenExternally: (FileEntry) -> Unit,
    onSend: (FileEntry, Boolean) -> Unit,
    onSelectForBatch: ((FileEntry) -> Unit)?,
    onDismiss: () -> Unit,
) {
    val colors = AppTheme.colors
    var activeItem by remember(item.key) { mutableStateOf(item) }
    val isStarred = activeItem.absolutePath in starredPaths
    val colorLabel = colorLabels[activeItem.absolutePath] ?: ColorLabel.NONE
    var applyWm by remember(item.key, watermarkConfig.enabled) { mutableStateOf(watermarkConfig.enabled && item.isImage) }
    var showMenu by remember { mutableStateOf(false) }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(Modifier.fillMaxSize().background(Color(0xFF0B1120)).statusBarsPadding().navigationBarsPadding()) {
            // Top bar with Star, Label & More Operations menu
            Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onDismiss) { Icon(AppIcons.Close, "Close", tint = Color.White) }
                Column(Modifier.weight(1f)) {
                    Text(activeItem.name, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("${activeItem.formattedSize} • ${activeItem.formattedDate}", color = Color(0xFF94A3B8), fontSize = 11.5.sp, maxLines = 1)
                }
                IconButton(onClick = { onToggleStar(activeItem) }) {
                    Icon(AppIcons.Star, "Star", tint = if (isStarred) Color(0xFFFBBF24) else Color.White)
                }
                Box {
                    IconButton(onClick = { showMenu = true }) { Icon(AppIcons.MoreVert, "Actions", tint = Color.White) }
                    DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                        DropdownMenuItem(text = { Text("Rename") }, onClick = { showMenu = false; onRename(activeItem) })
                        DropdownMenuItem(text = { Text("Copy to…") }, onClick = { showMenu = false; onCopy(activeItem) })
                        DropdownMenuItem(text = { Text("Move to…") }, onClick = { showMenu = false; onMove(activeItem) })
                        DropdownMenuItem(text = { Text("Color Label (${colorLabel.label})") }, onClick = { showMenu = false; onAssignLabel(activeItem) })
                        DropdownMenuItem(text = { Text("Add Copy to Safe Folder") }, onClick = { showMenu = false; onAddToSafeFolder(activeItem) })
                        if (activeItem.isZip) DropdownMenuItem(text = { Text("Inspect / Extract ZIP") }, onClick = { showMenu = false; onZipPreview(activeItem) })
                        DropdownMenuItem(text = { Text("Properties / Checksum") }, onClick = { showMenu = false; onShowDetails(activeItem) })
                        DropdownMenuItem(text = { Text("Move to Trash (30d)", color = colors.danger) }, onClick = { showMenu = false; onTrash(activeItem) })
                    }
                }
            }

            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                FilePreviewViewerBody(
                    item = item,
                    siblingImages = siblingImages,
                    applyWatermark = applyWm,
                    watermarkConfig = watermarkConfig,
                    onActiveImageChanged = { activeItem = it },
                    onOpenExternally = { onOpenExternally(activeItem) },
                )
            }

            Column(Modifier.fillMaxWidth().background(Color(0xFF111827)).padding(horizontal = 16.dp, vertical = 14.dp)) {
                if (activeItem.isImage) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(if (applyWm) "Watermark will be applied" else "Original image will be sent", color = Color.White, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold)
                            Text("Pinch or double-tap to zoom • Swipe to browse", color = Color(0xFF94A3B8), fontSize = 11.5.sp)
                        }
                        IconButton(onClick = onOpenWatermarkSettings) { Icon(AppIcons.Sliders, "Settings", tint = Color(0xFF93C5FD)) }
                        Switch(checked = applyWm, onCheckedChange = { applyWm = it }, colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = colors.activeGreen))
                    }
                    Spacer(Modifier.height(10.dp))
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (onSelectForBatch != null) {
                        Button(onClick = { onSelectForBatch(activeItem) }, shape = RoundedCornerShape(12.dp), colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF334155), contentColor = Color.White), modifier = Modifier.weight(1f).height(46.dp)) {
                            Text("Select More", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                    if (!isPickerMode && (activeItem.isImage || activeItem.isVideo)) {
                        Button(onClick = { onOpenExternally(activeItem) }, shape = RoundedCornerShape(12.dp), colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1E293B), contentColor = Color.White), modifier = Modifier.height(46.dp)) {
                            Icon(AppIcons.ExternalOpen, "Open with", modifier = Modifier.size(16.dp))
                        }
                    }
                    Button(onClick = { onSend(activeItem, applyWm) }, shape = RoundedCornerShape(12.dp), colors = ButtonDefaults.buttonColors(containerColor = colors.primary), modifier = Modifier.weight(1.4f).height(46.dp)) {
                        Icon(AppIcons.Share, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (isPickerMode) "Send" else "Share", fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

@Composable
private fun PermissionPlaceholder(onRequestPermission: () -> Unit, onOpenSettings: () -> Unit) {
    val colors = AppTheme.colors
    Column(Modifier.fillMaxSize().padding(28.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Box(Modifier.size(68.dp).clip(CircleShape).background(colors.primarySoft), contentAlignment = Alignment.Center) {
            Icon(AppIcons.Folder, null, tint = colors.primary, modifier = Modifier.size(32.dp))
        }
        Spacer(Modifier.height(16.dp))
        Text("Allow File & Media Access", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = colors.textPrimary, textAlign = TextAlign.Center)
        Spacer(Modifier.height(8.dp))
        Text("Permission is needed to browse folders, app media, and storage. Everything runs 100% offline.", fontSize = 13.5.sp, color = colors.textSecondary, textAlign = TextAlign.Center, lineHeight = 20.sp)
        Spacer(Modifier.height(20.dp))
        Button(onClick = onRequestPermission, shape = RoundedCornerShape(14.dp), colors = ButtonDefaults.buttonColors(containerColor = colors.primary), modifier = Modifier.height(48.dp)) {
            Text("Grant Access", fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
        }
        Spacer(Modifier.height(8.dp))
        TextButton(onClick = onOpenSettings) { Text("Open App Settings", color = colors.textSecondary, fontSize = 13.sp) }
    }
}

@Composable
private fun EmptyState(title: String, subtitle: String) {
    val colors = AppTheme.colors
    Column(Modifier.fillMaxSize().padding(28.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Icon(AppIcons.Search, null, tint = colors.textMuted, modifier = Modifier.size(44.dp))
        Spacer(Modifier.height(12.dp))
        Text(title, fontSize = 16.5.sp, fontWeight = FontWeight.Bold, color = colors.textPrimary, textAlign = TextAlign.Center)
        Spacer(Modifier.height(4.dp))
        Text(subtitle, fontSize = 13.sp, color = colors.textSecondary, textAlign = TextAlign.Center)
    }
}

@Composable
private fun MediaTopHeader(
    isPickerMode: Boolean,
    versionName: String,
    watermarkEnabled: Boolean,
    fileCount: Int,
    isDarkTheme: Boolean,
    themeMode: AppThemeMode,
    showThemeMenu: Boolean,
    onToggleThemeMenu: (Boolean) -> Unit,
    onThemeModeChange: (AppThemeMode) -> Unit,
    onClosePicker: () -> Unit,
    onRefreshAll: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val colors = AppTheme.colors
    var refreshRevision by remember { mutableStateOf(0) }
    val refreshRotation by animateFloatAsState(
        targetValue = refreshRevision * 360f,
        animationSpec = tween(durationMillis = 560),
        label = "refresh rotation",
    )
    Row(
        modifier = Modifier.fillMaxWidth().background(colors.surface).padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (isPickerMode) {
            IconButton(onClick = onClosePicker, modifier = Modifier.size(48.dp)) {
                Icon(AppIcons.ArrowBack, contentDescription = "Close", tint = colors.textPrimary)
            }
        } else {
            Spacer(Modifier.width(8.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = if (isPickerMode) "Select File" else "Smart File Manager",
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "v$versionName • WM ${if (watermarkEnabled) "ON" else "OFF"} • $fileCount files",
                fontSize = 11.sp,
                color = colors.textSecondary,
                maxLines = 1,
            )
        }
        IconButton(
            onClick = { refreshRevision += 1; onRefreshAll() },
            modifier = Modifier.size(44.dp),
        ) {
            Icon(
                AppIcons.Refresh,
                contentDescription = "Refresh",
                tint = colors.textSecondary,
                modifier = Modifier.size(20.dp).graphicsLayer { rotationZ = refreshRotation },
            )
        }
        Box {
            IconButton(onClick = { onToggleThemeMenu(true) }, modifier = Modifier.size(44.dp)) {
                Icon(if (isDarkTheme) AppIcons.Sun else AppIcons.Moon, contentDescription = "Theme", tint = colors.textPrimary, modifier = Modifier.size(20.dp))
            }
            DropdownMenu(expanded = showThemeMenu, onDismissRequest = { onToggleThemeMenu(false) }) {
                AppThemeMode.entries.forEach { mode ->
                    DropdownMenuItem(
                        text = { Text("${mode.label} Theme", fontWeight = if (mode == themeMode) FontWeight.Bold else FontWeight.Normal) },
                        leadingIcon = { if (mode == themeMode) Icon(AppIcons.Check, null, tint = colors.primary, modifier = Modifier.size(16.dp)) },
                        onClick = { onThemeModeChange(mode); onToggleThemeMenu(false) },
                    )
                }
            }
        }
        IconButton(onClick = onOpenSettings, modifier = Modifier.size(44.dp)) {
            Icon(AppIcons.Settings, contentDescription = "Settings", tint = colors.textPrimary, modifier = Modifier.size(20.dp))
        }
    }
}

@Composable
private fun MediaSearchBar(
    searchQuery: String,
    savedSearches: List<String>,
    onQueryChange: (String) -> Unit,
    onSearchDone: () -> Unit,
    onSaveSearch: () -> Unit,
    onRemoveSavedSearch: (String) -> Unit,
) {
    val colors = AppTheme.colors
    Column(
        modifier = Modifier.fillMaxWidth().background(colors.surface).padding(horizontal = 14.dp, vertical = 5.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(colors.surfaceMuted)
                .border(1.dp, colors.border, RoundedCornerShape(12.dp))
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(AppIcons.Search, contentDescription = null, tint = colors.textSecondary, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                if (searchQuery.isEmpty()) {
                    Text("Search apps, folders, files, dates…", color = colors.textMuted, fontSize = 13.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                BasicTextField(
                    value = searchQuery,
                    onValueChange = onQueryChange,
                    singleLine = true,
                    textStyle = TextStyle(color = colors.textPrimary, fontSize = 13.5.sp),
                    cursorBrush = SolidColor(colors.primary),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { onSearchDone() }),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            if (searchQuery.isNotBlank()) {
                Box(Modifier.size(30.dp).clip(CircleShape).clickable(onClick = onSaveSearch), contentAlignment = Alignment.Center) {
                    Icon(AppIcons.Bookmark, contentDescription = "Save search", tint = colors.primary, modifier = Modifier.size(16.dp))
                }
                Box(Modifier.size(30.dp).clip(CircleShape).clickable { onQueryChange("") }, contentAlignment = Alignment.Center) {
                    Icon(AppIcons.Close, contentDescription = "Clear", tint = colors.textSecondary, modifier = Modifier.size(16.dp))
                }
            }
        }
        if (savedSearches.isNotEmpty()) {
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                savedSearches.forEach { sq ->
                    SavedSearchChip(
                        text = sq,
                        onClick = { onQueryChange(sq) },
                        onLongClick = { onRemoveSavedSearch(sq) },
                    )
                }
            }
        }
    }
}

@Composable
fun MediaItemSizeControl(
    selectedSize: MediaItemSize,
    onSizeChange: (MediaItemSize) -> Unit,
) {
    val colors = AppTheme.colors
    var expanded by remember { mutableStateOf(false) }
    Box {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(colors.surfaceMuted)
                .clickable { expanded = true },
            contentAlignment = Alignment.Center,
        ) {
            Icon(AppIcons.Sliders, contentDescription = "Item size: ${selectedSize.label}", tint = colors.textPrimary, modifier = Modifier.size(18.dp))
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            MediaItemSize.entries.forEach { size ->
                DropdownMenuItem(
                    text = { Text(size.label, fontWeight = if (size == selectedSize) FontWeight.Bold else FontWeight.Normal) },
                    leadingIcon = { if (size == selectedSize) Icon(AppIcons.Check, null, tint = colors.primary, modifier = Modifier.size(16.dp)) },
                    onClick = { onSizeChange(size); expanded = false },
                )
            }
        }
    }
}

@Composable
private fun FoldersToolbar(
    folderBrowseMode: FolderBrowseMode,
    hasAllFilesAccess: Boolean,
    selectedFlatFolder: FolderEntry?,
    folderLayoutMode: ItemLayoutMode,
    fileLayoutMode: ItemLayoutMode,
    mediaItemSize: MediaItemSize,
    folderSortOrder: FolderSortOrder,
    fileSortOrder: FileSortOrder,
    showFolderSortMenu: Boolean,
    showFileSortMenu: Boolean,
    showHiddenFiles: Boolean,
    watermarkEnabled: Boolean,
    currentFsPath: String,
    fileLayoutPath: String,
    fsSubFolderCount: Int,
    fsFileCount: Int,
    onFolderBrowseModeChange: (FolderBrowseMode) -> Unit,
    onClearSelectedFlatFolder: () -> Unit,
    onNewTextFile: () -> Unit,
    onNewFolder: () -> Unit,
    onFolderLayoutChange: (ItemLayoutMode) -> Unit,
    onPathLayoutChange: (String, ItemLayoutMode) -> Unit,
    onMediaItemSizeChange: (MediaItemSize) -> Unit,
    onToggleFolderSortMenu: (Boolean) -> Unit,
    onToggleFileSortMenu: (Boolean) -> Unit,
    onFolderSortChange: (FolderSortOrder) -> Unit,
    onFileSortChange: (FileSortOrder) -> Unit,
    onToggleHidden: () -> Unit,
    onToggleWatermark: () -> Unit,
    onOpenWatermarkSheet: () -> Unit,
    onNavigateFsPath: (String) -> Unit,
) {
    val colors = AppTheme.colors
    Column(
        modifier = Modifier.fillMaxWidth().background(colors.surface).padding(start = 14.dp, end = 14.dp, top = 4.dp, bottom = 8.dp),
        verticalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Row(Modifier.clip(RoundedCornerShape(11.dp)).background(colors.surfaceMuted).padding(3.dp)) {
                FolderBrowseMode.entries.forEach { mode ->
                    val selected = folderBrowseMode == mode
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (selected) colors.surface else Color.Transparent)
                            .clickable { onFolderBrowseModeChange(mode) }
                            .padding(horizontal = 11.dp, vertical = 6.dp),
                    ) {
                        Text(mode.label, fontSize = 12.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium, color = if (selected) colors.primary else colors.textSecondary)
                    }
                }
            }
            Spacer(Modifier.weight(1f))
            if (folderBrowseMode == FolderBrowseMode.FILE_SYSTEM && hasAllFilesAccess) {
                IconButton(onClick = onNewTextFile, modifier = Modifier.size(36.dp)) {
                    Icon(AppIcons.PlusFile, contentDescription = "New text file", tint = colors.textSecondary, modifier = Modifier.size(19.dp))
                }
                IconButton(onClick = onNewFolder, modifier = Modifier.size(36.dp)) {
                    Icon(AppIcons.FolderPlus, contentDescription = "New folder", tint = colors.primary, modifier = Modifier.size(20.dp))
                }
            }
            val isInsideFlatFolder = folderBrowseMode == FolderBrowseMode.ALL_FOLDERS && selectedFlatFolder != null
            val currentLayout = if (isInsideFlatFolder || folderBrowseMode == FolderBrowseMode.FILE_SYSTEM) fileLayoutMode else folderLayoutMode
            Box(
                modifier = Modifier.size(36.dp).clip(RoundedCornerShape(10.dp)).background(colors.surfaceMuted).clickable {
                    val next = if (currentLayout == ItemLayoutMode.GRID) ItemLayoutMode.LIST else ItemLayoutMode.GRID
                    if (isInsideFlatFolder || folderBrowseMode == FolderBrowseMode.FILE_SYSTEM) {
                        onPathLayoutChange(fileLayoutPath, next)
                    } else {
                        onFolderLayoutChange(next)
                    }
                },
                contentAlignment = Alignment.Center,
            ) {
                Icon(if (currentLayout == ItemLayoutMode.GRID) AppIcons.ListView else AppIcons.GridView, contentDescription = "Switch layout", tint = colors.textPrimary, modifier = Modifier.size(18.dp))
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(7.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val showFolderSort = folderBrowseMode == FolderBrowseMode.FILE_SYSTEM || (folderBrowseMode == FolderBrowseMode.ALL_FOLDERS && selectedFlatFolder == null)
            val showFileSort = folderBrowseMode == FolderBrowseMode.FILE_SYSTEM || (folderBrowseMode == FolderBrowseMode.ALL_FOLDERS && selectedFlatFolder != null)
            if (showFolderSort) {
                Box {
                    SortPillButton("Folders", folderSortOrder.label, colors.primary) { onToggleFolderSortMenu(true) }
                    FolderSortDropdown(showFolderSortMenu, folderSortOrder, onFolderSortChange) { onToggleFolderSortMenu(false) }
                }
            }
            if (showFileSort) {
                Box {
                    SortPillButton("Files", fileSortOrder.label, colors.accentAmber) { onToggleFileSortMenu(true) }
                    FileSortDropdown(showFileSortMenu, fileSortOrder, onFileSortChange) { onToggleFileSortMenu(false) }
                }
            }
            FilterChipPill(if (showHiddenFiles) "Hidden: On" else "Hidden: Off", showHiddenFiles, onToggleHidden)
            QuickWatermarkPill(watermarkEnabled, onToggleWatermark, onOpenWatermarkSheet)
            MediaItemSizeControl(mediaItemSize, onMediaItemSizeChange)
        }

        if (folderBrowseMode == FolderBrowseMode.FILE_SYSTEM) {
            FileSystemBreadcrumbBar(currentFsPath, fsSubFolderCount, fsFileCount, onNavigateFsPath)
        } else if (selectedFlatFolder != null) {
            Row(
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(colors.primarySoft).padding(horizontal = 10.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(Modifier.clickable(onClick = onClearSelectedFlatFolder), verticalAlignment = Alignment.CenterVertically) {
                    Icon(AppIcons.ArrowBack, null, tint = colors.primary, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("All Folders", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = colors.primary)
                }
                Text("  /  ${selectedFlatFolder.relativePath.ifBlank { selectedFlatFolder.name }}", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = colors.primarySoftText, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun FilesToolbar(
    allowedCategories: Set<FileCategory>,
    activeCategoryFilter: FileCategory,
    onlyLargeFiles: Boolean,
    onlyStarred: Boolean,
    largeFileThresholdMb: Int,
    watermarkEnabled: Boolean,
    fileSortOrder: FileSortOrder,
    showFileSortMenu: Boolean,
    dateFilter: DateFilter,
    labelFilter: ColorLabel,
    itemCount: Int,
    timelineViewEnabled: Boolean,
    allowMultiSelect: Boolean,
    allSelected: Boolean,
    fileLayoutMode: ItemLayoutMode,
    mediaItemSize: MediaItemSize,
    onSelectCategory: (FileCategory) -> Unit,
    onToggleStarred: () -> Unit,
    onToggleLarge: () -> Unit,
    onToggleWatermark: () -> Unit,
    onOpenWatermarkSheet: () -> Unit,
    onToggleFileSortMenu: (Boolean) -> Unit,
    onFileSortChange: (FileSortOrder) -> Unit,
    onSelectDateFilter: (DateFilter) -> Unit,
    onSelectLabelFilter: (ColorLabel) -> Unit,
    onToggleTimeline: () -> Unit,
    onToggleSelectAll: () -> Unit,
    onToggleLayout: () -> Unit,
    onMediaItemSizeChange: (MediaItemSize) -> Unit,
) {
    val colors = AppTheme.colors
    Column(
        modifier = Modifier.fillMaxWidth().background(colors.surface).padding(start = 14.dp, end = 14.dp, top = 4.dp, bottom = 8.dp),
        verticalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            FileCategory.entries.forEach { cat ->
                if (allowedCategories.isNotEmpty() && cat != FileCategory.ALL && cat !in allowedCategories) return@forEach
                FilterChipPill(cat.label, activeCategoryFilter == cat && !onlyLargeFiles && !onlyStarred) { onSelectCategory(cat) }
            }
            FilterChipPill("Starred", onlyStarred, onToggleStarred)
            FilterChipPill("${largeFileThresholdMb}MB+", onlyLargeFiles, onToggleLarge)
            QuickWatermarkPill(watermarkEnabled, onToggleWatermark, onOpenWatermarkSheet)
        }
        Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            Box {
                SortPillButton("Sort", fileSortOrder.label, colors.accentAmber) { onToggleFileSortMenu(true) }
                FileSortDropdown(showFileSortMenu, fileSortOrder, onFileSortChange) { onToggleFileSortMenu(false) }
            }
            DateFilter.entries.filter { it != DateFilter.ANY || dateFilter != DateFilter.ANY }.forEach { df ->
                FilterChipPill(df.label, dateFilter == df) { onSelectDateFilter(df) }
            }
            ColorLabel.entries.filter { it != ColorLabel.NONE }.forEach { lbl ->
                val sel = labelFilter == lbl
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(if (sel) Color(lbl.hex).copy(alpha = 0.2f) else colors.surfaceMuted)
                        .border(1.dp, if (sel) Color(lbl.hex) else colors.border, RoundedCornerShape(999.dp))
                        .clickable { onSelectLabelFilter(lbl) }
                        .padding(horizontal = 9.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.size(8.dp).clip(CircleShape).background(Color(lbl.hex)))
                    Spacer(Modifier.width(4.dp))
                    Text(lbl.label, fontSize = 11.sp, color = colors.textPrimary)
                }
            }
            MediaItemSizeControl(mediaItemSize, onMediaItemSizeChange)
        }
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("$itemCount items", fontSize = 12.sp, color = colors.textSecondary, modifier = Modifier.weight(1f))
            FilterChipPill("Timeline", timelineViewEnabled, onToggleTimeline)
            Spacer(Modifier.width(4.dp))
            if (allowMultiSelect && itemCount > 0) {
                TextButton(
                    onClick = onToggleSelectAll,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                ) { Text(if (allSelected) "Clear All" else "Select All", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = colors.primary) }
            }
            if (!timelineViewEnabled) {
                Box(
                    modifier = Modifier.size(34.dp).clip(RoundedCornerShape(9.dp)).background(colors.surfaceMuted).clickable(onClick = onToggleLayout),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(if (fileLayoutMode == ItemLayoutMode.GRID) AppIcons.ListView else AppIcons.GridView, contentDescription = "Toggle layout", tint = colors.textPrimary, modifier = Modifier.size(17.dp))
                }
            }
        }
    }
}

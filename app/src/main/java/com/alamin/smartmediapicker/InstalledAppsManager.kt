package com.alamin.smartmediapicker

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.Settings
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import androidx.core.content.pm.PackageInfoCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

data class InstalledAppInfo(
    val packageName: String,
    val appName: String,
    val versionName: String,
    val versionCode: Long,
    val apkPath: String,
    val apkSizeBytes: Long,
    val isSystemApp: Boolean,
)

object InstalledAppsRepository {

    suspend fun loadUserApps(context: Context): List<InstalledAppInfo> = withContext(Dispatchers.IO) {
        val pm = context.packageManager
        val packages = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getInstalledPackages(PackageManager.PackageInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                pm.getInstalledPackages(0)
            }
        }.getOrDefault(emptyList())

        packages.mapNotNull { pkg ->
            val appInfo = pkg.applicationInfo ?: return@mapNotNull null
            val isSystem = (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0 &&
                (appInfo.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) == 0
            if (isSystem) return@mapNotNull null
            val apkPath = appInfo.sourceDir ?: return@mapNotNull null
            val apkFile = File(apkPath)
            val label = runCatching { pm.getApplicationLabel(appInfo).toString() }.getOrDefault(pkg.packageName)
            InstalledAppInfo(
                packageName = pkg.packageName,
                appName = label,
                versionName = pkg.versionName ?: "?",
                versionCode = PackageInfoCompat.getLongVersionCode(pkg),
                apkPath = apkPath,
                apkSizeBytes = if (apkFile.isFile) apkFile.length() else 0L,
                isSystemApp = false,
            )
        }.sortedBy { it.appName.lowercase(Locale.ROOT) }
    }

    suspend fun backupApkToDownloads(context: Context, app: InstalledAppInfo): Result<File> =
        withContext(Dispatchers.IO) {
            runCatching {
                val src = File(app.apkPath)
                check(src.isFile && src.canRead()) { "Cannot read APK source file." }
                val backupDir = File(
                    Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
                    "SmartFileManager_APKs",
                )
                if (!backupDir.exists()) backupDir.mkdirs()
                val safeName = app.appName.replace(Regex("[^A-Za-z0-9._-]"), "_").take(40).ifBlank { app.packageName }
                val dest = FileOpsManager.uniqueDestinationFile(backupDir, "${safeName}_v${app.versionName}.apk")
                FileOpsManager.copySingleFile(src, dest)
                FileOpsManager.scanPaths(context, listOf(dest.absolutePath))
                dest
            }
        }

    fun shareApk(context: Context, app: InstalledAppInfo): Result<Unit> = runCatching {
        val src = File(app.apkPath)
        check(src.isFile) { "APK file unavailable." }
        val tempDir = File(context.cacheDir, "apk_share").apply { mkdirs() }
        val safeName = app.appName.replace(Regex("[^A-Za-z0-9._-]"), "_").take(40).ifBlank { app.packageName }
        val tempApk = File(tempDir, "${safeName}_v${app.versionName}.apk")
        FileOpsManager.copySingleFile(src, tempApk)
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", tempApk)
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "application/vnd.android.package-archive"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(shareIntent, "Share ${app.appName} APK"))
    }

    fun openAppInfo(context: Context, packageName: String) {
        runCatching {
            val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.fromParts("package", packageName, null)
            }
            context.startActivity(intent)
        }
    }
}

@Composable
fun InstalledAppsScreen(
    searchQuery: String,
    onMessage: (String) -> Unit,
) {
    val colors = AppTheme.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var apps by remember { mutableStateOf<List<InstalledAppInfo>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var sortBySize by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        isLoading = true
        apps = InstalledAppsRepository.loadUserApps(context)
        isLoading = false
    }

    val displayed = remember(apps, searchQuery, sortBySize) {
        val q = searchQuery.trim().lowercase(Locale.ROOT)
        val filtered = if (q.isEmpty()) apps else apps.filter {
            it.appName.lowercase(Locale.ROOT).contains(q) || it.packageName.lowercase(Locale.ROOT).contains(q)
        }
        if (sortBySize) filtered.sortedByDescending { it.apkSizeBytes } else filtered
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                "${displayed.size} installed user apps",
                fontSize = 12.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = colors.textSecondary,
            )
            OutlinedButton(
                onClick = { sortBySize = !sortBySize },
                shape = RoundedCornerShape(999.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
            ) {
                Text(if (sortBySize) "Sort: Size ↓" else "Sort: Name A–Z", fontSize = 11.5.sp)
            }
        }

        if (isLoading) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = colors.primary)
            }
        } else if (displayed.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("No matching installed apps found", color = colors.textSecondary)
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 4.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(displayed, key = { it.packageName }) { app ->
                    InstalledAppRow(
                        app = app,
                        onBackup = {
                            scope.launch {
                                InstalledAppsRepository.backupApkToDownloads(context, app)
                                    .onSuccess { onMessage("Saved backup to Download/SmartFileManager_APKs/${it.name}") }
                                    .onFailure { onMessage("APK backup failed: ${it.message ?: "Check storage permission"}") }
                            }
                        },
                        onShare = {
                            InstalledAppsRepository.shareApk(context, app)
                                .onFailure { onMessage("Could not share APK: ${it.message}") }
                        },
                        onOpenInfo = { InstalledAppsRepository.openAppInfo(context, app.packageName) },
                    )
                }
            }
        }
    }
}

@Composable
private fun InstalledAppRow(
    app: InstalledAppInfo,
    onBackup: () -> Unit,
    onShare: () -> Unit,
    onOpenInfo: () -> Unit,
) {
    val colors = AppTheme.colors
    val context = LocalContext.current
    val icon by produceState<Bitmap?>(null, app.packageName) {
        value = AppMediaRepository.loadAppIcon(context, app.packageName)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(colors.surface)
            .border(1.dp, colors.border, RoundedCornerShape(14.dp))
            .clickable(onClick = onOpenInfo)
            .padding(11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier.size(44.dp).clip(RoundedCornerShape(11.dp)).background(colors.surfaceMuted),
            contentAlignment = Alignment.Center,
        ) {
            if (icon != null) {
                Image(
                    bitmap = icon!!.asImageBitmap(),
                    contentDescription = app.appName,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(11.dp)),
                )
            } else {
                Icon(AppIcons.PackageApk, contentDescription = null, tint = colors.primary, modifier = Modifier.size(22.dp))
            }
        }
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(app.appName, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, color = colors.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("v${app.versionName} • ${formatFileSize(app.apkSizeBytes)}", fontSize = 11.5.sp, color = colors.textSecondary)
            Text(app.packageName, fontSize = 10.sp, color = colors.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        IconButton(onClick = onBackup, modifier = Modifier.size(36.dp)) {
            Icon(AppIcons.Download, contentDescription = "Backup APK", tint = colors.primary, modifier = Modifier.size(18.dp))
        }
        IconButton(onClick = onShare, modifier = Modifier.size(36.dp)) {
            Icon(AppIcons.Share, contentDescription = "Share APK", tint = colors.textSecondary, modifier = Modifier.size(18.dp))
        }
    }
}

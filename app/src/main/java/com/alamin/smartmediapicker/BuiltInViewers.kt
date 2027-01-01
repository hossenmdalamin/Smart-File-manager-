package com.alamin.smartmediapicker

import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.media.MediaPlayer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.widget.MediaController
import android.widget.VideoView
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream

@Composable
fun ZoomableImagePager(
    images: List<FileEntry>,
    initialIndex: Int,
    applyWatermark: Boolean,
    watermarkConfig: WatermarkConfig,
    onActiveImageChanged: (FileEntry) -> Unit,
) {
    val safeImages = remember(images) { images.ifEmpty { emptyList() } }
    if (safeImages.isEmpty()) return
    val pagerState = rememberPagerState(
        initialPage = initialIndex.coerceIn(0, safeImages.lastIndex),
        pageCount = { safeImages.size },
    )
    LaunchedEffect(pagerState.currentPage, safeImages) {
        onActiveImageChanged(safeImages[pagerState.currentPage])
    }

    Box(Modifier.fillMaxSize()) {
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.fillMaxSize(),
        ) { page ->
            val imgItem = safeImages[page]
            ZoomableSingleImage(
                item = imgItem,
                applyWatermark = applyWatermark,
                watermarkConfig = watermarkConfig,
            )
        }
        if (safeImages.size > 1) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 8.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(Color(0xA60F172A))
                    .padding(horizontal = 10.dp, vertical = 4.dp),
            ) {
                Text(
                    "${pagerState.currentPage + 1} / ${safeImages.size}",
                    color = Color.White,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}

@Composable
private fun ZoomableSingleImage(
    item: FileEntry,
    applyWatermark: Boolean,
    watermarkConfig: WatermarkConfig,
) {
    val context = LocalContext.current
    var scale by remember(item.key) { mutableFloatStateOf(1f) }
    var offset by remember(item.key) { mutableStateOf(Offset.Zero) }

    val bitmap by produceState<Bitmap?>(null, item.uri, applyWatermark, watermarkConfig) {
        value = withContext(Dispatchers.IO) {
            val base = WatermarkEngine.decodeSampledBitmapWithExif(context, item.uri, 1440)
                ?: return@withContext null
            if (!applyWatermark) base
            else {
                val logo = if (watermarkConfig.mode != WatermarkMode.TEXT) {
                    WatermarkEngine.loadLogoBitmap(watermarkConfig.logoPath)
                } else null
                WatermarkEngine.applyWatermark(base, watermarkConfig, logo)
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(item.key) {
                detectTapGestures(
                    onDoubleTap = {
                        if (scale > 1.2f) {
                            scale = 1f
                            offset = Offset.Zero
                        } else {
                            scale = 2.5f
                        }
                    }
                )
            }
            .pointerInput(item.key) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    do {
                        val event = awaitPointerEvent()
                        val zoomChange = event.calculateZoom()
                        val panChange = event.calculatePan()
                        val pointerCount = event.changes.count { it.pressed }
                        if (pointerCount >= 2 || scale > 1.02f) {
                            val nextScale = (scale * zoomChange).coerceIn(1f, 5f)
                            if (pointerCount >= 2 || zoomChange != 1f || scale > 1.02f) {
                                scale = nextScale
                                offset = if (nextScale <= 1.02f) Offset.Zero else offset + panChange
                                event.changes.forEach { it.consume() }
                            }
                        }
                    } while (event.changes.any { it.pressed })
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap!!.asImageBitmap(),
                contentDescription = item.name,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer(
                        scaleX = scale,
                        scaleY = scale,
                        translationX = offset.x,
                        translationY = offset.y,
                    ),
            )
        } else {
            CircularProgressIndicator(color = Color(0xFF60A5FA))
        }
    }
}

@Composable
fun BuiltInVideoPlayer(
    item: FileEntry,
    onOpenExternally: () -> Unit,
) {
    val context = LocalContext.current
    var playbackError by remember(item.uri) { mutableStateOf<String?>(null) }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        if (playbackError != null) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(playbackError!!, color = Color(0xFFFCA5A5), textAlign = TextAlign.Center, fontSize = 13.5.sp)
                OutlinedButton(onClick = onOpenExternally, shape = RoundedCornerShape(12.dp)) {
                    Text("Open With External Player", color = Color.White)
                }
            }
        } else {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    val vv = VideoView(ctx)
                    val mc = MediaController(ctx)
                    mc.setAnchorView(vv)
                    vv.setMediaController(mc)
                    vv.setOnPreparedListener { mp ->
                        mp.isLooping = false
                        vv.start()
                    }
                    vv.setOnErrorListener { _, _, _ ->
                        playbackError = "Built-in player cannot decode this video format."
                        true
                    }
                    vv.setVideoURI(item.uri)
                    vv
                },
                onRelease = { vv -> runCatching { vv.stopPlayback() } },
            )
        }
    }
}

@Composable
fun BuiltInAudioPlayer(
    item: FileEntry,
    onOpenExternally: () -> Unit,
) {
    val context = LocalContext.current
    var player by remember(item.uri) { mutableStateOf<MediaPlayer?>(null) }
    var isPlaying by remember { mutableStateOf(false) }
    var positionMs by remember { mutableIntStateOf(0) }
    var durationMs by remember { mutableIntStateOf(item.durationMs.toInt().coerceAtLeast(1)) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    DisposableEffect(item.uri) {
        val mp = MediaPlayer()
        try {
            mp.setDataSource(context, item.uri)
            mp.setOnPreparedListener {
                durationMs = it.duration.coerceAtLeast(1)
                it.start()
                isPlaying = true
            }
            mp.setOnCompletionListener {
                isPlaying = false
                positionMs = 0
            }
            mp.setOnErrorListener { _, _, _ ->
                errorMsg = "Could not play this audio file."
                true
            }
            mp.prepareAsync()
            player = mp
        } catch (e: Exception) {
            errorMsg = e.message ?: "Audio playback failed."
            mp.release()
        }
        onDispose {
            runCatching {
                if (mp.isPlaying) mp.stop()
                mp.release()
            }
            player = null
        }
    }

    LaunchedEffect(isPlaying, player) {
        while (isPlaying && player != null) {
            positionMs = runCatching { player?.currentPosition ?: 0 }.getOrDefault(0)
            delay(300L)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(20.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(Color(0xFF111827))
            .border(1.dp, Color(0xFF283548), RoundedCornerShape(22.dp))
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier.size(74.dp).clip(CircleShape).background(Color(0x287C3AED)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(AppIcons.AudioNote, contentDescription = null, tint = Color(0xFFC4B5FD), modifier = Modifier.size(36.dp))
        }
        Spacer(Modifier.height(14.dp))
        Text(item.name, color = Color.White, fontSize = 15.5.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
        Spacer(Modifier.height(4.dp))
        Text("${item.formattedSize} • ${item.mimeType}", color = Color(0xFF94A3B8), fontSize = 12.sp)
        Spacer(Modifier.height(16.dp))
        if (errorMsg != null) {
            Text(errorMsg!!, color = Color(0xFFFCA5A5), fontSize = 12.5.sp)
            Spacer(Modifier.height(10.dp))
            OutlinedButton(onClick = onOpenExternally) { Text("Open With App", color = Color.White) }
        } else {
            Slider(
                value = (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f),
                onValueChange = { frac ->
                    val target = (frac * durationMs).toInt()
                    positionMs = target
                    runCatching { player?.seekTo(target) }
                },
                colors = SliderDefaults.colors(thumbColor = Color(0xFF60A5FA), activeTrackColor = Color(0xFF60A5FA)),
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(formatDuration(positionMs.toLong()), color = Color(0xFF94A3B8), fontSize = 11.5.sp)
                Text(formatDuration(durationMs.toLong()), color = Color(0xFF94A3B8), fontSize = 11.5.sp)
            }
            Spacer(Modifier.height(12.dp))
            Button(
                onClick = {
                    val mp = player ?: return@Button
                    if (isPlaying) {
                        runCatching { mp.pause() }
                        isPlaying = false
                    } else {
                        runCatching { mp.start() }
                        isPlaying = true
                    }
                },
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2563EB)),
                modifier = Modifier.height(48.dp),
            ) {
                Text(if (isPlaying) "Pause" else "Play", color = Color.White, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(horizontal = 16.dp))
            }
        }
    }
}

@Composable
fun BuiltInPdfViewer(
    item: FileEntry,
    onOpenExternally: () -> Unit,
) {
    val context = LocalContext.current
    var pageCount by remember(item.uri) { mutableIntStateOf(0) }
    var errorMsg by remember(item.uri) { mutableStateOf<String?>(null) }
    var pfd by remember(item.uri) { mutableStateOf<ParcelFileDescriptor?>(null) }
    var renderer by remember(item.uri) { mutableStateOf<PdfRenderer?>(null) }

    val rendererLock = remember(item.uri) { Any() }
    var isClosed by remember(item.uri) { mutableStateOf(false) }

    DisposableEffect(item.uri) {
        val openedPfd = runCatching {
            val absFile = File(item.absolutePath)
            if (absFile.isFile && absFile.canRead()) {
                ParcelFileDescriptor.open(absFile, ParcelFileDescriptor.MODE_READ_ONLY)
            } else {
                context.contentResolver.openFileDescriptor(item.uri, "r")
            }
        }.getOrNull()

        if (openedPfd == null) {
            errorMsg = "Could not open PDF document."
        } else {
            runCatching {
                val r = PdfRenderer(openedPfd)
                pfd = openedPfd
                renderer = r
                pageCount = r.pageCount
                isClosed = false
            }.onFailure {
                errorMsg = "PDF is encrypted or unreadable: ${it.message ?: "error"}"
                runCatching { openedPfd.close() }
            }
        }

        onDispose {
            synchronized(rendererLock) {
                isClosed = true
                runCatching { renderer?.close() }
                runCatching { pfd?.close() }
                renderer = null
                pfd = null
            }
        }
    }

    if (errorMsg != null) {
        Column(
            modifier = Modifier.fillMaxSize().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(errorMsg!!, color = Color(0xFFFCA5A5), textAlign = TextAlign.Center, fontSize = 13.5.sp)
            Spacer(Modifier.height(12.dp))
            OutlinedButton(onClick = onOpenExternally) { Text("Open With PDF App", color = Color.White) }
        }
        return
    }

    val activeRenderer = renderer ?: run {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = Color(0xFF60A5FA))
        }
        return
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Text(
                "$pageCount page(s) • Built-in PDF Viewer",
                color = Color(0xFF94A3B8),
                fontSize = 12.sp,
                modifier = Modifier.fillMaxWidth(),
                textAlign = TextAlign.Center,
            )
        }
        items(pageCount) { pageIndex ->
            val pageBitmap by produceState<Bitmap?>(null, activeRenderer, pageIndex) {
                value = withContext(Dispatchers.IO) {
                    runCatching {
                        synchronized(rendererLock) {
                            if (isClosed) return@withContext null
                            activeRenderer.openPage(pageIndex).use { page ->
                                val targetW = 1080
                                val scale = targetW.toFloat() / page.width.coerceAtLeast(1)
                                val targetH = (page.height * scale).toInt().coerceIn(200, 2200)
                                val bmp = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
                                bmp.eraseColor(android.graphics.Color.WHITE)
                                page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                                bmp
                            }
                        }
                    }.getOrNull()
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color.White),
                contentAlignment = Alignment.Center,
            ) {
                if (pageBitmap != null) {
                    Image(
                        bitmap = pageBitmap!!.asImageBitmap(),
                        contentDescription = "Page ${pageIndex + 1}",
                        contentScale = ContentScale.FillWidth,
                        modifier = Modifier.fillMaxWidth(),
                    )
                } else {
                    Box(Modifier.fillMaxWidth().height(260.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = Color(0xFF2563EB))
                    }
                }
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(8.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(Color(0x990F172A))
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                ) {
                    Text("${pageIndex + 1} / $pageCount", color = Color.White, fontSize = 10.5.sp)
                }
            }
        }
    }
}

@Composable
fun BuiltInTextViewer(
    item: FileEntry,
    onOpenExternally: () -> Unit,
) {
    val context = LocalContext.current
    var query by remember { mutableStateOf("") }

    val textResult by produceState<Pair<String, Boolean>?>(null, item.uri, item.absolutePath) {
        value = withContext(Dispatchers.IO) {
            val maxBytes = 512 * 1024
            runCatching {
                val file = File(item.absolutePath)
                val bytes = if (file.isFile && file.canRead()) {
                    file.inputStream().use { readUpToBytes(it, maxBytes + 1) }
                } else {
                    context.contentResolver.openInputStream(item.uri)?.use { readUpToBytes(it, maxBytes + 1) }
                        ?: throw IllegalStateException("Cannot read file")
                }
                val truncated = bytes.size > maxBytes
                val body = bytes.copyOf(minOf(bytes.size, maxBytes)).toString(Charsets.UTF_8)
                body to truncated
            }.getOrElse {
                ("Could not read text content: ${it.message ?: "error"}") to false
            }
        }
    }

    val content = textResult?.first ?: "Loading…"
    val truncated = textResult?.second == true
    val filteredText = remember(content, query) {
        if (query.isBlank()) content
        else content.lineSequence()
            .filter { it.contains(query, ignoreCase = true) }
            .joinToString("\n")
            .ifBlank { "No matching lines for \"$query\"" }
    }
    val matchCount = remember(content, query) {
        if (query.isBlank()) 0
        else content.lineSequence().count { it.contains(query, ignoreCase = true) }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(12.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xFF0F172A))
            .border(1.dp, Color(0xFF283548), RoundedCornerShape(14.dp))
            .padding(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Search inside file…", fontSize = 12.sp, color = Color(0xFF94A3B8)) },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            if (query.isNotBlank()) {
                Text("$matchCount", color = Color(0xFF60A5FA), fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
            OutlinedButton(onClick = onOpenExternally, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)) {
                Text("Edit", color = Color.White, fontSize = 12.sp)
            }
        }
        if (truncated) {
            Spacer(Modifier.height(6.dp))
            Text("Showing first 512 KB of large file.", color = Color(0xFFFBBF24), fontSize = 11.sp)
        }
        Spacer(Modifier.height(10.dp))
        Box(modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())) {
            Text(
                text = filteredText,
                color = Color(0xFFE2E8F0),
                fontSize = 12.sp,
                fontFamily = FontFamily.Monospace,
                lineHeight = 18.sp,
            )
        }
    }
}

private fun readUpToBytes(input: InputStream, limit: Int): ByteArray {
    val out = ByteArrayOutputStream(minOf(limit, 16 * 1024))
    val buf = ByteArray(8 * 1024)
    var remaining = limit
    while (remaining > 0) {
        val read = input.read(buf, 0, minOf(buf.size, remaining))
        if (read == -1) break
        out.write(buf, 0, read)
        remaining -= read
    }
    return out.toByteArray()
}

@Composable
fun FilePreviewViewerBody(
    item: FileEntry,
    siblingImages: List<FileEntry>,
    applyWatermark: Boolean,
    watermarkConfig: WatermarkConfig,
    onActiveImageChanged: (FileEntry) -> Unit,
    onOpenExternally: () -> Unit,
) {
    when {
        item.isImage -> {
            val images = remember(siblingImages, item.key) {
                if (siblingImages.any { it.key == item.key }) siblingImages else listOf(item)
            }
            val startIdx = remember(images, item.key) {
                images.indexOfFirst { it.key == item.key }.coerceAtLeast(0)
            }
            ZoomableImagePager(
                images = images,
                initialIndex = startIdx,
                applyWatermark = applyWatermark,
                watermarkConfig = watermarkConfig,
                onActiveImageChanged = onActiveImageChanged,
            )
        }
        item.isVideo -> BuiltInVideoPlayer(item = item, onOpenExternally = onOpenExternally)
        CleanAnalyzer.isAudioFile(item) -> BuiltInAudioPlayer(item = item, onOpenExternally = onOpenExternally)
        CleanAnalyzer.isPdfFile(item.extension, item.mimeType) -> BuiltInPdfViewer(item = item, onOpenExternally = onOpenExternally)
        CleanAnalyzer.isTextViewable(item.extension, item.mimeType) -> BuiltInTextViewer(item = item, onOpenExternally = onOpenExternally)
        else -> {
            val catColor = fileCategoryColor(item.category)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(Color(0xFF111827))
                    .border(1.dp, Color(0xFF283548), RoundedCornerShape(20.dp))
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    Modifier.size(72.dp).clip(RoundedCornerShape(18.dp)).background(catColor.copy(alpha = 0.18f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(AppIcons.forFileCategory(item.category), null, tint = catColor, modifier = Modifier.size(36.dp))
                }
                Spacer(Modifier.height(14.dp))
                Text(item.name, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                Spacer(Modifier.height(6.dp))
                Text("${item.category.label} • ${item.formattedSize} • ${item.mimeType}", color = Color(0xFF94A3B8), fontSize = 12.sp, textAlign = TextAlign.Center)
                Spacer(Modifier.height(16.dp))
                OutlinedButton(onClick = onOpenExternally, shape = RoundedCornerShape(12.dp)) {
                    Icon(AppIcons.ExternalOpen, null, tint = Color.White, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Open With App", color = Color.White)
                }
            }
        }
    }
}

@Composable
fun TimelineFileCollectionContent(
    files: List<FileEntry>,
    selectedKeys: List<String>,
    mediaItemSize: MediaItemSize = MediaItemSize.MEDIUM,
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
    val colors = AppTheme.colors
    val sections = remember(files) { CleanAnalyzer.groupRecentTimeline(files) }
    if (sections.isEmpty()) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("No files in timeline", color = colors.textSecondary, fontSize = 13.5.sp)
        }
        return
    }
    LazyColumn(
        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 8.dp, bottom = bottomPaddingDp.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        sections.forEach { sec ->
            item(key = "tl_hdr_${sec.label}") {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(sec.label, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = colors.primary)
                    Text("${sec.items.size} items", fontSize = 11.sp, color = colors.textMuted)
                }
            }
            items(sec.items.size, key = { "tl_${sec.label}_${sec.items[it].key}" }) { i ->
                val item = sec.items[i]
                val idx = selectedKeys.indexOf(item.key)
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
    }
}

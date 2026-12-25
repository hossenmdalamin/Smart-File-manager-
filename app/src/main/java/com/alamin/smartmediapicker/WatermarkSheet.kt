package com.alamin.smartmediapicker

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WatermarkSettingsSheet(
    config: WatermarkConfig,
    samplePhoto: FileEntry?,
    onConfigChange: (WatermarkConfig) -> Unit,
    onPickLogo: () -> Unit,
    onRemoveLogo: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = AppTheme.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val context = LocalContext.current

    val baseBitmap by produceState<Bitmap?>(null, samplePhoto?.uri) {
        value = withContext(Dispatchers.IO) {
            val loaded = samplePhoto?.let {
                WatermarkEngine.decodeSampledBitmapWithExif(context, it.uri, 640)
            }
            loaded ?: createSampleGradientBitmap()
        }
    }

    val logoBitmap by produceState<Bitmap?>(null, config.logoPath) {
        value = withContext(Dispatchers.IO) {
            WatermarkEngine.loadLogoBitmap(config.logoPath)
        }
    }

    // Debounce preview rendering so dragging size/opacity sliders stays silky smooth
    val previewBitmap by produceState<Bitmap?>(
        initialValue = baseBitmap,
        baseBitmap,
        logoBitmap,
        config,
    ) {
        val base = baseBitmap ?: return@produceState
        delay(60L)
        value = withContext(Dispatchers.Default) {
            if (!config.enabled) base else WatermarkEngine.applyWatermark(base, config, logoBitmap)
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.surface,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .padding(bottom = 20.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = "Auto-Watermark Settings",
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Bold,
                        color = colors.textPrimary,
                    )
                    Text(
                        text = "Automatically stamp photos before sending",
                        fontSize = 12.sp,
                        color = colors.textSecondary,
                    )
                }
                Spacer(Modifier.width(12.dp))
                Switch(
                    checked = config.enabled,
                    onCheckedChange = { onConfigChange(config.copy(enabled = it)) },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = colors.activeGreen,
                        uncheckedThumbColor = Color.White,
                        uncheckedTrackColor = Color(0xFF94A3B8),
                    ),
                )
            }

            Spacer(Modifier.height(14.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9.5f)
                    .clip(RoundedCornerShape(16.dp))
                    .background(colors.surfaceMuted)
                    .border(1.dp, colors.border, RoundedCornerShape(16.dp)),
                contentAlignment = Alignment.Center,
            ) {
                previewBitmap?.let { bmp ->
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = "Watermark preview",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(10.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(Color(0xB30F172A))
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                ) {
                    Text(
                        text = if (config.enabled) "Live Preview • ON" else "Live Preview • OFF",
                        color = Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }

            Spacer(Modifier.height(10.dp))
            Text(
                text = "Original photos on your phone are never altered or deleted. Watermark is applied only to the shared copy (videos are sent as-is).",
                fontSize = 11.5.sp,
                color = colors.textSecondary,
                lineHeight = 16.sp,
            )

            Spacer(Modifier.height(16.dp))
            SectionLabel("Watermark Type")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                WatermarkMode.entries.forEach { mode ->
                    SelectableChip(
                        label = mode.label,
                        selected = config.mode == mode,
                        onClick = { onConfigChange(config.copy(mode = mode)) },
                    )
                }
            }

            if (config.mode != WatermarkMode.LOGO) {
                Spacer(Modifier.height(14.dp))
                SectionLabel("Watermark Text")
                OutlinedTextField(
                    value = config.text,
                    onValueChange = { onConfigChange(config.copy(text = it.take(60))) },
                    placeholder = { Text("e.g. © Your Name or Brand") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    listOf("© My Name", "Original", "Sample", "Do Not Copy").forEach { preset ->
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(colors.surfaceMuted)
                                .clickable { onConfigChange(config.copy(text = preset)) }
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                        ) {
                            Text(preset, fontSize = 12.sp, color = colors.textPrimary)
                        }
                    }
                }
            }

            if (config.mode != WatermarkMode.TEXT) {
                Spacer(Modifier.height(14.dp))
                SectionLabel("Logo Image (PNG / JPG)")
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.surfaceMuted)
                        .border(1.dp, colors.border, RoundedCornerShape(12.dp))
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(colors.surface)
                            .border(1.dp, colors.border, RoundedCornerShape(10.dp)),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (logoBitmap != null) {
                            Image(
                                bitmap = logoBitmap!!.asImageBitmap(),
                                contentDescription = "Selected logo",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.fillMaxSize().padding(4.dp),
                            )
                        } else {
                            Icon(
                                AppIcons.ImageIcon,
                                contentDescription = null,
                                tint = colors.textMuted,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = if (logoBitmap != null) "Logo selected" else "No logo set",
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Medium,
                            color = colors.textPrimary,
                        )
                        Text(
                            text = "Transparent PNG works best",
                            fontSize = 11.5.sp,
                            color = colors.textSecondary,
                        )
                    }
                    OutlinedButton(
                        onClick = onPickLogo,
                        shape = RoundedCornerShape(10.dp),
                    ) {
                        Text(if (logoBitmap != null) "Change" else "Choose", fontSize = 12.5.sp)
                    }
                    if (logoBitmap != null) {
                        TextButton(onClick = onRemoveLogo) {
                            Text("Remove", color = colors.danger, fontSize = 12.sp)
                        }
                    }
                }
            }

            Spacer(Modifier.height(14.dp))
            SectionLabel("Style")
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                WatermarkStyle.entries.forEach { style ->
                    SelectableChip(
                        label = style.label,
                        selected = config.style == style,
                        onClick = { onConfigChange(config.copy(style = style)) },
                    )
                }
            }

            Spacer(Modifier.height(14.dp))
            SectionLabel("Position")
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                WatermarkPosition.entries.forEach { pos ->
                    val selected = config.position == pos
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (selected) colors.primarySoft else colors.surfaceMuted)
                            .border(
                                width = if (selected) 1.5.dp else 1.dp,
                                color = if (selected) colors.primary else colors.border,
                                shape = RoundedCornerShape(12.dp),
                            )
                            .clickable { onConfigChange(config.copy(position = pos)) }
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = pos.shortLabel,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (selected) colors.primary else colors.textSecondary,
                            )
                            Text(
                                text = pos.label.replace(" ", "\n"),
                                fontSize = 9.5.sp,
                                lineHeight = 11.sp,
                                textAlign = TextAlign.Center,
                                color = if (selected) colors.primarySoftText else colors.textSecondary,
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                SectionLabel("Size")
                Text(
                    "${(config.sizePercent * 100).roundToInt()}%",
                    fontSize = 12.5.sp,
                    color = colors.primary,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            Slider(
                value = config.sizePercent,
                onValueChange = { onConfigChange(config.copy(sizePercent = it)) },
                valueRange = 0f..1f,
                colors = SliderDefaults.colors(
                    thumbColor = colors.primary,
                    activeTrackColor = colors.primary,
                ),
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                SectionLabel("Opacity")
                Text(
                    "${(config.opacityPercent * 100).roundToInt()}%",
                    fontSize = 12.5.sp,
                    color = colors.primary,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            Slider(
                value = config.opacityPercent,
                onValueChange = { onConfigChange(config.copy(opacityPercent = it)) },
                valueRange = 0.2f..1f,
                colors = SliderDefaults.colors(
                    thumbColor = colors.primary,
                    activeTrackColor = colors.primary,
                ),
            )

            Spacer(Modifier.height(12.dp))
            Button(
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth().height(50.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = colors.primary),
            ) {
                Text("Save & Close", fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        fontSize = 13.sp,
        fontWeight = FontWeight.SemiBold,
        color = AppTheme.colors.textPrimary,
        modifier = Modifier.padding(bottom = 6.dp),
    )
}

@Composable
private fun SelectableChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val colors = AppTheme.colors
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) colors.primarySoft else colors.surfaceMuted)
            .border(
                width = if (selected) 1.5.dp else 1.dp,
                color = if (selected) colors.primary else colors.border,
                shape = RoundedCornerShape(12.dp),
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 9.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = if (selected) colors.primarySoftText else colors.textPrimary,
        )
    }
}

private fun createSampleGradientBitmap(): Bitmap {
    val bmp = Bitmap.createBitmap(640, 380, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    val paint = Paint().apply {
        shader = LinearGradient(
            0f, 0f, 640f, 380f,
            intArrayOf(0xFF2563EB.toInt(), 0xFF1D4ED8.toInt(), 0xFF0F172A.toInt()),
            null,
            Shader.TileMode.CLAMP,
        )
    }
    canvas.drawRect(0f, 0f, 640f, 380f, paint)
    val circlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x33FDE68A }
    canvas.drawCircle(160f, 115f, 60f, circlePaint)
    val hillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x44000000 }
    canvas.drawCircle(480f, 410f, 230f, hillPaint)
    canvas.drawCircle(120f, 420f, 200f, hillPaint)
    return bmp
}

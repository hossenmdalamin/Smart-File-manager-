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
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun FolderIconSheet(
    folder: FolderEntry,
    currentCustomization: FolderCustomization,
    onApply: (FolderCustomization) -> Unit,
    onPickCustomImage: () -> Unit,
    onReset: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = AppTheme.colors
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var draft by remember(folder.id, currentCustomization) {
        mutableStateOf(currentCustomization)
    }

    val coverThumb by produceState<Bitmap?>(null, folder.coverUri) {
        value = folder.coverUri?.let {
            ThumbnailCache.load(context, "f_edit_${folder.id}", it, folder.coverIsVideo, 220)
        }
    }

    val customThumb by produceState<Bitmap?>(null, draft.customImagePath) {
        value = draft.customImagePath?.let { ThumbnailCache.loadLocalImage(it, 220) }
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
            ) {
                FolderBadgePreview(
                    customization = draft,
                    coverBitmap = coverThumb,
                    customBitmap = customThumb,
                    sizeDp = 56,
                )
                Spacer(Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Customize Folder Icon",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = colors.textPrimary,
                    )
                    Text(
                        text = folder.relativePath.ifBlank { folder.name },
                        fontSize = 12.sp,
                        color = colors.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            Spacer(Modifier.height(18.dp))

            Text(
                text = "Icon Mode",
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = colors.textPrimary,
                modifier = Modifier.padding(bottom = 8.dp),
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf(
                    FolderIconStyle.THUMBNAIL to "Auto Cover",
                    FolderIconStyle.PRESET to "Icon & Color",
                    FolderIconStyle.CUSTOM_IMAGE to "Custom Photo",
                ).forEach { (style, label) ->
                    val selected = draft.style == style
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
                            .clickable {
                                if (style == FolderIconStyle.CUSTOM_IMAGE && draft.customImagePath == null) {
                                    onPickCustomImage()
                                } else {
                                    draft = draft.copy(style = style)
                                }
                            }
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = label,
                            fontSize = 12.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = if (selected) colors.primarySoftText else colors.textPrimary,
                        )
                    }
                }
            }

            if (draft.style == FolderIconStyle.PRESET) {
                Spacer(Modifier.height(16.dp))
                Text(
                    text = "Choose Icon",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.textPrimary,
                    modifier = Modifier.padding(bottom = 8.dp),
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FolderPresetIcon.entries.forEach { preset ->
                        val selected = draft.presetIcon == preset
                        val tintColor = Color(draft.colorHex)
                        Column(
                            modifier = Modifier
                                .width(72.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (selected) tintColor.copy(alpha = 0.16f) else colors.surfaceMuted)
                                .border(
                                    width = if (selected) 1.5.dp else 1.dp,
                                    color = if (selected) tintColor else colors.border,
                                    shape = RoundedCornerShape(12.dp),
                                )
                                .clickable { draft = draft.copy(presetIcon = preset) }
                                .padding(vertical = 10.dp, horizontal = 4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Icon(
                                imageVector = AppIcons.forFolderPreset(preset),
                                contentDescription = preset.label,
                                tint = tintColor,
                                modifier = Modifier.size(22.dp),
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = preset.label,
                                fontSize = 10.5.sp,
                                color = colors.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }

                Spacer(Modifier.height(16.dp))
                Text(
                    text = "Accent Color",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.textPrimary,
                    modifier = Modifier.padding(bottom = 8.dp),
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    FolderColor.entries.forEach { fc ->
                        val selected = draft.colorHex == fc.hex
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(Color(fc.hex))
                                .border(
                                    width = if (selected) 3.dp else 0.dp,
                                    color = if (selected) colors.textPrimary else Color.Transparent,
                                    shape = CircleShape,
                                )
                                .clickable { draft = draft.copy(colorHex = fc.hex) },
                            contentAlignment = Alignment.Center,
                        ) {
                            if (selected) {
                                Icon(
                                    AppIcons.Check,
                                    contentDescription = fc.label,
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }
            }

            if (draft.style == FolderIconStyle.CUSTOM_IMAGE) {
                Spacer(Modifier.height(16.dp))
                OutlinedButton(
                    onClick = onPickCustomImage,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                ) {
                    Icon(AppIcons.ImageIcon, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (draft.customImagePath != null) "Choose Another Photo" else "Pick Photo from Gallery",
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }

            Spacer(Modifier.height(20.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(onClick = onReset) {
                    Text("Reset Default", color = colors.textSecondary, fontSize = 13.sp)
                }
                Spacer(Modifier.weight(1f))
                Button(
                    onClick = { onApply(draft) },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = colors.primary),
                    modifier = Modifier.height(48.dp),
                ) {
                    Text("Apply Icon", fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
fun FolderBadgePreview(
    customization: FolderCustomization,
    coverBitmap: Bitmap?,
    customBitmap: Bitmap?,
    sizeDp: Int,
) {
    val colors = AppTheme.colors
    val shape = RoundedCornerShape(14.dp)
    val accent = Color(customization.colorHex)

    Box(
        modifier = Modifier
            .size(sizeDp.dp)
            .clip(shape)
            .background(
                when (customization.style) {
                    FolderIconStyle.PRESET -> accent.copy(alpha = 0.16f)
                    else -> colors.surfaceMuted
                }
            )
            .border(1.dp, colors.border, shape),
        contentAlignment = Alignment.Center,
    ) {
        when (customization.style) {
            FolderIconStyle.PRESET -> {
                Icon(
                    imageVector = AppIcons.forFolderPreset(customization.presetIcon),
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size((sizeDp * 0.52f).dp),
                )
            }
            FolderIconStyle.CUSTOM_IMAGE -> {
                if (customBitmap != null) {
                    Image(
                        bitmap = customBitmap.asImageBitmap(),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Icon(
                        imageVector = AppIcons.Folder,
                        contentDescription = null,
                        tint = colors.primary,
                        modifier = Modifier.size((sizeDp * 0.52f).dp),
                    )
                }
            }
            FolderIconStyle.THUMBNAIL -> {
                if (coverBitmap != null) {
                    Image(
                        bitmap = coverBitmap.asImageBitmap(),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Icon(
                        imageVector = AppIcons.Folder,
                        contentDescription = null,
                        tint = colors.primary,
                        modifier = Modifier.size((sizeDp * 0.52f).dp),
                    )
                }
            }
        }
    }
}

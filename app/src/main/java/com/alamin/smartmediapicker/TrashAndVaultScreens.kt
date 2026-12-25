package com.alamin.smartmediapicker

import android.net.Uri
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun TrashScreen(
    entries: List<TrashEntry>,
    onBack: () -> Unit,
    onRestore: (TrashEntry) -> Unit,
    onDeleteForever: (TrashEntry) -> Unit,
    onEmptyTrash: () -> Unit,
) {
    val colors = AppTheme.colors
    var confirmEmpty by remember { mutableStateOf(false) }
    var confirmDeleteEntry by remember { mutableStateOf<TrashEntry?>(null) }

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
            Column(modifier = Modifier.weight(1f)) {
                Text("Trash", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = colors.textPrimary)
                Text("${entries.size} items • Auto-deletes after 30 days", fontSize = 11.5.sp, color = colors.textSecondary)
            }
            if (entries.isNotEmpty()) {
                TextButton(onClick = { confirmEmpty = true }) {
                    Text("Empty", color = colors.danger, fontWeight = FontWeight.Bold)
                }
            }
        }

        if (entries.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(AppIcons.Trash, contentDescription = null, tint = colors.textMuted, modifier = Modifier.size(48.dp))
                    Spacer(Modifier.height(12.dp))
                    Text("Trash is empty", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = colors.textPrimary)
                    Spacer(Modifier.height(4.dp))
                    Text("Items moved to Trash stay here safely for 30 days.", fontSize = 13.sp, color = colors.textSecondary, textAlign = TextAlign.Center)
                }
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(entries, key = { it.trashId }) { entry ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(colors.surface)
                            .border(1.dp, colors.border, RoundedCornerShape(14.dp))
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier.size(42.dp).clip(RoundedCornerShape(10.dp)).background(colors.surfaceMuted),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = if (entry.isDirectory) AppIcons.Folder else AppIcons.Document,
                                contentDescription = null,
                                tint = colors.danger,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(entry.originalName, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, color = colors.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                text = "${formatFileSize(entry.sizeBytes)} • ${entry.daysRemaining}d left",
                                fontSize = 11.5.sp,
                                color = if (entry.daysRemaining <= 5) colors.danger else colors.textSecondary,
                            )
                        }
                        IconButton(onClick = { onRestore(entry) }) {
                            Icon(AppIcons.Restore, contentDescription = "Restore", tint = colors.primary, modifier = Modifier.size(20.dp))
                        }
                        IconButton(onClick = { confirmDeleteEntry = entry }) {
                            Icon(AppIcons.Trash, contentDescription = "Delete forever", tint = colors.danger, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
    }

    if (confirmEmpty) {
        AlertDialog(
            onDismissRequest = { confirmEmpty = false },
            title = { Text("Empty Trash?", fontWeight = FontWeight.Bold) },
            text = { Text("Permanently delete all ${entries.size} item(s) in Trash? This cannot be undone.") },
            confirmButton = {
                Button(
                    onClick = {
                        confirmEmpty = false
                        onEmptyTrash()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = colors.danger),
                ) { Text("Delete Forever", color = Color.White) }
            },
            dismissButton = { TextButton(onClick = { confirmEmpty = false }) { Text("Cancel") } },
        )
    }

    confirmDeleteEntry?.let { entry ->
        AlertDialog(
            onDismissRequest = { confirmDeleteEntry = null },
            title = { Text("Delete Permanently?", fontWeight = FontWeight.Bold) },
            text = { Text("Permanently remove \"${entry.originalName}\"? This cannot be undone.") },
            confirmButton = {
                Button(
                    onClick = {
                        confirmDeleteEntry = null
                        onDeleteForever(entry)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = colors.danger),
                ) { Text("Delete Forever", color = Color.White) }
            },
            dismissButton = { TextButton(onClick = { confirmDeleteEntry = null }) { Text("Cancel") } },
        )
    }
}

@Composable
fun SafeFolderScreen(
    vaultEntries: List<SafeVaultEntry>,
    biometricEnabled: Boolean,
    biometricAvailable: Boolean,
    onBack: () -> Unit,
    onTriggerBiometric: (onSuccess: () -> Unit) -> Unit,
    onAddFileToVault: () -> Unit,
    onOpenVaultEntry: (SafeVaultEntry) -> Unit,
    onExportVaultEntry: (SafeVaultEntry) -> Unit,
    onRemoveVaultEntry: (SafeVaultEntry) -> Unit,
    onPinUpdated: () -> Unit,
) {
    val colors = AppTheme.colors
    val context = LocalContext.current
    var hasPin by remember { mutableStateOf(SafeFolderManager.hasPin(context)) }
    var unlocked by remember { mutableStateOf(false) }
    var pinInput by remember { mutableStateOf("") }
    var confirmPinInput by remember { mutableStateOf("") }
    var pinError by remember { mutableStateOf("") }

    LaunchedEffect(hasPin, biometricEnabled, biometricAvailable) {
        if (hasPin && !unlocked && biometricEnabled && biometricAvailable) {
            onTriggerBiometric { unlocked = true }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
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
            Column(modifier = Modifier.weight(1f)) {
                Text("Safe Folder", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = colors.textPrimary)
                Text(
                    text = if (unlocked) "Unlocked • ${vaultEntries.size} private files" else "Protected by PIN${if (biometricEnabled) " & Fingerprint" else ""}",
                    fontSize = 11.5.sp,
                    color = colors.textSecondary,
                )
            }
            if (unlocked) {
                Button(
                    onClick = onAddFileToVault,
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = colors.primary),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                ) {
                    Text("+ Add", fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }

        if (!hasPin) {
            // Setup PIN
            Column(
                modifier = Modifier.fillMaxSize().padding(28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Box(Modifier.size(64.dp).clip(CircleShape).background(colors.primarySoft), contentAlignment = Alignment.Center) {
                    Icon(AppIcons.Lock, contentDescription = null, tint = colors.primary, modifier = Modifier.size(30.dp))
                }
                Spacer(Modifier.height(16.dp))
                Text("Set Up Safe Folder PIN", fontSize = 19.sp, fontWeight = FontWeight.Bold, color = colors.textPrimary)
                Spacer(Modifier.height(6.dp))
                Text("Create a 4–6 digit PIN to lock private copies inside the app vault.", fontSize = 13.sp, color = colors.textSecondary, textAlign = TextAlign.Center)
                Spacer(Modifier.height(18.dp))
                OutlinedTextField(
                    value = pinInput,
                    onValueChange = { pinInput = it.filter(Char::isDigit).take(6); pinError = "" },
                    label = { Text("Enter 4–6 digit PIN") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = confirmPinInput,
                    onValueChange = { confirmPinInput = it.filter(Char::isDigit).take(6); pinError = "" },
                    label = { Text("Confirm PIN") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (pinError.isNotEmpty()) {
                    Spacer(Modifier.height(6.dp))
                    Text(pinError, color = colors.danger, fontSize = 12.sp)
                }
                Spacer(Modifier.height(18.dp))
                Button(
                    onClick = {
                        when {
                            pinInput.length < 4 -> pinError = "PIN must be at least 4 digits"
                            pinInput != confirmPinInput -> pinError = "PINs do not match"
                            else -> {
                                SafeFolderManager.setPin(context, pinInput)
                                hasPin = true
                                unlocked = true
                                pinInput = ""
                                confirmPinInput = ""
                                onPinUpdated()
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = colors.primary),
                ) {
                    Text("Save PIN & Open Vault", fontWeight = FontWeight.SemiBold)
                }
            }
        } else if (!unlocked) {
            // Unlock Screen
            Column(
                modifier = Modifier.fillMaxSize().padding(28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Box(Modifier.size(64.dp).clip(CircleShape).background(colors.primarySoft), contentAlignment = Alignment.Center) {
                    Icon(AppIcons.Shield, contentDescription = null, tint = colors.primary, modifier = Modifier.size(30.dp))
                }
                Spacer(Modifier.height(16.dp))
                Text("Unlock Safe Folder", fontSize = 19.sp, fontWeight = FontWeight.Bold, color = colors.textPrimary)
                Spacer(Modifier.height(16.dp))
                OutlinedTextField(
                    value = pinInput,
                    onValueChange = { pinInput = it.filter(Char::isDigit).take(6); pinError = "" },
                    label = { Text("Enter PIN") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (pinError.isNotEmpty()) {
                    Spacer(Modifier.height(6.dp))
                    Text(pinError, color = colors.danger, fontSize = 12.sp)
                }
                Spacer(Modifier.height(16.dp))
                Button(
                    onClick = {
                        if (SafeFolderManager.verifyPin(context, pinInput)) {
                            unlocked = true
                            pinInput = ""
                        } else {
                            pinError = "Incorrect PIN. Try again."
                        }
                    },
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = colors.primary),
                ) {
                    Text("Unlock", fontWeight = FontWeight.SemiBold)
                }
                if (biometricEnabled && biometricAvailable) {
                    Spacer(Modifier.height(12.dp))
                    OutlinedButton(
                        onClick = { onTriggerBiometric { unlocked = true } },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                    ) {
                        Icon(AppIcons.Fingerprint, contentDescription = null, tint = colors.primary, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Use Fingerprint / Biometric")
                    }
                }
            }
        } else {
            // Unlocked Vault Contents
            if (vaultEntries.isEmpty()) {
                Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(AppIcons.Lock, contentDescription = null, tint = colors.textMuted, modifier = Modifier.size(46.dp))
                        Spacer(Modifier.height(12.dp))
                        Text("Vault is empty", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = colors.textPrimary)
                        Spacer(Modifier.height(4.dp))
                        Text("Add files from here or any file menu. Safe Folder keeps a private copy inside the app.", fontSize = 12.5.sp, color = colors.textSecondary, textAlign = TextAlign.Center)
                    }
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(vaultEntries, key = { it.id }) { entry ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(colors.surface)
                                .border(1.dp, colors.border, RoundedCornerShape(14.dp))
                                .clickable { onOpenVaultEntry(entry) }
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(Modifier.size(42.dp).clip(RoundedCornerShape(10.dp)).background(colors.primarySoft), contentAlignment = Alignment.Center) {
                                Icon(AppIcons.Shield, contentDescription = null, tint = colors.primary, modifier = Modifier.size(20.dp))
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(entry.originalName, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, color = colors.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(formatFileSize(entry.sizeBytes), fontSize = 11.5.sp, color = colors.textSecondary)
                            }
                            IconButton(onClick = { onExportVaultEntry(entry) }) {
                                Icon(AppIcons.ExternalOpen, contentDescription = "Export copy", tint = colors.primary, modifier = Modifier.size(18.dp))
                            }
                            IconButton(onClick = { onRemoveVaultEntry(entry) }) {
                                Icon(AppIcons.Trash, contentDescription = "Remove from vault", tint = colors.danger, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SafFolderBrowserScreen(
    treeUri: Uri,
    onBack: () -> Unit,
    onOpenSafEntry: (SafEntry) -> Unit,
) {
    val colors = AppTheme.colors
    val context = LocalContext.current
    var stack by remember(treeUri) { mutableStateOf<List<Pair<String?, String>>>(listOf(null to (treeUri.lastPathSegment?.substringAfterLast(':') ?: "Folder"))) }
    val current = stack.last()
    val entries by produceState<List<SafEntry>>(emptyList(), treeUri, current.first) {
        value = AppMediaRepository.listSafChildren(context, treeUri, current.first)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(colors.surface)
                .border(0.5.dp, colors.border)
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = {
                    if (stack.size > 1) stack = stack.dropLast(1) else onBack()
                },
                modifier = Modifier.size(48.dp),
            ) {
                Icon(AppIcons.ArrowBack, contentDescription = "Back", tint = colors.textPrimary)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(current.second, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = colors.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("SAF Folder • ${entries.size} items", fontSize = 11.5.sp, color = colors.textSecondary)
            }
        }

        if (entries.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("Empty or unreadable folder", color = colors.textSecondary)
            }
        } else {
            LazyColumn(contentPadding = PaddingValues(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(entries, key = { it.documentId }) { item ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(colors.surface)
                            .border(1.dp, colors.border, RoundedCornerShape(12.dp))
                            .clickable {
                                if (item.isDirectory) {
                                    stack = stack + (item.documentId to item.name)
                                } else {
                                    onOpenSafEntry(item)
                                }
                            }
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = if (item.isDirectory) AppIcons.Folder else AppIcons.Document,
                            contentDescription = null,
                            tint = if (item.isDirectory) colors.primary else colors.textSecondary,
                            modifier = Modifier.size(22.dp),
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(item.name, fontSize = 13.5.sp, fontWeight = FontWeight.Medium, color = colors.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            if (!item.isDirectory) Text(formatFileSize(item.sizeBytes), fontSize = 11.sp, color = colors.textSecondary)
                        }
                    }
                }
            }
        }
    }
}

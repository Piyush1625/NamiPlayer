package com.namiplayer.app.ui.screens.vault

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.EnhancedEncryption
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.namiplayer.app.data.model.MediaFormatters
import com.namiplayer.app.ui.components.NamiEmptyState
import com.namiplayer.app.ui.theme.NamiCoral
import com.namiplayer.app.ui.theme.NamiGreen
import com.namiplayer.app.ui.theme.OledBorder
import com.namiplayer.app.ui.theme.OledCard
import com.namiplayer.app.ui.theme.OledSurface
import com.namiplayer.app.ui.theme.PureBlack
import com.namiplayer.app.ui.theme.TextPrimary
import com.namiplayer.app.ui.theme.TextSecondary
import com.namiplayer.app.viewmodel.VaultViewModel

@Composable
fun PrivateVaultScreen(
    vaultViewModel: VaultViewModel,
    onPlayPrivateVideo: (Uri, String) -> Unit,
    onClose: () -> Unit
) {
    val accent = MaterialTheme.colorScheme.primary
    val uiState by vaultViewModel.uiState.collectAsState()
    val items by vaultViewModel.vaultItems.collectAsState()
    val context = LocalContext.current
    var showDecoyPinDialog by remember { mutableStateOf(false) }

    val importPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri -> if (uri != null) vaultViewModel.importFileUri(uri) }

    fun triggerBiometricPrompt() {
        val activity = context as? FragmentActivity ?: return
        val bm = BiometricManager.from(activity)
        val canAuth = bm.canAuthenticate(
            BiometricManager.Authenticators.BIOMETRIC_STRONG or BiometricManager.Authenticators.BIOMETRIC_WEAK
        )
        if (canAuth != BiometricManager.BIOMETRIC_SUCCESS) return

        val executor = ContextCompat.getMainExecutor(activity)
        val prompt = BiometricPrompt(
            activity,
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    vaultViewModel.unlockViaBiometric()
                }
            }
        )
        val promptInfo = BiometricPrompt.PromptInfo.Builder()
            .setTitle("Unlock Nami Private Vault")
            .setSubtitle("Verify identity to access AES-256 encrypted videos")
            .setNegativeButtonText("Use PIN")
            .build()
        prompt.authenticate(promptInfo)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(PureBlack)
    ) {
        // Nami Music-Style Compact Vault Header (intentionally never reveals Decoy mode)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 6.dp, end = 6.dp, top = 8.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            IconButton(onClick = { vaultViewModel.lockVault(); onClose() }, modifier = Modifier.size(34.dp)) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = TextPrimary, modifier = Modifier.size(20.dp))
            }
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text("Private Vault", color = TextPrimary, fontSize = 19.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.3).sp)
                Text(
                    text = if (uiState.isUnlocked) "${items.size} · AES-256" else "AES-256",
                    color = if (uiState.isUnlocked) NamiGreen else TextSecondary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(bottom = 2.dp)
                )
            }
            if (uiState.isUnlocked) {
                if (!uiState.isDecoySession) {
                    IconButton(onClick = { showDecoyPinDialog = true }, modifier = Modifier.size(34.dp)) {
                        Icon(Icons.Rounded.Key, "Decoy PIN", tint = TextSecondary, modifier = Modifier.size(19.dp))
                    }
                }
                IconButton(onClick = { importPicker.launch(arrayOf("video/*")) }, modifier = Modifier.size(34.dp)) {
                    Icon(Icons.Rounded.Add, "Import Private Video", tint = accent, modifier = Modifier.size(21.dp))
                }
                IconButton(onClick = { vaultViewModel.lockVault() }, modifier = Modifier.size(34.dp)) {
                    Icon(Icons.Rounded.Lock, "Lock Vault", tint = TextPrimary, modifier = Modifier.size(18.dp))
                }
            }
        }
        HorizontalDivider(thickness = 0.5.dp, color = Color.White.copy(alpha = 0.08f))

        if (!uiState.isUnlocked) {
            var enteredPin by remember { mutableStateOf("") }
            var firstPinForSetup by remember { mutableStateOf<String?>(null) }
            var setupMismatch by remember { mutableStateOf<String?>(null) }

            LaunchedEffect(uiState.pinError) {
                if (uiState.pinError != null) enteredPin = ""
            }

            Column(
                modifier = Modifier.fillMaxSize().padding(horizontal = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clip(CircleShape)
                        .background(accent.copy(alpha = 0.14f))
                        .border(1.2.dp, accent.copy(alpha = 0.55f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.Shield, null, tint = accent, modifier = Modifier.size(36.dp))
                }

                Spacer(Modifier.height(16.dp))

                val headline = when {
                    !uiState.isPinConfigured && firstPinForSetup == null -> "Create a 4-Digit Vault PIN"
                    !uiState.isPinConfigured && firstPinForSetup != null -> "Confirm Your Vault PIN"
                    else -> "Enter Vault PIN"
                }
                Text(headline, style = MaterialTheme.typography.titleLarge, color = TextPrimary, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(6.dp))
                Text(
                    text = setupMismatch ?: uiState.pinError ?: "AES-256-CTR hardware encrypted vault excluded from gallery & backups",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (setupMismatch != null || uiState.pinError != null) NamiCoral else TextSecondary
                )

                Spacer(Modifier.height(22.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    repeat(4) { idx ->
                        val filled = idx < enteredPin.length
                        Box(
                            modifier = Modifier
                                .size(16.dp)
                                .clip(CircleShape)
                                .background(if (filled) accent else Color.Transparent)
                                .border(1.5.dp, if (filled) accent else OledBorder, CircleShape)
                        )
                    }
                }

                Spacer(Modifier.height(28.dp))

                val rows = listOf(
                    listOf("1", "2", "3"),
                    listOf("4", "5", "6"),
                    listOf("7", "8", "9"),
                    listOf("BIO", "0", "DEL")
                )

                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    rows.forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                            row.forEach { key ->
                                when (key) {
                                    "BIO" -> {
                                        KeypadButton(enabled = uiState.isPinConfigured && uiState.biometricEnabled, onClick = { triggerBiometricPrompt() }) {
                                            Icon(Icons.Rounded.Fingerprint, "Biometric", tint = accent, modifier = Modifier.size(28.dp))
                                        }
                                    }
                                    "DEL" -> {
                                        KeypadButton(enabled = enteredPin.isNotEmpty(), onClick = { enteredPin = enteredPin.dropLast(1) }) {
                                            Icon(Icons.AutoMirrored.Rounded.Backspace, "Delete", tint = TextSecondary)
                                        }
                                    }
                                    else -> {
                                        KeypadButton(
                                            enabled = true,
                                            onClick = {
                                                if (enteredPin.length < 4) {
                                                    val next = enteredPin + key
                                                    enteredPin = next
                                                    setupMismatch = null
                                                    if (next.length == 4) {
                                                        if (!uiState.isPinConfigured) {
                                                            if (firstPinForSetup == null) {
                                                                firstPinForSetup = next
                                                                enteredPin = ""
                                                            } else if (firstPinForSetup == next) {
                                                                vaultViewModel.createPin(next)
                                                                enteredPin = ""
                                                                firstPinForSetup = null
                                                            } else {
                                                                setupMismatch = "PINs did not match. Try again."
                                                                firstPinForSetup = null
                                                                enteredPin = ""
                                                            }
                                                        } else {
                                                            vaultViewModel.verifyPin(next)
                                                        }
                                                    }
                                                }
                                            }
                                        ) {
                                            Text(key, fontSize = 22.sp, fontWeight = FontWeight.SemiBold, color = TextPrimary)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } else {
            if (uiState.isBusy) {
                Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = accent)
                }
            }

            if (items.isEmpty()) {
                NamiEmptyState(
                    icon = Icons.Rounded.LockOpen,
                    title = "Private Vault is Empty",
                    subtitle = "Files imported here are encrypted with AES-256-CTR via Android Keystore and streamed in memory with zero unencrypted copies on disk.",
                    actionLabel = "Import & Encrypt Video",
                    onAction = { importPicker.launch(arrayOf("video/*")) }
                )
            } else {
                LazyColumn(contentPadding = PaddingValues(top = 4.dp, bottom = 96.dp)) {
                    items(items, key = { it.id }) { item ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(60.dp)
                                .drawBehind {
                                    drawLine(
                                        color = Color.White.copy(alpha = 0.06f),
                                        start = Offset(70.dp.toPx(), size.height - 0.5f),
                                        end = Offset(size.width - 16.dp.toPx(), size.height - 0.5f),
                                        strokeWidth = 0.8f
                                    )
                                }
                                .clickable { onPlayPrivateVideo(vaultViewModel.getPlayableUri(item), item.originalTitle) }
                                .padding(start = 16.dp, end = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(accent.copy(alpha = 0.14f))
                                    .border(0.6.dp, accent.copy(alpha = 0.38f), RoundedCornerShape(8.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Rounded.PlayArrow, null, tint = accent, modifier = Modifier.size(21.dp))
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(item.originalTitle, color = TextPrimary, fontSize = 13.5.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Spacer(Modifier.height(1.dp))
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                    if (item.isEncrypted) {
                                        Icon(Icons.Rounded.EnhancedEncryption, null, tint = NamiGreen, modifier = Modifier.size(12.dp))
                                        Text("AES-256", color = NamiGreen, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                                    }
                                    Text(
                                        "· ${MediaFormatters.formatDuration(item.durationMs)} · ${MediaFormatters.formatFileSize(item.sizeBytes)}",
                                        fontSize = 11.sp,
                                        color = TextSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Box(
                                modifier = Modifier.size(32.dp).clip(CircleShape).clickable { vaultViewModel.restoreToPublicGallery(item) },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Rounded.Restore, "Decrypt & Restore", tint = accent, modifier = Modifier.size(18.dp))
                            }
                            Box(
                                modifier = Modifier.size(32.dp).clip(CircleShape).clickable { vaultViewModel.deleteItemPermanently(item) },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Rounded.DeleteOutline, "Delete Permanently", tint = NamiCoral, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }
    }

    if (showDecoyPinDialog) {
        var draftPin by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showDecoyPinDialog = false },
            containerColor = OledSurface,
            title = { Text("Decoy Vault PIN", color = TextPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = if (uiState.isDecoyPinConfigured) {
                            "A Decoy PIN is active. Entering it opens a separate decoy vault that hides your real encrypted videos."
                        } else {
                            "Set an optional secondary 4-digit PIN. Entering it opens a clean decoy vault instead of your real encrypted files."
                        },
                        color = TextSecondary,
                        fontSize = 12.5.sp
                    )
                    OutlinedTextField(
                        value = draftPin,
                        onValueChange = { draftPin = it.filter { c -> c.isDigit() }.take(4) },
                        label = { Text("4-Digit Decoy PIN") },
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (draftPin.length == 4) {
                            vaultViewModel.saveDecoyPin(draftPin)
                            showDecoyPinDialog = false
                        }
                    }
                ) { Text("Save Decoy PIN", color = accent, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                Row {
                    if (uiState.isDecoyPinConfigured) {
                        TextButton(onClick = { vaultViewModel.clearDecoyPin(); showDecoyPinDialog = false }) {
                            Text("Remove", color = NamiCoral)
                        }
                    }
                    TextButton(onClick = { showDecoyPinDialog = false }) { Text("Cancel") }
                }
            }
        )
    }
}

@Composable
private fun KeypadButton(
    enabled: Boolean,
    onClick: () -> Unit,
    content: @Composable () -> Unit
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = CircleShape,
        color = if (enabled) OledCard else Color.Transparent,
        border = if (enabled) BorderStroke(1.dp, OledBorder) else null,
        modifier = Modifier.size(68.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            if (enabled) content()
        }
    }
}

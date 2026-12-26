package com.namiplayer.app.ui.screens.network

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.namiplayer.app.data.model.MediaFormatters
import com.namiplayer.app.data.model.NetworkProtocol
import com.namiplayer.app.ui.components.NamiBrandHeader
import com.namiplayer.app.ui.components.NamiGlassChip
import com.namiplayer.app.ui.components.NamiSwitch
import com.namiplayer.app.ui.components.NamiUnderlineTabs
import com.namiplayer.app.ui.theme.NamiCoral
import com.namiplayer.app.ui.theme.NamiGreen
import com.namiplayer.app.ui.theme.OledBorder
import com.namiplayer.app.ui.theme.OledCard
import com.namiplayer.app.ui.theme.OledSurface
import com.namiplayer.app.ui.theme.TextPrimary
import com.namiplayer.app.ui.theme.TextSecondary
import com.namiplayer.app.viewmodel.NetworkViewModel

@Composable
fun NetworkScreen(
    networkViewModel: NetworkViewModel,
    onPlayStream: (Uri, String, String, String, String) -> Unit,
    onBack: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val accent = MaterialTheme.colorScheme.primary
    val onBg = MaterialTheme.colorScheme.onBackground
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val hairline = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
    val sources by networkViewModel.savedSources.collectAsState()
    val browserState by networkViewModel.browserState.collectAsState()
    val wifiStatus by networkViewModel.wifiStatus.collectAsState()

    var quickUrl by remember { mutableStateOf("") }
    var showAddServerDialog by remember { mutableStateOf(false) }
    var sectionFilter by remember { mutableIntStateOf(0) } // 0=All, 1=SMB & NAS, 2=Cast TV, 3=Wi-Fi

    // Active SMBv2/v3 or WebDAV Directory Browser View
    if (browserState.activeSource != null) {
        androidx.activity.compose.BackHandler { networkViewModel.navigateUpDirectory() }
        val source = browserState.activeSource!!
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { networkViewModel.navigateUpDirectory() }) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Up", tint = TextPrimary)
                }
                Column(Modifier.weight(1f)) {
                    Text(source.name, style = MaterialTheme.typography.titleLarge, color = TextPrimary, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(browserState.currentUrl, style = MaterialTheme.typography.labelSmall, color = accent, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }

            browserState.downloadingName?.let { name ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = OledCard,
                    border = BorderStroke(1.dp, accent),
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)
                ) {
                    Column(Modifier.padding(12.dp)) {
                        Text("Downloading $name (${(browserState.downloadProgress * 100).toInt()}%)", color = accent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(6.dp))
                        LinearProgressIndicator(progress = { browserState.downloadProgress }, modifier = Modifier.fillMaxWidth(), color = accent)
                    }
                }
            }

            if (browserState.isLoading) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = accent)
                }
            } else if (browserState.error != null) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text("Connection Error", color = NamiCoral, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(6.dp))
                    Text(browserState.error!!, color = TextSecondary, style = MaterialTheme.typography.bodySmall)
                    Spacer(Modifier.height(12.dp))
                    OutlinedButton(onClick = { networkViewModel.closeBrowser() }) { Text("Back to Network Hub") }
                }
            } else {
                LazyColumn(contentPadding = PaddingValues(top = 2.dp, bottom = 120.dp)) {
                    items(browserState.entries, key = { it.fullUrl }) { entry ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(58.dp)
                                .drawBehind {
                                    drawLine(
                                        color = hairline,
                                        start = Offset(68.dp.toPx(), size.height - 0.5f),
                                        end = Offset(size.width - 16.dp.toPx(), size.height - 0.5f),
                                        strokeWidth = 0.8f
                                    )
                                }
                                .clickable {
                                    if (entry.isDirectory) {
                                        networkViewModel.navigateIntoDirectory(entry)
                                    } else {
                                        onPlayStream(
                                            Uri.parse(entry.fullUrl),
                                            entry.name,
                                            source.username,
                                            source.password,
                                            source.customHeaders
                                        )
                                    }
                                }
                                .padding(start = 16.dp, end = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (entry.isDirectory) accent.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceVariant)
                                    .border(0.6.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f), RoundedCornerShape(8.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (entry.isDirectory) Icons.Rounded.Folder else Icons.Rounded.Videocam,
                                    contentDescription = null,
                                    tint = if (entry.isDirectory) accent else onBg,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(entry.name, color = onBg, fontSize = 13.5.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                if (!entry.isDirectory && entry.sizeBytes > 0) {
                                    Text(MediaFormatters.formatFileSize(entry.sizeBytes), fontSize = 11.sp, color = muted)
                                }
                            }
                            if (!entry.isDirectory) {
                                Box(
                                    modifier = Modifier
                                        .size(32.dp)
                                        .clip(CircleShape)
                                        .clickable { networkViewModel.downloadRemoteFile(entry) },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Rounded.CloudDownload, "Download from NAS", tint = accent, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
        return
    }

    val showSmbSection = sectionFilter == 0 || sectionFilter == 1
    val showCastSection = sectionFilter == 0 || sectionFilter == 2
    val showWifiSection = sectionFilter == 0 || sectionFilter == 3
    val filteredSources = if (showSmbSection) sources else emptyList()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = if (onBack != null) 6.dp else 16.dp, end = 6.dp, top = 8.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (onBack != null) {
                    IconButton(onClick = onBack, modifier = Modifier.size(34.dp)) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = onBg, modifier = Modifier.size(20.dp))
                    }
                }
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Text(
                        text = "Network",
                        color = onBg,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.3).sp
                    )
                    Text(
                        text = "${sources.size}",
                        color = muted,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(bottom = 2.dp)
                    )
                }
                IconButton(onClick = { showAddServerDialog = true }, modifier = Modifier.size(34.dp)) {
                    Icon(Icons.Rounded.Add, "Add Server", tint = accent, modifier = Modifier.size(21.dp))
                }
            }
        }

        item {
            NamiUnderlineTabs(
                options = listOf("All", "SMB & NAS", "Cast TV", "Wi-Fi"),
                selectedIndex = sectionFilter,
                onSelected = { sectionFilter = it },
                accent = accent
            )
        }

        // 1. Direct Stream URL Card
        if (showSmbSection) {
            item {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = OledCard,
                    border = BorderStroke(0.6.dp, OledBorder),
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)
                ) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Rounded.Link, null, tint = accent, modifier = Modifier.size(19.dp))
                            Text("Play Network Stream URL", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        }
                        OutlinedTextField(
                            value = quickUrl,
                            onValueChange = { quickUrl = it },
                            placeholder = { Text("https://, smb://192.168.1.5/Movies/ep.mkv, rtsp://") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = {
                                    if (quickUrl.isNotBlank()) {
                                        val clean = quickUrl.trim()
                                        val title = clean.substringAfterLast('/').substringBefore('?').ifBlank { "Network Stream" }
                                        onPlayStream(Uri.parse(clean), title, "", "", "")
                                    }
                                },
                                enabled = quickUrl.isNotBlank(),
                                modifier = Modifier.weight(1f),
                                colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = Color.White)
                            ) {
                                Icon(Icons.Rounded.PlayArrow, null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Stream Now", fontWeight = FontWeight.Bold)
                            }
                            OutlinedButton(
                                onClick = {
                                    if (quickUrl.isNotBlank()) {
                                        val proto = if (quickUrl.trim().startsWith("smb://", ignoreCase = true)) NetworkProtocol.SMB_SHARE else NetworkProtocol.HTTP_STREAM
                                        networkViewModel.saveNetworkSource(
                                            name = quickUrl.trim().substringAfterLast('/').substringBefore('?').ifBlank { "Saved Stream" },
                                            protocol = proto,
                                            url = quickUrl.trim()
                                        )
                                    }
                                },
                                enabled = quickUrl.isNotBlank()
                            ) {
                                Text("Bookmark", color = accent)
                            }
                        }
                    }
                }
            }
        }

        // 2. Smart TV / DLNA Renderer Discovery Card + System Wireless Display
        if (showCastSection) {
            item {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = OledCard,
                    border = BorderStroke(0.6.dp, OledBorder),
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)
                ) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                modifier = Modifier.weight(1f).padding(end = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Rounded.Cast, null, tint = accent, modifier = Modifier.size(19.dp))
                                Column {
                                    Text("DLNA / Smart TV Casting", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                    Text("Cast local videos or mirror display to Smart TVs", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                                }
                            }
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = { networkViewModel.scanDlnaDevices() },
                                enabled = !browserState.isScanningDlna,
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(if (browserState.isScanningDlna) "Scanning..." else "Scan DLNA TVs", color = accent, fontSize = 12.sp)
                            }
                            OutlinedButton(
                                onClick = {
                                    runCatching {
                                        context.startActivity(Intent(Settings.ACTION_CAST_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                                    }.onFailure {
                                        runCatching {
                                            context.startActivity(Intent(Settings.ACTION_WIFI_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                                        }
                                    }
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Rounded.Tv, null, tint = accent, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(5.dp))
                                Text("Wireless Display", color = accent, fontSize = 12.sp)
                            }
                        }
                        if (browserState.dlnaDevices.isNotEmpty()) {
                            browserState.dlnaDevices.forEach { dev ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(Color(0xFF1A1A1F))
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(Icons.Rounded.Tv, null, tint = NamiGreen, modifier = Modifier.size(18.dp))
                                    Column {
                                        Text(dev.friendlyName, color = TextPrimary, fontSize = 13.5.sp, fontWeight = FontWeight.Medium)
                                        Text("Ready for DLNA Casting inside any video", color = TextSecondary, fontSize = 11.sp)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 3. Embedded Wi-Fi Transfer Server Card (Full-Row Toggleable)
        if (showWifiSection) {
            item {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (wifiStatus.isRunning) accent.copy(alpha = 0.10f) else OledCard,
                    border = BorderStroke(0.6.dp, if (wifiStatus.isRunning) accent.copy(alpha = 0.75f) else OledBorder),
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)
                ) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .toggleable(value = wifiStatus.isRunning, role = Role.Switch) {
                                    networkViewModel.toggleWifiTransfer()
                                },
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                modifier = Modifier.weight(1f).padding(end = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Rounded.Wifi, null, tint = if (wifiStatus.isRunning) NamiGreen else accent, modifier = Modifier.size(19.dp))
                                Column {
                                    Text("Wi-Fi Transfer", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                    Text(
                                        if (wifiStatus.isRunning) "Server Live on Local Network" else "Send videos & music from PC browser",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (wifiStatus.isRunning) NamiGreen else TextSecondary
                                    )
                                }
                            }
                            NamiSwitch(
                                checked = wifiStatus.isRunning,
                                onCheckedChange = null,
                                accent = NamiGreen
                            )
                        }

                        AnimatedVisibility(visible = wifiStatus.isRunning && wifiStatus.url.isNotBlank()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Color.Black.copy(alpha = 0.55f))
                                    .padding(12.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text("Open this URL on your PC / Tablet browser:", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                                    Spacer(Modifier.height(4.dp))
                                    Text(wifiStatus.url, style = MaterialTheme.typography.titleLarge, color = accent, fontWeight = FontWeight.Bold)
                                }
                            }
                        }

                        if (wifiStatus.transferredFiles.isNotEmpty()) {
                            Text("Received: ${wifiStatus.transferredFiles.take(3).joinToString(", ")}", style = MaterialTheme.typography.labelSmall, color = accent)
                        }
                    }
                }
            }
        }

        // 4. Saved Servers (SMBv2/v3, WebDAV, Streams)
        if (showSmbSection) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("SMB / NAS, WebDAV & Saved Streams", style = MaterialTheme.typography.titleMedium, color = TextPrimary, fontWeight = FontWeight.SemiBold)
                    TextButton(onClick = { showAddServerDialog = true }) {
                        Text("+ Add Server", color = accent)
                    }
                }
            }

            if (filteredSources.isEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = OledCard,
                        border = BorderStroke(0.8.dp, OledBorder),
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)
                    ) {
                        Column(Modifier.padding(18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(Icons.Rounded.Cloud, null, tint = accent, modifier = Modifier.size(30.dp))
                            Spacer(Modifier.height(8.dp))
                            Text("Connect SMBv2/v3 LAN Shares & WebDAV NAS", color = TextPrimary, fontWeight = FontWeight.SemiBold)
                            Spacer(Modifier.height(4.dp))
                            Text(
                                "Browse Windows/Mac/Synology/TrueNAS folders and stream 4K MKV & FLAC directly with full seeking.",
                                color = TextSecondary,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
            }
        }

        if (filteredSources.isNotEmpty()) {
            items(filteredSources, key = { it.id }) { source ->
                val proto = runCatching { NetworkProtocol.valueOf(source.protocol) }.getOrDefault(NetworkProtocol.HTTP_STREAM)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(60.dp)
                        .drawBehind {
                            drawLine(
                                color = hairline,
                                start = Offset(70.dp.toPx(), size.height - 0.5f),
                                end = Offset(size.width - 16.dp.toPx(), size.height - 0.5f),
                                strokeWidth = 0.8f
                            )
                        }
                        .clickable {
                            when (proto) {
                                NetworkProtocol.WEBDAV, NetworkProtocol.SMB_SHARE -> networkViewModel.openRemoteSource(source)
                                else -> onPlayStream(Uri.parse(source.url), source.name, source.username, source.password, source.customHeaders)
                            }
                        }
                        .padding(start = 16.dp, end = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(accent.copy(alpha = 0.14f))
                            .border(0.6.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(8.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (proto == NetworkProtocol.HTTP_STREAM) Icons.Rounded.Link else Icons.Rounded.Dns,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(source.name, color = onBg, fontSize = 14.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Spacer(Modifier.height(1.dp))
                        Text("${proto.label} · ${source.url}", fontSize = 11.5.sp, color = muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .clickable { networkViewModel.deleteSource(source) },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.DeleteOutline, "Delete", tint = muted, modifier = Modifier.size(17.dp))
                    }
                }
            }
        }
    }

    if (showAddServerDialog) {
        var name by remember { mutableStateOf("") }
        var url by remember { mutableStateOf("") }
        var user by remember { mutableStateOf("") }
        var pass by remember { mutableStateOf("") }
        var protocol by remember { mutableStateOf(NetworkProtocol.SMB_SHARE) }

        AlertDialog(
            onDismissRequest = { showAddServerDialog = false },
            containerColor = OledSurface,
            title = { Text("Add Network Server", color = TextPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        NetworkProtocol.entries.forEach { p ->
                            NamiGlassChip(
                                label = when (p) {
                                    NetworkProtocol.HTTP_STREAM -> "URL"
                                    NetworkProtocol.WEBDAV -> "WebDAV"
                                    NetworkProtocol.SMB_SHARE -> "SMB v2/v3"
                                },
                                selected = protocol == p,
                                onClick = { protocol = p }
                            )
                        }
                    }
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Display Name") }, singleLine = true)
                    OutlinedTextField(
                        value = url,
                        onValueChange = { url = it },
                        label = {
                            Text(
                                when (protocol) {
                                    NetworkProtocol.SMB_SHARE -> "SMB Share (smb://192.168.1.50/Movies)"
                                    NetworkProtocol.WEBDAV -> "WebDAV URL (http://nas:5005/videos)"
                                    NetworkProtocol.HTTP_STREAM -> "Stream URL (https://...)"
                                }
                            )
                        },
                        singleLine = true
                    )
                    OutlinedTextField(value = user, onValueChange = { user = it }, label = { Text("Username (blank for guest)") }, singleLine = true)
                    OutlinedTextField(
                        value = pass,
                        onValueChange = { pass = it },
                        label = { Text("Password (optional)") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation()
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (url.isNotBlank()) {
                        networkViewModel.saveNetworkSource(name, protocol, url, user, pass)
                        showAddServerDialog = false
                    }
                }) { Text("Save", color = accent, fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { showAddServerDialog = false }) { Text("Cancel") } }
        )
    }
}

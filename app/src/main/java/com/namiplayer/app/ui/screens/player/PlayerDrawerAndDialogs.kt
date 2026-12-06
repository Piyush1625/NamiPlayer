package com.namiplayer.app.ui.screens.player

import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.automirrored.rounded.ViewList
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.GifBox
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.ViewCarousel
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.namiplayer.app.data.local.VideoBookmarkEntity
import com.namiplayer.app.data.model.ClipExportFormat
import com.namiplayer.app.data.model.MediaFormatters
import com.namiplayer.app.data.model.PlayerShortcutItem
import com.namiplayer.app.data.preferences.NamiSettings
import com.namiplayer.app.player.PlayerUiState
import com.namiplayer.app.player.ThumbnailExtractor
import com.namiplayer.app.ui.components.NamiAdaptiveSheet
import com.namiplayer.app.ui.components.NamiGlassChip
import com.namiplayer.app.ui.components.NamiSlimRangeSlider
import com.namiplayer.app.ui.components.NamiSwitch
import com.namiplayer.app.ui.theme.NamiCoral
import com.namiplayer.app.ui.theme.OledBorder
import com.namiplayer.app.ui.theme.OledCard
import com.namiplayer.app.ui.theme.OledSurface
import com.namiplayer.app.ui.theme.TextPrimary
import com.namiplayer.app.ui.theme.TextSecondary

/**
 * Right-Side Slide-In Player Panel:
 * 4-column circular icon grid + NamiSwitch toggles + Shortcut Checkboxes.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PlayerSideDrawer(
    uiState: PlayerUiState,
    settings: NamiSettings,
    onDismiss: () -> Unit,
    onAspectRatio: () -> Unit,
    onLongPressSpeed: () -> Unit,
    onDisplaySettings: () -> Unit,
    onPlaylists: () -> Unit,
    onNetworkStream: () -> Unit,
    onInformation: () -> Unit,
    onShare: () -> Unit,
    onCutClip: () -> Unit,
    onBookmarks: () -> Unit,
    onChapters: () -> Unit,
    onScenes: () -> Unit,
    onCastDlna: () -> Unit,
    onTutorial: () -> Unit,
    onMoreTools: () -> Unit,
    onToggleVideoDisplay: () -> Unit,
    onToggleShortcutsVisible: (Boolean) -> Unit,
    onToggleShortcutItem: (PlayerShortcutItem) -> Unit
) {
    val accent = MaterialTheme.colorScheme.primary
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .fillMaxHeight()
            .clickable(onClick = onDismiss)
    ) {
        Surface(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .fillMaxHeight()
                .width(340.dp)
                .clickable(enabled = false) {},
            color = Color(0xEB0E0F12),
            border = BorderStroke(0.8.dp, Color.White.copy(alpha = 0.08f))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxHeight()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    DrawerCircleTile(Icons.Rounded.AspectRatio, null, "Aspect Ratio", onAspectRatio, Modifier.weight(1f))
                    DrawerCircleTile(null, MediaFormatters.formatSpeed(uiState.longPressTargetSpeed).uppercase(), "Speed FF\n(Long Press)", onLongPressSpeed, Modifier.weight(1f))
                    DrawerCircleTile(Icons.Rounded.Tune, null, "Display\nSettings", onDisplaySettings, Modifier.weight(1f))
                    DrawerCircleTile(Icons.AutoMirrored.Rounded.PlaylistPlay, null, "Playlists", onPlaylists, Modifier.weight(1f))
                }

                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    DrawerCircleTile(Icons.Rounded.Public, null, "Network\nStream", onNetworkStream, Modifier.weight(1f))
                    DrawerCircleTile(Icons.Rounded.Info, null, "Information", onInformation, Modifier.weight(1f))
                    DrawerCircleTile(Icons.Rounded.Share, null, "Share", onShare, Modifier.weight(1f))
                    DrawerCircleTile(Icons.Rounded.ContentCut, null, "Clip Studio\nMP4 / GIF", onCutClip, Modifier.weight(1f))
                }

                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    DrawerCircleTile(Icons.AutoMirrored.Rounded.ViewList, null, "Chapters\n(${uiState.chapters.size})", onChapters, Modifier.weight(1f))
                    DrawerCircleTile(Icons.Rounded.ViewCarousel, null, "Scene\nFilmstrip", onScenes, Modifier.weight(1f))
                    DrawerCircleTile(Icons.Rounded.Cast, null, "Cast TV\n(DLNA)", onCastDlna, Modifier.weight(1f))
                    DrawerCircleTile(Icons.Rounded.Bookmarks, null, "Bookmark", onBookmarks, Modifier.weight(1f))
                }

                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    DrawerCircleTile(Icons.Rounded.Lightbulb, null, "Tutorial", onTutorial, Modifier.weight(1f))
                    DrawerCircleTile(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, "More", onMoreTools, Modifier.weight(1f))
                    Spacer(Modifier.weight(1f))
                    Spacer(Modifier.weight(1f))
                }

                HorizontalDivider(color = Color.White.copy(alpha = 0.08f))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .toggleable(
                            value = uiState.isVideoDisplayOn,
                            role = Role.Switch,
                            onValueChange = { onToggleVideoDisplay() }
                        )
                        .padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f).padding(end = 10.dp)) {
                        Text("Video Display", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                        Text("Turn off for OLED black-screen audio", color = TextSecondary, fontSize = 11.sp)
                    }
                    NamiSwitch(
                        checked = uiState.isVideoDisplayOn,
                        onCheckedChange = null,
                        accent = accent
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .toggleable(
                            value = settings.showPlayerShortcuts,
                            role = Role.Switch,
                            onValueChange = onToggleShortcutsVisible
                        )
                        .padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Shortcuts", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                    NamiSwitch(
                        checked = settings.showPlayerShortcuts,
                        onCheckedChange = null,
                        accent = accent
                    )
                }

                if (settings.showPlayerShortcuts) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0xFF151518),
                        border = BorderStroke(0.6.dp, Color.White.copy(alpha = 0.07f))
                    ) {
                        FlowRow(
                            modifier = Modifier.fillMaxWidth().padding(8.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            PlayerShortcutItem.entries.forEach { item ->
                                val checked = item in settings.enabledShortcuts
                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .toggleable(
                                            value = checked,
                                            role = Role.Checkbox,
                                            onValueChange = { onToggleShortcutItem(item) }
                                        )
                                        .padding(horizontal = 4.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Checkbox(
                                        checked = checked,
                                        onCheckedChange = null,
                                        colors = CheckboxDefaults.colors(checkedColor = accent, checkmarkColor = Color.White)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(item.label, color = Color.White, fontSize = 12.sp)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DrawerCircleTile(
    icon: ImageVector? = null,
    textBadge: String? = null,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp, horizontal = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(Color(0xFF1A1A1F)),
            contentAlignment = Alignment.Center
        ) {
            if (textBadge != null) {
                Text(textBadge, color = Color.White, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
            } else if (icon != null) {
                Icon(icon, label, tint = Color.White, modifier = Modifier.size(20.dp))
            }
        }
        Text(
            text = label,
            color = Color(0xFFD5D8E0),
            fontSize = 10.5.sp,
            lineHeight = 12.5.sp,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun BookmarksSheet(
    bookmarks: List<VideoBookmarkEntity>,
    currentPositionMs: Long,
    onAddBookmark: (String) -> Unit,
    onJumpTo: (Long) -> Unit,
    onDelete: (Long) -> Unit,
    onDismiss: () -> Unit
) {
    val accent = MaterialTheme.colorScheme.primary
    var note by remember { mutableStateOf("") }
    NamiAdaptiveSheet(
        title = "Video Bookmarks (${bookmarks.size})",
        subtitle = "Save exact scene timestamps with quick notes",
        onDismiss = onDismiss
    ) { _ ->
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                placeholder = { Text("Note at ${MediaFormatters.formatDuration(currentPositionMs)}...") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            Button(
                onClick = { onAddBookmark(note); note = "" },
                colors = ButtonDefaults.buttonColors(containerColor = accent)
            ) {
                Icon(Icons.Rounded.BookmarkAdd, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text("Save")
            }
        }
        if (bookmarks.isEmpty()) {
            Text("No bookmarks yet for this video. Tap Save to mark favorite scenes!", color = TextSecondary, fontSize = 13.sp)
        } else {
            bookmarks.forEach { bm ->
                Surface(
                    onClick = { onJumpTo(bm.positionMs); onDismiss() },
                    shape = RoundedCornerShape(10.dp),
                    color = OledCard,
                    border = BorderStroke(0.8.dp, OledBorder)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = MediaFormatters.formatDuration(bm.positionMs),
                            color = accent,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            modifier = Modifier.width(60.dp)
                        )
                        Text(bm.label, color = TextPrimary, fontSize = 13.5.sp, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        IconButton(onClick = { onDelete(bm.id) }, modifier = Modifier.size(28.dp)) {
                            Icon(Icons.Rounded.DeleteOutline, "Delete", tint = NamiCoral, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
    }
}

/**
 * Nami Clip Studio (v5.0):
 * Visual 8-Frame Thumbnail Filmstrip + Lossless MP4 Cut OR Animated GIF89a Export + Instant Share!
 */
@Composable
fun VideoCutClipSheet(
    durationMs: Long,
    currentPositionMs: Long,
    isTrimming: Boolean,
    lastExportedUri: Uri?,
    lastExportedName: String?,
    thumbnailExtractor: ThumbnailExtractor,
    onCutMp4: (Long, Long) -> Unit,
    onExportGif: (Long, Long, Int) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val accent = MaterialTheme.colorScheme.primary
    val safeDur = durationMs.coerceAtLeast(2_000L)
    val defaultStart = currentPositionMs.coerceIn(0L, (safeDur - 1_000L).coerceAtLeast(0L)).toFloat()
    val defaultEnd = (defaultStart + 10_000f).coerceAtMost(safeDur.toFloat())
    var range by remember(safeDur) { mutableStateOf(defaultStart..defaultEnd) }
    var format by remember { mutableStateOf(ClipExportFormat.LOSSLESS_MP4) }
    var gifFps by remember { mutableIntStateOf(10) }

    var stripBitmaps by remember { mutableStateOf<List<Bitmap?>>(List(8) { null }) }
    LaunchedEffect(safeDur) {
        val loaded = MutableList<Bitmap?>(8) { null }
        for (i in 0 until 8) {
            val ts = ((i + 0.5f) / 8f * safeDur).toLong()
            loaded[i] = thumbnailExtractor.getFrameAt(ts)
            stripBitmaps = loaded.toList()
        }
    }

    NamiAdaptiveSheet(
        title = "Nami Clip Studio",
        subtitle = "Lossless MP4 trim or Animated GIF export",
        onDismiss = onDismiss
    ) { _ ->
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ClipExportFormat.entries.forEach { fmt ->
                NamiGlassChip(label = fmt.label, selected = format == fmt, onClick = { format = fmt })
            }
            if (format == ClipExportFormat.ANIMATED_GIF) {
                Spacer(Modifier.weight(1f))
                listOf(8, 10, 15).forEach { fps ->
                    NamiGlassChip(label = "${fps}fps", selected = gifFps == fps, onClick = { gifFps = fps })
                }
            }
        }

        // Visual 8-Frame Filmstrip Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(OledCard)
        ) {
            stripBitmaps.forEach { bmp ->
                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    if (bmp != null) {
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            }
        }

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Start: ${MediaFormatters.formatDuration(range.start.toLong())}", color = accent, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
            val lenMs = (range.endInclusive - range.start).toLong()
            Text(
                text = if (format == ClipExportFormat.ANIMATED_GIF && lenMs > 15_000L) "Capped to 15s GIF" else "Length: ${MediaFormatters.formatDuration(lenMs)}",
                color = TextPrimary,
                fontSize = 12.sp
            )
            Text("End: ${MediaFormatters.formatDuration(range.endInclusive.toLong())}", color = accent, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
        }

        NamiSlimRangeSlider(
            value = range,
            onValueChange = { range = it },
            valueRange = 0f..safeDur.toFloat(),
            activeColor = accent,
            inactiveColor = OledBorder
        )

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = {
                    val s = range.start.toLong()
                    val e = range.endInclusive.toLong()
                    if (format == ClipExportFormat.LOSSLESS_MP4) onCutMp4(s, e)
                    else onExportGif(s, e, gifFps)
                },
                enabled = !isTrimming && (range.endInclusive - range.start) >= 800f,
                modifier = Modifier.weight(1f).height(44.dp),
                colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = Color.White)
            ) {
                if (isTrimming) {
                    CircularProgressIndicator(color = Color.White, modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(8.dp))
                    Text("Exporting...", fontWeight = FontWeight.Bold)
                } else {
                    Icon(if (format == ClipExportFormat.ANIMATED_GIF) Icons.Rounded.GifBox else Icons.Rounded.ContentCut, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(if (format == ClipExportFormat.ANIMATED_GIF) "Export GIF" else "Cut Lossless MP4", fontWeight = FontWeight.Bold)
                }
            }

            if (lastExportedUri != null && !lastExportedName.isNullOrBlank()) {
                OutlinedButton(
                    onClick = {
                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                            type = if (lastExportedName.endsWith(".gif")) "image/gif" else "video/mp4"
                            putExtra(Intent.EXTRA_STREAM, lastExportedUri)
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        runCatching { context.startActivity(Intent.createChooser(shareIntent, "Share $lastExportedName")) }
                    },
                    modifier = Modifier.height(44.dp)
                ) {
                    Icon(Icons.Rounded.Share, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Share")
                }
            }
        }
    }
}

@Composable
fun LongPressSpeedDialog(
    currentSpeed: Float,
    onSelect: (Float) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = OledSurface,
        title = { Text("Speed FF (Long Press)", color = TextPrimary) },
        text = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(1.5f, 2.0f, 2.5f, 3.0f).forEach { spd ->
                    NamiGlassChip(
                        label = "${spd}x",
                        selected = kotlin.math.abs(currentSpeed - spd) < 0.05f,
                        onClick = { onSelect(spd); onDismiss() }
                    )
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}

@Composable
fun InPlayerNetworkStreamDialog(
    onStream: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var url by remember { mutableStateOf("") }
    val accent = MaterialTheme.colorScheme.primary
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = OledSurface,
        title = { Text("Network Stream", color = TextPrimary) },
        text = {
            OutlinedTextField(
                value = url,
                onValueChange = { url = it },
                placeholder = { Text("https://, smb://host/share/file.mkv, rtsp://") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            TextButton(onClick = { if (url.isNotBlank()) { onStream(url); onDismiss() } }) {
                Text("Play", color = accent, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
fun InPlayerInfoDialog(
    uiState: PlayerUiState,
    durationMs: Long,
    onDismiss: () -> Unit
) {
    val activeEnhancements = buildList {
        if (uiState.colorConfig.hdrToneMapEnabled) add("HDR Tone-Map")
        if (uiState.colorConfig.sharpenEnabled) add("Sharpen")
        if (uiState.colorConfig.debandEnabled) add("Deband")
        if (uiState.colorConfig.upscaleClarity) add("Clarity Upscale")
    }.joinToString(" • ").ifBlank { "Off" }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = OledSurface,
        title = { Text("Video & Engine Info", color = TextPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                InfoPair("Title", uiState.title)
                InfoPair("Resolution", if (uiState.videoWidth > 0) "${uiState.videoWidth} × ${uiState.videoHeight}" else "Detecting...")
                InfoPair("Dynamic Range", uiState.hdrFormatLabel ?: "SDR")
                if (uiState.videoFrameRate > 0f) {
                    val refreshSuffix = if (uiState.matchedRefreshRate > 0f) " (Display Matched)" else ""
                    InfoPair("Frame Rate", String.format("%.2f fps%s", uiState.videoFrameRate, refreshSuffix))
                }
                InfoPair("Duration", MediaFormatters.formatDuration(durationMs))
                InfoPair("Video Decoder", uiState.decoderMode.label)
                InfoPair("Audio Engine", "Android MediaCodec + 10-Band DSP")
                InfoPair("Audio Tracks", uiState.audioTracks.joinToString(", ") { it.label }.ifBlank { "Default" })
                if (uiState.audioDelayMs != 0L) InfoPair("Audio Sync", "${if (uiState.audioDelayMs > 0) "+" else ""}${uiState.audioDelayMs} ms")
                InfoPair("Enhancements", activeEnhancements)
                InfoPair("Chapters", if (uiState.chapters.isNotEmpty()) "${uiState.chapters.size} embedded / detected" else "None")
                InfoPair(
                    "Subtitles",
                    listOfNotNull(
                        uiState.externalSubtitleName,
                        uiState.secondarySubtitleName?.let { "Top: $it" }
                    ).joinToString(" • ").ifBlank {
                        uiState.embeddedSubtitleTracks.joinToString(", ") { it.label }.ifBlank { "None" }
                    }
                )
                if (uiState.currentFilePath.isNotBlank()) InfoPair("File Path", uiState.currentFilePath)
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("OK") } }
    )
}

@Composable
private fun InfoPair(label: String, value: String) {
    Row(Modifier.fillMaxWidth()) {
        Text("$label: ", color = TextSecondary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        Text(value, color = TextPrimary, fontSize = 13.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
fun PlayerTutorialDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = OledSurface,
        title = { Text("NamiPlayer v5.0 Gestures & Pro Tools", color = TextPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                TutorialItem("Left / Right Vertical Swipe", "Screen brightness & volume boost up to 200% (swap sides in Settings)")
                TutorialItem("Horizontal Swipe + Slide Up", "Scrub timeline; lift finger UP for 0.5x / 0.25x / 0.1x Fine Scrub!")
                TutorialItem("Double-Tap Left / Right / Center", "Skip backward / forward / play-pause (customizable zone width)")
                TutorialItem("Frame-by-Frame & Slow-Mo", "Use Speed sheet (0.1x + -1F/+1F) or ',' / '.' hardware/TV keys")
                TutorialItem("Chapters & Cross-Episode Intro", "Auto-detects shared TV/Anime intros even without embedded chapters")
                TutorialItem("Dual Subtitles & Clip Studio", "Simultaneous top+bottom styled ASS/karaoke subs, MP4 cut & GIF export")
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Got it") } }
    )
}

@Composable
private fun TutorialItem(gesture: String, desc: String) {
    Column {
        Text(gesture, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
        Text(desc, color = TextSecondary, fontSize = 12.sp)
    }
}

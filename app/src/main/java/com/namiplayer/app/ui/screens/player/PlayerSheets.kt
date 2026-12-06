package com.namiplayer.app.ui.screens.player

import android.content.Intent
import android.graphics.Bitmap
import android.provider.Settings
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.material.icons.rounded.CastConnected
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FileOpen
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.namiplayer.app.data.model.AbRepeatState
import com.namiplayer.app.data.model.AspectRatioMode
import com.namiplayer.app.data.model.DecoderMode
import com.namiplayer.app.data.model.EqualizerConfig
import com.namiplayer.app.data.model.MediaFormatters
import com.namiplayer.app.data.model.SubtitleFontFamily
import com.namiplayer.app.data.model.SubtitleStyleConfig
import com.namiplayer.app.data.model.TrackOption
import com.namiplayer.app.data.model.VideoColorConfig
import com.namiplayer.app.data.model.VideoFilterPreset
import com.namiplayer.app.network.DlnaDevice
import com.namiplayer.app.player.ChapterKind
import com.namiplayer.app.player.ChapterMarker
import com.namiplayer.app.player.PlayerUiState
import com.namiplayer.app.player.ThumbnailExtractor
import com.namiplayer.app.ui.components.NamiAdaptiveSheet
import com.namiplayer.app.ui.components.NamiCompactButton
import com.namiplayer.app.ui.components.NamiGlassChip
import com.namiplayer.app.ui.components.NamiSlimSlider
import com.namiplayer.app.ui.components.NamiSwitch
import com.namiplayer.app.ui.components.NamiUnderlineTabs
import com.namiplayer.app.ui.theme.NamiAmber
import com.namiplayer.app.ui.theme.NamiCoral
import com.namiplayer.app.ui.theme.NamiGreen
import com.namiplayer.app.ui.theme.OledBorder
import com.namiplayer.app.ui.theme.OledCard
import com.namiplayer.app.ui.theme.TextPrimary
import com.namiplayer.app.ui.theme.TextSecondary
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SpeedControlSheet(
    currentSpeed: Float,
    onSelectSpeed: (Float) -> Unit,
    onStepFrame: ((Boolean) -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val accent = MaterialTheme.colorScheme.primary
    val presets = listOf(0.25f, 0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 1.75f, 2.0f, 2.5f, 3.0f, 4.0f)
    NamiAdaptiveSheet(
        title = "Playback Speed",
        subtitle = "Active ${MediaFormatters.formatSpeed(currentSpeed)} • Slide or tap preset",
        onDismiss = onDismiss
    ) { _ ->
        NamiSlimSlider(
            value = currentSpeed.coerceIn(0.1f, 4.0f),
            onValueChange = { onSelectSpeed((it * 20).roundToInt() / 20f) },
            valueRange = 0.1f..4.0f,
            activeColor = accent,
            inactiveColor = OledBorder
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            presets.forEach { preset ->
                NamiGlassChip(
                    label = MediaFormatters.formatSpeed(preset),
                    selected = kotlin.math.abs(currentSpeed - preset) < 0.03f,
                    onClick = { onSelectSpeed(preset) }
                )
            }
        }
        if (onStepFrame != null) {
            HorizontalDivider(thickness = 0.6.dp, color = OledBorder)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Frame Step", color = TextSecondary, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                NamiCompactButton("-1 Frame", { onStepFrame(false) }, Modifier.weight(1f))
                NamiCompactButton("+1 Frame", { onStepFrame(true) }, Modifier.weight(1f))
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SubtitleStudioSheet(
    uiState: PlayerUiState,
    onToggleEnabled: (Boolean) -> Unit,
    onSelectEmbedded: (TrackOption?) -> Unit,
    onImportLocal: () -> Unit,
    onImportSecondaryLocal: () -> Unit,
    onClearSecondary: () -> Unit,
    onAdjustDelay: (Long) -> Unit,
    onResetDelay: () -> Unit,
    onAdjustSecondaryDelay: (Long) -> Unit,
    onUpdateStyle: (SubtitleStyleConfig) -> Unit,
    onDismiss: () -> Unit
) {
    val accent = MaterialTheme.colorScheme.primary
    var selectedTab by remember { mutableIntStateOf(0) }

    NamiAdaptiveSheet(
        title = "Subtitles",
        subtitle = "Tracks, timing sync & appearance",
        onDismiss = onDismiss,
        headerAction = {
            NamiSwitch(
                checked = uiState.subtitlesEnabled,
                onCheckedChange = onToggleEnabled,
                accent = accent
            )
        }
    ) { isLandscape ->
        NamiUnderlineTabs(
            options = listOf("Tracks", "Sync", "Style"),
            selectedIndex = selectedTab,
            onSelected = { selectedTab = it },
            accent = accent
        )

        when (selectedTab) {
            0 -> {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    NamiCompactButton(
                        text = "Load Primary Sub",
                        onClick = onImportLocal,
                        emphasized = true,
                        accent = accent,
                        modifier = Modifier.weight(1f)
                    )
                    NamiCompactButton(
                        text = "Load Dual Top Sub",
                        onClick = onImportSecondaryLocal,
                        modifier = Modifier.weight(1f)
                    )
                }

                if (!uiState.externalSubtitleName.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(9.dp),
                        color = accent.copy(alpha = 0.14f),
                        border = BorderStroke(0.7.dp, accent.copy(alpha = 0.75f))
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 7.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text("Primary (Bottom)", fontSize = 10.sp, color = accent, fontWeight = FontWeight.SemiBold)
                                Text(uiState.externalSubtitleName, color = TextPrimary, fontSize = 12.5.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            Icon(Icons.Rounded.Check, null, tint = accent, modifier = Modifier.size(16.dp))
                        }
                    }
                }

                if (!uiState.secondarySubtitleName.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(9.dp),
                        color = NamiAmber.copy(alpha = 0.12f),
                        border = BorderStroke(0.7.dp, NamiAmber.copy(alpha = 0.7f))
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 7.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text("Dual Secondary (Top)", fontSize = 10.sp, color = NamiAmber, fontWeight = FontWeight.SemiBold)
                                Text(uiState.secondarySubtitleName, color = TextPrimary, fontSize = 12.5.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            IconButton(onClick = onClearSecondary, modifier = Modifier.size(24.dp)) {
                                Icon(Icons.Rounded.Close, "Remove secondary", tint = NamiCoral, modifier = Modifier.size(15.dp))
                            }
                        }
                    }
                }

                Text("Embedded Tracks", fontSize = 11.sp, color = TextSecondary, fontWeight = FontWeight.SemiBold)
                SelectableTrackRow(
                    title = "Off",
                    subtitle = "Hide embedded captions",
                    selected = !uiState.subtitlesEnabled || uiState.embeddedSubtitleTracks.none { it.isSelected },
                    onClick = { onSelectEmbedded(null) }
                )
                uiState.embeddedSubtitleTracks.forEach { track ->
                    SelectableTrackRow(
                        title = track.label,
                        subtitle = listOfNotNull(track.language, track.codec).joinToString(" • ").ifBlank { null },
                        selected = track.isSelected && uiState.externalSubtitleCues.isEmpty(),
                        onClick = { onSelectEmbedded(track) }
                    )
                }
                if (uiState.embeddedSubtitleTracks.isEmpty()) {
                    Text("No embedded caption tracks in this video.", fontSize = 11.5.sp, color = TextSecondary)
                }
            }

            1 -> {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column {
                        Text("Primary Sync", color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        Text("Shift captions earlier (-) or later (+)", color = TextSecondary, fontSize = 10.5.sp)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(MediaFormatters.formatSignedDelay(uiState.subtitleDelayMs), color = accent, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        if (uiState.subtitleDelayMs != 0L) {
                            NamiCompactButton("Reset", onResetDelay, emphasized = true, accent = accent)
                        }
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    NamiCompactButton("-0.5s", { onAdjustDelay(-500L) }, Modifier.weight(1f))
                    NamiCompactButton("-0.1s", { onAdjustDelay(-100L) }, Modifier.weight(1f))
                    NamiCompactButton("+0.1s", { onAdjustDelay(100L) }, Modifier.weight(1f))
                    NamiCompactButton("+0.5s", { onAdjustDelay(500L) }, Modifier.weight(1f))
                }

                if (!uiState.secondarySubtitleName.isNullOrBlank()) {
                    HorizontalDivider(thickness = 0.6.dp, color = OledBorder)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Dual Top Sync", color = NamiAmber, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                        Text(MediaFormatters.formatSignedDelay(uiState.secondarySubtitleDelayMs), color = TextPrimary, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        NamiCompactButton("-0.5s", { onAdjustSecondaryDelay(-500L) }, Modifier.weight(1f))
                        NamiCompactButton("-0.1s", { onAdjustSecondaryDelay(-100L) }, Modifier.weight(1f))
                        NamiCompactButton("+0.1s", { onAdjustSecondaryDelay(100L) }, Modifier.weight(1f))
                        NamiCompactButton("+0.5s", { onAdjustSecondaryDelay(500L) }, Modifier.weight(1f))
                    }
                }
            }

            2 -> {
                val style = uiState.subtitleStyle
                if (isLandscape) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            CompactEffectSlider("Font Size", "${style.fontSizeSp.roundToInt()} sp", style.fontSizeSp, 12f..34f, accent) {
                                onUpdateStyle(style.copy(fontSizeSp = it))
                            }
                            CompactEffectSlider("Vertical Margin", "${(style.bottomMarginPercent * 100).roundToInt()}%", style.bottomMarginPercent, 0.02f..0.46f, accent) {
                                onUpdateStyle(style.copy(bottomMarginPercent = it))
                            }
                            CompactEffectSlider("Bg Opacity", "${(style.bgAlpha * 100).roundToInt()}%", style.bgAlpha, 0f..0.95f, accent) {
                                onUpdateStyle(style.copy(bgAlpha = it))
                            }
                        }
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Font Family", color = TextPrimary, style = MaterialTheme.typography.labelLarge)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                SubtitleFontFamily.entries.forEach { family ->
                                    NamiGlassChip(label = family.label, selected = style.fontFamily == family, onClick = { onUpdateStyle(style.copy(fontFamily = family)) })
                                }
                            }
                            Text("Text Color", color = TextPrimary, style = MaterialTheme.typography.labelLarge)
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                listOf(0xFFFFFFFFL, 0xFFFFE66DL, 0xFF10B981L, 0xFF3B82F6L, 0xFFFF9F1CL, 0xFFE2E8F0L).forEach { argb ->
                                    Box(
                                        modifier = Modifier
                                            .size(28.dp)
                                            .clip(CircleShape)
                                            .background(Color(argb))
                                            .border(if (style.textColorArgb == argb) 2.5.dp else 1.dp, if (style.textColorArgb == argb) accent else OledBorder, CircleShape)
                                            .clickable { onUpdateStyle(style.copy(textColorArgb = argb)) }
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .toggleable(value = style.bold, role = Role.Switch) { onUpdateStyle(style.copy(bold = it)) }
                                    .padding(vertical = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Bold Text", color = TextPrimary, fontSize = 13.sp)
                                NamiSwitch(checked = style.bold, onCheckedChange = null, accent = accent)
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .toggleable(value = style.outlineEnabled, role = Role.Switch) { onUpdateStyle(style.copy(outlineEnabled = it)) }
                                    .padding(vertical = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Drop Shadow Outline", color = TextPrimary, fontSize = 13.sp)
                                NamiSwitch(checked = style.outlineEnabled, onCheckedChange = null, accent = accent)
                            }
                        }
                    }
                } else {
                    CompactEffectSlider("Font Size", "${style.fontSizeSp.roundToInt()} sp", style.fontSizeSp, 12f..34f, accent) {
                        onUpdateStyle(style.copy(fontSizeSp = it))
                    }
                    CompactEffectSlider("Screen Vertical Placement", "${(style.bottomMarginPercent * 100).roundToInt()}%", style.bottomMarginPercent, 0.02f..0.46f, accent) {
                        onUpdateStyle(style.copy(bottomMarginPercent = it))
                    }
                    CompactEffectSlider("Background Opacity", "${(style.bgAlpha * 100).roundToInt()}%", style.bgAlpha, 0f..0.95f, accent) {
                        onUpdateStyle(style.copy(bgAlpha = it))
                    }
                    Text("Font Family", color = TextPrimary, style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SubtitleFontFamily.entries.forEach { family ->
                            NamiGlassChip(label = family.label, selected = style.fontFamily == family, onClick = { onUpdateStyle(style.copy(fontFamily = family)) })
                        }
                    }
                    Text("Text Color", color = TextPrimary, style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        listOf(0xFFFFFFFFL, 0xFFFFE66DL, 0xFF10B981L, 0xFF3B82F6L, 0xFFFF9F1CL, 0xFFE2E8F0L).forEach { argb ->
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .background(Color(argb))
                                    .border(if (style.textColorArgb == argb) 2.5.dp else 1.dp, if (style.textColorArgb == argb) accent else OledBorder, CircleShape)
                                    .clickable { onUpdateStyle(style.copy(textColorArgb = argb)) }
                            )
                        }
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .toggleable(value = style.bold, role = Role.Switch) { onUpdateStyle(style.copy(bold = it)) }
                            .padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Bold Text", color = TextPrimary)
                        NamiSwitch(checked = style.bold, onCheckedChange = null, accent = accent)
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .toggleable(value = style.outlineEnabled, role = Role.Switch) { onUpdateStyle(style.copy(outlineEnabled = it)) }
                            .padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Drop Shadow Outline", color = TextPrimary)
                        NamiSwitch(checked = style.outlineEnabled, onCheckedChange = null, accent = accent)
                    }
                }
            }
        }
    }
}

/**
 * Upgraded Audio, Bluetooth Lip-Sync Delay (-5s..+5s), Dialogue Boost, Mono & Decoder Sheet.
 * Displays 2 crisp columns in landscape so EVERY setting fits immediately without scrolling.
 */
@Composable
fun AudioAndDecoderSheet(
    audioTracks: List<TrackOption>,
    decoderMode: DecoderMode,
    audioDelayMs: Long,
    equalizerConfig: EqualizerConfig,
    onSelectAudio: (TrackOption) -> Unit,
    onSelectDecoder: (DecoderMode) -> Unit,
    onAdjustAudioDelay: (Long) -> Unit,
    onResetAudioDelay: () -> Unit,
    onUpdateEqConfig: (EqualizerConfig) -> Unit,
    onDismiss: () -> Unit
) {
    val accent = MaterialTheme.colorScheme.primary
    NamiAdaptiveSheet(
        title = "Audio & Decoder",
        subtitle = "Tracks, lip-sync delay & hardware decoding",
        onDismiss = onDismiss
    ) { isLandscape ->
        if (isLandscape) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Audio Tracks", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = TextSecondary)
                    if (audioTracks.isEmpty()) {
                        Text("Default track active", color = TextSecondary, fontSize = 11.5.sp)
                    } else {
                        audioTracks.forEach { track ->
                            SelectableTrackRow(
                                title = track.label,
                                subtitle = listOfNotNull(track.language, track.codec).joinToString(" • ").ifBlank { null },
                                selected = track.isSelected,
                                onClick = { onSelectAudio(track) }
                            )
                        }
                    }
                    Spacer(Modifier.height(2.dp))
                    Text("Decoder", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = TextSecondary)
                    DecoderMode.entries.forEach { mode ->
                        SelectableTrackRow(
                            title = mode.label,
                            subtitle = mode.description,
                            selected = decoderMode == mode,
                            onClick = { onSelectDecoder(mode) }
                        )
                    }
                }

                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    BluetoothDelayAndVoiceSection(
                        audioDelayMs = audioDelayMs,
                        equalizerConfig = equalizerConfig,
                        accent = accent,
                        onAdjustAudioDelay = onAdjustAudioDelay,
                        onResetAudioDelay = onResetAudioDelay,
                        onUpdateEqConfig = onUpdateEqConfig
                    )
                }
            }
        } else {
            Text("Audio Tracks", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = TextSecondary)
            if (audioTracks.isEmpty()) {
                Text("Default track active", color = TextSecondary, fontSize = 11.5.sp)
            } else {
                audioTracks.forEach { track ->
                    SelectableTrackRow(
                        title = track.label,
                        subtitle = listOfNotNull(track.language, track.codec).joinToString(" • ").ifBlank { null },
                        selected = track.isSelected,
                        onClick = { onSelectAudio(track) }
                    )
                }
            }
            HorizontalDivider(thickness = 0.6.dp, color = OledBorder)
            BluetoothDelayAndVoiceSection(
                audioDelayMs = audioDelayMs,
                equalizerConfig = equalizerConfig,
                accent = accent,
                onAdjustAudioDelay = onAdjustAudioDelay,
                onResetAudioDelay = onResetAudioDelay,
                onUpdateEqConfig = onUpdateEqConfig
            )
            HorizontalDivider(thickness = 0.6.dp, color = OledBorder)
            Text("Decoder", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = TextSecondary)
            DecoderMode.entries.forEach { mode ->
                SelectableTrackRow(
                    title = mode.label,
                    subtitle = mode.description,
                    selected = decoderMode == mode,
                    onClick = { onSelectDecoder(mode) }
                )
            }
        }
    }
}

@Composable
private fun BluetoothDelayAndVoiceSection(
    audioDelayMs: Long,
    equalizerConfig: EqualizerConfig,
    accent: Color,
    onAdjustAudioDelay: (Long) -> Unit,
    onResetAudioDelay: () -> Unit,
    onUpdateEqConfig: (EqualizerConfig) -> Unit
) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text("Audio Sync Delay", color = TextPrimary, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
            Text("Fix Bluetooth headphone lip-sync drift", color = TextSecondary, fontSize = 10.5.sp)
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = "${if (audioDelayMs >= 0) "+" else ""}${audioDelayMs} ms",
                color = accent,
                fontWeight = FontWeight.Bold,
                fontSize = 12.5.sp
            )
            if (audioDelayMs != 0L) {
                NamiCompactButton("0ms", onResetAudioDelay, emphasized = true, accent = accent)
            }
        }
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        NamiCompactButton("-500", { onAdjustAudioDelay(-500L) }, Modifier.weight(1f))
        NamiCompactButton("-50", { onAdjustAudioDelay(-50L) }, Modifier.weight(1f))
        NamiCompactButton("+50", { onAdjustAudioDelay(50L) }, Modifier.weight(1f))
        NamiCompactButton("+500", { onAdjustAudioDelay(500L) }, Modifier.weight(1f))
    }
    HorizontalDivider(thickness = 0.6.dp, color = OledBorder)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .toggleable(value = equalizerConfig.dialogueBoost, role = Role.Switch) {
                onUpdateEqConfig(equalizerConfig.copy(dialogueBoost = it))
            }
            .padding(vertical = 3.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f).padding(end = 8.dp)) {
            Text("Dialogue Boost", color = TextPrimary, fontSize = 12.5.sp, fontWeight = FontWeight.Medium)
            Text("Clearer voices over loud SFX", color = TextSecondary, fontSize = 10.5.sp)
        }
        NamiSwitch(
            checked = equalizerConfig.dialogueBoost,
            onCheckedChange = null,
            accent = accent
        )
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .toggleable(value = equalizerConfig.monoDownmix, role = Role.Switch) {
                onUpdateEqConfig(equalizerConfig.copy(monoDownmix = it))
            }
            .padding(vertical = 3.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f).padding(end = 8.dp)) {
            Text("Mono Downmix", color = TextPrimary, fontSize = 12.5.sp, fontWeight = FontWeight.Medium)
            Text("Combine L+R channels for 1 earbud", color = TextSecondary, fontSize = 10.5.sp)
        }
        NamiSwitch(
            checked = equalizerConfig.monoDownmix,
            onCheckedChange = null,
            accent = accent
        )
    }
}

/**
 * MKV / MP4 Chapters Sheet showing Intro / Outro / Recap badges and instant chapter jump.
 */
@Composable
fun ChaptersSheet(
    chapters: List<ChapterMarker>,
    currentPositionMs: Long,
    onJumpToChapter: (ChapterMarker) -> Unit,
    onDismiss: () -> Unit
) {
    val accent = MaterialTheme.colorScheme.primary
    NamiAdaptiveSheet(
        title = "Chapters (${chapters.size})",
        subtitle = "Tap any chapter to seek cleanly",
        onDismiss = onDismiss
    ) { isLandscape ->
        if (chapters.isEmpty()) {
            Text(
                "No embedded MKV or MP4 chapters found in this video. Use Bookmarks or the Scene Filmstrip to jump to moments!",
                color = TextSecondary,
                fontSize = 13.sp
            )
        } else if (isLandscape) {
            chapters.chunked(2).forEach { pair ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    pair.forEachIndexed { subIdx, ch ->
                        val origIdx = chapters.indexOf(ch)
                        Box(Modifier.weight(1f)) {
                            ChapterCardItem(ch, origIdx.coerceAtLeast(subIdx), currentPositionMs in ch.startMs..ch.endMs, accent) {
                                onJumpToChapter(ch); onDismiss()
                            }
                        }
                    }
                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        } else {
            chapters.forEachIndexed { idx, chapter ->
                ChapterCardItem(chapter, idx, currentPositionMs in chapter.startMs..chapter.endMs, accent) {
                    onJumpToChapter(chapter); onDismiss()
                }
            }
        }
    }
}

@Composable
private fun ChapterCardItem(
    chapter: ChapterMarker,
    idx: Int,
    isCurrent: Boolean,
    accent: Color,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = if (isCurrent) accent.copy(alpha = 0.16f) else OledCard,
        border = BorderStroke(0.9.dp, if (isCurrent) accent else OledBorder)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = MediaFormatters.formatDuration(chapter.startMs),
                color = if (isCurrent) accent else TextSecondary,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
                modifier = Modifier.width(52.dp)
            )
            Column(Modifier.weight(1f)) {
                Text(
                    text = chapter.title.ifBlank { "Chapter ${idx + 1}" },
                    color = if (isCurrent) accent else TextPrimary,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = MediaFormatters.formatDuration((chapter.endMs - chapter.startMs).coerceAtLeast(0L)),
                    color = TextSecondary,
                    fontSize = 11.sp
                )
            }
            if (chapter.kind != ChapterKind.CHAPTER) {
                Surface(shape = RoundedCornerShape(6.dp), color = NamiAmber.copy(alpha = 0.18f)) {
                    Text(
                        text = chapter.kind.name,
                        color = NamiAmber,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }
        }
    }
}

/**
 * Visual Scene Filmstrip Storyboard Drawer (12 evenly-spaced frames extracted lazily off-main-thread).
 */
@Composable
fun SceneFilmstripSheet(
    durationMs: Long,
    thumbnailExtractor: ThumbnailExtractor,
    onJumpToMs: (Long) -> Unit,
    onDismiss: () -> Unit
) {
    val accent = MaterialTheme.colorScheme.primary
    val safeDur = durationMs.coerceAtLeast(12_000L)
    val sceneTimestamps = remember(safeDur) {
        List(12) { idx ->
            val frac = (idx + 0.5f) / 12f
            (safeDur * frac).toLong()
        }
    }

    NamiAdaptiveSheet(
        title = "Scene Filmstrip",
        subtitle = "Tap any visual frame to jump immediately",
        scrollable = false,
        onDismiss = onDismiss
    ) { isLandscape ->
        LazyVerticalGrid(
            columns = GridCells.Fixed(if (isLandscape) 4 else 3),
            modifier = Modifier.fillMaxWidth().height(if (isLandscape) 240.dp else 360.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(bottom = 8.dp)
        ) {
            items(sceneTimestamps) { tsMs ->
                var frame by remember(tsMs) { mutableStateOf<Bitmap?>(null) }
                LaunchedEffect(tsMs) {
                    frame = thumbnailExtractor.getFrameAt(tsMs)
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f)
                        .clip(RoundedCornerShape(8.dp))
                        .background(OledCard)
                        .border(0.8.dp, OledBorder, RoundedCornerShape(8.dp))
                        .clickable { onJumpToMs(tsMs); onDismiss() },
                    contentAlignment = Alignment.Center
                ) {
                    if (frame != null) {
                        Image(
                            bitmap = frame!!.asImageBitmap(),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = accent)
                    }
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(4.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(Color(0xCC000000))
                            .padding(horizontal = 5.dp, vertical = 1.5.dp)
                    ) {
                        Text(MediaFormatters.formatDuration(tsMs), color = Color.White, fontSize = 9.5.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

/**
 * In-Player DLNA / Smart TV Cast Sheet + System Wireless Display shortcut.
 */
@Composable
fun DlnaCastSheet(
    devices: List<DlnaDevice>,
    isScanning: Boolean,
    activeDevice: DlnaDevice?,
    onRescan: () -> Unit,
    onSelectDevice: (DlnaDevice) -> Unit,
    onStopCast: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val accent = MaterialTheme.colorScheme.primary
    LaunchedEffect(Unit) {
        if (devices.isEmpty() && !isScanning) onRescan()
    }

    NamiAdaptiveSheet(
        title = "Cast to TV (DLNA / Wireless)",
        subtitle = "Zero Google Services • Standard UPnP / DLNA Smart TVs & Receivers",
        onDismiss = onDismiss,
        headerAction = {
            IconButton(onClick = onRescan, modifier = Modifier.size(32.dp)) {
                Icon(Icons.Rounded.Refresh, "Rescan", tint = accent, modifier = Modifier.size(19.dp))
            }
        }
    ) { _ ->
        if (activeDevice != null) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = NamiGreen.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, NamiGreen)
            ) {
                Row(Modifier.fillMaxWidth().padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.CastConnected, null, tint = NamiGreen)
                    Spacer(Modifier.width(10.dp))
                    Text("Casting to ${activeDevice.friendlyName}", color = TextPrimary, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                    TextButton(onClick = onStopCast) { Text("Stop", color = NamiCoral) }
                }
            }
        }

        OutlinedButton(
            onClick = {
                runCatching { context.startActivity(Intent(Settings.ACTION_CAST_SETTINGS)) }
                    .onFailure { runCatching { context.startActivity(Intent(Settings.ACTION_WIFI_SETTINGS)) } }
            },
            modifier = Modifier.fillMaxWidth(),
            border = BorderStroke(0.9.dp, OledBorder)
        ) {
            Icon(Icons.Rounded.Tv, null, tint = accent, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Open System Wireless Display / Cast", color = TextPrimary, fontSize = 13.sp)
        }

        if (isScanning) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                CircularProgressIndicator(color = accent, modifier = Modifier.size(20.dp), strokeWidth = 2.5.dp)
                Spacer(Modifier.width(10.dp))
                Text("Scanning Wi-Fi for DLNA Smart TVs...", color = TextSecondary, fontSize = 13.sp)
            }
        } else if (devices.isEmpty()) {
            Text(
                "No UPnP/DLNA renderers detected on this Wi-Fi network yet.",
                color = TextSecondary,
                fontSize = 12.5.sp
            )
        } else {
            devices.forEach { dev ->
                Surface(
                    onClick = { onSelectDevice(dev); onDismiss() },
                    shape = RoundedCornerShape(10.dp),
                    color = OledCard,
                    border = BorderStroke(0.8.dp, OledBorder)
                ) {
                    Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Tv, null, tint = accent)
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(dev.friendlyName, color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp)
                            Text("DLNA / UPnP MediaRenderer", color = TextSecondary, fontSize = 11.sp)
                        }
                        Icon(Icons.Rounded.Cast, null, tint = TextSecondary, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AspectRatioSheet(
    current: AspectRatioMode,
    zoomScale: Float,
    onSelect: (AspectRatioMode) -> Unit,
    onResetZoom: () -> Unit,
    onDismiss: () -> Unit
) {
    NamiAdaptiveSheet(
        title = "Screen Aspect Ratio & Zoom",
        subtitle = "Choose frame scaling or reset custom pinch zoom",
        onDismiss = onDismiss
    ) { _ ->
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            AspectRatioMode.entries.forEach { mode ->
                NamiGlassChip(label = mode.label, selected = current == mode, onClick = { onSelect(mode) })
            }
        }
        if (kotlin.math.abs(zoomScale - 1f) > 0.03f) {
            OutlinedButton(onClick = onResetZoom, modifier = Modifier.fillMaxWidth()) {
                Text("Reset Custom Pinch Zoom (${(zoomScale * 100).roundToInt()}%)")
            }
        }
    }
}

@Composable
fun AbRepeatSheet(
    abRepeat: AbRepeatState,
    currentPositionMs: Long,
    onSetA: () -> Unit,
    onSetB: () -> Unit,
    onClear: () -> Unit,
    onDismiss: () -> Unit
) {
    val accent = MaterialTheme.colorScheme.primary
    NamiAdaptiveSheet(
        title = "A–B Repeat Loop",
        subtitle = "Current Position: ${MediaFormatters.formatDuration(currentPositionMs)}",
        onDismiss = onDismiss
    ) { _ ->
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(
                onClick = onSetA,
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = Color.White)
            ) {
                Text(abRepeat.pointAMs?.let { "A: ${MediaFormatters.formatDuration(it)}" } ?: "Set Point A", fontWeight = FontWeight.Bold)
            }
            Button(
                onClick = onSetB,
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.buttonColors(containerColor = NamiAmber, contentColor = Color.Black)
            ) {
                Text(abRepeat.pointBMs?.let { "B: ${MediaFormatters.formatDuration(it)}" } ?: "Set Point B", fontWeight = FontWeight.Bold)
            }
        }
        if (abRepeat.pointAMs != null || abRepeat.pointBMs != null) {
            OutlinedButton(onClick = onClear, modifier = Modifier.fillMaxWidth()) {
                Text("Clear Loop", color = NamiCoral)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SleepTimerSheet(
    remainingSec: Int?,
    endOfMedia: Boolean,
    fadeOutEnabled: Boolean = true,
    onToggleFadeOut: ((Boolean) -> Unit)? = null,
    onSelectMinutes: (Int?) -> Unit,
    onSelectEndOfVideo: () -> Unit,
    onDismiss: () -> Unit
) {
    val accent = MaterialTheme.colorScheme.primary
    val options = listOf(10, 15, 30, 45, 60, 90)
    val sub = when {
        remainingSec != null -> "Pausing in ${MediaFormatters.formatDuration(remainingSec * 1000L)}"
        endOfMedia -> "Pausing at end of media"
        else -> "Auto-pause playback after selected duration"
    }
    NamiAdaptiveSheet(
        title = "Sleep Timer",
        subtitle = sub,
        onDismiss = onDismiss
    ) { _ ->
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            NamiGlassChip(label = "Off", selected = remainingSec == null && !endOfMedia, onClick = { onSelectMinutes(null) })
            options.forEach { mins ->
                NamiGlassChip(label = "${mins} min", selected = false, onClick = { onSelectMinutes(mins) })
            }
            NamiGlassChip(label = "End of Media", selected = endOfMedia, onClick = onSelectEndOfVideo)
        }
        if (onToggleFadeOut != null) {
            HorizontalDivider(color = OledBorder)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .toggleable(value = fadeOutEnabled, role = Role.Switch, onValueChange = onToggleFadeOut)
                    .padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f).padding(end = 10.dp)) {
                    Text("Smooth 15s Audio Fade-Out", color = TextPrimary, fontSize = 13.5.sp, fontWeight = FontWeight.Medium)
                    Text("Gently lowers volume instead of an abrupt pause", color = TextSecondary, fontSize = 11.sp)
                }
                NamiSwitch(checked = fadeOutEnabled, onCheckedChange = null, accent = accent)
            }
        }
    }
}

@Composable
fun VideoFiltersSheet(
    config: VideoColorConfig,
    hdrFormatLabel: String? = null,
    onUpdate: (VideoColorConfig) -> Unit,
    onDismiss: () -> Unit
) {
    val accent = MaterialTheme.colorScheme.primary
    NamiAdaptiveSheet(
        title = "Video Enhance & Color Grading",
        subtitle = hdrFormatLabel?.let { "Detected $it Stream • Real-Time Processing" }
            ?: "Presets, HDR Tone-Mapping, Sharpen & Deband",
        onDismiss = onDismiss,
        headerAction = {
            TextButton(onClick = { onUpdate(VideoColorConfig()) }) {
                Text("Reset", color = accent, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    ) { isLandscape ->
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(VideoFilterPreset.entries) { preset ->
                NamiGlassChip(
                    label = preset.label,
                    selected = config.preset == preset,
                    onClick = {
                        onUpdate(
                            config.copy(
                                preset = preset,
                                brightness = preset.brightness,
                                contrast = preset.contrast,
                                saturation = preset.saturation,
                                warmth = preset.warmth
                            )
                        )
                    }
                )
            }
        }

        // Enhancement toggles (single clean toggleable surface, zero nested clickables!)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            FilterEnhanceToggle(
                label = "HDR Tone-Map",
                checked = config.hdrToneMapEnabled,
                accent = accent,
                modifier = Modifier.weight(1f)
            ) { onUpdate(config.copy(hdrToneMapEnabled = it)) }
            FilterEnhanceToggle(
                label = "Sharpen",
                checked = config.sharpenEnabled,
                accent = accent,
                modifier = Modifier.weight(1f)
            ) { onUpdate(config.copy(sharpenEnabled = it)) }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            FilterEnhanceToggle(
                label = "Smooth Deband",
                checked = config.debandEnabled,
                accent = accent,
                modifier = Modifier.weight(1f)
            ) { onUpdate(config.copy(debandEnabled = it)) }
            FilterEnhanceToggle(
                label = "Clarity Upscale",
                checked = config.upscaleClarity,
                accent = accent,
                modifier = Modifier.weight(1f)
            ) { onUpdate(config.copy(upscaleClarity = it)) }
        }

        HorizontalDivider(color = OledBorder)

        if (isLandscape) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    CompactEffectSlider("Brightness", "${(config.brightness * 100).roundToInt()}%", config.brightness, -0.4f..0.4f, accent) {
                        onUpdate(config.copy(brightness = it))
                    }
                    CompactEffectSlider("Contrast", "${(config.contrast * 100).roundToInt()}%", config.contrast, 0.5f..1.8f, accent) {
                        onUpdate(config.copy(contrast = it))
                    }
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    CompactEffectSlider("Saturation", "${(config.saturation * 100).roundToInt()}%", config.saturation, 0f..2.0f, accent) {
                        onUpdate(config.copy(saturation = it))
                    }
                    CompactEffectSlider("Warmth", "${(config.warmth * 100).roundToInt()}%", config.warmth, -0.4f..0.4f, accent) {
                        onUpdate(config.copy(warmth = it))
                    }
                }
            }
        } else {
            CompactEffectSlider("Brightness", "${(config.brightness * 100).roundToInt()}%", config.brightness, -0.4f..0.4f, accent) {
                onUpdate(config.copy(brightness = it))
            }
            CompactEffectSlider("Contrast", "${(config.contrast * 100).roundToInt()}%", config.contrast, 0.5f..1.8f, accent) {
                onUpdate(config.copy(contrast = it))
            }
            CompactEffectSlider("Saturation", "${(config.saturation * 100).roundToInt()}%", config.saturation, 0f..2.0f, accent) {
                onUpdate(config.copy(saturation = it))
            }
            CompactEffectSlider("Warmth / Eye-Care Tint", "${(config.warmth * 100).roundToInt()}%", config.warmth, -0.4f..0.4f, accent) {
                onUpdate(config.copy(warmth = it))
            }
        }
    }
}

@Composable
private fun FilterEnhanceToggle(
    label: String,
    checked: Boolean,
    accent: Color,
    modifier: Modifier = Modifier,
    onCheckedChange: (Boolean) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(9.dp),
        color = if (checked) accent.copy(alpha = 0.14f) else OledCard,
        border = BorderStroke(0.6.dp, if (checked) accent.copy(alpha = 0.75f) else OledBorder),
        modifier = modifier
            .clip(RoundedCornerShape(9.dp))
            .toggleable(value = checked, role = Role.Switch, onValueChange = onCheckedChange)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 9.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(label, color = if (checked) Color.White else TextSecondary, fontSize = 11.5.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            NamiSwitch(checked = checked, onCheckedChange = null, accent = accent)
        }
    }
}

@Composable
private fun CompactEffectSlider(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    accent: Color,
    onChange: (Float) -> Unit
) {
    Column {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, fontSize = 11.5.sp, fontWeight = FontWeight.Medium, color = TextPrimary)
            Text(valueText, fontSize = 11.sp, color = accent, fontWeight = FontWeight.SemiBold)
        }
        NamiSlimSlider(
            value = value,
            onValueChange = onChange,
            valueRange = range,
            activeColor = accent,
            inactiveColor = OledBorder
        )
    }
}

@Composable
private fun SelectableTrackRow(
    title: String,
    subtitle: String?,
    selected: Boolean,
    onClick: () -> Unit
) {
    val accent = MaterialTheme.colorScheme.primary
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(9.dp),
        color = if (selected) accent.copy(alpha = 0.14f) else OledCard,
        border = BorderStroke(0.6.dp, if (selected) accent.copy(alpha = 0.8f) else OledBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(title, color = if (selected) accent else TextPrimary, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (!subtitle.isNullOrBlank()) {
                    Text(subtitle, color = TextSecondary, fontSize = 10.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            if (selected) {
                Icon(Icons.Rounded.Check, null, tint = accent, modifier = Modifier.size(16.dp))
            }
        }
    }
}

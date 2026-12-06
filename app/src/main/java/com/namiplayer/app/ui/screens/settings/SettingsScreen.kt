package com.namiplayer.app.ui.screens.settings

import android.app.Activity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.AutoMode
import androidx.compose.material.icons.rounded.BatteryStd
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Brightness6
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Checkroom
import androidx.compose.material.icons.rounded.ClosedCaption
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.FileOpen
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.FolderSpecial
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.PlayCircleOutline
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.namiplayer.app.BuildConfig
import com.namiplayer.app.data.model.AccentColorOption
import com.namiplayer.app.data.model.AppThemeMode
import com.namiplayer.app.data.model.DecoderMode
import com.namiplayer.app.data.model.DefaultOrientationMode
import com.namiplayer.app.data.model.LongPressAction
import com.namiplayer.app.data.model.MediaFormatters
import com.namiplayer.app.data.model.ResumePlaybackMode
import com.namiplayer.app.data.model.ScreenshotFormat
import com.namiplayer.app.player.RefreshRateMatcher
import com.namiplayer.app.ui.components.NamiAdaptiveSheet
import com.namiplayer.app.ui.components.NamiBrandHeader
import com.namiplayer.app.ui.components.NamiCheckBoxMini
import com.namiplayer.app.ui.components.NamiGlassChip
import com.namiplayer.app.ui.components.NamiRadioDot
import com.namiplayer.app.ui.components.NamiSlimSlider
import com.namiplayer.app.ui.components.NamiSwitch
import com.namiplayer.app.ui.theme.OledBorder
import com.namiplayer.app.ui.theme.OledSurface
import com.namiplayer.app.ui.theme.TextPrimary
import com.namiplayer.app.ui.theme.TextSecondary
import com.namiplayer.app.viewmodel.LibraryViewModel
import com.namiplayer.app.viewmodel.SettingsViewModel
import java.util.Locale
import kotlin.math.roundToInt

private enum class SettingsDialog {
    NONE,
    BLACKLIST,
    RESUME_MODE,
    ORIENTATION,
    SEEK_STEP,
    DISPLAY_DURING_PLAYBACK,
    GESTURE_CONTROLS,
    DECODER,
    AUDIO_LANG,
    SUBTITLE_LANG,
    SCREENSHOT_CONFIG,
    APPEARANCE
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    settingsViewModel: SettingsViewModel,
    libraryViewModel: LibraryViewModel
) {
    val context = LocalContext.current
    val settings by settingsViewModel.settings.collectAsState()
    val libraryState by libraryViewModel.uiState.collectAsState()
    val accent = MaterialTheme.colorScheme.primary
    var activeDialog by remember { mutableStateOf(SettingsDialog.NONE) }

    val backupExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri -> if (uri != null) settingsViewModel.exportBackup(uri) }

    val backupImportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri -> if (uri != null) settingsViewModel.restoreBackup(uri) }

    val displaySummary = buildList {
        if (settings.showRemainingTime) add("Remaining Time")
        if (settings.showPlaybackClock) add("Clock")
        if (settings.showPlaybackBattery) add("Battery Percentage")
    }.joinToString(", ").ifBlank { "None" }

    Column(modifier = Modifier.fillMaxSize()) {
        NamiBrandHeader(title = "Nami Player")

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 48.dp)
        ) {
            // ======================== FILES ========================
            item { SettingsSectionTitle("Files") }

            item {
                SettingsClickRow(
                    icon = Icons.Rounded.VisibilityOff,
                    title = "Blacklist",
                    subtitle = if (libraryState.hiddenFolders.isEmpty()) {
                        "Control which folders are visible or hidden."
                    } else {
                        "${libraryState.hiddenFolders.size} folder(s) hidden"
                    },
                    onClick = { activeDialog = SettingsDialog.BLACKLIST }
                )
            }
            item {
                SettingsToggleRow(
                    icon = Icons.Rounded.Description,
                    title = "Show hidden files",
                    subtitle = "Include dot-prefixed media items returned by MediaStore.",
                    checked = settings.showHiddenFiles,
                    onCheckedChange = { settingsViewModel.setShowHiddenFiles(it) }
                )
            }

            item { SettingsDivider() }

            // ======================== PLAYBACK ========================
            item { SettingsSectionTitle("Playback") }

            item {
                SettingsClickRow(
                    icon = Icons.Rounded.Replay,
                    title = "Resume playback",
                    subtitle = settings.resumePlaybackMode.label,
                    onClick = { activeDialog = SettingsDialog.RESUME_MODE }
                )
            }
            item {
                SettingsToggleRow(
                    icon = Icons.Rounded.Brightness6,
                    title = "Remember brightness",
                    subtitle = "When turned off, the video will follow the system's brightness.",
                    checked = settings.rememberBrightness,
                    onCheckedChange = { settingsViewModel.setRememberBrightness(it) }
                )
            }
            item {
                SettingsToggleRow(
                    icon = Icons.Rounded.Headphones,
                    title = "Remember background play",
                    subtitle = "Remember background play for all videos.",
                    checked = settings.rememberBackgroundPlay,
                    onCheckedChange = { settingsViewModel.setRememberBackgroundPlay(it) }
                )
            }
            item {
                SettingsToggleRow(
                    icon = Icons.Rounded.AspectRatio,
                    title = "Remember aspect ratio",
                    subtitle = "Remember aspect ratio for all videos.",
                    checked = settings.rememberAspectRatio,
                    onCheckedChange = { settingsViewModel.setRememberAspectRatio(it) }
                )
            }
            item {
                SettingsToggleRow(
                    icon = Icons.Rounded.Speed,
                    title = "Remember speed",
                    subtitle = "Remember speed for all videos.",
                    checked = settings.rememberSpeed,
                    onCheckedChange = { settingsViewModel.setRememberSpeed(it) }
                )
            }
            item {
                SettingsClickRow(
                    icon = Icons.Rounded.ScreenRotation,
                    title = "Default screen orientation",
                    subtitle = settings.defaultOrientation.label,
                    onClick = { activeDialog = SettingsDialog.ORIENTATION }
                )
            }
            item {
                SettingsClickRow(
                    icon = Icons.Rounded.Forward10,
                    title = "Fast forward and rewind time",
                    subtitle = "${settings.doubleTapSeekSeconds}s",
                    onClick = { activeDialog = SettingsDialog.SEEK_STEP }
                )
            }
            item {
                SettingsToggleRow(
                    icon = Icons.Rounded.SkipNext,
                    title = "Autoplay next",
                    subtitle = "When turned off, exit the playback after video ends.",
                    checked = settings.autoPlayNext,
                    onCheckedChange = { settingsViewModel.setAutoPlayNext(it) }
                )
            }
            item {
                SettingsToggleRow(
                    icon = Icons.Rounded.PictureInPictureAlt,
                    title = "Auto PiP",
                    subtitle = "Automatically enter Picture-in-Picture mode when you switch to another app.",
                    checked = settings.autoPipOnHome,
                    onCheckedChange = { settingsViewModel.setAutoPip(it) }
                )
            }
            item {
                SettingsClickRow(
                    icon = Icons.Rounded.BatteryStd,
                    title = "Display during playback",
                    subtitle = displaySummary,
                    onClick = { activeDialog = SettingsDialog.DISPLAY_DURING_PLAYBACK }
                )
            }
            item {
                SettingsClickRow(
                    icon = Icons.Rounded.TouchApp,
                    title = "Gesture control",
                    subtitle = "Sides, double-tap zone width (${settings.doubleTapSeekZonePercent}%), long-press (${settings.longPressAction.label}), sensitivity.",
                    onClick = { activeDialog = SettingsDialog.GESTURE_CONTROLS }
                )
            }
            item {
                SettingsClickRow(
                    icon = Icons.Rounded.Memory,
                    title = "Decoder engine",
                    subtitle = settings.decoderMode.label,
                    onClick = { activeDialog = SettingsDialog.DECODER }
                )
            }
            item {
                SettingsClickRow(
                    icon = Icons.Rounded.Language,
                    title = "Preferred audio language",
                    subtitle = MediaFormatters.languageDisplayName(settings.preferredAudioLanguage),
                    onClick = { activeDialog = SettingsDialog.AUDIO_LANG }
                )
            }
            item {
                SettingsToggleRow(
                    icon = Icons.Rounded.ClosedCaption,
                    title = "Show subtitles",
                    subtitle = "Show subtitles by default",
                    checked = settings.showSubtitlesByDefault,
                    onCheckedChange = { settingsViewModel.setShowSubtitlesByDefault(it) }
                )
            }
            item {
                SettingsClickRow(
                    icon = Icons.Rounded.Language,
                    title = "Preferred subtitle language",
                    subtitle = MediaFormatters.languageDisplayName(settings.preferredSubtitleLanguage),
                    onClick = { activeDialog = SettingsDialog.SUBTITLE_LANG }
                )
            }
            item {
                SettingsClickRow(
                    icon = Icons.Rounded.CameraAlt,
                    title = "Screenshot",
                    subtitle = "${settings.screenshotPrefix}_*.${settings.screenshotFormat.ext} (${settings.screenshotFormat.label})",
                    onClick = { activeDialog = SettingsDialog.SCREENSHOT_CONFIG }
                )
            }
            item {
                SettingsToggleRow(
                    icon = Icons.Rounded.AutoMode,
                    title = "Auto refresh-rate matching",
                    subtitle = "Match display Hz to 23.98 / 24 / 25 / 30 / 60 fps cinema video (Android 11+).",
                    checked = settings.autoRefreshRateMatch,
                    onCheckedChange = { settingsViewModel.setAutoRefreshRateMatch(it) }
                )
            }
            item {
                SettingsToggleRow(
                    icon = Icons.Rounded.History,
                    title = "Remember per-video settings",
                    subtitle = "Remember speed, aspect ratio, subtitle/audio sync delay & dual subs per video.",
                    checked = settings.rememberPerVideoSettings,
                    onCheckedChange = { settingsViewModel.setRememberPerVideoSettings(it) }
                )
            }
            item {
                SettingsToggleRow(
                    icon = Icons.Rounded.TouchApp,
                    title = "Haptic micro-feedback",
                    subtitle = "Crisp tactile clicks on double-tap skips, long-press speed, locks & fine scrub.",
                    checked = settings.hapticFeedbackEnabled,
                    onCheckedChange = { settingsViewModel.setHapticFeedbackEnabled(it) }
                )
            }

            item { SettingsDivider() }

            // ======================== MUSIC ========================
            item { SettingsSectionTitle("Music") }
            item {
                SettingsToggleRow(
                    icon = Icons.Rounded.MusicNote,
                    title = "Music",
                    subtitle = "Show Nami Music audiophile tab.",
                    checked = settings.showMusicTab,
                    onCheckedChange = { settingsViewModel.setShowMusicTab(it) }
                )
            }
            item {
                SettingsToggleRow(
                    icon = Icons.Rounded.Checkroom,
                    title = "Dynamic album-art OLED glow",
                    subtitle = "Subtle ambient palette halo behind album artwork & waveform on Pure Black OLED.",
                    checked = settings.dynamicMusicGlow,
                    onCheckedChange = { settingsViewModel.setDynamicMusicGlow(it) }
                )
            }
            item {
                SettingsToggleRow(
                    icon = Icons.Rounded.Equalizer,
                    title = "ReplayGain loudness normalization",
                    subtitle = "Read FLAC/ID3 ReplayGain tags to balance quiet & loud tracks automatically.",
                    checked = settings.equalizerConfig.replayGainEnabled,
                    onCheckedChange = { settingsViewModel.setReplayGainEnabled(it) }
                )
            }
            item {
                SettingsToggleRow(
                    icon = Icons.Rounded.Bedtime,
                    title = "Sleep timer 15s smooth fade-out",
                    subtitle = "Gently lower music volume over 15 seconds before sleep-timer pause.",
                    checked = settings.sleepTimerFadeOut,
                    onCheckedChange = { settingsViewModel.setSleepTimerFadeOut(it) }
                )
            }

            item { SettingsDivider() }

            // ======================== DISPLAY & NAVIGATION ========================
            item { SettingsSectionTitle("Display") }
            item {
                SettingsClickRow(
                    icon = Icons.Rounded.Checkroom,
                    title = "Appearance",
                    subtitle = "${settings.themeMode.label} • ${settings.accentColor.label}",
                    onClick = { activeDialog = SettingsDialog.APPEARANCE }
                )
            }
            item {
                val maxHz = remember(context) {
                    (context as? Activity)?.let { RefreshRateMatcher.getMaxSupportedRefreshRate(it) } ?: 60f
                }
                SettingsToggleRow(
                    icon = Icons.Rounded.Speed,
                    title = "120Hz Ultra-Smooth UI",
                    subtitle = if (maxHz >= 90f) {
                        "${maxHz.roundToInt()}Hz panel detected • Locks max refresh rate across library & player"
                    } else {
                        "Prefer highest supported screen refresh rate across the app"
                    },
                    checked = settings.highRefreshRate120Hz,
                    onCheckedChange = { settingsViewModel.setHighRefreshRate120Hz(it) }
                )
            }
            item {
                SettingsToggleRow(
                    icon = Icons.Rounded.Dns,
                    title = "Show Network & SMB tab",
                    subtitle = "Show dedicated Network, SMB/NAS, DLNA & Wi-Fi tab in bottom bar.",
                    checked = settings.showNetworkTab,
                    onCheckedChange = { settingsViewModel.setShowNetworkTab(it) }
                )
            }
            item {
                SettingsToggleRow(
                    icon = Icons.Rounded.History,
                    title = "Show Recently Played",
                    subtitle = "Turn on to show Recently Played shortcuts.",
                    checked = settings.showRecentlyPlayed,
                    onCheckedChange = { settingsViewModel.setShowRecentlyPlayed(it) }
                )
            }
            item {
                SettingsToggleRow(
                    icon = Icons.Rounded.PlayCircleOutline,
                    title = "Show floating play button",
                    subtitle = "Click the floating play button to continue playing the last video.",
                    checked = settings.showFloatingPlayButton,
                    onCheckedChange = { settingsViewModel.setShowFloatingPlayButton(it) }
                )
            }

            item { SettingsDivider() }

            // ======================== PRIVACY & BACKUP ========================
            item { SettingsSectionTitle("Privacy & Backup") }
            item {
                SettingsToggleRow(
                    icon = Icons.Rounded.Fingerprint,
                    title = "Private Vault biometric unlock",
                    subtitle = "Unlock AES-256 encrypted vault with fingerprint or face (Decoy PIN supported inside Vault)",
                    checked = settings.vaultBiometricEnabled,
                    onCheckedChange = { settingsViewModel.setVaultBiometric(it) }
                )
            }
            item {
                SettingsClickRow(
                    icon = Icons.Rounded.FileDownload,
                    title = "Export Backup (.nami)",
                    subtitle = "Save playlists, bookmarks, EQ profiles & preferences to a single portable file.",
                    onClick = { backupExportLauncher.launch("namiplayer_backup.nami") }
                )
            }
            item {
                SettingsClickRow(
                    icon = Icons.Rounded.FileOpen,
                    title = "Restore Backup (.nami)",
                    subtitle = "Restore preferences, EQ profiles, playlists & bookmarks from a .nami file.",
                    onClick = { backupImportLauncher.launch(arrayOf("*/*")) }
                )
            }
            item {
                SettingsClickRow(
                    icon = Icons.Rounded.AutoMode,
                    title = "NamiPlayer v${BuildConfig.VERSION_NAME}",
                    subtitle = "100% Free • Ad-Free • 120Hz UI • 10-Band DSP • Real Song Waveform • Live Mini-Player • AES-256 Vault",
                    onClick = {}
                )
            }
        }
    }

    // ======================== ADAPTIVE POPUP SHEETS & DIALOGS ========================
    when (activeDialog) {
        SettingsDialog.BLACKLIST -> {
            val hiddenIds = libraryState.hiddenFolders.map { it.bucketId }.toSet()
            NamiAdaptiveSheet(
                title = "Blacklist Folders",
                subtitle = "Checked folders are hidden from your library",
                scrollable = false,
                onDismiss = { activeDialog = SettingsDialog.NONE }
            ) { isLandscape ->
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().heightIn(max = if (isLandscape) 220.dp else 340.dp),
                    contentPadding = PaddingValues(bottom = 8.dp)
                ) {
                    items(libraryState.allFoldersUnfiltered, key = { it.bucketId }) { folder ->
                        val isHidden = folder.bucketId in hiddenIds
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .toggleable(value = isHidden, role = Role.Checkbox) {
                                    libraryViewModel.toggleFolderBlacklist(folder.bucketId, folder.name, isHidden)
                                }
                                .padding(horizontal = 4.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.FolderSpecial, null, tint = TextSecondary, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(folder.name, color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                                Text("${folder.videoCount} videos", color = TextSecondary, fontSize = 11.sp)
                            }
                            NamiCheckBoxMini(checked = isHidden, accent = accent)
                        }
                    }
                }
            }
        }

        SettingsDialog.RESUME_MODE -> RadioPickerDialog(
            title = "Resume playback",
            options = ResumePlaybackMode.entries,
            selected = settings.resumePlaybackMode,
            labelOf = { it.label },
            onSelect = { settingsViewModel.setResumePlaybackMode(it); activeDialog = SettingsDialog.NONE },
            onDismiss = { activeDialog = SettingsDialog.NONE }
        )

        SettingsDialog.ORIENTATION -> RadioPickerDialog(
            title = "Default screen orientation",
            options = DefaultOrientationMode.entries,
            selected = settings.defaultOrientation,
            labelOf = { it.label },
            onSelect = { settingsViewModel.setDefaultOrientation(it); activeDialog = SettingsDialog.NONE },
            onDismiss = { activeDialog = SettingsDialog.NONE }
        )

        SettingsDialog.SEEK_STEP -> RadioPickerDialog(
            title = "Fast forward and rewind time",
            options = listOf(5, 10, 15, 20, 30, 60),
            selected = settings.doubleTapSeekSeconds,
            labelOf = { "${it}s" },
            onSelect = { settingsViewModel.setDoubleTapSeek(it); activeDialog = SettingsDialog.NONE },
            onDismiss = { activeDialog = SettingsDialog.NONE }
        )

        SettingsDialog.DECODER -> RadioPickerDialog(
            title = "Decoder engine",
            options = DecoderMode.entries,
            selected = settings.decoderMode,
            labelOf = { "${it.label} — ${it.shortLabel}" },
            onSelect = { settingsViewModel.setDecoderMode(it); activeDialog = SettingsDialog.NONE },
            onDismiss = { activeDialog = SettingsDialog.NONE }
        )

        SettingsDialog.DISPLAY_DURING_PLAYBACK -> {
            NamiAdaptiveSheet(
                title = "Display during playback",
                subtitle = "Overlay indicators in player HUD",
                onDismiss = { activeDialog = SettingsDialog.NONE }
            ) { _ ->
                CheckItemRow("Remaining Time", settings.showRemainingTime) { settingsViewModel.setShowRemainingTime(it) }
                CheckItemRow("Clock", settings.showPlaybackClock) { settingsViewModel.setShowPlaybackClock(it) }
                CheckItemRow("Battery Percentage", settings.showPlaybackBattery) { settingsViewModel.setShowPlaybackBattery(it) }
            }
        }

        SettingsDialog.GESTURE_CONTROLS -> {
            NamiAdaptiveSheet(
                title = "Gesture & Control Settings",
                subtitle = "Customize swipes, double-tap zones, long-press & sensitivity",
                onDismiss = { activeDialog = SettingsDialog.NONE }
            ) { _ ->
                SettingsToggleRow(Icons.Rounded.Brightness6, "Brightness & Volume Swipes", "Vertical swipe on left / right half", settings.gestureBrightnessVolume) {
                    settingsViewModel.setGestureBrightnessVolume(it)
                }
                SettingsToggleRow(Icons.Rounded.SwapHoriz, "Swap Brightness & Volume sides", "Left = Volume, Right = Brightness", settings.swapBrightnessVolumeSides) {
                    settingsViewModel.setSwapBrightnessVolumeSides(it)
                }
                SettingsToggleRow(Icons.Rounded.Speed, "200% Software Volume Boost", "Allow swiping volume past 100% up to 200%", settings.gestureVolumeBoost200) {
                    settingsViewModel.setGestureVolumeBoost200(it)
                }
                SettingsToggleRow(Icons.Rounded.Forward10, "Horizontal Swipe to Seek", "Slide horizontally to scrub video timeline", settings.gestureSeek) {
                    settingsViewModel.setGestureSeek(it)
                }
                SettingsToggleRow(Icons.Rounded.TouchApp, "Double-Tap to Skip", "Double-tap left/right to skip, center to pause", settings.gestureDoubleTap) {
                    settingsViewModel.setGestureDoubleTap(it)
                }
                SettingsToggleRow(Icons.Rounded.AspectRatio, "Pinch-to-Zoom & Pan", "2-finger pinch zoom from 50% to 400%", settings.gesturePinchZoom) {
                    settingsViewModel.setGesturePinchZoom(it)
                }
                SettingsToggleRow(Icons.Rounded.Speed, "Long-Press Gesture Enabled", "Hold screen to trigger custom speed or action", settings.gestureLongPress2x) {
                    settingsViewModel.setGestureLongPress2x(it)
                }
                SettingsToggleRow(Icons.Rounded.PlayCircleOutline, "Keep Controls Visible", "Never auto-hide player HUD unless tapped", settings.keepControlsVisible) {
                    settingsViewModel.setKeepControlsVisible(it)
                }
                SettingsToggleRow(Icons.Rounded.CameraAlt, "Thumbnail Seek Preview", "Show live video frames while scrubbing", settings.thumbnailSeekPreview) {
                    settingsViewModel.setThumbnailSeekPreview(it)
                }

                HorizontalDivider(color = OledBorder)

                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Double-Tap Seek Zone Width", color = TextPrimary, fontSize = 13.5.sp, fontWeight = FontWeight.Medium)
                    Text("${settings.doubleTapSeekZonePercent}%", color = accent, fontSize = 13.5.sp, fontWeight = FontWeight.Bold)
                }
                NamiSlimSlider(
                    value = settings.doubleTapSeekZonePercent.toFloat().coerceIn(20f, 45f),
                    onValueChange = { settingsViewModel.setDoubleTapSeekZonePercent(it.roundToInt()) },
                    valueRange = 20f..45f,
                    activeColor = accent,
                    inactiveColor = OledBorder
                )

                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Swipe Sensitivity", color = TextPrimary, fontSize = 13.5.sp, fontWeight = FontWeight.Medium)
                    Text(String.format(Locale.US, "%.2fx", settings.swipeSensitivity), color = accent, fontSize = 13.5.sp, fontWeight = FontWeight.Bold)
                }
                NamiSlimSlider(
                    value = settings.swipeSensitivity.coerceIn(0.5f, 2.0f),
                    onValueChange = { settingsViewModel.setSwipeSensitivity((it * 20).roundToInt() / 20f) },
                    valueRange = 0.5f..2.0f,
                    activeColor = accent,
                    inactiveColor = OledBorder
                )

                Text("Long-Press Action", color = TextSecondary, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    LongPressAction.entries.forEach { action ->
                        NamiGlassChip(
                            label = action.label,
                            selected = settings.longPressAction == action,
                            onClick = { settingsViewModel.setLongPressAction(action) }
                        )
                    }
                }
            }
        }

        SettingsDialog.AUDIO_LANG -> RadioPickerDialog(
            title = "Preferred audio language",
            options = MediaFormatters.supportedLanguages,
            selected = MediaFormatters.supportedLanguages.firstOrNull { it.first == settings.preferredAudioLanguage } ?: MediaFormatters.supportedLanguages.first(),
            labelOf = { it.second },
            onSelect = { settingsViewModel.setPreferredAudioLanguage(it.first); activeDialog = SettingsDialog.NONE },
            onDismiss = { activeDialog = SettingsDialog.NONE }
        )

        SettingsDialog.SUBTITLE_LANG -> RadioPickerDialog(
            title = "Preferred subtitle language",
            options = MediaFormatters.supportedLanguages,
            selected = MediaFormatters.supportedLanguages.firstOrNull { it.first == settings.preferredSubtitleLanguage } ?: MediaFormatters.supportedLanguages.first(),
            labelOf = { it.second },
            onSelect = { settingsViewModel.setPreferredSubtitleLanguage(it.first); activeDialog = SettingsDialog.NONE },
            onDismiss = { activeDialog = SettingsDialog.NONE }
        )

        SettingsDialog.SCREENSHOT_CONFIG -> {
            var prefix by remember(settings.screenshotPrefix) { mutableStateOf(settings.screenshotPrefix) }
            var format by remember(settings.screenshotFormat) { mutableStateOf(settings.screenshotFormat) }
            AlertDialog(
                onDismissRequest = { activeDialog = SettingsDialog.NONE },
                containerColor = OledSurface,
                title = { Text("Screenshot Settings", color = TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = prefix,
                            onValueChange = { prefix = it },
                            label = { Text("Filename Prefix", fontSize = 12.sp) },
                            singleLine = true
                        )
                        ScreenshotFormat.entries.forEach { fmt ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { format = fmt }
                                    .padding(horizontal = 4.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                NamiRadioDot(selected = format == fmt, accent = accent)
                                Spacer(Modifier.width(10.dp))
                                Text(fmt.label, color = if (format == fmt) accent else TextPrimary, fontSize = 13.sp)
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = {
                        settingsViewModel.setScreenshotConfig(format, prefix)
                        activeDialog = SettingsDialog.NONE
                    }) { Text("Save", color = accent) }
                },
                dismissButton = { TextButton(onClick = { activeDialog = SettingsDialog.NONE }) { Text("Cancel") } }
            )
        }

        SettingsDialog.APPEARANCE -> {
            NamiAdaptiveSheet(
                title = "Appearance",
                subtitle = "OLED Black, Obsidian Dark, Material You & Accent",
                onDismiss = { activeDialog = SettingsDialog.NONE }
            ) { _ ->
                Text("Theme Mode", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = TextSecondary)
                AppThemeMode.entries.forEach { mode ->
                    val isSel = settings.themeMode == mode
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { settingsViewModel.setThemeMode(mode) }
                            .padding(horizontal = 4.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        NamiRadioDot(selected = isSel, accent = accent)
                        Spacer(Modifier.width(10.dp))
                        Text(
                            mode.label,
                            color = if (isSel) accent else TextPrimary,
                            fontSize = 13.sp,
                            fontWeight = if (isSel) FontWeight.SemiBold else FontWeight.Normal
                        )
                    }
                }
                HorizontalDivider(thickness = 0.6.dp, color = MaterialTheme.colorScheme.outlineVariant)
                Text("Signature Accent Color", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = TextSecondary)
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    AccentColorOption.entries.forEach { option ->
                        val selected = settings.accentColor == option
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(Color(option.colorHex))
                                .border(
                                    width = if (selected) 2.dp else 1.dp,
                                    color = if (selected) Color.White else Color.Transparent,
                                    shape = CircleShape
                                )
                                .clickable { settingsViewModel.setAccentColor(option) },
                            contentAlignment = Alignment.Center
                        ) {
                            if (selected) {
                                Icon(
                                    Icons.Rounded.Check,
                                    null,
                                    tint = if (option == AccentColorOption.MONOCHROME) Color.Black else Color.White,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        SettingsDialog.NONE -> Unit
    }
}

@Composable
private fun SettingsSectionTitle(title: String) {
    Text(
        text = title.uppercase(),
        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.85f),
        fontSize = 10.5.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.8.sp,
        modifier = Modifier.padding(start = 16.dp, top = 10.dp, bottom = 2.dp)
    )
}

@Composable
private fun SettingsDivider() {
    HorizontalDivider(
        thickness = 0.5.dp,
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
        modifier = Modifier.padding(vertical = 4.dp)
    )
}

@Composable
private fun SettingsClickRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.72f),
            modifier = Modifier.size(18.dp)
        )
        Spacer(Modifier.width(13.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = MaterialTheme.colorScheme.onBackground, fontSize = 13.5.sp, fontWeight = FontWeight.Medium)
            Spacer(Modifier.height(1.dp))
            Text(subtitle, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp, lineHeight = 14.sp)
        }
    }
}

@Composable
private fun SettingsToggleRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val accent = MaterialTheme.colorScheme.primary
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(value = checked, role = Role.Switch, onValueChange = onCheckedChange)
            .padding(horizontal = 16.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.72f),
            modifier = Modifier.size(18.dp)
        )
        Spacer(Modifier.width(13.dp))
        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
            Text(title, color = MaterialTheme.colorScheme.onBackground, fontSize = 13.5.sp, fontWeight = FontWeight.Medium)
            Spacer(Modifier.height(1.dp))
            Text(subtitle, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp, lineHeight = 14.sp)
        }
        NamiSwitch(
            checked = checked,
            onCheckedChange = null,
            accent = accent
        )
    }
}

@Composable
private fun CheckItemRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val accent = MaterialTheme.colorScheme.primary
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .toggleable(value = checked, role = Role.Checkbox, onValueChange = onCheckedChange)
            .padding(horizontal = 4.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        NamiCheckBoxMini(checked = checked, accent = accent)
        Spacer(Modifier.width(11.dp))
        Text(label, color = TextPrimary, fontSize = 13.sp)
    }
}

@Composable
private fun <T> RadioPickerDialog(
    title: String,
    options: List<T>,
    selected: T,
    labelOf: (T) -> String,
    onSelect: (T) -> Unit,
    onDismiss: () -> Unit
) {
    val accent = MaterialTheme.colorScheme.primary
    NamiAdaptiveSheet(
        title = title,
        scrollable = false,
        onDismiss = onDismiss
    ) { isLandscape ->
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = if (isLandscape) 220.dp else 340.dp)
        ) {
            items(options) { opt ->
                val isSel = opt == selected
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onSelect(opt) }
                        .padding(horizontal = 4.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    NamiRadioDot(selected = isSel, accent = accent)
                    Spacer(Modifier.width(11.dp))
                    Text(
                        text = labelOf(opt),
                        color = if (isSel) accent else TextPrimary,
                        fontSize = 13.sp,
                        fontWeight = if (isSel) FontWeight.SemiBold else FontWeight.Normal
                    )
                }
            }
        }
    }
}

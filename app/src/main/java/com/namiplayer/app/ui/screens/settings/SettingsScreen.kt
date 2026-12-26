package com.namiplayer.app.ui.screens.settings

import android.app.Activity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.AutoMode
import androidx.compose.material.icons.rounded.BatteryStd
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Brightness6
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Checkroom
import androidx.compose.material.icons.rounded.Close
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
import androidx.compose.material.icons.rounded.PlayArrow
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
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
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
import com.namiplayer.app.ui.components.NamiUnderlineTabs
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
    val backupMessage by settingsViewModel.backupMessage.collectAsState()
    val libraryState by libraryViewModel.uiState.collectAsState()
    val accent = MaterialTheme.colorScheme.primary
    var activeDialog by remember { mutableStateOf(SettingsDialog.NONE) }
    var selectedSectionTab by remember { mutableIntStateOf(0) } // 0=All, 1=Playback, 2=Audio, 3=Interface & Data

    val maxHz = remember(context) {
        (context as? Activity)?.let { RefreshRateMatcher.getMaxSupportedRefreshRate(it) } ?: 60f
    }

    val backupExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri -> if (uri != null) settingsViewModel.exportBackup(uri) }

    val backupImportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri -> if (uri != null) settingsViewModel.restoreBackup(uri) }

    val displaySummary = buildList {
        if (settings.showRemainingTime) add("Remaining")
        if (settings.showPlaybackClock) add("Clock")
        if (settings.showPlaybackBattery) add("Battery")
    }.joinToString(" • ").ifBlank { "Hidden" }

    val themeShortLabel = when (settings.themeMode) {
        AppThemeMode.OBSIDIAN_DARK -> "Obsidian"
        AppThemeMode.PURE_BLACK_OLED -> "OLED"
        AppThemeMode.SYSTEM_DYNAMIC -> "Dynamic"
        AppThemeMode.LIGHT -> "Light"
    }

    val showFiles = selectedSectionTab == 0 || selectedSectionTab == 3
    val showPlayback = selectedSectionTab == 0 || selectedSectionTab == 1
    val showAudioMedia = selectedSectionTab == 0 || selectedSectionTab == 2
    val showInterfaceData = selectedSectionTab == 0 || selectedSectionTab == 3

    Column(modifier = Modifier.fillMaxSize()) {
        NamiBrandHeader(
            title = "Settings",
            countBadge = "v${BuildConfig.VERSION_NAME}"
        )

        NamiUnderlineTabs(
            options = listOf("All", "Playback", "Audio", "App"),
            selectedIndex = selectedSectionTab,
            onSelected = { selectedSectionTab = it },
            accent = accent
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = 8.dp, bottom = 56.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            // ======================== HERO STATUS CARD ========================
            if (selectedSectionTab == 0) {
                item(key = "hero_card") {
                    SettingsHeroCard(
                        themeLabel = themeShortLabel,
                        accentColor = Color(settings.accentColor.colorHex),
                        decoderShortLabel = settings.decoderMode.shortLabel,
                        refreshHz = maxHz.roundToInt(),
                        highRefreshEnabled = settings.highRefreshRate120Hz,
                        accent = accent,
                        onOpenAppearance = { activeDialog = SettingsDialog.APPEARANCE },
                        onOpenDecoder = { activeDialog = SettingsDialog.DECODER },
                        onToggleRefresh = { settingsViewModel.setHighRefreshRate120Hz(!settings.highRefreshRate120Hz) }
                    )
                }
            }

            if (!backupMessage.isNullOrBlank()) {
                item(key = "backup_banner") {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = accent.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, accent.copy(alpha = 0.55f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 6.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(start = 14.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = backupMessage.orEmpty(),
                                color = MaterialTheme.colorScheme.onBackground,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = { settingsViewModel.consumeBackupMessage() },
                                modifier = Modifier.size(30.dp)
                            ) {
                                Icon(Icons.Rounded.Close, "Dismiss", tint = accent, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }

            // ======================== FILES & LIBRARY ========================
            if (showFiles) {
                item(key = "sec_files") {
                    SettingsSectionHeader(title = "Files & Library", badge = "Storage")
                }
                item(key = "card_files") {
                    SettingsGroupCard {
                        SettingsClickRow(
                            icon = Icons.Rounded.VisibilityOff,
                            title = "Folder Blacklist",
                            subtitle = "Hide unwanted folders from your media library",
                            valueBadge = if (libraryState.hiddenFolders.isEmpty()) "None" else "${libraryState.hiddenFolders.size} hidden",
                            onClick = { activeDialog = SettingsDialog.BLACKLIST }
                        )
                        SettingsInsetDivider()
                        SettingsToggleRow(
                            icon = Icons.Rounded.Description,
                            title = "Show hidden files",
                            subtitle = "Include dot-prefixed media items returned by MediaStore",
                            checked = settings.showHiddenFiles,
                            onCheckedChange = { settingsViewModel.setShowHiddenFiles(it) }
                        )
                    }
                }
            }

            // ======================== PLAYBACK ========================
            if (showPlayback) {
                item(key = "sec_playback") {
                    SettingsSectionHeader(title = "Playback", badge = "Video Engine")
                }
                item(key = "card_playback") {
                    SettingsGroupCard {
                        SettingsClickRow(
                            icon = Icons.Rounded.Replay,
                            title = "Resume playback",
                            subtitle = "Behavior when reopening a partially watched video",
                            valueBadge = settings.resumePlaybackMode.label.substringBefore(" "),
                            onClick = { activeDialog = SettingsDialog.RESUME_MODE }
                        )
                        SettingsInsetDivider()
                        SettingsClickRow(
                            icon = Icons.Rounded.ScreenRotation,
                            title = "Default orientation",
                            subtitle = settings.defaultOrientation.label,
                            valueBadge = when (settings.defaultOrientation) {
                                DefaultOrientationMode.AUTO_SENSOR -> "Sensor"
                                DefaultOrientationMode.MATCH_VIDEO -> "Match"
                                DefaultOrientationMode.LANDSCAPE -> "Land"
                                DefaultOrientationMode.PORTRAIT -> "Port"
                            },
                            onClick = { activeDialog = SettingsDialog.ORIENTATION }
                        )
                        SettingsInsetDivider()
                        SettingsClickRow(
                            icon = Icons.Rounded.Forward10,
                            title = "Skip & rewind interval",
                            subtitle = "Step duration for double-tap and seek buttons",
                            valueBadge = "${settings.doubleTapSeekSeconds}s",
                            onClick = { activeDialog = SettingsDialog.SEEK_STEP }
                        )
                        SettingsInsetDivider()
                        SettingsClickRow(
                            icon = Icons.Rounded.BatteryStd,
                            title = "HUD status overlays",
                            subtitle = displaySummary,
                            onClick = { activeDialog = SettingsDialog.DISPLAY_DURING_PLAYBACK }
                        )
                        SettingsInsetDivider()
                        SettingsToggleRow(
                            icon = Icons.Rounded.SkipNext,
                            title = "Autoplay next episode",
                            subtitle = "Continue automatically through queue; exit when off",
                            checked = settings.autoPlayNext,
                            onCheckedChange = { settingsViewModel.setAutoPlayNext(it) }
                        )
                        SettingsInsetDivider()
                        SettingsToggleRow(
                            icon = Icons.Rounded.PictureInPictureAlt,
                            title = "Auto Picture-in-Picture",
                            subtitle = "Shrink into floating PiP when switching apps",
                            checked = settings.autoPipOnHome,
                            onCheckedChange = { settingsViewModel.setAutoPip(it) }
                        )
                        SettingsInsetDivider()
                        SettingsToggleRow(
                            icon = Icons.Rounded.AutoMode,
                            title = "Auto refresh-rate matching",
                            subtitle = "Sync display Hz to 24 / 25 / 30 / 60 fps cinema cadence",
                            checked = settings.autoRefreshRateMatch,
                            onCheckedChange = { settingsViewModel.setAutoRefreshRateMatch(it) }
                        )
                    }
                }

                // ======================== MEMORY & PREFERENCES ========================
                item(key = "sec_memory") {
                    SettingsSectionHeader(title = "Playback Memory", badge = "Per-Video & Global")
                }
                item(key = "card_memory") {
                    SettingsGroupCard {
                        SettingsToggleRow(
                            icon = Icons.Rounded.History,
                            title = "Remember per-video settings",
                            subtitle = "Keep speed, aspect, audio/sub sync & dual subs per video",
                            checked = settings.rememberPerVideoSettings,
                            onCheckedChange = { settingsViewModel.setRememberPerVideoSettings(it) }
                        )
                        SettingsInsetDivider()
                        SettingsToggleRow(
                            icon = Icons.Rounded.Brightness6,
                            title = "Remember brightness",
                            subtitle = "Persist custom player brightness instead of system level",
                            checked = settings.rememberBrightness,
                            onCheckedChange = { settingsViewModel.setRememberBrightness(it) }
                        )
                        SettingsInsetDivider()
                        SettingsToggleRow(
                            icon = Icons.Rounded.Headphones,
                            title = "Remember background play",
                            subtitle = "Hand off video audio to background playback on exit",
                            checked = settings.rememberBackgroundPlay,
                            onCheckedChange = { settingsViewModel.setRememberBackgroundPlay(it) }
                        )
                        SettingsInsetDivider()
                        SettingsToggleRow(
                            icon = Icons.Rounded.AspectRatio,
                            title = "Remember aspect ratio",
                            subtitle = "Reuse your preferred crop/fit ratio across videos",
                            checked = settings.rememberAspectRatio,
                            onCheckedChange = { settingsViewModel.setRememberAspectRatio(it) }
                        )
                        SettingsInsetDivider()
                        SettingsToggleRow(
                            icon = Icons.Rounded.Speed,
                            title = "Remember playback speed",
                            subtitle = "Keep your last selected playback speed for all videos",
                            checked = settings.rememberSpeed,
                            onCheckedChange = { settingsViewModel.setRememberSpeed(it) }
                        )
                    }
                }

                // ======================== GESTURES & CONTROLS ========================
                item(key = "sec_gestures") {
                    SettingsSectionHeader(title = "Gestures & Tactile Feel", badge = "Controls")
                }
                item(key = "card_gestures") {
                    SettingsGroupCard {
                        SettingsClickRow(
                            icon = Icons.Rounded.TouchApp,
                            title = "Gesture controls & zones",
                            subtitle = "Zone ${settings.doubleTapSeekZonePercent}% • Hold: ${settings.longPressAction.label}",
                            valueBadge = String.format(Locale.US, "%.1fx", settings.swipeSensitivity),
                            onClick = { activeDialog = SettingsDialog.GESTURE_CONTROLS }
                        )
                        SettingsInsetDivider()
                        SettingsToggleRow(
                            icon = Icons.Rounded.TouchApp,
                            title = "Haptic micro-feedback",
                            subtitle = "Crisp tactile clicks on skips, lock, toggles & fine scrub",
                            checked = settings.hapticFeedbackEnabled,
                            onCheckedChange = { settingsViewModel.setHapticFeedbackEnabled(it) }
                        )
                    }
                }
            }

            // ======================== DECODER, AUDIO & SUBTITLES ========================
            if (showAudioMedia) {
                item(key = "sec_media") {
                    SettingsSectionHeader(title = "Decoder, Audio & Subtitles", badge = "Tracks")
                }
                item(key = "card_media") {
                    SettingsGroupCard {
                        SettingsClickRow(
                            icon = Icons.Rounded.Memory,
                            title = "Decoder engine",
                            subtitle = settings.decoderMode.description,
                            valueBadge = settings.decoderMode.shortLabel,
                            onClick = { activeDialog = SettingsDialog.DECODER }
                        )
                        SettingsInsetDivider()
                        SettingsClickRow(
                            icon = Icons.Rounded.Language,
                            title = "Preferred audio language",
                            subtitle = "Auto-select matching audio track when available",
                            valueBadge = MediaFormatters.languageDisplayName(settings.preferredAudioLanguage),
                            onClick = { activeDialog = SettingsDialog.AUDIO_LANG }
                        )
                        SettingsInsetDivider()
                        SettingsToggleRow(
                            icon = Icons.Rounded.ClosedCaption,
                            title = "Show subtitles by default",
                            subtitle = "Automatically enable embedded or sidecar captions",
                            checked = settings.showSubtitlesByDefault,
                            onCheckedChange = { settingsViewModel.setShowSubtitlesByDefault(it) }
                        )
                        SettingsInsetDivider()
                        SettingsClickRow(
                            icon = Icons.Rounded.Language,
                            title = "Preferred subtitle language",
                            subtitle = "Auto-select matching caption track when available",
                            valueBadge = MediaFormatters.languageDisplayName(settings.preferredSubtitleLanguage),
                            onClick = { activeDialog = SettingsDialog.SUBTITLE_LANG }
                        )
                        SettingsInsetDivider()
                        SettingsClickRow(
                            icon = Icons.Rounded.CameraAlt,
                            title = "Screenshot capture",
                            subtitle = "${settings.screenshotPrefix}_*.${settings.screenshotFormat.ext}",
                            valueBadge = settings.screenshotFormat.ext.uppercase(),
                            onClick = { activeDialog = SettingsDialog.SCREENSHOT_CONFIG }
                        )
                    }
                }

                // ======================== MUSIC ENGINE ========================
                item(key = "sec_music") {
                    SettingsSectionHeader(title = "Music Engine", badge = "Audiophile")
                }
                item(key = "card_music") {
                    SettingsGroupCard {
                        SettingsToggleRow(
                            icon = Icons.Rounded.MusicNote,
                            title = "Show Nami Music tab",
                            subtitle = "Dedicated hi-res offline music library & player",
                            checked = settings.showMusicTab,
                            onCheckedChange = { settingsViewModel.setShowMusicTab(it) }
                        )
                        SettingsInsetDivider()
                        SettingsToggleRow(
                            icon = Icons.Rounded.Checkroom,
                            title = "Dynamic album-art OLED glow",
                            subtitle = "Ambient artwork palette halo behind Now Playing",
                            checked = settings.dynamicMusicGlow,
                            onCheckedChange = { settingsViewModel.setDynamicMusicGlow(it) }
                        )
                        SettingsInsetDivider()
                        SettingsToggleRow(
                            icon = Icons.Rounded.Equalizer,
                            title = "ReplayGain normalization",
                            subtitle = "Read FLAC/ID3 ReplayGain tags to balance track volume",
                            checked = settings.equalizerConfig.replayGainEnabled,
                            onCheckedChange = { settingsViewModel.setReplayGainEnabled(it) }
                        )
                        SettingsInsetDivider()
                        SettingsToggleRow(
                            icon = Icons.Rounded.Bedtime,
                            title = "Sleep timer 15s smooth fade-out",
                            subtitle = "Gradually lower volume before sleep timer pauses",
                            checked = settings.sleepTimerFadeOut,
                            onCheckedChange = { settingsViewModel.setSleepTimerFadeOut(it) }
                        )
                    }
                }
            }

            // ======================== DISPLAY & NAVIGATION ========================
            if (showInterfaceData) {
                item(key = "sec_display") {
                    SettingsSectionHeader(title = "Display & Navigation", badge = "Interface")
                }
                item(key = "card_display") {
                    SettingsGroupCard {
                        SettingsClickRow(
                            icon = Icons.Rounded.Checkroom,
                            title = "Appearance & Accent",
                            subtitle = "${settings.themeMode.label} • ${settings.accentColor.label}",
                            valueBadge = themeShortLabel,
                            onClick = { activeDialog = SettingsDialog.APPEARANCE }
                        )
                        SettingsInsetDivider()
                        SettingsToggleRow(
                            icon = Icons.Rounded.Speed,
                            title = "120Hz Ultra-Smooth UI",
                            subtitle = if (maxHz >= 90f) {
                                "${maxHz.roundToInt()}Hz display detected • Locks peak refresh rate"
                            } else {
                                "Prefer highest supported screen refresh rate"
                            },
                            checked = settings.highRefreshRate120Hz,
                            onCheckedChange = { settingsViewModel.setHighRefreshRate120Hz(it) }
                        )
                        SettingsInsetDivider()
                        SettingsToggleRow(
                            icon = Icons.Rounded.Dns,
                            title = "Show Network & SMB tab",
                            subtitle = "Direct SMB/NAS, WebDAV, DLNA & Wi-Fi transfer tab",
                            checked = settings.showNetworkTab,
                            onCheckedChange = { settingsViewModel.setShowNetworkTab(it) }
                        )
                        SettingsInsetDivider()
                        SettingsToggleRow(
                            icon = Icons.Rounded.History,
                            title = "Show Recently Played",
                            subtitle = "Display quick continue-watching shortcuts in library",
                            checked = settings.showRecentlyPlayed,
                            onCheckedChange = { settingsViewModel.setShowRecentlyPlayed(it) }
                        )
                        SettingsInsetDivider()
                        SettingsToggleRow(
                            icon = Icons.Rounded.PlayCircleOutline,
                            title = "Floating resume button",
                            subtitle = "Quick-resume FAB for your last played video",
                            checked = settings.showFloatingPlayButton,
                            onCheckedChange = { settingsViewModel.setShowFloatingPlayButton(it) }
                        )
                    }
                }

                // ======================== PRIVACY & BACKUP ========================
                item(key = "sec_privacy") {
                    SettingsSectionHeader(title = "Privacy & Backup", badge = "Vault & Data")
                }
                item(key = "card_privacy") {
                    SettingsGroupCard {
                        SettingsToggleRow(
                            icon = Icons.Rounded.Fingerprint,
                            title = "Private Vault biometric unlock",
                            subtitle = "Unlock AES-256 vault with fingerprint or face",
                            checked = settings.vaultBiometricEnabled,
                            onCheckedChange = { settingsViewModel.setVaultBiometric(it) }
                        )
                        SettingsInsetDivider()
                        SettingsClickRow(
                            icon = Icons.Rounded.FileDownload,
                            title = "Export backup (.nami)",
                            subtitle = "Save playlists, bookmarks, EQ & all preferences",
                            valueBadge = "Export",
                            onClick = { backupExportLauncher.launch("namiplayer_backup.nami") }
                        )
                        SettingsInsetDivider()
                        SettingsClickRow(
                            icon = Icons.Rounded.FileOpen,
                            title = "Restore backup (.nami)",
                            subtitle = "Import preferences, EQ profiles, playlists & bookmarks",
                            valueBadge = "Import",
                            onClick = { backupImportLauncher.launch(arrayOf("*/*")) }
                        )
                    }
                }
            }

            // ======================== ABOUT FOOTER CARD ========================
            item(key = "about_footer") {
                Spacer(Modifier.height(14.dp))
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
                    tonalElevation = 2.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "NamiPlayer v${BuildConfig.VERSION_NAME}",
                                    color = MaterialTheme.colorScheme.onBackground,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "100% Free • Zero Ads • Zero Tracking",
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontSize = 12.sp
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = accent.copy(alpha = 0.16f),
                                border = BorderStroke(0.8.dp, accent.copy(alpha = 0.5f))
                            ) {
                                Text(
                                    text = "OPEN",
                                    color = accent,
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.8.sp,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf("120Hz UI", "Media3 ExoPlayer", "10-Band DSP", "SMB / DLNA", "AES-256 Vault").forEach { tag ->
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                                    border = BorderStroke(0.6.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                                ) {
                                    Text(
                                        text = tag,
                                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f),
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.Medium,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }
                }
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
                                .clip(RoundedCornerShape(10.dp))
                                .toggleable(value = isHidden, role = Role.Checkbox) {
                                    libraryViewModel.toggleFolderBlacklist(folder.bucketId, folder.name, isHidden)
                                }
                                .padding(horizontal = 6.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.FolderSpecial, null, tint = TextSecondary, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(folder.name, color = TextPrimary, fontSize = 13.5.sp, fontWeight = FontWeight.Medium)
                                Text("${folder.videoCount} videos", color = TextSecondary, fontSize = 11.5.sp)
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
                SheetToggleRow(Icons.Rounded.Brightness6, "Brightness & Volume Swipes", "Vertical swipe on left / right half", settings.gestureBrightnessVolume) {
                    settingsViewModel.setGestureBrightnessVolume(it)
                }
                SheetToggleRow(Icons.Rounded.SwapHoriz, "Swap Brightness & Volume sides", "Left = Volume, Right = Brightness", settings.swapBrightnessVolumeSides) {
                    settingsViewModel.setSwapBrightnessVolumeSides(it)
                }
                SheetToggleRow(Icons.Rounded.Speed, "200% Software Volume Boost", "Allow swiping volume past 100% up to 200%", settings.gestureVolumeBoost200) {
                    settingsViewModel.setGestureVolumeBoost200(it)
                }
                SheetToggleRow(Icons.Rounded.Forward10, "Horizontal Swipe to Seek", "Slide horizontally to scrub video timeline", settings.gestureSeek) {
                    settingsViewModel.setGestureSeek(it)
                }
                SheetToggleRow(Icons.Rounded.TouchApp, "Double-Tap to Skip", "Double-tap left/right to skip, center to pause", settings.gestureDoubleTap) {
                    settingsViewModel.setGestureDoubleTap(it)
                }
                SheetToggleRow(Icons.Rounded.AspectRatio, "Pinch-to-Zoom & Pan", "2-finger pinch zoom from 50% to 400%", settings.gesturePinchZoom) {
                    settingsViewModel.setGesturePinchZoom(it)
                }
                SheetToggleRow(Icons.Rounded.Speed, "Long-Press Gesture Enabled", "Hold screen to trigger custom speed or action", settings.gestureLongPress2x) {
                    settingsViewModel.setGestureLongPress2x(it)
                }
                SheetToggleRow(Icons.Rounded.PlayCircleOutline, "Keep Controls Visible", "Never auto-hide player HUD unless tapped", settings.keepControlsVisible) {
                    settingsViewModel.setKeepControlsVisible(it)
                }
                SheetToggleRow(Icons.Rounded.CameraAlt, "Thumbnail Seek Preview", "Show live video frames while scrubbing", settings.thumbnailSeekPreview) {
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
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(Color(option.colorHex))
                                .border(
                                    width = if (selected) 2.5.dp else 1.dp,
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
                                    modifier = Modifier.size(17.dp)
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
private fun SettingsHeroCard(
    themeLabel: String,
    accentColor: Color,
    decoderShortLabel: String,
    refreshHz: Int,
    highRefreshEnabled: Boolean,
    accent: Color,
    onOpenAppearance: () -> Unit,
    onOpenDecoder: () -> Unit,
    onToggleRefresh: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
        tonalElevation = 3.dp,
        shadowElevation = 3.dp,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 6.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            accent.copy(alpha = 0.14f),
                            Color.Transparent
                        )
                    )
                )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = accent.copy(alpha = 0.18f),
                        border = BorderStroke(1.dp, accent.copy(alpha = 0.55f)),
                        modifier = Modifier.size(46.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = null,
                                tint = accent,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "NamiPlayer",
                                color = MaterialTheme.colorScheme.onBackground,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Surface(
                                shape = RoundedCornerShape(7.dp),
                                color = accent.copy(alpha = 0.18f)
                            ) {
                                Text(
                                    text = "v${BuildConfig.VERSION_NAME}",
                                    color = accent,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "Native 120Hz Cinema & Audiophile Engine",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 12.sp
                        )
                    }
                }

                // 3-Column Tactile Quick-Status Tiles
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    HeroQuickTile(
                        label = "Theme",
                        value = themeLabel,
                        dotColor = accentColor,
                        highlighted = false,
                        accent = accent,
                        modifier = Modifier.weight(1f),
                        onClick = onOpenAppearance
                    )
                    HeroQuickTile(
                        label = "Decoder",
                        value = decoderShortLabel,
                        dotColor = null,
                        highlighted = decoderShortLabel != "HW",
                        accent = accent,
                        modifier = Modifier.weight(1f),
                        onClick = onOpenDecoder
                    )
                    HeroQuickTile(
                        label = "Display",
                        value = if (highRefreshEnabled) "${refreshHz}Hz" else "Auto",
                        dotColor = if (highRefreshEnabled) accent else null,
                        highlighted = highRefreshEnabled,
                        accent = accent,
                        modifier = Modifier.weight(1f),
                        onClick = onToggleRefresh
                    )
                }
            }
        }
    }
}

@Composable
private fun HeroQuickTile(
    label: String,
    value: String,
    dotColor: Color?,
    highlighted: Boolean,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(13.dp),
        color = if (highlighted) accent.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
        border = BorderStroke(
            width = 0.8.dp,
            color = if (highlighted) accent.copy(alpha = 0.6f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
        ),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = label.uppercase(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 9.5.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.6.sp
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                if (dotColor != null) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(dotColor)
                    )
                }
                Text(
                    text = value,
                    color = if (highlighted) accent else MaterialTheme.colorScheme.onBackground,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun SettingsSectionHeader(
    title: String,
    badge: String
) {
    val accent = MaterialTheme.colorScheme.primary
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 18.dp, end = 18.dp, top = 16.dp, bottom = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .width(3.5.dp)
                    .height(14.dp)
                    .clip(CircleShape)
                    .background(accent)
            )
            Text(
                text = title,
                color = MaterialTheme.colorScheme.onBackground,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.2.sp
            )
        }
        Text(
            text = badge.uppercase(),
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.8.sp
        )
    }
}

@Composable
private fun SettingsGroupCard(
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
        tonalElevation = 2.dp,
        shadowElevation = 2.dp,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth(), content = content)
    }
}

@Composable
private fun SettingsInsetDivider() {
    HorizontalDivider(
        thickness = 0.6.dp,
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
        modifier = Modifier.padding(start = 64.dp, end = 14.dp)
    )
}

@Composable
private fun SettingsIconWell(
    icon: ImageVector,
    highlighted: Boolean
) {
    val accent = MaterialTheme.colorScheme.primary
    Surface(
        shape = RoundedCornerShape(11.dp),
        color = if (highlighted) accent.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.75f),
        border = BorderStroke(
            width = 0.7.dp,
            color = if (highlighted) accent.copy(alpha = 0.48f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)
        ),
        modifier = Modifier.size(38.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (highlighted) accent else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.84f),
                modifier = Modifier.size(19.dp)
            )
        }
    }
}

@Composable
private fun SettingsClickRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    valueBadge: String? = null,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SettingsIconWell(icon = icon, highlighted = false)
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
            Text(
                text = title,
                color = MaterialTheme.colorScheme.onBackground,
                fontSize = 14.5.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = subtitle,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 12.sp,
                lineHeight = 16.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (!valueBadge.isNullOrBlank()) {
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.85f),
                border = BorderStroke(0.6.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.38f))
            ) {
                Text(
                    text = valueBadge,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
            Spacer(Modifier.width(4.dp))
        }
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
            modifier = Modifier.size(18.dp)
        )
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
            .padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SettingsIconWell(icon = icon, highlighted = checked)
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
            Text(
                text = title,
                color = MaterialTheme.colorScheme.onBackground,
                fontSize = 14.5.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = subtitle,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 12.sp,
                lineHeight = 16.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        NamiSwitch(
            checked = checked,
            onCheckedChange = null,
            accent = accent
        )
    }
}

@Composable
private fun SheetToggleRow(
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
            .clip(RoundedCornerShape(10.dp))
            .toggleable(value = checked, role = Role.Switch, onValueChange = onCheckedChange)
            .padding(horizontal = 4.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (checked) accent else TextSecondary,
            modifier = Modifier.size(18.dp)
        )
        Spacer(Modifier.width(11.dp))
        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
            Text(title, color = TextPrimary, fontSize = 13.5.sp, fontWeight = FontWeight.Medium)
            Text(subtitle, color = TextSecondary, fontSize = 11.sp, lineHeight = 14.sp)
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
            .padding(horizontal = 4.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        NamiCheckBoxMini(checked = checked, accent = accent)
        Spacer(Modifier.width(11.dp))
        Text(label, color = TextPrimary, fontSize = 13.5.sp, fontWeight = FontWeight.Medium)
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
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onSelect(opt) }
                        .padding(horizontal = 6.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    NamiRadioDot(selected = isSel, accent = accent)
                    Spacer(Modifier.width(11.dp))
                    Text(
                        text = labelOf(opt),
                        color = if (isSel) accent else TextPrimary,
                        fontSize = 13.5.sp,
                        fontWeight = if (isSel) FontWeight.SemiBold else FontWeight.Normal
                    )
                }
            }
        }
    }
}

package com.namiplayer.app.data.model

import android.net.Uri
import androidx.compose.runtime.Immutable
import kotlin.math.roundToInt

enum class AppThemeMode(val label: String) {
    OBSIDIAN_DARK("Obsidian Dark"),
    PURE_BLACK_OLED("Pure Black OLED"),
    SYSTEM_DYNAMIC("Material You (Dynamic)"),
    LIGHT("Clean Light")
}

enum class LongPressAction(val label: String) {
    SPEED_BOOST("Speed Boost (2x)"),
    FINE_SCRUB("Fine Scrub Lock"),
    MUTE_TOGGLE("Mute / Unmute")
}

enum class AccentColorOption(val label: String, val colorHex: Long, val softHex: Long) {
    AZURE("Nami Azure", 0xFF3B82F6, 0xFF60A5FA),
    EMERALD("Emerald", 0xFF10B981, 0xFF34D399),
    CORAL("Crimson", 0xFFF43F5E, 0xFFFB7185),
    VIOLET("Violet", 0xFF8B5CF6, 0xFFA78BFA),
    AMBER("Amber Gold", 0xFFF59E0B, 0xFFFBBF24),
    MONOCHROME("Pure White", 0xFFE5E7EB, 0xFFFFFFFF)
}

enum class ResumePlaybackMode(val label: String) {
    ASK_EVERY_TIME("Ask every time"),
    ALWAYS_RESUME("Always resume"),
    START_OVER("Start from beginning")
}

enum class DefaultOrientationMode(val label: String) {
    AUTO_SENSOR("Auto rotate (Sensor)"),
    MATCH_VIDEO("Match video orientation"),
    LANDSCAPE("Landscape"),
    PORTRAIT("Portrait")
}

enum class ScreenshotFormat(val label: String, val ext: String, val mimeType: String) {
    PNG("PNG (Lossless)", "png", "image/png"),
    JPEG("JPEG (Compact)", "jpg", "image/jpeg"),
    WEBP("WebP (Modern)", "webp", "image/webp")
}

enum class HomeBrowseMode(val label: String) {
    ALL_FOLDERS("All folders"),
    SERIES_ANIME("Series & Anime"),
    ALL_VIDEOS("All videos"),
    RECENTLY_ADDED("Recently added"),
    RECENTLY_PLAYED("Recently played"),
    FAVORITES("Favorites")
}

enum class DecoderMode(val label: String, val shortLabel: String, val description: String) {
    HARDWARE("Hardware (HW)", "HW", "GPU accelerated • Best battery & 4K"),
    HARDWARE_PLUS("Hardware+ (HW+)", "HW+", "Hardware with automatic fallback"),
    SOFTWARE("Software (SW)", "SW", "CPU decode • Widest format support")
}

enum class AspectRatioMode(val label: String) {
    FIT("Fit"),
    FILL("Crop"),
    STRETCH("Stretch"),
    RATIO_16_9("16:9"),
    RATIO_4_3("4:3"),
    RATIO_21_9("21:9"),
    ORIGINAL("100%")
}

enum class VideoSortOption(val label: String) {
    DATE_DESC("Date (Newest)"),
    DATE_ASC("Date (Oldest)"),
    NAME_ASC("Name (A–Z)"),
    NAME_DESC("Name (Z–A)"),
    SIZE_DESC("Size (Largest)"),
    DURATION_DESC("Duration (Longest)"),
    RESOLUTION_DESC("Resolution (Highest)")
}

enum class VideoFilterChip(val label: String) {
    ALL("All"),
    RECENT("Recent"),
    UNWATCHED("Unwatched"),
    ULTRA_HD("HD / 4K"),
    FAVORITES("Favorites")
}

enum class VideoFilterPreset(
    val label: String,
    val brightness: Float,
    val contrast: Float,
    val saturation: Float,
    val warmth: Float
) {
    NORMAL("Original", 0f, 1f, 1f, 0f),
    VIVID("Vivid", 0.04f, 1.15f, 1.32f, 0f),
    CINEMA("Cinema", -0.02f, 1.10f, 0.92f, 0.14f),
    COOL("Cool Crisp", 0.02f, 1.08f, 1.10f, -0.14f),
    NOIR("Noir B&W", 0f, 1.20f, 0f, 0f),
    VINTAGE("Vintage", 0.03f, 0.95f, 0.72f, 0.22f),
    NIGHT_CARE("Night Cinema", -0.06f, 0.96f, 0.93f, 0.14f)
}

@Immutable
data class VideoColorConfig(
    val preset: VideoFilterPreset = VideoFilterPreset.NORMAL,
    val brightness: Float = 0f,
    val contrast: Float = 1f,
    val saturation: Float = 1f,
    val warmth: Float = 0f,
    val sharpenEnabled: Boolean = false,
    val debandEnabled: Boolean = false,
    val hdrToneMapEnabled: Boolean = false,
    val upscaleClarity: Boolean = false
) {
    val isModified: Boolean
        get() = preset != VideoFilterPreset.NORMAL ||
            brightness != 0f || contrast != 1f || saturation != 1f || warmth != 0f ||
            sharpenEnabled || debandEnabled || hdrToneMapEnabled || upscaleClarity
}

enum class SubtitleFontFamily(val label: String) {
    SANS("Clean Sans"),
    SERIF("Classic Serif"),
    MONOSPACE("Monospace"),
    CONDENSED("Cinema Bold")
}

@Immutable
data class SubtitleStyleConfig(
    val fontSizeSp: Float = 19f,
    val fontFamily: SubtitleFontFamily = SubtitleFontFamily.SANS,
    val textColorArgb: Long = 0xFFFFFFFF,
    val bgColorArgb: Long = 0xFF000000,
    val bgAlpha: Float = 0.55f,
    val outlineEnabled: Boolean = true,
    val bold: Boolean = false,
    val bottomMarginPercent: Float = 0.08f
)

@Immutable
data class SubtitleCue(
    val startMs: Long,
    val endMs: Long,
    val text: String,
    val alignment: Int = 2, // ASS numpad alignment: 1..3 bottom, 4..6 mid, 7..9 top (8 = top-center!)
    val isItalic: Boolean = false,
    val isBold: Boolean = false,
    val textColorArgb: Long? = null,
    val outlineColorArgb: Long? = null,
    val fontScale: Float = 1f,
    val posXFrac: Float? = null,
    val posYFrac: Float? = null,
    val fadeInMs: Long = 0L,
    val fadeOutMs: Long = 0L,
    val underline: Boolean = false,
    val strikeout: Boolean = false,
    val karaokeTokens: List<Pair<Long, String>> = emptyList()
)

@Immutable
data class TrackOption(
    val id: String,
    val groupIndex: Int,
    val trackIndex: Int,
    val label: String,
    val language: String?,
    val codec: String?,
    val isSelected: Boolean
)

/**
 * True 10-Band Audiophile DSP Presets (31Hz, 62Hz, 125Hz, 250Hz, 500Hz, 1kHz, 2kHz, 4kHz, 8kHz, 16kHz in mB).
 */
enum class EqualizerPreset(val label: String, val bandLevelsMb: List<Int>) {
    FLAT("Flat", listOf(0, 0, 0, 0, 0, 0, 0, 0, 0, 0)),
    AUDIOPHILE_V("Audiophile", listOf(350, 250, 100, -50, -100, 0, 150, 300, 350, 250)),
    CINEMA("Cinema", listOf(450, 350, 150, 0, -50, 100, 250, 300, 350, 200)),
    BASS_BOOST("Bass Boost", listOf(750, 600, 400, 150, 0, 0, 50, 100, 100, 50)),
    HIP_HOP("Hip-Hop", listOf(650, 500, 250, 50, -100, 0, 150, 250, 300, 200)),
    VOCAL("Vocal Clarity", listOf(-250, -150, 0, 150, 350, 500, 450, 300, 100, -50)),
    POP("Pop", listOf(100, 250, 350, 250, 100, 0, 150, 250, 200, 150)),
    ROCK("Rock", listOf(500, 350, 150, -100, -150, 50, 250, 400, 450, 350)),
    CLASSICAL("Classical", listOf(350, 250, 150, 0, -50, -50, 100, 250, 350, 400)),
    JAZZ("Jazz", listOf(300, 200, 100, 150, 200, 200, 150, 200, 300, 250)),
    ELECTRONIC("Electronic", listOf(600, 450, 200, 0, -100, 100, 250, 400, 500, 450)),
    CUSTOM("Custom", listOf(0, 0, 0, 0, 0, 0, 0, 0, 0, 0))
}

@Immutable
data class EqualizerConfig(
    val enabled: Boolean = false,
    val preset: EqualizerPreset = EqualizerPreset.FLAT,
    val bandLevelsMb: List<Int> = List(10) { 0 },
    val preampDb: Float = 0f,
    val stereoBalance: Float = 0f, // -1f (Left) .. 0f (Center) .. +1f (Right)
    val bassBoostStrength: Int = 0,
    val virtualizerStrength: Int = 0,
    val loudnessGainMb: Int = 0,
    val nightAudioMode: Boolean = false,
    val dialogueBoost: Boolean = false,
    val monoDownmix: Boolean = false,
    val crossfadeSeconds: Int = 0,
    val replayGainEnabled: Boolean = true
) {
    /**
     * Guarantees 10 bands even when migrating legacy 5-band DataStore preferences.
     */
    fun normalized10BandLevelsMb(): List<Int> = when {
        bandLevelsMb.size == 10 -> bandLevelsMb
        bandLevelsMb.size == 5 -> listOf(
            bandLevelsMb[0], bandLevelsMb[0],
            bandLevelsMb[1], bandLevelsMb[1],
            bandLevelsMb[2], bandLevelsMb[2],
            bandLevelsMb[3], bandLevelsMb[3],
            bandLevelsMb[4], bandLevelsMb[4]
        )
        else -> List(10) { idx -> bandLevelsMb.getOrElse(idx) { 0 } }
    }
}

@Immutable
data class AbRepeatState(
    val pointAMs: Long? = null,
    val pointBMs: Long? = null
) {
    val isLooping: Boolean
        get() = pointAMs != null && pointBMs != null && pointBMs > pointAMs
}

enum class RepeatModeOption(val label: String) {
    OFF("No Repeat"),
    ONE("Repeat One"),
    ALL("Repeat All")
}

enum class NetworkProtocol(val label: String) {
    HTTP_STREAM("Direct URL / HLS / DASH"),
    WEBDAV("WebDAV Server"),
    SMB_SHARE("SMB / NAS Share (v2/v3)")
}

enum class ClipExportFormat(val label: String) {
    LOSSLESS_MP4("Lossless MP4"),
    ANIMATED_GIF("Animated GIF")
}

enum class SmartMusicPlaylistKind(val label: String, val subtitle: String) {
    MOST_PLAYED("Most Played", "Your heaviest rotation tracks"),
    RECENTLY_PLAYED("Recently Played", "Jump right back into recent sessions"),
    HIRES_STUDIO("Hi-Res 24-Bit Studio", "Lossless 24-bit & >48kHz master tracks"),
    RECENTLY_ADDED("Recently Added", "Newest tracks discovered on device")
}

@Immutable
data class ListeningStatsSummary(
    val totalPlays: Int = 0,
    val totalListenMs: Long = 0L,
    val topArtist: String = "—",
    val topTrackTitle: String = "—",
    val losslessPercent: Int = 0,
    val hiResCount: Int = 0
)

@Immutable
data class VideoItem(
    val id: Long,
    val uri: Uri,
    val displayName: String,
    val title: String,
    val folderName: String,
    val folderPath: String,
    val filePath: String = "",
    val bucketId: String,
    val durationMs: Long,
    val sizeBytes: Long,
    val width: Int,
    val height: Int,
    val mimeType: String,
    val dateAddedSec: Long,
    val dateModifiedSec: Long,
    val watchedPositionMs: Long = 0L,
    val lastPlayedAt: Long = 0L,
    val isFavorite: Boolean = false,
    val isPrivateVault: Boolean = false
) {
    val resolutionBadge: String
        get() = when {
            width >= 3840 || height >= 2160 -> "4K"
            width >= 2560 || height >= 1440 -> "2K"
            width >= 1920 || height >= 1080 -> "1080p"
            width >= 1280 || height >= 720 -> "720p"
            width > 0 && height > 0 -> "${minOf(width, height)}p"
            else -> mimeType.substringAfter("/", "VIDEO").uppercase()
        }

    val isHdOrHigher: Boolean
        get() = width >= 1280 || height >= 720

    val watchProgress: Float
        get() = if (durationMs > 0L) (watchedPositionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f

    val isWatched: Boolean
        get() = watchProgress >= 0.92f
}

enum class MusicFilterChip(val label: String) {
    ALL("All"),
    FLAC("FLAC"),
    LOSSLESS("Lossless"),
    BIT_24("24B"),
    HI_RES(" >48kHz"),
    FAVORITES("Favorites")
}

enum class PlayerShortcutItem(val label: String) {
    EQUALIZER("Equalizer"),
    SPEED("Speed"),
    SCREENSHOT("Screenshot"),
    BACKGROUND("Background Play"),
    ROTATION("Screen Rotation"),
    CHAPTERS("Chapters"),
    SCENES("Scenes"),
    AB_REPEAT("A - B Repeat"),
    SLEEP_TIMER("Sleep Timer"),
    MUTE("Mute"),
    LOOP("Loop"),
    SHUFFLE("Shuffle"),
    NIGHT_MODE("Night Mode");

    companion object {
        val defaultEnabled: Set<PlayerShortcutItem> = entries.toSet()
    }
}

object EpisodeMetadataParser {
    private val seRegex = Regex("""(?i)(?:^|[\s._\-\[(])S(\d{1,2})[\s._-]*E(\d{1,3})(?=[\s._\-\])]|$)""")
    private val epOnlyRegex = Regex("""(?i)(?:^|[\s._\-\[(])(?:EP|Episode)[\s._-]*(\d{1,3})(?=[\s._\-\])]|$)""")
    private val langHints = listOf(
        "Hindi" to "Hindi",
        "English" to "English",
        "Dual" to "Dual Audio",
        "Japanese" to "Japanese",
        "Tamil" to "Tamil",
        "Telugu" to "Telugu",
        "Korean" to "Korean"
    )

    fun extractBadge(title: String): String? {
        val se = seRegex.find(title)?.let { m ->
            "S${m.groupValues[1].padStart(2, '0')}E${m.groupValues[2].padStart(2, '0')}"
        } ?: epOnlyRegex.find(title)?.let { m ->
            "EP${m.groupValues[1].padStart(2, '0')}"
        }
        val lang = langHints.firstOrNull { title.contains(it.first, ignoreCase = true) }?.second
        return listOfNotNull(se, lang).joinToString(" · ").ifBlank { null }
    }
}

@Immutable
data class AudioItem(
    val id: Long,
    val uri: Uri,
    val title: String,
    val artist: String,
    val album: String,
    val albumId: Long,
    val albumArtUri: Uri?,
    val folderName: String,
    val folderPath: String = "",
    val filePath: String = "",
    val durationMs: Long,
    val sizeBytes: Long,
    val mimeType: String,
    val dateAddedSec: Long,
    val trackNumber: Int = 0,
    val year: Int = 0,
    val bitrateKbps: Int = 0,
    val sampleRateHz: Int = 44100,
    val bitDepth: Int = 16,
    val formatTag: String = "AUDIO",
    val isFavorite: Boolean = false,
    val durationLabel: String = MediaFormatters.formatDuration(durationMs),
    val subtitleLine: String = "$artist • $album"
) {
    val isLossless: Boolean
        get() = formatTag in setOf("FLAC", "WAV", "ALAC", "DSD", "APE")

    val isFlac: Boolean
        get() = formatTag == "FLAC"

    val is24Bit: Boolean
        get() = bitDepth >= 24

    val isHiResSampleRate: Boolean
        get() = sampleRateHz > 48000

    val qualityBadge: String
        get() = when {
            isLossless -> "$formatTag ${bitDepth}B"
            bitrateKbps > 0 -> "$formatTag ${bitrateKbps}K"
            else -> formatTag
        }

    val albumYearLabel: String
        get() = if (year > 1900) "$album • $year" else album
}

@Immutable
data class FolderItem(
    val bucketId: String,
    val name: String,
    val path: String,
    val videoCount: Int,
    val totalSizeBytes: Long,
    val latestThumbnailUri: Uri?,
    val newVideoCount: Int,
    val hasLastPlayedVideo: Boolean = false,
    val latestDateAddedSec: Long = 0L
)

data class WebDavEntry(
    val name: String,
    val href: String,
    val fullUrl: String,
    val isDirectory: Boolean,
    val sizeBytes: Long = 0L,
    val mimeType: String = "",
    val lastModified: String = ""
)

data class MediaMetadataInfo(
    val title: String,
    val pathOrUri: String,
    val fileSize: String,
    val duration: String,
    val resolution: String,
    val frameRate: String,
    val videoCodec: String,
    val audioCodec: String,
    val bitrate: String,
    val mimeType: String
)

object MediaFormatters {
    fun formatDuration(ms: Long): String {
        val safeMs = ms.coerceAtLeast(0L)
        val totalSeconds = safeMs / 1000L
        val hours = totalSeconds / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L
        return if (hours > 0L) {
            String.format("%d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format("%02d:%02d", minutes, seconds)
        }
    }

    fun formatFileSize(bytes: Long): String {
        if (bytes <= 0L) return "0 B"
        val kb = 1024.0
        val mb = kb * 1024.0
        val gb = mb * 1024.0
        return when {
            bytes >= gb -> String.format("%.2f GB", bytes / gb)
            bytes >= mb -> String.format("%.1f MB", bytes / mb)
            bytes >= kb -> String.format("%.0f KB", bytes / kb)
            else -> "$bytes B"
        }
    }

    fun formatSpeed(speed: Float): String {
        val rounded = (speed * 100).roundToInt() / 100f
        return if (rounded == rounded.toInt().toFloat()) {
            "${rounded.toInt()}.0x"
        } else {
            "${rounded}x"
        }
    }

    fun formatSignedDelay(delayMs: Long): String {
        val sec = delayMs / 1000.0
        return if (delayMs >= 0) String.format("+%.1fs", sec) else String.format("%.1fs", sec)
    }

    val supportedLanguages: List<Pair<String, String>> = listOf(
        "" to "No language preference",
        "en" to "English",
        "hi" to "Hindi",
        "ja" to "Japanese",
        "ko" to "Korean",
        "es" to "Spanish",
        "fr" to "French",
        "de" to "German",
        "ar" to "Arabic",
        "id" to "Indonesian",
        "pt" to "Portuguese",
        "ru" to "Russian",
        "zh" to "Chinese",
        "tr" to "Turkish"
    )

    fun languageDisplayName(code: String): String =
        supportedLanguages.firstOrNull { it.first.equals(code, ignoreCase = true) }?.second
            ?: if (code.isBlank()) "No language preference" else code.uppercase()
}

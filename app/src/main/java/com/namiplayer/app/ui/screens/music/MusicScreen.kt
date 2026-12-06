package com.namiplayer.app.ui.screens.music

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.AddCircleOutline
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.FileOpen
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RemoveCircleOutline
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Precision
import com.namiplayer.app.data.model.AudioItem
import com.namiplayer.app.data.model.MediaFormatters
import com.namiplayer.app.data.model.MusicFilterChip
import com.namiplayer.app.data.model.RepeatModeOption
import com.namiplayer.app.data.model.SmartMusicPlaylistKind
import com.namiplayer.app.data.repository.LrcParser
import com.namiplayer.app.ui.components.EqualizerSheet
import com.namiplayer.app.ui.components.NamiAdaptiveSheet
import com.namiplayer.app.ui.components.NamiEmptyState
import com.namiplayer.app.ui.components.NamiUnderlineTabs
import com.namiplayer.app.ui.screens.player.SleepTimerSheet
import com.namiplayer.app.ui.theme.NamiAmber
import com.namiplayer.app.ui.theme.NamiCoral
import com.namiplayer.app.ui.theme.NamiGreen
import com.namiplayer.app.ui.theme.OledBorder
import com.namiplayer.app.ui.theme.OledCard
import com.namiplayer.app.ui.theme.OledSurface
import com.namiplayer.app.ui.theme.PureBlack
import com.namiplayer.app.ui.theme.TextPrimary
import com.namiplayer.app.ui.theme.TextSecondary
import com.namiplayer.app.viewmodel.MusicLibraryState
import com.namiplayer.app.viewmodel.MusicViewModel
import com.namiplayer.app.viewmodel.NowPlayingState
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

private enum class NowPlayingStage {
    COVER,
    LYRICS
}

/**
 * Nami Music Library (v5.3.0 Zero-Lag 120fps High-Scale Architecture):
 * - Observes isolated @Immutable [MusicLibraryState] ONLY (zero recomposition from playback/progress/waveform/lyrics)
 * - Album-ID deduplicated RAM + persistent JPEG disk cache via MediaStoreThumbnailFetcher + allowHardware(true)
 * - Fixed 54dp lightweight track rows with hoisted action menu (eliminates 500+ per-row menu states & IconButtons)
 * - Sleek auto-fading right-edge Fast-Scroll Drag Bar showing ONLY the current song's letter while sliding
 */
@Composable
fun MusicScreen(
    musicViewModel: MusicViewModel,
    onOpenNowPlaying: () -> Unit
) {
    val libraryState by musicViewModel.libraryState.collectAsState()
    val activeMediaUri by remember(musicViewModel) {
        musicViewModel.nowPlayingState.map { it.currentMediaUri }.distinctUntilChanged()
    }.collectAsState(initial = null)
    val eqEnabled by remember(musicViewModel) {
        musicViewModel.nowPlayingState.map { it.equalizerConfig.enabled }.distinctUntilChanged()
    }.collectAsState(initial = false)
    val hasQueue by remember(musicViewModel) {
        musicViewModel.nowPlayingState.map { it.currentQueue.isNotEmpty() }.distinctUntilChanged()
    }.collectAsState(initial = false)

    val accent = MaterialTheme.colorScheme.primary
    var viewMode by remember { mutableIntStateOf(0) } // 0 = Tracks, 1 = Albums, 2 = Artists, 3 = Folders, 4 = Favorites
    var showHeaderMenu by remember { mutableStateOf(false) }
    var showEq by remember { mutableStateOf(false) }
    var showQueueSheet by remember { mutableStateOf(false) }
    var showStatsAndMixes by remember { mutableStateOf(false) }
    var tagEditTarget by remember { mutableStateOf<AudioItem?>(null) }
    var menuTrackTarget by remember { mutableStateOf<Pair<AudioItem, () -> Unit>?>(null) }

    LaunchedEffect(Unit) {
        if (libraryState.selectedFilter != MusicFilterChip.ALL) {
            musicViewModel.selectFilter(MusicFilterChip.ALL)
        }
    }

    val m3uImportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri -> if (uri != null) musicViewModel.importM3uPlaylist(uri) }

    val m3uExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("audio/x-mpegurl")
    ) { uri -> if (uri != null) musicViewModel.exportCurrentQueueAsM3u(uri) }

    val tracks = libraryState.filteredTracks
    val activeTrackList = if (viewMode == 4) libraryState.favoriteTracks else tracks

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(PureBlack)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Minimal Header with Inline Search integrated right between title & action icons
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 6.dp, top = 8.dp, bottom = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Text(
                        text = when (viewMode) {
                            1 -> "Albums"
                            2 -> "Artists"
                            3 -> "Folders"
                            4 -> "Favorites"
                            else -> "Music"
                        },
                        color = Color.White,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.3).sp,
                        maxLines = 1
                    )
                    val countLabel = when (viewMode) {
                        1 -> "${libraryState.albumGroups.size}"
                        2 -> "${libraryState.artistGroups.size}"
                        3 -> "${libraryState.folderGroups.size}"
                        4 -> "${libraryState.favoriteTracks.size}"
                        else -> "${tracks.size}"
                    }
                    Text(
                        text = countLabel,
                        color = TextSecondary,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(bottom = 2.dp)
                    )
                }

                com.namiplayer.app.ui.components.NamiInlineSearchField(
                    query = libraryState.searchQuery,
                    onQueryChange = { musicViewModel.updateSearch(it) },
                    placeholder = "Search...",
                    darkSurface = true,
                    modifier = Modifier.weight(1f)
                )

                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (hasQueue) {
                        IconButton(onClick = { showQueueSheet = true }, modifier = Modifier.size(34.dp)) {
                            Icon(
                                Icons.AutoMirrored.Rounded.QueueMusic,
                                "Queue",
                                tint = Color.White.copy(alpha = 0.88f),
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }

                    IconButton(onClick = { showEq = true }, modifier = Modifier.size(34.dp)) {
                        Icon(
                            Icons.Rounded.Tune,
                            "10-Band DSP Equalizer",
                            tint = if (eqEnabled) accent else Color.White.copy(alpha = 0.88f),
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    Box {
                        IconButton(onClick = { showHeaderMenu = true }, modifier = Modifier.size(34.dp)) {
                            Icon(Icons.Rounded.MoreVert, "Music Options", tint = Color.White.copy(alpha = 0.88f), modifier = Modifier.size(19.dp))
                        }
                        if (showHeaderMenu) {
                            DropdownMenu(expanded = true, onDismissRequest = { showHeaderMenu = false }) {
                                DropdownMenuItem(
                                    text = { Text("Smart Mixes & Stats") },
                                    leadingIcon = { Icon(Icons.Rounded.BarChart, null) },
                                    onClick = { showHeaderMenu = false; showStatsAndMixes = true }
                                )
                                DropdownMenuItem(
                                    text = { Text("Import .m3u / .m3u8 Playlist") },
                                    leadingIcon = { Icon(Icons.Rounded.FileOpen, null) },
                                    onClick = { showHeaderMenu = false; m3uImportLauncher.launch(arrayOf("*/*")) }
                                )
                                DropdownMenuItem(
                                    text = { Text("Export Queue as .m3u8") },
                                    leadingIcon = { Icon(Icons.Rounded.FileDownload, null) },
                                    onClick = { showHeaderMenu = false; m3uExportLauncher.launch("nami_playlist.m3u8") }
                                )
                                DropdownMenuItem(
                                    text = { Text("Rescan Audio Library") },
                                    leadingIcon = { Icon(Icons.Rounded.Refresh, null) },
                                    onClick = { showHeaderMenu = false; musicViewModel.refreshMusic() }
                                )
                            }
                        }
                    }
                }
            }

            // Ultra-clean slim underline navigation
            NamiUnderlineTabs(
                options = listOf("Tracks", "Albums", "Artists", "Folders", "Favorites"),
                selectedIndex = viewMode,
                onSelected = { viewMode = it },
                accent = accent
            )

            // Minimal inline utility strip
            if ((viewMode == 0 || viewMode == 4) && activeTrackList.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 8.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable {
                                musicViewModel.playAudioQueue(activeTrackList, 0)
                                onOpenNowPlaying()
                            }
                            .padding(horizontal = 6.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(Icons.Rounded.PlayArrow, "Play all", tint = accent, modifier = Modifier.size(16.dp))
                        Text("Play all", color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.Medium)
                    }

                    Spacer(Modifier.width(12.dp))

                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable {
                                musicViewModel.playAudioQueue(activeTrackList.shuffled(), 0)
                                onOpenNowPlaying()
                            }
                            .padding(horizontal = 6.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(Icons.Rounded.Shuffle, "Shuffle", tint = TextSecondary, modifier = Modifier.size(15.dp))
                        Text("Shuffle", color = TextSecondary, fontSize = 12.5.sp, fontWeight = FontWeight.Medium)
                    }

                    Spacer(Modifier.weight(1f))

                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable { musicViewModel.toggleSortOrder() }
                            .padding(horizontal = 8.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            Icons.AutoMirrored.Rounded.Sort,
                            "Sort",
                            tint = if (libraryState.sortAscending) TextSecondary else accent,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = if (libraryState.sortAscending) "A–Z" else "Z–A",
                            color = if (libraryState.sortAscending) TextSecondary else accent,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
                HorizontalDivider(thickness = 0.5.dp, color = Color.White.copy(alpha = 0.06f))
            }

            if (tracks.isEmpty()) {
                NamiEmptyState(
                    icon = Icons.Rounded.MusicNote,
                    title = "Offline Hi-Res Music Library",
                    subtitle = "Supports FLAC 24-bit, ALAC, WAV, OPUS, AAC, and MP3 with real song waveforms, 10-band DSP, and local synced .lrc lyrics."
                )
            } else {
                when (viewMode) {
                    0 -> {
                        HighScaleTrackListWithFastScroll(
                            tracks = tracks,
                            activeMediaUri = activeMediaUri,
                            accent = accent,
                            onSelectTrack = { idx ->
                                musicViewModel.playAudioQueue(tracks, idx)
                                onOpenNowPlaying()
                            },
                            onToggleFavorite = { uri -> musicViewModel.toggleFavorite(uri) },
                            onOpenTrackMenu = { idx, track ->
                                menuTrackTarget = track to {
                                    musicViewModel.playAudioQueue(tracks, idx)
                                    onOpenNowPlaying()
                                }
                            }
                        )
                    }
                    1 -> {
                        val albums = libraryState.albumGroups
                        LazyColumn(contentPadding = PaddingValues(top = 2.dp, bottom = 92.dp)) {
                            items(items = albums, key = { it.name }, contentType = { "group" }) { grp ->
                                GroupMusicCard(
                                    icon = Icons.Rounded.Album,
                                    title = grp.name,
                                    subtitle = grp.subtitle,
                                    artUri = grp.artUri,
                                    albumId = grp.tracks.firstOrNull()?.albumId ?: 0L,
                                    onClick = {
                                        musicViewModel.playAudioQueue(grp.tracks, 0)
                                        onOpenNowPlaying()
                                    }
                                )
                            }
                        }
                    }
                    2 -> {
                        val artists = libraryState.artistGroups
                        LazyColumn(contentPadding = PaddingValues(top = 2.dp, bottom = 92.dp)) {
                            items(items = artists, key = { it.name }, contentType = { "group" }) { grp ->
                                GroupMusicCard(
                                    icon = Icons.Rounded.Person,
                                    title = grp.name,
                                    subtitle = grp.subtitle,
                                    artUri = grp.artUri,
                                    albumId = grp.tracks.firstOrNull()?.albumId ?: 0L,
                                    onClick = {
                                        musicViewModel.playAudioQueue(grp.tracks, 0)
                                        onOpenNowPlaying()
                                    }
                                )
                            }
                        }
                    }
                    3 -> {
                        val folders = libraryState.folderGroups
                        LazyColumn(contentPadding = PaddingValues(top = 2.dp, bottom = 92.dp)) {
                            items(items = folders, key = { it.subtitle }, contentType = { "group" }) { grp ->
                                GroupMusicCard(
                                    icon = Icons.Rounded.Folder,
                                    title = grp.name,
                                    subtitle = grp.subtitle,
                                    artUri = grp.artUri,
                                    albumId = grp.tracks.firstOrNull()?.albumId ?: 0L,
                                    onClick = {
                                        musicViewModel.playAudioQueue(grp.tracks, 0)
                                        onOpenNowPlaying()
                                    }
                                )
                            }
                        }
                    }
                    else -> {
                        val favorites = libraryState.favoriteTracks
                        if (favorites.isEmpty()) {
                            NamiEmptyState(
                                icon = Icons.Rounded.FavoriteBorder,
                                title = "No Favorite Tracks Yet",
                                subtitle = "Tap the heart on any song to keep it in your Favorites tab."
                            )
                        } else {
                            HighScaleTrackListWithFastScroll(
                                tracks = favorites,
                                activeMediaUri = activeMediaUri,
                                accent = accent,
                                onSelectTrack = { idx ->
                                    musicViewModel.playAudioQueue(favorites, idx)
                                    onOpenNowPlaying()
                                },
                                onToggleFavorite = { uri -> musicViewModel.toggleFavorite(uri) },
                                onOpenTrackMenu = { idx, track ->
                                    menuTrackTarget = track to {
                                        musicViewModel.playAudioQueue(favorites, idx)
                                        onOpenNowPlaying()
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    // Shared compact track action sheet (eliminates 500+ per-row DropdownMenu states!)
    menuTrackTarget?.let { (track, playAction) ->
        NamiAdaptiveSheet(
            title = track.title,
            subtitle = "${track.artist} • ${track.qualityBadge} • ${track.durationLabel}",
            onDismiss = { menuTrackTarget = null }
        ) { _ ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { menuTrackTarget = null; playAction() }
                    .padding(horizontal = 10.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(Icons.Rounded.PlayArrow, null, tint = accent, modifier = Modifier.size(20.dp))
                Text("Play Now", color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { menuTrackTarget = null; musicViewModel.toggleFavorite(track.uri) }
                    .padding(horizontal = 10.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    if (track.isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    null,
                    tint = if (track.isFavorite) NamiCoral else TextSecondary,
                    modifier = Modifier.size(20.dp)
                )
                Text(if (track.isFavorite) "Remove from Favorites" else "Add to Favorites", color = TextPrimary, fontSize = 14.sp)
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { menuTrackTarget = null; tagEditTarget = track }
                    .padding(horizontal = 10.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(Icons.Rounded.Edit, null, tint = TextSecondary, modifier = Modifier.size(20.dp))
                Text("Edit Tags & Cover Art", color = TextPrimary, fontSize = 14.sp)
            }
        }
    }

    if (showEq) {
        val nowPlaying by musicViewModel.nowPlayingState.collectAsState()
        EqualizerSheet(
            config = nowPlaying.equalizerConfig,
            showCrossfade = true,
            onUpdate = { musicViewModel.updateEqualizerConfig(it) },
            onDismiss = { showEq = false }
        )
    }

    if (showQueueSheet) {
        val nowPlaying by musicViewModel.nowPlayingState.collectAsState()
        MusicQueueSheet(
            queue = nowPlaying.currentQueue,
            currentIndex = nowPlaying.currentQueueIndex,
            onSelect = { idx -> musicViewModel.jumpToQueueIndex(idx); showQueueSheet = false },
            onDismiss = { showQueueSheet = false }
        )
    }

    if (showStatsAndMixes) {
        SmartMixesAndStatsSheet(
            state = libraryState,
            onPlaySmartList = { kind ->
                val list = libraryState.getSmartPlaylistTracks(kind)
                if (list.isNotEmpty()) {
                    musicViewModel.playAudioQueue(list, 0)
                    showStatsAndMixes = false
                    onOpenNowPlaying()
                }
            },
            onResetStats = { musicViewModel.clearListeningStats() },
            onDismiss = { showStatsAndMixes = false }
        )
    }

    tagEditTarget?.let { target ->
        AudioTagEditorDialog(
            track = target,
            onSave = { title, artist, album, year, coverUri ->
                AlbumArtCache.invalidateKey(AlbumArtCache.cacheKeyFor(target.albumId, target.albumArtUri, target.uri))
                musicViewModel.saveEditedAudioTags(target, title, artist, album, year, coverUri)
                tagEditTarget = null
            },
            onDismiss = { tagEditTarget = null }
        )
    }
}

/**
 * TRUE Zero-Lag 120fps Track List:
 * - LazyColumn is 100% isolated from scroll-state reads (ZERO recompositions while scrolling!)
 * - Sibling [MusicFastScrollOverlay] reads scroll position & thumb alpha ONLY in layout/draw phases.
 * - Track rows use synchronous [AlbumArtCache] with 40ms fling debounce (zero Coil per-row allocations!).
 */
@Composable
private fun HighScaleTrackListWithFastScroll(
    tracks: List<AudioItem>,
    activeMediaUri: Uri?,
    accent: Color,
    onSelectTrack: (Int) -> Unit,
    onToggleFavorite: (Uri) -> Unit,
    onOpenTrackMenu: (Int, AudioItem) -> Unit
) {
    val listState = rememberLazyListState()

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(top = 2.dp, bottom = 96.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            itemsIndexed(
                items = tracks,
                key = { _, t -> t.id },
                contentType = { _, _ -> "track" }
            ) { idx, track ->
                AudiophileTrackRowCard(
                    index = idx,
                    track = track,
                    isActive = activeMediaUri == track.uri,
                    accent = accent,
                    onSelectIndex = onSelectTrack,
                    onToggleFavorite = onToggleFavorite,
                    onOpenTrackMenu = onOpenTrackMenu
                )
            }
        }

        if (tracks.size > 25) {
            MusicFastScrollOverlay(
                listState = listState,
                tracks = tracks,
                accent = accent,
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .fillMaxHeight()
                    .width(28.dp)
                    .padding(top = 8.dp, bottom = 100.dp)
            )
        }
    }
}

/**
 * Isolated sibling fast-scroll thumb + floating single-letter preview pill.
 * NEVER triggers recomposition of the track LazyColumn during scroll or fade animations!
 */
@Composable
private fun MusicFastScrollOverlay(
    listState: androidx.compose.foundation.lazy.LazyListState,
    tracks: List<AudioItem>,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current

    var isDraggingThumb by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(0f) }
    var activeLetter by remember { mutableStateOf<String?>(null) }
    var scrollbarVisible by remember { mutableStateOf(false) }

    LaunchedEffect(listState) {
        androidx.compose.runtime.snapshotFlow { listState.isScrollInProgress }
            .collect { scrolling ->
                if (scrolling) {
                    scrollbarVisible = true
                } else {
                    kotlinx.coroutines.delay(1000L)
                    if (!isDraggingThumb && !listState.isScrollInProgress) {
                        scrollbarVisible = false
                    }
                }
            }
    }

    val thumbAlphaState = androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (scrollbarVisible || isDraggingThumb) 1f else 0f,
        animationSpec = tween(durationMillis = if (scrollbarVisible || isDraggingThumb) 110 else 280),
        label = "fast_scroll_alpha"
    )

    val scrollFractionState = remember(listState, tracks.size) {
        androidx.compose.runtime.derivedStateOf {
            val total = tracks.size
            if (total <= 1) 0f
            else {
                val visibleCount = listState.layoutInfo.visibleItemsInfo.size.coerceAtLeast(1)
                val maxIdx = (total - visibleCount).coerceAtLeast(1)
                (listState.firstVisibleItemIndex.toFloat() / maxIdx.toFloat()).coerceIn(0f, 1f)
            }
        }
    }

    BoxWithConstraints(
        modifier = modifier.pointerInput(tracks) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                if (tracks.isEmpty()) return@awaitEachGesture
                isDraggingThumb = true
                scrollbarVisible = true
                var lastLetter: String? = null
                var lastScrolledIdx = -1

                fun scrubAtY(y: Float) {
                    val h = size.height.coerceAtLeast(1).toFloat()
                    val frac = (y / h).coerceIn(0f, 1f)
                    dragFraction = frac
                    val idx = (frac * tracks.lastIndex).roundToInt().coerceIn(0, tracks.lastIndex)
                    val firstChar = tracks[idx].title.firstOrNull()?.uppercaseChar()
                    val letter = if (firstChar != null && firstChar in 'A'..'Z') firstChar.toString() else "#"
                    if (letter != lastLetter) {
                        lastLetter = letter
                        activeLetter = letter
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                    if (idx != lastScrolledIdx) {
                        lastScrolledIdx = idx
                        scope.launch { listState.scrollToItem(idx) }
                    }
                }

                scrubAtY(down.position.y)
                while (true) {
                    val ev = awaitPointerEvent()
                    val ptr = ev.changes.firstOrNull() ?: break
                    if (!ptr.pressed) break
                    scrubAtY(ptr.position.y)
                    ptr.consume()
                }
                isDraggingThumb = false
                activeLetter = null
            }
        }
    ) {
        val trackHeightPx = constraints.maxHeight.toFloat().coerceAtLeast(1f)
        val thumbHeightDp = 42.dp
        val thumbHeightPx = with(density) { thumbHeightDp.toPx() }
        val usableRangePx = (trackHeightPx - thumbHeightPx).coerceAtLeast(0f)

        // Offset & alpha read strictly in Layout/Draw phase (0 recompositions per scroll frame!)
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .offset {
                    val frac = if (isDraggingThumb) dragFraction else scrollFractionState.value
                    IntOffset(0, (usableRangePx * frac).roundToInt())
                }
                .padding(end = 3.dp)
                .width(if (isDraggingThumb) 6.dp else 4.dp)
                .height(thumbHeightDp)
                .graphicsLayer { alpha = thumbAlphaState.value }
                .clip(CircleShape)
                .background(if (isDraggingThumb) accent else Color.White.copy(alpha = 0.42f))
        )

        // Floating current-song letter badge shown ONLY while sliding
        if (isDraggingThumb && activeLetter != null) {
            val bubbleSizePx = with(density) { 44.dp.toPx() }
            val bubbleOffsetX = with(density) { (-22).dp.roundToPx() }
            val maxBubbleY = (trackHeightPx - bubbleSizePx).roundToInt().coerceAtLeast(0)

            Surface(
                shape = RoundedCornerShape(13.dp),
                color = Color(0xEE18191F),
                border = BorderStroke(0.8.dp, accent.copy(alpha = 0.75f)),
                shadowElevation = 6.dp,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset {
                        val thumbY = usableRangePx * dragFraction
                        val by = (thumbY - (bubbleSizePx - thumbHeightPx) / 2f).roundToInt().coerceIn(0, maxBubbleY)
                        IntOffset(bubbleOffsetX, by)
                    }
                    .size(44.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = activeLetter.orEmpty(),
                        color = Color.White,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

/**
 * Zero-Allocation Synchronous-First Album Art Thumbnail:
 * - Hits RAM LruCache synchronously on Frame 0 (zero coroutines, zero Coil overhead!)
 * - Debounces misses by 40ms so rapid 120fps flings skip decoding off-screen rows completely!
 */
@Composable
private fun FastAlbumThumbnail(
    cacheKey: String?,
    artUri: Uri?,
    fallbackIcon: ImageVector,
    fallbackTint: Color,
    sizeDp: androidx.compose.ui.unit.Dp,
    cornerDp: androidx.compose.ui.unit.Dp
) {
    val context = LocalContext.current
    val initialBmp = remember(cacheKey) { AlbumArtCache.getMemoryCached(cacheKey) }
    var bitmap by remember(cacheKey) { mutableStateOf(initialBmp) }

    if (bitmap == null && cacheKey != null && artUri != null && !AlbumArtCache.isKnownMissing(cacheKey)) {
        LaunchedEffect(cacheKey, artUri) {
            kotlinx.coroutines.delay(40L)
            bitmap = AlbumArtCache.load(context, cacheKey, artUri)
        }
    }

    Box(
        modifier = Modifier
            .size(sizeDp)
            .clip(RoundedCornerShape(cornerDp))
            .background(Color(0xFF161619)),
        contentAlignment = Alignment.Center
    ) {
        val loaded = bitmap
        if (loaded != null) {
            androidx.compose.foundation.Image(
                bitmap = loaded,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Icon(fallbackIcon, null, tint = fallbackTint, modifier = Modifier.size(sizeDp * 0.45f))
        }
    }
}

@Composable
private fun AudiophileTrackRowCard(
    index: Int,
    track: AudioItem,
    isActive: Boolean,
    accent: Color,
    onSelectIndex: (Int) -> Unit,
    onToggleFavorite: (Uri) -> Unit,
    onOpenTrackMenu: (Int, AudioItem) -> Unit
) {
    val artKey = remember(track.albumId, track.albumArtUri, track.uri) {
        AlbumArtCache.cacheKeyFor(track.albumId, track.albumArtUri, track.uri)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(54.dp)
            .background(if (isActive) accent.copy(alpha = 0.08f) else Color.Transparent)
            .drawBehind {
                val startX = 68.dp.toPx()
                val endX = size.width - 16.dp.toPx()
                val y = size.height - 0.5f
                drawLine(
                    color = Color.White.copy(alpha = 0.05f),
                    start = Offset(startX, y),
                    end = Offset(endX, y),
                    strokeWidth = 0.8f
                )
            }
            .clickable { onSelectIndex(index) }
            .padding(start = 16.dp, end = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        FastAlbumThumbnail(
            cacheKey = artKey,
            artUri = track.albumArtUri,
            fallbackIcon = Icons.Rounded.MusicNote,
            fallbackTint = if (isActive) accent else TextSecondary,
            sizeDp = 40.dp,
            cornerDp = 6.dp
        )

        Spacer(Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = track.title,
                color = if (isActive) accent else TextPrimary,
                fontSize = 13.5.sp,
                fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(1.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Text(
                    text = track.artist,
                    color = TextSecondary,
                    fontSize = 11.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                Text(
                    text = "· ${track.qualityBadge}",
                    color = if (track.isHiResSampleRate || track.is24Bit) NamiAmber.copy(alpha = 0.85f) else Color(0xFF6B6B74),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1
                )
            }
        }

        Text(
            text = track.durationLabel,
            color = Color(0xFF6E6E78),
            fontSize = 11.sp,
            modifier = Modifier.padding(horizontal = 6.dp)
        )

        Box(
            modifier = Modifier
                .size(30.dp)
                .clip(CircleShape)
                .clickable { onToggleFavorite(track.uri) },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (track.isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                contentDescription = "Favorite",
                tint = if (track.isFavorite) NamiCoral else Color(0xFF5A5A64),
                modifier = Modifier.size(15.dp)
            )
        }

        Box(
            modifier = Modifier
                .size(30.dp)
                .clip(CircleShape)
                .clickable { onOpenTrackMenu(index, track) },
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Rounded.MoreVert, "More", tint = Color(0xFF5A5A64), modifier = Modifier.size(16.dp))
        }
    }
}

@Composable
private fun GroupMusicCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    artUri: Uri?,
    albumId: Long = 0L,
    onClick: () -> Unit
) {
    val artKey = remember(albumId, artUri) {
        if (artUri == null) null
        else if (albumId > 0L) "alb_$albumId"
        else "uri_${artUri.toString().hashCode().toUInt()}"
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(58.dp)
            .drawBehind {
                val startX = 72.dp.toPx()
                val endX = size.width - 16.dp.toPx()
                val y = size.height - 0.5f
                drawLine(
                    color = Color.White.copy(alpha = 0.05f),
                    start = Offset(startX, y),
                    end = Offset(endX, y),
                    strokeWidth = 0.8f
                )
            }
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        FastAlbumThumbnail(
            cacheKey = artKey,
            artUri = artUri,
            fallbackIcon = icon,
            fallbackTint = TextSecondary,
            sizeDp = 42.dp,
            cornerDp = 7.dp
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = TextPrimary, fontWeight = FontWeight.Medium, fontSize = 13.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(1.dp))
            Text(subtitle, color = TextSecondary, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Icon(Icons.Rounded.PlayArrow, "Play", tint = TextSecondary, modifier = Modifier.size(18.dp))
    }
}

/**
 * Full-Screen Minimal Pure Black OLED Now Playing Overlay (v5.2.0):
 * - Rendered in-window (NO Dialog) so statusBarsPadding() + navigationBarsPadding() receive exact system insets!
 * - Silky 120fps Swipe-Down-to-Mini-Bar gesture with live finger tracking + spring snap-back
 * - Clean 2-tab Stage: Cover | Lyrics (Visualizer completely removed!)
 * - Real Decoded Song PCM RMS+Peak Interactive Waveform Seekbar
 * - Elevated 4-action bottom bar (EQ | Sleep | Lyrics | Queue) sitting cleanly above gesture navigation pill
 */
@Composable
fun NowPlayingMusicSheet(
    state: NowPlayingState,
    musicViewModel: MusicViewModel,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()

    var stage by remember { mutableStateOf(NowPlayingStage.COVER) }
    var showEq by remember { mutableStateOf(false) }
    var showSleep by remember { mutableStateOf(false) }
    var showQueue by remember { mutableStateOf(false) }
    var showEditLrc by remember { mutableStateOf(false) }
    var showMoreMenu by remember { mutableStateOf(false) }
    var showTagEditor by remember { mutableStateOf(false) }

    // 120fps Swipe-Down-to-Mini-Bar physics
    val dragOffsetY = remember { Animatable(0f) }
    val dismissThresholdPx = with(density) { 120.dp.toPx() }
    val swipeDownModifier = Modifier.pointerInput(onDismiss) {
        val velocityTracker = VelocityTracker()
        detectVerticalDragGestures(
            onDragStart = { velocityTracker.resetTracking() },
            onVerticalDrag = { change, dragAmount ->
                val next = (dragOffsetY.value + dragAmount).coerceAtLeast(0f)
                if (next > 0f || dragAmount > 0f) {
                    change.consume()
                    velocityTracker.addPosition(change.uptimeMillis, change.position)
                    scope.launch { dragOffsetY.snapTo(next) }
                }
            },
            onDragEnd = {
                val velY = velocityTracker.calculateVelocity().y
                if (dragOffsetY.value > dismissThresholdPx || velY > 950f) {
                    scope.launch {
                        dragOffsetY.animateTo(
                            targetValue = with(density) { 640.dp.toPx() },
                            animationSpec = tween(durationMillis = 160)
                        )
                        onDismiss()
                    }
                } else {
                    scope.launch {
                        dragOffsetY.animateTo(
                            targetValue = 0f,
                            animationSpec = spring(
                                stiffness = Spring.StiffnessMedium,
                                dampingRatio = Spring.DampingRatioNoBouncy
                            )
                        )
                    }
                }
            },
            onDragCancel = {
                scope.launch {
                    dragOffsetY.animateTo(0f, spring(stiffness = Spring.StiffnessMedium))
                }
            }
        )
    }

    var dynamicPalette by remember { mutableStateOf(DynamicOledPalette()) }
    LaunchedEffect(state.currentArtworkUri, state.dynamicGlowEnabled) {
        dynamicPalette = if (state.dynamicGlowEnabled) {
            AlbumPaletteExtractor.extract(context, state.currentArtworkUri)
        } else {
            DynamicOledPalette()
        }
    }

    val animatedGlow by animateColorAsState(
        targetValue = if (state.dynamicGlowEnabled && dynamicPalette.isExtracted) dynamicPalette.glowColor else MaterialTheme.colorScheme.primary,
        animationSpec = tween(durationMillis = 550),
        label = "oled_ambient_glow"
    )

    val stageArtRequest = remember(state.currentArtworkUri) {
        state.currentArtworkUri?.let { uri ->
            ImageRequest.Builder(context)
                .data(uri)
                .size(512, 512)
                .crossfade(false)
                .build()
        }
    }

    val lrcFilePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri -> if (uri != null) musicViewModel.importLocalLrcUri(uri) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer {
                translationY = dragOffsetY.value
                val shrink = (dragOffsetY.value / (dismissThresholdPx * 5.5f)).coerceIn(0f, 0.06f)
                scaleX = 1f - shrink
                scaleY = 1f - shrink
            }
            .background(PureBlack)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        if (state.dynamicGlowEnabled && dynamicPalette.isExtracted) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                animatedGlow.copy(alpha = 0.16f),
                                animatedGlow.copy(alpha = 0.04f),
                                Color.Transparent
                            ),
                            center = Offset(540f, 520f),
                            radius = 780f
                        )
                    )
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Swipe-down drag zone: Drag indicator + Header + Stage Tabs
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(swipeDownModifier),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .padding(top = 8.dp, bottom = 4.dp)
                        .width(36.dp)
                        .height(3.5.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF3A3A44))
                )

                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onDismiss, modifier = Modifier.size(38.dp)) {
                        Icon(Icons.Rounded.KeyboardArrowDown, "Minimize", tint = Color.White, modifier = Modifier.size(26.dp))
                    }
                    Column(
                        modifier = Modifier.weight(1f).padding(horizontal = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        val total = state.currentQueue.size.coerceAtLeast(1)
                        Text("${(state.currentQueueIndex + 1).coerceAtMost(total)} / $total", color = TextSecondary, fontSize = 10.5.sp, fontWeight = FontWeight.Medium)
                        Text(
                            text = state.currentAlbum.uppercase().ifBlank { "NAMI MUSIC" },
                            color = Color.White.copy(alpha = 0.92f),
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 0.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Box {
                        IconButton(onClick = { showMoreMenu = true }, modifier = Modifier.size(38.dp)) {
                            Icon(Icons.Rounded.MoreHoriz, "More", tint = Color.White.copy(alpha = 0.88f), modifier = Modifier.size(21.dp))
                        }
                        if (showMoreMenu) {
                            DropdownMenu(expanded = true, onDismissRequest = { showMoreMenu = false }) {
                                DropdownMenuItem(
                                    text = { Text("10-Band DSP & ReplayGain") },
                                    leadingIcon = { Icon(Icons.Rounded.Equalizer, null) },
                                    onClick = { showMoreMenu = false; showEq = true }
                                )
                                DropdownMenuItem(
                                    text = { Text("Edit Tags & Cover Art") },
                                    leadingIcon = { Icon(Icons.Rounded.Edit, null) },
                                    onClick = { showMoreMenu = false; showTagEditor = true }
                                )
                                DropdownMenuItem(
                                    text = { Text(state.sleepRemainingSec?.let { "Sleep Timer (${MediaFormatters.formatDuration(it * 1000L)})" } ?: "Sleep Timer") },
                                    leadingIcon = { Icon(Icons.Rounded.Bedtime, null) },
                                    onClick = { showMoreMenu = false; showSleep = true }
                                )
                                DropdownMenuItem(
                                    text = { Text("Import Local .lrc Lyrics") },
                                    leadingIcon = { Icon(Icons.Rounded.FileOpen, null) },
                                    onClick = { showMoreMenu = false; lrcFilePicker.launch(arrayOf("*/*")) }
                                )
                            }
                        }
                    }
                }

                // Clean 2-tab Stage: Cover | Lyrics (Visualizer completely removed)
                NamiUnderlineTabs(
                    options = listOf("Cover", "Lyrics"),
                    selectedIndex = stage.ordinal,
                    onSelected = { idx -> stage = NowPlayingStage.entries[idx] },
                    accent = animatedGlow
                )
            }

            Spacer(Modifier.height(10.dp))

            // Central Stage (Cover accepts swipe-down; Lyrics scrolls freely!)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .let { mod -> if (stage == NowPlayingStage.COVER) mod.then(swipeDownModifier) else mod },
                contentAlignment = Alignment.Center
            ) {
                AnimatedContent(
                    targetState = stage,
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    label = "now_playing_stage"
                ) { currentStage ->
                    when (currentStage) {
                        NowPlayingStage.COVER -> {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(0.84f)
                                    .sizeIn(maxWidth = 280.dp, maxHeight = 280.dp)
                                    .aspectRatio(1f)
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(Color(0xFF101013))
                                    .border(
                                        width = 0.6.dp,
                                        color = if (dynamicPalette.isExtracted) animatedGlow.copy(alpha = 0.30f) else Color.White.copy(alpha = 0.08f),
                                        shape = RoundedCornerShape(18.dp)
                                    )
                                    .clickable { stage = NowPlayingStage.LYRICS },
                                contentAlignment = Alignment.Center
                            ) {
                                if (stageArtRequest != null) {
                                    AsyncImage(
                                        model = stageArtRequest,
                                        contentDescription = state.currentTitle,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                } else {
                                    Icon(Icons.Rounded.MusicNote, null, tint = Color(0xFF484852), modifier = Modifier.size(80.dp))
                                }
                            }
                        }
                        NowPlayingStage.LYRICS -> {
                            KaraokeSyncedLyricsView(
                                musicViewModel = musicViewModel,
                                state = state,
                                glowAccent = animatedGlow,
                                onAdjustSync = { musicViewModel.adjustLyricsSync(it) },
                                onToggleSmooth = { musicViewModel.toggleSmoothLyricsMode() },
                                onEditLrc = { showEditLrc = true },
                                onImportLrc = { lrcFilePicker.launch(arrayOf("*/*")) },
                                onSeekTo = { musicViewModel.seekTo(it) }
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            // Title + Artist + Favorite Heart
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(swipeDownModifier),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = state.currentTitle.ifBlank { "Nothing Playing" },
                        color = Color.White,
                        fontSize = 18.5.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = state.currentArtist,
                        color = TextSecondary,
                        fontSize = 13.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(onClick = { state.currentMediaUri?.let { musicViewModel.toggleFavorite(it) } }) {
                    Icon(
                        imageVector = if (state.isCurrentFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        contentDescription = "Favorite",
                        tint = if (state.isCurrentFavorite) NamiCoral else TextSecondary,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            // Real Decoded Song PCM Interactive Waveform Seekbar + Timestamps
            NowPlayingWaveformSection(
                musicViewModel = musicViewModel,
                bars = state.waveformBars,
                accent = animatedGlow,
                onSeekTo = { musicViewModel.seekTo(it) }
            )

            Spacer(Modifier.height(10.dp))

            // Symmetry-Aligned 5-Button Minimal Transport Controls
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(swipeDownModifier),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                IconButton(onClick = { musicViewModel.toggleShuffle() }, modifier = Modifier.size(40.dp)) {
                    Icon(
                        Icons.Rounded.Shuffle,
                        "Shuffle",
                        tint = if (state.shuffleEnabled) animatedGlow else Color(0xFF72727C),
                        modifier = Modifier.size(19.dp)
                    )
                }
                IconButton(onClick = { musicViewModel.previousTrack() }, modifier = Modifier.size(44.dp)) {
                    Icon(Icons.Rounded.SkipPrevious, "Previous", tint = Color.White, modifier = Modifier.size(28.dp))
                }
                Box(
                    modifier = Modifier
                        .size(58.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF17171B))
                        .border(1.dp, animatedGlow.copy(alpha = 0.72f), CircleShape)
                        .clickable { musicViewModel.togglePlayPause() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = "Play/Pause",
                        tint = Color.White,
                        modifier = Modifier.size(28.dp)
                    )
                }
                IconButton(onClick = { musicViewModel.nextTrack() }, modifier = Modifier.size(44.dp)) {
                    Icon(Icons.Rounded.SkipNext, "Next", tint = Color.White, modifier = Modifier.size(28.dp))
                }
                IconButton(onClick = { musicViewModel.cycleRepeatMode() }, modifier = Modifier.size(40.dp)) {
                    Icon(
                        imageVector = if (state.repeatMode == RepeatModeOption.ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                        contentDescription = "Repeat: ${state.repeatMode.label}",
                        tint = if (state.repeatMode != RepeatModeOption.OFF) animatedGlow else Color(0xFF72727C),
                        modifier = Modifier.size(19.dp)
                    )
                }
            }

            Spacer(Modifier.height(14.dp))

            // Clean Minimal 4-Action Bottom Utility Bar lifted comfortably above Android gesture pill!
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 22.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                NowPlayingBottomAction(
                    icon = Icons.Rounded.Tune,
                    label = "EQ",
                    active = state.equalizerConfig.enabled,
                    accent = animatedGlow,
                    onClick = { showEq = true }
                )
                NowPlayingBottomAction(
                    icon = Icons.Rounded.Bedtime,
                    label = state.sleepRemainingSec?.let { "${(it + 59) / 60}m" } ?: "Sleep",
                    active = state.sleepRemainingSec != null,
                    accent = NamiAmber,
                    onClick = { showSleep = true }
                )
                NowPlayingBottomAction(
                    icon = Icons.Rounded.ChatBubbleOutline,
                    label = "Lyrics",
                    active = stage == NowPlayingStage.LYRICS,
                    accent = animatedGlow,
                    onClick = { stage = if (stage == NowPlayingStage.LYRICS) NowPlayingStage.COVER else NowPlayingStage.LYRICS }
                )
                NowPlayingBottomAction(
                    icon = Icons.AutoMirrored.Rounded.PlaylistPlay,
                    label = "Queue",
                    active = false,
                    accent = animatedGlow,
                    onClick = { showQueue = true }
                )
            }
        }
    }

    if (showEq) {
        EqualizerSheet(
            config = state.equalizerConfig,
            showCrossfade = true,
            onUpdate = { musicViewModel.updateEqualizerConfig(it) },
            onDismiss = { showEq = false }
        )
    }

    if (showSleep) {
        SleepTimerSheet(
            remainingSec = state.sleepRemainingSec,
            endOfMedia = false,
            fadeOutEnabled = state.sleepTimerFadeOut,
            onToggleFadeOut = { musicViewModel.setSleepTimerFadeOut(it) },
            onSelectMinutes = { musicViewModel.setSleepTimerMinutes(it) },
            onSelectEndOfVideo = { musicViewModel.setSleepTimerMinutes(5) },
            onDismiss = { showSleep = false }
        )
    }

    if (showQueue) {
        MusicQueueSheet(
            queue = state.currentQueue,
            currentIndex = state.currentQueueIndex,
            onSelect = { idx -> musicViewModel.jumpToQueueIndex(idx); showQueue = false },
            onDismiss = { showQueue = false }
        )
    }

    if (showEditLrc) {
        EditLrcDialog(
            initialLrc = state.rawLrcText.ifBlank { "[00:00.00]Paste or edit [mm:ss.xx] synced lyrics here..." },
            onSave = { edited -> musicViewModel.saveCustomLyrics(edited); showEditLrc = false },
            onImportFile = { showEditLrc = false; lrcFilePicker.launch(arrayOf("*/*")) },
            onDismiss = { showEditLrc = false }
        )
    }

    if (showTagEditor) {
        val currentTrack = state.currentTrack
        if (currentTrack != null) {
            AudioTagEditorDialog(
                track = currentTrack,
                onSave = { title, artist, album, year, coverUri ->
                    musicViewModel.saveEditedAudioTags(currentTrack, title, artist, album, year, coverUri)
                    showTagEditor = false
                },
                onDismiss = { showTagEditor = false }
            )
        }
    }
}

@Composable
private fun NowPlayingBottomAction(
    icon: ImageVector,
    label: String,
    active: Boolean,
    accent: Color,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 5.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (active) accent else Color(0xFF8E8E98),
            modifier = Modifier.size(19.dp)
        )
        Text(
            text = label,
            color = if (active) accent else Color(0xFF72727C),
            fontSize = 10.sp,
            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal
        )
    }
}

/**
 * Leaf-Isolated Smooth 120fps Interactive Song Waveform Seekbar + Floating Scrub Tooltip.
 * Renders real decoded PCM RMS+Peak amplitude bars and commits seekTo on pointer release.
 */
@Composable
private fun NowPlayingWaveformSection(
    musicViewModel: MusicViewModel,
    bars: List<Float>,
    accent: Color,
    onSeekTo: (Long) -> Unit
) {
    val prog by musicViewModel.progress.collectAsState()
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val safeDuration = prog.durationMs.coerceAtLeast(1L)

    var isDragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(0f) }
    var lastHapticBucket by remember { mutableIntStateOf(-1) }

    val displayFraction = if (isDragging) dragFraction else (prog.positionMs.toFloat() / safeDuration.toFloat()).coerceIn(0f, 1f)
    val displayPosMs = if (isDragging) (dragFraction * safeDuration).toLong() else prog.positionMs
    val safeBars = remember(bars) { if (bars.isEmpty()) List(80) { 0.28f } else bars }

    Column(modifier = Modifier.fillMaxWidth()) {
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val widthPx = with(density) { maxWidth.toPx().coerceAtLeast(1f) }
            val tooltipOffsetX = ((displayFraction * widthPx) - with(density) { 26.dp.toPx() })
                .coerceIn(0f, (widthPx - with(density) { 52.dp.toPx() }).coerceAtLeast(0f))
                .roundToInt()

            if (isDragging) {
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = Color(0xFF1A1A1F),
                    border = BorderStroke(0.7.dp, accent),
                    modifier = Modifier
                        .offset { IntOffset(tooltipOffsetX, -with(density) { 26.dp.roundToPx() }) }
                ) {
                    Text(
                        text = MediaFormatters.formatDuration(displayPosMs),
                        color = Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                    )
                }
            }

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
                    .pointerInput(safeDuration) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            val w = size.width.coerceAtLeast(1).toFloat()
                            isDragging = true
                            dragFraction = (down.position.x / w).coerceIn(0f, 1f)
                            lastHapticBucket = (dragFraction * 20f).toInt()
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)

                            while (true) {
                                val event = awaitPointerEvent()
                                val ptr = event.changes.firstOrNull() ?: break
                                if (!ptr.pressed) break
                                dragFraction = (ptr.position.x / w).coerceIn(0f, 1f)
                                val bucket = (dragFraction * 20f).toInt()
                                if (bucket != lastHapticBucket) {
                                    lastHapticBucket = bucket
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                                ptr.consume()
                            }
                            val commitMs = (dragFraction * safeDuration).toLong().coerceIn(0L, safeDuration)
                            isDragging = false
                            onSeekTo(commitMs)
                        }
                    }
            ) {
                val count = safeBars.size
                val step = size.width / count.toFloat()
                val barW = (step * 0.52f).coerceAtLeast(2.0f)
                val exactPos = displayFraction * count
                val activeIndex = exactPos.toInt().coerceIn(0, count - 1)
                val midY = size.height / 2f

                for (i in 0 until count) {
                    val baseAmp = safeBars[i].coerceIn(0.10f, 1f)
                    val boost = if (isDragging && abs(i - activeIndex) <= 2) 1.12f else 1f
                    val barH = (size.height * 0.90f * baseAmp * boost).coerceIn(4f, size.height)
                    val top = midY - barH / 2f
                    val x = i * step + (step - barW) / 2f
                    val color = when {
                        i == activeIndex && displayFraction > 0.002f -> Color.White
                        i < activeIndex -> accent.copy(alpha = 0.88f)
                        else -> Color(0xFF28282E)
                    }
                    drawRoundRect(
                        color = color,
                        topLeft = Offset(x, top),
                        size = Size(barW, barH),
                        cornerRadius = CornerRadius(barW / 2f, barW / 2f)
                    )
                }

                val headX = (displayFraction * size.width).coerceIn(1.5f, size.width - 1.5f)
                drawLine(
                    color = Color.White,
                    start = Offset(headX, 2f),
                    end = Offset(headX, size.height - 2f),
                    strokeWidth = if (isDragging) 2.5f else 1.8f,
                    cap = StrokeCap.Round
                )
            }
        }

        Spacer(Modifier.height(4.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = MediaFormatters.formatDuration(displayPosMs),
                color = if (isDragging) accent else TextSecondary,
                fontSize = 11.sp,
                fontWeight = if (isDragging) FontWeight.SemiBold else FontWeight.Normal
            )
            Text(
                text = MediaFormatters.formatDuration(prog.durationMs),
                color = Color(0xFF6E6E78),
                fontSize = 11.sp
            )
        }
    }
}

/**
 * Leaf-Isolated 100% Offline Local Karaoke Synced Lyrics View (.lrc sidecar, import, & in-app editor).
 */
@Composable
private fun KaraokeSyncedLyricsView(
    musicViewModel: MusicViewModel,
    state: NowPlayingState,
    glowAccent: Color,
    onAdjustSync: (Long) -> Unit,
    onToggleSmooth: () -> Unit,
    onEditLrc: () -> Unit,
    onImportLrc: () -> Unit,
    onSeekTo: (Long) -> Unit
) {
    val prog by musicViewModel.progress.collectAsState()
    val lines = state.lyricLines
    val listState = rememberLazyListState()
    val activeIdx = LrcParser.findActiveLineIndex(lines, prog.positionMs, state.lyricsSyncOffsetMs)

    LaunchedEffect(activeIdx) {
        if (activeIdx >= 0 && activeIdx < lines.size) {
            listState.animateScrollToItem((activeIdx - 1).coerceAtLeast(0))
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Rounded.RemoveCircleOutline, "Delay -0.2s", tint = Color(0xFFB0B3BC), modifier = Modifier.size(18.dp).clickable { onAdjustSync(-200L) })
                Text(MediaFormatters.formatSignedDelay(state.lyricsSyncOffsetMs), color = Color(0xFFD0D3DC), fontSize = 11.5.sp, fontWeight = FontWeight.Medium)
                Icon(Icons.Rounded.AddCircleOutline, "Delay +0.2s", tint = Color(0xFFB0B3BC), modifier = Modifier.size(18.dp).clickable { onAdjustSync(200L) })
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    onClick = onToggleSmooth,
                    shape = RoundedCornerShape(99.dp),
                    color = if (state.smoothLyricsEnabled) Color(0xFF20222A) else Color(0xFF131418),
                    border = BorderStroke(0.8.dp, if (state.smoothLyricsEnabled) glowAccent.copy(alpha = 0.6f) else Color(0xFF292B33))
                ) {
                    Text(if (state.smoothLyricsEnabled) "Smooth" else "Line", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp))
                }
                Surface(
                    onClick = onImportLrc,
                    shape = RoundedCornerShape(99.dp),
                    color = Color(0xFF18191F),
                    border = BorderStroke(0.8.dp, Color(0xFF2B2D35))
                ) {
                    Row(modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(Icons.Rounded.FileOpen, null, tint = glowAccent, modifier = Modifier.size(13.dp))
                        Text("Import", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                    }
                }
                Surface(
                    onClick = onEditLrc,
                    shape = RoundedCornerShape(99.dp),
                    color = Color(0xFF18191F),
                    border = BorderStroke(0.8.dp, Color(0xFF2B2D35))
                ) {
                    Row(modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(Icons.Rounded.EditNote, null, tint = Color(0xFFD0D3DC), modifier = Modifier.size(13.dp))
                        Text("Edit", color = Color(0xFFD0D3DC), fontSize = 11.sp, fontWeight = FontWeight.Medium)
                    }
                }
            }
        }

        Spacer(Modifier.height(6.dp))

        if (state.isLoadingLyrics) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    CircularProgressIndicator(color = glowAccent, strokeWidth = 2.5.dp, modifier = Modifier.size(28.dp))
                    Text("Loading local lyrics...", color = TextSecondary, fontSize = 13.sp)
                }
            }
        } else if (lines.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("No Local Lyrics Found", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                    Text("Place a matching .lrc file next to your song, import a local .lrc file, or create one in the editor.", color = TextSecondary, fontSize = 12.5.sp, textAlign = TextAlign.Center)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Surface(onClick = onImportLrc, shape = RoundedCornerShape(99.dp), color = glowAccent) {
                            Text("Import .lrc", color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp))
                        }
                        Surface(onClick = onEditLrc, shape = RoundedCornerShape(99.dp), color = Color(0xFF20222A)) {
                            Text("Create / Edit LRC", color = Color.White, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp))
                        }
                    }
                }
            }
        } else {
            Box(modifier = Modifier.fillMaxSize()) {
                LazyColumn(
                    state = listState,
                    contentPadding = PaddingValues(vertical = 26.dp),
                    verticalArrangement = Arrangement.spacedBy(20.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    itemsIndexed(lines) { idx, line ->
                        val isActive = idx == activeIdx
                        val nextTs = lines.getOrNull(idx + 1)?.timestampMs ?: (prog.durationMs.coerceAtLeast(line.timestampMs + 3500L))
                        val lineDuration = (nextTs - line.timestampMs).coerceAtLeast(800L)
                        val adjustedPos = prog.positionMs + state.lyricsSyncOffsetMs
                        val lineProgress = if (isActive) ((adjustedPos - line.timestampMs).toFloat() / lineDuration.toFloat()).coerceIn(0f, 1f) else 0f

                        if (isActive && state.smoothLyricsEnabled) {
                            val words = line.text.split(" ")
                            val litWordCount = ((words.size * lineProgress) + 0.35f).toInt().coerceIn(1, words.size)
                            val annotated = buildAnnotatedString {
                                words.forEachIndexed { wIdx, word ->
                                    val isLit = wIdx < litWordCount
                                    withStyle(
                                        SpanStyle(
                                            color = if (isLit) Color.White else Color(0xFF8C909A),
                                            shadow = if (isLit) Shadow(glowAccent.copy(alpha = 0.75f), Offset.Zero, 14f) else null
                                        )
                                    ) {
                                        append(word)
                                        if (wIdx < words.lastIndex) append(" ")
                                    }
                                }
                            }
                            Text(
                                text = annotated,
                                fontSize = 21.sp,
                                lineHeight = 29.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.fillMaxWidth().clickable { onSeekTo((line.timestampMs - state.lyricsSyncOffsetMs).coerceAtLeast(0L)) }
                            )
                        } else {
                            val distance = if (activeIdx >= 0) abs(idx - activeIdx) else 1
                            val alpha = when {
                                isActive -> 1f
                                distance == 1 -> 0.56f
                                distance == 2 -> 0.32f
                                else -> 0.18f
                            }
                            Text(
                                text = line.text,
                                style = TextStyle(
                                    color = Color.White.copy(alpha = alpha),
                                    fontSize = if (isActive) 21.sp else 19.sp,
                                    lineHeight = 27.sp,
                                    fontWeight = FontWeight.Bold,
                                    shadow = if (isActive) Shadow(glowAccent.copy(alpha = 0.65f), Offset.Zero, 14f) else null
                                ),
                                modifier = Modifier.fillMaxWidth().clickable { onSeekTo((line.timestampMs - state.lyricsSyncOffsetMs).coerceAtLeast(0L)) }
                            )
                        }
                    }
                }
                Box(Modifier.fillMaxWidth().height(28.dp).align(Alignment.TopCenter).background(Brush.verticalGradient(listOf(PureBlack, Color.Transparent))))
                Box(Modifier.fillMaxWidth().height(40.dp).align(Alignment.BottomCenter).background(Brush.verticalGradient(listOf(Color.Transparent, PureBlack))))
            }
        }
    }
}

@Composable
private fun SmartMixesAndStatsSheet(
    state: MusicLibraryState,
    onPlaySmartList: (SmartMusicPlaylistKind) -> Unit,
    onResetStats: () -> Unit,
    onDismiss: () -> Unit
) {
    val accent = MaterialTheme.colorScheme.primary
    val stats = state.statsSummary
    val listenMins = (stats.totalListenMs / 60_000L).toInt()
    val listenLabel = if (listenMins >= 60) "${listenMins / 60}h ${listenMins % 60}m" else "${listenMins}m"

    NamiAdaptiveSheet(
        title = "Smart Mixes & Listening Stats",
        subtitle = "Audiophile library telemetry and instant mixes",
        onDismiss = onDismiss
    ) { isLandscape ->
        if (isLandscape) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        StatMiniCard("Plays", "${stats.totalPlays}", accent, Modifier.weight(1f))
                        StatMiniCard("Time", listenLabel, accent, Modifier.weight(1f))
                        StatMiniCard("Lossless", "${stats.losslessPercent}%", NamiAmber, Modifier.weight(1f))
                    }
                    Surface(shape = RoundedCornerShape(12.dp), color = OledCard, border = BorderStroke(0.8.dp, OledBorder)) {
                        Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("Top Artist: ${stats.topArtist}", color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                            Text("Most Played: ${stats.topTrackTitle}", color = TextSecondary, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("Hi-Res 24-Bit / >48kHz: ${stats.hiResCount} tracks", color = NamiGreen, fontSize = 11.5.sp)
                        }
                    }
                    if (stats.totalPlays > 0) {
                        TextButton(onClick = onResetStats) { Text("Reset Listening Stats", color = NamiCoral, fontSize = 12.sp) }
                    }
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SmartMusicPlaylistKind.entries.forEach { kind ->
                        val count = state.getSmartPlaylistTracks(kind).size
                        SmartMixRow(kind, count, accent) { onPlaySmartList(kind) }
                    }
                }
            }
        } else {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatMiniCard("Plays", "${stats.totalPlays}", accent, Modifier.weight(1f))
                StatMiniCard("Listen Time", listenLabel, accent, Modifier.weight(1f))
                StatMiniCard("Lossless", "${stats.losslessPercent}%", NamiAmber, Modifier.weight(1f))
            }
            Surface(shape = RoundedCornerShape(12.dp), color = OledCard, border = BorderStroke(0.8.dp, OledBorder)) {
                Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Top Artist: ${stats.topArtist}", color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp)
                    Text("Most Played Track: ${stats.topTrackTitle}", color = TextSecondary, fontSize = 12.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("Hi-Res 24-Bit / >48kHz Library: ${stats.hiResCount} tracks", color = TextSecondary, fontSize = 12.sp)
                }
            }
            HorizontalDivider(color = OledBorder)
            Text("Smart Auto-Playlists", style = MaterialTheme.typography.titleSmall, color = TextSecondary)
            SmartMusicPlaylistKind.entries.forEach { kind ->
                val count = state.getSmartPlaylistTracks(kind).size
                SmartMixRow(kind, count, accent) { onPlaySmartList(kind) }
            }
            if (stats.totalPlays > 0) {
                TextButton(onClick = onResetStats, modifier = Modifier.align(Alignment.End)) {
                    Text("Reset Listening Stats", color = NamiCoral, fontSize = 12.5.sp)
                }
            }
        }
    }
}

@Composable
private fun SmartMixRow(
    kind: SmartMusicPlaylistKind,
    count: Int,
    accent: Color,
    onClick: () -> Unit
) {
    Surface(
        onClick = { if (count > 0) onClick() },
        shape = RoundedCornerShape(9.dp),
        color = OledCard,
        border = BorderStroke(0.6.dp, OledBorder)
    ) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.AutoAwesome, null, tint = if (count > 0) accent else TextSecondary, modifier = Modifier.size(17.dp))
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(kind.label, color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 12.5.sp)
                Text("${kind.subtitle} • $count tracks", color = TextSecondary, fontSize = 10.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Icon(Icons.Rounded.PlayArrow, "Play Mix", tint = if (count > 0) Color.White else TextSecondary, modifier = Modifier.size(17.dp))
        }
    }
}

@Composable
private fun StatMiniCard(label: String, value: String, valueColor: Color, modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(9.dp),
        color = OledCard,
        border = BorderStroke(0.6.dp, OledBorder),
        modifier = modifier
    ) {
        Column(Modifier.padding(vertical = 7.dp, horizontal = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(value, color = valueColor, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            Text(label, color = TextSecondary, fontSize = 10.sp)
        }
    }
}

@Composable
private fun AudioTagEditorDialog(
    track: AudioItem,
    onSave: (String, String, String, Int, Uri?) -> Unit,
    onDismiss: () -> Unit
) {
    val accent = MaterialTheme.colorScheme.primary
    var title by remember(track.id) { mutableStateOf(track.title) }
    var artist by remember(track.id) { mutableStateOf(track.artist) }
    var album by remember(track.id) { mutableStateOf(track.album) }
    var yearText by remember(track.id) { mutableStateOf(if (track.year > 1900) track.year.toString() else "") }
    var pickedCoverUri by remember(track.id) { mutableStateOf<Uri?>(null) }

    val coverPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri -> if (uri != null) pickedCoverUri = uri }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = OledSurface,
        title = { Text("Edit Tags & Cover Art", color = TextPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Writes MP3 ID3v2.3 / FLAC tags directly when writable + saves instant local metadata.", color = TextSecondary, fontSize = 11.5.sp)
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Title") }, singleLine = true)
                OutlinedTextField(value = artist, onValueChange = { artist = it }, label = { Text("Artist") }, singleLine = true)
                OutlinedTextField(value = album, onValueChange = { album = it }, label = { Text("Album") }, singleLine = true)
                OutlinedTextField(value = yearText, onValueChange = { yearText = it.filter { c -> c.isDigit() }.take(4) }, label = { Text("Year (e.g. 2024)") }, singleLine = true)
                OutlinedButton(
                    onClick = { coverPicker.launch(arrayOf("image/*")) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.Image, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (pickedCoverUri != null) "Cover Art Selected ✓" else "Pick Custom Cover Art")
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(title, artist, album, yearText.toIntOrNull() ?: 0, pickedCoverUri) },
                colors = ButtonDefaults.buttonColors(containerColor = accent)
            ) {
                Text("Save Tags", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun MusicQueueSheet(
    queue: List<AudioItem>,
    currentIndex: Int,
    onSelect: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    val accent = MaterialTheme.colorScheme.primary
    NamiAdaptiveSheet(
        title = "Playing Queue (${queue.size})",
        subtitle = "Tap any track to jump immediately",
        scrollable = false,
        onDismiss = onDismiss
    ) { isLandscape ->
        LazyColumn(
            modifier = Modifier.fillMaxWidth().height(if (isLandscape) 220.dp else 360.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            contentPadding = PaddingValues(bottom = 10.dp)
        ) {
            itemsIndexed(queue, key = { idx, t -> "${t.id}_$idx" }) { idx, track ->
                val current = idx == currentIndex
                Surface(
                    onClick = { onSelect(idx) },
                    shape = RoundedCornerShape(10.dp),
                    color = if (current) accent.copy(alpha = 0.16f) else OledCard,
                    border = BorderStroke(0.8.dp, if (current) accent else OledBorder)
                ) {
                    Row(Modifier.fillMaxWidth().padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("${idx + 1}", color = if (current) accent else TextSecondary, modifier = Modifier.width(26.dp), fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        Column(Modifier.weight(1f)) {
                            Text(track.title, color = if (current) accent else TextPrimary, fontWeight = FontWeight.Medium, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("${track.artist} • ${track.qualityBadge}", color = TextSecondary, fontSize = 11.sp, maxLines = 1)
                        }
                        Text(track.durationLabel, color = TextSecondary, fontSize = 11.5.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun EditLrcDialog(
    initialLrc: String,
    onSave: (String) -> Unit,
    onImportFile: () -> Unit,
    onDismiss: () -> Unit
) {
    var draft by remember(initialLrc) { mutableStateOf(initialLrc) }
    val accent = MaterialTheme.colorScheme.primary
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = OledSurface,
        title = { Text("Edit Synced LRC Lyrics", color = TextPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Use [mm:ss.xx] timestamps per line.", color = TextSecondary, fontSize = 12.sp)
                OutlinedTextField(value = draft, onValueChange = { draft = it }, minLines = 8, maxLines = 12, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(draft) }) { Text("Save Lyrics", color = accent, fontWeight = FontWeight.Bold) }
        },
        dismissButton = {
            Row {
                TextButton(onClick = onImportFile) { Text("Import .lrc") }
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        }
    )
}

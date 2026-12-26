package com.namiplayer.app.ui.screens.videos

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.automirrored.rounded.ViewList
import androidx.compose.material.icons.rounded.Audiotrack
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DriveFileRenameOutline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.FileOpen
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderShared
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FloatingActionButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.request.videoFrameMillis
import com.namiplayer.app.data.local.PlaylistEntity
import com.namiplayer.app.data.model.FolderItem
import com.namiplayer.app.data.model.HomeBrowseMode
import com.namiplayer.app.data.model.MediaFormatters
import com.namiplayer.app.data.model.SeriesGroup
import com.namiplayer.app.data.model.VideoItem
import com.namiplayer.app.data.model.VideoSortOption
import com.namiplayer.app.data.preferences.NamiSettings
import com.namiplayer.app.ui.components.FolderGridCard
import com.namiplayer.app.ui.components.FolderListRow
import com.namiplayer.app.ui.components.MediaInfoSheet
import com.namiplayer.app.ui.components.NamiAdaptiveSheet
import com.namiplayer.app.ui.components.NamiBrandHeader
import com.namiplayer.app.ui.components.NamiEmptyState
import com.namiplayer.app.ui.components.NamiGlassChip
import com.namiplayer.app.ui.components.NamiInlineSearchField
import com.namiplayer.app.ui.components.NamiUnderlineTabs
import com.namiplayer.app.ui.components.VideoGridCard
import com.namiplayer.app.ui.components.VideoListRowCard
import com.namiplayer.app.ui.theme.NamiAmber
import com.namiplayer.app.ui.theme.NamiCoral
import com.namiplayer.app.ui.theme.NamiGreen
import com.namiplayer.app.ui.theme.NamiRedPill
import com.namiplayer.app.ui.theme.NamiTealPill
import com.namiplayer.app.ui.theme.OledBorder
import com.namiplayer.app.ui.theme.OledCard
import com.namiplayer.app.ui.theme.OledSurface
import com.namiplayer.app.ui.theme.TextPrimary
import com.namiplayer.app.ui.theme.TextSecondary
import com.namiplayer.app.viewmodel.LibraryViewModel

@Composable
fun VideosScreen(
    settings: NamiSettings,
    libraryViewModel: LibraryViewModel,
    onPlayVideos: (List<VideoItem>, Int) -> Unit,
    onPlayExternalUri: (Uri, String) -> Unit,
    onPlayInBackground: (VideoItem) -> Unit,
    onAudioExtracted: () -> Unit,
    onOpenVault: () -> Unit,
    onOpenPlaylists: () -> Unit,
    onOpenNetwork: () -> Unit
) {
    val uiState by libraryViewModel.uiState.collectAsState()
    val context = LocalContext.current
    val accent = MaterialTheme.colorScheme.primary
    val onBg = MaterialTheme.colorScheme.onBackground
    val muted = MaterialTheme.colorScheme.onSurfaceVariant

    var activeFolder by remember { mutableStateOf<FolderItem?>(null) }
    var activeSeries by remember { mutableStateOf<SeriesGroup?>(null) }
    var showSortMenu by remember { mutableStateOf(false) }
    var showTopOverflow by remember { mutableStateOf(false) }

    // Multi-Select Batch Mode State
    var selectedVideoIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
    val isSelectionMode = selectedVideoIds.isNotEmpty()
    var showBatchPlaylistPicker by remember { mutableStateOf(false) }
    var showBatchDeleteConfirm by remember { mutableStateOf(false) }

    BackHandler(enabled = isSelectionMode || activeFolder != null || activeSeries != null) {
        when {
            isSelectionMode -> selectedVideoIds = emptySet()
            activeSeries != null -> activeSeries = null
            activeFolder != null -> {
                activeFolder = null
                libraryViewModel.updateSearch("")
            }
        }
    }

    var selectedMenuVideo by remember { mutableStateOf<VideoItem?>(null) }
    var selectedMenuFolder by remember { mutableStateOf<FolderItem?>(null) }
    var renameTarget by remember { mutableStateOf<VideoItem?>(null) }
    var deleteTarget by remember { mutableStateOf<VideoItem?>(null) }
    var playlistPickerTarget by remember { mutableStateOf<VideoItem?>(null) }

    fun toggleVideoSelected(id: Long) {
        selectedVideoIds = if (id in selectedVideoIds) selectedVideoIds - id else selectedVideoIds + id
    }

    val selectedVideosList = remember(uiState.videos, selectedVideoIds) {
        uiState.videos.filter { it.id in selectedVideoIds }
    }

    val openLocalFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val title = uri.lastPathSegment?.substringAfterLast('/') ?: "Local Video"
            onPlayExternalUri(uri, title)
        }
    }

    // Play Store Compliant Android 11+ Scoped Storage Delete & Rename System Consent Launcher
    val pendingScopedAction by libraryViewModel.pendingScopedAction.collectAsState()
    var activeConsentAction by remember { mutableStateOf<com.namiplayer.app.viewmodel.PendingScopedAction?>(null) }

    val scopedConsentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        val action = activeConsentAction
        activeConsentAction = null
        if (result.resultCode == android.app.Activity.RESULT_OK && action != null) {
            when (action) {
                is com.namiplayer.app.viewmodel.PendingScopedAction.Delete -> {
                    libraryViewModel.onScopedVideosDeleted(action.videos)
                }
                is com.namiplayer.app.viewmodel.PendingScopedAction.Rename -> {
                    libraryViewModel.executeRenameAfterConsent(action.video, action.newDisplayName)
                }
            }
        }
    }

    androidx.compose.runtime.LaunchedEffect(pendingScopedAction) {
        val action = pendingScopedAction ?: return@LaunchedEffect
        libraryViewModel.consumePendingScopedAction()
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
            runCatching {
                val pendingIntent = when (action) {
                    is com.namiplayer.app.viewmodel.PendingScopedAction.Delete -> {
                        android.provider.MediaStore.createDeleteRequest(
                            context.contentResolver,
                            action.videos.map { it.uri }
                        )
                    }
                    is com.namiplayer.app.viewmodel.PendingScopedAction.Rename -> {
                        android.provider.MediaStore.createWriteRequest(
                            context.contentResolver,
                            listOf(action.video.uri)
                        )
                    }
                }
                activeConsentAction = action
                scopedConsentLauncher.launch(
                    androidx.activity.result.IntentSenderRequest.Builder(pendingIntent.intentSender).build()
                )
            }.onFailure {
                activeConsentAction = null
                libraryViewModel.showMessage("Could not modify this file on Android storage")
            }
        } else {
            libraryViewModel.showMessage("Permission required to modify this file")
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        if (activeSeries != null) {
            // ======================== SERIES & ANIME DETAIL VIEW ========================
            val series = uiState.seriesGroups.firstOrNull { it.id == activeSeries!!.id } ?: activeSeries!!
            var selectedSeason by remember(series.id) { mutableIntStateOf(series.nextUpEpisode.season) }
            val seasonEpisodes = remember(series.episodes, selectedSeason) {
                series.episodes.filter { it.season == selectedSeason }
            }

            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(start = 6.dp, end = 12.dp, top = 8.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { activeSeries = null }) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = onBg)
                    }
                    Column(Modifier.weight(1f)) {
                        Text(series.title, color = onBg, fontSize = 19.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("${series.watchedCount}/${series.totalCount} watched • ${series.seasons.size} season(s)", color = muted, fontSize = 12.sp)
                    }
                    Button(
                        onClick = {
                            val allEps = series.episodes.map { it.video }
                            val nextIdx = series.episodes.indexOfFirst { it.video.id == series.nextUpEpisode.video.id }.coerceAtLeast(0)
                            onPlayVideos(allEps, nextIdx)
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = Color.White),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Icon(Icons.Rounded.PlayArrow, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Next Up", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }

                if (series.seasons.size > 1) {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(series.seasons) { season ->
                            NamiGlassChip(
                                label = "Season $season",
                                selected = selectedSeason == season,
                                onClick = { selectedSeason = season }
                            )
                        }
                    }
                }

                LazyColumn(contentPadding = PaddingValues(top = 4.dp, bottom = 96.dp)) {
                    itemsIndexed(seasonEpisodes, key = { _, ep -> ep.video.id }) { idx, ep ->
                        VideoListRowCard(
                            video = ep.video,
                            isLastPlayed = ep.video.uri.toString() == uiState.lastPlayedMediaUri,
                            isSelectionMode = isSelectionMode,
                            isSelected = ep.video.id in selectedVideoIds,
                            onClick = {
                                if (isSelectionMode) toggleVideoSelected(ep.video.id)
                                else onPlayVideos(seasonEpisodes.map { it.video }, idx)
                            },
                            onLongClick = { toggleVideoSelected(ep.video.id) },
                            onMenuClick = { selectedMenuVideo = ep.video }
                        )
                    }
                }
            }
        } else if (activeFolder != null) {
            // ======================== INSIDE-FOLDER VIDEO LIST ========================
            val folder = activeFolder!!
            val folderVideos = remember(uiState.videos, folder.bucketId, uiState.sortOption, uiState.searchQuery) {
                val list = uiState.videos
                    .filter { it.bucketId == folder.bucketId }
                    .filter { uiState.searchQuery.isBlank() || it.displayName.contains(uiState.searchQuery, ignoreCase = true) }
                libraryViewModel.sortVideoList(list, uiState.sortOption)
            }

            Column(modifier = Modifier.fillMaxSize()) {
                if (isSelectionMode) {
                    MultiSelectTopBar(
                        count = selectedVideoIds.size,
                        onClear = { selectedVideoIds = emptySet() },
                        onSelectAll = { selectedVideoIds = folderVideos.map { it.id }.toSet() }
                    )
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(start = 4.dp, end = 6.dp, top = 8.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        IconButton(
                            onClick = { activeFolder = null; libraryViewModel.updateSearch("") },
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = onBg)
                        }
                        Text(
                            text = folder.name,
                            color = onBg,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(0.55f, fill = false)
                        )
                        NamiInlineSearchField(
                            query = uiState.searchQuery,
                            onQueryChange = { libraryViewModel.updateSearch(it) },
                            placeholder = "Search...",
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = { libraryViewModel.refreshLibrary() },
                            modifier = Modifier.size(34.dp)
                        ) {
                            Icon(Icons.Rounded.Refresh, "Refresh", tint = muted, modifier = Modifier.size(20.dp))
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { libraryViewModel.toggleGridView() }, modifier = Modifier.size(36.dp)) {
                        Icon(if (uiState.isGridView) Icons.AutoMirrored.Rounded.ViewList else Icons.Rounded.GridView, "Layout", tint = muted, modifier = Modifier.size(21.dp))
                    }
                    Box {
                        IconButton(onClick = { showSortMenu = true }, modifier = Modifier.size(36.dp)) {
                            Icon(Icons.Rounded.SwapVert, "Sort", tint = muted, modifier = Modifier.size(21.dp))
                        }
                        SortDropdownMenu(showSortMenu, uiState.sortOption, { libraryViewModel.setSortOption(it); showSortMenu = false }, { showSortMenu = false })
                    }
                }

                if (folderVideos.isEmpty()) {
                    NamiEmptyState(Icons.Rounded.Videocam, "No Videos in Folder", "This folder has no matching videos.")
                } else if (uiState.isGridView) {
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 160.dp),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 96.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        itemsIndexed(folderVideos, key = { _, v -> v.id }) { idx, video ->
                            VideoGridCard(
                                video = video,
                                isLastPlayed = video.uri.toString() == uiState.lastPlayedMediaUri,
                                isSelectionMode = isSelectionMode,
                                isSelected = video.id in selectedVideoIds,
                                onClick = { if (isSelectionMode) toggleVideoSelected(video.id) else onPlayVideos(folderVideos, idx) },
                                onLongClick = { toggleVideoSelected(video.id) },
                                onMenuClick = { selectedMenuVideo = video }
                            )
                        }
                    }
                } else {
                    LazyColumn(contentPadding = PaddingValues(top = 2.dp, bottom = 96.dp)) {
                        itemsIndexed(folderVideos, key = { _, v -> v.id }) { idx, video ->
                            VideoListRowCard(
                                video = video,
                                isLastPlayed = video.uri.toString() == uiState.lastPlayedMediaUri,
                                isSelectionMode = isSelectionMode,
                                isSelected = video.id in selectedVideoIds,
                                onClick = { if (isSelectionMode) toggleVideoSelected(video.id) else onPlayVideos(folderVideos, idx) },
                                onLongClick = { toggleVideoSelected(video.id) },
                                onMenuClick = { selectedMenuVideo = video }
                            )
                        }
                    }
                }
            }
        } else {
            // ======================== HOME HUB (NAMI MUSIC DESIGN SYSTEM) ========================
            val tabModes = remember {
                listOf(
                    HomeBrowseMode.ALL_FOLDERS,
                    HomeBrowseMode.SERIES_ANIME,
                    HomeBrowseMode.ALL_VIDEOS,
                    HomeBrowseMode.RECENTLY_ADDED,
                    HomeBrowseMode.FAVORITES
                )
            }
            val selectedTabIndex = remember(uiState.browseMode) {
                tabModes.indexOf(uiState.browseMode).coerceAtLeast(0)
            }
            val headerTitle = when (uiState.browseMode) {
                HomeBrowseMode.ALL_FOLDERS -> "Folders"
                HomeBrowseMode.SERIES_ANIME -> "Series"
                HomeBrowseMode.RECENTLY_ADDED -> "Recent"
                HomeBrowseMode.FAVORITES -> "Favorites"
                else -> "Videos"
            }
            val headerCount = when (uiState.browseMode) {
                HomeBrowseMode.ALL_FOLDERS -> "${uiState.folders.size}"
                HomeBrowseMode.SERIES_ANIME -> "${uiState.seriesGroups.size}"
                else -> "${uiState.filteredVideos.size}"
            }

            Column(modifier = Modifier.fillMaxSize()) {
                if (isSelectionMode) {
                    MultiSelectTopBar(
                        count = selectedVideoIds.size,
                        onClear = { selectedVideoIds = emptySet() },
                        onSelectAll = { selectedVideoIds = uiState.filteredVideos.map { it.id }.toSet() }
                    )
                } else {
                    NamiBrandHeader(
                        title = headerTitle,
                        countBadge = headerCount,
                        middleContent = {
                            NamiInlineSearchField(
                                query = uiState.searchQuery,
                                onQueryChange = { libraryViewModel.updateSearch(it) },
                                placeholder = "Search...",
                                modifier = Modifier.weight(1f)
                            )
                        },
                        actions = {
                            IconButton(onClick = onOpenVault, modifier = Modifier.size(34.dp)) {
                                Icon(Icons.Rounded.Lock, "Private Vault", tint = onBg.copy(alpha = 0.88f), modifier = Modifier.size(18.dp))
                            }
                            IconButton(onClick = onOpenPlaylists, modifier = Modifier.size(34.dp)) {
                                Icon(Icons.AutoMirrored.Rounded.PlaylistPlay, "Playlists", tint = onBg.copy(alpha = 0.88f), modifier = Modifier.size(20.dp))
                            }
                            IconButton(onClick = onOpenNetwork, modifier = Modifier.size(34.dp)) {
                                Icon(Icons.Rounded.Cast, "Stream / Network", tint = onBg.copy(alpha = 0.88f), modifier = Modifier.size(18.dp))
                            }
                            Box {
                                IconButton(onClick = { showTopOverflow = true }, modifier = Modifier.size(34.dp)) {
                                    Icon(Icons.Rounded.MoreVert, "Menu", tint = onBg.copy(alpha = 0.88f), modifier = Modifier.size(19.dp))
                                }
                                DropdownMenu(expanded = showTopOverflow, onDismissRequest = { showTopOverflow = false }) {
                                    DropdownMenuItem(
                                        text = { Text("Open video file...") },
                                        leadingIcon = { Icon(Icons.Rounded.FileOpen, null) },
                                        onClick = { showTopOverflow = false; openLocalFileLauncher.launch(arrayOf("video/*", "audio/*")) }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Select multiple videos") },
                                        leadingIcon = { Icon(Icons.Rounded.Checklist, null) },
                                        onClick = {
                                            showTopOverflow = false
                                            if (uiState.browseMode == HomeBrowseMode.ALL_FOLDERS || uiState.browseMode == HomeBrowseMode.SERIES_ANIME) {
                                                libraryViewModel.setBrowseMode(HomeBrowseMode.ALL_VIDEOS)
                                            }
                                            uiState.videos.firstOrNull()?.let { selectedVideoIds = setOf(it.id) }
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("SMB / WebDAV / DLNA / Wi-Fi") },
                                        leadingIcon = { Icon(Icons.Rounded.Wifi, null) },
                                        onClick = { showTopOverflow = false; onOpenNetwork() }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Refresh library") },
                                        leadingIcon = { Icon(Icons.Rounded.Refresh, null) },
                                        onClick = { showTopOverflow = false; libraryViewModel.refreshLibrary() }
                                    )
                                }
                            }
                        }
                    )
                }

                // Signature Nami Music Slim Underline Tab Bar
                NamiUnderlineTabs(
                    options = listOf("Folders", "Series", "Videos", "Recent", "Favorites"),
                    selectedIndex = selectedTabIndex,
                    onSelected = { idx -> libraryViewModel.setBrowseMode(tabModes[idx]) },
                    accent = accent
                )

                // Signature Nami Music Inline Utility Strip (Play all | Shuffle | Grid/List | Sort)
                val activePlayList = if (uiState.browseMode == HomeBrowseMode.ALL_FOLDERS) uiState.videos else uiState.filteredVideos
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 8.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (activePlayList.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable { onPlayVideos(activePlayList, 0) }
                                .padding(horizontal = 6.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(Icons.Rounded.PlayArrow, "Play all", tint = accent, modifier = Modifier.size(16.dp))
                            Text("Play all", color = onBg, fontSize = 12.5.sp, fontWeight = FontWeight.Medium)
                        }

                        Spacer(Modifier.width(10.dp))

                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable { onPlayVideos(activePlayList.shuffled(), 0) }
                                .padding(horizontal = 6.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(Icons.Rounded.Shuffle, "Shuffle", tint = muted, modifier = Modifier.size(15.dp))
                            Text("Shuffle", color = muted, fontSize = 12.5.sp, fontWeight = FontWeight.Medium)
                        }
                    }

                    Spacer(Modifier.weight(1f))

                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable { libraryViewModel.toggleGridView() }
                            .padding(horizontal = 6.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            if (uiState.isGridView) Icons.AutoMirrored.Rounded.ViewList else Icons.Rounded.GridView,
                            "Toggle Layout",
                            tint = muted,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = if (uiState.isGridView) "List" else "Grid",
                            color = muted,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }

                    Spacer(Modifier.width(4.dp))

                    Box {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable { showSortMenu = true }
                                .padding(horizontal = 6.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.Sort, "Sort", tint = muted, modifier = Modifier.size(16.dp))
                            Text(
                                text = when (uiState.sortOption) {
                                    VideoSortOption.DATE_DESC -> "Newest"
                                    VideoSortOption.DATE_ASC -> "Oldest"
                                    VideoSortOption.NAME_ASC -> "A–Z"
                                    VideoSortOption.NAME_DESC -> "Z–A"
                                    VideoSortOption.SIZE_DESC -> "Size"
                                    VideoSortOption.DURATION_DESC -> "Length"
                                    VideoSortOption.RESOLUTION_DESC -> "Quality"
                                },
                                color = muted,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                        SortDropdownMenu(showSortMenu, uiState.sortOption, { libraryViewModel.setSortOption(it); showSortMenu = false }, { showSortMenu = false })
                    }
                }
                HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))

                if (settings.showRecentlyPlayed && uiState.continueWatching.isNotEmpty() && uiState.searchQuery.isBlank() && uiState.browseMode == HomeBrowseMode.ALL_FOLDERS) {
                    RecentlyPlayedStrip(
                        videos = uiState.continueWatching,
                        onPlay = { video ->
                            val idx = uiState.videos.indexOfFirst { it.id == video.id }.coerceAtLeast(0)
                            onPlayVideos(uiState.videos, idx)
                        }
                    )
                }

                when (uiState.browseMode) {
                    HomeBrowseMode.ALL_FOLDERS -> {
                        if (uiState.folders.isEmpty()) {
                            NamiEmptyState(
                                icon = Icons.Rounded.Folder,
                                title = "No Video Folders Yet",
                                subtitle = "Videos on your phone & SD card appear here automatically. You can also open any video directly.",
                                actionLabel = "Open Video File",
                                onAction = { openLocalFileLauncher.launch(arrayOf("video/*")) }
                            )
                        } else if (uiState.isGridView) {
                            LazyVerticalGrid(
                                columns = GridCells.Adaptive(minSize = 156.dp),
                                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 96.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                items(uiState.folders, key = { it.bucketId }) { folder ->
                                    FolderGridCard(
                                        folder = folder,
                                        onClick = { activeFolder = folder },
                                        onMenuClick = { selectedMenuFolder = folder }
                                    )
                                }
                            }
                        } else {
                            LazyColumn(contentPadding = PaddingValues(bottom = 96.dp)) {
                                items(uiState.folders, key = { it.bucketId }) { folder ->
                                    FolderListRow(folder = folder, onClick = { activeFolder = folder }, onMenuClick = { selectedMenuFolder = folder })
                                }
                            }
                        }
                    }

                    HomeBrowseMode.SERIES_ANIME -> {
                        if (uiState.seriesGroups.isEmpty()) {
                            NamiEmptyState(
                                icon = Icons.Rounded.Tv,
                                title = "No TV Series or Anime Detected",
                                subtitle = "Episodes named like Show.S01E05.mkv or [Group] Anime - 08.mkv are automatically grouped here with Next Up tracking!"
                            )
                        } else if (uiState.isGridView) {
                            LazyVerticalGrid(
                                columns = GridCells.Adaptive(minSize = 164.dp),
                                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 96.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                items(uiState.seriesGroups, key = { it.id }) { group ->
                                    SeriesGridCard(
                                        group = group,
                                        accent = accent,
                                        onOpenSeries = { activeSeries = group },
                                        onPlayNextUp = {
                                            val allEps = group.episodes.map { it.video }
                                            val nextIdx = group.episodes.indexOfFirst { it.video.id == group.nextUpEpisode.video.id }.coerceAtLeast(0)
                                            onPlayVideos(allEps, nextIdx)
                                        }
                                    )
                                }
                            }
                        } else {
                            LazyColumn(
                                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 96.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                items(uiState.seriesGroups, key = { it.id }) { group ->
                                    SeriesGroupCard(
                                        group = group,
                                        accent = accent,
                                        onOpenSeries = { activeSeries = group },
                                        onPlayNextUp = {
                                            val allEps = group.episodes.map { it.video }
                                            val nextIdx = group.episodes.indexOfFirst { it.video.id == group.nextUpEpisode.video.id }.coerceAtLeast(0)
                                            onPlayVideos(allEps, nextIdx)
                                        }
                                    )
                                }
                            }
                        }
                    }

                    else -> {
                        if (uiState.filteredVideos.isEmpty()) {
                            NamiEmptyState(
                                icon = Icons.Rounded.Videocam,
                                title = "No Videos Found",
                                subtitle = "Try another filter or open a file directly.",
                                actionLabel = "Open Video File",
                                onAction = { openLocalFileLauncher.launch(arrayOf("video/*")) }
                            )
                        } else if (uiState.isGridView) {
                            LazyVerticalGrid(
                                columns = GridCells.Adaptive(minSize = 160.dp),
                                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 96.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                itemsIndexed(uiState.filteredVideos, key = { _, v -> v.id }) { idx, video ->
                                    VideoGridCard(
                                        video = video,
                                        isLastPlayed = video.uri.toString() == uiState.lastPlayedMediaUri,
                                        isSelectionMode = isSelectionMode,
                                        isSelected = video.id in selectedVideoIds,
                                        onClick = { if (isSelectionMode) toggleVideoSelected(video.id) else onPlayVideos(uiState.filteredVideos, idx) },
                                        onLongClick = { toggleVideoSelected(video.id) },
                                        onMenuClick = { selectedMenuVideo = video }
                                    )
                                }
                            }
                        } else {
                            LazyColumn(contentPadding = PaddingValues(bottom = 96.dp)) {
                                itemsIndexed(uiState.filteredVideos, key = { _, v -> v.id }) { idx, video ->
                                    VideoListRowCard(
                                        video = video,
                                        isLastPlayed = video.uri.toString() == uiState.lastPlayedMediaUri,
                                        isSelectionMode = isSelectionMode,
                                        isSelected = video.id in selectedVideoIds,
                                        onClick = { if (isSelectionMode) toggleVideoSelected(video.id) else onPlayVideos(uiState.filteredVideos, idx) },
                                        onLongClick = { toggleVideoSelected(video.id) },
                                        onMenuClick = { selectedMenuVideo = video }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Batch Multi-Select Bottom Action Bar OR Resume FAB
        if (isSelectionMode) {
            Surface(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 12.dp),
                shape = RoundedCornerShape(16.dp),
                color = OledSurface,
                border = BorderStroke(1.dp, accent.copy(alpha = 0.55f))
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp, horizontal = 6.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    BatchActionBtn(Icons.AutoMirrored.Rounded.PlaylistAdd, "Playlist", accent) { showBatchPlaylistPicker = true }
                    BatchActionBtn(Icons.Rounded.Lock, "Vault", accent) {
                        libraryViewModel.batchMoveToVault(selectedVideosList)
                        selectedVideoIds = emptySet()
                    }
                    BatchActionBtn(Icons.Rounded.Audiotrack, "To Audio", NamiAmber) {
                        libraryViewModel.batchExtractAudio(selectedVideosList, onAudioExtracted)
                        selectedVideoIds = emptySet()
                    }
                    BatchActionBtn(Icons.Rounded.DeleteOutline, "Delete", NamiCoral) { showBatchDeleteConfirm = true }
                }
            }
        } else if (settings.showFloatingPlayButton && uiState.lastPlayedVideo != null) {
            val lastPlayed = uiState.lastPlayedVideo
            FloatingActionButton(
                onClick = {
                    val last = lastPlayed ?: return@FloatingActionButton
                    val idx = uiState.videos.indexOfFirst { it.id == last.id }.coerceAtLeast(0)
                    onPlayVideos(uiState.videos, idx)
                },
                shape = CircleShape,
                containerColor = accent,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.align(Alignment.BottomEnd).padding(end = 18.dp, bottom = 18.dp)
            ) {
                Icon(Icons.Rounded.PlayArrow, "Resume Last Video", modifier = Modifier.size(28.dp))
            }
        }
    }

    // Video Context Action Sheet (+ Extract Audio to Music)
    selectedMenuVideo?.let { video ->
        NamiAdaptiveSheet(
            title = video.displayName,
            subtitle = "${video.resolutionBadge} • ${MediaFormatters.formatFileSize(video.sizeBytes)}",
            onDismiss = { selectedMenuVideo = null },
            headerAction = {
                IconButton(onClick = { libraryViewModel.inspectVideo(video); selectedMenuVideo = null }) {
                    Icon(Icons.Rounded.Info, "Media Info", tint = TextSecondary)
                }
            }
        ) { _ ->
            SheetActionRow(Icons.Rounded.FolderShared, "Encrypt to Private Vault") {
                libraryViewModel.moveToPrivateVault(video, deleteOriginal = true)
                selectedMenuVideo = null
            }
            SheetActionRow(Icons.Rounded.Audiotrack, "Extract Audio to Music (Lossless)") {
                libraryViewModel.extractAudioToMusic(video, onAudioExtracted)
                selectedMenuVideo = null
            }
            SheetActionRow(Icons.Rounded.Headphones, "Play in background") {
                onPlayInBackground(video)
                selectedMenuVideo = null
            }
            SheetActionRow(Icons.AutoMirrored.Rounded.PlaylistAdd, "Add to playlist") {
                playlistPickerTarget = video
                selectedMenuVideo = null
            }
            SheetActionRow(
                if (video.isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                if (video.isFavorite) "Remove from Favorites" else "Add to Favorites"
            ) {
                libraryViewModel.toggleFavorite(video)
                selectedMenuVideo = null
            }
            SheetActionRow(Icons.Rounded.DriveFileRenameOutline, "Rename") {
                renameTarget = video
                selectedMenuVideo = null
            }
            SheetActionRow(Icons.Rounded.Share, "Share") {
                selectedMenuVideo = null
                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                    type = video.mimeType
                    putExtra(Intent.EXTRA_STREAM, video.uri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                context.startActivity(Intent.createChooser(shareIntent, "Share via"))
            }
            SheetActionRow(Icons.Rounded.DeleteOutline, "Delete", tint = NamiCoral) {
                deleteTarget = video
                selectedMenuVideo = null
            }
        }
    }

    selectedMenuFolder?.let { folder ->
        NamiAdaptiveSheet(
            title = folder.name,
            subtitle = "${folder.videoCount} videos",
            onDismiss = { selectedMenuFolder = null }
        ) { _ ->
            SheetActionRow(Icons.Rounded.PlayArrow, "Play all (${folder.videoCount} videos)") {
                val vids = uiState.videos.filter { it.bucketId == folder.bucketId }
                if (vids.isNotEmpty()) onPlayVideos(vids, 0)
                selectedMenuFolder = null
            }
            SheetActionRow(Icons.Rounded.VisibilityOff, "Hide / Blacklist folder") {
                libraryViewModel.hideFolder(folder)
                selectedMenuFolder = null
            }
        }
    }

    renameTarget?.let { video ->
        var text by remember(video.id) { mutableStateOf(video.title) }
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            containerColor = OledSurface,
            title = { Text("Rename", color = TextPrimary) },
            text = { OutlinedTextField(value = text, onValueChange = { text = it }, singleLine = true, label = { Text("File name") }) },
            confirmButton = {
                TextButton(onClick = {
                    if (text.isNotBlank()) libraryViewModel.renameVideo(video, text.trim())
                    renameTarget = null
                }) { Text("Save", color = accent) }
            },
            dismissButton = { TextButton(onClick = { renameTarget = null }) { Text("Cancel") } }
        )
    }

    deleteTarget?.let { video ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            containerColor = OledSurface,
            title = { Text("Delete Video?", color = TextPrimary) },
            text = { Text("Permanently delete \"${video.displayName}\"?", color = TextSecondary) },
            confirmButton = {
                TextButton(onClick = { libraryViewModel.deleteVideo(video); deleteTarget = null }) { Text("Delete", color = NamiCoral) }
            },
            dismissButton = { TextButton(onClick = { deleteTarget = null }) { Text("Cancel") } }
        )
    }

    if (showBatchDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showBatchDeleteConfirm = false },
            containerColor = OledSurface,
            title = { Text("Delete ${selectedVideosList.size} Videos?", color = TextPrimary) },
            text = { Text("Permanently delete all ${selectedVideosList.size} selected video files?", color = TextSecondary) },
            confirmButton = {
                TextButton(onClick = {
                    libraryViewModel.batchDeleteVideos(selectedVideosList)
                    selectedVideoIds = emptySet()
                    showBatchDeleteConfirm = false
                }) { Text("Delete All", color = NamiCoral) }
            },
            dismissButton = { TextButton(onClick = { showBatchDeleteConfirm = false }) { Text("Cancel") } }
        )
    }

    playlistPickerTarget?.let { video ->
        AddToPlaylistSheet(
            playlists = uiState.playlists.filter { !it.isMusicPlaylist },
            onSelectPlaylist = { pl -> libraryViewModel.addVideoToPlaylist(pl.id, video); playlistPickerTarget = null },
            onCreateNew = { name -> libraryViewModel.createPlaylist(name, isMusic = false) },
            onDismiss = { playlistPickerTarget = null }
        )
    }

    if (showBatchPlaylistPicker) {
        AddToPlaylistSheet(
            playlists = uiState.playlists.filter { !it.isMusicPlaylist },
            onSelectPlaylist = { pl ->
                libraryViewModel.batchAddToPlaylist(pl.id, selectedVideosList)
                selectedVideoIds = emptySet()
                showBatchPlaylistPicker = false
            },
            onCreateNew = { name -> libraryViewModel.createPlaylist(name, isMusic = false) },
            onDismiss = { showBatchPlaylistPicker = false }
        )
    }

    uiState.inspectedMediaInfo?.let { info ->
        MediaInfoSheet(info = info, onDismiss = { libraryViewModel.dismissMediaInfo() })
    }
}

@Composable
private fun MultiSelectTopBar(
    count: Int,
    onClear: () -> Unit,
    onSelectAll: () -> Unit
) {
    val accent = MaterialTheme.colorScheme.primary
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(OledSurface)
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onClear) {
            Icon(Icons.Rounded.Close, "Cancel Selection", tint = TextPrimary)
        }
        Text("$count selected", color = TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
        IconButton(onClick = onSelectAll) {
            Icon(Icons.Rounded.SelectAll, "Select All", tint = accent)
        }
    }
}

@Composable
private fun BatchActionBtn(
    icon: ImageVector,
    label: String,
    tint: Color,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier.clip(RoundedCornerShape(10.dp)).clickable(onClick = onClick).padding(horizontal = 10.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Icon(icon, label, tint = tint, modifier = Modifier.size(21.dp))
        Text(label, color = TextPrimary, fontSize = 11.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun SeriesGroupCard(
    group: SeriesGroup,
    accent: Color,
    onOpenSeries: () -> Unit,
    onPlayNextUp: () -> Unit
) {
    val context = LocalContext.current
    val next = group.nextUpEpisode
    val nextTag = "S${next.season.toString().padStart(2, '0')}E${next.episode.toString().padStart(2, '0')}"
    val posterRequest = remember(group.posterUri, context) {
        group.posterUri?.let { uri ->
            ImageRequest.Builder(context)
                .data(uri)
                .size(280, 175)
                .videoFrameMillis(2000L)
                .allowHardware(true)
                .crossfade(false)
                .build()
        }
    }

    Surface(
        onClick = onOpenSeries,
        shape = RoundedCornerShape(14.dp),
        color = OledCard,
        border = BorderStroke(0.8.dp, OledBorder)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .width(106.dp)
                    .aspectRatio(16f / 10f)
                    .clip(RoundedCornerShape(8.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
            ) {
                if (posterRequest != null) {
                    AsyncImage(
                        model = posterRequest,
                        contentDescription = group.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .height(3.dp)
                        .background(Color.Black.copy(alpha = 0.55f))
                ) {
                    val frac = if (group.totalCount > 0) group.watchedCount.toFloat() / group.totalCount.toFloat() else 0f
                    Box(Modifier.fillMaxWidth(frac).height(3.dp).background(accent))
                }
            }

            Spacer(Modifier.width(12.dp))

            Column(Modifier.weight(1f)) {
                Text(group.title, color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(3.dp))
                Text("${group.watchedCount}/${group.totalCount} watched • ${group.seasons.size} season(s)", color = TextSecondary, fontSize = 12.sp)
                Spacer(Modifier.height(6.dp))
                Surface(
                    onClick = onPlayNextUp,
                    shape = RoundedCornerShape(99.dp),
                    color = accent.copy(alpha = 0.16f),
                    border = BorderStroke(0.8.dp, accent.copy(alpha = 0.55f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(Icons.Rounded.PlayArrow, null, tint = accent, modifier = Modifier.size(14.dp))
                        Text("Next Up: $nextTag", color = accent, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

@Composable
private fun SeriesGridCard(
    group: SeriesGroup,
    accent: Color,
    onOpenSeries: () -> Unit,
    onPlayNextUp: () -> Unit
) {
    val context = LocalContext.current
    val next = group.nextUpEpisode
    val nextTag = "S${next.season.toString().padStart(2, '0')}E${next.episode.toString().padStart(2, '0')}"
    val posterRequest = remember(group.posterUri, group.id) {
        group.posterUri?.let { uri ->
            ImageRequest.Builder(context)
                .data(uri)
                .size(320, 180)
                .memoryCacheKey("ser_${group.id}")
                .videoFrameMillis(2000L)
                .allowHardware(true)
                .crossfade(false)
                .build()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onOpenSeries)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 10f)
                .clip(RoundedCornerShape(10.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
        ) {
            if (posterRequest != null) {
                AsyncImage(
                    model = posterRequest,
                    contentDescription = group.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
            Surface(
                onClick = onPlayNextUp,
                shape = RoundedCornerShape(99.dp),
                color = Color(0xCC0D0E12),
                border = BorderStroke(0.6.dp, accent.copy(alpha = 0.7f)),
                modifier = Modifier.align(Alignment.BottomEnd).padding(6.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Icon(Icons.Rounded.PlayArrow, null, tint = accent, modifier = Modifier.size(12.dp))
                    Text(nextTag, color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                }
            }
            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .height(3.dp)
                    .background(Color.Black.copy(alpha = 0.55f))
            ) {
                val frac = if (group.totalCount > 0) group.watchedCount.toFloat() / group.totalCount.toFloat() else 0f
                Box(Modifier.fillMaxWidth(frac).height(3.dp).background(accent))
            }
        }
        Spacer(Modifier.height(5.dp))
        Text(group.title, color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text("${group.watchedCount}/${group.totalCount} eps • ${group.seasons.size}S", color = TextSecondary, fontSize = 11.sp)
    }
}

@Composable
private fun QuickAccessPill(
    icon: ImageVector,
    iconTint: Color,
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val accent = MaterialTheme.colorScheme.primary
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(99.dp),
        color = if (selected) accent.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f),
        border = BorderStroke(
            width = 0.6.dp,
            color = if (selected) accent.copy(alpha = 0.75f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
        )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(icon, null, tint = if (selected) accent else iconTint, modifier = Modifier.size(15.dp))
            Text(label, color = if (selected) accent else MaterialTheme.colorScheme.onSurface, fontSize = 12.sp, fontWeight = FontWeight.Medium)
        }
    }
}

@Composable
private fun RecentlyPlayedStrip(
    videos: List<VideoItem>,
    onPlay: (VideoItem) -> Unit
) {
    val context = LocalContext.current
    val accent = MaterialTheme.colorScheme.primary
    Column(modifier = Modifier.padding(top = 6.dp, bottom = 4.dp)) {
        Text("Recently Played", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.5.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(horizontal = 18.dp, vertical = 4.dp))
        LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            items(videos.take(8), key = { "rp_${it.id}" }) { video ->
                val thumbReq = remember(video.uri, video.watchedPositionMs, context) {
                    ImageRequest.Builder(context)
                        .data(video.uri)
                        .size(304, 171)
                        .videoFrameMillis(video.watchedPositionMs.coerceAtLeast(1000L))
                        .allowHardware(true)
                        .crossfade(false)
                        .build()
                }
                Column(modifier = Modifier.width(152.dp).clip(RoundedCornerShape(8.dp)).clickable { onPlay(video) }) {
                    Box(modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f).clip(RoundedCornerShape(8.dp)).background(MaterialTheme.colorScheme.surfaceVariant)) {
                        AsyncImage(
                            model = thumbReq,
                            contentDescription = video.displayName,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                        if (video.watchProgress > 0.02f) {
                            Box(Modifier.align(Alignment.BottomStart).fillMaxWidth().height(3.dp).background(Color.Black.copy(alpha = 0.5f))) {
                                Box(Modifier.fillMaxWidth(video.watchProgress).height(3.dp).background(accent))
                            }
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(video.displayName, color = MaterialTheme.colorScheme.onBackground, fontSize = 11.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

@Composable
private fun SheetActionRow(
    icon: ImageVector,
    label: String,
    tint: Color = TextPrimary,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(icon, label, tint = if (tint == TextPrimary) TextSecondary else tint, modifier = Modifier.size(18.dp))
        Text(label, color = tint, fontSize = 13.5.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun SortDropdownMenu(
    expanded: Boolean,
    current: VideoSortOption,
    onSelect: (VideoSortOption) -> Unit,
    onDismiss: () -> Unit
) {
    val accent = MaterialTheme.colorScheme.primary
    DropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
        VideoSortOption.entries.forEach { option ->
            DropdownMenuItem(
                text = {
                    Text(
                        text = option.label,
                        color = if (current == option) accent else MaterialTheme.colorScheme.onSurface,
                        fontWeight = if (current == option) FontWeight.SemiBold else FontWeight.Normal,
                        fontSize = 13.sp
                    )
                },
                onClick = { onSelect(option) }
            )
        }
    }
}

@Composable
private fun AddToPlaylistSheet(
    playlists: List<PlaylistEntity>,
    onSelectPlaylist: (PlaylistEntity) -> Unit,
    onCreateNew: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val accent = MaterialTheme.colorScheme.primary
    var newName by remember { mutableStateOf("") }
    NamiAdaptiveSheet(
        title = "Add to playlist",
        subtitle = "Pick a playlist or create one",
        onDismiss = onDismiss
    ) { _ ->
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(value = newName, onValueChange = { newName = it }, placeholder = { Text("New playlist...", fontSize = 12.5.sp) }, singleLine = true, modifier = Modifier.weight(1f))
            TextButton(onClick = { if (newName.isNotBlank()) { onCreateNew(newName); newName = "" } }) {
                Text("Create", color = accent, fontWeight = FontWeight.Bold, fontSize = 12.5.sp)
            }
        }
        playlists.forEach { pl ->
            Surface(onClick = { onSelectPlaylist(pl) }, shape = RoundedCornerShape(9.dp), color = OledCard, border = BorderStroke(0.6.dp, OledBorder)) {
                Text(pl.name, modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 9.dp), color = TextPrimary, fontSize = 13.sp)
            }
        }
    }
}

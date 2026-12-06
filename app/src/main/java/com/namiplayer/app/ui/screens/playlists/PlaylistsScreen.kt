package com.namiplayer.app.ui.screens.playlists

import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.namiplayer.app.data.local.PlaylistEntity
import com.namiplayer.app.data.model.MediaFormatters
import com.namiplayer.app.data.model.VideoItem
import com.namiplayer.app.ui.components.NamiBrandHeader
import com.namiplayer.app.ui.components.NamiEmptyState
import com.namiplayer.app.ui.components.VideoListRowCard
import com.namiplayer.app.ui.theme.NamiCoral
import com.namiplayer.app.ui.theme.OledBorder
import com.namiplayer.app.ui.theme.OledCard
import com.namiplayer.app.ui.theme.OledSurface
import com.namiplayer.app.ui.theme.TextPrimary
import com.namiplayer.app.ui.theme.TextSecondary
import com.namiplayer.app.viewmodel.LibraryUiState
import com.namiplayer.app.viewmodel.LibraryViewModel

@Composable
fun PlaylistsScreen(
    uiState: LibraryUiState,
    libraryViewModel: LibraryViewModel,
    onPlayVideos: (List<VideoItem>, Int) -> Unit,
    onPlayUris: (List<Uri>, List<String>, Int) -> Unit
) {
    val accent = MaterialTheme.colorScheme.primary
    val accentSoft = MaterialTheme.colorScheme.secondary
    val onAccent = MaterialTheme.colorScheme.onPrimary
    var selectedTab by remember { mutableIntStateOf(0) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var activePlaylist by remember { mutableStateOf<PlaylistEntity?>(null) }
    val playlistItems by libraryViewModel.selectedPlaylistItems.collectAsState()

    if (activePlaylist != null) {
        androidx.activity.compose.BackHandler { activePlaylist = null }
        val pl = activePlaylist!!
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { activePlaylist = null }) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = TextPrimary)
                }
                Column(Modifier.weight(1f)) {
                    Text(pl.name, style = MaterialTheme.typography.headlineSmall, color = TextPrimary)
                    Text("${playlistItems.size} items", style = MaterialTheme.typography.labelMedium, color = accent)
                }
                if (playlistItems.isNotEmpty()) {
                    Button(
                        onClick = {
                            onPlayUris(
                                playlistItems.map { Uri.parse(it.mediaUri) },
                                playlistItems.map { it.title },
                                0
                            )
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = onAccent)
                    ) {
                        Icon(Icons.Rounded.PlayArrow, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Play All", fontWeight = FontWeight.Bold)
                    }
                }
            }

            if (playlistItems.isEmpty()) {
                NamiEmptyState(
                    icon = Icons.AutoMirrored.Rounded.PlaylistPlay,
                    title = "Playlist is Empty",
                    subtitle = "Tap the menu icon on any video in your library to add it to \"${pl.name}\"."
                )
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 120.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    itemsIndexed(playlistItems, key = { _, item -> item.id }) { idx, item ->
                        Surface(
                            onClick = {
                                onPlayUris(
                                    playlistItems.map { Uri.parse(it.mediaUri) },
                                    playlistItems.map { it.title },
                                    idx
                                )
                            },
                            shape = RoundedCornerShape(14.dp),
                            color = OledCard,
                            border = BorderStroke(0.8.dp, OledBorder)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(item.title, color = TextPrimary, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text("${item.subtitleOrArtist} • ${MediaFormatters.formatDuration(item.durationMs)}", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                                }
                                IconButton(onClick = { libraryViewModel.removePlaylistItem(item.id) }) {
                                    Icon(Icons.Rounded.DeleteOutline, "Remove", tint = NamiCoral)
                                }
                            }
                        }
                    }
                }
            }
        }
        return
    }

    Column(modifier = Modifier.fillMaxSize()) {
        NamiBrandHeader(
            title = "Playlists",
            subtitle = "Collections, Favorites & History",
            actions = {
                IconButton(onClick = { showCreateDialog = true }) {
                    Icon(Icons.Rounded.Add, "New Playlist", tint = accent)
                }
            }
        )

        TabRow(
            selectedTabIndex = selectedTab,
            containerColor = Color.Transparent,
            contentColor = accent,
            modifier = Modifier.padding(horizontal = 16.dp)
        ) {
            listOf("Playlists", "Favorites", "History").forEachIndexed { idx, label ->
                Tab(selected = selectedTab == idx, onClick = { selectedTab = idx }, text = { Text(label, fontWeight = FontWeight.SemiBold) })
            }
        }

        when (selectedTab) {
            0 -> {
                if (uiState.playlists.isEmpty()) {
                    NamiEmptyState(
                        icon = Icons.AutoMirrored.Rounded.PlaylistPlay,
                        title = "No Playlists Yet",
                        subtitle = "Create custom playlists to organize movies, anime episodes, study lectures, or music mixes.",
                        actionLabel = "Create Playlist",
                        onAction = { showCreateDialog = true }
                    )
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 120.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(uiState.playlists, key = { it.id }) { pl ->
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .clickable {
                                        activePlaylist = pl
                                        libraryViewModel.loadPlaylistItems(pl.id)
                                    },
                                color = OledCard,
                                border = BorderStroke(0.8.dp, OledBorder),
                                shape = RoundedCornerShape(16.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(46.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(accent.copy(alpha = 0.15f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.AutoMirrored.Rounded.PlaylistPlay, null, tint = accent)
                                    }
                                    Spacer(Modifier.width(12.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(pl.name, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                        Text(if (pl.isMusicPlaylist) "Music Playlist" else "Video Playlist", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                                    }
                                    IconButton(onClick = { libraryViewModel.deletePlaylist(pl.id) }) {
                                        Icon(Icons.Rounded.DeleteOutline, "Delete", tint = TextSecondary)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            1 -> {
                if (uiState.favorites.isEmpty()) {
                    NamiEmptyState(
                        icon = Icons.Rounded.Favorite,
                        title = "No Favorite Videos",
                        subtitle = "Mark videos as Favorite from the library menu to access them instantly here."
                    )
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 120.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        itemsIndexed(uiState.favorites, key = { _, v -> "fav_${v.id}" }) { idx, video ->
                            VideoListRowCard(
                                video = video,
                                onClick = { onPlayVideos(uiState.favorites, idx) },
                                onMenuClick = { libraryViewModel.toggleFavorite(video) }
                            )
                        }
                    }
                }
            }

            2 -> {
                if (uiState.watchHistory.isEmpty()) {
                    NamiEmptyState(
                        icon = Icons.Rounded.History,
                        title = "No Watch History",
                        subtitle = "Videos you play automatically track resume progress here."
                    )
                } else {
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.End
                        ) {
                            TextButton(onClick = { libraryViewModel.clearWatchHistory() }) {
                                Text("Clear History", color = NamiCoral)
                            }
                        }
                        LazyColumn(
                            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 120.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(uiState.watchHistory, key = { it.mediaUri }) { entry ->
                                Surface(
                                    onClick = {
                                        onPlayUris(listOf(Uri.parse(entry.mediaUri)), listOf(entry.title), 0)
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    color = OledCard,
                                    border = BorderStroke(0.8.dp, OledBorder)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(Modifier.weight(1f)) {
                                            Text(entry.title, color = TextPrimary, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Spacer(Modifier.height(2.dp))
                                            Text(
                                                text = "Watched ${MediaFormatters.formatDuration(entry.positionMs)} / ${MediaFormatters.formatDuration(entry.durationMs)}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = accentSoft
                                            )
                                        }
                                        Icon(Icons.Rounded.PlayArrow, "Resume", tint = accent)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        var name by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            containerColor = OledSurface,
            title = { Text("Create New Playlist", color = TextPrimary) },
            text = {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Playlist Name") }, singleLine = true)
            },
            confirmButton = {
                TextButton(onClick = {
                    if (name.isNotBlank()) libraryViewModel.createPlaylist(name)
                    showCreateDialog = false
                }) { Text("Create", color = accent, fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { showCreateDialog = false }) { Text("Cancel") } }
        )
    }
}

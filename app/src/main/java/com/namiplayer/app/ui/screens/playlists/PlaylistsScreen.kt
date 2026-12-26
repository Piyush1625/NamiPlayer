package com.namiplayer.app.ui.screens.playlists

import android.net.Uri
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.namiplayer.app.data.local.PlaylistEntity
import com.namiplayer.app.data.model.MediaFormatters
import com.namiplayer.app.data.model.VideoItem
import com.namiplayer.app.ui.components.NamiEmptyState
import com.namiplayer.app.ui.components.NamiUnderlineTabs
import com.namiplayer.app.ui.components.VideoListRowCard
import com.namiplayer.app.ui.theme.NamiCoral
import com.namiplayer.app.ui.theme.OledSurface
import com.namiplayer.app.ui.theme.TextPrimary
import com.namiplayer.app.viewmodel.LibraryUiState
import com.namiplayer.app.viewmodel.LibraryViewModel

@Composable
fun PlaylistsScreen(
    uiState: LibraryUiState,
    libraryViewModel: LibraryViewModel,
    onPlayVideos: (List<VideoItem>, Int) -> Unit,
    onPlayUris: (List<Uri>, List<String>, Int) -> Unit,
    onBack: (() -> Unit)? = null
) {
    val accent = MaterialTheme.colorScheme.primary
    val onBg = MaterialTheme.colorScheme.onBackground
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val hairline = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)

    var selectedTab by remember { mutableIntStateOf(0) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var activePlaylist by remember { mutableStateOf<PlaylistEntity?>(null) }
    val playlistItems by libraryViewModel.selectedPlaylistItems.collectAsState()

    if (activePlaylist != null) {
        androidx.activity.compose.BackHandler { activePlaylist = null }
        val pl = activePlaylist!!
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 6.dp, end = 12.dp, top = 8.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                IconButton(onClick = { activePlaylist = null }, modifier = Modifier.size(36.dp)) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = onBg)
                }
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = pl.name,
                        color = onBg,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Text(
                        text = "${playlistItems.size}",
                        color = muted,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(bottom = 2.dp)
                    )
                }
                if (playlistItems.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(accent.copy(alpha = 0.16f))
                            .clickable {
                                onPlayUris(
                                    playlistItems.map { Uri.parse(it.mediaUri) },
                                    playlistItems.map { it.title },
                                    0
                                )
                            }
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(Icons.Rounded.PlayArrow, null, tint = accent, modifier = Modifier.size(16.dp))
                        Text("Play all", color = accent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
            HorizontalDivider(thickness = 0.5.dp, color = hairline)

            if (playlistItems.isEmpty()) {
                NamiEmptyState(
                    icon = Icons.AutoMirrored.Rounded.PlaylistPlay,
                    title = "Playlist is Empty",
                    subtitle = "Tap the menu icon on any video in your library to add it to \"${pl.name}\"."
                )
            } else {
                LazyColumn(contentPadding = PaddingValues(top = 2.dp, bottom = 108.dp)) {
                    itemsIndexed(playlistItems, key = { _, item -> item.id }) { idx, item ->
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
                                    onPlayUris(
                                        playlistItems.map { Uri.parse(it.mediaUri) },
                                        playlistItems.map { it.title },
                                        idx
                                    )
                                }
                                .padding(start = 16.dp, end = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant)
                                    .border(0.6.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f), RoundedCornerShape(8.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Rounded.PlayArrow, null, tint = accent, modifier = Modifier.size(20.dp))
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(item.title, color = onBg, fontSize = 13.5.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Spacer(Modifier.height(1.dp))
                                Text(
                                    text = "${item.subtitleOrArtist} · ${MediaFormatters.formatDuration(item.durationMs)}",
                                    color = muted,
                                    fontSize = 11.5.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .clickable { libraryViewModel.removePlaylistItem(item.id) },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Rounded.DeleteOutline, "Remove", tint = NamiCoral, modifier = Modifier.size(17.dp))
                            }
                        }
                    }
                }
            }
        }
        return
    }

    val activeCount = when (selectedTab) {
        0 -> "${uiState.playlists.size}"
        1 -> "${uiState.favorites.size}"
        else -> "${uiState.watchHistory.size}"
    }
    val activeTitle = when (selectedTab) {
        1 -> "Favorites"
        2 -> "History"
        else -> "Playlists"
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Nami Music-Style Compact Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = if (onBack != null) 6.dp else 16.dp, end = 6.dp, top = 8.dp, bottom = 5.dp),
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
                    text = activeTitle,
                    color = onBg,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.3).sp
                )
                Text(
                    text = activeCount,
                    color = muted,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(bottom = 2.dp)
                )
            }
            IconButton(onClick = { showCreateDialog = true }, modifier = Modifier.size(34.dp)) {
                Icon(Icons.Rounded.Add, "New Playlist", tint = accent, modifier = Modifier.size(21.dp))
            }
        }

        // Signature Nami Music Slim Underline Tabs
        NamiUnderlineTabs(
            options = listOf("Playlists", "Favorites", "History"),
            selectedIndex = selectedTab,
            onSelected = { selectedTab = it },
            accent = accent
        )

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
                    LazyColumn(contentPadding = PaddingValues(top = 2.dp, bottom = 108.dp)) {
                        items(uiState.playlists, key = { it.id }) { pl ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(60.dp)
                                    .drawBehind {
                                        drawLine(
                                            color = hairline,
                                            start = Offset(72.dp.toPx(), size.height - 0.5f),
                                            end = Offset(size.width - 16.dp.toPx(), size.height - 0.5f),
                                            strokeWidth = 0.8f
                                        )
                                    }
                                    .clickable {
                                        activePlaylist = pl
                                        libraryViewModel.loadPlaylistItems(pl.id)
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
                                    Icon(Icons.AutoMirrored.Rounded.PlaylistPlay, null, tint = accent, modifier = Modifier.size(22.dp))
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(pl.name, color = onBg, fontSize = 14.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Spacer(Modifier.height(1.dp))
                                    Text(
                                        text = if (pl.isMusicPlaylist) "Music Playlist" else "Video Playlist",
                                        color = muted,
                                        fontSize = 11.5.sp
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .size(30.dp)
                                        .clip(CircleShape)
                                        .clickable { libraryViewModel.deletePlaylist(pl.id) },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Rounded.DeleteOutline, "Delete", tint = muted, modifier = Modifier.size(17.dp))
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
                    LazyColumn(contentPadding = PaddingValues(top = 2.dp, bottom = 108.dp)) {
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
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 16.dp, end = 10.dp, top = 4.dp, bottom = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Recently Watched", color = muted, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable { libraryViewModel.clearWatchHistory() }
                                    .padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Clear History", color = NamiCoral, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                        HorizontalDivider(thickness = 0.5.dp, color = hairline)
                        LazyColumn(contentPadding = PaddingValues(top = 2.dp, bottom = 108.dp)) {
                            items(uiState.watchHistory, key = { it.mediaUri }) { entry ->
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
                                            onPlayUris(listOf(Uri.parse(entry.mediaUri)), listOf(entry.title), 0)
                                        }
                                        .padding(start = 16.dp, end = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(40.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(MaterialTheme.colorScheme.surfaceVariant)
                                            .border(0.6.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f), RoundedCornerShape(8.dp)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Rounded.History, null, tint = accent, modifier = Modifier.size(19.dp))
                                    }
                                    Spacer(Modifier.width(12.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(entry.title, color = onBg, fontSize = 13.5.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Spacer(Modifier.height(1.dp))
                                        Text(
                                            text = "${MediaFormatters.formatDuration(entry.positionMs)} / ${MediaFormatters.formatDuration(entry.durationMs)}",
                                            color = accent,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Medium
                                        )
                                    }
                                    Icon(Icons.Rounded.PlayArrow, "Resume", tint = muted, modifier = Modifier.size(19.dp))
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
            title = { Text("Create New Playlist", color = TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold) },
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

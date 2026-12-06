package com.namiplayer.app.ui.screens.folders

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
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.request.videoFrameMillis
import com.namiplayer.app.data.model.FolderItem
import com.namiplayer.app.data.model.MediaFormatters
import com.namiplayer.app.data.model.VideoItem
import com.namiplayer.app.ui.components.NamiAdaptiveSheet
import com.namiplayer.app.ui.components.NamiBrandHeader
import com.namiplayer.app.ui.components.NamiEmptyState
import com.namiplayer.app.ui.components.VideoListRowCard
import com.namiplayer.app.ui.theme.OledBorder
import com.namiplayer.app.ui.theme.OledCard
import com.namiplayer.app.ui.theme.OledElevated
import com.namiplayer.app.ui.theme.TextPrimary
import com.namiplayer.app.ui.theme.TextSecondary
import com.namiplayer.app.viewmodel.LibraryUiState
import com.namiplayer.app.viewmodel.LibraryViewModel

@Composable
fun FoldersScreen(
    uiState: LibraryUiState,
    libraryViewModel: LibraryViewModel,
    onPlayVideos: (List<VideoItem>, Int) -> Unit
) {
    val accent = MaterialTheme.colorScheme.primary
    val accentSoft = MaterialTheme.colorScheme.secondary
    var activeFolder by remember { mutableStateOf<FolderItem?>(null) }
    var showHiddenManager by remember { mutableStateOf(false) }

    if (activeFolder != null) {
        val folder = activeFolder!!
        val folderVideos = uiState.videos.filter { it.bucketId == folder.bucketId }
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { activeFolder = null }) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = TextPrimary)
                }
                Column(Modifier.weight(1f)) {
                    Text(folder.name, style = MaterialTheme.typography.headlineSmall, color = TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("${folderVideos.size} videos • ${folder.path}", style = MaterialTheme.typography.labelMedium, color = accent, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            LazyColumn(
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 120.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                itemsIndexed(folderVideos, key = { _, v -> v.id }) { idx, video ->
                    VideoListRowCard(
                        video = video,
                        onClick = { onPlayVideos(folderVideos, idx) },
                        onMenuClick = { libraryViewModel.inspectVideo(video) }
                    )
                }
            }
        }
        return
    }

    Column(modifier = Modifier.fillMaxSize()) {
        NamiBrandHeader(
            title = "Folders",
            subtitle = "${uiState.folders.size} directories scanned",
            actions = {
                if (uiState.hiddenFolders.isNotEmpty()) {
                    TextButton(onClick = { showHiddenManager = true }) {
                        Icon(Icons.Rounded.VisibilityOff, null, tint = accent, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Hidden (${uiState.hiddenFolders.size})", color = accent)
                    }
                }
            }
        )

        if (uiState.folders.isEmpty()) {
            NamiEmptyState(
                icon = Icons.Rounded.Folder,
                title = "No Video Folders Found",
                subtitle = "Videos stored on your device or SD card are automatically grouped into folders here."
            )
        } else {
            LazyColumn(
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 120.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(uiState.folders, key = { it.bucketId }) { folder ->
                    FolderCard(
                        folder = folder,
                        onClick = { activeFolder = folder },
                        onHide = { libraryViewModel.hideFolder(folder) }
                    )
                }
            }
        }
    }

    if (showHiddenManager) {
        NamiAdaptiveSheet(
            title = "Hidden Folders",
            subtitle = "Tap Unhide to restore folder visibility",
            onDismiss = { showHiddenManager = false }
        ) { _ ->
            uiState.hiddenFolders.forEach { hidden ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = OledCard,
                    border = BorderStroke(0.8.dp, OledBorder)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(hidden.folderName, color = TextPrimary, fontWeight = FontWeight.Medium)
                        TextButton(onClick = { libraryViewModel.unhideFolder(hidden.bucketId) }) {
                            Icon(Icons.Rounded.Visibility, null, tint = accentSoft, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Unhide", color = accentSoft)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FolderCard(
    folder: FolderItem,
    onClick: () -> Unit,
    onHide: () -> Unit
) {
    val context = LocalContext.current
    val accent = MaterialTheme.colorScheme.primary
    val accentSoft = MaterialTheme.colorScheme.secondary
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
        color = OledCard,
        border = BorderStroke(0.8.dp, OledBorder),
        shape = RoundedCornerShape(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(width = 76.dp, height = 56.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(OledElevated),
                contentAlignment = Alignment.Center
            ) {
                if (folder.latestThumbnailUri != null) {
                    AsyncImage(
                        model = ImageRequest.Builder(context)
                            .data(folder.latestThumbnailUri)
                            .videoFrameMillis(1000)
                            .crossfade(true)
                            .build(),
                        contentDescription = folder.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(Icons.Rounded.Folder, null, tint = accent, modifier = Modifier.size(28.dp))
                }
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = folder.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (folder.newVideoCount > 0) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(99.dp))
                                .background(accent.copy(alpha = 0.2f))
                                .padding(horizontal = 7.dp, vertical = 2.dp)
                        ) {
                            Text("${folder.newVideoCount} NEW", color = accentSoft, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                Spacer(Modifier.height(3.dp))
                Text(
                    text = "${folder.videoCount} videos • ${MediaFormatters.formatFileSize(folder.totalSizeBytes)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
                Text(
                    text = folder.path,
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary.copy(alpha = 0.7f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(onClick = onHide) {
                Icon(Icons.Rounded.VisibilityOff, "Hide Folder", tint = TextSecondary, modifier = Modifier.size(20.dp))
            }
        }
    }
}

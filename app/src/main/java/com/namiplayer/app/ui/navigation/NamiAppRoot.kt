package com.namiplayer.app.ui.navigation

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.view.LayoutInflater
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Dns
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.SmartDisplay
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.SmartDisplay
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.namiplayer.app.R
import com.namiplayer.app.data.model.VideoItem
import com.namiplayer.app.player.NamiPlaybackService
import com.namiplayer.app.ui.screens.music.MusicScreen
import com.namiplayer.app.ui.screens.music.NowPlayingMusicSheet
import com.namiplayer.app.ui.screens.network.NetworkScreen
import com.namiplayer.app.ui.screens.player.PlayerActivity
import com.namiplayer.app.ui.screens.playlists.PlaylistsScreen
import com.namiplayer.app.ui.screens.settings.SettingsScreen
import com.namiplayer.app.ui.screens.vault.PrivateVaultScreen
import com.namiplayer.app.ui.screens.videos.VideosScreen
import com.namiplayer.app.ui.theme.OledSurface
import com.namiplayer.app.ui.theme.TextPrimary
import com.namiplayer.app.ui.theme.TextSecondary
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Surface
import androidx.compose.ui.input.pointer.pointerInput
import com.namiplayer.app.viewmodel.LibraryViewModel
import com.namiplayer.app.viewmodel.MusicViewModel
import com.namiplayer.app.viewmodel.NetworkViewModel
import com.namiplayer.app.viewmodel.SettingsViewModel
import com.namiplayer.app.viewmodel.VaultViewModel
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

private enum class MainTab(
    val label: String,
    val filledIcon: ImageVector,
    val outlinedIcon: ImageVector
) {
    VIDEO("Video", Icons.Rounded.SmartDisplay, Icons.Outlined.SmartDisplay),
    MUSIC("Music", Icons.Rounded.LibraryMusic, Icons.Outlined.LibraryMusic),
    NETWORK("Network", Icons.Rounded.Dns, Icons.Outlined.Dns),
    SETTINGS("Settings", Icons.Rounded.Settings, Icons.Outlined.Settings)
}

private enum class SubOverlay { NONE, VAULT, PLAYLISTS, NETWORK }

@Composable
fun NamiAppRoot(
    libraryViewModel: LibraryViewModel,
    musicViewModel: MusicViewModel,
    networkViewModel: NetworkViewModel,
    vaultViewModel: VaultViewModel,
    settingsViewModel: SettingsViewModel
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val accent = MaterialTheme.colorScheme.primary

    val settings by settingsViewModel.settings.collectAsState()
    val backupMessage by settingsViewModel.backupMessage.collectAsState()

    var currentTab by remember { mutableStateOf(MainTab.VIDEO) }
    var activeOverlay by remember { mutableStateOf(SubOverlay.NONE) }
    var showNowPlayingSheet by remember { mutableStateOf(false) }
    var skippedOnboarding by remember { mutableStateOf(false) }

    BackHandler(enabled = showNowPlayingSheet || activeOverlay != SubOverlay.NONE || currentTab != MainTab.VIDEO) {
        when {
            showNowPlayingSheet -> showNowPlayingSheet = false
            activeOverlay != SubOverlay.NONE -> activeOverlay = SubOverlay.NONE
            currentTab != MainTab.VIDEO -> currentTab = MainTab.VIDEO
        }
    }

    val snackbarHostState = remember { SnackbarHostState() }
    AuxiliarySnackbarObservers(
        libraryViewModel = libraryViewModel,
        networkViewModel = networkViewModel,
        vaultViewModel = vaultViewModel,
        musicViewModel = musicViewModel,
        snackbarHostState = snackbarHostState
    )

    val runtimeMediaPermissions = remember {
        buildList {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                add(Manifest.permission.READ_MEDIA_VIDEO)
                add(Manifest.permission.READ_MEDIA_AUDIO)
                add(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                add(Manifest.permission.READ_EXTERNAL_STORAGE)
                if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.Q) {
                    add(Manifest.permission.WRITE_EXTERNAL_STORAGE)
                }
            }
        }.toTypedArray()
    }

    fun checkMediaGranted(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_VIDEO) == PackageManager.PERMISSION_GRANTED ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_AUDIO) == PackageManager.PERMISSION_GRANTED
        } else {
            ContextCompat.checkSelfPermission(context, Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED
        }
    }

    var mediaGranted by remember { mutableStateOf(checkMediaGranted()) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        mediaGranted = checkMediaGranted()
        if (mediaGranted) {
            libraryViewModel.refreshLibrary()
            musicViewModel.refreshMusic()
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val prevMedia = mediaGranted
                mediaGranted = checkMediaGranted()
                if (mediaGranted && !prevMedia) {
                    libraryViewModel.refreshLibrary()
                    musicViewModel.refreshMusic()
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(settings.showMusicTab) {
        if (!settings.showMusicTab && currentTab == MainTab.MUSIC) currentTab = MainTab.VIDEO
    }

    LaunchedEffect(backupMessage) {
        backupMessage?.let { snackbarHostState.showSnackbar(it); settingsViewModel.consumeBackupMessage() }
    }

    fun launchVideos(videos: List<VideoItem>, startIdx: Int) {
        if (videos.isEmpty()) return
        context.startActivity(
            PlayerActivity.createIntent(
                context = context,
                uris = videos.map { it.uri },
                titles = videos.map { it.displayName },
                paths = videos.map { it.filePath },
                startIndex = startIdx
            )
        )
    }

    fun launchUris(uris: List<Uri>, titles: List<String>, startIdx: Int = 0) {
        if (uris.isEmpty()) return
        context.startActivity(PlayerActivity.createIntent(context, uris, titles, startIndex = startIdx))
    }

    fun expandMiniVideoToFullscreen() {
        val payload = musicViewModel.consumeVideoForFullscreenExpand() ?: return
        context.startActivity(
            PlayerActivity.createIntent(
                context = context,
                uris = payload.uris,
                titles = payload.titles,
                paths = payload.paths,
                startIndex = payload.startIndex,
                startPositionMs = payload.positionMs
            )
        )
    }

    // Play Store Compliant Media Permission Onboarding
    if (!mediaGranted && !skippedOnboarding) {
        MediaPermissionOnboardingScreen(
            onAllowAccess = { permissionLauncher.launch(runtimeMediaPermissions) },
            onSkip = { skippedOnboarding = true }
        )
        return
    }

    // Sub-Overlays
    when (activeOverlay) {
        SubOverlay.VAULT -> {
            Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).statusBarsPadding().navigationBarsPadding()) {
                PrivateVaultScreen(
                    vaultViewModel = vaultViewModel,
                    onPlayPrivateVideo = { uri, title -> launchUris(listOf(uri), listOf(title), 0) },
                    onClose = { activeOverlay = SubOverlay.NONE }
                )
            }
            return
        }
        SubOverlay.PLAYLISTS -> {
            val playlistLibraryState by libraryViewModel.uiState.collectAsState()
            Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).statusBarsPadding().navigationBarsPadding()) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { activeOverlay = SubOverlay.NONE }) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = MaterialTheme.colorScheme.onBackground)
                    }
                    Text("Playlists & History", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onBackground, fontWeight = FontWeight.SemiBold)
                }
                Box(Modifier.weight(1f)) {
                    PlaylistsScreen(
                        uiState = playlistLibraryState,
                        libraryViewModel = libraryViewModel,
                        onPlayVideos = { list, idx -> launchVideos(list, idx) },
                        onPlayUris = { uris, titles, idx -> launchUris(uris, titles, idx) }
                    )
                }
            }
            return
        }
        SubOverlay.NETWORK -> {
            Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).statusBarsPadding().navigationBarsPadding()) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { activeOverlay = SubOverlay.NONE }) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = MaterialTheme.colorScheme.onBackground)
                    }
                    Text("Network & Wi-Fi Transfer", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onBackground, fontWeight = FontWeight.SemiBold)
                }
                Box(Modifier.weight(1f)) {
                    NetworkScreen(
                        networkViewModel = networkViewModel,
                        onPlayStream = { uri, title, user, pass, headers ->
                            context.startActivity(
                                PlayerActivity.createIntent(
                                    context = context,
                                    uris = listOf(uri),
                                    titles = listOf(title),
                                    startIndex = 0,
                                    authUser = user,
                                    authPass = pass,
                                    customHeaders = headers
                                )
                            )
                        }
                    )
                }
            }
            return
        }
        SubOverlay.NONE -> Unit
    }

    val visibleTabs = remember(settings.showMusicTab, settings.showNetworkTab) {
        buildList {
            add(MainTab.VIDEO)
            if (settings.showMusicTab) add(MainTab.MUSIC)
            if (settings.showNetworkTab) add(MainTab.NETWORK)
            add(MainTab.SETTINGS)
        }
    }

    LaunchedEffect(visibleTabs) {
        if (currentTab !in visibleTabs) {
            currentTab = MainTab.VIDEO
        }
    }

    val barContainerColor = if (currentTab == MainTab.MUSIC) Color(0xFF0A0A0C) else MaterialTheme.colorScheme.surface
    val barActiveContent = if (currentTab == MainTab.MUSIC) Color.White else MaterialTheme.colorScheme.onSurface

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            containerColor = if (currentTab == MainTab.MUSIC) Color.Black else MaterialTheme.colorScheme.background,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(barContainerColor)
                        .navigationBarsPadding()
                ) {
                    // Sleek Floating OLED Mini-Player Bar (Live Video or Music with swipe-to-skip & swipe-up)
                    NamiMiniPlayerBar(
                        musicViewModel = musicViewModel,
                        accent = accent,
                        onExpandMusic = { showNowPlayingSheet = true },
                        onExpandVideo = { expandMiniVideoToFullscreen() }
                    )

                    // Minimal Clean Bottom Navigation (Video | Music | Network | Settings)
                    HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 6.dp, horizontal = 4.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        visibleTabs.forEach { tab ->
                            val selected = currentTab == tab
                            val iconTint by animateColorAsState(
                                targetValue = if (selected) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                                label = "nav_icon_tint"
                            )
                            val labelTint by animateColorAsState(
                                targetValue = if (selected) barActiveContent else MaterialTheme.colorScheme.onSurfaceVariant,
                                label = "nav_label_tint"
                            )
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable {
                                        if (currentTab != tab && settings.hapticFeedbackEnabled) {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        }
                                        currentTab = tab
                                    }
                                    .padding(vertical = 3.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(
                                    imageVector = if (selected) tab.filledIcon else tab.outlinedIcon,
                                    contentDescription = tab.label,
                                    tint = iconTint,
                                    modifier = Modifier.size(21.dp)
                                )
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = tab.label,
                                    fontSize = 10.sp,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                    color = labelTint,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        ) { innerPadding ->
            Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                when (currentTab) {
                    MainTab.VIDEO -> VideosScreen(
                        settings = settings,
                        libraryViewModel = libraryViewModel,
                        onPlayVideos = { list, idx -> launchVideos(list, idx) },
                        onPlayExternalUri = { uri, title -> launchUris(listOf(uri), listOf(title), 0) },
                        onPlayInBackground = { video ->
                            musicViewModel.playBackgroundVideo(video.uri, video.title, video.filePath, video.watchedPositionMs)
                            libraryViewModel.showMessage("Playing \"${video.title}\" in Mini-Player")
                        },
                        onAudioExtracted = { musicViewModel.refreshMusic() },
                        onOpenVault = { activeOverlay = SubOverlay.VAULT },
                        onOpenPlaylists = { activeOverlay = SubOverlay.PLAYLISTS },
                        onOpenNetwork = {
                            if (settings.showNetworkTab) currentTab = MainTab.NETWORK
                            else activeOverlay = SubOverlay.NETWORK
                        }
                    )
                    MainTab.MUSIC -> MusicScreen(
                        musicViewModel = musicViewModel,
                        onOpenNowPlaying = { showNowPlayingSheet = true }
                    )
                    MainTab.NETWORK -> NetworkScreen(
                        networkViewModel = networkViewModel,
                        onPlayStream = { uri, title, user, pass, headers ->
                            context.startActivity(
                                PlayerActivity.createIntent(
                                    context = context,
                                    uris = listOf(uri),
                                    titles = listOf(title),
                                    startIndex = 0,
                                    authUser = user,
                                    authPass = pass,
                                    customHeaders = headers
                                )
                            )
                        }
                    )
                    MainTab.SETTINGS -> SettingsScreen(
                        settingsViewModel = settingsViewModel,
                        libraryViewModel = libraryViewModel
                    )
                }
            }
        }

        // In-Window Full-Screen Now Playing Overlay (receives real WindowInsets.navigationBars + 120fps swipe-down!)
        AnimatedVisibility(
            visible = showNowPlayingSheet,
            enter = slideInVertically(
                initialOffsetY = { it },
                animationSpec = spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = Spring.DampingRatioNoBouncy)
            ) + fadeIn(),
            exit = slideOutVertically(
                targetOffsetY = { it },
                animationSpec = spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = Spring.DampingRatioNoBouncy)
            ) + fadeOut()
        ) {
            val nowPlaying by musicViewModel.nowPlayingState.collectAsState()
            NowPlayingMusicSheet(
                state = nowPlaying,
                musicViewModel = musicViewModel,
                onDismiss = { showNowPlayingSheet = false }
            )
        }
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun NamiMiniPlayerBar(
    musicViewModel: MusicViewModel,
    accent: Color,
    onExpandMusic: () -> Unit,
    onExpandVideo: () -> Unit
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val nowPlaying by musicViewModel.nowPlayingState.collectAsState()
    if (!nowPlaying.hasActiveTrack) return

    if (nowPlaying.isVideoPlayback) {
        val liveServicePlayer = NamiPlaybackService.activePlayer
        androidx.compose.material3.Surface(
            shape = RoundedCornerShape(14.dp),
            color = Color(0xFF141519),
            border = androidx.compose.foundation.BorderStroke(0.6.dp, Color.White.copy(alpha = 0.10f)),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 5.dp)
                .clip(RoundedCornerShape(14.dp))
                .clickable(onClick = onExpandVideo)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 8.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .width(98.dp)
                            .height(55.dp)
                            .clip(RoundedCornerShape(9.dp))
                            .background(Color.Black),
                        contentAlignment = Alignment.Center
                    ) {
                        if (liveServicePlayer != null) {
                            AndroidView(
                                factory = { ctx ->
                                    (LayoutInflater.from(ctx).inflate(R.layout.view_nami_player_texture, null, false) as PlayerView).apply {
                                        useController = false
                                        resizeMode = AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                                        player = liveServicePlayer
                                    }
                                },
                                update = { pv ->
                                    if (pv.player !== liveServicePlayer) {
                                        pv.player = liveServicePlayer
                                    }
                                },
                                onRelease = { pv ->
                                    pv.player = null
                                },
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Icon(Icons.Rounded.SmartDisplay, null, tint = Color.White.copy(alpha = 0.7f), modifier = Modifier.size(20.dp))
                        }
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(4.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(Color(0xAA000000))
                                .padding(2.dp)
                        ) {
                            Icon(Icons.Rounded.OpenInFull, "Expand", tint = Color.White, modifier = Modifier.size(10.dp))
                        }
                    }
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = nowPlaying.currentTitle,
                            color = Color.White,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "Playing Video • Tap to expand",
                            color = TextSecondary,
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(androidx.compose.foundation.shape.CircleShape)
                            .background(Color.White)
                            .clickable { musicViewModel.togglePlayPause() },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (nowPlaying.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = "Play/Pause",
                            tint = Color.Black,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(Modifier.width(4.dp))
                    IconButton(onClick = { musicViewModel.nextTrack() }, modifier = Modifier.size(30.dp)) {
                        Icon(Icons.Rounded.SkipNext, "Next", tint = Color.White.copy(alpha = 0.85f), modifier = Modifier.size(19.dp))
                    }
                    IconButton(onClick = { musicViewModel.stopAndClear() }, modifier = Modifier.size(30.dp)) {
                        Icon(Icons.Rounded.Close, "Close", tint = TextSecondary, modifier = Modifier.size(17.dp))
                    }
                }
                MiniPlayerProgressBar(musicViewModel = musicViewModel, accent = accent)
            }
        }
        return
    }

    // SLEEK MODERN FLOATING OLED MUSIC MINI-BAR (Swipe Left/Right to skip, Swipe Up or Tap to expand!)
    val trackAlbumId = nowPlaying.currentTrack?.albumId ?: 0L
    val artworkRequest = remember(nowPlaying.currentArtworkUri, trackAlbumId) {
        nowPlaying.currentArtworkUri?.let { uri ->
            ImageRequest.Builder(context)
                .data(uri)
                .size(128, 128)
                .allowHardware(true)
                .crossfade(false)
                .apply {
                    if (trackAlbumId > 0L) {
                        memoryCacheKey("alb_$trackAlbumId")
                        setParameter(com.namiplayer.app.ui.components.MediaStoreThumbnailFetcher.PARAM_ALBUM_ID, trackAlbumId)
                    }
                }
                .build()
        }
    }

    var swipeDx by remember { mutableStateOf(0f) }
    var swipeDy by remember { mutableStateOf(0f) }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = Color(0xFF141519),
        border = BorderStroke(0.6.dp, Color.White.copy(alpha = 0.10f)),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 5.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onExpandMusic)
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragStart = { swipeDx = 0f; swipeDy = 0f },
                    onDrag = { _, dragAmount ->
                        swipeDx += dragAmount.x
                        swipeDy += dragAmount.y
                    },
                    onDragEnd = {
                        when {
                            swipeDy < -48f && kotlin.math.abs(swipeDy) > kotlin.math.abs(swipeDx) -> {
                                onExpandMusic()
                            }
                            swipeDx < -70f -> {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                musicViewModel.nextTrack()
                            }
                            swipeDx > 70f -> {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                musicViewModel.previousTrack()
                            }
                        }
                        swipeDx = 0f
                        swipeDy = 0f
                    },
                    onDragCancel = { swipeDx = 0f; swipeDy = 0f }
                )
            }
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 8.dp, end = 8.dp, top = 7.dp, bottom = 7.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(Color(0xFF1E1F25)),
                    contentAlignment = Alignment.Center
                ) {
                    if (artworkRequest != null) {
                        AsyncImage(
                            model = artworkRequest,
                            contentDescription = nowPlaying.currentTitle,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Icon(Icons.Rounded.MusicNote, null, tint = Color.White, modifier = Modifier.size(18.dp))
                    }
                }
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = nowPlaying.currentTitle,
                        color = Color.White,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(1.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Text(
                            text = nowPlaying.currentArtist,
                            color = TextSecondary,
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        nowPlaying.currentTrack?.qualityBadge?.let { badge ->
                            Text(
                                text = "· $badge",
                                color = accent.copy(alpha = 0.85f),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1
                            )
                        }
                    }
                }
                Spacer(Modifier.width(6.dp))
                IconButton(onClick = { musicViewModel.previousTrack() }, modifier = Modifier.size(30.dp)) {
                    Icon(Icons.Rounded.SkipPrevious, "Previous", tint = Color.White.copy(alpha = 0.78f), modifier = Modifier.size(19.dp))
                }
                Spacer(Modifier.width(2.dp))
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(Color.White)
                        .clickable { musicViewModel.togglePlayPause() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (nowPlaying.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = "Play/Pause",
                        tint = Color.Black,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(Modifier.width(2.dp))
                IconButton(onClick = { musicViewModel.nextTrack() }, modifier = Modifier.size(30.dp)) {
                    Icon(Icons.Rounded.SkipNext, "Next", tint = Color.White.copy(alpha = 0.85f), modifier = Modifier.size(19.dp))
                }
            }
            MiniPlayerProgressBar(musicViewModel = musicViewModel, accent = accent)
        }
    }
}

@Composable
private fun AuxiliarySnackbarObservers(
    libraryViewModel: LibraryViewModel,
    networkViewModel: NetworkViewModel,
    vaultViewModel: VaultViewModel,
    musicViewModel: MusicViewModel,
    snackbarHostState: SnackbarHostState
) {
    val libraryMsg by remember(libraryViewModel) {
        libraryViewModel.uiState.map { it.snackbarMessage }.distinctUntilChanged()
    }.collectAsState(initial = null)
    val networkState by networkViewModel.browserState.collectAsState()
    val vaultState by vaultViewModel.uiState.collectAsState()
    val nowPlaying by musicViewModel.nowPlayingState.collectAsState()
    LaunchedEffect(libraryMsg) {
        libraryMsg?.let { snackbarHostState.showSnackbar(it); libraryViewModel.consumeMessage() }
    }
    LaunchedEffect(networkState.statusMessage) {
        networkState.statusMessage?.let { snackbarHostState.showSnackbar(it); networkViewModel.consumeMessage() }
    }
    LaunchedEffect(vaultState.statusMessage) {
        vaultState.statusMessage?.let { snackbarHostState.showSnackbar(it); vaultViewModel.consumeMessage() }
    }
    LaunchedEffect(nowPlaying.statusMessage) {
        nowPlaying.statusMessage?.let { snackbarHostState.showSnackbar(it); musicViewModel.consumeStatusMessage() }
    }
}

@Composable
private fun MiniPlayerProgressBar(
    musicViewModel: MusicViewModel,
    accent: Color
) {
    val progress by musicViewModel.progress.collectAsState()
    val progFrac = if (progress.durationMs > 0L) {
        (progress.positionMs.toFloat() / progress.durationMs.toFloat()).coerceIn(0f, 1f)
    } else 0f
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(2.dp)
            .background(Color.White.copy(alpha = 0.08f))
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(progFrac)
                .height(2.dp)
                .background(
                    Brush.horizontalGradient(
                        listOf(accent.copy(alpha = 0.9f), Color.White.copy(alpha = 0.95f))
                    )
                )
        )
    }
}

/**
 * Clean Play-Store-Compliant Media Library Permission Screen using standard
 * READ_MEDIA_VIDEO & READ_MEDIA_AUDIO permissions (zero MANAGE_EXTERNAL_STORAGE).
 */
@Composable
private fun MediaPermissionOnboardingScreen(
    onAllowAccess: () -> Unit,
    onSkip: () -> Unit
) {
    val accent = MaterialTheme.colorScheme.primary
    var showWhyDialog by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier.size(104.dp),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Folder,
                contentDescription = null,
                tint = accent.copy(alpha = 0.85f),
                modifier = Modifier.size(92.dp)
            )
        }

        Spacer(Modifier.height(20.dp))

        Text(
            text = "Allow NamiPlayer to access your local videos and music library so you can browse folders, playlists, and offline lossless audio.",
            color = MaterialTheme.colorScheme.onBackground,
            fontSize = 15.5.sp,
            lineHeight = 23.sp,
            textAlign = TextAlign.Center
        )

        Spacer(Modifier.height(26.dp))

        Button(
            onClick = onAllowAccess,
            shape = RoundedCornerShape(10.dp),
            colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = Color.White),
            modifier = Modifier.fillMaxWidth(0.76f).height(48.dp)
        ) {
            Text("ALLOW MEDIA ACCESS", fontWeight = FontWeight.SemiBold, letterSpacing = 0.5.sp, fontSize = 14.sp)
        }

        Spacer(Modifier.height(14.dp))

        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .clickable { showWhyDialog = true }
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(Icons.Rounded.Info, null, tint = accent, modifier = Modifier.size(18.dp))
            Text("Privacy & offline guarantee", color = accent, fontSize = 13.5.sp, fontWeight = FontWeight.Medium)
        }

        Spacer(Modifier.height(20.dp))

        TextButton(onClick = onSkip) {
            Text("Skip for now", color = TextSecondary, fontSize = 12.5.sp)
        }
    }

    if (showWhyDialog) {
        AlertDialog(
            onDismissRequest = { showWhyDialog = false },
            containerColor = OledSurface,
            title = { Text("100% Offline & Private", color = TextPrimary) },
            text = {
                Text(
                    text = "NamiPlayer only reads your local video and audio files through Android's standard MediaStore permissions. Zero ads, zero analytics, and your media never leaves your device.",
                    color = TextSecondary,
                    fontSize = 13.5.sp,
                    lineHeight = 20.sp
                )
            },
            confirmButton = {
                TextButton(onClick = { showWhyDialog = false; onAllowAccess() }) {
                    Text("ALLOW ACCESS", color = accent, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = { TextButton(onClick = { showWhyDialog = false }) { Text("Close") } }
        )
    }
}

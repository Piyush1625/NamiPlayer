package com.namiplayer.app.ui.screens.player

import android.app.Activity
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.RenderEffect
import android.graphics.Typeface
import android.os.Build
import android.util.TypedValue
import android.view.LayoutInflater
import android.view.TextureView
import android.view.View
import coil.request.videoFramePercent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.ViewList
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.Audiotrack
import androidx.compose.material.icons.rounded.BatteryStd
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Brightness6
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.material.icons.rounded.ClosedCaption
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.FilterVintage
import androidx.compose.material.icons.rounded.Flip
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.NightlightRound
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.Rotate90DegreesCw
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.ViewCarousel
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.CaptionStyleCompat
import androidx.media3.ui.PlayerView
import com.namiplayer.app.R
import com.namiplayer.app.data.local.VideoBookmarkEntity
import com.namiplayer.app.data.model.AbRepeatState
import com.namiplayer.app.data.model.AspectRatioMode
import com.namiplayer.app.data.model.DecoderMode
import com.namiplayer.app.data.model.EpisodeMetadataParser
import com.namiplayer.app.data.model.LongPressAction
import com.namiplayer.app.data.model.MediaFormatters
import com.namiplayer.app.data.model.PlayerShortcutItem
import com.namiplayer.app.data.model.RepeatModeOption
import com.namiplayer.app.data.model.SubtitleCue
import com.namiplayer.app.data.model.SubtitleFontFamily
import com.namiplayer.app.data.model.SubtitleStyleConfig
import com.namiplayer.app.data.model.VideoColorConfig
import com.namiplayer.app.data.preferences.NamiSettings
import com.namiplayer.app.player.ChapterMarker
import com.namiplayer.app.player.NamiPlayerController
import com.namiplayer.app.player.PlayerUiState
import com.namiplayer.app.player.QueueEntry
import com.namiplayer.app.player.RefreshRateMatcher
import com.namiplayer.app.ui.components.EqualizerSheet
import com.namiplayer.app.ui.components.NamiAdaptiveSheet
import com.namiplayer.app.ui.theme.GlassHudBg
import com.namiplayer.app.ui.theme.GlassPillBg
import com.namiplayer.app.ui.theme.NamiAmber
import com.namiplayer.app.ui.theme.OledBorder
import com.namiplayer.app.ui.theme.OledCard
import com.namiplayer.app.ui.theme.PureBlack
import com.namiplayer.app.ui.theme.TextPrimary
import com.namiplayer.app.ui.theme.TextSecondary
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

private enum class ActivePlayerSheet {
    NONE,
    QUEUE,
    MORE_TOOLS,
    SPEED,
    LONG_PRESS_SPEED,
    SUBTITLES,
    AUDIO_DECODER,
    ASPECT,
    AB_REPEAT,
    SLEEP_TIMER,
    FILTERS,
    EQUALIZER,
    BOOKMARKS,
    CHAPTERS,
    SCENES,
    DLNA_CAST,
    CUT_CLIP,
    NETWORK_STREAM,
    VIDEO_INFO,
    TUTORIAL
}

private enum class GestureHudKind { NONE, BRIGHTNESS, VOLUME, SEEK }

@OptIn(UnstableApi::class)
@Composable
fun VideoPlayerScreen(
    controller: NamiPlayerController,
    player: ExoPlayer?,
    uiState: PlayerUiState,
    settings: NamiSettings,
    isInPipMode: Boolean,
    getBrightness: () -> Float,
    setBrightness: (Float) -> Unit,
    getVolumePercent: () -> Float,
    setVolumePercent: (Float) -> Unit,
    getBatteryPercent: () -> Int,
    onEnterPip: () -> Unit,
    onStartBackgroundPlay: () -> Unit,
    onToggleOrientation: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val accent = MaterialTheme.colorScheme.primary

    fun tickHaptic(heavy: Boolean = false) {
        if (!settings.hapticFeedbackEnabled) return
        haptic.performHapticFeedback(if (heavy) HapticFeedbackType.LongPress else HapticFeedbackType.TextHandleMove)
    }

    var showHud by remember { mutableStateOf(true) }
    var hudInteractionTick by remember { mutableLongStateOf(0L) }
    var shortcutsExpanded by remember { mutableStateOf(false) }
    var showSideDrawer by remember { mutableStateOf(false) }
    var activeSheet by remember { mutableStateOf(ActivePlayerSheet.NONE) }
    var viewportSize by remember { mutableStateOf(IntSize(1080, 1920)) }
    var activeSurfaceView by remember { mutableStateOf<View?>(null) }
    var lastAppliedSubStyle by remember { mutableStateOf<SubtitleStyleConfig?>(null) }
    var lastAppliedColorConfig by remember { mutableStateOf<VideoColorConfig?>(null) }
    var showRemainingTime by remember(settings.showRemainingTime) { mutableStateOf(settings.showRemainingTime) }
    var fineScrubLocked by remember { mutableStateOf(false) }
    val screenWidthDp = LocalConfiguration.current.screenWidthDp

    val displayMaxHz = remember(context) {
        (context as? Activity)?.let { RefreshRateMatcher.getMaxSupportedRefreshRate(it) } ?: 60f
    }

    // Android 11+ Seamless Display Refresh-Rate Matching (preserves 120Hz on 120Hz+ screens for exact integer multiples!)
    LaunchedEffect(activeSurfaceView, uiState.videoFrameRate, settings.autoRefreshRateMatch, settings.highRefreshRate120Hz, displayMaxHz) {
        val applied = RefreshRateMatcher.applyVideoFrameRate(
            videoView = activeSurfaceView,
            frameRate = uiState.videoFrameRate,
            enabled = settings.autoRefreshRateMatch,
            preferHighUiRefresh = settings.highRefreshRate120Hz,
            displayMaxHz = displayMaxHz
        )
        controller.onRefreshRateApplied(applied)
    }
    DisposableEffect(activeSurfaceView) {
        onDispose { RefreshRateMatcher.resetFrameRate(activeSurfaceView) }
    }

    val latestShowSideDrawer by rememberUpdatedState(showSideDrawer)
    var clockText by remember { mutableStateOf(SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())) }
    var batteryPct by remember { mutableIntStateOf(getBatteryPercent()) }
    LaunchedEffect(settings.showPlaybackClock, settings.showPlaybackBattery) {
        while (true) {
            clockText = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
            batteryPct = getBatteryPercent()
            delay(30_000L)
        }
    }

    var gestureHudKind by remember { mutableStateOf(GestureHudKind.NONE) }
    var gestureBrightness by remember { mutableFloatStateOf(0.5f) }
    var gestureVolumePct by remember { mutableFloatStateOf(50f) }
    var seekPreviewPosMs by remember { mutableLongStateOf(0L) }
    var seekDeltaMs by remember { mutableLongStateOf(0L) }
    var fineScrubLabel by remember { mutableStateOf<String?>(null) }
    var seekThumbBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var isScrubbingBar by remember { mutableStateOf(false) }

    var doubleTapText by remember { mutableStateOf<String?>(null) }
    var doubleTapIsRight by remember { mutableStateOf(true) }
    var showUnlockButton by remember { mutableStateOf(false) }

    val subtitlePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri -> if (uri != null) controller.loadExternalSubtitle(uri) }

    val secondarySubtitlePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri -> if (uri != null) controller.loadSecondarySubtitle(uri) }

    LaunchedEffect(showHud, hudInteractionTick, uiState.isPlaying, activeSheet, showSideDrawer, settings.keepControlsVisible, settings.controlsTimeoutSeconds, isScrubbingBar) {
        if (showHud && uiState.isPlaying && activeSheet == ActivePlayerSheet.NONE && !showSideDrawer && !settings.keepControlsVisible && !isScrubbingBar) {
            delay(settings.controlsTimeoutSeconds * 1000L)
            showHud = false
            shortcutsExpanded = false
        }
    }

    LaunchedEffect(showUnlockButton) {
        if (showUnlockButton) {
            delay(3000L)
            showUnlockButton = false
        }
    }

    fun pokeHud() {
        hudInteractionTick++
        showHud = true
    }

    val targetAspectRatio: Float? = when (uiState.aspectRatioMode) {
        AspectRatioMode.RATIO_16_9 -> 16f / 9f
        AspectRatioMode.RATIO_4_3 -> 4f / 3f
        AspectRatioMode.RATIO_21_9 -> 21f / 9f
        else -> null
    }

    val parsedEpisodeTag = remember(uiState.title) { EpisodeMetadataParser.extractBadge(uiState.title) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(PureBlack)
            .onSizeChanged { viewportSize = it }
    ) {
        // 1. Zero-Copy Hardware SurfaceView (swaps to TextureView only when Mirror/Rotate/Filters active)
        val useTexture = uiState.needsTextureView
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    alpha = if (uiState.isVideoDisplayOn) 1f else 0f
                    scaleX = uiState.zoomScale * if (uiState.isMirrored) -1f else 1f
                    scaleY = uiState.zoomScale
                    translationX = uiState.panX
                    translationY = uiState.panY
                    rotationZ = uiState.rotationDegrees.toFloat()
                },
            contentAlignment = Alignment.Center
        ) {
            val surfaceModifier = if (targetAspectRatio != null) {
                Modifier.fillMaxWidth().aspectRatio(targetAspectRatio)
            } else Modifier.fillMaxSize()

            key(useTexture) {
                AndroidView(
                    modifier = surfaceModifier,
                    factory = { ctx ->
                        val layoutRes = if (useTexture) R.layout.view_nami_player_texture else R.layout.view_nami_player
                        lastAppliedSubStyle = null
                        lastAppliedColorConfig = null
                        (LayoutInflater.from(ctx).inflate(layoutRes, null) as PlayerView).apply {
                            useController = false
                            keepScreenOn = true
                        }
                    },
                    update = { view ->
                        if (view.player != player) view.player = player
                        val desiredResize = when (uiState.aspectRatioMode) {
                            AspectRatioMode.FIT -> AspectRatioFrameLayout.RESIZE_MODE_FIT
                            AspectRatioMode.FILL -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                            AspectRatioMode.STRETCH -> AspectRatioFrameLayout.RESIZE_MODE_FILL
                            AspectRatioMode.ORIGINAL -> AspectRatioFrameLayout.RESIZE_MODE_FIXED_HEIGHT
                            else -> AspectRatioFrameLayout.RESIZE_MODE_FILL
                        }
                        if (view.resizeMode != desiredResize) view.resizeMode = desiredResize
                        if (lastAppliedSubStyle != uiState.subtitleStyle) {
                            lastAppliedSubStyle = uiState.subtitleStyle
                            applyEmbeddedSubtitleStyle(view, uiState.subtitleStyle)
                        }
                        val surf = view.videoSurfaceView
                        activeSurfaceView = surf
                        if (surf is TextureView && lastAppliedColorConfig != uiState.colorConfig) {
                            lastAppliedColorConfig = uiState.colorConfig
                            applyColorGradingEffect(surf, uiState.colorConfig)
                        }
                    }
                )
            }
        }

        // Pure Black Audio-Only Overlay
        if (!uiState.isVideoDisplayOn && !isInPipMode) {
            Column(
                modifier = Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Rounded.Headphones, null, tint = TextSecondary, modifier = Modifier.size(44.dp))
                Text("Audio-Only OLED Screen Saver", color = TextSecondary, fontSize = 13.sp)
                TextButton(onClick = { controller.toggleVideoDisplay() }) {
                    Text("Restore Video Display", color = accent)
                }
            }
        }

        // 2. Cinema Low-Light Dimming Veil (ONLY pure soft black dimming — color warmth is handled cleanly
        // on the video TextureView ColorMatrix so OLED blacks stay pure #000000 and subtitles stay crisp!)
        if (uiState.isNightModeVisual && !useTexture) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.22f))
            )
        }

        // 3. Center-Middle Safe Gesture Canvas:
        // Single-tap toggles HUD anywhere; swipes, double-tap skip, and long-press ONLY activate
        // in the clean unobstructed center-middle region (y: 18%..76%, x: 6%..94%) away from all controls & edges!
        if (!isInPipMode) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(
                        uiState.isLocked,
                        settings.doubleTapSeekSeconds,
                        settings.doubleTapSeekZonePercent,
                        settings.gestureDoubleTap,
                        settings.gestureLongPress2x,
                        settings.longPressAction,
                        settings.hapticFeedbackEnabled
                    ) {
                        detectTapGestures(
                            onTap = {
                                if (latestShowSideDrawer) {
                                    showSideDrawer = false
                                } else if (uiState.isLocked) {
                                    showUnlockButton = !showUnlockButton
                                } else {
                                    showHud = !showHud
                                    if (!showHud) shortcutsExpanded = false
                                    else hudInteractionTick++
                                }
                            },
                            onDoubleTap = { offset ->
                                if (uiState.isLocked || !settings.gestureDoubleTap) return@detectTapGestures
                                if (!isInCenterGestureZone(offset.x, offset.y, viewportSize)) return@detectTapGestures
                                val width = viewportSize.width.coerceAtLeast(1)
                                val sec = settings.doubleTapSeekSeconds
                                val zoneFrac = (settings.doubleTapSeekZonePercent / 100f).coerceIn(0.20f, 0.45f)
                                tickHaptic(heavy = false)
                                when {
                                    offset.x < width * zoneFrac -> {
                                        controller.seekBy(-sec * 1000L)
                                        doubleTapIsRight = false
                                        doubleTapText = "-${sec}s"
                                        scope.launch { delay(620L); doubleTapText = null }
                                    }
                                    offset.x > width * (1f - zoneFrac) -> {
                                        controller.seekBy(sec * 1000L)
                                        doubleTapIsRight = true
                                        doubleTapText = "+${sec}s"
                                        scope.launch { delay(620L); doubleTapText = null }
                                    }
                                    else -> controller.togglePlayPause()
                                }
                            },
                            onLongPress = { offset ->
                                if (!uiState.isLocked && settings.gestureLongPress2x && isInCenterGestureZone(offset.x, offset.y, viewportSize)) {
                                    tickHaptic(heavy = true)
                                    when (settings.longPressAction) {
                                        LongPressAction.SPEED_BOOST -> controller.startLongPress2x()
                                        LongPressAction.MUTE_TOGGLE -> controller.toggleMute()
                                        LongPressAction.FINE_SCRUB -> {
                                            fineScrubLocked = !fineScrubLocked
                                            controller.showToast(if (fineScrubLocked) "Fine Scrub (0.25x) ON" else "Normal Scrub 1.0x")
                                        }
                                    }
                                }
                            },
                            onPress = {
                                tryAwaitRelease()
                                if (controller.uiState.value.isLongPress2xActive) controller.stopLongPress2x()
                            }
                        )
                    }
                    .pointerInput(
                        uiState.isLocked,
                        settings.gestureBrightnessVolume,
                        settings.gestureVolumeBoost200,
                        settings.gestureSeek,
                        settings.gesturePinchZoom,
                        settings.swapBrightnessVolumeSides,
                        settings.swipeSensitivity,
                        settings.hapticFeedbackEnabled,
                        fineScrubLocked
                    ) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            if (uiState.isLocked || latestShowSideDrawer) return@awaitEachGesture

                            val startX = down.position.x
                            val startY = down.position.y
                            // Enforce strict center-middle safe gesture zone (keeps top bar, bottom controls, and side edges untouched)
                            val startedInSafeZone = isInCenterGestureZone(startX, startY, viewportSize)
                            var lockedMode = GestureHudKind.NONE
                            var initialBrightness = getBrightness()
                            var initialVolume = getVolumePercent()
                            var initialPosition = controller.progress.value.positionMs
                            var durationAtStart = controller.progress.value.durationMs
                            var lastSeekX = startX
                            var accumSeekMs = 0.0
                            var lastPrecisionBand = 0
                            var didPinch = false
                            val sens = settings.swipeSensitivity.coerceIn(0.5f, 2.0f)

                            while (true) {
                                val event = awaitPointerEvent()
                                val pressedCount = event.changes.count { it.pressed }
                                if (pressedCount == 0) break

                                if (pressedCount >= 2 && settings.gesturePinchZoom) {
                                    didPinch = true
                                    lockedMode = GestureHudKind.NONE
                                    gestureHudKind = GestureHudKind.NONE
                                    fineScrubLabel = null
                                    val zoom = event.calculateZoom()
                                    val pan = event.calculatePan()
                                    if (zoom != 1f || pan != Offset.Zero) {
                                        controller.updatePinchZoom(zoom, pan.x, pan.y)
                                        event.changes.forEach { it.consume() }
                                    }
                                    continue
                                }

                                if (didPinch || !startedInSafeZone) continue
                                val change = event.changes.firstOrNull() ?: break
                                val dx = change.position.x - startX
                                val dy = change.position.y - startY

                                if (lockedMode == GestureHudKind.NONE && (abs(dx) > 28f || abs(dy) > 28f)) {
                                    lockedMode = if (abs(dx) > abs(dy)) {
                                        if (settings.gestureSeek) {
                                            controller.setFastSeekMode(true)
                                            lastSeekX = change.position.x
                                            accumSeekMs = 0.0
                                            lastPrecisionBand = 0
                                            GestureHudKind.SEEK
                                        } else GestureHudKind.NONE
                                    } else {
                                        if (settings.gestureBrightnessVolume) {
                                            val isLeftHalf = startX < viewportSize.width * 0.5f
                                            val useBrightness = if (settings.swapBrightnessVolumeSides) !isLeftHalf else isLeftHalf
                                            if (useBrightness) GestureHudKind.BRIGHTNESS else GestureHudKind.VOLUME
                                        } else GestureHudKind.NONE
                                    }
                                    initialBrightness = getBrightness()
                                    initialVolume = getVolumePercent()
                                    initialPosition = controller.progress.value.positionMs
                                    durationAtStart = controller.progress.value.durationMs
                                }

                                when (lockedMode) {
                                    GestureHudKind.BRIGHTNESS -> {
                                        val delta = (-dy / (viewportSize.height * 0.55f).coerceAtLeast(250f)) * sens
                                        val next = (initialBrightness + delta).coerceIn(0.02f, 1.0f)
                                        gestureBrightness = next
                                        gestureHudKind = GestureHudKind.BRIGHTNESS
                                        setBrightness(next)
                                        change.consume()
                                    }
                                    GestureHudKind.VOLUME -> {
                                        val maxVol = if (settings.gestureVolumeBoost200) 200f else 100f
                                        val delta = (-dy / (viewportSize.height * 0.55f).coerceAtLeast(250f)) * maxVol * sens
                                        val next = (initialVolume + delta).coerceIn(0f, maxVol)
                                        gestureVolumePct = next
                                        gestureHudKind = GestureHudKind.VOLUME
                                        setVolumePercent(next)
                                        change.consume()
                                    }
                                    GestureHudKind.SEEK -> {
                                        val liftPx = (startY - change.position.y).coerceAtLeast(0f)
                                        val (precisionBand, multiplier, label) = when {
                                            liftPx > 260f -> Triple(3, 0.10, "Fine Scrub • 0.1x")
                                            liftPx > 165f -> Triple(2, 0.25, "Fine Scrub • 0.25x")
                                            liftPx > 85f -> Triple(1, 0.50, "Half-Speed • 0.5x")
                                            fineScrubLocked -> Triple(2, 0.25, "Fine Scrub Lock • 0.25x")
                                            else -> Triple(0, 1.0, null)
                                        }
                                        if (precisionBand != lastPrecisionBand) {
                                            lastPrecisionBand = precisionBand
                                            tickHaptic(heavy = false)
                                        }
                                        val stepDx = change.position.x - lastSeekX
                                        lastSeekX = change.position.x
                                        val secPerScreen = 90_000.0 * sens
                                        accumSeekMs += (stepDx / viewportSize.width.coerceAtLeast(400).toDouble()) * secPerScreen * multiplier

                                        val target = (initialPosition + accumSeekMs.toLong()).coerceIn(0L, durationAtStart.coerceAtLeast(0L))
                                        seekDeltaMs = target - initialPosition
                                        seekPreviewPosMs = target
                                        fineScrubLabel = label
                                        gestureHudKind = GestureHudKind.SEEK
                                        if (settings.thumbnailSeekPreview) {
                                            scope.launch { seekThumbBitmap = controller.thumbnailExtractor.getFrameAt(target) }
                                        }
                                        change.consume()
                                    }
                                    GestureHudKind.NONE -> Unit
                                }
                            }

                            if (lockedMode == GestureHudKind.SEEK) {
                                controller.setFastSeekMode(false)
                                controller.seekTo(seekPreviewPosMs)
                            }
                            gestureHudKind = GestureHudKind.NONE
                            fineScrubLabel = null
                            seekThumbBitmap = null
                        }
                    }
            )
        }

        // 4. Styled ASS/SSA + Dual Simultaneous Subtitles Overlay
        if (uiState.subtitlesEnabled && (uiState.externalSubtitleCues.isNotEmpty() || uiState.secondarySubtitleCues.isNotEmpty())) {
            StyledDualSubtitleOverlay(
                controller = controller,
                style = uiState.subtitleStyle,
                viewportSize = viewportSize,
                hudVisible = showHud && !isInPipMode,
                modifier = Modifier.fillMaxSize()
            )
        }

        // 5. Buffering Indicator
        if (uiState.isBuffering && !isInPipMode) {
            CircularProgressIndicator(modifier = Modifier.align(Alignment.Center).size(44.dp), color = Color.White, strokeWidth = 3.dp)
        }

        // 6. Modern Translucent Glass Long-Press Speed Boost Pill (sleek hairline, zero bulky blue box)
        AnimatedVisibility(
            visible = uiState.isLongPress2xActive && !isInPipMode,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 18.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(99.dp),
                color = Color(0xCC0D0F14),
                border = BorderStroke(0.6.dp, Color.White.copy(alpha = 0.16f)),
                shadowElevation = 6.dp
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Rounded.FastForward, null, tint = Color.White, modifier = Modifier.size(16.dp))
                    Text(
                        text = MediaFormatters.formatSpeed(uiState.longPressTargetSpeed),
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.5.sp
                    )
                    Text(
                        text = "SPEED",
                        color = Color.White.copy(alpha = 0.58f),
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 10.sp,
                        letterSpacing = 0.8.sp
                    )
                }
            }
        }

        // 7. Ask-Every-Time Resume Prompt
        AnimatedVisibility(
            visible = uiState.pendingResumePositionMs != null && !isInPipMode,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 64.dp)
        ) {
            val resumeMs = uiState.pendingResumePositionMs ?: 0L
            Surface(shape = RoundedCornerShape(14.dp), color = GlassPillBg, border = BorderStroke(0.7.dp, Color.White.copy(alpha = 0.14f))) {
                Row(
                    modifier = Modifier.padding(start = 14.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text("Resume from ${MediaFormatters.formatDuration(resumeMs)}?", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                    TextButton(onClick = { controller.dismissResumePrompt() }) { Text("Start Over", color = TextSecondary, fontSize = 12.sp) }
                    TextButton(onClick = { controller.confirmResumeFromPrompt() }) { Text("Resume", color = accent, fontWeight = FontWeight.Bold, fontSize = 12.sp) }
                }
            }
        }

        // 8. Zoom Reset Pill
        if (abs(uiState.zoomScale - 1f) > 0.04f && !isInPipMode) {
            Surface(
                onClick = { controller.resetZoom() },
                shape = RoundedCornerShape(99.dp),
                color = Color(0xC80D0F14),
                border = BorderStroke(0.6.dp, Color.White.copy(alpha = 0.16f)),
                modifier = Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(top = 62.dp, end = 16.dp)
            ) {
                Text("${(uiState.zoomScale * 100).roundToInt()}% • Reset", color = Color.White, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp))
            }
        }

        // 9. Modern Minimal Double-Tap Skip Glass Pill
        AnimatedVisibility(
            visible = doubleTapText != null && !isInPipMode,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(if (doubleTapIsRight) Alignment.CenterEnd else Alignment.CenterStart).padding(horizontal = 36.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(99.dp),
                color = Color(0xBB0D0F14),
                border = BorderStroke(0.6.dp, Color.White.copy(alpha = 0.16f)),
                shadowElevation = 6.dp
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (!doubleTapIsRight) {
                        Icon(Icons.Rounded.FastRewind, null, tint = Color.White, modifier = Modifier.size(18.dp))
                    }
                    Text(
                        text = doubleTapText.orEmpty(),
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.5.sp,
                        letterSpacing = 0.3.sp
                    )
                    if (doubleTapIsRight) {
                        Icon(Icons.Rounded.FastForward, null, tint = Color.White, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }

        // 10. Gesture HUD Overlays
        if (!isInPipMode && gestureHudKind != GestureHudKind.NONE) {
            when (gestureHudKind) {
                GestureHudKind.BRIGHTNESS -> GestureMeterPill(Icons.Rounded.Brightness6, "${(gestureBrightness * 100).roundToInt()}%", gestureBrightness, NamiAmber, modifier = Modifier.align(Alignment.Center))
                GestureHudKind.VOLUME -> {
                    val isBoosted = gestureVolumePct > 100f
                    val maxVol = if (settings.gestureVolumeBoost200) 200f else 100f
                    GestureMeterPill(
                        Icons.AutoMirrored.Rounded.VolumeUp,
                        "${gestureVolumePct.roundToInt()}%",
                        (gestureVolumePct / maxVol).coerceIn(0f, 1f),
                        if (isBoosted) NamiAmber else accent,
                        if (isBoosted) "BOOST" else null,
                        Modifier.align(Alignment.Center)
                    )
                }
                GestureHudKind.SEEK -> SeekPreviewBubble(
                    positionMs = seekPreviewPosMs,
                    deltaMs = seekDeltaMs,
                    thumbnail = seekThumbBitmap,
                    fineScrubBadge = fineScrubLabel,
                    modifier = Modifier.align(Alignment.Center)
                )
                GestureHudKind.NONE -> Unit
            }
        }

        // 11. Status Toast
        AnimatedVisibility(
            visible = uiState.statusToast != null && !isInPipMode,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 64.dp)
        ) {
            Surface(shape = RoundedCornerShape(99.dp), color = GlassPillBg) {
                Text(uiState.statusToast.orEmpty(), color = Color.White, fontSize = 13.sp, modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
            }
        }

        // 12. Lock Screen Unlock Shield
        if (uiState.isLocked && !isInPipMode) {
            AnimatedVisibility(
                visible = showUnlockButton,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.align(Alignment.CenterStart).padding(start = 24.dp)
            ) {
                Surface(
                    onClick = { tickHaptic(heavy = true); controller.toggleLock(); showHud = true },
                    shape = RoundedCornerShape(14.dp),
                    color = GlassPillBg,
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.25f))
                ) {
                    Row(Modifier.padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.LockOpen, "Unlock", tint = Color.White)
                        Text("Unlock", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                    }
                }
            }
        }

        // 13. Unified Cinema Player HUD
        AnimatedVisibility(
            visible = showHud && !uiState.isLocked && !showSideDrawer && !isInPipMode,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                        .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.82f), Color.Transparent)))
                        .statusBarsPadding()
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = Color.White)
                        }
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Text(
                                text = uiState.title.ifBlank { "NamiPlayer" },
                                color = Color.White,
                                fontSize = 14.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (!parsedEpisodeTag.isNullOrBlank()) {
                                    Text(parsedEpisodeTag, color = NamiAmber, fontSize = 11.5.sp, fontWeight = FontWeight.Medium)
                                }
                                uiState.hdrFormatLabel?.let { hdrLabel ->
                                    Surface(
                                        shape = RoundedCornerShape(4.dp),
                                        color = NamiAmber.copy(alpha = 0.18f),
                                        border = BorderStroke(0.6.dp, NamiAmber.copy(alpha = 0.65f))
                                    ) {
                                        Text(
                                            text = hdrLabel,
                                            color = NamiAmber,
                                            fontSize = 9.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                        )
                                    }
                                }
                                if (uiState.matchedRefreshRate > 0f) {
                                    Text(String.format("%.0fHz", uiState.matchedRefreshRate), color = accent, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                                }
                                if (settings.showPlaybackClock) {
                                    Text(clockText, color = Color.White.copy(alpha = 0.65f), fontSize = 11.sp)
                                }
                                if (settings.showPlaybackBattery) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Rounded.BatteryStd, null, tint = Color.White.copy(alpha = 0.65f), modifier = Modifier.size(13.dp))
                                        Text("$batteryPct%", color = Color.White.copy(alpha = 0.65f), fontSize = 11.sp)
                                    }
                                }
                                uiState.sleepTimerRemainingSec?.let { rem ->
                                    Text("Sleep ${MediaFormatters.formatDuration(rem * 1000L)}", color = NamiAmber, fontSize = 11.sp)
                                }
                            }
                        }

                        // Top-Right Actions: Cast TV, Audio (♪), Subtitles (CC), Decoder, ⋮ Drawer
                        IconButton(onClick = { pokeHud(); activeSheet = ActivePlayerSheet.DLNA_CAST }) {
                            Icon(
                                Icons.Rounded.Cast,
                                "Cast TV",
                                tint = if (uiState.activeDlnaDevice != null) accent else Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        IconButton(onClick = { pokeHud(); activeSheet = ActivePlayerSheet.AUDIO_DECODER }) {
                            Icon(Icons.Rounded.Audiotrack, "Audio", tint = Color.White, modifier = Modifier.size(22.dp))
                        }
                        IconButton(onClick = { pokeHud(); activeSheet = ActivePlayerSheet.SUBTITLES }) {
                            Icon(
                                Icons.Rounded.ClosedCaption,
                                "Subtitles",
                                tint = if (uiState.subtitlesEnabled && (uiState.externalSubtitleCues.isNotEmpty() || uiState.secondarySubtitleCues.isNotEmpty() || uiState.embeddedSubtitleTracks.any { it.isSelected })) accent else Color.White,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        TextButton(
                            onClick = { pokeHud(); activeSheet = ActivePlayerSheet.AUDIO_DECODER },
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text(uiState.decoderMode.shortLabel, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        }
                        IconButton(onClick = { pokeHud(); showSideDrawer = true }) {
                            Icon(Icons.Rounded.MoreVert, "Player Menu", tint = Color.White)
                        }
                    }

                    if (settings.showPlayerShortcuts) {
                        ExpandableShortcutBar(
                            uiState = uiState,
                            enabledShortcuts = settings.enabledShortcuts,
                            expanded = shortcutsExpanded,
                            accent = accent,
                            onToggleExpand = { pokeHud(); shortcutsExpanded = !shortcutsExpanded },
                            onCustomise = { pokeHud(); showSideDrawer = true },
                            onTrigger = { item ->
                                pokeHud()
                                when (item) {
                                    PlayerShortcutItem.EQUALIZER -> activeSheet = ActivePlayerSheet.EQUALIZER
                                    PlayerShortcutItem.SPEED -> activeSheet = ActivePlayerSheet.SPEED
                                    PlayerShortcutItem.SCREENSHOT -> controller.captureScreenshot(activeSurfaceView)
                                    PlayerShortcutItem.BACKGROUND -> onStartBackgroundPlay()
                                    PlayerShortcutItem.ROTATION -> onToggleOrientation()
                                    PlayerShortcutItem.CHAPTERS -> activeSheet = ActivePlayerSheet.CHAPTERS
                                    PlayerShortcutItem.SCENES -> activeSheet = ActivePlayerSheet.SCENES
                                    PlayerShortcutItem.AB_REPEAT -> activeSheet = ActivePlayerSheet.AB_REPEAT
                                    PlayerShortcutItem.SLEEP_TIMER -> activeSheet = ActivePlayerSheet.SLEEP_TIMER
                                    PlayerShortcutItem.MUTE -> controller.toggleMute()
                                    PlayerShortcutItem.LOOP -> controller.cycleRepeatMode()
                                    PlayerShortcutItem.SHUFFLE -> controller.toggleShuffle()
                                    PlayerShortcutItem.NIGHT_MODE -> controller.toggleNightMode()
                                }
                            }
                        )
                    }
                }

                // BOTTOM AREA
                var scrubOriginPosMs by remember { mutableLongStateOf(0L) }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter)
                        .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.88f))))
                        .navigationBarsPadding()
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                ) {
                    if (isScrubbingBar) {
                        SeekPreviewBubble(
                            positionMs = seekPreviewPosMs,
                            deltaMs = seekDeltaMs,
                            thumbnail = seekThumbBitmap,
                            fineScrubBadge = fineScrubLabel ?: if (fineScrubLocked) "Fine Scrub Lock • 0.25x" else "Drag up for Fine Scrub",
                            modifier = Modifier.align(Alignment.CenterHorizontally).padding(bottom = 8.dp)
                        )
                    }

                    EpisodeActionPillRow(
                        controller = controller,
                        uiState = uiState,
                        screenWidthDp = screenWidthDp,
                        onPrev = { pokeHud(); controller.playPreviousInQueue() },
                        onNext = { pokeHud(); controller.playNextInQueue() },
                        onToggleAutoSkip = { pokeHud(); tickHaptic(); controller.toggleAutoSkip() },
                        onSkipIntro = { pokeHud(); tickHaptic(); controller.skipIntroNow() },
                        onOpenAb = { pokeHud(); activeSheet = ActivePlayerSheet.AB_REPEAT },
                        onOpenChapters = { pokeHud(); activeSheet = ActivePlayerSheet.CHAPTERS },
                        onOpenQueue = { pokeHud(); activeSheet = ActivePlayerSheet.QUEUE },
                        onOpenAudio = { pokeHud(); activeSheet = ActivePlayerSheet.AUDIO_DECODER }
                    )

                    IsolatedPlayerSeekBar(
                        controller = controller,
                        abRepeat = uiState.abRepeat,
                        bookmarks = uiState.bookmarks,
                        chapters = uiState.chapters,
                        accent = accent,
                        showRemainingTime = showRemainingTime,
                        isScrubbingBar = isScrubbingBar,
                        scrubPosMs = seekPreviewPosMs,
                        fineScrubLocked = fineScrubLocked,
                        swipeSensitivity = settings.swipeSensitivity,
                        onToggleRemaining = { showRemainingTime = !showRemainingTime },
                        onScrubChange = { newPos, precLabel ->
                            if (!isScrubbingBar) {
                                scrubOriginPosMs = controller.progress.value.positionMs
                                controller.setFastSeekMode(true)
                            }
                            isScrubbingBar = true
                            seekPreviewPosMs = newPos
                            seekDeltaMs = newPos - scrubOriginPosMs
                            fineScrubLabel = precLabel
                            pokeHud()
                            if (settings.thumbnailSeekPreview) {
                                scope.launch { seekThumbBitmap = controller.thumbnailExtractor.getFrameAt(newPos) }
                            }
                        },
                        onScrubFinished = {
                            controller.setFastSeekMode(false)
                            controller.seekTo(seekPreviewPosMs)
                            isScrubbingBar = false
                            fineScrubLabel = null
                            seekDeltaMs = 0L
                            seekThumbBitmap = null
                        },
                        onPrecisionShiftHaptic = { tickHaptic(heavy = false) }
                    )

                    val isNarrowPortrait = screenWidthDp < 440
                    val transportBtnSize = if (isNarrowPortrait) 36.dp else 44.dp
                    val playBtnSize = if (isNarrowPortrait) 42.dp else 48.dp
                    val utilityBtnSize = if (isNarrowPortrait) 34.dp else 38.dp

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 2.dp)
                    ) {
                        Row(
                            modifier = Modifier.align(Alignment.CenterStart),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            IconButton(
                                onClick = { tickHaptic(heavy = true); controller.toggleLock(); showUnlockButton = true },
                                modifier = Modifier.size(utilityBtnSize)
                            ) {
                                Icon(Icons.Rounded.Lock, "Lock", tint = Color.White, modifier = Modifier.size(20.dp))
                            }
                            if (!uiState.isPlaying && screenWidthDp >= 560) {
                                Surface(
                                    onClick = { pokeHud(); tickHaptic(); controller.stepFrame(false) },
                                    shape = RoundedCornerShape(7.dp),
                                    color = Color.White.copy(alpha = 0.08f)
                                ) {
                                    Text("-1F", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp))
                                }
                                Surface(
                                    onClick = { pokeHud(); tickHaptic(); controller.stepFrame(true) },
                                    shape = RoundedCornerShape(7.dp),
                                    color = Color.White.copy(alpha = 0.08f)
                                ) {
                                    Text("+1F", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp))
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.align(Alignment.Center),
                            horizontalArrangement = Arrangement.spacedBy(if (isNarrowPortrait) 0.dp else 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = { pokeHud(); tickHaptic(); controller.seekBy(-settings.doubleTapSeekSeconds * 1000L) },
                                modifier = Modifier.size(transportBtnSize)
                            ) {
                                Icon(Icons.Rounded.Replay10, "Rewind", tint = Color.White, modifier = Modifier.size(if (isNarrowPortrait) 21.dp else 23.dp))
                            }
                            IconButton(
                                onClick = { pokeHud(); controller.playPreviousInQueue() },
                                enabled = uiState.queueSize > 1,
                                modifier = Modifier.size(transportBtnSize)
                            ) {
                                Icon(
                                    Icons.Rounded.SkipPrevious,
                                    "Previous",
                                    tint = if (uiState.queueSize > 1) Color.White else Color.White.copy(alpha = 0.35f),
                                    modifier = Modifier.size(if (isNarrowPortrait) 24.dp else 26.dp)
                                )
                            }
                            IconButton(
                                onClick = { pokeHud(); controller.togglePlayPause() },
                                modifier = Modifier.size(playBtnSize)
                            ) {
                                Icon(
                                    imageVector = if (uiState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    contentDescription = "Play/Pause",
                                    tint = Color.White,
                                    modifier = Modifier.size(if (isNarrowPortrait) 30.dp else 34.dp)
                                )
                            }
                            IconButton(
                                onClick = { pokeHud(); controller.playNextInQueue() },
                                enabled = uiState.queueIndex + 1 < uiState.queueSize,
                                modifier = Modifier.size(transportBtnSize)
                            ) {
                                Icon(
                                    Icons.Rounded.SkipNext,
                                    "Next",
                                    tint = if (uiState.queueIndex + 1 < uiState.queueSize) Color.White else Color.White.copy(alpha = 0.35f),
                                    modifier = Modifier.size(if (isNarrowPortrait) 24.dp else 26.dp)
                                )
                            }
                            IconButton(
                                onClick = { pokeHud(); tickHaptic(); controller.seekBy(settings.doubleTapSeekSeconds * 1000L) },
                                modifier = Modifier.size(transportBtnSize)
                            ) {
                                Icon(Icons.Rounded.Forward10, "Forward", tint = Color.White, modifier = Modifier.size(if (isNarrowPortrait) 21.dp else 23.dp))
                            }
                        }

                        Row(
                            modifier = Modifier.align(Alignment.CenterEnd),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            if (uiState.queueSize > 1 && screenWidthDp >= 520) {
                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable { pokeHud(); activeSheet = ActivePlayerSheet.QUEUE }
                                        .padding(horizontal = 6.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Rounded.KeyboardArrowUp, null, tint = Color.White, modifier = Modifier.size(16.dp))
                                    Text("EPISODES", color = Color.White, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                            if (screenWidthDp >= 600) {
                                uiState.activeAudioBadge?.let { badge ->
                                    Row(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable { pokeHud(); activeSheet = ActivePlayerSheet.AUDIO_DECODER }
                                            .padding(horizontal = 6.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        Icon(Icons.Rounded.GraphicEq, null, tint = NamiAmber, modifier = Modifier.size(14.dp))
                                        Text(badge, color = NamiAmber, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                            IconButton(onClick = { pokeHud(); controller.cycleAspectRatio() }, modifier = Modifier.size(utilityBtnSize)) {
                                Icon(Icons.Rounded.AspectRatio, "Aspect Ratio", tint = Color.White, modifier = Modifier.size(20.dp))
                            }
                            IconButton(onClick = onEnterPip, modifier = Modifier.size(utilityBtnSize)) {
                                Icon(Icons.Rounded.PictureInPictureAlt, "PiP", tint = Color.White, modifier = Modifier.size(20.dp))
                            }
                        }
                    }
                }
            }
        }

        // 14. Right-Side Slide-In Player Drawer
        AnimatedVisibility(
            visible = showSideDrawer && !isInPipMode,
            enter = slideInHorizontally { it } + fadeIn(),
            exit = slideOutHorizontally { it } + fadeOut(),
            modifier = Modifier.fillMaxSize()
        ) {
            PlayerSideDrawer(
                uiState = uiState,
                settings = settings,
                onDismiss = { showSideDrawer = false },
                onAspectRatio = { showSideDrawer = false; activeSheet = ActivePlayerSheet.ASPECT },
                onLongPressSpeed = { showSideDrawer = false; activeSheet = ActivePlayerSheet.LONG_PRESS_SPEED },
                onDisplaySettings = { showSideDrawer = false; activeSheet = ActivePlayerSheet.FILTERS },
                onPlaylists = { showSideDrawer = false; activeSheet = ActivePlayerSheet.QUEUE },
                onNetworkStream = { showSideDrawer = false; activeSheet = ActivePlayerSheet.NETWORK_STREAM },
                onInformation = { showSideDrawer = false; activeSheet = ActivePlayerSheet.VIDEO_INFO },
                onShare = {
                    showSideDrawer = false
                    uiState.currentUri?.let { uri ->
                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "video/*"
                            putExtra(Intent.EXTRA_STREAM, uri)
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        runCatching { context.startActivity(Intent.createChooser(shareIntent, "Share Video")) }
                    }
                },
                onCutClip = { showSideDrawer = false; activeSheet = ActivePlayerSheet.CUT_CLIP },
                onBookmarks = { showSideDrawer = false; activeSheet = ActivePlayerSheet.BOOKMARKS },
                onChapters = { showSideDrawer = false; activeSheet = ActivePlayerSheet.CHAPTERS },
                onScenes = { showSideDrawer = false; activeSheet = ActivePlayerSheet.SCENES },
                onCastDlna = { showSideDrawer = false; activeSheet = ActivePlayerSheet.DLNA_CAST },
                onTutorial = { showSideDrawer = false; activeSheet = ActivePlayerSheet.TUTORIAL },
                onMoreTools = { showSideDrawer = false; activeSheet = ActivePlayerSheet.MORE_TOOLS },
                onToggleVideoDisplay = { controller.toggleVideoDisplay() },
                onToggleShortcutsVisible = { controller.setShowShortcuts(it) },
                onToggleShortcutItem = { controller.toggleShortcutEnabled(it) }
            )
        }

        // Actionable Dismissible Error Banner
        if (!uiState.errorMessage.isNullOrBlank() && !isInPipMode) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = Color(0xF0141418),
                border = BorderStroke(0.8.dp, Color(0xFFEF4444).copy(alpha = 0.75f)),
                modifier = Modifier.align(Alignment.Center).padding(horizontal = 24.dp)
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text("Playback Error", color = Color(0xFFEF4444), fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                    Text(uiState.errorMessage, color = Color.White.copy(alpha = 0.88f), fontSize = 12.sp, textAlign = TextAlign.Center)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        TextButton(onClick = { controller.retryCurrentVideo() }) {
                            Text("Retry", color = accent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                        if (uiState.queueIndex + 1 < uiState.queueSize) {
                            TextButton(onClick = { controller.dismissError(); controller.playNextInQueue() }) {
                                Text("Next Episode", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                        TextButton(onClick = { controller.dismissError() }) {
                            Text("Dismiss", color = TextSecondary, fontSize = 12.sp)
                        }
                    }
                }
            }
        }
    }

    // 15. All In-Player Sheets & Dialogs
    when (activeSheet) {
        ActivePlayerSheet.QUEUE -> InPlayerQueueSheet(
            queue = uiState.queue,
            currentIndex = uiState.queueIndex,
            onSelectIndex = { idx -> controller.playQueueIndex(idx); activeSheet = ActivePlayerSheet.NONE },
            onDismiss = { activeSheet = ActivePlayerSheet.NONE }
        )
        ActivePlayerSheet.MORE_TOOLS -> PlayerMoreToolsSheet(
            uiState = uiState,
            onOpenEqualizer = { activeSheet = ActivePlayerSheet.EQUALIZER },
            onOpenFilters = { activeSheet = ActivePlayerSheet.FILTERS },
            onOpenAbRepeat = { activeSheet = ActivePlayerSheet.AB_REPEAT },
            onOpenSleepTimer = { activeSheet = ActivePlayerSheet.SLEEP_TIMER },
            onOpenAspect = { activeSheet = ActivePlayerSheet.ASPECT },
            onOpenDecoder = { activeSheet = ActivePlayerSheet.AUDIO_DECODER },
            onStepFrame = { fwd -> pokeHud(); tickHaptic(); controller.stepFrame(fwd) },
            onToggleNight = { controller.toggleNightMode(); activeSheet = ActivePlayerSheet.NONE },
            onToggleMirror = { controller.toggleMirror(); activeSheet = ActivePlayerSheet.NONE },
            onRotate90 = { controller.rotateVideo90(); activeSheet = ActivePlayerSheet.NONE },
            onDismiss = { activeSheet = ActivePlayerSheet.NONE }
        )
        ActivePlayerSheet.SPEED -> SpeedControlSheet(
            currentSpeed = uiState.playbackSpeed,
            onSelectSpeed = { controller.setPlaybackSpeed(it) },
            onStepFrame = { fwd -> pokeHud(); tickHaptic(); controller.stepFrame(fwd) },
            onDismiss = { activeSheet = ActivePlayerSheet.NONE }
        )
        ActivePlayerSheet.LONG_PRESS_SPEED -> LongPressSpeedDialog(
            currentSpeed = uiState.longPressTargetSpeed,
            onSelect = { controller.setLongPressSpeed(it) },
            onDismiss = { activeSheet = ActivePlayerSheet.NONE }
        )
        ActivePlayerSheet.SUBTITLES -> SubtitleStudioSheet(
            uiState = uiState,
            onToggleEnabled = { controller.toggleSubtitlesEnabled(it) },
            onSelectEmbedded = { controller.selectEmbeddedSubtitle(it) },
            onImportLocal = { subtitlePicker.launch(arrayOf("*/*")) },
            onImportSecondaryLocal = { secondarySubtitlePicker.launch(arrayOf("*/*")) },
            onClearSecondary = { controller.clearSecondarySubtitle() },
            onAdjustDelay = { controller.adjustSubtitleDelay(it) },
            onResetDelay = { controller.resetSubtitleDelay() },
            onAdjustSecondaryDelay = { controller.adjustSecondarySubtitleDelay(it) },
            onUpdateStyle = { controller.updateSubtitleStyle(it) },
            onDismiss = { activeSheet = ActivePlayerSheet.NONE }
        )
        ActivePlayerSheet.AUDIO_DECODER -> AudioAndDecoderSheet(
            audioTracks = uiState.audioTracks,
            decoderMode = uiState.decoderMode,
            audioDelayMs = uiState.audioDelayMs,
            equalizerConfig = uiState.equalizerConfig,
            onSelectAudio = { controller.selectAudioTrack(it) },
            onSelectDecoder = { controller.switchDecoderMode(it) },
            onAdjustAudioDelay = { controller.adjustAudioDelay(it) },
            onResetAudioDelay = { controller.resetAudioDelay() },
            onUpdateEqConfig = { controller.updateEqualizer(it) },
            onDismiss = { activeSheet = ActivePlayerSheet.NONE }
        )
        ActivePlayerSheet.ASPECT -> AspectRatioSheet(
            current = uiState.aspectRatioMode,
            zoomScale = uiState.zoomScale,
            onSelect = { controller.setAspectRatio(it) },
            onResetZoom = { controller.resetZoom() },
            onDismiss = { activeSheet = ActivePlayerSheet.NONE }
        )
        ActivePlayerSheet.AB_REPEAT -> AbRepeatSheet(
            abRepeat = uiState.abRepeat,
            currentPositionMs = controller.progress.value.positionMs,
            onSetA = { tickHaptic(); controller.setAbPointA() },
            onSetB = { tickHaptic(); controller.setAbPointB() },
            onClear = { controller.clearAbRepeat() },
            onDismiss = { activeSheet = ActivePlayerSheet.NONE }
        )
        ActivePlayerSheet.SLEEP_TIMER -> SleepTimerSheet(
            remainingSec = uiState.sleepTimerRemainingSec,
            endOfMedia = uiState.sleepAtEndOfMedia,
            fadeOutEnabled = settings.sleepTimerFadeOut,
            onToggleFadeOut = { controller.setSleepTimerFadeOut(it) },
            onSelectMinutes = { controller.setSleepTimerMinutes(it) },
            onSelectEndOfVideo = { controller.setSleepAtEndOfVideo() },
            onDismiss = { activeSheet = ActivePlayerSheet.NONE }
        )
        ActivePlayerSheet.FILTERS -> VideoFiltersSheet(
            config = uiState.colorConfig,
            hdrFormatLabel = uiState.hdrFormatLabel,
            onUpdate = { controller.updateColorConfig(it) },
            onDismiss = { activeSheet = ActivePlayerSheet.NONE }
        )
        ActivePlayerSheet.EQUALIZER -> EqualizerSheet(
            config = uiState.equalizerConfig,
            bandFrequenciesHz = controller.bandFrequenciesHz,
            showCrossfade = false,
            onUpdate = { controller.updateEqualizer(it) },
            onDismiss = { activeSheet = ActivePlayerSheet.NONE }
        )
        ActivePlayerSheet.BOOKMARKS -> BookmarksSheet(
            bookmarks = uiState.bookmarks,
            currentPositionMs = controller.progress.value.positionMs,
            onAddBookmark = { tickHaptic(); controller.addBookmarkAtCurrentPosition(it) },
            onJumpTo = { controller.seekTo(it) },
            onDelete = { controller.deleteBookmark(it) },
            onDismiss = { activeSheet = ActivePlayerSheet.NONE }
        )
        ActivePlayerSheet.CHAPTERS -> ChaptersSheet(
            chapters = uiState.chapters,
            currentPositionMs = controller.progress.value.positionMs,
            onJumpToChapter = { tickHaptic(); controller.jumpToChapter(it) },
            onDismiss = { activeSheet = ActivePlayerSheet.NONE }
        )
        ActivePlayerSheet.SCENES -> SceneFilmstripSheet(
            durationMs = controller.progress.value.durationMs,
            thumbnailExtractor = controller.thumbnailExtractor,
            onJumpToMs = { tickHaptic(); controller.seekTo(it) },
            onDismiss = { activeSheet = ActivePlayerSheet.NONE }
        )
        ActivePlayerSheet.DLNA_CAST -> DlnaCastSheet(
            devices = uiState.dlnaDevices,
            isScanning = uiState.isScanningDlna,
            activeDevice = uiState.activeDlnaDevice,
            onRescan = { controller.scanDlnaDevices() },
            onSelectDevice = { controller.castCurrentVideoToDlna(it) },
            onStopCast = { controller.stopDlnaCast() },
            onDismiss = { activeSheet = ActivePlayerSheet.NONE }
        )
        ActivePlayerSheet.CUT_CLIP -> VideoCutClipSheet(
            durationMs = controller.progress.value.durationMs,
            currentPositionMs = controller.progress.value.positionMs,
            isTrimming = uiState.isTrimmingClip,
            lastExportedUri = uiState.lastExportedClipUri,
            lastExportedName = uiState.lastExportedClipName,
            thumbnailExtractor = controller.thumbnailExtractor,
            onCutMp4 = { s, e -> controller.cutVideoClip(s, e) },
            onExportGif = { s, e, fps -> controller.exportGifClip(s, e, fps) },
            onDismiss = { activeSheet = ActivePlayerSheet.NONE }
        )
        ActivePlayerSheet.NETWORK_STREAM -> InPlayerNetworkStreamDialog(
            onStream = { controller.playNetworkStreamUrl(it) },
            onDismiss = { activeSheet = ActivePlayerSheet.NONE }
        )
        ActivePlayerSheet.VIDEO_INFO -> InPlayerInfoDialog(
            uiState = uiState,
            durationMs = controller.progress.value.durationMs,
            onDismiss = { activeSheet = ActivePlayerSheet.NONE }
        )
        ActivePlayerSheet.TUTORIAL -> PlayerTutorialDialog(onDismiss = { activeSheet = ActivePlayerSheet.NONE })
        ActivePlayerSheet.NONE -> Unit
    }
}

@Composable
private fun ExpandableShortcutBar(
    uiState: PlayerUiState,
    enabledShortcuts: Set<PlayerShortcutItem>,
    expanded: Boolean,
    accent: Color,
    onToggleExpand: () -> Unit,
    onCustomise: () -> Unit,
    onTrigger: (PlayerShortcutItem) -> Unit
) {
    val activeItems = remember(enabledShortcuts) {
        PlayerShortcutItem.entries.filter { it in enabledShortcuts }
    }

    if (!expanded) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 12.dp, top = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            activeItems.take(5).forEach { item ->
                val isHighlighted = isShortcutActive(item, uiState)
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(if (isHighlighted) accent.copy(alpha = 0.28f) else Color(0x9912141A))
                        .clickable { onTrigger(item) },
                    contentAlignment = Alignment.Center
                ) {
                    if (item == PlayerShortcutItem.SPEED) {
                        Text(
                            text = MediaFormatters.formatSpeed(uiState.playbackSpeed).replace(".0x", "X").uppercase(),
                            color = if (isHighlighted) accent else Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    } else {
                        Icon(iconForShortcut(item, uiState), item.label, tint = if (isHighlighted) accent else Color.White, modifier = Modifier.size(19.dp))
                    }
                }
            }
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(Color(0x8812141A))
                    .clickable(onClick = onToggleExpand),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, "Expand shortcuts", tint = Color.White, modifier = Modifier.size(20.dp))
            }
        }
    } else {
        LazyRow(
            modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
            contentPadding = PaddingValues(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.Top
        ) {
            item { ExpandedShortcutColumn(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, null, "Hide", false, accent, onToggleExpand) }
            item { ExpandedShortcutColumn(Icons.Rounded.Edit, null, "Edit", false, accent, onCustomise) }
            items(activeItems) { item ->
                val isHighlighted = isShortcutActive(item, uiState)
                ExpandedShortcutColumn(
                    icon = if (item == PlayerShortcutItem.SPEED) null else iconForShortcut(item, uiState),
                    textBadge = if (item == PlayerShortcutItem.SPEED) MediaFormatters.formatSpeed(uiState.playbackSpeed).replace(".0x", "X").uppercase() else null,
                    label = shortcutShortLabel(item),
                    active = isHighlighted,
                    accent = accent,
                    onClick = { onTrigger(item) }
                )
            }
        }
    }
}

@Composable
private fun ExpandedShortcutColumn(
    icon: ImageVector? = null,
    textBadge: String? = null,
    label: String,
    active: Boolean,
    accent: Color,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier.width(52.dp).clip(RoundedCornerShape(10.dp)).clickable(onClick = onClick).padding(vertical = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(if (active) accent.copy(alpha = 0.28f) else Color(0xAA161820)),
            contentAlignment = Alignment.Center
        ) {
            if (textBadge != null) {
                Text(textBadge, color = if (active) accent else Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            } else if (icon != null) {
                Icon(icon, label, tint = if (active) accent else Color.White, modifier = Modifier.size(19.dp))
            }
        }
        Text(
            text = label,
            color = if (active) accent else Color.White.copy(alpha = 0.9f),
            fontSize = 10.sp,
            lineHeight = 12.sp,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

private fun shortcutShortLabel(item: PlayerShortcutItem): String = when (item) {
    PlayerShortcutItem.EQUALIZER -> "EQ"
    PlayerShortcutItem.SPEED -> "Speed"
    PlayerShortcutItem.SCREENSHOT -> "Shot"
    PlayerShortcutItem.BACKGROUND -> "Audio"
    PlayerShortcutItem.ROTATION -> "Rotate"
    PlayerShortcutItem.CHAPTERS -> "Chapters"
    PlayerShortcutItem.SCENES -> "Scenes"
    PlayerShortcutItem.AB_REPEAT -> "A-B"
    PlayerShortcutItem.SLEEP_TIMER -> "Sleep"
    PlayerShortcutItem.MUTE -> "Mute"
    PlayerShortcutItem.LOOP -> "Loop"
    PlayerShortcutItem.SHUFFLE -> "Shuffle"
    PlayerShortcutItem.NIGHT_MODE -> "Night"
}

private fun isShortcutActive(item: PlayerShortcutItem, uiState: PlayerUiState): Boolean = when (item) {
    PlayerShortcutItem.EQUALIZER -> uiState.equalizerConfig.enabled
    PlayerShortcutItem.SPEED -> uiState.playbackSpeed != 1.0f
    PlayerShortcutItem.CHAPTERS -> uiState.chapters.isNotEmpty()
    PlayerShortcutItem.AB_REPEAT -> uiState.abRepeat.pointAMs != null
    PlayerShortcutItem.SLEEP_TIMER -> uiState.sleepTimerRemainingSec != null || uiState.sleepAtEndOfMedia
    PlayerShortcutItem.MUTE -> uiState.isMuted
    PlayerShortcutItem.LOOP -> uiState.repeatMode != RepeatModeOption.OFF
    PlayerShortcutItem.SHUFFLE -> uiState.shuffleEnabled
    PlayerShortcutItem.NIGHT_MODE -> uiState.isNightModeVisual
    else -> false
}

private fun iconForShortcut(item: PlayerShortcutItem, uiState: PlayerUiState): ImageVector = when (item) {
    PlayerShortcutItem.EQUALIZER -> Icons.Rounded.Equalizer
    PlayerShortcutItem.SPEED -> Icons.Rounded.FastForward
    PlayerShortcutItem.SCREENSHOT -> Icons.Rounded.CameraAlt
    PlayerShortcutItem.BACKGROUND -> Icons.Rounded.Headphones
    PlayerShortcutItem.ROTATION -> Icons.Rounded.ScreenRotation
    PlayerShortcutItem.CHAPTERS -> Icons.AutoMirrored.Rounded.ViewList
    PlayerShortcutItem.SCENES -> Icons.Rounded.ViewCarousel
    PlayerShortcutItem.AB_REPEAT -> Icons.Rounded.Repeat
    PlayerShortcutItem.SLEEP_TIMER -> Icons.Rounded.Bedtime
    PlayerShortcutItem.MUTE -> if (uiState.isMuted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp
    PlayerShortcutItem.LOOP -> if (uiState.repeatMode == RepeatModeOption.ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat
    PlayerShortcutItem.SHUFFLE -> Icons.Rounded.Shuffle
    PlayerShortcutItem.NIGHT_MODE -> Icons.Rounded.NightlightRound
}

@Composable
private fun EpisodeActionPillRow(
    controller: NamiPlayerController,
    uiState: PlayerUiState,
    screenWidthDp: Int,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onToggleAutoSkip: () -> Unit,
    onSkipIntro: () -> Unit,
    onOpenAb: () -> Unit,
    onOpenChapters: () -> Unit,
    onOpenQueue: () -> Unit,
    onOpenAudio: () -> Unit
) {
    val prog by controller.progress.collectAsState()
    val introChapter = uiState.introChapter
    val inIntroChapter = introChapter != null && prog.positionMs in introChapter.startMs until introChapter.endMs
    val showFallbackSkip = introChapter == null && prog.durationMs > 300_000L && prog.positionMs in 2_000L..180_000L

    Row(
        modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            if (uiState.queueSize > 1) {
                Surface(
                    onClick = onPrev,
                    enabled = uiState.queueIndex > 0,
                    shape = RoundedCornerShape(99.dp),
                    color = Color(0x99101217),
                    border = BorderStroke(0.5.dp, Color.White.copy(alpha = 0.14f))
                ) {
                    Row(Modifier.padding(horizontal = 9.dp, vertical = 4.5.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                        Icon(Icons.Rounded.SkipPrevious, null, tint = if (uiState.queueIndex > 0) Color.White else TextSecondary, modifier = Modifier.size(13.dp))
                        Text("Prev", color = if (uiState.queueIndex > 0) Color.White else TextSecondary, fontSize = 10.5.sp, fontWeight = FontWeight.Medium)
                    }
                }
            }
            if (uiState.queueSize > 1 && screenWidthDp < 520) {
                Surface(
                    onClick = onOpenQueue,
                    shape = RoundedCornerShape(99.dp),
                    color = Color(0x99101217),
                    border = BorderStroke(0.5.dp, Color.White.copy(alpha = 0.14f))
                ) {
                    Text("Episodes (${uiState.queueSize})", color = Color.White, fontSize = 10.5.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.5.dp))
                }
            }
            if (!prog.activeChapterTitle.isNullOrBlank()) {
                Surface(
                    onClick = onOpenChapters,
                    shape = RoundedCornerShape(99.dp),
                    color = Color(0xAA12141A),
                    border = BorderStroke(0.5.dp, Color.White.copy(alpha = 0.14f))
                ) {
                    Text(
                        text = prog.activeChapterTitle.orEmpty(),
                        color = Color.White,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.5.dp)
                    )
                }
            }
            if (uiState.abRepeat.pointAMs != null) {
                Surface(
                    onClick = onOpenAb,
                    shape = RoundedCornerShape(99.dp),
                    color = Color(0xBB161820),
                    border = BorderStroke(0.5.dp, NamiAmber.copy(alpha = 0.45f))
                ) {
                    val a = MediaFormatters.formatDuration(uiState.abRepeat.pointAMs)
                    val b = uiState.abRepeat.pointBMs?.let { MediaFormatters.formatDuration(it) } ?: "..."
                    Text("A–B $a→$b", color = NamiAmber, fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.5.dp))
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            if (screenWidthDp < 600) {
                uiState.activeAudioBadge?.let { badge ->
                    Surface(
                        onClick = onOpenAudio,
                        shape = RoundedCornerShape(99.dp),
                        color = Color(0x99101217),
                        border = BorderStroke(0.5.dp, NamiAmber.copy(alpha = 0.4f))
                    ) {
                        Text(badge, color = NamiAmber, fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.5.dp))
                    }
                }
            }
            if (inIntroChapter || showFallbackSkip) {
                val label = introChapter?.takeIf { inIntroChapter }?.let { "Skip ${it.title}" } ?: "Skip Intro"
                Surface(
                    onClick = onSkipIntro,
                    shape = RoundedCornerShape(99.dp),
                    color = Color(0xCCFFFFFF),
                    shadowElevation = 4.dp
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 4.5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(label, color = Color.Black, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        Icon(Icons.Rounded.FastForward, null, tint = Color.Black, modifier = Modifier.size(13.dp))
                    }
                }
            }
            if (uiState.queueSize > 1 || uiState.chapters.isNotEmpty()) {
                Surface(
                    onClick = onToggleAutoSkip,
                    shape = RoundedCornerShape(99.dp),
                    color = if (uiState.autoSkipEnabled) Color(0xCC1E2028) else Color(0x99101217),
                    border = BorderStroke(0.5.dp, if (uiState.autoSkipEnabled) NamiAmber.copy(alpha = 0.75f) else Color.White.copy(alpha = 0.14f))
                ) {
                    Row(Modifier.padding(horizontal = 9.dp, vertical = 4.5.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        Box(Modifier.size(6.dp).clip(CircleShape).background(if (uiState.autoSkipEnabled) NamiAmber else Color.White.copy(alpha = 0.35f)))
                        Text("Auto skip", color = Color.White, fontSize = 10.5.sp, fontWeight = FontWeight.Medium)
                    }
                }
            }
            if (uiState.queueSize > 1) {
                Surface(
                    onClick = onNext,
                    enabled = uiState.queueIndex + 1 < uiState.queueSize,
                    shape = RoundedCornerShape(99.dp),
                    color = Color(0x99101217),
                    border = BorderStroke(0.5.dp, Color.White.copy(alpha = 0.14f))
                ) {
                    Row(Modifier.padding(horizontal = 9.dp, vertical = 4.5.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text("Next", color = if (uiState.queueIndex + 1 < uiState.queueSize) Color.White else TextSecondary, fontSize = 10.5.sp, fontWeight = FontWeight.Medium)
                        Icon(Icons.Rounded.SkipNext, null, tint = if (uiState.queueIndex + 1 < uiState.queueSize) Color.White else TextSecondary, modifier = Modifier.size(13.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun IsolatedPlayerSeekBar(
    controller: NamiPlayerController,
    abRepeat: AbRepeatState,
    bookmarks: List<VideoBookmarkEntity>,
    chapters: List<ChapterMarker>,
    accent: Color,
    showRemainingTime: Boolean,
    isScrubbingBar: Boolean,
    scrubPosMs: Long,
    fineScrubLocked: Boolean,
    swipeSensitivity: Float,
    onToggleRemaining: () -> Unit,
    onScrubChange: (Long, String?) -> Unit,
    onScrubFinished: () -> Unit,
    onPrecisionShiftHaptic: () -> Unit
) {
    val prog by controller.progress.collectAsState()
    val safeDuration = prog.durationMs.coerceAtLeast(1L)
    val currentPos = if (isScrubbingBar) scrubPosMs else prog.positionMs
    val progressFrac = (currentPos.toFloat() / safeDuration.toFloat()).coerceIn(0f, 1f)
    val bufferedFrac = (prog.bufferedPositionMs.toFloat() / safeDuration.toFloat()).coerceIn(progressFrac, 1f)
    var lastPrecBand by remember { mutableIntStateOf(0) }

    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = MediaFormatters.formatDuration(currentPos),
            color = Color.White.copy(alpha = 0.88f),
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.width(48.dp)
        )

        Box(
            modifier = Modifier
                .weight(1f)
                .height(34.dp)
                .pointerInput(safeDuration, fineScrubLocked, swipeSensitivity) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val width = size.width.coerceAtLeast(1).toFloat()
                        val startFrac = (down.position.x / width).coerceIn(0f, 1f)
                        var accumMs = (startFrac * safeDuration).toDouble()
                        var lastX = down.position.x
                        lastPrecBand = 0
                        onPrecisionShiftHaptic()
                        onScrubChange(accumMs.toLong().coerceIn(0L, safeDuration), if (fineScrubLocked) "Fine Scrub Lock • 0.25x" else null)

                        while (true) {
                            val event = awaitPointerEvent()
                            val drag = event.changes.firstOrNull() ?: break
                            if (!drag.pressed) break

                            val liftPx = (down.position.y - drag.position.y).coerceAtLeast(0f)
                            val (band, mul, label) = when {
                                liftPx > 240f -> Triple(3, 0.10, "Fine Scrub • 0.1x")
                                liftPx > 150f -> Triple(2, 0.25, "Fine Scrub • 0.25x")
                                liftPx > 75f -> Triple(1, 0.50, "Half-Speed • 0.5x")
                                fineScrubLocked -> Triple(2, 0.25, "Fine Scrub Lock • 0.25x")
                                else -> Triple(0, 1.0, null)
                            }
                            if (band != lastPrecBand) {
                                lastPrecBand = band
                                onPrecisionShiftHaptic()
                            }
                            val dx = drag.position.x - lastX
                            lastX = drag.position.x
                            if (band == 0) {
                                val frac = (drag.position.x / width).coerceIn(0f, 1f)
                                accumMs = (frac * safeDuration).toDouble()
                            } else {
                                accumMs += (dx / width.toDouble()) * safeDuration.toDouble() * mul * swipeSensitivity.toDouble()
                            }
                            onScrubChange(accumMs.toLong().coerceIn(0L, safeDuration), label)
                            drag.consume()
                        }
                        onPrecisionShiftHaptic()
                        onScrubFinished()
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxWidth().height(24.dp)) {
                val trackH = if (isScrubbingBar) 5.dp.toPx() else 3.5.dp.toPx()
                val cy = size.height / 2f
                val w = size.width

                // Background Track
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.24f),
                    topLeft = Offset(0f, cy - trackH / 2f),
                    size = Size(w, trackH),
                    cornerRadius = CornerRadius(trackH / 2f, trackH / 2f)
                )

                // Buffered Segment
                if (bufferedFrac > progressFrac) {
                    drawRoundRect(
                        color = Color.White.copy(alpha = 0.42f),
                        topLeft = Offset(0f, cy - trackH / 2f),
                        size = Size(w * bufferedFrac, trackH),
                        cornerRadius = CornerRadius(trackH / 2f, trackH / 2f)
                    )
                }

                // Active Played Track
                if (progressFrac > 0f) {
                    drawRoundRect(
                        color = accent,
                        topLeft = Offset(0f, cy - trackH / 2f),
                        size = Size(w * progressFrac, trackH),
                        cornerRadius = CornerRadius(trackH / 2f, trackH / 2f)
                    )
                }

                // Chapter Ticks
                if (chapters.size > 1) {
                    chapters.drop(1).forEach { ch ->
                        val cFrac = (ch.startMs.toFloat() / safeDuration).coerceIn(0f, 1f)
                        val cx = w * cFrac
                        drawLine(
                            color = Color.White.copy(alpha = 0.85f),
                            start = Offset(cx, cy - 4.dp.toPx()),
                            end = Offset(cx, cy + 4.dp.toPx()),
                            strokeWidth = 2.dp.toPx()
                        )
                    }
                }

                // Bookmarks & A–B Repeat Span
                bookmarks.forEach { bm ->
                    val bFrac = (bm.positionMs.toFloat() / safeDuration).coerceIn(0f, 1f)
                    drawCircle(color = NamiAmber, radius = 3.5.dp.toPx(), center = Offset(w * bFrac, cy))
                }
                abRepeat.pointAMs?.let { aMs ->
                    val aX = w * (aMs.toFloat() / safeDuration).coerceIn(0f, 1f)
                    drawCircle(color = NamiAmber, radius = 4.5.dp.toPx(), center = Offset(aX, cy))
                    abRepeat.pointBMs?.let { bMs ->
                        val bX = w * (bMs.toFloat() / safeDuration).coerceIn(0f, 1f)
                        drawLine(NamiAmber.copy(alpha = 0.85f), Offset(aX, cy), Offset(bX, cy), strokeWidth = 4.5.dp.toPx())
                        drawCircle(color = NamiAmber, radius = 4.5.dp.toPx(), center = Offset(bX, cy))
                    }
                }

                // Glowing Playhead Thumb
                val thumbX = (w * progressFrac).coerceIn(0f, w)
                val thumbR = if (isScrubbingBar) 8.dp.toPx() else 6.dp.toPx()
                drawCircle(color = accent.copy(alpha = 0.35f), radius = thumbR + 4.dp.toPx(), center = Offset(thumbX, cy))
                drawCircle(color = Color.White, radius = thumbR, center = Offset(thumbX, cy))
            }
        }

        val rightText = if (showRemainingTime && prog.durationMs > 0L) {
            "-${MediaFormatters.formatDuration((prog.durationMs - currentPos).coerceAtLeast(0L))}"
        } else {
            MediaFormatters.formatDuration(prog.durationMs)
        }
        Text(
            text = rightText,
            color = Color.White.copy(alpha = 0.88f),
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.End,
            modifier = Modifier.width(52.dp).clickable(onClick = onToggleRemaining)
        )
    }
}

/**
 * Rich Styled ASS/SSA + Dual Simultaneous Subtitles Renderer (v5.0):
 * - Honors ASS `\an1..9` anchors, `\pos(x,y)` absolute coords, `fontScale`, `outlineColorArgb`,
 *   `\fad(in,out)` fades, underline/strikeout, and word-by-word `\k` Karaoke highlighting!
 * - Renders Secondary Dual Subtitle cleanly at Top-Center simultaneously!
 */
@Composable
private fun StyledDualSubtitleOverlay(
    controller: NamiPlayerController,
    style: SubtitleStyleConfig,
    viewportSize: IntSize,
    hudVisible: Boolean,
    modifier: Modifier = Modifier
) {
    val prog by controller.progress.collectAsState()
    val primaryCues = prog.activePrimaryCues
    val secondaryText = prog.activeSecondarySubtitleText
    if (primaryCues.isEmpty() && secondaryText.isNullOrBlank()) return

    val bottomPaddingDp = (viewportSize.height.coerceAtLeast(600) * style.bottomMarginPercent / 3f).coerceIn(14f, 220f).dp
    val composeFont = when (style.fontFamily) {
        SubtitleFontFamily.SANS -> FontFamily.SansSerif
        SubtitleFontFamily.SERIF -> FontFamily.Serif
        SubtitleFontFamily.MONOSPACE -> FontFamily.Monospace
        SubtitleFontFamily.CONDENSED -> FontFamily.SansSerif
    }

    Box(modifier = modifier) {
        if (!secondaryText.isNullOrBlank()) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(horizontal = 24.dp, vertical = if (hudVisible) 86.dp else 22.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(style.bgColorArgb).copy(alpha = style.bgAlpha.coerceAtLeast(0.45f)))
                    .padding(horizontal = 14.dp, vertical = 5.dp)
            ) {
                Text(
                    text = secondaryText,
                    textAlign = TextAlign.Center,
                    style = TextStyle(
                        color = Color(0xFFFFE66D),
                        fontSize = (style.fontSizeSp * 0.9f).coerceAtLeast(13f).sp,
                        fontFamily = composeFont,
                        fontWeight = FontWeight.SemiBold,
                        shadow = if (style.outlineEnabled) Shadow(Color.Black, Offset(1.5f, 1.5f), 3f) else null
                    )
                )
            }
        }

        val positionedCues = primaryCues.filter { it.posXFrac != null && it.posYFrac != null }
        val anchoredCues = primaryCues.filterNot { it.posXFrac != null && it.posYFrac != null }

        // Render `\pos(x,y)` positioned cues cleanly at exact normalized screen coordinates
        val density = LocalDensity.current
        positionedCues.forEach { cue ->
            val xPx = ((cue.posXFrac ?: 0.5f) * viewportSize.width).roundToInt()
            val yPx = ((cue.posYFrac ?: 0.85f) * viewportSize.height).roundToInt()
            val estHalfW = with(density) { 80.dp.toPx().roundToInt() }
            val estHalfH = with(density) { 18.dp.toPx().roundToInt() }
            Box(
                modifier = Modifier
                    .offset {
                        IntOffset(
                            (xPx - estHalfW).coerceIn(8, (viewportSize.width - estHalfW * 2).coerceAtLeast(16)),
                            (yPx - estHalfH).coerceIn(8, (viewportSize.height - estHalfH * 2).coerceAtLeast(16))
                        )
                    }
            ) {
                StyledCuePill(
                    cue = cue,
                    positionMs = prog.positionMs,
                    style = style,
                    composeFont = composeFont
                )
            }
        }

        // Standard ASS `\an1..9` grouped cues
        val groupedByAnchor = anchoredCues.groupBy { it.alignment }
        groupedByAnchor.forEach { (an, cuesAtAnchor) ->
            val alignment = when (an) {
                7 -> Alignment.TopStart
                8 -> Alignment.TopCenter
                9 -> Alignment.TopEnd
                4 -> Alignment.CenterStart
                5 -> Alignment.Center
                6 -> Alignment.CenterEnd
                1 -> Alignment.BottomStart
                3 -> Alignment.BottomEnd
                else -> Alignment.BottomCenter
            }
            val topPad = if (an in 7..9) (if (hudVisible) 96.dp else 26.dp) else 12.dp
            val botPad = if (an in 1..3) (if (hudVisible) bottomPaddingDp + 98.dp else bottomPaddingDp) else 12.dp

            Column(
                modifier = Modifier
                    .align(alignment)
                    .padding(start = 24.dp, end = 24.dp, top = topPad, bottom = botPad),
                horizontalAlignment = when (an) {
                    1, 4, 7 -> Alignment.Start
                    3, 6, 9 -> Alignment.End
                    else -> Alignment.CenterHorizontally
                },
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                cuesAtAnchor.forEach { cue ->
                    StyledCuePill(
                        cue = cue,
                        positionMs = prog.positionMs,
                        style = style,
                        composeFont = composeFont
                    )
                }
            }
        }
    }
}

@Composable
private fun StyledCuePill(
    cue: SubtitleCue,
    positionMs: Long,
    style: SubtitleStyleConfig,
    composeFont: FontFamily
) {
    // Compute `\fad(fadeIn, fadeOut)` cue alpha envelope
    val fadeAlpha = run {
        val elapsedIn = (positionMs - cue.startMs).coerceAtLeast(0L)
        val remainingOut = (cue.endMs - positionMs).coerceAtLeast(0L)
        val inAlpha = if (cue.fadeInMs > 0L) (elapsedIn.toFloat() / cue.fadeInMs.toFloat()).coerceIn(0f, 1f) else 1f
        val outAlpha = if (cue.fadeOutMs > 0L) (remainingOut.toFloat() / cue.fadeOutMs.toFloat()).coerceIn(0f, 1f) else 1f
        minOf(inAlpha, outAlpha)
    }

    val decoration = when {
        cue.underline && cue.strikeout -> TextDecoration.combine(listOf(TextDecoration.Underline, TextDecoration.LineThrough))
        cue.underline -> TextDecoration.Underline
        cue.strikeout -> TextDecoration.LineThrough
        else -> TextDecoration.None
    }
    val baseColor = Color(cue.textColorArgb ?: style.textColorArgb)
    val shadowColor = Color(cue.outlineColorArgb ?: 0xFF000000L)
    val scaledSp = (style.fontSizeSp * cue.fontScale.coerceIn(0.65f, 2.2f)).sp

    Box(
        modifier = Modifier
            .alpha(fadeAlpha)
            .clip(RoundedCornerShape(8.dp))
            .background(Color(style.bgColorArgb).copy(alpha = style.bgAlpha))
            .padding(horizontal = 14.dp, vertical = 5.dp)
    ) {
        if (cue.karaokeTokens.isNotEmpty()) {
            val elapsed = (positionMs - cue.startMs).coerceAtLeast(0L)
            var cursor = 0L
            val annotated = buildAnnotatedString {
                cue.karaokeTokens.forEach { (durMs, token) ->
                    val lit = elapsed >= cursor
                    cursor += durMs.coerceAtLeast(20L)
                    withStyle(
                        SpanStyle(
                            color = if (lit) baseColor else baseColor.copy(alpha = 0.45f),
                            shadow = if (lit && style.outlineEnabled) Shadow(shadowColor, Offset(1.5f, 1.5f), 4f) else null
                        )
                    ) {
                        append(token)
                    }
                }
            }
            Text(
                text = annotated,
                textAlign = TextAlign.Center,
                style = TextStyle(
                    fontSize = scaledSp,
                    fontFamily = composeFont,
                    fontStyle = if (cue.isItalic) FontStyle.Italic else FontStyle.Normal,
                    fontWeight = if (cue.isBold || style.bold || style.fontFamily == SubtitleFontFamily.CONDENSED) FontWeight.Bold else FontWeight.Medium,
                    textDecoration = decoration
                )
            )
        } else {
            Text(
                text = cue.text,
                textAlign = TextAlign.Center,
                style = TextStyle(
                    color = baseColor,
                    fontSize = scaledSp,
                    fontFamily = composeFont,
                    fontStyle = if (cue.isItalic) FontStyle.Italic else FontStyle.Normal,
                    fontWeight = if (cue.isBold || style.bold || style.fontFamily == SubtitleFontFamily.CONDENSED) FontWeight.Bold else FontWeight.Medium,
                    textDecoration = decoration,
                    shadow = if (style.outlineEnabled) Shadow(shadowColor, Offset(1.5f, 1.5f), 3f) else null
                )
            )
        }
    }
}

@OptIn(UnstableApi::class)
private fun applyEmbeddedSubtitleStyle(playerView: PlayerView, style: SubtitleStyleConfig) {
    val subView = playerView.subtitleView ?: return
    val tf = when (style.fontFamily) {
        SubtitleFontFamily.SANS -> if (style.bold) Typeface.DEFAULT_BOLD else Typeface.SANS_SERIF
        SubtitleFontFamily.SERIF -> Typeface.SERIF
        SubtitleFontFamily.MONOSPACE -> Typeface.MONOSPACE
        SubtitleFontFamily.CONDENSED -> Typeface.DEFAULT_BOLD
    }
    val bgColor = Color(style.bgColorArgb).copy(alpha = style.bgAlpha).toArgb()
    subView.setStyle(
        CaptionStyleCompat(
            Color(style.textColorArgb).toArgb(),
            bgColor,
            android.graphics.Color.TRANSPARENT,
            if (style.outlineEnabled) CaptionStyleCompat.EDGE_TYPE_OUTLINE else CaptionStyleCompat.EDGE_TYPE_NONE,
            android.graphics.Color.BLACK,
            tf
        )
    )
    subView.setFixedTextSize(TypedValue.COMPLEX_UNIT_SP, style.fontSizeSp)
    subView.setBottomPaddingFraction(style.bottomMarginPercent)
}

@Composable
private fun InPlayerQueueSheet(
    queue: List<QueueEntry>,
    currentIndex: Int,
    onSelectIndex: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val accent = MaterialTheme.colorScheme.primary
    val listState = androidx.compose.foundation.lazy.rememberLazyListState()

    LaunchedEffect(currentIndex) {
        if (currentIndex in queue.indices) {
            listState.scrollToItem((currentIndex - 1).coerceAtLeast(0))
        }
    }

    NamiAdaptiveSheet(
        title = "Episodes & Queue (${queue.size})",
        subtitle = "Tap any episode to play immediately",
        scrollable = false,
        onDismiss = onDismiss
    ) { isLandscape ->
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxWidth().height(if (isLandscape) 236.dp else 400.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(bottom = 12.dp)
        ) {
            itemsIndexed(
                items = queue,
                key = { idx, entry -> "${entry.uri}_$idx" }
            ) { idx, entry ->
                val isCurrent = idx == currentIndex
                val epBadge = remember(entry.title) {
                    com.namiplayer.app.data.model.EpisodeMetadataParser.extractBadge(entry.title)
                }
                val thumbReq = remember(entry.uri) {
                    coil.request.ImageRequest.Builder(context)
                        .data(entry.uri)
                        .size(256, 144)
                        .videoFramePercent(0.15)
                        .allowHardware(true)
                        .crossfade(false)
                        .build()
                }

                Surface(
                    onClick = { onSelectIndex(idx) },
                    shape = RoundedCornerShape(10.dp),
                    color = if (isCurrent) accent.copy(alpha = 0.14f) else OledCard,
                    border = BorderStroke(0.8.dp, if (isCurrent) accent else OledBorder)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Compact crisp 16:9 Episode Thumbnail
                        Box(
                            modifier = Modifier
                                .width(84.dp)
                                .aspectRatio(16f / 9f)
                                .clip(RoundedCornerShape(6.dp))
                                .background(Color(0xFF141519)),
                            contentAlignment = Alignment.Center
                        ) {
                            coil.compose.AsyncImage(
                                model = thumbReq,
                                contentDescription = entry.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .padding(3.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(if (isCurrent) accent else Color(0xCC000000))
                                    .padding(horizontal = 4.dp, vertical = 1.dp)
                            ) {
                                Text(
                                    text = "#${idx + 1}",
                                    color = Color.White,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            if (isCurrent) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(Color.Black.copy(alpha = 0.35f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        Icons.Rounded.PlayArrow,
                                        "Now Playing",
                                        tint = Color.White,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }

                        Spacer(Modifier.width(10.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                if (!epBadge.isNullOrBlank()) {
                                    Text(
                                        text = epBadge,
                                        color = if (isCurrent) accent else TextSecondary,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1
                                    )
                                }
                                if (isCurrent) {
                                    Text(
                                        text = "• Playing",
                                        color = accent,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1
                                    )
                                }
                            }
                            if (!epBadge.isNullOrBlank() || isCurrent) {
                                Spacer(Modifier.height(1.dp))
                            }
                            Text(
                                text = entry.title,
                                color = if (isCurrent) Color.White else TextPrimary,
                                fontSize = 12.5.sp,
                                lineHeight = 16.sp,
                                fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Normal,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PlayerMoreToolsSheet(
    uiState: PlayerUiState,
    onOpenEqualizer: () -> Unit,
    onOpenFilters: () -> Unit,
    onOpenAbRepeat: () -> Unit,
    onOpenSleepTimer: () -> Unit,
    onOpenAspect: () -> Unit,
    onOpenDecoder: () -> Unit,
    onStepFrame: (Boolean) -> Unit,
    onToggleNight: () -> Unit,
    onToggleMirror: () -> Unit,
    onRotate90: () -> Unit,
    onDismiss: () -> Unit
) {
    val accent = MaterialTheme.colorScheme.primary
    NamiAdaptiveSheet(
        title = "Player Tools",
        subtitle = "Audio, display, loop & frame controls",
        onDismiss = onDismiss
    ) { _ ->
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            ToolTile(Icons.Rounded.Equalizer, "EQ", uiState.equalizerConfig.enabled, accent, Modifier.weight(1f), onOpenEqualizer)
            ToolTile(Icons.Rounded.NightlightRound, "Night", uiState.isNightModeVisual, accent, Modifier.weight(1f), onToggleNight)
            ToolTile(Icons.Rounded.Bedtime, "Sleep", uiState.sleepTimerRemainingSec != null || uiState.sleepAtEndOfMedia, accent, Modifier.weight(1f), onOpenSleepTimer)
            ToolTile(Icons.Rounded.Repeat, "A–B Loop", uiState.abRepeat.pointAMs != null, accent, Modifier.weight(1f), onOpenAbRepeat)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            ToolTile(Icons.Rounded.Flip, "Mirror", uiState.isMirrored, accent, Modifier.weight(1f), onToggleMirror)
            ToolTile(Icons.Rounded.Rotate90DegreesCw, "Rotate", uiState.rotationDegrees != 0, accent, Modifier.weight(1f), onRotate90)
            ToolTile(Icons.Rounded.FilterVintage, "Filters", uiState.colorConfig.isModified, accent, Modifier.weight(1f), onOpenFilters)
            ToolTile(Icons.Rounded.Memory, uiState.decoderMode.shortLabel, uiState.decoderMode != DecoderMode.HARDWARE, accent, Modifier.weight(1f), onOpenDecoder)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            ToolTile(Icons.Rounded.AspectRatio, uiState.aspectRatioMode.label, uiState.aspectRatioMode != AspectRatioMode.FIT, accent, Modifier.weight(1f), onOpenAspect)
            ToolTile(Icons.Rounded.SkipPrevious, "-1 Frame", false, accent, Modifier.weight(1f)) { onStepFrame(false) }
            ToolTile(Icons.Rounded.SkipNext, "+1 Frame", false, accent, Modifier.weight(1f)) { onStepFrame(true) }
            ToolTile(Icons.Rounded.Cast, uiState.hdrFormatLabel ?: "SDR", uiState.hdrFormatLabel != null, accent, Modifier.weight(1f), onOpenFilters)
        }
    }
}

@Composable
private fun ToolTile(
    icon: ImageVector,
    label: String,
    active: Boolean,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(9.dp),
        color = if (active) accent.copy(alpha = 0.16f) else OledCard,
        border = BorderStroke(0.6.dp, if (active) accent.copy(alpha = 0.8f) else OledBorder),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(vertical = 7.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Icon(icon, label, tint = if (active) accent else TextPrimary, modifier = Modifier.size(17.dp))
            Text(label, color = if (active) accent else TextPrimary, fontSize = 10.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

private fun isInCenterGestureZone(x: Float, y: Float, viewport: IntSize): Boolean {
    val w = viewport.width.coerceAtLeast(1).toFloat()
    val h = viewport.height.coerceAtLeast(1).toFloat()
    val xFrac = x / w
    val yFrac = y / h
    return xFrac in 0.06f..0.94f && yFrac in 0.18f..0.76f
}

private fun applyColorGradingEffect(view: TextureView, config: VideoColorConfig) {
    if (!config.isModified) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            view.setRenderEffect(null)
        }
        view.setLayerType(View.LAYER_TYPE_NONE, null)
        return
    }

    // Cinema-grade GPU Color Grading:
    // - Uses multiplicative warm white-balance & highlight-gain dimming so pure black stays PURE OLED #000000
    //   (zero muddy orange or grey shadow lift in Night Mode!).
    val clarityContrastBoost = (if (config.sharpenEnabled) 0.16f else 0f) + (if (config.upscaleClarity) 0.12f else 0f)
    val debandSoftener = if (config.debandEnabled) -0.09f else 0f
    val debandLift = if (config.debandEnabled) 0.02f else 0f
    val toneMapBrightness = if (config.hdrToneMapEnabled) 0.06f else 0f
    val toneMapSatBoost = if (config.hdrToneMapEnabled) 1.14f else 1f
    val toneMapContrast = if (config.hdrToneMapEnabled) 0.92f else 1f

    val sat = (config.saturation * toneMapSatBoost * if (config.upscaleClarity) 1.10f else 1f).coerceIn(0f, 2.4f)
    val satMatrix = ColorMatrix().apply { setSaturation(sat) }
    val c = (config.contrast * toneMapContrast + clarityContrastBoost + debandSoftener).coerceIn(0.45f, 2.2f)

    // Negative brightness scales highlight gain cleanly (preserves deep OLED blacks); positive gently lifts exposure
    val dimGain = if (config.brightness < 0f) (1f + config.brightness * 0.72f).coerceIn(0.45f, 1f) else 1f
    val lift = (if (config.brightness > 0f) config.brightness else 0f) + toneMapBrightness + debandLift
    val t = ((-0.5f * c + 0.5f) * dimGain + lift).coerceAtLeast(-0.08f) * 255f

    // Multiplicative color temperature balance (reduces harsh blue light gently without washing out blacks)
    val w = config.warmth.coerceIn(-0.4f, 0.4f)
    val rGain = (if (w >= 0f) 1f else 1f + w * 0.22f) * dimGain
    val gGain = (1f - kotlin.math.abs(w) * 0.08f) * dimGain
    val bGain = (if (w >= 0f) 1f - w * 0.28f else 1f) * dimGain

    satMatrix.postConcat(
        ColorMatrix(
            floatArrayOf(
                c * rGain, 0f, 0f, 0f, t,
                0f, c * gGain, 0f, 0f, t,
                0f, 0f, c * bGain, 0f, t,
                0f, 0f, 0f, 1f, 0f
            )
        )
    )
    val filter = ColorMatrixColorFilter(satMatrix)

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        view.setLayerType(View.LAYER_TYPE_NONE, null)
        view.setRenderEffect(RenderEffect.createColorFilterEffect(filter))
    } else {
        val paint = Paint().apply { colorFilter = filter }
        view.setLayerType(View.LAYER_TYPE_HARDWARE, paint)
    }
}

@Composable
private fun GestureMeterPill(
    icon: ImageVector,
    label: String,
    progress: Float,
    accent: Color,
    subtitle: String? = null,
    modifier: Modifier = Modifier
) {
    Surface(modifier = modifier, shape = RoundedCornerShape(18.dp), color = GlassHudBg) {
        Column(Modifier.padding(horizontal = 22.dp, vertical = 16.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon(icon, null, tint = accent, modifier = Modifier.size(26.dp))
            Box(Modifier.width(128.dp).height(6.dp).clip(RoundedCornerShape(99.dp)).background(Color.White.copy(alpha = 0.2f))) {
                Box(Modifier.fillMaxWidth(progress.coerceIn(0f, 1f)).fillMaxHeight().clip(RoundedCornerShape(99.dp)).background(accent))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(label, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                if (subtitle != null) Text(subtitle, color = accent, fontWeight = FontWeight.ExtraBold, fontSize = 11.sp)
            }
        }
    }
}

@Composable
private fun SeekPreviewBubble(
    positionMs: Long,
    deltaMs: Long,
    thumbnail: Bitmap?,
    fineScrubBadge: String?,
    modifier: Modifier = Modifier
) {
    Surface(modifier = modifier, shape = RoundedCornerShape(14.dp), color = GlassHudBg) {
        Column(Modifier.padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
            if (!fineScrubBadge.isNullOrBlank()) {
                Surface(shape = RoundedCornerShape(99.dp), color = NamiAmber.copy(alpha = 0.2f)) {
                    Text(fineScrubBadge, color = NamiAmber, fontSize = 10.5.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 9.dp, vertical = 2.dp))
                }
            }
            if (thumbnail != null) {
                Image(bitmap = thumbnail.asImageBitmap(), contentDescription = "Preview", contentScale = ContentScale.Crop, modifier = Modifier.width(164.dp).height(92.dp).clip(RoundedCornerShape(8.dp)))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(MediaFormatters.formatDuration(positionMs), color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                if (deltaMs != 0L) {
                    val sign = if (deltaMs > 0) "+" else "-"
                    Text("[$sign${MediaFormatters.formatDuration(abs(deltaMs))}]", color = TextSecondary, fontSize = 13.sp)
                }
            }
        }
    }
}

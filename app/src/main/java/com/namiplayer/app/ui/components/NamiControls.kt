package com.namiplayer.app.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.namiplayer.app.ui.theme.OledBorder
import com.namiplayer.app.ui.theme.OledSurface
import com.namiplayer.app.ui.theme.TextPrimary
import com.namiplayer.app.ui.theme.TextSecondary
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Spring-animated interactive press scale modifier for tactile 120fps micro-feedback.
 */
fun Modifier.namiInteractiveScale(pressed: Boolean): Modifier = composed {
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.96f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "nami_scale"
    )
    this.graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

/**
 * Ultra-minimal modern underline tab bar —
 * crisp typography, slim 2dp accent underline indicator, and subtle hairline divider.
 * Replaces bulky bordered capsule wrappers across Music, Now Playing, Network, and Subtitles.
 */
@Composable
fun NamiUnderlineTabs(
    options: List<String>,
    selectedIndex: Int,
    onSelected: (Int) -> Unit,
    modifier: Modifier = Modifier,
    accent: Color = MaterialTheme.colorScheme.primary
) {
    val onBg = MaterialTheme.colorScheme.onBackground
    val muted = MaterialTheme.colorScheme.onSurfaceVariant

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            options.forEachIndexed { idx, label ->
                val selected = idx == selectedIndex
                val textColor by animateColorAsState(
                    targetValue = if (selected) onBg else muted,
                    animationSpec = spring(stiffness = Spring.StiffnessMedium),
                    label = "tab_text_$idx"
                )
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { onSelected(idx) }
                        .padding(top = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = label,
                        color = textColor,
                        fontSize = 12.5.sp,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp)
                    )
                    Spacer(Modifier.height(2.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(if (selected) 0.52f else 0f)
                            .height(2.dp)
                            .clip(CircleShape)
                            .background(if (selected) accent else Color.Transparent)
                    )
                }
            }
        }
        HorizontalDivider(
            thickness = 0.6.dp,
            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
        )
    }
}

/**
 * Slim 3dp interactive slider matching the sleek video player seekbar!
 * Completely replaces Material3 1.3's thick 16dp Expressive Slider across the entire app.
 */
@Composable
fun NamiSlimSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    steps: Int = 0,
    onValueChangeFinished: (() -> Unit)? = null,
    activeColor: Color = MaterialTheme.colorScheme.primary,
    inactiveColor: Color = Color.White.copy(alpha = 0.16f)
) {
    val span = (valueRange.endInclusive - valueRange.start).coerceAtLeast(1e-6f)
    val fraction = ((value - valueRange.start) / span).coerceIn(0f, 1f)
    var isDragging by remember { mutableStateOf(false) }

    val latestOnChange by rememberUpdatedState(onValueChange)
    val latestOnFinish by rememberUpdatedState(onValueChangeFinished)
    val latestRange by rememberUpdatedState(valueRange)
    val latestSteps by rememberUpdatedState(steps)
    val latestEnabled by rememberUpdatedState(enabled)

    val thumbRadiusDp by animateDpAsState(
        targetValue = if (isDragging) 7.dp else 5.5.dp,
        animationSpec = spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessMedium),
        label = "slim_slider_thumb"
    )

    fun mapXToValue(x: Float, widthPx: Float): Float {
        val pad = 12f
        val usable = (widthPx - pad * 2f).coerceAtLeast(1f)
        val rawFrac = ((x - pad) / usable).coerceIn(0f, 1f)
        val snappedFrac = if (latestSteps > 0) {
            val intervals = latestSteps + 1
            (rawFrac * intervals).roundToInt().toFloat() / intervals.toFloat()
        } else rawFrac
        val rng = latestRange
        return rng.start + snappedFrac * (rng.endInclusive - rng.start)
    }

    val effectiveActive = if (enabled) activeColor else activeColor.copy(alpha = 0.35f)
    val effectiveInactive = if (enabled) inactiveColor else inactiveColor.copy(alpha = 0.4f)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(28.dp)
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                detectTapGestures { offset ->
                    if (!latestEnabled) return@detectTapGestures
                    latestOnChange(mapXToValue(offset.x, size.width.toFloat()))
                    latestOnFinish?.invoke()
                }
            }
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        if (!latestEnabled) return@detectHorizontalDragGestures
                        isDragging = true
                        latestOnChange(mapXToValue(offset.x, size.width.toFloat()))
                    },
                    onDragEnd = {
                        isDragging = false
                        latestOnFinish?.invoke()
                    },
                    onDragCancel = {
                        isDragging = false
                        latestOnFinish?.invoke()
                    },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        latestOnChange(mapXToValue(change.position.x, size.width.toFloat()))
                    }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val pad = 8.dp.toPx()
            val y = size.height / 2f
            val startX = pad
            val endX = (size.width - pad).coerceAtLeast(startX + 1f)
            val thumbX = startX + (endX - startX) * fraction
            val trackPx = 3.dp.toPx()

            // Slim inactive track
            drawLine(
                color = effectiveInactive,
                start = Offset(startX, y),
                end = Offset(endX, y),
                strokeWidth = trackPx,
                cap = StrokeCap.Round
            )

            // Active accent fill
            if (thumbX > startX) {
                drawLine(
                    color = effectiveActive,
                    start = Offset(startX, y),
                    end = Offset(thumbX, y),
                    strokeWidth = trackPx,
                    cap = StrokeCap.Round
                )
            }

            val r = thumbRadiusDp.toPx()
            if (isDragging) {
                drawCircle(
                    color = effectiveActive.copy(alpha = 0.24f),
                    radius = r + 4.dp.toPx(),
                    center = Offset(thumbX, y)
                )
            }
            drawCircle(
                color = if (enabled) Color.White else Color.White.copy(alpha = 0.5f),
                radius = r,
                center = Offset(thumbX, y)
            )
        }
    }
}

/**
 * Slim 3dp dual-thumb RangeSlider matching NamiSlimSlider (for Clip Studio Start/End selection).
 */
@Composable
fun NamiSlimRangeSlider(
    value: ClosedFloatingPointRange<Float>,
    onValueChange: (ClosedFloatingPointRange<Float>) -> Unit,
    modifier: Modifier = Modifier,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    activeColor: Color = MaterialTheme.colorScheme.primary,
    inactiveColor: Color = Color.White.copy(alpha = 0.16f)
) {
    val span = (valueRange.endInclusive - valueRange.start).coerceAtLeast(1e-6f)
    val startFrac = ((value.start - valueRange.start) / span).coerceIn(0f, 1f)
    val endFrac = ((value.endInclusive - valueRange.start) / span).coerceIn(startFrac, 1f)

    val latestValue by rememberUpdatedState(value)
    val latestRange by rememberUpdatedState(valueRange)
    val latestOnChange by rememberUpdatedState(onValueChange)
    var activeThumb by remember { mutableStateOf<Int?>(null) } // 0 = start, 1 = end

    fun xToVal(x: Float, widthPx: Float): Float {
        val pad = 12f
        val usable = (widthPx - pad * 2f).coerceAtLeast(1f)
        val frac = ((x - pad) / usable).coerceIn(0f, 1f)
        val r = latestRange
        return r.start + frac * (r.endInclusive - r.start)
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(30.dp)
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        val v = xToVal(offset.x, size.width.toFloat())
                        val cur = latestValue
                        val distStart = abs(v - cur.start)
                        val distEnd = abs(v - cur.endInclusive)
                        activeThumb = if (distStart <= distEnd) 0 else 1
                        if (activeThumb == 0) {
                            latestOnChange(v.coerceAtMost(cur.endInclusive)..cur.endInclusive)
                        } else {
                            latestOnChange(cur.start..v.coerceAtLeast(cur.start))
                        }
                    },
                    onDragEnd = { activeThumb = null },
                    onDragCancel = { activeThumb = null },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        val v = xToVal(change.position.x, size.width.toFloat())
                        val cur = latestValue
                        if (activeThumb == 0) {
                            latestOnChange(v.coerceIn(latestRange.start, cur.endInclusive)..cur.endInclusive)
                        } else if (activeThumb == 1) {
                            latestOnChange(cur.start..v.coerceIn(cur.start, latestRange.endInclusive))
                        }
                    }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val pad = 8.dp.toPx()
            val y = size.height / 2f
            val leftX = pad
            val rightX = (size.width - pad).coerceAtLeast(leftX + 1f)
            val sX = leftX + (rightX - leftX) * startFrac
            val eX = leftX + (rightX - leftX) * endFrac
            val trackPx = 3.dp.toPx()

            drawLine(
                color = inactiveColor,
                start = Offset(leftX, y),
                end = Offset(rightX, y),
                strokeWidth = trackPx,
                cap = StrokeCap.Round
            )
            drawLine(
                color = activeColor,
                start = Offset(sX, y),
                end = Offset(eX, y),
                strokeWidth = trackPx,
                cap = StrokeCap.Round
            )

            val rStart = if (activeThumb == 0) 7.dp.toPx() else 5.5.dp.toPx()
            val rEnd = if (activeThumb == 1) 7.dp.toPx() else 5.5.dp.toPx()
            drawCircle(color = Color.White, radius = rStart, center = Offset(sX, y))
            drawCircle(color = Color.White, radius = rEnd, center = Offset(eX, y))
        }
    }
}

/**
 * Compact interactive pill segment button for minimal segmented tabs & filters.
 */
@Composable
fun NamiPillSegment(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    accent: Color = MaterialTheme.colorScheme.primary
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(99.dp),
        color = if (selected) accent.copy(alpha = 0.18f) else Color.Transparent,
        border = if (selected) BorderStroke(0.7.dp, accent.copy(alpha = 0.65f)) else null,
        modifier = modifier
    ) {
        Text(
            text = label,
            color = if (selected) Color.White else TextSecondary,
            fontSize = 11.5.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
        )
    }
}

/**
 * Minimal unified segmented pill bar.
 */
@Composable
fun NamiPillSegment(
    options: List<String>,
    selectedIndex: Int,
    onSelected: (Int) -> Unit,
    modifier: Modifier = Modifier,
    accent: Color = MaterialTheme.colorScheme.primary
) {
    Surface(
        shape = RoundedCornerShape(99.dp),
        color = Color(0xFF141417),
        border = BorderStroke(0.6.dp, OledBorder),
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(2.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            options.forEachIndexed { idx, label ->
                NamiPillSegment(
                    label = label,
                    selected = idx == selectedIndex,
                    onClick = { onSelected(idx) },
                    accent = accent,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

/**
 * Sleek spring-animated minimal switch (40x22dp track, 16dp elevated white thumb).
 * Pass [onCheckedChange] = null when wrapped inside a parent row with Modifier.toggleable(...)
 * so parent rows never conflict with nested clickables!
 */
@Composable
fun NamiSwitch(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    accent: Color = MaterialTheme.colorScheme.primary
) {
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val offTrack = MaterialTheme.colorScheme.surfaceContainerHighest
    val offBorder = MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)

    val trackColor by animateColorAsState(
        targetValue = if (checked) accent else offTrack,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "nami_switch_track"
    )
    val borderColor by animateColorAsState(
        targetValue = if (checked) accent else offBorder,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "nami_switch_border"
    )
    val thumbOffset by animateDpAsState(
        targetValue = if (checked) 20.dp else 3.dp,
        animationSpec = spring(dampingRatio = 0.74f, stiffness = Spring.StiffnessMedium),
        label = "nami_switch_thumb"
    )

    val toggleModifier = if (onCheckedChange != null) {
        Modifier.toggleable(
            value = checked,
            interactionSource = interactionSource,
            indication = null,
            role = Role.Switch,
            onValueChange = { next ->
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onCheckedChange(next)
            }
        )
    } else Modifier

    Box(
        modifier = modifier
            .size(width = 40.dp, height = 22.dp)
            .clip(CircleShape)
            .background(trackColor)
            .border(0.8.dp, borderColor, CircleShape)
            .then(toggleModifier),
        contentAlignment = Alignment.CenterStart
    ) {
        Box(
            modifier = Modifier
                .offset(x = thumbOffset)
                .size(16.dp)
                .shadow(elevation = 1.5.dp, shape = CircleShape)
                .clip(CircleShape)
                .background(Color.White)
        )
    }
}

/**
 * Compact 32dp minimal pill button replacing bulky 48dp Material3 OutlinedButtons inside sheets.
 */
@Composable
fun NamiCompactButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    emphasized: Boolean = false,
    accent: Color = MaterialTheme.colorScheme.primary
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(9.dp),
        color = if (emphasized) accent.copy(alpha = 0.16f) else Color(0xFF15161A),
        border = BorderStroke(0.6.dp, if (emphasized) accent.copy(alpha = 0.7f) else OledBorder),
        modifier = modifier.height(32.dp)
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 8.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = text,
                color = if (emphasized) accent else TextPrimary,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Sleek compact 34dp inline search capsule designed to sit right inside top bars
 * between the app title ("Nami Player" / "Music") and right action icons (Cast, EQ, More).
 */
@Composable
fun NamiInlineSearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String = "Search...",
    modifier: Modifier = Modifier,
    darkSurface: Boolean = false
) {
    val accent = MaterialTheme.colorScheme.primary
    val bgColor = if (darkSurface) Color(0xFF141418) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
    val borderColor = if (query.isNotEmpty()) accent.copy(alpha = 0.65f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.32f)
    val textColor = if (darkSurface) Color.White else MaterialTheme.colorScheme.onBackground
    val hintColor = if (darkSurface) TextSecondary else MaterialTheme.colorScheme.onSurfaceVariant

    Surface(
        shape = RoundedCornerShape(99.dp),
        color = bgColor,
        border = BorderStroke(0.6.dp, borderColor),
        modifier = modifier.height(34.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = androidx.compose.material.icons.Icons.Rounded.Search,
                contentDescription = "Search",
                tint = if (query.isNotEmpty()) accent else hintColor,
                modifier = Modifier.size(16.dp)
            )
            Spacer(Modifier.width(6.dp))
            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.CenterStart
            ) {
                if (query.isEmpty()) {
                    Text(
                        text = placeholder,
                        color = hintColor,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                androidx.compose.foundation.text.BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    singleLine = true,
                    textStyle = androidx.compose.ui.text.TextStyle(
                        color = textColor,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Normal
                    ),
                    cursorBrush = androidx.compose.ui.graphics.SolidColor(accent),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            if (query.isNotEmpty()) {
                Spacer(Modifier.width(4.dp))
                Box(
                    modifier = Modifier
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(hintColor.copy(alpha = 0.18f))
                        .clickable { onQueryChange("") },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Clear search",
                        tint = textColor,
                        modifier = Modifier.size(12.dp)
                    )
                }
            }
        }
    }
}

/**
 * Sleek 18dp minimal radio indicator without Material3's bloated 48dp minimum touch padding.
 */
@Composable
fun NamiRadioDot(
    selected: Boolean,
    accent: Color = MaterialTheme.colorScheme.primary
) {
    Box(
        modifier = Modifier
            .size(18.dp)
            .clip(CircleShape)
            .border(
                width = if (selected) 1.8.dp else 1.2.dp,
                color = if (selected) accent else TextSecondary.copy(alpha = 0.65f),
                shape = CircleShape
            ),
        contentAlignment = Alignment.Center
    ) {
        if (selected) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(accent)
            )
        }
    }
}

/**
 * Sleek 18dp minimal checkbox indicator without Material3's bloated 48dp minimum touch padding.
 */
@Composable
fun NamiCheckBoxMini(
    checked: Boolean,
    accent: Color = MaterialTheme.colorScheme.primary
) {
    Box(
        modifier = Modifier
            .size(18.dp)
            .clip(RoundedCornerShape(5.dp))
            .background(if (checked) accent else Color.Transparent)
            .border(
                width = 1.2.dp,
                color = if (checked) accent else TextSecondary.copy(alpha = 0.65f),
                shape = RoundedCornerShape(5.dp)
            ),
        contentAlignment = Alignment.Center
    ) {
        if (checked) {
            Text("✓", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }
    }
}

/**
 * Adaptive Landscape-Aware Popup Container (v5.4.0):
 * - Portrait: Expanded ModalBottomSheet (`skipPartiallyExpanded = true`) with compact header.
 * - Landscape: Sleek wide floating dialog (`0.82f` width up to 640dp, up to `0.90f` height)
 *   with hidden system bars and strict `weight(1f, fill = false)` body bounds so the top
 *   never clips beneath the header divider!
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NamiAdaptiveSheet(
    title: String,
    subtitle: String? = null,
    onDismiss: () -> Unit,
    headerAction: @Composable (() -> Unit)? = null,
    scrollable: Boolean = true,
    maxPortraitHeightDp: Int = 580,
    content: @Composable ColumnScope.(isLandscape: Boolean) -> Unit
) {
    val cfg = LocalConfiguration.current
    val isLandscape = cfg.screenWidthDp > cfg.screenHeightDp

    if (isLandscape) {
        val maxH = (cfg.screenHeightDp * 0.90f).toInt().coerceAtLeast(240).dp
        Dialog(
            onDismissRequest = onDismiss,
            properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
        ) {
            val view = LocalView.current
            SideEffect {
                runCatching {
                    val dialogWindow = (view.parent as? DialogWindowProvider)?.window
                    if (dialogWindow != null) {
                        val insets = WindowCompat.getInsetsController(dialogWindow, dialogWindow.decorView)
                        insets.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                        insets.hide(WindowInsetsCompat.Type.systemBars())
                    }
                }
            }

            Surface(
                modifier = Modifier
                    .fillMaxWidth(0.82f)
                    .widthIn(max = 640.dp)
                    .heightIn(max = maxH),
                shape = RoundedCornerShape(14.dp),
                color = OledSurface,
                border = BorderStroke(0.6.dp, OledBorder)
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    AdaptiveSheetHeader(
                        title = title,
                        subtitle = subtitle,
                        headerAction = headerAction,
                        onDismiss = onDismiss
                    )
                    HorizontalDivider(thickness = 0.5.dp, color = OledBorder)
                    val bodyModifier = if (scrollable) {
                        Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false)
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    } else {
                        Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false)
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    }
                    Column(
                        modifier = bodyModifier,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        content(true)
                    }
                }
            }
        }
    } else {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = onDismiss,
            sheetState = sheetState,
            containerColor = OledSurface,
            dragHandle = {
                Box(
                    modifier = Modifier
                        .padding(top = 8.dp, bottom = 3.dp)
                        .width(30.dp)
                        .height(3.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF34343B))
                )
            }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = maxPortraitHeightDp.dp)
                    .navigationBarsPadding()
            ) {
                AdaptiveSheetHeader(
                    title = title,
                    subtitle = subtitle,
                    headerAction = headerAction,
                    onDismiss = onDismiss
                )
                HorizontalDivider(thickness = 0.5.dp, color = OledBorder)
                val bodyModifier = if (scrollable) {
                    Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                        .padding(bottom = 10.dp)
                } else {
                    Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                        .padding(bottom = 10.dp)
                }
                Column(
                    modifier = bodyModifier,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    content(false)
                }
            }
        }
    }
}

@Composable
private fun AdaptiveSheetHeader(
    title: String,
    subtitle: String?,
    headerAction: @Composable (() -> Unit)?,
    onDismiss: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 14.dp, end = 6.dp, top = 5.dp, bottom = 5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = TextPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    color = TextSecondary,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (headerAction != null) {
            headerAction()
            Spacer(Modifier.width(4.dp))
        }
        IconButton(onClick = onDismiss, modifier = Modifier.size(30.dp)) {
            Icon(Icons.Rounded.Close, "Close", tint = TextSecondary, modifier = Modifier.size(17.dp))
        }
    }
}

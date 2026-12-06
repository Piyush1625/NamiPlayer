package com.namiplayer.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.namiplayer.app.data.model.EqualizerConfig
import com.namiplayer.app.data.model.EqualizerPreset
import com.namiplayer.app.player.NamiDspAudioProcessor
import com.namiplayer.app.ui.theme.OledBorder
import com.namiplayer.app.ui.theme.OledCard
import com.namiplayer.app.ui.theme.TextPrimary
import com.namiplayer.app.ui.theme.TextSecondary
import kotlin.math.roundToInt

/**
 * Nami Audiophile 10-Band DSP Equalizer Studio (v5.0):
 * - NamiAdaptiveSheet with 2-column 10-Band EQ grid (31Hz..500Hz | 1kHz..16kHz) so every setting fits cleanly!
 * - True 10-Band Peaking Biquad IIR EQ + ReplayGain Normalization + Live Frequency Curve
 * - Preamp (-12..+12dB), L/R Stereo Balance, 200% Volume Booster, Bass Boost, 3D Surround
 * - Dialogue Voice Boost, Mono Downmix, Night Normalization & Crossfade (0..12s)
 */
@Composable
fun EqualizerSheet(
    config: EqualizerConfig,
    bandFrequenciesHz: List<Int> = NamiDspAudioProcessor.BAND_FREQUENCIES_HZ,
    showCrossfade: Boolean = false,
    onUpdate: (EqualizerConfig) -> Unit,
    onDismiss: () -> Unit
) {
    val accent = MaterialTheme.colorScheme.primary
    val bands = config.normalized10BandLevelsMb()
    val freqs = if (bandFrequenciesHz.size == 10) bandFrequenciesHz else NamiDspAudioProcessor.BAND_FREQUENCIES_HZ

    NamiAdaptiveSheet(
        title = "Nami 10-Band DSP Studio",
        subtitle = "Biquad EQ • ReplayGain • Preamp • Balance • 200% Boost",
        onDismiss = onDismiss,
        headerAction = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = { onUpdate(EqualizerConfig(enabled = false)) }) {
                    Text("Reset", color = accent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
                NamiSwitch(
                    checked = config.enabled,
                    onCheckedChange = { onUpdate(config.copy(enabled = it)) },
                    accent = accent
                )
            }
        }
    ) { isLandscape ->
        // Live 10-Band EQ Frequency Response Curve
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = OledCard,
            border = BorderStroke(0.8.dp, OledBorder),
            modifier = Modifier.fillMaxWidth().height(if (isLandscape) 66.dp else 80.dp)
        ) {
            EqResponseCurveCanvas(
                bandsMb = bands,
                enabled = config.enabled,
                accent = accent,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp)
            )
        }

        // Preset chips
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(vertical = 2.dp)
        ) {
            items(EqualizerPreset.entries) { preset ->
                NamiGlassChip(
                    label = preset.label,
                    selected = config.preset == preset,
                    onClick = {
                        onUpdate(
                            config.copy(
                                enabled = true,
                                preset = preset,
                                bandLevelsMb = if (preset == EqualizerPreset.CUSTOM) bands else preset.bandLevelsMb
                            )
                        )
                    }
                )
            }
        }

        // Compact 2-Column 10-Band Parametric EQ Grid (31Hz..500Hz on left | 1kHz..16kHz on right)
        Text("10-Band Biquad EQ", style = MaterialTheme.typography.labelLarge, color = TextSecondary, fontWeight = FontWeight.SemiBold)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                for (idx in 0 until 5) {
                    EqBandSliderRow(freqs[idx], bands[idx], accent) { newVal ->
                        val updated = bands.toMutableList()
                        updated[idx] = newVal
                        onUpdate(config.copy(enabled = true, preset = EqualizerPreset.CUSTOM, bandLevelsMb = updated))
                    }
                }
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                for (idx in 5 until 10) {
                    EqBandSliderRow(freqs[idx], bands[idx], accent) { newVal ->
                        val updated = bands.toMutableList()
                        updated[idx] = newVal
                        onUpdate(config.copy(enabled = true, preset = EqualizerPreset.CUSTOM, bandLevelsMb = updated))
                    }
                }
            }
        }

        HorizontalDivider(color = OledBorder)

        // Preamp & L/R Balance side by side
        val balLabel = when {
            config.stereoBalance < -0.05f -> "L ${(-config.stereoBalance * 100).roundToInt()}%"
            config.stereoBalance > 0.05f -> "R ${(config.stereoBalance * 100).roundToInt()}%"
            else -> "Center"
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            EffectSliderRow(
                label = "Preamp",
                valueText = if (config.preampDb >= 0f) String.format("+%.1fdB", config.preampDb) else String.format("%.1fdB", config.preampDb),
                value = config.preampDb,
                range = -12f..12f,
                accent = accent,
                modifier = Modifier.weight(1f),
                onChange = { onUpdate(config.copy(enabled = true, preampDb = (it * 2).roundToInt() / 2f)) }
            )
            EffectSliderRow(
                label = "Balance",
                valueText = balLabel,
                value = config.stereoBalance,
                range = -1f..1f,
                accent = accent,
                modifier = Modifier.weight(1f),
                onChange = {
                    val snapped = if (kotlin.math.abs(it) < 0.06f) 0f else it
                    onUpdate(config.copy(stereoBalance = snapped))
                }
            )
        }

        // Loudness Booster, Bass Boost, Virtualizer
        val boostPercent = 100 + ((config.loudnessGainMb / 1500f) * 100f).roundToInt()
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            EffectSliderRow(
                label = "Volume Boost",
                valueText = "$boostPercent%",
                value = config.loudnessGainMb.toFloat(),
                range = 0f..1500f,
                accent = accent,
                modifier = Modifier.weight(1f),
                onChange = { onUpdate(config.copy(loudnessGainMb = it.roundToInt())) }
            )
            EffectSliderRow(
                label = "Bass Boost",
                valueText = "${config.bassBoostStrength / 10}%",
                value = config.bassBoostStrength.toFloat(),
                range = 0f..1000f,
                accent = accent,
                modifier = Modifier.weight(1f),
                onChange = { onUpdate(config.copy(enabled = true, bassBoostStrength = it.roundToInt())) }
            )
        }
        EffectSliderRow(
            label = "Surround / 3D Virtualizer",
            valueText = "${config.virtualizerStrength / 10}%",
            value = config.virtualizerStrength.toFloat(),
            range = 0f..1000f,
            accent = accent,
            onChange = { onUpdate(config.copy(enabled = true, virtualizerStrength = it.roundToInt())) }
        )

        if (showCrossfade) {
            HorizontalDivider(color = OledBorder)
            Text("Gapless & Crossfade", style = MaterialTheme.typography.labelLarge, color = TextPrimary, fontWeight = FontWeight.SemiBold)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(listOf(0, 2, 4, 6, 8, 12)) { sec ->
                    NamiGlassChip(
                        label = if (sec == 0) "Gapless Only" else "${sec}s Fade",
                        selected = config.crossfadeSeconds == sec,
                        onClick = { onUpdate(config.copy(crossfadeSeconds = sec)) }
                    )
                }
            }
        }

        HorizontalDivider(color = OledBorder)

        DspSwitchRow(
            title = "ReplayGain Loudness Normalization",
            subtitle = "Levels track-to-track volume automatically from FLAC/MP3 ReplayGain tags",
            checked = config.replayGainEnabled,
            accent = accent,
            onCheckedChange = { onUpdate(config.copy(replayGainEnabled = it)) }
        )
        DspSwitchRow(
            title = "Dialogue Voice Boost",
            subtitle = "Lifts vocal presence & gently compresses quiet speech",
            checked = config.dialogueBoost,
            accent = accent,
            onCheckedChange = { onUpdate(config.copy(dialogueBoost = it)) }
        )
        DspSwitchRow(
            title = "Mono Audio Downmix",
            subtitle = "Combines Left & Right channels for single-earbud listening",
            checked = config.monoDownmix,
            accent = accent,
            onCheckedChange = { onUpdate(config.copy(monoDownmix = it)) }
        )
        DspSwitchRow(
            title = "Night Audio Normalization",
            subtitle = "Softens booming bass & enhances voices for late-night watching",
            checked = config.nightAudioMode,
            accent = accent,
            onCheckedChange = { onUpdate(config.copy(nightAudioMode = it)) }
        )
    }
}

@Composable
private fun EqBandSliderRow(
    hz: Int,
    levelMb: Int,
    accent: Color,
    onChangeMb: (Int) -> Unit
) {
    val freqLabel = if (hz >= 1000) "${hz / 1000}k" else "${hz}Hz"
    val db = levelMb / 100f
    Column {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(freqLabel, fontSize = 11.5.sp, fontWeight = FontWeight.Medium, color = TextPrimary)
            Text(
                text = if (db >= 0f) String.format("+%.1f", db) else String.format("%.1f", db),
                fontSize = 11.sp,
                color = accent,
                fontWeight = FontWeight.SemiBold
            )
        }
        NamiSlimSlider(
            value = levelMb.toFloat(),
            onValueChange = { onChangeMb(it.roundToInt()) },
            valueRange = -1200f..1200f,
            activeColor = accent,
            inactiveColor = OledBorder
        )
    }
}

@Composable
private fun EqResponseCurveCanvas(
    bandsMb: List<Int>,
    enabled: Boolean,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val lineColor = if (enabled) accent else TextSecondary.copy(alpha = 0.45f)
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val midY = h / 2f

        drawLine(
            color = Color.White.copy(alpha = 0.12f),
            start = Offset(0f, midY),
            end = Offset(w, midY),
            strokeWidth = 1.5f
        )

        val count = bandsMb.size.coerceAtLeast(2)
        val points = bandsMb.mapIndexed { idx, mb ->
            val x = (idx.toFloat() / (count - 1).toFloat()) * w
            val norm = (mb.toFloat() / 1200f).coerceIn(-1f, 1f)
            val y = midY - (norm * (h * 0.42f))
            Offset(x, y)
        }

        val strokePath = Path().apply {
            moveTo(points.first().x, points.first().y)
            for (i in 0 until points.lastIndex) {
                val p0 = points[i]
                val p1 = points[i + 1]
                val cx = (p0.x + p1.x) / 2f
                cubicTo(cx, p0.y, cx, p1.y, p1.x, p1.y)
            }
        }

        val fillPath = Path().apply {
            addPath(strokePath)
            lineTo(points.last().x, h)
            lineTo(points.first().x, h)
            close()
        }

        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(listOf(lineColor.copy(alpha = 0.28f), Color.Transparent))
        )
        drawPath(
            path = strokePath,
            color = lineColor,
            style = Stroke(width = 4.5f, cap = StrokeCap.Round)
        )
        points.forEach { pt ->
            drawCircle(color = Color.White, radius = 4.5f, center = pt)
            drawCircle(color = lineColor, radius = 2.5f, center = pt)
        }
    }
}

@Composable
private fun DspSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    accent: Color,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .toggleable(value = checked, role = Role.Switch, onValueChange = onCheckedChange)
            .padding(vertical = 3.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
            Text(title, fontSize = 12.5.sp, fontWeight = FontWeight.Medium, color = TextPrimary)
            Text(subtitle, fontSize = 10.5.sp, color = TextSecondary, lineHeight = 13.5.sp)
        }
        NamiSwitch(checked = checked, onCheckedChange = null, accent = accent)
    }
}

@Composable
private fun EffectSliderRow(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    accent: Color,
    modifier: Modifier = Modifier,
    onChange: (Float) -> Unit
) {
    Column(modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(label, fontSize = 12.5.sp, fontWeight = FontWeight.Medium, color = TextPrimary)
            Text(valueText, fontSize = 12.sp, color = accent, fontWeight = FontWeight.SemiBold)
        }
        NamiSlimSlider(
            value = value,
            onValueChange = onChange,
            valueRange = range,
            activeColor = accent,
            inactiveColor = OledBorder
        )
    }
}

package com.namiplayer.app.ui.screens.music

import android.content.Context
import android.graphics.drawable.BitmapDrawable
import android.net.Uri
import androidx.compose.ui.graphics.Color
import androidx.palette.graphics.Palette
import coil.ImageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class DynamicOledPalette(
    val glowColor: Color = Color(0xFF3B82F6),
    val accentColor: Color = Color.White,
    val isExtracted: Boolean = false
)

/**
 * Extracts a refined, OLED-safe ambient glow color from album artwork using AndroidX Palette.
 * Keeps Pure Black #000000 backgrounds untouched while softly illuminating artwork & playhead rings.
 */
object AlbumPaletteExtractor {

    suspend fun extract(context: Context, artworkUri: Uri?): DynamicOledPalette = withContext(Dispatchers.IO) {
        if (artworkUri == null) return@withContext DynamicOledPalette()
        runCatching {
            val loader = ImageLoader(context)
            val req = ImageRequest.Builder(context)
                .data(artworkUri)
                .size(160, 160)
                .allowHardware(false) // Required so Palette can read pixels
                .build()
            val result = loader.execute(req) as? SuccessResult ?: return@runCatching DynamicOledPalette()
            val bitmap = (result.drawable as? BitmapDrawable)?.bitmap ?: return@runCatching DynamicOledPalette()

            val palette = Palette.from(bitmap).maximumColorCount(12).generate()
            val swatch = palette.vibrantSwatch
                ?: palette.lightVibrantSwatch
                ?: palette.dominantSwatch
                ?: palette.mutedSwatch

            if (swatch != null) {
                val rgb = swatch.rgb
                val r = ((rgb ushr 16) and 0xFF) / 255f
                val g = ((rgb ushr 8) and 0xFF) / 255f
                val b = (rgb and 0xFF) / 255f
                // Boost overly dark colors slightly so ambient OLED radial halo stays visible & classy
                val maxCh = maxOf(r, g, b).coerceAtLeast(0.01f)
                val lift = if (maxCh < 0.45f) 0.55f / maxCh else 1f
                val glow = Color(
                    red = (r * lift).coerceIn(0f, 1f),
                    green = (g * lift).coerceIn(0f, 1f),
                    blue = (b * lift).coerceIn(0f, 1f),
                    alpha = 1f
                )
                val brightAccent = Color(
                    red = (r * 0.45f + 0.55f).coerceIn(0f, 1f),
                    green = (g * 0.45f + 0.55f).coerceIn(0f, 1f),
                    blue = (b * 0.45f + 0.55f).coerceIn(0f, 1f),
                    alpha = 1f
                )
                DynamicOledPalette(glowColor = glow, accentColor = brightAccent, isExtracted = true)
            } else {
                DynamicOledPalette()
            }
        }.getOrDefault(DynamicOledPalette())
    }
}

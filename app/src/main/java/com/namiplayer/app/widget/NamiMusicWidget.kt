package com.namiplayer.app.widget

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.LinearProgressIndicator
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.ContentScale
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.namiplayer.app.MainActivity
import com.namiplayer.app.player.NamiPlaybackService

private val PARAM_CMD = ActionParameters.Key<String>("cmd")

/**
 * Pure Black #000000 OLED Jetpack Glance Home Screen Music Widget (v5.0):
 * Shows real cached Album Artwork, active track title/artist, Hi-Res badge,
 * sleek progress bar, and instant Prev / Play-Pause / Next controls.
 */
class NamiMusicWidget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val snapshot = NamiWidgetStateStore.read(context)
        provideContent {
            NamiMusicWidgetContent(snapshot)
        }
    }
}

@Composable
private fun NamiMusicWidgetContent(snapshot: MusicWidgetSnapshot) {
    val pureBlack = ColorProvider(Color(0xFF000000))
    val cardSurface = ColorProvider(Color(0xFF141519))
    val pillBg = ColorProvider(Color(0xFF22242B))
    val trackBg = ColorProvider(Color(0xFF202229))
    val primaryText = ColorProvider(Color(0xFFFFFFFF))
    val secondaryText = ColorProvider(Color(0xFF9EA2AB))
    val accentBlue = ColorProvider(Color(0xFF3B82F6))

    val artBitmap = snapshot.artworkPath?.let { path ->
        runCatching { BitmapFactory.decodeFile(path) }.getOrNull()
    }

    Box(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(pureBlack)
            .cornerRadius(20.dp)
            .clickable(actionStartActivity<MainActivity>())
    ) {
        Column(modifier = GlanceModifier.fillMaxSize()) {
            Column(
                modifier = GlanceModifier
                    .defaultWeight()
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.Vertical.CenterVertically
            ) {
                Row(
                    modifier = GlanceModifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Vertical.CenterVertically
                ) {
                    Box(
                        modifier = GlanceModifier
                            .size(46.dp)
                            .background(cardSurface)
                            .cornerRadius(12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        if (artBitmap != null) {
                            Image(
                                provider = ImageProvider(artBitmap),
                                contentDescription = snapshot.title,
                                contentScale = ContentScale.Crop,
                                modifier = GlanceModifier.fillMaxSize().cornerRadius(12.dp)
                            )
                        } else {
                            Text(
                                text = "♪",
                                style = TextStyle(color = accentBlue, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                            )
                        }
                    }

                    Spacer(GlanceModifier.width(10.dp))

                    Column(modifier = GlanceModifier.defaultWeight()) {
                        Text(
                            text = snapshot.title,
                            maxLines = 1,
                            style = TextStyle(color = primaryText, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        )
                        Spacer(GlanceModifier.height(2.dp))
                        Text(
                            text = snapshot.artist,
                            maxLines = 1,
                            style = TextStyle(color = secondaryText, fontSize = 11.5.sp)
                        )
                    }

                    Spacer(GlanceModifier.width(6.dp))

                    Box(
                        modifier = GlanceModifier
                            .background(pillBg)
                            .cornerRadius(8.dp)
                            .padding(horizontal = 7.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = snapshot.qualityBadge,
                            style = TextStyle(color = primaryText, fontSize = 9.5.sp, fontWeight = FontWeight.Bold)
                        )
                    }
                }

                Spacer(GlanceModifier.height(10.dp))

                Row(
                    modifier = GlanceModifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.Horizontal.CenterHorizontally,
                    verticalAlignment = Alignment.Vertical.CenterVertically
                ) {
                    WidgetControlButton("⏮", "PREV")
                    Spacer(GlanceModifier.width(14.dp))
                    Box(
                        modifier = GlanceModifier
                            .background(accentBlue)
                            .cornerRadius(99.dp)
                            .clickable(
                                actionRunCallback<NamiWidgetMediaAction>(
                                    actionParametersOf(PARAM_CMD to "TOGGLE")
                                )
                            )
                            .padding(horizontal = 20.dp, vertical = 6.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (snapshot.isPlaying) "⏸  Pause" else "▶  Play",
                            style = TextStyle(color = primaryText, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                        )
                    }
                    Spacer(GlanceModifier.width(14.dp))
                    WidgetControlButton("⏭", "NEXT")
                }
            }

            LinearProgressIndicator(
                progress = snapshot.progressFraction.coerceIn(0f, 1f),
                modifier = GlanceModifier.fillMaxWidth().height(3.dp),
                color = accentBlue,
                backgroundColor = trackBg
            )
        }
    }
}

@Composable
private fun WidgetControlButton(symbol: String, command: String) {
    Box(
        modifier = GlanceModifier
            .size(36.dp)
            .background(ColorProvider(Color(0xFF1A1B20)))
            .cornerRadius(18.dp)
            .clickable(
                actionRunCallback<NamiWidgetMediaAction>(
                    actionParametersOf(PARAM_CMD to command)
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = symbol,
            style = TextStyle(color = ColorProvider(Color.White), fontSize = 14.sp, fontWeight = FontWeight.Bold)
        )
    }
}

class NamiWidgetMediaAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val cmd = parameters[PARAM_CMD] ?: "TOGGLE"
        val intent = Intent(context, NamiWidgetCommandReceiver::class.java).apply {
            action = NamiWidgetCommandReceiver.ACTION_WIDGET_MEDIA_CMD
            putExtra(NamiWidgetCommandReceiver.EXTRA_CMD, cmd)
        }
        context.sendBroadcast(intent)
    }
}

class NamiWidgetCommandReceiver : BroadcastReceiver() {
    companion object {
        const val ACTION_WIDGET_MEDIA_CMD = "com.namiplayer.app.ACTION_WIDGET_MEDIA_CMD"
        const val EXTRA_CMD = "extra_cmd"
    }

    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != ACTION_WIDGET_MEDIA_CMD) return
        val cmd = intent.getStringExtra(EXTRA_CMD) ?: return
        NamiPlaybackService.dispatchWidgetCommand(context, cmd)
    }
}

class NamiMusicWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = NamiMusicWidget()
}

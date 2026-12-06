package com.namiplayer.app.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.namiplayer.app.data.model.MediaMetadataInfo
import com.namiplayer.app.ui.theme.OledBorder
import com.namiplayer.app.ui.theme.TextPrimary
import com.namiplayer.app.ui.theme.TextSecondary

@Composable
fun MediaInfoSheet(
    info: MediaMetadataInfo,
    onDismiss: () -> Unit
) {
    NamiAdaptiveSheet(
        title = "Media Details",
        subtitle = info.mimeType,
        onDismiss = onDismiss
    ) { _ ->
        HorizontalDivider(color = OledBorder)
        InfoRow("File Name", info.title)
        InfoRow("Path", info.pathOrUri)
        InfoRow("Resolution", info.resolution)
        InfoRow("Duration", info.duration)
        InfoRow("File Size", info.fileSize)
        InfoRow("Video Codec", info.videoCodec)
        InfoRow("Audio Codec", info.audioCodec)
        InfoRow("Frame Rate", info.frameRate)
        InfoRow("Bitrate", info.bitrate)
        InfoRow("MIME Type", info.mimeType)
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary,
            modifier = Modifier.weight(0.36f)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
            color = TextPrimary,
            modifier = Modifier.weight(0.64f)
        )
    }
}

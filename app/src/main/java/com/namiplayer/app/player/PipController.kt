package com.namiplayer.app.player

import android.app.PendingIntent
import android.app.PictureInPictureParams
import android.app.RemoteAction
import android.content.Context
import android.content.Intent
import android.graphics.drawable.Icon
import android.os.Build
import android.util.Rational
import com.namiplayer.app.R

/**
 * Builds Android Picture-in-Picture params with Rewind -10s, Play/Pause, Forward +10s,
 * and optional Next Episode RemoteActions, plus seamless Auto-PiP on Android 12+.
 */
object PipController {
    const val ACTION_PIP_CONTROL = "com.namiplayer.app.ACTION_PIP_CONTROL"
    const val EXTRA_CONTROL_TYPE = "pip_control_type"

    const val CONTROL_REWIND = 1
    const val CONTROL_PLAY_PAUSE = 2
    const val CONTROL_FORWARD = 3
    const val CONTROL_NEXT = 4

    fun buildParams(
        context: Context,
        isPlaying: Boolean,
        videoWidth: Int,
        videoHeight: Int,
        autoEnterEnabled: Boolean,
        hasNextEpisode: Boolean = false
    ): PictureInPictureParams {
        val ratio = computeSafeAspectRatio(videoWidth, videoHeight)
        val actions = buildList {
            add(
                createAction(
                    context = context,
                    requestCode = 101,
                    controlType = CONTROL_REWIND,
                    iconRes = R.drawable.ic_pip_rewind,
                    title = "Rewind 10s"
                )
            )
            add(
                createAction(
                    context = context,
                    requestCode = 102,
                    controlType = CONTROL_PLAY_PAUSE,
                    iconRes = if (isPlaying) R.drawable.ic_pip_pause else R.drawable.ic_pip_play,
                    title = if (isPlaying) "Pause" else "Play"
                )
            )
            if (hasNextEpisode) {
                add(
                    createAction(
                        context = context,
                        requestCode = 104,
                        controlType = CONTROL_NEXT,
                        iconRes = R.drawable.ic_pip_next,
                        title = "Next Episode"
                    )
                )
            } else {
                add(
                    createAction(
                        context = context,
                        requestCode = 103,
                        controlType = CONTROL_FORWARD,
                        iconRes = R.drawable.ic_pip_forward,
                        title = "Forward 10s"
                    )
                )
            }
        }

        val builder = PictureInPictureParams.Builder()
            .setAspectRatio(ratio)
            .setActions(actions)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            builder.setAutoEnterEnabled(autoEnterEnabled && isPlaying)
            builder.setSeamlessResizeEnabled(true)
        }

        return builder.build()
    }

    private fun createAction(
        context: Context,
        requestCode: Int,
        controlType: Int,
        iconRes: Int,
        title: String
    ): RemoteAction {
        val intent = Intent(ACTION_PIP_CONTROL).apply {
            setPackage(context.packageName)
            putExtra(EXTRA_CONTROL_TYPE, controlType)
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return RemoteAction(
            Icon.createWithResource(context, iconRes),
            title,
            title,
            pendingIntent
        )
    }

    fun computeSafeAspectRatio(width: Int, height: Int): Rational {
        if (width <= 0 || height <= 0) return Rational(16, 9)
        val raw = width.toFloat() / height.toFloat()
        val clamped = raw.coerceIn(0.45f, 2.35f)
        return Rational((clamped * 100).toInt(), 100)
    }
}

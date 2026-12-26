package com.namiplayer.app.player

import android.app.Activity
import android.os.Build
import android.view.Display
import android.view.Surface
import android.view.SurfaceView
import android.view.TextureView
import android.view.View
import android.view.WindowManager
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * System-Wide 120Hz High Refresh Rate & Cinema Frame-Rate Matching Engine:
 * - Requests the highest supported display refresh rate (120Hz / 144Hz / 90Hz) at native resolution
 *   across MainActivity & PlayerActivity so scrolling, gestures, and waveforms run butter-smooth on
 *   HyperOS, MIUI, OxygenOS, ColorOS, One UI, and Pixel devices.
 * - Preserves 120Hz during 24fps / 30fps / 60fps cinema playback because 120Hz is an exact integer
 *   multiple (5x, 4x, 2x) -> ZERO 3:2 pulldown judder AND silky 120Hz player HUD!
 */
object RefreshRateMatcher {

    fun getMaxSupportedRefreshRate(activity: Activity): Float {
        val display = getActivityDisplay(activity) ?: return 60f
        val currentMode = display.mode
        val maxRate = display.supportedModes
            .filter { it.physicalWidth == currentMode.physicalWidth && it.physicalHeight == currentMode.physicalHeight }
            .maxOfOrNull { it.refreshRate }
            ?: currentMode.refreshRate
        return maxRate.coerceAtLeast(60f)
    }

    /**
     * Activates (or restores default) maximum refresh rate on the given Activity window.
     * Returns the chosen refresh rate in Hz.
     */
    fun enableMaxRefreshRate(activity: Activity, enabled: Boolean): Float {
        return runCatching {
            val window = activity.window ?: return 60f
            val display = getActivityDisplay(activity) ?: return 60f
            val currentMode = display.mode
            val lp = window.attributes

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                runCatching { window.frameRateBoostOnTouchEnabled = enabled }
            }

            if (!enabled) {
                lp.preferredDisplayModeId = 0
                lp.preferredRefreshRate = 0f
                window.attributes = lp
                return currentMode.refreshRate
            }

            val bestMode = display.supportedModes
                .filter { it.physicalWidth == currentMode.physicalWidth && it.physicalHeight == currentMode.physicalHeight }
                .maxByOrNull { it.refreshRate }
                ?: currentMode

            if (lp.preferredDisplayModeId != bestMode.modeId || abs(lp.preferredRefreshRate - bestMode.refreshRate) > 0.5f) {
                lp.preferredDisplayModeId = bestMode.modeId
                lp.preferredRefreshRate = bestMode.refreshRate
                window.attributes = lp
            }
            bestMode.refreshRate
        }.getOrDefault(60f)
    }

    fun applyVideoFrameRate(
        videoView: View?,
        frameRate: Float,
        enabled: Boolean,
        preferHighUiRefresh: Boolean = true,
        displayMaxHz: Float = 120f
    ): Float {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return 0f
        val (surface, ownsSurface) = extractSurface(videoView) ?: return 0f
        try {
            if (!surface.isValid) return 0f

            // On 120Hz+ panels, 23.976/24/30/60fps are exact integer divisors of 120Hz (5x, 4x, 2x).
            // Keeping the panel at 120Hz gives zero 3:2 pulldown judder WITHOUT dropping the player UI to 60Hz/24Hz!
            val isCleanMultipleOfMax = preferHighUiRefresh &&
                displayMaxHz >= 118f &&
                frameRate in 23f..61f &&
                run {
                    val ratio = displayMaxHz / frameRate
                    abs(ratio - ratio.roundToInt()) < 0.04f
                }

            val targetFps = when {
                !enabled || frameRate !in 15f..120f -> if (preferHighUiRefresh && displayMaxHz >= 88f) displayMaxHz else 0f
                isCleanMultipleOfMax -> displayMaxHz
                else -> frameRate
            }

            val compat = if (enabled && !isCleanMultipleOfMax && frameRate in 15f..120f) {
                Surface.FRAME_RATE_COMPATIBILITY_FIXED_SOURCE
            } else {
                Surface.FRAME_RATE_COMPATIBILITY_DEFAULT
            }

            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    surface.setFrameRate(targetFps, compat, Surface.CHANGE_FRAME_RATE_ONLY_IF_SEAMLESS)
                } else {
                    surface.setFrameRate(targetFps, compat)
                }
            }
            return if (enabled && frameRate in 15f..120f) targetFps else 0f
        } finally {
            if (ownsSurface) runCatching { surface.release() }
        }
    }

    fun resetFrameRate(videoView: View?) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return
        val (surface, ownsSurface) = extractSurface(videoView) ?: return
        try {
            if (!surface.isValid) return
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    surface.setFrameRate(0f, Surface.FRAME_RATE_COMPATIBILITY_DEFAULT, Surface.CHANGE_FRAME_RATE_ONLY_IF_SEAMLESS)
                } else {
                    surface.setFrameRate(0f, Surface.FRAME_RATE_COMPATIBILITY_DEFAULT)
                }
            }
        } finally {
            if (ownsSurface) runCatching { surface.release() }
        }
    }

    private fun getActivityDisplay(activity: Activity): Display? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            activity.display
        } else {
            @Suppress("DEPRECATION")
            (activity.getSystemService(Activity.WINDOW_SERVICE) as? WindowManager)?.defaultDisplay
        }
    }

    private fun extractSurface(view: View?): Pair<Surface, Boolean>? = when (view) {
        is SurfaceView -> view.holder?.surface?.let { it to false }
        is TextureView -> view.surfaceTexture?.let { Surface(it) to true }
        else -> null
    }
}

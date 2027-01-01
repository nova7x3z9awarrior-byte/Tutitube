package io.github.aleixrodriala.newtube.services.playback

import android.app.Activity
import android.app.PictureInPictureParams
import android.os.Build
import android.util.Rational

/**
 * Safe API-level helper for entering and configuring Picture-in-Picture (PiP) mode.
 */
object PictureInPictureHelper {
    private const val MIN_ASPECT_RATIO = 0.42f
    private const val MAX_ASPECT_RATIO = 2.38f

    fun isSupported(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O

    fun clampAspectRatio(width: Int, height: Int): Pair<Int, Int> {
        if (width <= 0 || height <= 0) return 16 to 9
        val ratio = width.toFloat() / height.toFloat()
        return when {
            ratio < MIN_ASPECT_RATIO -> 42 to 100
            ratio > MAX_ASPECT_RATIO -> 238 to 100
            else -> width to height
        }
    }

    fun buildParams(
        width: Int = 16,
        height: Int = 9,
        autoEnter: Boolean = false,
    ): PictureInPictureParams? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return null
        val (safeW, safeH) = clampAspectRatio(width, height)
        val builder = PictureInPictureParams.Builder()
            .setAspectRatio(Rational(safeW, safeH))
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            builder.setAutoEnterEnabled(autoEnter)
            builder.setSeamlessResizeEnabled(true)
        }
        return builder.build()
    }

    fun enterPip(activity: Activity, width: Int = 16, height: Int = 9): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return false
        val params = buildParams(width, height, autoEnter = false) ?: return false
        return runCatching {
            activity.enterPictureInPictureMode(params)
        }.getOrDefault(false)
    }
}

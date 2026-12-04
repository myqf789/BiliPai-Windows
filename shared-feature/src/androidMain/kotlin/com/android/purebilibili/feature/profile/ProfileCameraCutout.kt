package com.android.purebilibili.feature.profile

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Matrix
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.os.Build
import android.view.Gravity
import android.view.View
import androidx.core.graphics.PathParser
import kotlin.math.abs

/** 屏幕挖孔位置与尺寸解析。 */
object ProfileCameraCutout {
    private const val BOTTOM_MARKER = "@bottom"
    private const val DP_MARKER = "@dp"
    private const val RIGHT_MARKER = "@right"
    private const val LEFT_MARKER = "@left"

    class Info {
        @JvmField var gravity: Int = 0
        @JvmField var isAccurate: Boolean = false
        @JvmField var isLikelyCircle: Boolean = false
        @JvmField var path: Path = Path()
        @JvmField var bounds: RectF = RectF()
        @JvmField var rawPath: String = ""
    }

    /** Prefer the current window's cutout, including off-centre cameras and rotated displays. */
    @JvmStatic
    fun getInfo(host: View): Info? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val insets = host.rootWindowInsets
            if (insets != null) {
                val cutout = insets.displayCutout ?: return null
                var camera: Rect? = null
                for (bounds in cutout.boundingRects) {
                    if (bounds.top <= 0 && bounds.width() > 0 && bounds.height() > 0 &&
                        (camera == null || bounds.width() < camera.width())
                    ) {
                        camera = bounds
                    }
                }
                if (camera == null) return null
                val info = Info()
                info.bounds = RectF(camera)
                info.path = Path()
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && cutout.cutoutPath != null) {
                    info.path.set(cutout.cutoutPath!!)
                    val cameraRegion = Path()
                    cameraRegion.addRect(info.bounds, Path.Direction.CW)
                    info.path.op(cameraRegion, Path.Op.INTERSECT)
                    info.isAccurate = !info.path.isEmpty
                    if (info.isAccurate) {
                        val contourBounds = RectF()
                        info.path.computeBounds(contourBounds, true)
                        if (contourBounds.width() > 0 && contourBounds.height() > 0) {
                            info.bounds.set(contourBounds)
                        }
                    }
                } else {
                    info.path.addRoundRect(info.bounds, camera.width() / 2f, camera.height() / 2f, Path.Direction.CW)
                }
                if (info.path.isEmpty) {
                    info.path.addRoundRect(info.bounds, camera.width() / 2f, camera.height() / 2f, Path.Direction.CW)
                }
                val density = host.resources.displayMetrics.density
                info.isLikelyCircle = info.bounds.width() <= 32f * density || info.bounds.width() <= info.bounds.height()
                val center = host.rootView.width / 2f
                info.gravity = if (abs(info.bounds.centerX() - center) <= 2f * density) {
                    Gravity.CENTER
                } else if (info.bounds.centerX() < center) {
                    Gravity.LEFT
                } else {
                    Gravity.RIGHT
                }
                return info
            }
        }
        return getInfo(host.context)
    }

    @SuppressLint("DiscouragedApi")
    @JvmStatic
    fun getInfo(ctx: Context): Info? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return null
        val info = Info()
        val densityForBounds = ctx.resources.displayMetrics.density
        val r = ctx.resources.getIdentifier("config_mainBuiltInDisplayCutout", "string", "android")
        if (r == 0) return null
        var spec = ctx.getString(r)
        if (spec.isEmpty()) return null
        spec = spec.trim()

        val res = ctx.resources
        val m = res.displayMetrics
        val displayWidth = m.widthPixels
        val density = m.density

        var gravity: Int
        val offsetX: Float
        if (spec.endsWith(RIGHT_MARKER)) {
            offsetX = displayWidth.toFloat()
            spec = spec.substring(0, spec.length - RIGHT_MARKER.length).trim()
            gravity = Gravity.RIGHT
        } else if (spec.endsWith(LEFT_MARKER)) {
            offsetX = 0f
            spec = spec.substring(0, spec.length - LEFT_MARKER.length).trim()
            gravity = Gravity.LEFT
        } else {
            offsetX = displayWidth / 2f
            gravity = Gravity.CENTER
        }
        val inDp = spec.endsWith(DP_MARKER)
        if (inDp) {
            spec = spec.substring(0, spec.length - DP_MARKER.length)
        }
        if (spec.contains(BOTTOM_MARKER)) {
            spec = spec.split(BOTTOM_MARKER, limit = 2)[0].trim()
        }

        val p = try {
            val n = PathParser.createNodesFromPathData(spec)
            Path().also { PathParser.PathDataNode.nodesToPath(n, it) }
        } catch (_: RuntimeException) {
            return null
        }

        val matrix = Matrix()
        if (inDp) matrix.postScale(density, density)
        matrix.postTranslate(offsetX, 0f)
        p.transform(matrix)
        info.path = p

        val bounds = RectF()
        p.computeBounds(bounds, true)
        info.bounds = bounds

        val metrics = ctx.resources.displayMetrics
        if (gravity != Gravity.CENTER && abs(bounds.centerX() - metrics.widthPixels / 2f) <= 2f * densityForBounds) {
            gravity = Gravity.CENTER
        }
        if (gravity == Gravity.CENTER && bounds.left < metrics.widthPixels / 4f) {
            gravity = Gravity.LEFT
        }
        if (gravity == Gravity.CENTER && bounds.right > metrics.widthPixels / 4f * 3f) {
            gravity = Gravity.RIGHT
        }

        info.gravity = gravity
        info.rawPath = spec
        info.isAccurate = spec.contains("C") || spec.contains("S") || spec.contains("Q")
        info.isLikelyCircle = bounds.width() <= 32f * densityForBounds || bounds.width() <= bounds.height()
        return info
    }
}

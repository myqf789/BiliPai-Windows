package com.android.purebilibili.feature.profile

import android.content.Context
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.BlendMode
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RectF
import android.graphics.RenderEffect
import android.graphics.RenderNode
import android.graphics.Shader
import android.os.Build
import android.view.Gravity
import android.view.View
import android.view.WindowInsets
import android.widget.FrameLayout
import androidx.annotation.RequiresApi
import androidx.core.math.MathUtils
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.roundToInt

/** 头像与屏幕挖孔的融合绘制，包含 GPU 与 CPU 合成路径。 */
class ProfileAvatarFusionView(
    context: Context,
    hardwareEffects: Boolean,
) : FrameLayout(context) {
    private val blackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.BLACK }
    private val path = Path()
    private var impl: Impl
    private var hardwareEffectsAllowed: Boolean = hardwareEffects
    private val density: Float = context.resources.displayMetrics.density
    private var frameUpdater: Runnable? = null
    private var statusBarHeight: Int = 0
    private var viewportLeft: Float = 0f
    private var viewportTop: Float = 0f
    private val windowOrigin = IntArray(2)
    private var rectangularContent: Boolean = false

    private var intensity: Float = 15f
    private var pullProgress: Float = 0f
    private var blurIntensity: Float = 0f
    private var enabled: Boolean = false

    @JvmField
    var notchInfo: ProfileCameraCutout.Info? = null

    init {
        clipChildren = false
        clipToPadding = false
        impl = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && hardwareEffects) {
            GPUImpl(1.5f)
        } else {
            CPUImpl()
        }
        setIntensity(15f)
        setBlurIntensity(0f)
        setWillNotDraw(false)
    }

    /** Rectangular hosts need their full banner in the CPU buffer, rather than an avatar strip. */
    fun setRectangularContent(rectangular: Boolean) {
        rectangularContent = rectangular
    }

    fun getViewportTop(): Float = viewportTop

    fun setViewportOrigin(left: Float, top: Float) {
        if (viewportLeft == left && viewportTop == top) return
        viewportLeft = left
        viewportTop = top
        refreshCutout()
    }

    private fun refreshCutout() {
        notchInfo = ProfileCameraCutout.getInfo(this)
        if (!rectangularContent && ((notchInfo != null && notchInfo!!.gravity != Gravity.CENTER) ||
                resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE)
        ) {
            notchInfo = null
        }
        notchInfo?.let { info ->
            info.bounds.offset(-viewportLeft, -viewportTop)
            info.path.offset(-viewportLeft, -viewportTop)
            if (info.bounds.bottom < 0 || info.bounds.centerX() < 0 || info.bounds.centerX() > width) {
                notchInfo = null
            }
        }
    }

    private fun dp(value: Float): Int = (value * density).roundToInt()

    fun setFrameUpdater(updater: Runnable?) {
        frameUpdater = updater
    }

    override fun onApplyWindowInsets(insets: WindowInsets): WindowInsets {
        val result = super.onApplyWindowInsets(insets)
        refreshCutout()
        invalidate()
        return result
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        requestApplyInsets()
    }

    fun prepareFrame() {
        if (isAttachedToWindow) {
            getLocationInWindow(windowOrigin)
            setViewportOrigin(windowOrigin[0].toFloat(), windowOrigin[1].toFloat())
        }
        val previousProgress = pullProgress
        val previousBlur = blurIntensity
        val previousEnabled = enabled
        frameUpdater?.run()
        if (previousProgress != pullProgress || previousBlur != blurIntensity || previousEnabled != enabled) {
            invalidate()
        }
    }

    fun setStatusBarHeight(height: Int) {
        statusBarHeight = height
    }

    fun updateFrame(progress: Float, motionEnabled: Boolean) {
        updateFrame(progress, progress, motionEnabled)
    }

    /** Wide banners blur during the full crop, while cutout fusion uses its later phase. */
    fun updateFrame(fusionProgress: Float, blurProgress: Float, motionEnabled: Boolean) {
        setPullProgress(fusionProgress)
        setBlurIntensity(if (motionEnabled) min((MathUtils.clamp(blurProgress, 0.2f, 0.7f) - 0.2f) / 0.5f, 0.75f) else 0f)
        setGooeyEnabled(motionEnabled && fusionProgress < 1f && (fusionProgress > 0f || blurIntensity > 0f))
    }

    fun setHardwareEffectsEnabled(allowed: Boolean) {
        if (hardwareEffectsAllowed == allowed) return
        hardwareEffectsAllowed = allowed
        invalidate()
    }

    private fun selectBackend(hardwareCanvas: Boolean) {
        val useGpu = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && hardwareEffectsAllowed && hardwareCanvas
        if (useGpu == (impl is GPUImpl)) return
        impl.release()
        impl = if (useGpu && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) GPUImpl(1.5f) else CPUImpl()
        impl.setIntensity(intensity)
        impl.setBlurIntensity(blurIntensity)
        if (width > 0 && height > 0) impl.onSizeChanged(width, height)
    }

    fun release() {
        impl.release()
        frameUpdater = null
    }

    fun getEndOffset(occupyStatusBar: Boolean, avatarScale: Float): Float {
        val info = notchInfo
        if (info != null) {
            return -(dp(16f) + if (info.isLikelyCircle) {
                info.bounds.width() + info.bounds.width() * getAvatarEndScale()
            } else {
                info.bounds.height() - info.bounds.top
            })
        }
        return -((if (occupyStatusBar) statusBarHeight else 0) + dp(16f) + dp(AVATAR_SIZE_DP))
    }

    fun getAvatarEndScale(): Float {
        val info = notchInfo ?: return 0.8f
        val f = if (info.isLikelyCircle) {
            (info.bounds.width() - dp(2f)) / dp(AVATAR_SIZE_DP)
        } else {
            min(info.bounds.width(), info.bounds.height()) / dp(AVATAR_SIZE_DP)
        }
        return min(0.8f, f)
    }

    fun hasNotchInfo(): Boolean = notchInfo != null

    fun setIntensity(intensity: Float) {
        this.intensity = intensity
        impl.setIntensity(intensity)
    }

    fun setPullProgress(pullProgress: Float) {
        this.pullProgress = pullProgress
    }

    fun setBlurIntensity(intensity: Float) {
        this.blurIntensity = intensity
        impl.setBlurIntensity(intensity)
    }

    fun setGooeyEnabled(enabled: Boolean) {
        if (this.enabled == enabled) return
        this.enabled = enabled
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        refreshCutout()
        if (w > 0 && h > 0) impl.onSizeChanged(w, h)
    }

    override fun draw(canvas: Canvas) {
        prepareFrame()
        if (pullProgress >= 1f) return
        if (!enabled) {
            super.draw(canvas)
            return
        }
        selectBackend(canvas.isHardwareAccelerated)
        impl.draw(
            Drawer { c ->
                c.save()
                c.translate(0f, dp(BLACK_KING_BAR).toFloat())
                super.draw(c)
                c.restore()
            },
            canvas,
        )
    }

    private inner class CPUImpl : Impl {
        private var bitmap: Bitmap? = null
        private var bitmapCanvas: Canvas? = null
        private val bitmapPaint = Paint().apply {
            flags = Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG
            isFilterBitmap = true
            colorFilter = ColorMatrixColorFilter(
                floatArrayOf(
                    0f, 0f, 0f, 0f, 0f,
                    0f, 0f, 0f, 0f, 0f,
                    0f, 0f, 0f, 0f, 0f,
                    0f, 0f, 0f, 60f, -7500f,
                ),
            )
        }
        private val bitmapPaint2 = Paint().apply {
            flags = Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG
            isFilterBitmap = true
            xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_ATOP)
        }
        private var optimizedH: Int = 0
        private var optimizedW: Int = 0
        private var bitmapOrigW: Int = 0
        private var bitmapOrigH: Int = 0
        private val scaleConst = 6f

        override fun onSizeChanged(w: Int, h: Int) {
            bitmap?.recycle()
            bitmap = null
            optimizedW = if (rectangularContent) w else min(dp(120f), w)
            optimizedH = if (rectangularContent) h else min(dp(220f), h)
            bitmapOrigW = optimizedW
            bitmapOrigH = optimizedH + dp(BLACK_KING_BAR)
            val created = Bitmap.createBitmap(
                maxOf(1, (bitmapOrigW / scaleConst).toInt()),
                maxOf(1, (bitmapOrigH / scaleConst).toInt()),
                Bitmap.Config.ARGB_8888,
            )
            bitmap = created
            bitmapCanvas = Canvas(created)
        }

        override fun release() {
            bitmap?.recycle()
            bitmap = null
            bitmapCanvas = null
        }

        override fun draw(drawer: Drawer, canvas: Canvas) {
            val bmp = bitmap ?: return
            val bmpCanvas = bitmapCanvas ?: return
            if (bmp.isRecycled) return

            val v = (MathUtils.clamp(blurIntensity, 0.2f, 0.3f) - 0.2f) / (0.3f - 0.2f)
            val alpha = ((1f - v) * 0xFF).toInt()
            val optimizedOffsetX = (width - optimizedW) / 2f

            canvas.save()
            canvas.translate(0f, -dp(BLACK_KING_BAR).toFloat())

            val gooeyAlpha = resolveGooeyLayerAlpha(pullProgress, rectangularContent)
            if (alpha != 255 && gooeyAlpha > 0) {
                bmp.eraseColor(0)

                bmpCanvas.save()
                bmpCanvas.scale(bmp.width.toFloat() / bitmapOrigW, bmp.height.toFloat() / bitmapOrigH)
                bmpCanvas.translate(-optimizedOffsetX, 0f)
                drawer.draw(bmpCanvas)
                bmpCanvas.restore()

                bmpCanvas.save()
                bmpCanvas.scale(bmp.width.toFloat() / bitmapOrigW, bmp.height.toFloat() / bitmapOrigH)
                val info = notchInfo
                if (info != null) {
                    bmpCanvas.save()
                    bmpCanvas.translate(-optimizedOffsetX, dp(BLACK_KING_BAR).toFloat())
                    if (info.isLikelyCircle) {
                        val rad = min(info.bounds.width(), info.bounds.height()) / 2f
                        bmpCanvas.drawCircle(info.bounds.centerX(), info.bounds.bottom - info.bounds.width() / 2f, rad, blackPaint)
                    } else if (info.isAccurate) {
                        bmpCanvas.drawPath(info.path, blackPaint)
                    } else {
                        val rad = maxOf(info.bounds.width(), info.bounds.height()) / 2f
                        bmpCanvas.drawRoundRect(info.bounds, rad, rad, blackPaint)
                    }
                    bmpCanvas.restore()
                } else {
                    bmpCanvas.drawRect(0f, 0f, optimizedW.toFloat(), dp(BLACK_KING_BAR).toFloat(), blackPaint)
                }
                bmpCanvas.restore()

                ProfileAvatarBitmapBlur.blur(bmp, (intensity * 2 / scaleConst).toInt())

                canvas.save()
                canvas.translate(optimizedOffsetX, 0f)
                if (gooeyAlpha != 255) {
                    @Suppress("DEPRECATION")
                    canvas.saveLayerAlpha(0f, 0f, bitmapOrigW.toFloat(), bitmapOrigH.toFloat(), gooeyAlpha)
                }
                @Suppress("DEPRECATION")
                canvas.saveLayer(0f, 0f, bitmapOrigW.toFloat(), bitmapOrigH.toFloat(), null)
                canvas.scale(bitmapOrigW.toFloat() / bmp.width, bitmapOrigH.toFloat() / bmp.height)
                canvas.drawBitmap(bmp, 0f, 0f, bitmapPaint)
                canvas.drawBitmap(bmp, 0f, 0f, bitmapPaint2)
                canvas.restore()
                if (gooeyAlpha != 255) canvas.restore()
                canvas.restore()
            }

            if (alpha != 0) {
                if (alpha != 255) {
                    @Suppress("DEPRECATION")
                    canvas.saveLayerAlpha(optimizedOffsetX, 0f, optimizedOffsetX + optimizedW, optimizedH.toFloat(), alpha)
                }
                drawer.draw(canvas)
                if (alpha != 255) canvas.restore()
            }

            canvas.restore()
        }
    }

    @RequiresApi(api = Build.VERSION_CODES.S)
    private inner class GPUImpl(private val factorMult: Float) : Impl {
        private val filter = Paint(Paint.ANTI_ALIAS_FLAG)
        private val node = RenderNode("render")
        private val effectNotchNode = RenderNode("effectNotch")
        private val effectNode = RenderNode("effect")
        private val blurNode = RenderNode("blur")
        private val whole = RectF()
        private val temp = RectF()
        private val wholeOptimized = RectF()
        private val blackNodePaint = Paint().apply {
            color = Color.BLACK
            blendMode = BlendMode.SRC_IN
        }
        private var installedBlur = -1f

        override fun setIntensity(intensity: Float) {
            effectNode.setRenderEffect(RenderEffect.createBlurEffect(intensity, intensity, Shader.TileMode.CLAMP))
            effectNotchNode.setRenderEffect(RenderEffect.createBlurEffect(intensity, intensity, Shader.TileMode.CLAMP))
            filter.colorFilter = ColorMatrixColorFilter(
                floatArrayOf(
                    1f, 0f, 0f, 0f, 0f,
                    0f, 1f, 0f, 0f, 0f,
                    0f, 0f, 1f, 0f, 0f,
                    0f, 0f, 0f, 51f, 51f * -125f,
                ),
            )
        }

        override fun setBlurIntensity(blurIntensity: Float) {
            if (installedBlur == blurIntensity) return
            installedBlur = blurIntensity
            if (blurIntensity == 0f) {
                blurNode.setRenderEffect(null)
                return
            }
            val r = blurIntensity * intensity / factorMult
            blurNode.setRenderEffect(RenderEffect.createBlurEffect(r, r, Shader.TileMode.DECAL))
        }

        override fun release() {
            node.discardDisplayList()
            effectNode.discardDisplayList()
            effectNotchNode.discardDisplayList()
            blurNode.discardDisplayList()
        }

        override fun draw(drawer: Drawer, canvas: Canvas) {
            if (!canvas.isHardwareAccelerated) return
            whole.set(0f, 0f, width.toFloat(), height.toFloat())
            if (childCount > 0) {
                val child = getChildAt(0)
                val w = child.width * child.scaleX
                val h = child.height * child.scaleY
                val l = child.x
                val t = child.y
                wholeOptimized.set(l, t, l + w, t + h)
                notchInfo?.let { wholeOptimized.union(it.bounds) }
                wholeOptimized.inset(-dp(20f).toFloat(), -dp(20f).toFloat())
                wholeOptimized.intersect(whole)
                wholeOptimized.top = 0f
            } else {
                wholeOptimized.set(whole)
            }
            wholeOptimized.bottom += dp(BLACK_KING_BAR)

            val outW = ceil(wholeOptimized.width().toDouble()).toInt()
            val outH = ceil(wholeOptimized.height().toDouble()).toInt()
            val left = wholeOptimized.left
            val top = wholeOptimized.top

            node.setPosition(0, 0, outW, outH)
            blurNode.setPosition(0, 0, outW, outH)
            effectNode.setPosition(0, 0, outW, outH)
            effectNotchNode.setPosition(0, 0, outW, outH)
            wholeOptimized.set(0f, 0f, outW.toFloat(), outH.toFloat())

            var c = node.beginRecording()
            c.translate(-left, -top)
            val imageAlphaNoClamp = ((1f - ilerp(pullProgress, if (rectangularContent) 0.85f else 0.5f, 1.0f)) * 255).toInt()
            val imageAlpha = MathUtils.clamp(imageAlphaNoClamp, 0, 255)
            drawer.draw(c)
            node.endRecording()

            val blurScaleFactor = factorMult / 4f + 1f + blurIntensity * 0.5f * factorMult + (factorMult - 1f) * 2f
            c = blurNode.beginRecording()
            c.scale(1f / blurScaleFactor, 1f / blurScaleFactor, 0f, 0f)
            c.drawRenderNode(node)
            blurNode.endRecording()

            val gooScaleFactor = 2f + factorMult
            val gooeyAlpha = resolveGooeyLayerAlpha(pullProgress, rectangularContent)
            if (gooeyAlpha > 0) {
                c = effectNode.beginRecording()
                c.scale(1f / gooScaleFactor, 1f / gooScaleFactor, 0f, 0f)
                if (imageAlpha < 255) {
                    @Suppress("DEPRECATION")
                    c.saveLayer(wholeOptimized, null)
                    c.drawRenderNode(node)
                    c.drawRect(wholeOptimized, blackNodePaint)
                    c.restore()
                }
                val h = dp(7f) * gooScaleFactor * resolveGooeyBridgeFactor(pullProgress)
                if (childCount > 0) {
                    val child = getChildAt(0)
                    val cx = child.x + child.width * child.scaleX / 2.0f - left
                    val cy = child.y + child.height * child.scaleY / 2.0f + dp(BLACK_KING_BAR) - top
                    val r = if (rectangularContent) {
                        min(child.width * child.scaleX, child.height * child.scaleY) / 2f
                    } else {
                        child.width / 2.0f * child.scaleX
                    }
                    path.rewind()
                    path.moveTo(cx - r, cy - cos(Math.PI / 4).toFloat() * r)
                    path.lineTo(cx, cy - r - h * 0.25f)
                    path.lineTo(cx + r, cy - cos(Math.PI / 4).toFloat() * r)
                    path.close()
                    c.drawPath(path, blackPaint)
                }
                if (imageAlpha > 0) {
                    if (imageAlpha != 255) {
                        @Suppress("DEPRECATION")
                        c.saveLayerAlpha(wholeOptimized, imageAlpha)
                    }
                    c.drawRenderNode(node)
                    if (imageAlpha != 255) c.restore()
                }
                effectNode.endRecording()

                c = effectNotchNode.beginRecording()
                c.scale(1f / gooScaleFactor, 1f / gooScaleFactor, 0f, 0f)
                val info = notchInfo
                if (info != null) {
                    c.translate(-left, -top)
                    c.translate(0f, dp(BLACK_KING_BAR).toFloat())
                    if (info.isLikelyCircle) {
                        val rad = min(info.bounds.width(), info.bounds.height()) / 2f
                        val cy = info.bounds.bottom - info.bounds.width() / 2f
                        c.drawCircle(info.bounds.centerX(), cy, rad, blackPaint)
                        if (h > 0f) {
                            path.rewind()
                            path.moveTo(info.bounds.centerX() - h / 2f, cy)
                            path.lineTo(info.bounds.centerX(), cy + rad + h)
                            path.lineTo(info.bounds.centerX() + h / 2f, cy)
                            path.close()
                            c.drawPath(path, blackPaint)
                        }
                    } else if (info.isAccurate) {
                        c.drawPath(info.path, blackPaint)
                    } else {
                        val rad = maxOf(info.bounds.width(), info.bounds.height()) / 2f
                        temp.set(info.bounds)
                        c.drawRoundRect(temp, rad, rad, blackPaint)
                        if (h > 0f) {
                            path.rewind()
                            path.moveTo(temp.centerX() - h / 2f, temp.bottom)
                            path.lineTo(temp.centerX(), temp.bottom + h)
                            path.lineTo(temp.centerX() + h / 2f, temp.bottom)
                            path.close()
                            c.drawPath(path, blackPaint)
                        }
                    }
                } else {
                    c.drawRect(0f, 0f, outW.toFloat(), dp(BLACK_KING_BAR).toFloat(), blackPaint)
                    if (h > 0f) {
                        path.rewind()
                        path.moveTo((outW - h) / 2f, dp(BLACK_KING_BAR).toFloat())
                        path.lineTo(outW / 2f, dp(BLACK_KING_BAR) + h)
                        path.lineTo((outW + h) / 2f, dp(BLACK_KING_BAR).toFloat())
                        path.close()
                        c.drawPath(path, blackPaint)
                    }
                }
                effectNotchNode.endRecording()
            }

            canvas.save()
            canvas.translate(left, top - dp(BLACK_KING_BAR))
            notchInfo?.let { info ->
                canvas.clipRect(0f, info.bounds.top - top + dp(BLACK_KING_BAR), outW.toFloat(), outH.toFloat())
            }

            if (gooeyAlpha > 0) {
                if (gooeyAlpha != 255) {
                    @Suppress("DEPRECATION")
                    canvas.saveLayerAlpha(wholeOptimized, gooeyAlpha)
                }
                @Suppress("DEPRECATION")
                canvas.saveLayer(wholeOptimized, filter)
                canvas.scale(gooScaleFactor, gooScaleFactor)
                canvas.drawRenderNode(effectNotchNode)
                canvas.drawRenderNode(effectNode)
                canvas.restore()
                if (gooeyAlpha != 255) canvas.restore()
            }

            val blurImageAlpha = MathUtils.clamp(if (rectangularContent) imageAlphaNoClamp else imageAlphaNoClamp * 3 / 4, 0, 255)
            if (blurImageAlpha < 255) {
                @Suppress("DEPRECATION")
                canvas.saveLayer(wholeOptimized, null)
                if (blurIntensity != 0f) {
                    @Suppress("DEPRECATION")
                    canvas.saveLayer(wholeOptimized, filter)
                    canvas.scale(blurScaleFactor, blurScaleFactor)
                    canvas.drawRenderNode(blurNode)
                    canvas.restore()
                } else {
                    canvas.drawRenderNode(node)
                }
                canvas.drawRect(wholeOptimized, blackNodePaint)
                canvas.restore()
            }

            if (blurImageAlpha > 0) {
                if (blurImageAlpha != 255) {
                    @Suppress("DEPRECATION")
                    canvas.saveLayerAlpha(wholeOptimized, blurImageAlpha)
                }
                if (blurIntensity != 0f) {
                    @Suppress("DEPRECATION")
                    canvas.saveLayer(wholeOptimized, filter)
                    canvas.scale(blurScaleFactor, blurScaleFactor)
                    canvas.drawRenderNode(blurNode)
                    canvas.restore()
                } else {
                    canvas.drawRenderNode(node)
                }
                if (blurImageAlpha != 255) canvas.restore()
            }

            canvas.restore()
        }
    }

    private interface Impl {
        fun setIntensity(intensity: Float) {}
        fun setBlurIntensity(intensity: Float) {}
        fun onSizeChanged(w: Int, h: Int) {}
        fun release() {}
        fun draw(drawer: Drawer, canvas: Canvas)
    }

    private fun interface Drawer {
        fun draw(canvas: Canvas)
    }

    companion object {
        private const val AVATAR_SIZE_DP = 100f
        private const val BLACK_KING_BAR = 32f

        private fun ilerp(value: Float, from: Float, to: Float): Float = (value - from) / (to - from)

        /** Grow the cutout bridge as the avatar approaches, then retract it before full absorption. */
        @JvmStatic
        fun resolveGooeyBridgeFactor(pullProgress: Float): Float {
            val grow = MathUtils.clamp(ilerp(pullProgress, 0f, 0.5f), 0f, 1f)
            val retract = 1f - MathUtils.clamp(ilerp(pullProgress, 0.55f, 0.85f), 0f, 1f)
            return grow * retract
        }

        /** Fade the avatar's black silhouette out once it sits inside the cutout. */
        @JvmStatic
        fun resolveGooeyLayerAlpha(pullProgress: Float, rectangularContent: Boolean): Int {
            if (rectangularContent) return 255
            return MathUtils.clamp(((1f - ilerp(pullProgress, 0.82f, 0.96f)) * 255f).toInt(), 0, 255)
        }
    }
}

package com.android.purebilibili.core.ui.transition

import android.os.Build
import com.android.purebilibili.core.platform.platformSdkInt

/** 返回与进场共用步长，中途反向不切换半径网格。 */
const val VIDEO_CARD_TRANSITION_RETURN_BLUR_QUANTUM_PX = VideoHeroMotionTokens.RETURN_BLUR_QUANTUM_PX
// 页面内部只负责模糊与暗化。整个来源页的景深缩放由 Miuix 导航 entry 统一承担，
// 独立首页 chrome、壁纸与冻结层不得再次缩放；脱离 entry 的快照由 Host 同几何兜底。
const val VIDEO_CARD_TRANSITION_BACKGROUND_SCALE_REDUCTION = 0f
private const val VIDEO_CARD_TRANSITION_RELATED_SCALE_REDUCTION =
    VIDEO_CARD_TRANSITION_BACKGROUND_SCALE_REDUCTION
private const val VIDEO_CARD_TRANSITION_PARTITION_SCALE_REDUCTION =
    VIDEO_CARD_TRANSITION_BACKGROUND_SCALE_REDUCTION
// 保持遮罩克制，让页面后退与 shared 卡片放大承担主要层级对比。
private const val VIDEO_CARD_TRANSITION_MAX_SCRIM_ALPHA_DARK = 0.14f
private const val VIDEO_CARD_TRANSITION_MAX_SCRIM_ALPHA_LIGHT = 0.08f
private const val VIDEO_CARD_TRANSITION_REDUCED_SCRIM_ALPHA = 0.08f
/** 景深缩放露出的边缘：至少压到这个 tint 强度，避免浅色主题读成「白条」。 */
private const val VIDEO_CARD_TRANSITION_SCALE_GAP_MIN_TINT_LIGHT = 0.36f
private const val VIDEO_CARD_TRANSITION_SCALE_GAP_MIN_TINT_DARK = 0.44f
private val VIDEO_CARD_TRANSITION_DARK_GAP_BASE = Color(0xFF121212)

/**
 * 退后页满深度圆角兜底（dp）。
 * 优先用设备物理圆角（API 31+ WindowInsets）；未上报 / OEM 返回 0 时用此值。
 * 取 max(设备, 兜底)：缩到 90% 后过小的物理圆角读成尖角卡片。
 */
const val VIDEO_CARD_TRANSITION_BACKGROUND_CORNER_FALLBACK_DP = 24f

// 开场与返回时长由共享元素速度设置提供；取消仍固定为短恢复动画。
// 与共享元素标准时长对齐，避免景深先清完、封面还在赶路。
const val VIDEO_CARD_TRANSITION_BACKGROUND_RETURN_DURATION_MS = 420
const val VIDEO_CARD_TRANSITION_BACKGROUND_CANCEL_DURATION_MS = 160

enum class VideoCardTransitionBackgroundPhase {
    IDLE,
    OPENING,
    HELD,
    RETURNING
}

/** 来源页类型：详情相关推荐复用首页景深，内嵌分区保留独立预算。 */
enum class VideoCardTransitionBackgroundSource {
    Home,
    RelatedVideo,
    Partition,
}

fun resolveVideoCardTransitionBackgroundSource(
    sourceRoute: String?,
): VideoCardTransitionBackgroundSource {
    return when (normalizeVideoCardTransitionRoute(sourceRoute)) {
        "partition" -> VideoCardTransitionBackgroundSource.Partition
        else -> if (sourceRoute?.substringBefore("?")?.startsWith("video/") == true) {
            VideoCardTransitionBackgroundSource.RelatedVideo
        } else {
            VideoCardTransitionBackgroundSource.Home
        }
    }
}

fun resolveVideoCardTransitionBackgroundScaleReduction(
    source: VideoCardTransitionBackgroundSource,
): Float = when (source) {
    VideoCardTransitionBackgroundSource.Home ->
        VIDEO_CARD_TRANSITION_BACKGROUND_SCALE_REDUCTION
    VideoCardTransitionBackgroundSource.RelatedVideo ->
        VIDEO_CARD_TRANSITION_RELATED_SCALE_REDUCTION
    VideoCardTransitionBackgroundSource.Partition ->
        VIDEO_CARD_TRANSITION_PARTITION_SCALE_REDUCTION
}

/** Whether the retained source snapshot should receive the progress-driven blur effect. */
fun shouldUseRealtimeVideoCardTransitionBackgroundBlur(
    realtimeBlurEnabled: Boolean,
): Boolean = realtimeBlurEnabled

/**
 * 详情压详情时保留真实父 entry，不录制整页 Host 快照。
 * Android player Surface 不属于 Compose GraphicsLayer，录制结果会把播放器区域变黑；
 * 返回相关推荐时直接让 NavDisplay 的父详情参与预览，才能保留真实组件和画面。
 */
fun shouldUseHostOwnedVideoCardTransitionSnapshot(
    sourceRoute: String?,
): Boolean = sourceRoute
    ?.substringBefore('?')
    ?.startsWith("video/") != true

/**
 * 首页 feed 自己录冻结层，顶栏 overlay 才能留在快照之上做独立滑入/滑出。
 */
fun shouldHomeFeedOwnVideoCardTransitionSnapshot(
    sourceRoute: String?,
    hasSnapshotHandle: Boolean,
): Boolean {
    if (!hasSnapshotHandle) return false
    if (!shouldUseHostOwnedVideoCardTransitionSnapshot(sourceRoute)) return false
    return sourceRoute?.substringBefore("?") == "home"
}

/** 首页 feed 已接管快照时，路由壳只钉页、不再整页录顶栏。 */
fun shouldApplyVideoCardTransitionSnapshotOnRouteShell(
    entryRoute: String?,
    sourceRoute: String?,
    activeMainHostRoute: String?,
): Boolean {
    if (!shouldUseHostOwnedVideoCardTransitionSnapshot(sourceRoute)) return false
    if (
        !shouldApplyVideoCardTransitionBackgroundToRoute(
            entryRoute = entryRoute,
            sourceRoute = sourceRoute,
            activeMainHostRoute = activeMainHostRoute,
        )
    ) {
        return false
    }
    return !shouldHomeFeedOwnVideoCardTransitionSnapshot(
        sourceRoute = sourceRoute,
        hasSnapshotHandle = true,
    )
}

data class VideoCardTransitionBackgroundFrame(
    val blurRadiusPx: Float,
    /** 模糊混合强度（引擎 BLUR_ALPHA 通道语义）：恒定半径下经 layerAlpha 合成渐进模糊。 */
    val blurAlpha: Float = 1f,
    val scrimAlpha: Float,
    val contentScale: Float,
    val useLightScrimTint: Boolean = false,
    /** 退后页面（冻结层）的圆角半径，随景深线性建立。 */
    val cornerRadiusPx: Float = 0f,
    /** 随景深建立的外围漫反射阴影高度（px），使缩放空隙呈现下沉实体落阴。 */
    val shadowElevationPx: Float = 0f,
)

data class VideoCardTransitionBackgroundState(
    val progressProvider: () -> Float = { 0f },
    /** 背景遮罩独立深度（引擎 maskAlpha 通道）；null 时跟随 [progressProvider]。 */
    val maskProgressProvider: (() -> Float)? = null,
    val sourceRouteProvider: () -> String? = { null },
    val sourceKeyProvider: () -> String? = { null },
    val phaseProvider: () -> VideoCardTransitionBackgroundPhase = {
        VideoCardTransitionBackgroundPhase.IDLE
    },
    val exposureProvider: () -> VideoCardTransitionExposure = {
        VideoCardTransitionExposure.Idle
    },
    val sourceCornerDpProvider: () -> Int? = { null },
    /** 被点击卡片的宿主坐标，供景深缩放绕卡片中心后退。 */
    val sourceBoundsProvider: () -> Rect? = { null },
    val snapshotHandle: VideoCardTransitionSnapshotHandle? = null,
    val isReturnGestureInProgressProvider: () -> Boolean = { false },
    val isGestureRestoreInProgressProvider: () -> Boolean = { false },
    val isQuickReturnFromDetailProvider: () -> Boolean = { false },
    /**
     * 为 true 时完整源卡常驻下层，由上层 live 画面在落点窗口内淡出交接。
     * 默认值仅供未接入导航宿主的调用方兜底；导航宿主应显式选择返回策略。
     */
    val preferWholeCardReturnProvider: () -> Boolean = { true },
    val motionTierProvider: () -> MotionTier = { MotionTier.Normal },
    val isLightBackgroundProvider: () -> Boolean = { false },
    val realtimeBlurEnabledProvider: () -> Boolean = { false },
)

val LocalVideoCardTransitionBackgroundState = compositionLocalOf {
    VideoCardTransitionBackgroundState()
}

/**
 * 整卡过渡的景深档位只服从系统“减少动态效果”。
 *
 * 用户显式开启实时模糊后，运行时性能守卫不得把一次掉帧记忆成 scrim-only；否则后续
 * OPENING / RETURNING 都会失去动态模糊。来源页仍只冻结录制一次，性能由该策略控制。
 */
fun resolveVideoCardTransitionMotionTier(
    reduceMotion: Boolean,
): MotionTier = if (reduceMotion) MotionTier.Reduced else MotionTier.Normal

fun resolveVideoCardTransitionScrimAlpha(
    progress: Float,
    isLightBackground: Boolean,
    motionTier: MotionTier,
): Float {
    val clamped = progress.coerceIn(0f, 1f)
    val maxAlpha = when {
        motionTier == MotionTier.Reduced ->
            VIDEO_CARD_TRANSITION_REDUCED_SCRIM_ALPHA
        isLightBackground ->
            VIDEO_CARD_TRANSITION_MAX_SCRIM_ALPHA_LIGHT
        else ->
            VIDEO_CARD_TRANSITION_MAX_SCRIM_ALPHA_DARK
    }
    return maxAlpha * clamped
}

/** Shared by the scrim-only path and the complete depth frame; no blur geometry is needed. */
fun resolveVideoCardTransitionBackgroundScrimAlpha(
    depthProgress: Float,
    phase: VideoCardTransitionBackgroundPhase,
    motionTier: MotionTier,
    isLightBackground: Boolean,
): Float = if (phase == VideoCardTransitionBackgroundPhase.IDLE) {
    0f
} else {
    resolveVideoCardTransitionScrimAlpha(
        progress = depthProgress,
        isLightBackground = isLightBackground,
        motionTier = motionTier,
    )
}

fun resolveVideoCardTransitionContentScale(
    progress: Float,
    phase: VideoCardTransitionBackgroundPhase,
    motionTier: MotionTier,
    scaleReduction: Float = VIDEO_CARD_TRANSITION_BACKGROUND_SCALE_REDUCTION,
): Float {
    if (phase == VideoCardTransitionBackgroundPhase.IDLE || motionTier == MotionTier.Reduced) {
        return 1f
    }
    val depthProgress = resolveVideoCardTransitionDepthProgress(
        progress = progress,
        phase = phase,
    )
    return 1f - scaleReduction.coerceIn(0f, 0.08f) * depthProgress
}

/**
 * 背景作为整页远平面围绕屏幕中心退后，点击不同卡片时不改变后退方向。
 * 飞卡自己的 bounds morph 仍从被点击卡片出发；这里只控制背后的列表与 chrome。
 */
@Suppress("UNUSED_PARAMETER")
fun resolveVideoCardTransitionBackgroundScalePivot(
    sourceBounds: Rect?,
    canvasWidth: Float,
    canvasHeight: Float,
): Offset = Offset(0.5f, 0f)

fun resolveVideoCardTransitionOverlayDepthPivot(
    sourceBounds: Rect?,
    canvasWidth: Float,
    canvasHeight: Float,
    overlayWidth: Float,
    overlayHeight: Float,
): Offset {
    val canvasPivot = resolveVideoCardTransitionBackgroundScalePivot(
        sourceBounds = sourceBounds,
        canvasWidth = canvasWidth,
        canvasHeight = canvasHeight,
    )
    val width = overlayWidth.coerceAtLeast(1f)
    val height = overlayHeight.coerceAtLeast(1f)
    return Offset(
        x = (canvasPivot.x * canvasWidth.coerceAtLeast(0f)) / width,
        y = (canvasPivot.y * canvasHeight.coerceAtLeast(0f)) / height,
    )
}

fun Modifier.videoCardTransitionChromeReveal(
    revealProvider: () -> Float,
    slideDown: Boolean,
): Modifier = this
    .graphicsLayer {
        alpha = revealProvider().coerceIn(0f, 1f)
    }
    .layout { measurable, constraints ->
        val placeable = measurable.measure(constraints)
        layout(placeable.width, placeable.height) {
            // Progress changes placement, not constraints or size. Keep the read here
            // so predictive-back frames do not remeasure the dock and its children.
            val reveal = revealProvider().coerceIn(0f, 1f)
            val dy = ((1f - reveal) * placeable.height).roundToInt()
            placeable.place(0, if (slideDown) dy else -dy)
        }
    }

fun Modifier.videoCardTransitionOverlayDepthEffect(
    progressProvider: () -> Float,
    phaseProvider: () -> VideoCardTransitionBackgroundPhase,
    motionTierProvider: () -> MotionTier,
    sourceBoundsProvider: () -> Rect?,
    scaleReductionProvider: () -> Float = { VIDEO_CARD_TRANSITION_BACKGROUND_SCALE_REDUCTION },
    densityProvider: () -> Float,
): Modifier {
    // Reuse the effect while quantization keeps the radius unchanged. Keep this cache local
    // to the modifier, outside snapshot state, so layer updates do not trigger composition.
    var cachedBlurRadiusPx = Float.NaN
    var cachedBlurEffect: BlurEffect? = null
    val blurEffects = VideoCardTransitionBlurEffectCache()
    return this.graphicsLayer {
        val progress = progressProvider()
        val phase = phaseProvider()
        val motionTier = motionTierProvider()
        // Keep the live chrome on the same visual frame contract as the retained source page.
        // In particular, phase-specific radius quantization must match on both layers or their
        // shared edge reads as a sharp blur step during predictive back.
        val frame = resolveVideoCardTransitionBackgroundFrame(
            progress = progress,
            phase = phase,
            motionTier = motionTier,
            isGestureRestoreInProgress = false,
            density = densityProvider(),
            scaleReduction = scaleReductionProvider(),
        )
        // The caller supplies a full-viewport layer, so use its measured coordinates instead
        // of LocalConfiguration. This keeps the pivot identical under edge-to-edge insets.
        val canvasW = size.width
        val canvasH = size.height
        val pivot = resolveVideoCardTransitionOverlayDepthPivot(
            sourceBounds = sourceBoundsProvider(),
            canvasWidth = canvasW,
            canvasHeight = canvasH,
            overlayWidth = size.width,
            overlayHeight = size.height,
        )
        scaleX = frame.contentScale
        scaleY = frame.contentScale
        transformOrigin = TransformOrigin(pivot.x, pivot.y)
        if (frame.blurRadiusPx != cachedBlurRadiusPx) {
            cachedBlurRadiusPx = frame.blurRadiusPx
            cachedBlurEffect = blurEffects.resolve(frame.blurRadiusPx)
        }
        renderEffect = cachedBlurEffect
    }
}

fun resolveVideoCardTransitionBackgroundScalePivotOffset(
    sourceBounds: Rect?,
    canvasSize: Size,
): Offset {
    val pivot = resolveVideoCardTransitionBackgroundScalePivot(
        sourceBounds = sourceBounds,
        canvasWidth = canvasSize.width,
        canvasHeight = canvasSize.height,
    )
    return Offset(
        x = pivot.x * canvasSize.width.coerceAtLeast(0f),
        y = pivot.y * canvasSize.height.coerceAtLeast(0f),
    )
}

fun resolveVideoCardTransitionBackgroundFrame(
    progress: Float,
    phase: VideoCardTransitionBackgroundPhase,
    motionTier: MotionTier = MotionTier.Normal,
    isLightBackground: Boolean = false,
    isGestureRestoreInProgress: Boolean = false,
    sdkInt: Int = platformSdkInt(),
    /** 屏幕密度（px/dp）。模糊/圆角按 dp 标定，调用方须传 DrawScope density。 */
    density: Float = 1f,
    /** 设备物理屏圆角（px）；0 表示未知，走 24dp 兜底。 */
    deviceCornerRadiusPx: Float = 0f,
    scaleReduction: Float = VIDEO_CARD_TRANSITION_BACKGROUND_SCALE_REDUCTION,
    /** 背景遮罩独立深度（引擎 maskAlpha 通道）；缺省跟随 progress。 */
    maskProgress: Float = progress,
): VideoCardTransitionBackgroundFrame {
    val clamped = progress.coerceIn(0f, 1f)
    val depthProgress = resolveVideoCardTransitionDepthProgress(
        progress = clamped,
        phase = phase,
    )
    val maskDepthProgress = resolveVideoCardTransitionDepthProgress(
        progress = maskProgress.coerceIn(0f, 1f),
        phase = phase,
    )
    val blurStrength = resolveVideoCardTransitionBlurStrength(depthProgress)
    val maxBlurRadiusPx = resolveVideoCardTransitionMaxBlurRadiusPx(motionTier, density)
    // 仅系统减弱动画(Reduced) / API<31 跳过 GPU 模糊；不按机型降级峰值。
    val rawBlurRadiusPx = if (
        phase != VideoCardTransitionBackgroundPhase.IDLE &&
        maxBlurRadiusPx > 0f &&
        sdkInt >= 31
    ) {
        maxBlurRadiusPx * blurStrength
    } else {
        0f
    }

    val blurQuantumPx = resolveVideoCardTransitionBlurQuantumPx(
        motionTier = motionTier,
        phase = phase,
    )
    val cornerRadiusPx = if (
        scaleReduction > 0.001f &&
        phase != VideoCardTransitionBackgroundPhase.IDLE &&
        motionTier != MotionTier.Reduced
    ) {
        resolveVideoCardTransitionBackgroundCornerRadiusPx(
            depthProgress = depthProgress,
            motionTier = motionTier,
            density = density,
            deviceCornerRadiusPx = deviceCornerRadiusPx,
        )
    } else {
        0f
    }
    val shadowElevationPx = if (cornerRadiusPx > 0.01f) {
        (16f * density * depthProgress).coerceIn(0f, 24f * density)
    } else {
        0f
    }
    return VideoCardTransitionBackgroundFrame(
        blurRadiusPx = quantizeVideoCardTransitionBlurRadius(
            radiusPx = rawBlurRadiusPx,
            maxRadiusPx = maxBlurRadiusPx,
            quantumPx = blurQuantumPx,
        ),
        blurAlpha = blurStrength,
        scrimAlpha = resolveVideoCardTransitionBackgroundScrimAlpha(
            depthProgress = maskDepthProgress,
            phase = phase,
            motionTier = motionTier,
            isLightBackground = isLightBackground,
        ),
        contentScale = resolveVideoCardTransitionContentScale(
            progress = clamped,
            phase = phase,
            motionTier = motionTier,
            scaleReduction = scaleReduction,
        ),
        useLightScrimTint = isLightBackground,
        cornerRadiusPx = cornerRadiusPx,
        shadowElevationPx = shadowElevationPx,
    )
}

/**
 * 读设备物理屏圆角（px）。取四角最大值。
 * API < 31 或 insets 未就绪 / OEM 返回 0 → 0（由 fallback dp 兜底）。
 */
fun resolveDeviceDisplayCornerRadiusPx(
    rootWindowInsets: android.view.WindowInsets?,
    sdkInt: Int = platformSdkInt(),
): Float {
    if (
        sdkInt < 31 ||
        platformSdkInt() < 31 ||
        rootWindowInsets == null
    ) {
        return 0f
    }
    val positions = intArrayOf(
        android.view.RoundedCorner.POSITION_TOP_LEFT,
        android.view.RoundedCorner.POSITION_TOP_RIGHT,
        android.view.RoundedCorner.POSITION_BOTTOM_LEFT,
        android.view.RoundedCorner.POSITION_BOTTOM_RIGHT,
    )
    var maxRadius = 0
    for (position in positions) {
        val radius = rootWindowInsets.getRoundedCorner(position)?.radius ?: 0
        if (radius > maxRadius) maxRadius = radius
    }
    return maxRadius.toFloat()
}

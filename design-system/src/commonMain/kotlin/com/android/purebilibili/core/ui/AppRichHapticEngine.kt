package com.android.purebilibili.core.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.hapticfeedback.HapticFeedbackType

/** 触感质感预设：通过整体缩放硬件原语幅度与回退档位切换「清脆紧致」与「柔和平衡」。 */
enum class AppHapticTexture(
    val label: String,
    val description: String,
    val scaleMultiplier: Float,
) {
    CRISP_TIGHT(
        label = "清脆紧致",
        description = "短促高脆度脉冲与清晰发力，默认推荐",
        scaleMultiplier = 1.0f,
    ),
    SOFT_BALANCED(
        label = "柔和平衡",
        description = "适当收敛脉冲幅度，手感更温和轻盈",
        scaleMultiplier = 0.72f,
    ),
}

/**
 * 面向线性马达的高阶语义触感模式（偏清脆紧致调校）。
 * 三级硬件分级：
 * 1. Android 11+ VibrationEffect.Composition 原生硬件原语编排；
 * 2. Android 11+ 经 HAL 确认支持的 Predefined 硬件预置波形；
 * 3. 紧致向的 View.performHapticFeedback 常量回退；桌面端静默空实现。
 */
enum class AppRichHapticPattern {
    /** 滑块、时间滚轮、调色、文本游标等细腻刻度 */
    SELECTION_TICK,
    /** 通用按钮、图标按钮、偏好行轻触 */
    CONTROL_TAP,
    /** 底栏、顶栏、侧栏与标签页切换 */
    NAVIGATION_TAP,
    /** 菜单、单选列表与分集/清晰度选项 */
    MENU_TICK,
    /** 开关或复选框开启（上锁卡扣感） */
    TOGGLE_ON,
    /** 开关关闭或倍速解锁释放（轻干释放感） */
    TOGGLE_OFF,
    /** 主按钮确认、视频互动操作与成功结果 */
    ACTION_CONFIRM,
    /** 列表边缘撞边、下拉刷新阈值与组件回弹吸附 */
    BOUNDARY_SNAP,
    /** 内容长按、进入倍速或手势切全屏 */
    LONG_PRESS_SNAP,
    /** 错误、删除警告或操作失败的双短击 */
    ERROR_REJECT,
    /** 进度条或精细手势的轻刻度 */
    SEEK_TICK,
    /** 章节吸附、高能节点或进入精细拖动模式的明显刻度 */
    SEEK_SNAP,
    /** 长按一键三连蓄力三阶渐强脉冲 */
    TRIPLE_CHARGE_LOW,
    TRIPLE_CHARGE_MID,
    TRIPLE_CHARGE_HIGH,
    /** 一键三连完成瞬间的清脆双脉冲 */
    TRIPLE_COMPLETE,
    /** 设备接力卡片甩出的紧致磁吸反馈 */
    GLASS_SNAP,
    /** 长按倍速锁定双脉冲 */
    SPEED_LOCK,
}

data class RichHapticStep(
    val primitiveId: Int,
    val scale: Float,
    val delayMs: Int = 0,
)

private object RichHapticPrimitiveIds {
    const val CLICK = 1
    const val TICK = 7
    const val LOW_TICK = 8
}

private object RichHapticPredefinedEffectIds {
    const val EFFECT_CLICK = 0
    const val EFFECT_DOUBLE_CLICK = 1
    const val EFFECT_TICK = 2
    const val EFFECT_HEAVY_CLICK = 5
}

/** 根据功能场景与 Compose 触感语义解析对应的紧致触感模式。 */
fun resolveSceneRichHapticPattern(
    scene: AppHapticScene,
    hapticFeedbackType: HapticFeedbackType,
): AppRichHapticPattern = when (hapticFeedbackType) {
    HapticFeedbackType.ToggleOn -> AppRichHapticPattern.TOGGLE_ON
    HapticFeedbackType.ToggleOff,
    HapticFeedbackType.GestureEnd,
    -> AppRichHapticPattern.TOGGLE_OFF
    HapticFeedbackType.Reject -> AppRichHapticPattern.ERROR_REJECT
    HapticFeedbackType.GestureThresholdActivate -> when (scene) {
        AppHapticScene.PLAYER_SEEK,
        AppHapticScene.PLAYER_GESTURES,
        -> AppRichHapticPattern.SEEK_SNAP
        else -> AppRichHapticPattern.BOUNDARY_SNAP
    }
    HapticFeedbackType.LongPress -> when (scene) {
        AppHapticScene.PLAYER_SEEK -> AppRichHapticPattern.SEEK_SNAP
        else -> AppRichHapticPattern.LONG_PRESS_SNAP
    }
    HapticFeedbackType.Confirm,
    HapticFeedbackType.ContextClick,
    -> when (scene) {
        AppHapticScene.NAVIGATION -> AppRichHapticPattern.NAVIGATION_TAP
        AppHapticScene.MENUS -> AppRichHapticPattern.MENU_TICK
        else -> AppRichHapticPattern.ACTION_CONFIRM
    }
    HapticFeedbackType.SegmentTick,
    HapticFeedbackType.SegmentFrequentTick,
    -> when (scene) {
        AppHapticScene.PLAYER_SEEK -> AppRichHapticPattern.SEEK_TICK
        AppHapticScene.NAVIGATION -> AppRichHapticPattern.NAVIGATION_TAP
        AppHapticScene.MENUS -> AppRichHapticPattern.MENU_TICK
        else -> AppRichHapticPattern.SELECTION_TICK
    }
    HapticFeedbackType.KeyboardTap,
    HapticFeedbackType.VirtualKey,
    -> when (scene) {
        AppHapticScene.NAVIGATION -> AppRichHapticPattern.NAVIGATION_TAP
        AppHapticScene.MENUS -> AppRichHapticPattern.MENU_TICK
        else -> AppRichHapticPattern.CONTROL_TAP
    }
    HapticFeedbackType.TextHandleMove -> when (scene) {
        AppHapticScene.CONTROLS -> AppRichHapticPattern.CONTROL_TAP
        AppHapticScene.NAVIGATION -> AppRichHapticPattern.NAVIGATION_TAP
        AppHapticScene.MENUS -> AppRichHapticPattern.MENU_TICK
        AppHapticScene.ADJUSTMENT,
        AppHapticScene.TEXT,
        -> AppRichHapticPattern.SELECTION_TICK
        AppHapticScene.PLAYER_SEEK,
        AppHapticScene.PLAYER_GESTURES,
        -> AppRichHapticPattern.SEEK_TICK
        AppHapticScene.VIDEO_ACTIONS,
        AppHapticScene.RESULTS,
        -> AppRichHapticPattern.ACTION_CONFIRM
        AppHapticScene.REFRESH -> AppRichHapticPattern.BOUNDARY_SNAP
        AppHapticScene.LONG_PRESS -> AppRichHapticPattern.LONG_PRESS_SNAP
    }
    else -> AppRichHapticPattern.CONTROL_TAP
}

/** 纯策略解析：根据当前设备支持的原语集合与触感质感预设选出微波形编排；返回空列表表示继续尝试预置效果或 View 回退。 */
fun resolveRichHapticSteps(
    pattern: AppRichHapticPattern,
    supportedPrimitives: Set<Int>,
    texture: AppHapticTexture = AppHapticTexture.CRISP_TIGHT,
): List<RichHapticStep> {
    if (supportedPrimitives.isEmpty()) return emptyList()

    fun scaled(rawScale: Float): Float =
        (rawScale * texture.scaleMultiplier).coerceIn(0.18f, 1.0f)

    fun singleTickFirst(tickScale: Float, clickScale: Float): List<RichHapticStep> = when {
        RichHapticPrimitiveIds.TICK in supportedPrimitives ->
            listOf(RichHapticStep(RichHapticPrimitiveIds.TICK, scale = scaled(tickScale)))
        RichHapticPrimitiveIds.CLICK in supportedPrimitives ->
            listOf(RichHapticStep(RichHapticPrimitiveIds.CLICK, scale = scaled(clickScale)))
        else -> emptyList()
    }

    fun singleClickFirst(clickScale: Float, tickScale: Float): List<RichHapticStep> = when {
        RichHapticPrimitiveIds.CLICK in supportedPrimitives ->
            listOf(RichHapticStep(RichHapticPrimitiveIds.CLICK, scale = scaled(clickScale)))
        RichHapticPrimitiveIds.TICK in supportedPrimitives ->
            listOf(RichHapticStep(RichHapticPrimitiveIds.TICK, scale = scaled(tickScale)))
        else -> emptyList()
    }

    fun singleFineTick(tickScale: Float, lowTickScale: Float): List<RichHapticStep> = when {
        RichHapticPrimitiveIds.TICK in supportedPrimitives ->
            listOf(RichHapticStep(RichHapticPrimitiveIds.TICK, scale = scaled(tickScale)))
        RichHapticPrimitiveIds.LOW_TICK in supportedPrimitives ->
            listOf(RichHapticStep(RichHapticPrimitiveIds.LOW_TICK, scale = scaled(lowTickScale)))
        else -> emptyList()
    }

    fun risingSnapPair(firstScale: Float, secondScale: Float, delayMs: Int): List<RichHapticStep> {
        val hasTick = RichHapticPrimitiveIds.TICK in supportedPrimitives
        val hasClick = RichHapticPrimitiveIds.CLICK in supportedPrimitives
        return when {
            hasTick && hasClick -> listOf(
                RichHapticStep(RichHapticPrimitiveIds.TICK, scale = scaled(firstScale)),
                RichHapticStep(RichHapticPrimitiveIds.CLICK, scale = scaled(secondScale), delayMs = delayMs),
            )
            hasClick -> listOf(
                RichHapticStep(RichHapticPrimitiveIds.CLICK, scale = scaled((firstScale * 0.94f).coerceAtLeast(0.55f))),
                RichHapticStep(RichHapticPrimitiveIds.CLICK, scale = scaled(secondScale), delayMs = delayMs),
            )
            hasTick -> listOf(
                RichHapticStep(RichHapticPrimitiveIds.TICK, scale = scaled(firstScale)),
                RichHapticStep(RichHapticPrimitiveIds.TICK, scale = scaled(secondScale), delayMs = delayMs),
            )
            else -> emptyList()
        }
    }

    return when (pattern) {
        AppRichHapticPattern.SELECTION_TICK -> singleFineTick(tickScale = 0.34f, lowTickScale = 0.44f)
        AppRichHapticPattern.SEEK_TICK -> singleFineTick(tickScale = 0.38f, lowTickScale = 0.48f)
        AppRichHapticPattern.NAVIGATION_TAP -> singleTickFirst(tickScale = 0.56f, clickScale = 0.44f)
        AppRichHapticPattern.MENU_TICK -> singleTickFirst(tickScale = 0.50f, clickScale = 0.40f)
        AppRichHapticPattern.TOGGLE_OFF -> singleTickFirst(tickScale = 0.44f, clickScale = 0.36f)
        AppRichHapticPattern.CONTROL_TAP -> singleClickFirst(clickScale = 0.52f, tickScale = 0.60f)
        AppRichHapticPattern.TOGGLE_ON -> singleClickFirst(clickScale = 0.68f, tickScale = 0.72f)
        AppRichHapticPattern.BOUNDARY_SNAP -> singleClickFirst(clickScale = 0.64f, tickScale = 0.70f)
        AppRichHapticPattern.ACTION_CONFIRM -> singleClickFirst(clickScale = 0.78f, tickScale = 0.82f)
        AppRichHapticPattern.SEEK_SNAP -> singleClickFirst(clickScale = 0.82f, tickScale = 0.84f)
        AppRichHapticPattern.LONG_PRESS_SNAP -> singleClickFirst(clickScale = 0.86f, tickScale = 0.88f)
        AppRichHapticPattern.TRIPLE_CHARGE_LOW -> singleFineTick(tickScale = 0.34f, lowTickScale = 0.42f)
        AppRichHapticPattern.TRIPLE_CHARGE_MID -> when {
            RichHapticPrimitiveIds.TICK in supportedPrimitives ->
                listOf(RichHapticStep(RichHapticPrimitiveIds.TICK, scale = scaled(0.58f)))
            RichHapticPrimitiveIds.LOW_TICK in supportedPrimitives ->
                listOf(RichHapticStep(RichHapticPrimitiveIds.LOW_TICK, scale = scaled(0.68f)))
            RichHapticPrimitiveIds.CLICK in supportedPrimitives ->
                listOf(RichHapticStep(RichHapticPrimitiveIds.CLICK, scale = scaled(0.50f)))
            else -> emptyList()
        }
        AppRichHapticPattern.TRIPLE_CHARGE_HIGH -> singleClickFirst(clickScale = 0.76f, tickScale = 0.82f)
        AppRichHapticPattern.ERROR_REJECT -> {
            val primitive = when {
                RichHapticPrimitiveIds.CLICK in supportedPrimitives -> RichHapticPrimitiveIds.CLICK
                RichHapticPrimitiveIds.TICK in supportedPrimitives -> RichHapticPrimitiveIds.TICK
                else -> return emptyList()
            }
            listOf(
                RichHapticStep(primitiveId = primitive, scale = scaled(0.70f)),
                RichHapticStep(primitiveId = primitive, scale = scaled(0.88f), delayMs = 36),
            )
        }
        AppRichHapticPattern.TRIPLE_COMPLETE -> risingSnapPair(firstScale = 0.64f, secondScale = 1.0f, delayMs = 28)
        AppRichHapticPattern.GLASS_SNAP -> when {
            RichHapticPrimitiveIds.CLICK in supportedPrimitives &&
                RichHapticPrimitiveIds.TICK in supportedPrimitives -> listOf(
                RichHapticStep(RichHapticPrimitiveIds.CLICK, scale = scaled(0.78f)),
                RichHapticStep(RichHapticPrimitiveIds.TICK, scale = scaled(0.46f), delayMs = 24),
            )
            else -> singleClickFirst(clickScale = 0.78f, tickScale = 0.75f)
        }
        AppRichHapticPattern.SPEED_LOCK -> risingSnapPair(firstScale = 0.64f, secondScale = 0.86f, delayMs = 28)
    }
}

/**
 * Tier 2：设备未暴露 Composition 原语、但 HAL 确认支持 Predefined 效果时，
 * 直接调用硬件标定的 EFFECT_* 短脉冲，避免走系统泛用回退波。
 */
fun resolveRichHapticPredefinedEffect(
    pattern: AppRichHapticPattern,
    supportedEffects: Set<Int>,
    texture: AppHapticTexture = AppHapticTexture.CRISP_TIGHT,
): Int? {
    if (supportedEffects.isEmpty()) return null
    val candidates = when (pattern) {
        AppRichHapticPattern.SELECTION_TICK,
        AppRichHapticPattern.SEEK_TICK,
        AppRichHapticPattern.NAVIGATION_TAP,
        AppRichHapticPattern.MENU_TICK,
        AppRichHapticPattern.TOGGLE_OFF,
        AppRichHapticPattern.TRIPLE_CHARGE_LOW,
        AppRichHapticPattern.TRIPLE_CHARGE_MID,
        -> intArrayOf(RichHapticPredefinedEffectIds.EFFECT_TICK)

        AppRichHapticPattern.CONTROL_TAP,
        AppRichHapticPattern.BOUNDARY_SNAP,
        AppRichHapticPattern.GLASS_SNAP,
        -> if (texture == AppHapticTexture.SOFT_BALANCED) {
            intArrayOf(RichHapticPredefinedEffectIds.EFFECT_TICK, RichHapticPredefinedEffectIds.EFFECT_CLICK)
        } else {
            intArrayOf(RichHapticPredefinedEffectIds.EFFECT_CLICK)
        }

        AppRichHapticPattern.TOGGLE_ON,
        AppRichHapticPattern.TRIPLE_CHARGE_HIGH,
        -> intArrayOf(RichHapticPredefinedEffectIds.EFFECT_CLICK)

        AppRichHapticPattern.ACTION_CONFIRM -> if (texture == AppHapticTexture.SOFT_BALANCED) {
            intArrayOf(RichHapticPredefinedEffectIds.EFFECT_TICK)
        } else {
            intArrayOf(RichHapticPredefinedEffectIds.EFFECT_CLICK, RichHapticPredefinedEffectIds.EFFECT_HEAVY_CLICK)
        }

        AppRichHapticPattern.SEEK_SNAP -> if (texture == AppHapticTexture.SOFT_BALANCED) {
            intArrayOf(RichHapticPredefinedEffectIds.EFFECT_CLICK)
        } else {
            intArrayOf(RichHapticPredefinedEffectIds.EFFECT_CLICK, RichHapticPredefinedEffectIds.EFFECT_HEAVY_CLICK)
        }

        AppRichHapticPattern.LONG_PRESS_SNAP -> if (texture == AppHapticTexture.SOFT_BALANCED) {
            intArrayOf(RichHapticPredefinedEffectIds.EFFECT_CLICK, RichHapticPredefinedEffectIds.EFFECT_HEAVY_CLICK)
        } else {
            intArrayOf(RichHapticPredefinedEffectIds.EFFECT_HEAVY_CLICK, RichHapticPredefinedEffectIds.EFFECT_CLICK)
        }

        AppRichHapticPattern.ERROR_REJECT,
        AppRichHapticPattern.TRIPLE_COMPLETE,
        AppRichHapticPattern.SPEED_LOCK,
        -> intArrayOf(
            RichHapticPredefinedEffectIds.EFFECT_DOUBLE_CLICK,
            RichHapticPredefinedEffectIds.EFFECT_HEAVY_CLICK,
            RichHapticPredefinedEffectIds.EFFECT_CLICK,
        )
    }
    return candidates.firstOrNull { it in supportedEffects }
}

/**
 * 复用既有 AppHapticScene 位掩码与 AppActionHaptics 去重边界的高阶线性马达触感入口。
 */
@Composable
expect fun rememberRichHapticFeedback(
    scene: AppHapticScene,
): (AppRichHapticPattern) -> Unit

@Composable
internal expect fun rememberPlatformRichHapticDispatcher(): ((AppRichHapticPattern, AppHapticTexture) -> Unit)?

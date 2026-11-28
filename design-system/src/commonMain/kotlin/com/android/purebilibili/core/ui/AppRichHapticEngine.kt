package com.android.purebilibili.core.ui

import androidx.compose.runtime.Composable

/**
 * 面向线性马达的高阶语义触感模式。
 * 支持 Android 11+ VibrationEffect.Composition 的硬件直接编排原生原语，
 * 不支持的设备按对应 View.performHapticFeedback 常量无缝回退；桌面端静默空实现。
 */
enum class AppRichHapticPattern {
    /** 进度条或精细手势的轻刻度 */
    SEEK_TICK,
    /** 章节吸附、高能节点或进入精细拖动模式的明显刻度 */
    SEEK_SNAP,
    /** 长按一键三连蓄力三阶渐强脉冲 */
    TRIPLE_CHARGE_LOW,
    TRIPLE_CHARGE_MID,
    TRIPLE_CHARGE_HIGH,
    /** 一键三连完成瞬间的复合反馈 */
    TRIPLE_COMPLETE,
    /** 液态玻璃底栏近距吸附或设备接力卡片甩出的阻尼反馈 */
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
    const val QUICK_RISE = 2
    const val QUICK_FALL = 4
    const val THUD = 5
    const val TICK = 7
    const val LOW_TICK = 8
}

/** 纯策略解析：根据当前设备支持的原语集合选出最优微波形编排；返回空列表表示回退到 View 触感常量。 */
fun resolveRichHapticSteps(
    pattern: AppRichHapticPattern,
    supportedPrimitives: Set<Int>,
): List<RichHapticStep> {
    if (supportedPrimitives.isEmpty()) return emptyList()

    fun pickTickPrimitive(): Int? = when {
        RichHapticPrimitiveIds.LOW_TICK in supportedPrimitives -> RichHapticPrimitiveIds.LOW_TICK
        RichHapticPrimitiveIds.TICK in supportedPrimitives -> RichHapticPrimitiveIds.TICK
        else -> null
    }

    return when (pattern) {
        AppRichHapticPattern.SEEK_TICK -> {
            val primitive = pickTickPrimitive() ?: return emptyList()
            val scale = if (primitive == RichHapticPrimitiveIds.LOW_TICK) 0.34f else 0.26f
            listOf(RichHapticStep(primitiveId = primitive, scale = scale))
        }
        AppRichHapticPattern.SEEK_SNAP -> {
            val primitive = when {
                RichHapticPrimitiveIds.CLICK in supportedPrimitives -> RichHapticPrimitiveIds.CLICK
                RichHapticPrimitiveIds.TICK in supportedPrimitives -> RichHapticPrimitiveIds.TICK
                else -> return emptyList()
            }
            listOf(RichHapticStep(primitiveId = primitive, scale = 0.78f))
        }
        AppRichHapticPattern.TRIPLE_CHARGE_LOW -> {
            val primitive = pickTickPrimitive() ?: return emptyList()
            listOf(RichHapticStep(primitiveId = primitive, scale = 0.30f))
        }
        AppRichHapticPattern.TRIPLE_CHARGE_MID -> {
            val primitive = pickTickPrimitive() ?: return emptyList()
            listOf(RichHapticStep(primitiveId = primitive, scale = 0.56f))
        }
        AppRichHapticPattern.TRIPLE_CHARGE_HIGH -> {
            val primitive = when {
                RichHapticPrimitiveIds.TICK in supportedPrimitives -> RichHapticPrimitiveIds.TICK
                RichHapticPrimitiveIds.CLICK in supportedPrimitives -> RichHapticPrimitiveIds.CLICK
                else -> return emptyList()
            }
            listOf(RichHapticStep(primitiveId = primitive, scale = 0.84f))
        }
        AppRichHapticPattern.TRIPLE_COMPLETE -> {
            when {
                RichHapticPrimitiveIds.QUICK_RISE in supportedPrimitives &&
                    RichHapticPrimitiveIds.THUD in supportedPrimitives -> listOf(
                    RichHapticStep(RichHapticPrimitiveIds.QUICK_RISE, scale = 0.85f),
                    RichHapticStep(RichHapticPrimitiveIds.THUD, scale = 0.95f, delayMs = 18),
                )
                RichHapticPrimitiveIds.CLICK in supportedPrimitives -> listOf(
                    RichHapticStep(RichHapticPrimitiveIds.CLICK, scale = 0.95f),
                )
                else -> return emptyList()
            }
        }
        AppRichHapticPattern.GLASS_SNAP -> {
            when {
                RichHapticPrimitiveIds.QUICK_FALL in supportedPrimitives &&
                    RichHapticPrimitiveIds.THUD in supportedPrimitives -> listOf(
                    RichHapticStep(RichHapticPrimitiveIds.QUICK_FALL, scale = 0.55f),
                    RichHapticStep(RichHapticPrimitiveIds.THUD, scale = 0.72f, delayMs = 22),
                )
                RichHapticPrimitiveIds.CLICK in supportedPrimitives -> listOf(
                    RichHapticStep(RichHapticPrimitiveIds.CLICK, scale = 0.72f),
                )
                else -> return emptyList()
            }
        }
        AppRichHapticPattern.SPEED_LOCK -> {
            val primitive = when {
                RichHapticPrimitiveIds.TICK in supportedPrimitives -> RichHapticPrimitiveIds.TICK
                RichHapticPrimitiveIds.CLICK in supportedPrimitives -> RichHapticPrimitiveIds.CLICK
                else -> return emptyList()
            }
            listOf(
                RichHapticStep(primitiveId = primitive, scale = 0.55f),
                RichHapticStep(primitiveId = primitive, scale = 0.72f, delayMs = 35),
            )
        }
    }
}

/**
 * 复用既有 AppHapticScene 位掩码与 AppActionHaptics 去重边界的高阶线性马达触感入口。
 */
@Composable
expect fun rememberRichHapticFeedback(
    scene: AppHapticScene,
): (AppRichHapticPattern) -> Unit

package com.android.purebilibili.core.ui

import android.content.Context
import android.os.Build
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalView

internal fun resolveRichHapticFallbackConstant(
    pattern: AppRichHapticPattern,
    sdkInt: Int = Build.VERSION.SDK_INT,
): Int = when (pattern) {
    AppRichHapticPattern.SEEK_TICK,
    AppRichHapticPattern.TRIPLE_CHARGE_LOW,
    AppRichHapticPattern.TRIPLE_CHARGE_MID -> {
        if (sdkInt >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            HapticFeedbackConstants.SEGMENT_FREQUENT_TICK
        } else {
            HapticFeedbackConstants.CLOCK_TICK
        }
    }
    AppRichHapticPattern.SEEK_SNAP,
    AppRichHapticPattern.TRIPLE_CHARGE_HIGH,
    AppRichHapticPattern.SPEED_LOCK -> {
        if (sdkInt >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            HapticFeedbackConstants.SEGMENT_TICK
        } else {
            HapticFeedbackConstants.KEYBOARD_TAP
        }
    }
    AppRichHapticPattern.TRIPLE_COMPLETE,
    AppRichHapticPattern.GLASS_SNAP -> {
        if (sdkInt >= Build.VERSION_CODES.R) {
            HapticFeedbackConstants.CONFIRM
        } else {
            HapticFeedbackConstants.LONG_PRESS
        }
    }
}

internal object RichHapticEngine {
    private data class Capabilities(
        val vibrator: Vibrator?,
        val supportedPrimitives: Set<Int>,
    )

    @Volatile
    private var cachedCapabilities: Capabilities? = null

    private fun resolveCapabilities(context: Context): Capabilities {
        cachedCapabilities?.let { return it }
        val appContext = context.applicationContext ?: context
        val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            appContext.getSystemService(VibratorManager::class.java)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            appContext.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
        val activeVibrator = vibrator?.takeIf { it.hasVibrator() }
        val supported = if (activeVibrator != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            buildSet {
                val candidates = buildList {
                    add(VibrationEffect.Composition.PRIMITIVE_CLICK)
                    add(VibrationEffect.Composition.PRIMITIVE_TICK)
                    add(VibrationEffect.Composition.PRIMITIVE_QUICK_RISE)
                    add(VibrationEffect.Composition.PRIMITIVE_QUICK_FALL)
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        add(VibrationEffect.Composition.PRIMITIVE_LOW_TICK)
                        add(VibrationEffect.Composition.PRIMITIVE_THUD)
                    }
                }
                val supportFlags = activeVibrator.arePrimitivesSupported(*candidates.toIntArray())
                candidates.forEachIndexed { index, primitive ->
                    if (index < supportFlags.size && supportFlags[index]) {
                        add(primitive)
                    }
                }
            }
        } else {
            emptySet()
        }
        return Capabilities(activeVibrator, supported).also { cachedCapabilities = it }
    }

    fun perform(
        view: View,
        pattern: AppRichHapticPattern,
    ) {
        if (!view.isHapticFeedbackEnabled) return
        val caps = resolveCapabilities(view.context)
        val vibrator = caps.vibrator
        if (vibrator != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val steps = resolveRichHapticSteps(pattern, caps.supportedPrimitives)
            if (steps.isNotEmpty()) {
                val composition = VibrationEffect.startComposition()
                steps.forEach { step ->
                    composition.addPrimitive(step.primitiveId, step.scale, step.delayMs)
                }
                val effect = composition.compose()
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    val attrs = VibrationAttributes.Builder()
                        .setUsage(VibrationAttributes.USAGE_TOUCH)
                        .build()
                    vibrator.vibrate(effect, attrs)
                } else {
                    @Suppress("DEPRECATION")
                    vibrator.vibrate(effect)
                }
                return
            }
        }
        view.performHapticFeedback(resolveRichHapticFallbackConstant(pattern))
    }
}

@Composable
actual fun rememberRichHapticFeedback(
    scene: AppHapticScene,
): (AppRichHapticPattern) -> Unit {
    val view = LocalView.current
    val config by rememberUpdatedState(LocalAppThemeConfig.current)
    return remember(view, scene) {
        { pattern ->
            if (config.hapticFeedbackEnabled && config.hapticSettings.isEnabled(scene)) {
                AppActionHaptics.dispatch {
                    RichHapticEngine.perform(view = view, pattern = pattern)
                }
            } else {
                AppActionHaptics.suppressCurrentActionFeedback()
            }
        }
    }
}

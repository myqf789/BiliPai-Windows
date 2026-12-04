package com.android.purebilibili.core.ui

import android.content.Context
import android.database.ContentObserver
import android.media.AudioAttributes
import android.os.Build
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.Settings
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.withContext

/**
 * Tier 3：最终回退到 View.performHapticFeedback。
 * 避开 TEXT_HANDLE_MOVE / CONFIRM / SEGMENT_TICK 等在部分 ROM 上偏虚或拖尾的常量，
 * 优先选用全平台更紧致干脆的 CLOCK_TICK / KEYBOARD_TAP / CONTEXT_CLICK。
 */
internal fun resolveRichHapticFallbackConstant(
    pattern: AppRichHapticPattern,
    sdkInt: Int = Build.VERSION.SDK_INT,
    texture: AppHapticTexture = AppHapticTexture.CRISP_TIGHT,
): Int = when (pattern) {
    AppRichHapticPattern.SELECTION_TICK,
    AppRichHapticPattern.SEEK_TICK,
    AppRichHapticPattern.NAVIGATION_TAP,
    AppRichHapticPattern.MENU_TICK,
    AppRichHapticPattern.TOGGLE_OFF,
    AppRichHapticPattern.TRIPLE_CHARGE_LOW,
    -> HapticFeedbackConstants.CLOCK_TICK

    AppRichHapticPattern.CONTROL_TAP,
    AppRichHapticPattern.TOGGLE_ON,
    AppRichHapticPattern.TRIPLE_CHARGE_MID,
    AppRichHapticPattern.TRIPLE_CHARGE_HIGH,
    -> if (texture == AppHapticTexture.SOFT_BALANCED) {
        HapticFeedbackConstants.CLOCK_TICK
    } else {
        HapticFeedbackConstants.KEYBOARD_TAP
    }

    AppRichHapticPattern.ACTION_CONFIRM,
    AppRichHapticPattern.BOUNDARY_SNAP,
    AppRichHapticPattern.SEEK_SNAP,
    AppRichHapticPattern.LONG_PRESS_SNAP,
    AppRichHapticPattern.GLASS_SNAP,
    -> if (texture == AppHapticTexture.SOFT_BALANCED) {
        HapticFeedbackConstants.KEYBOARD_TAP
    } else {
        HapticFeedbackConstants.CONTEXT_CLICK
    }

    AppRichHapticPattern.TRIPLE_COMPLETE,
    AppRichHapticPattern.SPEED_LOCK,
    -> HapticFeedbackConstants.CONTEXT_CLICK

    AppRichHapticPattern.ERROR_REJECT -> if (sdkInt >= Build.VERSION_CODES.R) {
        HapticFeedbackConstants.REJECT
    } else {
        HapticFeedbackConstants.LONG_PRESS
    }
}

internal object RichHapticEngine {
    private data class Capabilities(
        val vibrator: Vibrator?,
        val supportedPrimitives: Set<Int>,
        val supportedPredefinedEffects: Set<Int>,
    )

    @Volatile
    private var cachedCapabilities: Capabilities? = null
    @Volatile
    private var legacyTouchFeedbackEnabled: Boolean? = null
    private val legacyTouchAttributes by lazy {
        AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
    }

    suspend fun observeSystemTouchFeedback(context: Context) = withContext(Dispatchers.IO) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return@withContext
        cachedCapabilities = resolveCapabilities(context)
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            observeLegacyTouchFeedback(context)
        }
    }

    @Suppress("DEPRECATION")
    private suspend fun observeLegacyTouchFeedback(context: Context) {
        val resolver = context.contentResolver
        val setting = Settings.System.HAPTIC_FEEDBACK_ENABLED
        callbackFlow {
            val observer = object : ContentObserver(null) {
                override fun onChange(selfChange: Boolean) {
                    trySend(Unit)
                }
            }
            resolver.registerContentObserver(Settings.System.getUriFor(setting), false, observer)
            trySend(Unit)
            awaitClose { resolver.unregisterContentObserver(observer) }
        }.conflate().collect {
            legacyTouchFeedbackEnabled = Settings.System.getInt(resolver, setting, 1) != 0
        }
    }

    private fun resolveCapabilities(appContext: Context): Capabilities {
        val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            appContext.getSystemService(VibratorManager::class.java)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            appContext.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
        val activeVibrator = vibrator?.takeIf { it.hasVibrator() }
        val supportedPrimitives = if (activeVibrator != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            buildSet {
                val candidates = buildList {
                    add(VibrationEffect.Composition.PRIMITIVE_CLICK)
                    add(VibrationEffect.Composition.PRIMITIVE_TICK)
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        add(VibrationEffect.Composition.PRIMITIVE_LOW_TICK)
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
        val supportedPredefinedEffects = if (activeVibrator != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            buildSet {
                val candidates = intArrayOf(
                    VibrationEffect.EFFECT_TICK,
                    VibrationEffect.EFFECT_CLICK,
                    VibrationEffect.EFFECT_HEAVY_CLICK,
                    VibrationEffect.EFFECT_DOUBLE_CLICK,
                )
                val supportFlags = activeVibrator.areEffectsSupported(*candidates)
                candidates.forEachIndexed { index, effectId ->
                    if (index < supportFlags.size && supportFlags[index] == Vibrator.VIBRATION_EFFECT_SUPPORT_YES) {
                        add(effectId)
                    }
                }
            }
        } else {
            emptySet()
        }
        return Capabilities(activeVibrator, supportedPrimitives, supportedPredefinedEffects)
    }

    private fun vibrateWithTouchAttributes(
        vibrator: Vibrator,
        effect: VibrationEffect,
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val attrs = VibrationAttributes.Builder()
                .setUsage(VibrationAttributes.USAGE_TOUCH)
                .build()
            vibrator.vibrate(effect, attrs)
        } else {
            @Suppress("DEPRECATION")
            vibrator.vibrate(effect, legacyTouchAttributes)
        }
    }

    fun perform(
        view: View,
        pattern: AppRichHapticPattern,
        texture: AppHapticTexture = AppHapticTexture.CRISP_TIGHT,
    ) {
        if (!view.isHapticFeedbackEnabled) return
        val platformManagesTouchFeedback = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
        val legacyTouchEnabled = legacyTouchFeedbackEnabled
        if (!platformManagesTouchFeedback && legacyTouchEnabled == false) return

        val caps = cachedCapabilities
        val vibrator = caps?.vibrator
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && caps != null && vibrator != null &&
            (platformManagesTouchFeedback || legacyTouchEnabled == true)
        ) {
            val steps = resolveRichHapticSteps(pattern, caps.supportedPrimitives, texture)
            if (steps.isNotEmpty()) {
                val composition = VibrationEffect.startComposition()
                steps.forEach { step ->
                    composition.addPrimitive(step.primitiveId, step.scale, step.delayMs)
                }
                vibrateWithTouchAttributes(vibrator, composition.compose())
                return
            }
            val predefinedEffectId = resolveRichHapticPredefinedEffect(pattern, caps.supportedPredefinedEffects, texture)
            if (predefinedEffectId != null) {
                vibrateWithTouchAttributes(vibrator, VibrationEffect.createPredefined(predefinedEffectId))
                return
            }
        }
        view.performHapticFeedback(resolveRichHapticFallbackConstant(pattern, texture = texture))
    }
}

/** 由应用进程作用域运行，Android 11–12L 持续监听系统触感开关。 */
suspend fun observeSystemTouchFeedback(context: Context) {
    RichHapticEngine.observeSystemTouchFeedback(context)
}

/** 供跨模块在既有开关与节流约束下直接派发紧致触感。 */
fun performRichHapticFeedback(
    view: View,
    pattern: AppRichHapticPattern,
    texture: AppHapticTexture = AppHapticTexture.CRISP_TIGHT,
) {
    RichHapticEngine.perform(view = view, pattern = pattern, texture = texture)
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
                    RichHapticEngine.perform(
                        view = view,
                        pattern = pattern,
                        texture = config.hapticTexture,
                    )
                }
            } else {
                AppActionHaptics.suppressCurrentActionFeedback()
            }
        }
    }
}

@Composable
internal actual fun rememberPlatformRichHapticDispatcher(): ((AppRichHapticPattern, AppHapticTexture) -> Unit)? {
    val view = LocalView.current
    val latestView = rememberUpdatedState(view)
    return remember(view) {
        { pattern, texture ->
            RichHapticEngine.perform(
                view = latestView.value,
                pattern = pattern,
                texture = texture,
            )
        }
    }
}

package com.android.purebilibili.core.util

import android.app.Activity
import android.content.Context
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.hardware.Sensor
import android.hardware.SensorManager
import android.os.Build
import androidx.window.layout.WindowMetricsCalculator
import com.android.purebilibili.core.platform.PlatformContext

@Suppress("DEPRECATION")
fun Activity.resolveAppDisplayContext(
    configuration: Configuration = resources.configuration,
    hasCurrentFoldingFeature: Boolean = false,
    foldPosture: AppFoldPosture = AppFoldPosture.None,
): AppDisplayContext {
    val density = resources.displayMetrics.density.coerceAtLeast(1f)
    val maximumBounds = runCatching {
        WindowMetricsCalculator.getOrCreate().computeMaximumWindowMetrics(this).bounds
    }.getOrNull()
    val currentDisplay = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) display
        else windowManager.defaultDisplay
    }.getOrNull()
    val displayMode = runCatching { currentDisplay?.mode }.getOrNull()
    val hasHingeAngleSensor = hasFoldableHingeAngleSensor()

    return resolveAppDisplayContext(
        AppDisplayContextInput(
            currentWindowWidthDp = configuration.screenWidthDp,
            currentWindowHeightDp = configuration.screenHeightDp,
            smallestScreenWidthDp = configuration.smallestScreenWidthDp,
            maximumWindowWidthDp = maximumBounds?.let { (it.width() / density).toInt() },
            maximumWindowHeightDp = maximumBounds?.let { (it.height() / density).toInt() },
            configurationOrientation = configuration.orientation,
            displayRotation = currentDisplay?.rotation,
            displayModeWidthPx = displayMode?.physicalWidth,
            displayModeHeightPx = displayMode?.physicalHeight,
            hasCurrentFoldingFeature = hasCurrentFoldingFeature,
            hasHingeAngleSensor = hasHingeAngleSensor,
            isInMultiWindowMode = isInMultiWindowMode,
            foldPosture = foldPosture,
        )
    )
}

fun Context.hasFoldableHingeAngleSensor(): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return false
    if (declaresFoldableHingeAngleSensor()) return true
    val sensorManager = getSystemService(SensorManager::class.java) ?: return false
    return sensorManager.findFoldableHingeAngleSensors().isNotEmpty()
}

fun Context.declaresFoldableHingeAngleSensor(): Boolean = runCatching {
    packageManager.hasSystemFeature(PackageManager.FEATURE_SENSOR_HINGE_ANGLE)
}.getOrDefault(false)

fun isVendorFoldableHingeSensor(
    type: Int,
    name: String,
    stringType: String,
    maximumRange: Float,
    reportingMode: Int,
): Boolean {
    if (type < Sensor.TYPE_DEVICE_PRIVATE_BASE) return false
    val combined = "$name $stringType".lowercase()
    val hasAngleTerm = combined.contains("angle") || combined.contains("deg")
    // 排除 fold_status / hall_state / 副屏光感 / 副屏 IMU 等非角度传感器，避免枚举状态值（如 0.0）抢占铰链角度源。
    val isNonAngleSensor = combined.contains("status") ||
        combined.contains("state") ||
        combined.contains("switch") ||
        combined.contains("detect") ||
        combined.contains("light") ||
        combined.contains("ambient") ||
        combined.contains("als") ||
        combined.contains("cct") ||
        combined.contains("prox") ||
        combined.contains("sar") ||
        combined.contains("acc") ||
        combined.contains("gyro") ||
        combined.contains("mag") ||
        combined.contains("temp")
    if (isNonAngleSensor && !hasAngleTerm) return false
    val matchesKeyword = combined.contains("hinge") ||
        combined.contains("fold") ||
        (hasAngleTerm && (
            combined.contains("hall") ||
                combined.contains("posture") ||
                combined.contains("screen") ||
                combined.contains("lid") ||
                combined.contains("flip") ||
                combined.contains("dual") ||
                combined.contains("duo")
            ))
    if (!matchesKeyword) return false
    val rangeOk = maximumRange.isFinite() && (maximumRange in 150f..360f || maximumRange == 0f)
    return rangeOk && (
        reportingMode == Sensor.REPORTING_MODE_CONTINUOUS ||
            reportingMode == Sensor.REPORTING_MODE_ON_CHANGE
        )
}

fun isSuspiciousFoldableDiagnosticSensor(
    type: Int,
    name: String,
    stringType: String,
): Boolean {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && type == Sensor.TYPE_HINGE_ANGLE) {
        return true
    }
    val combined = "$name $stringType".lowercase()
    return combined.contains("hinge") ||
        combined.contains("fold") ||
        combined.contains("posture") ||
        combined.contains("hall") ||
        combined.contains("flip") ||
        combined.contains("lid") ||
        combined.contains("duo") ||
        (combined.contains("angle") && type >= Sensor.TYPE_DEVICE_PRIVATE_BASE)
}

fun SensorManager.findFoldableHingeAngleSensors(): List<Sensor> {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return emptyList()
    val allSensors = runCatching { getSensorList(Sensor.TYPE_ALL) }.getOrNull().orEmpty()
    val standardSensors = listOfNotNull(
        getDefaultSensor(Sensor.TYPE_HINGE_ANGLE, false),
        getDefaultSensor(Sensor.TYPE_HINGE_ANGLE, true),
    ) + allSensors.filter { it.type == Sensor.TYPE_HINGE_ANGLE }
    val vendorSensors = allSensors.filter { sensor ->
        isVendorFoldableHingeSensor(
            type = sensor.type,
            name = sensor.name.orEmpty(),
            stringType = sensor.stringType.orEmpty(),
            maximumRange = sensor.maximumRange,
            reportingMode = sensor.reportingMode,
        )
    }
    return (standardSensors.sortedBy { it.isWakeUpSensor } + vendorSensors)
        .distinctBy { Triple(it.type, it.name, it.isWakeUpSensor) }
}

fun SensorManager.findSuspiciousUnmatchedFoldableSensors(
    matched: List<Sensor>,
): List<Sensor> {
    val matchedKeys = matched.mapTo(HashSet()) { Triple(it.type, it.name, it.isWakeUpSensor) }
    val allSensors = runCatching { getSensorList(Sensor.TYPE_ALL) }.getOrNull().orEmpty()
    return allSensors.filter { sensor ->
        Triple(sensor.type, sensor.name, sensor.isWakeUpSensor) !in matchedKeys &&
            isSuspiciousFoldableDiagnosticSensor(
                type = sensor.type,
                name = sensor.name.orEmpty(),
                stringType = sensor.stringType.orEmpty(),
            )
    }.distinctBy { Triple(it.type, it.name, it.isWakeUpSensor) }
}

fun Context.isLargeScreenOrFoldableConfiguration(): Boolean {
    return resolveLargeScreenOrFoldableConfiguration(
        smallestScreenWidthDp = resources.configuration.smallestScreenWidthDp,
        hasHingeAngleSensor = declaresFoldableHingeAngleSensor(),
    )
}

actual fun isLargeScreenOrFoldablePlatform(context: PlatformContext): Boolean =
    context.isLargeScreenOrFoldableConfiguration()

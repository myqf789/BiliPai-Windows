package com.android.purebilibili.feature.settings

import android.Manifest
import android.app.AppOpsManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import coil3.compose.AsyncImage
import com.android.purebilibili.core.platform.LocalPlatformContext
import com.android.purebilibili.core.platform.PlatformContext
import com.android.purebilibili.core.ui.components.AppIcon
import android.content.ActivityNotFoundException
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.window.DialogWindowProvider
import androidx.compose.runtime.DisposableEffect
import java.io.File

actual fun platformSdkIntFull(): Int = if (Build.VERSION.SDK_INT >= 36) Build.VERSION.SDK_INT_FULL else 0

@Composable
actual fun ConfigureTransparentModalDialogWindow() {
    val dialogView = LocalView.current
    DisposableEffect(dialogView) {
        val window = (dialogView.parent as? DialogWindowProvider)?.window
        if (window == null) {
            onDispose { }
        } else {
            val originalDim = window.attributes.dimAmount
            val originalAnimations = window.attributes.windowAnimations
            window.setDimAmount(0f)
            window.setWindowAnimations(0)
            onDispose {
                window.setDimAmount(originalDim)
                window.setWindowAnimations(originalAnimations)
            }
        }
    }
}

@Composable
actual fun rememberLegacyWriteStoragePermissionRequester(onResult: (Boolean) -> Unit): () -> Unit {
    val context = androidx.compose.ui.platform.LocalContext.current
    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = onResult,
    )
    return {
        if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.P &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED
        ) {
            launcher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
        } else {
            onResult(true)
        }
    }
}

actual fun openDonationPaymentApp(context: PlatformContext, channelName: String): String? {
    val (packageName, unavailableKey) = when (channelName) {
        "ALIPAY" -> "com.eg.android.AlipayGphone" to "settings_donate_alipay_unavailable"
        else -> "com.tencent.mm" to "settings_donate_wechat_unavailable"
    }
    val intent = context.packageManager.getLaunchIntentForPackage(packageName) ?: return unavailableKey
    return try {
        context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        null
    } catch (_: ActivityNotFoundException) {
        unavailableKey
    } catch (_: SecurityException) {
        unavailableKey
    }
}

actual fun hasPostNotificationPermission(context: PlatformContext): Boolean {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS,
        ) == PackageManager.PERMISSION_GRANTED
    } else {
        true
    }
}

@Composable
actual fun rememberNotificationPermissionRequester(onResult: (Boolean) -> Unit): () -> Unit {
    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = onResult,
    )
    return {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            onResult(true)
        }
    }
}

actual fun openSystemNotificationSettings(context: PlatformContext): Boolean = runCatching {
    val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
            putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
        }
    } else {
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", context.packageName, null)
        }
    }.apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
    context.startActivity(intent)
    true
}.getOrDefault(false)

actual fun openSystemAppDetailsSettings(context: PlatformContext): Boolean = runCatching {
    val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
        data = Uri.fromParts("package", context.packageName, null)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    context.startActivity(intent)
    true
}.getOrDefault(false)

actual fun hasOverlayPermission(context: PlatformContext): Boolean {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
        Settings.canDrawOverlays(context)
    } else {
        true
    }
}

actual fun openOverlayPermissionSettings(context: PlatformContext): Boolean = runCatching {
    val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
        Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            Uri.parse("package:${context.packageName}"),
        )
    } else {
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", context.packageName, null)
        }
    }.apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
    context.startActivity(intent)
    true
}.getOrDefault(false)

@Suppress("DEPRECATION")
actual fun hasPipPermission(context: PlatformContext): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return false
    return runCatching {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager ?: return@runCatching true
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            appOps.unsafeCheckOpNoThrow(
                AppOpsManager.OPSTR_PICTURE_IN_PICTURE,
                android.os.Process.myUid(),
                context.packageName,
            )
        } else {
            appOps.checkOpNoThrow(
                AppOpsManager.OPSTR_PICTURE_IN_PICTURE,
                android.os.Process.myUid(),
                context.packageName,
            )
        }
        mode == AppOpsManager.MODE_ALLOWED
    }.getOrDefault(true)
}

actual fun openPipPermissionSettings(context: PlatformContext): Boolean = runCatching {
    val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        Intent(
            "android.settings.PICTURE_IN_PICTURE_SETTINGS",
            Uri.parse("package:${context.packageName}"),
        )
    } else {
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", context.packageName, null)
        }
    }.apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
    context.startActivity(intent)
    true
}.getOrDefault(false)

@Suppress("DEPRECATION")
actual fun triggerHapticPulse(
    context: PlatformContext,
    durationMs: Long,
    amplitude: Int,
) {
    runCatching {
        val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val manager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            manager?.defaultVibrator
        } else {
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        } ?: return
        if (!vibrator.hasVibrator()) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val resolvedAmplitude = if (amplitude in 1..255) amplitude else VibrationEffect.DEFAULT_AMPLITUDE
            vibrator.vibrate(VibrationEffect.createOneShot(durationMs.coerceAtLeast(1L), resolvedAmplitude))
        } else {
            vibrator.vibrate(durationMs.coerceAtLeast(1L))
        }
    }
}

actual fun supportsCustomLauncherIcons(): Boolean = true

actual fun supportsFoldableHingeDiagnostics(): Boolean = true

actual fun openPathInSystem(context: PlatformContext, path: String): Boolean = runCatching {
    val file = File(path)
    if (!file.exists()) return false
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    val intent = Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(uri, "*/*")
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(intent)
    true
}.getOrDefault(false)

@Composable
actual fun rememberPlatformAccessibilityAnnouncer(): (String) -> Unit {
    val view = LocalView.current
    return { message -> view.announceForAccessibility(message) }
}

private val launcherIconSyncMutex = kotlinx.coroutines.sync.Mutex()
private const val THEME_ICON_INDEX_PREF = "theme_palette_index"

actual fun persistLegacyDisplayMode(context: PlatformContext, mode: Int) {
    context.getSharedPreferences("app_prefs", Context.MODE_PRIVATE)
        .edit()
        .putInt("display_mode", mode)
        .apply()
}

actual suspend fun syncPlatformLauncherIcon(context: PlatformContext) =
    kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        launcherIconSyncMutex.withLock {
            applyAndroidSavedLauncherIcon(context)
        }
    }

actual suspend fun syncPlatformThemeLauncherIcon(context: PlatformContext, index: Int) =
    kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        launcherIconSyncMutex.withLock {
            val prefs = context.getSharedPreferences("app_icon_cache", Context.MODE_PRIVATE)
            if (prefs.getInt(THEME_ICON_INDEX_PREF, com.android.purebilibili.core.store.DEFAULT_BILIPAI_THEME_ICON_INDEX) != index) {
                prefs.edit().putInt(THEME_ICON_INDEX_PREF, index).commit()
            }
            if (com.android.purebilibili.core.store.SettingsManager.getAppIconSync(context) == com.android.purebilibili.core.store.BILIPAI_THEME_ICON_KEY) {
                applyAndroidSavedLauncherIcon(context)
            }
        }
    }

private fun applyAndroidSavedLauncherIcon(context: Context) {
    val pm = context.packageManager
    val themeIndex = context.getSharedPreferences("app_icon_cache", Context.MODE_PRIVATE)
        .getInt(THEME_ICON_INDEX_PREF, com.android.purebilibili.core.store.DEFAULT_BILIPAI_THEME_ICON_INDEX)
    val target = com.android.purebilibili.core.store.resolveAppIconLauncherAlias(
        context.packageName,
        com.android.purebilibili.core.store.SettingsManager.getAppIconSync(context),
        splashIconVisible = com.android.purebilibili.core.store.SettingsManager.isSplashIconAnimationEnabledSync(context),
        appearance = com.android.purebilibili.core.store.SettingsManager.getAppIconAppearanceSync(context),
        themeIconIndex = themeIndex,
    )
    val changes = mutableListOf<Pair<android.content.ComponentName, Int>>()
    val targetComponent = android.content.ComponentName(context.packageName, target)
    if (pm.getComponentEnabledSetting(targetComponent) != PackageManager.COMPONENT_ENABLED_STATE_ENABLED) {
        changes += targetComponent to PackageManager.COMPONENT_ENABLED_STATE_ENABLED
    }
    val managed = com.android.purebilibili.core.store.allManagedAppIconLauncherAliases(context.packageName)
    @Suppress("DEPRECATION")
    val active = pm.queryIntentActivities(
        Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setPackage(context.packageName),
        0,
    )
    for (entry in active) {
        val alias = entry.activityInfo.name
        if (alias != target && alias in managed) {
            changes += android.content.ComponentName(context.packageName, alias) to PackageManager.COMPONENT_ENABLED_STATE_DISABLED
        }
    }
    if (changes.isEmpty()) return
    if (Build.VERSION.SDK_INT >= 33) {
        pm.setComponentEnabledSettings(changes.map { (component, state) ->
            PackageManager.ComponentEnabledSetting(component, state, PackageManager.DONT_KILL_APP)
        })
    } else {
        changes.forEach { (component, state) ->
            pm.setComponentEnabledSetting(component, state, PackageManager.DONT_KILL_APP)
        }
    }
}

private const val BUNDLED_DEFAULT_PROFILE_PREFS = "settings_profile_defaults"
private const val BUNDLED_DEFAULT_PROFILE_APPLIED_KEY = "bundled_default_applied_v1"

actual fun hasBundledDefaultSettingsMarker(context: PlatformContext): Boolean =
    context.getSharedPreferences(BUNDLED_DEFAULT_PROFILE_PREFS, Context.MODE_PRIVATE)
        .getBoolean(BUNDLED_DEFAULT_PROFILE_APPLIED_KEY, false)

actual fun markBundledDefaultSettingsApplied(context: PlatformContext) {
    context.getSharedPreferences(BUNDLED_DEFAULT_PROFILE_PREFS, Context.MODE_PRIVATE)
        .edit()
        .putBoolean(BUNDLED_DEFAULT_PROFILE_APPLIED_KEY, true)
        .apply()
}

actual fun checkPlatformPermissionGranted(context: PlatformContext, permission: String): Boolean =
    ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED

actual fun readTextFromPlatformClipboard(context: PlatformContext): String? = runCatching {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        ?: return@runCatching null
    clipboard.primaryClip
        ?.takeIf { it.itemCount > 0 }
        ?.getItemAt(0)
        ?.coerceToText(context)
        ?.toString()
}.getOrNull()

@Composable
actual fun LauncherIconPreviewImage(
    iconName: String,
    contentDescription: String?,
    modifier: Modifier,
) {
    val context = LocalPlatformContext.current
    val resId = remember(context, iconName) {
        context.resources.getIdentifier(iconName, "mipmap", context.packageName)
            .takeIf { it != 0 }
            ?: context.resources.getIdentifier(iconName, "drawable", context.packageName)
    }
    if (resId != 0) {
        AsyncImage(
            model = resId,
            contentDescription = contentDescription,
            modifier = modifier,
        )
    } else {
        Box(modifier = modifier, contentAlignment = Alignment.Center) {
            AppIcon(Icons.Outlined.Apps, contentDescription = contentDescription)
        }
    }
}

actual fun currentPlatformDeviceHardwareInfo(): PlatformDeviceHardwareInfo = PlatformDeviceHardwareInfo(
    manufacturer = Build.MANUFACTURER,
    model = Build.MODEL,
    osRelease = Build.VERSION.RELEASE,
    sdkInt = Build.VERSION.SDK_INT,
)

@Composable
actual fun rememberPlatformHostHardwareAccelerated(): Boolean = LocalView.current.isHardwareAccelerated

@Composable
actual fun rememberRichHapticPatternPerformer(): (
    pattern: com.android.purebilibili.core.ui.AppRichHapticPattern,
    texture: com.android.purebilibili.core.ui.AppHapticTexture,
) -> Unit {
    val view = LocalView.current
    return { pattern, texture ->
        com.android.purebilibili.core.ui.performRichHapticFeedback(
            view = view,
            pattern = pattern,
            texture = texture,
        )
    }
}

package com.android.purebilibili.core.theme

import android.app.WallpaperManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.android.purebilibili.core.ui.findHostActivity

private const val SYSTEM_WALLPAPER_SETTLE_DELAY_MS = 200L

@Composable
actual fun rememberSystemWallpaperRefreshToken(dynamicColorActive: Boolean): Int {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var token by remember { mutableIntStateOf(0) }
    val shouldObserve = shouldObserveSystemWallpaperForDynamicColor(
        dynamicColorActive = dynamicColorActive,
        sdkInt = Build.VERSION.SDK_INT
    )

    DisposableEffect(context, lifecycleOwner, shouldObserve) {
        if (!shouldObserve || Build.VERSION.SDK_INT < Build.VERSION_CODES.O_MR1) {
            return@DisposableEffect onDispose { }
        }
        val wallpaperManager = WallpaperManager.getInstance(context)
        val handler = Handler(Looper.getMainLooper())
        var lastPaletteRefreshAtMs: Long? = null
        val markPaletteRefreshed = {
            lastPaletteRefreshAtMs = SystemClock.uptimeMillis()
            token += 1
        }
        val settledPaletteRefresh = Runnable { markPaletteRefreshed() }
        val requestPaletteRefreshFromWallpaperChange = {
            markPaletteRefreshed()
            handler.removeCallbacks(settledPaletteRefresh)
            handler.postDelayed(settledPaletteRefresh, SYSTEM_WALLPAPER_SETTLE_DELAY_MS)
        }
        val listener = WallpaperManager.OnColorsChangedListener { _, _ ->
            requestPaletteRefreshFromWallpaperChange()
        }
        val wallpaperChangedReceiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                if (intent?.action == Intent.ACTION_WALLPAPER_CHANGED) {
                    requestPaletteRefreshFromWallpaperChange()
                }
            }
        }
        val lifecycleObserver = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME &&
                shouldRefreshSystemWallpaperPaletteOnResume(
                    lastRefreshAtMs = lastPaletteRefreshAtMs,
                    nowMs = SystemClock.uptimeMillis()
                )
            ) {
                markPaletteRefreshed()
            }
        }
        wallpaperManager.addOnColorsChangedListener(listener, handler)
        lifecycleOwner.lifecycle.addObserver(lifecycleObserver)
        ContextCompat.registerReceiver(
            context,
            wallpaperChangedReceiver,
            IntentFilter(Intent.ACTION_WALLPAPER_CHANGED),
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
        onDispose {
            handler.removeCallbacks(settledPaletteRefresh)
            lifecycleOwner.lifecycle.removeObserver(lifecycleObserver)
            wallpaperManager.removeOnColorsChangedListener(listener)
            context.unregisterReceiver(wallpaperChangedReceiver)
        }
    }

    return token
}

@Composable
actual fun PlatformSystemBarsAppearanceEffect(lightBars: Boolean) {
    val view = LocalView.current
    if (!view.isInEditMode) {
        LaunchedEffect(view, lightBars) {
            val window = view.context.findHostActivity()?.window ?: return@LaunchedEffect
            val controller = WindowCompat.getInsetsController(window, view)
            if (controller.isAppearanceLightStatusBars != lightBars) {
                controller.isAppearanceLightStatusBars = lightBars
            }
            if (controller.isAppearanceLightNavigationBars != lightBars) {
                controller.isAppearanceLightNavigationBars = lightBars
            }
        }
    }
}

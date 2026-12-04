package com.android.purebilibili.feature.screenshot

import android.app.Activity
import android.content.ClipData
import android.content.ContentValues
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.text.TextPaint
import android.text.TextUtils
import android.view.PixelCopy
import android.view.View
import android.view.Window
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.android.purebilibili.core.platform.PlatformContext
import com.android.purebilibili.core.platform.appScopeContext
import com.android.purebilibili.core.store.SettingsManager
import com.android.purebilibili.core.util.Logger
import com.android.purebilibili.feature.settings.resolveIconOptionPreviewName
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.coroutines.resume
import kotlin.math.roundToInt

private const val APP_SCREENSHOT_TAG = "AppScreenshot"
private const val APP_SCREENSHOT_RELATIVE_PATH = "Pictures/BiliPai/Screenshots"
private const val WATERMARK_TAG = "ScreenshotWatermark"
private const val SHARED_WATERMARK_PREFIX = "bilipai_watermark_"
private const val SHARED_WATERMARK_TTL_MS = 24L * 60 * 60 * 1000

actual class PlatformScreenshotBitmap(val bitmap: Bitmap) {
    actual val width: Int get() = bitmap.width
    actual val height: Int get() = bitmap.height
    actual fun toComposeImageBitmap(): ImageBitmap = bitmap.asImageBitmap()
    actual fun recycle() {
        if (!bitmap.isRecycled) bitmap.recycle()
    }
}

actual fun cropAppScreenshotBitmap(
    bitmap: PlatformScreenshotBitmap,
    cropRect: AppScreenshotCropRect,
): PlatformScreenshotBitmap? = cropAppScreenshotBitmap(bitmap.bitmap, cropRect)?.let(::PlatformScreenshotBitmap)

fun cropAppScreenshotBitmap(
    bitmap: Bitmap,
    cropRect: AppScreenshotCropRect,
): Bitmap? = runCatching {
    Bitmap.createBitmap(bitmap, cropRect.left, cropRect.top, cropRect.width, cropRect.height)
}.onFailure { throwable ->
    Logger.e(APP_SCREENSHOT_TAG, "Failed to crop app screenshot", throwable)
}.getOrNull()

actual suspend fun captureCurrentAppWindow(context: PlatformContext): PlatformScreenshotBitmap? {
    val activity = context as? Activity ?: return null
    return captureCurrentAppWindow(activity)?.let(::PlatformScreenshotBitmap)
}

suspend fun captureCurrentAppWindow(activity: Activity): Bitmap? = withContext(Dispatchers.Main.immediate) {
    val window = activity.window
    val decorView = window.decorView
    if (!decorView.isAttachedToWindow || decorView.width <= 0 || decorView.height <= 0) {
        Logger.w(APP_SCREENSHOT_TAG, "Window capture skipped because decorView is not ready")
        return@withContext null
    }
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        captureWindowWithPixelCopy(window = window, decorView = decorView)
            ?: drawDecorViewFallback(decorView)
    } else {
        drawDecorViewFallback(decorView)
    }
}

actual suspend fun captureAndSaveAppScreenshot(
    context: PlatformContext,
    timestampMs: Long,
): AppScreenshotResult = captureAndSaveAppScreenshotImage(context, timestampMs).result

actual suspend fun captureAndSaveAppScreenshotImage(
    context: PlatformContext,
    timestampMs: Long,
    includeBrandWatermark: Boolean,
    isDarkTheme: Boolean,
    watermarkContext: AppScreenshotWatermarkContext?,
): AppScreenshotSavedImage {
    val bitmap = captureCurrentAppWindow(context)
        ?: return AppScreenshotSavedImage(AppScreenshotResult.CaptureFailed)
    val fileName = buildAppScreenshotFileName(timestampMs = timestampMs)
    var watermarked: PlatformScreenshotBitmap? = null
    return try {
        val target = if (includeBrandWatermark) {
            composeAppScreenshotWithTopWatermark(
                context = context,
                source = bitmap,
                isDarkTheme = isDarkTheme,
                watermarkContext = watermarkContext,
            ).also { watermarked = it }
        } else bitmap
        val uri = saveAppScreenshotBitmapToGalleryUri(context, target, fileName)
        if (uri != null) AppScreenshotSavedImage(AppScreenshotResult.Success, uri)
        else AppScreenshotSavedImage(AppScreenshotResult.SaveFailed)
    } finally {
        watermarked?.recycle()
        bitmap.recycle()
    }
}

actual suspend fun saveAppScreenshotBitmapToGallery(
    context: PlatformContext,
    bitmap: PlatformScreenshotBitmap,
    fileName: String,
): Boolean = saveAppScreenshotBitmapToGallery(context, bitmap.bitmap, fileName)

suspend fun saveAppScreenshotBitmapToGallery(
    context: PlatformContext,
    bitmap: Bitmap,
    fileName: String = buildAppScreenshotFileName(),
): Boolean = saveAppScreenshotBitmapToGalleryUri(context, bitmap, fileName) != null

actual suspend fun saveAppScreenshotBitmapToGalleryUri(
    context: PlatformContext,
    bitmap: PlatformScreenshotBitmap,
    fileName: String,
): String? = saveAppScreenshotBitmapToGalleryUri(context, bitmap.bitmap, fileName)?.toString()

suspend fun saveAppScreenshotBitmapToGalleryUri(
    context: PlatformContext,
    bitmap: Bitmap,
    fileName: String = buildAppScreenshotFileName(),
): Uri? = withContext(Dispatchers.IO) {
    val resolver = context.contentResolver
    val values = ContentValues().apply {
        put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
        put(MediaStore.Images.Media.MIME_TYPE, "image/png")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            put(MediaStore.Images.Media.IS_PENDING, 1)
            put(MediaStore.Images.Media.RELATIVE_PATH, APP_SCREENSHOT_RELATIVE_PATH)
        }
    }
    val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
        ?: return@withContext null
    try {
        val wrote = resolver.openOutputStream(uri)?.use { output ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, output)
        } ?: false
        if (!wrote) {
            resolver.delete(uri, null, null)
            return@withContext null
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            values.clear()
            values.put(MediaStore.Images.Media.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
        }
        uri
    } catch (e: Exception) {
        Logger.e(APP_SCREENSHOT_TAG, "Failed to save app screenshot", e)
        resolver.delete(uri, null, null)
        null
    }
}

actual fun shareAppScreenshot(context: PlatformContext, savedPathOrUri: String): Boolean =
    shareAppScreenshot(context, Uri.parse(savedPathOrUri))

fun shareAppScreenshot(context: PlatformContext, uri: Uri): Boolean = runCatching {
    val shareIntent = Intent(Intent.ACTION_SEND).apply {
        type = "image/png"
        putExtra(Intent.EXTRA_STREAM, uri)
        clipData = ClipData.newUri(context.contentResolver, "BiliPai screenshot", uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        if (context !is Activity) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    val chooser = Intent.createChooser(shareIntent, "分享截图").apply {
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        if (context !is Activity) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    context.startActivity(chooser)
    true
}.onFailure { throwable ->
    Logger.e(APP_SCREENSHOT_TAG, "Failed to share app screenshot", throwable)
}.getOrDefault(false)

actual suspend fun composeAppScreenshotWithTopWatermark(
    context: PlatformContext,
    source: PlatformScreenshotBitmap,
    isDarkTheme: Boolean,
    watermarkContext: AppScreenshotWatermarkContext?,
): PlatformScreenshotBitmap = PlatformScreenshotBitmap(
    composeAppScreenshotWithTopWatermark(context, source.bitmap, isDarkTheme, watermarkContext)
)

suspend fun composeAppScreenshotWithTopWatermark(
    context: PlatformContext,
    source: Bitmap,
    isDarkTheme: Boolean,
    watermarkContext: AppScreenshotWatermarkContext? = null,
): Bitmap = withContext(Dispatchers.Default) {
    val width = source.width.coerceAtLeast(1)
    val sourceHeight = source.height.coerceAtLeast(1)
    val spec = resolveAppScreenshotWatermarkHeaderSpec(
        imageWidthPx = width,
        hasMetaSubtitle = watermarkContext?.metaText()?.isNotBlank() == true,
    )
    val headerHeight = spec.headerHeightPx
    val output = Bitmap.createBitmap(width, headerHeight + sourceHeight, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(output)
    val bitmapPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

    val bgColor = if (isDarkTheme) Color.rgb(18, 19, 24) else Color.rgb(248, 248, 250)
    val primaryColor = if (isDarkTheme) Color.rgb(241, 242, 246) else Color.rgb(24, 26, 32)
    val secondaryColor = if (isDarkTheme) Color.rgb(168, 172, 184) else Color.rgb(112, 118, 128)
    val dividerColor = if (isDarkTheme) Color.argb(44, 255, 255, 255) else Color.argb(28, 0, 0, 0)
    val bvidBgColor = if (isDarkTheme) Color.argb(38, 255, 255, 255) else Color.argb(18, 0, 0, 0)

    canvas.drawColor(bgColor)

    val padH = spec.horizontalPaddingPx.toFloat()
    val iconSize = spec.iconSizePx
    val iconTop = (headerHeight - iconSize) / 2f
    val iconLeft = padH
    val cornerRadius = (iconSize * 0.24f)

    val brandName = "BiliPai"
    val cleanTitle = watermarkContext?.title?.trim()?.takeIf { it.isNotEmpty() }
    val cleanMeta = watermarkContext?.metaText()?.trim()?.takeIf { it.isNotEmpty() }
    val cleanBvid = watermarkContext?.bvid?.trim()?.takeIf { it.isNotEmpty() }

    val primaryTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = primaryColor
        textSize = spec.titleTextPx
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    val secondaryTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = secondaryColor
        textSize = spec.metaTextPx
        typeface = Typeface.DEFAULT
    }
    val bvidTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = secondaryColor
        textSize = spec.metaTextPx * 0.92f
        typeface = Typeface.MONOSPACE
    }

    val iconBitmap = renderAppIconBitmap(context = context, sizePx = iconSize)
    if (iconBitmap != null) {
        val iconRect = RectF(iconLeft, iconTop, iconLeft + iconSize, iconTop + iconSize)
        val saveCount = canvas.save()
        val clipPath = Path().apply { addRoundRect(iconRect, cornerRadius, cornerRadius, Path.Direction.CW) }
        canvas.clipPath(clipPath)
        canvas.drawBitmap(iconBitmap, null, iconRect, bitmapPaint)
        canvas.restoreToCount(saveCount)
        iconBitmap.recycle()
    } else {
        val fallbackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(251, 114, 153) }
        canvas.drawRoundRect(RectF(iconLeft, iconTop, iconLeft + iconSize, iconTop + iconSize), cornerRadius, cornerRadius, fallbackPaint)
    }

    val textStart = padH + iconSize + spec.iconTextGapPx
    val availableWidth = (width - textStart - padH).coerceAtLeast(16f)

    if (cleanTitle == null) {
        val metrics = primaryTextPaint.fontMetrics
        val baseline = headerHeight / 2f - (metrics.ascent + metrics.descent) / 2f
        val ellipsized = TextUtils.ellipsize(brandName, primaryTextPaint, availableWidth, TextUtils.TruncateAt.END).toString()
        canvas.drawText(ellipsized, textStart, baseline, primaryTextPaint)
    } else {
        val titleBlockTop = headerHeight / 2f - (spec.titleTextPx + spec.lineSpacingPx + spec.metaTextPx) / 2f
        val titleMetrics = primaryTextPaint.fontMetrics
        val titleBaseline = titleBlockTop - titleMetrics.ascent
        val ellipsizedTitle = TextUtils.ellipsize(cleanTitle, primaryTextPaint, availableWidth, TextUtils.TruncateAt.END).toString()
        canvas.drawText(ellipsizedTitle, textStart, titleBaseline, primaryTextPaint)

        val bvidPadH = (spec.metaTextPx * 0.48f)
        val bvidPadV = (spec.metaTextPx * 0.16f)
        val bvidGap = (spec.metaTextPx * 0.55f)
        val bvidWidth = cleanBvid?.let { bvidTextPaint.measureText(it) + bvidPadH * 2f } ?: 0f
        val reservedForBvid = if (bvidWidth > 0f && availableWidth > bvidWidth + bvidGap * 2f) bvidWidth + bvidGap else 0f
        val metaAvailable = (availableWidth - reservedForBvid).coerceAtLeast(16f)
        val metaLabel = cleanMeta ?: brandName
        val ellipsizedMeta = TextUtils.ellipsize(metaLabel, secondaryTextPaint, metaAvailable, TextUtils.TruncateAt.END).toString()
        val metaMetrics = secondaryTextPaint.fontMetrics
        val metaCenterY = titleBlockTop + spec.titleTextPx + spec.lineSpacingPx + spec.metaTextPx / 2f
        val metaBaseline = metaCenterY - (metaMetrics.ascent + metaMetrics.descent) / 2f
        canvas.drawText(ellipsizedMeta, textStart, metaBaseline, secondaryTextPaint)
        val metaMeasured = secondaryTextPaint.measureText(ellipsizedMeta).coerceAtMost(metaAvailable)
        val cursorX = textStart + metaMeasured + bvidGap

        if (cleanBvid != null) {
            val metrics = bvidTextPaint.fontMetrics
            val textHeight = metrics.descent - metrics.ascent
            val pillRect = RectF(cursorX, metaCenterY - textHeight / 2f - bvidPadV, cursorX + bvidWidth, metaCenterY + textHeight / 2f + bvidPadV)
            val pillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = bvidBgColor }
            val pillRadius = pillRect.height() / 2f
            canvas.drawRoundRect(pillRect, pillRadius, pillRadius, pillPaint)
            val baseline = metaCenterY - (metrics.ascent + metrics.descent) / 2f
            canvas.drawText(cleanBvid, cursorX + bvidPadH, baseline, bvidTextPaint)
        }
    }

    val dividerPaint = Paint().apply { color = dividerColor; strokeWidth = 1f }
    canvas.drawLine(0f, headerHeight - 1f, width.toFloat(), headerHeight - 1f, dividerPaint)
    canvas.drawBitmap(source, 0f, headerHeight.toFloat(), bitmapPaint)
    output
}

actual fun renderAppIconScreenshotBitmap(context: PlatformContext, sizePx: Int): PlatformScreenshotBitmap? =
    renderAppIconBitmap(context, sizePx)?.let(::PlatformScreenshotBitmap)

internal fun renderAppIconBitmap(context: PlatformContext, sizePx: Int): Bitmap? {
    val safeSize = sizePx.coerceAtLeast(1)
    val iconName = runCatching {
        val iconKey = SettingsManager.getAppIconSync(context)
        val appearance = SettingsManager.getAppIconAppearanceSync(context)
        resolveIconOptionPreviewName(iconKey = iconKey, appearance = appearance)
    }.getOrDefault("ic_launcher_blue_snow_maid_round")
    val pkg = context.packageName
    val resId = context.resources.getIdentifier(iconName, "mipmap", pkg)
        .takeIf { it != 0 }
        ?: context.resources.getIdentifier("ic_launcher_blue_snow_maid_round", "mipmap", pkg)
    if (resId == 0) return null
    val drawable = ContextCompat.getDrawable(context, resId)?.mutate() ?: return null
    return runCatching {
        Bitmap.createBitmap(safeSize, safeSize, Bitmap.Config.ARGB_8888).also { bitmap ->
            val iconCanvas = Canvas(bitmap)
            drawable.setBounds(0, 0, safeSize, safeSize)
            drawable.draw(iconCanvas)
        }
    }.onFailure { throwable ->
        Logger.w(WATERMARK_TAG, "Failed to render app icon bitmap", throwable)
    }.getOrNull()
}

actual suspend fun cacheWatermarkedScreenshotForShare(
    context: PlatformContext,
    bitmap: PlatformScreenshotBitmap,
    timestampMs: Long,
): String? = cacheWatermarkedScreenshotForShare(context, bitmap.bitmap, timestampMs)?.toString()

suspend fun cacheWatermarkedScreenshotForShare(
    context: PlatformContext,
    bitmap: Bitmap,
    timestampMs: Long = System.currentTimeMillis(),
): Uri? = withContext(Dispatchers.IO) {
    runCatching {
        val directory = File(context.cacheDir, "shared_images").apply { mkdirs() }
        directory.listFiles()
            ?.filter { it.name.startsWith(SHARED_WATERMARK_PREFIX) && timestampMs - it.lastModified() > SHARED_WATERMARK_TTL_MS }
            ?.forEach { it.delete() }
        val file = File(directory, "${SHARED_WATERMARK_PREFIX}${timestampMs}.png")
        file.outputStream().use { output ->
            check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, output)) { "Failed to compress watermarked screenshot" }
        }
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }.onFailure { throwable ->
        Logger.e(WATERMARK_TAG, "Failed to cache watermarked screenshot for share", throwable)
    }.getOrNull()
}

private suspend fun captureWindowWithPixelCopy(window: Window, decorView: View): Bitmap? =
    suspendCancellableCoroutine { continuation ->
        val bitmap = Bitmap.createBitmap(decorView.width, decorView.height, Bitmap.Config.ARGB_8888)
        val sourceRect = Rect(0, 0, decorView.width, decorView.height)
        try {
            PixelCopy.request(
                window,
                sourceRect,
                bitmap,
                { result ->
                    if (!continuation.isActive) {
                        bitmap.recycle()
                        return@request
                    }
                    if (result == PixelCopy.SUCCESS) continuation.resume(bitmap)
                    else {
                        Logger.w(APP_SCREENSHOT_TAG, "PixelCopy window capture failed with code: $result")
                        bitmap.recycle()
                        continuation.resume(null)
                    }
                },
                Handler(Looper.getMainLooper()),
            )
        } catch (e: Exception) {
            Logger.e(APP_SCREENSHOT_TAG, "PixelCopy window capture exception", e)
            bitmap.recycle()
            if (continuation.isActive) continuation.resume(null)
        }
        continuation.invokeOnCancellation { bitmap.recycle() }
    }

private fun drawDecorViewFallback(decorView: View): Bitmap? = runCatching {
    Bitmap.createBitmap(decorView.width, decorView.height, Bitmap.Config.ARGB_8888).also { bitmap ->
        decorView.draw(Canvas(bitmap))
    }
}.onFailure { throwable ->
    Logger.e(APP_SCREENSHOT_TAG, "DecorView draw fallback failed", throwable)
}.getOrNull()

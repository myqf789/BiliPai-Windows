package com.android.purebilibili.core.ui

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.ThumbUp
import androidx.compose.material.icons.outlined.Undo
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.sp
import androidx.core.content.res.ResourcesCompat
import com.android.purebilibili.core.platform.AppRuntimeContext
import com.android.purebilibili.core.ui.components.AppIcon
import com.android.purebilibili.core.ui.components.AppText

private var cachedClientDigitalIdFont: FontFamily? = null

actual val ClientDigitalIdFont: FontFamily
    get() {
        cachedClientDigitalIdFont?.let { return it }
        val context = AppRuntimeContext.getOrNull() ?: return FontFamily.Monospace
        val resId = context.resources.getIdentifier("bili_digital_id", "font", context.packageName)
        val typeface = if (resId != 0) runCatching { ResourcesCompat.getFont(context, resId) }.getOrNull() else null
        return if (typeface != null) {
            FontFamily(typeface).also { cachedClientDigitalIdFont = it }
        } else {
            FontFamily.Monospace
        }
    }

@Composable
actual fun rememberClientDigitalIdFont(): FontFamily {
    val context = LocalContext.current
    return remember(context) {
        cachedClientDigitalIdFont?.let { return@remember it }
        val resId = context.resources.getIdentifier("bili_digital_id", "font", context.packageName)
        val typeface = if (resId != 0) runCatching { ResourcesCompat.getFont(context, resId) }.getOrNull() else null
        if (typeface != null) {
            FontFamily(typeface).also { cachedClientDigitalIdFont = it }
        } else {
            FontFamily.Monospace
        }
    }
}

@Composable
actual fun ClientAiSummaryIcon(
    modifier: Modifier,
    description: String?,
) {
    val context = LocalContext.current
    val painter = remember(context) {
        val resId = context.resources.getIdentifier("bili_ai_summary", "drawable", context.packageName)
        if (resId != 0) {
            BitmapFactory.decodeResource(context.resources, resId)?.asImageBitmap()?.let(::BitmapPainter)
        } else {
            null
        }
    }
    if (painter != null) {
        Image(painter = painter, contentDescription = description, modifier = modifier)
    } else {
        AppIcon(
            imageVector = Icons.Outlined.AutoAwesome,
            contentDescription = description,
            modifier = modifier,
        )
    }
}

@Composable
actual fun ClientDanmakuActionIcon(
    glyph: ClientDanmakuGlyph,
    tint: Color,
    modifier: Modifier,
) {
    val context = LocalContext.current
    val actionFont = remember(context) {
        val resId = context.resources.getIdentifier("bili_client_icons", "font", context.packageName)
        val typeface = if (resId != 0) runCatching { ResourcesCompat.getFont(context, resId) }.getOrNull() else null
        typeface?.let { FontFamily(it) }
    }
    if (actionFont != null) {
        AppText(
            text = glyph.character,
            fontFamily = actionFont,
            fontSize = 20.sp,
            lineHeight = 20.sp,
            color = tint,
            style = appIconGlyphTextStyle(),
            tapToCopyEnabled = false,
            modifier = modifier.clearAndSetSemantics { },
        )
        return
    }
    val fallbackIcon = when (glyph) {
        ClientDanmakuGlyph.LIKE -> Icons.Outlined.ThumbUp
        ClientDanmakuGlyph.LIKED -> Icons.Filled.ThumbUp
        ClientDanmakuGlyph.COPY -> Icons.Outlined.ContentCopy
        ClientDanmakuGlyph.RECALL -> Icons.Outlined.Undo
        ClientDanmakuGlyph.REPORT -> Icons.Outlined.Flag
    }
    AppIcon(
        imageVector = fallbackIcon,
        contentDescription = null,
        tint = tint,
        modifier = modifier,
    )
}

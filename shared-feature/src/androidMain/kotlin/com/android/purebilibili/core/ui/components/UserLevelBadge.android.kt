package com.android.purebilibili.core.ui.components

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import java.util.concurrent.ConcurrentHashMap

private val cachedLevelBadgeBitmaps = ConcurrentHashMap<UserLevelBadgeAsset, ImageBitmap?>()

@Composable
actual fun UserLevelBadge(
    level: Int,
    isSeniorMember: Boolean,
    modifier: Modifier,
    height: Dp,
) {
    val badgeAsset = resolveUserLevelBadgeAsset(
        level = level,
        isSeniorMember = isSeniorMember,
    )
    if (badgeAsset != null) {
        val context = LocalContext.current
        val bitmap = remember(badgeAsset, context) {
            cachedLevelBadgeBitmaps[badgeAsset] ?: run {
                val resId = context.resources.getIdentifier(badgeAsset.drawableName, "drawable", context.packageName)
                val decoded = if (resId != 0) {
                    BitmapFactory.decodeResource(context.resources, resId)?.asImageBitmap()
                } else {
                    null
                }
                if (decoded != null) {
                    cachedLevelBadgeBitmaps.putIfAbsent(badgeAsset, decoded)
                }
                decoded
            }
        }
        if (bitmap != null) {
            Image(
                bitmap = bitmap,
                contentDescription = "等级$level",
                modifier = modifier.height(height),
                filterQuality = FilterQuality.None,
            )
            return
        }
    }

    LegacyUserLevelBadge(
        level = level,
        modifier = modifier,
    )
}

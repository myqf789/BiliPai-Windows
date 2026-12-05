package com.android.purebilibili.core.plugin.skin

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import java.io.File

@Composable
actual fun UiSkinAnimatedAsset(
    path: String,
    modifier: Modifier,
    size: Dp,
    iterations: Int,
    contentDescription: String?,
) {
    if (path.endsWith(".json", ignoreCase = true)) {
        val accent = MaterialTheme.colorScheme.primary
        Canvas(modifier = modifier.size(size)) {
            drawCircle(
                color = accent.copy(alpha = 0.24f),
                style = Stroke(width = 2.dp.toPx()),
            )
            drawCircle(
                color = accent.copy(alpha = 0.72f),
                radius = this.size.minDimension * 0.22f,
            )
        }
    } else {
        AsyncImage(
            model = File(path),
            contentDescription = contentDescription,
            contentScale = ContentScale.Fit,
            modifier = modifier.size(size),
        )
    }
}

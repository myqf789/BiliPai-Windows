package com.android.purebilibili.core.ui.adaptive

import androidx.compose.foundation.draganddrop.dragAndDropSource
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draganddrop.DragAndDropTransferAction
import androidx.compose.ui.draganddrop.DragAndDropTransferData
import androidx.compose.ui.draganddrop.DragAndDropTransferable
import java.awt.datatransfer.StringSelection

@OptIn(ExperimentalComposeUiApi::class)
@Composable
actual fun Modifier.adaptiveExternalTextDragSource(
    label: String,
    textProvider: () -> String?,
    previewTitleProvider: () -> String,
    enabled: Boolean,
): Modifier {
    if (!enabled || !LocalExternalDragShareEnabled.current) return this
    val currentTextProvider by rememberUpdatedState(textProvider)
    return dragAndDropSource { _ ->
        val text = currentTextProvider()?.trim()?.takeIf { it.isNotEmpty() } ?: return@dragAndDropSource null
        DragAndDropTransferData(
            transferable = DragAndDropTransferable(StringSelection(text)),
            supportedActions = listOf(DragAndDropTransferAction.Copy),
        )
    }
}

@Composable
actual fun Modifier.touchLongPressExternalTextDragSource(
    label: String,
    textProvider: () -> String?,
    previewTitleProvider: () -> String,
    enabled: Boolean,
): Modifier = this

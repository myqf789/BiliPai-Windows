package com.android.purebilibili.core.ui.components

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputEventHandler
import androidx.compose.ui.input.pointer.SuspendingPointerInputModifierNode
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.DelegatingNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.platform.InspectorInfo
import com.android.purebilibili.core.ui.LocalAppThemeConfig
import com.android.purebilibili.core.ui.copyPlatformTextWithFeedback

@Composable
internal fun Modifier.globalTextTapCopy(text: String): Modifier {
    // Both native renderers share this gate; disabled copying adds no input node.
    if (text.isBlank() || !LocalAppThemeConfig.current.globalTextTapCopyEnabled) return this
    return this then GlobalTextTapCopyElement(text)
}

private data class GlobalTextTapCopyElement(val text: String) :
    ModifierNodeElement<GlobalTextTapCopyNode>() {
    override fun create() = GlobalTextTapCopyNode(text)

    override fun update(node: GlobalTextTapCopyNode) = node.updateText(text)

    override fun InspectorInfo.inspectableProperties() {
        name = "globalTextTapCopy"
        properties["text"] = text
    }
}

private class GlobalTextTapCopyNode(private var text: String) :
    DelegatingNode(), CompositionLocalConsumerModifierNode {
    override val shouldAutoInvalidate: Boolean = false

    private val input = delegate(SuspendingPointerInputModifierNode(PointerInputEventHandler {
        awaitEachGesture {
            val down = awaitFirstDown(
                requireUnconsumed = false,
                pass = PointerEventPass.Final,
            )
            val startPosition = down.position
            var gestureCanceled = down.isConsumed
            var upTimeMillis: Long? = null
            while (upTimeMillis == null && !gestureCanceled) {
                val event = awaitPointerEvent(PointerEventPass.Final)
                val change = event.changes.firstOrNull { it.id == down.id }
                if (change == null) {
                    gestureCanceled = true
                    break
                }
                if (
                    change.isConsumed ||
                    (change.position - startPosition).getDistance() > viewConfiguration.touchSlop
                ) {
                    gestureCanceled = true
                }
                if (!change.pressed) upTimeMillis = change.uptimeMillis
            }
            val pressDurationMillis = (upTimeMillis ?: down.uptimeMillis) - down.uptimeMillis
            if (
                shouldCopyGlobalTextTap(
                    text = text,
                    globalCopyEnabled = true,
                    gestureCanceled = gestureCanceled,
                    pressDurationMillis = pressDurationMillis,
                    longPressTimeoutMillis = viewConfiguration.longPressTimeoutMillis,
                )
            ) {
                copyText()
            }
        }
    }))

    fun updateText(value: String) {
        if (text == value) return
        text = value
        // A recycled label must not finish a gesture that began on different content.
        input.resetPointerInputHandler()
    }

    private fun copyText() {
        copyPlatformTextWithFeedback(this, text)
    }
}

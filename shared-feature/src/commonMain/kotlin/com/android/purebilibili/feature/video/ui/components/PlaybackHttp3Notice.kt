package com.android.purebilibili.feature.video.ui.components

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.android.purebilibili.core.platform.KeyValueStoreFactory
import com.android.purebilibili.core.platform.LocalPlatformContext
import com.android.purebilibili.core.platform.appScopeContext
import com.android.purebilibili.core.platform.edit
import com.android.purebilibili.core.ui.AppShapes
import com.android.purebilibili.core.ui.ContainerLevel
import com.android.purebilibili.core.ui.components.AppSurface
import com.android.purebilibili.core.ui.components.AppText
import com.android.purebilibili.feature.settings.rememberFeatureString
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

/**
 * KMP HTTP/3 active signal observed by `:core-player` / `:app` playback data sources.
 */
object PlaybackHttp3NoticeSignal {
    private val mutableObserved = MutableStateFlow(false)
    val observed: StateFlow<Boolean> = mutableObserved.asStateFlow()

    fun attachObservedFlow(flow: StateFlow<Boolean>) {
        // Callers can forward platform-specific flows or call markObserved() directly.
        if (flow.value) mutableObserved.value = true
    }

    fun markObserved() {
        mutableObserved.value = true
    }
}

@Composable
fun PlaybackHttp3Notice(
    enabled: Boolean,
    http3Observed: StateFlow<Boolean> = PlaybackHttp3NoticeSignal.observed,
    modifier: Modifier = Modifier,
) {
    if (!enabled || !LocalWindowInfo.current.isWindowFocused) return

    val context = LocalPlatformContext.current.appScopeContext()
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(context, lifecycle, http3Observed) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            http3Observed.first { it }
            delay(700)
            val store = withContext(Dispatchers.IO) {
                KeyValueStoreFactory.open(context, "playback_notices")
                    .takeUnless { it.getBoolean("http3_shown", false) }
            } ?: return@repeatOnLifecycle
            if (store.getBoolean("http3_shown", false)) return@repeatOnLifecycle
            store.edit { putBoolean("http3_shown", true) }
            visible = true
            try {
                delay(1_800)
            } finally {
                visible = false
            }
        }
    }
    if (visible) {
        AppSurface(
            modifier = modifier.semantics { liveRegion = LiveRegionMode.Polite },
            shape = AppShapes.container(ContainerLevel.Floating),
            color = Color.Black.copy(alpha = 0.65f),
            contentColor = Color.White,
        ) {
            AppText(
                text = rememberFeatureString("playback_http3_notice"),
                style = MaterialTheme.typography.labelMedium,
                color = Color.White,
                tapToCopyEnabled = false,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            )
        }
    }
}

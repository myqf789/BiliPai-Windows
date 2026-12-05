package com.android.purebilibili.feature.video.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.CardGiftcard
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Toll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.android.purebilibili.core.platform.AppRuntimeContext
import com.android.purebilibili.core.platform.KeyValueStoreFactory
import com.android.purebilibili.core.platform.edit
import com.android.purebilibili.core.ui.components.AppIcon
import com.android.purebilibili.core.ui.components.AppText

private const val COIN_TOSS_PREFS_NAME = "coin_toss_prefs"
private const val KEY_COIN_WITH_LIKE = "coin_with_like"

@Composable
internal actual fun ApplyCoinTossDialogDim() = Unit

@Composable
internal actual fun rememberCoinWithLikePreferenceState(): Pair<State<Boolean>, (Boolean) -> Unit> {
    val store = remember { KeyValueStoreFactory.open(AppRuntimeContext.require(), COIN_TOSS_PREFS_NAME) }
    val state = remember(store) { mutableStateOf(store.getBoolean(KEY_COIN_WITH_LIKE, false)) }
    val update: (Boolean) -> Unit = { value ->
        state.value = value
        store.edit { putBoolean(KEY_COIN_WITH_LIKE, value) }
    }
    return state to update
}

@Composable
internal actual fun CoinTossAssetImage(
    asset: CoinTossAsset,
    contentDescription: String?,
    modifier: Modifier,
    colorFilter: ColorFilter?,
) {
    val semanticsMod = if (contentDescription != null) {
        modifier.semantics { this.contentDescription = contentDescription }
    } else {
        modifier
    }
    val muted = colorFilter != null
    val coinGold = if (muted) Color(0xFF9E9E9E) else Color(0xFFFFB300)
    val accentBlue = if (muted) Color(0xFF9E9E9E) else Color(0xFF00AEEC)
    when (asset) {
        CoinTossAsset.THUNDER_1,
        CoinTossAsset.THUNDER_2,
        CoinTossAsset.THUNDER_3 -> {
            val alpha = when (asset) {
                CoinTossAsset.THUNDER_1 -> 0.5f
                CoinTossAsset.THUNDER_2 -> 0.8f
                else -> 1f
            }
            AppIcon(
                imageVector = Icons.Outlined.Bolt,
                contentDescription = contentDescription,
                tint = coinGold.copy(alpha = alpha),
                modifier = semanticsMod,
            )
        }
        CoinTossAsset.LEFT_DISABLE -> AppIcon(
            imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowLeft,
            contentDescription = contentDescription,
            tint = Color.White.copy(alpha = 0.35f),
            modifier = semanticsMod,
        )
        CoinTossAsset.LEFT -> AppIcon(
            imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowLeft,
            contentDescription = contentDescription,
            tint = Color.White,
            modifier = semanticsMod,
        )
        CoinTossAsset.RIGHT_DISABLE -> AppIcon(
            imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
            contentDescription = contentDescription,
            tint = Color.White.copy(alpha = 0.35f),
            modifier = semanticsMod,
        )
        CoinTossAsset.RIGHT -> AppIcon(
            imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
            contentDescription = contentDescription,
            tint = Color.White,
            modifier = semanticsMod,
        )
        CoinTossAsset.PANEL_CLOSE -> AppIcon(
            imageVector = Icons.Outlined.Close,
            contentDescription = contentDescription,
            tint = Color.White,
            modifier = semanticsMod,
        )
        CoinTossAsset.PAY_COINS_BOX -> AppIcon(
            imageVector = Icons.Outlined.CardGiftcard,
            contentDescription = contentDescription,
            tint = accentBlue,
            modifier = semanticsMod,
        )
        CoinTossAsset.COINS_ONE,
        CoinTossAsset.COINS_TWO -> Box(semanticsMod, contentAlignment = Alignment.Center) {
            AppIcon(
                imageVector = Icons.Outlined.Toll,
                contentDescription = null,
                tint = coinGold,
                modifier = Modifier.fillMaxSize(0.85f),
            )
            AppText(
                text = if (asset == CoinTossAsset.COINS_ONE) "1" else "2",
                color = Color.White,
            )
        }
        CoinTossAsset.NOT_ENOUGH_PAY -> Box(semanticsMod, contentAlignment = Alignment.Center) {
            AppIcon(
                imageVector = Icons.Outlined.ErrorOutline,
                contentDescription = null,
                tint = Color(0xFFB0BEC5),
                modifier = Modifier.fillMaxSize(0.65f),
            )
        }
        CoinTossAsset.MARIO_22,
        CoinTossAsset.GUN_SISTER_22 -> Box(semanticsMod, contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) {
                drawRoundRect(
                    color = accentBlue.copy(alpha = 0.22f),
                    cornerRadius = CornerRadius(24f, 24f),
                    size = size,
                )
                drawRoundRect(
                    color = coinGold.copy(alpha = 0.85f),
                    cornerRadius = CornerRadius(24f, 24f),
                    style = Stroke(width = 3f),
                    size = size,
                )
                drawCircle(
                    color = coinGold,
                    radius = size.minDimension * 0.18f,
                    center = Offset(size.width / 2f, size.height * 0.36f),
                )
            }
            AppText(
                text = if (asset == CoinTossAsset.MARIO_22) "1x" else "2x",
                color = Color.White,
            )
        }
    }
}

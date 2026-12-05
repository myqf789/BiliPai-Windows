package com.android.purebilibili.feature.video.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter

internal enum class CoinTossAsset {
    THUNDER_1,
    THUNDER_2,
    THUNDER_3,
    LEFT_DISABLE,
    LEFT,
    RIGHT_DISABLE,
    RIGHT,
    NOT_ENOUGH_PAY,
    MARIO_22,
    GUN_SISTER_22,
    PANEL_CLOSE,
    PAY_COINS_BOX,
    COINS_ONE,
    COINS_TWO,
}

@Composable
internal expect fun ApplyCoinTossDialogDim()

@Composable
internal expect fun rememberCoinWithLikePreferenceState(): Pair<State<Boolean>, (Boolean) -> Unit>

@Composable
internal expect fun CoinTossAssetImage(
    asset: CoinTossAsset,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    colorFilter: ColorFilter? = null,
)
